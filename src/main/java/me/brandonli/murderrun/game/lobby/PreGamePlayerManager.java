/*
 * This file is part of Murder Run, a spin-off game-mode of Dead by Daylight
 * Copyright (C) Brandon Li <https://brandonli.me/>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.brandonli.murderrun.game.lobby;

import static java.util.Objects.requireNonNull;

import com.google.common.collect.Iterables;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import me.brandonli.murderrun.MurderRun;
import me.brandonli.murderrun.game.*;
import me.brandonli.murderrun.game.lobby.player.PlayerSelectionManager;
import me.brandonli.murderrun.locale.AudienceProvider;
import me.brandonli.murderrun.locale.Message;
import me.brandonli.murderrun.locale.PaperAudiences;
import me.brandonli.murderrun.resourcepack.provider.ResourcePackProvider;
import me.brandonli.murderrun.utils.ComponentUtils;
import me.brandonli.murderrun.utils.RandomUtils;
import me.brandonli.murderrun.utils.immutable.Keys;
import me.brandonli.murderrun.utils.item.Item;
import me.brandonli.murderrun.utils.item.ItemFactory;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitScheduler;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class PreGamePlayerManager {

  private static final int KILLER_SWORD_SLOT = 0;
  private static final int KILLER_ARROW_SLOT = 1;
  private static final int KILLER_CURRENCY_SLOT = 2;

  private static final int SURVIVOR_CURRENCY_SLOT = 0;

  private static final int LEAVE_SLOT = 7;
  private static final int ABILITY_SLOT = 8;

  private final PreGameManager manager;
  private final Collection<Player> survivors;
  private final Collection<Player> murderers;
  private final Collection<Player> participants;
  private final Map<UUID, PlayerPrepareRunnable> pendingJoins;
  private final CommandSender leader;
  private final int min;
  private final int max;
  private final boolean quickJoinable;

  private @Nullable LobbyTimeManager lobbyTimeManager;
  private @Nullable PreGameExpirationTimer expirationTimer;
  private PlayerSelectionManager selectionManager;

  private LobbyScoreboard scoreboard;
  private LobbyBossbar bossbar;

  private volatile boolean locked;

  @SuppressWarnings("initialization.fields.uninitialized")
  public PreGamePlayerManager(
      final PreGameManager manager,
      final CommandSender leader,
      final int min,
      final int max,
      final boolean quickJoinable) {
    this.manager = manager;
    this.survivors = ConcurrentHashMap.newKeySet();
    this.murderers = ConcurrentHashMap.newKeySet();
    this.participants = ConcurrentHashMap.newKeySet();
    this.pendingJoins = new ConcurrentHashMap<>();
    this.leader = leader;
    this.min = min;
    this.max = max;
    this.quickJoinable = quickJoinable;
    this.locked = false;
  }

  public boolean isLeader(final CommandSender sender) {
    return this.leader.equals(sender);
  }

  public void initialize() {
    final MurderRun plugin = this.manager.getPlugin();
    final PreGameManager preGameManager = this.getManager();
    final GameProperties properties = preGameManager.getProperties();
    this.selectionManager = new PlayerSelectionManager(plugin, properties);
    this.bossbar = new LobbyBossbar(this);
    this.scoreboard = new LobbyScoreboard(this.manager);
    this.scoreboard.updateScoreboard();
    this.checkGameShutdownTimer();
  }

  public void forceShutdown() {
    for (final Player player : this.participants) {
      this.clearInventory(player);
      this.removePersistentData(player);
      this.teleportToMainWorld(player);
      player.setLevel(0);
    }
  }

  public void shutdown() {
    final List<UUID> pendingIds = new ArrayList<>(this.pendingJoins.keySet());
    for (final UUID uuid : pendingIds) {
      this.discardPendingJoin(uuid);
    }
    this.cancelExpirationTimer();
    if (this.lobbyTimeManager != null) {
      this.lobbyTimeManager.shutdown();
    }
    this.scoreboard.shutdown();
    this.bossbar.shutdown();
  }

  public synchronized void setPlayerToMurderer(final Player murderer) {
    this.changeRole(murderer, true);
  }

  public synchronized void setPlayerToInnocent(final Player innocent) {
    this.changeRole(innocent, false);
  }

  private void changeRole(final Player player, final boolean killer) {
    if (!this.participants.contains(player)) {
      return;
    }

    this.survivors.remove(player);
    this.murderers.remove(player);
    this.clearInventory(player);
    this.removePersistentData(player);
    this.giveItems(player, killer);
    this.selectionManager.removeSelection(player);
    this.scoreboard.updateScoreboard();
  }

  private void giveSpecialItems(final Player player) {
    final PreGameManager gameManager = this.getManager();
    final GameProperties properties = gameManager.getProperties();
    final ItemStack sword = ItemFactory.createKillerSword(properties);
    final ItemStack arrow = ItemFactory.createKillerArrow(properties);
    final ItemStack[] gear = ItemFactory.createKillerGear(properties);
    final PlayerInventory inventory = player.getInventory();
    final PersistentDataContainer container = player.getPersistentDataContainer();
    inventory.setArmorContents(gear);
    inventory.setItem(KILLER_SWORD_SLOT, sword);
    inventory.setItem(KILLER_ARROW_SLOT, arrow);
    this.addCurrency(player, true);
    container.set(Keys.KILLER_ROLE, PersistentDataType.BOOLEAN, true);
  }

  public synchronized void removeParticipantFromLobby(final Player player) {
    this.discardPendingJoin(player);
    this.survivors.remove(player);
    this.murderers.remove(player);
    this.participants.remove(player);
    this.scoreboard.updateScoreboard();
    this.clearInventory(player);
    this.removePersistentData(player);
    this.teleportToMainWorld(player);
    this.checkIfEnoughPlayers();
    this.checkGameShutdownTimer();
  }

  public synchronized void removeParticipantFromGameInternal(final Player player) {
    this.survivors.remove(player);
    this.murderers.remove(player);
    this.participants.remove(player);
    this.clearInventory(player);
    this.removePersistentData(player);
    this.teleportToMainWorld(player);
  }

  private void teleportToMainWorld(final Player player) {
    final List<World> worlds = Bukkit.getWorlds();
    final World world = worlds.getFirst();
    final Location spawn = world.getSpawnLocation();
    player.teleport(spawn);
  }

  private void checkGameShutdownTimer() {
    final int count = this.participants.size();
    if (count != 0) {
      return;
    }

    final MurderRun plugin = this.manager.getPlugin();
    this.startExpirationTimer(plugin);
  }

  // package-private so tests can start a timer without a running MurderRun
  void startExpirationTimer(final Plugin plugin) {
    this.cancelExpirationTimer();

    final PreGameExpirationTimer timer = new PreGameExpirationTimer(this);
    timer.runTaskTimer(plugin, 1L, 20L);
    this.expirationTimer = timer;
  }

  void cancelExpirationTimer() {
    final PreGameExpirationTimer timer = this.expirationTimer;
    this.expirationTimer = null;
    if (timer == null) {
      return;
    }

    timer.cancel();
  }

  private void removePersistentData(final Player player) {
    final PersistentDataContainer container = player.getPersistentDataContainer();
    container.remove(Keys.KILLER_ROLE);
  }

  public void loadResourcePack(final Player player) {
    final BukkitScheduler scheduler = Bukkit.getScheduler();
    final MurderRun plugin = this.manager.getPlugin();
    final AudienceProvider provider = plugin.getAudience();
    final PaperAudiences audiences = provider.retrieve();
    final Audience audience = audiences.player(player);
    scheduler.runTaskLater(
        plugin,
        () -> {
          final PlayerResourcePackChecker checker = plugin.getPlayerResourcePackChecker();
          if (!checker.isLoaded(player)) {
            this.setResourcePack(player);
          }
          audience.sendMessage(Message.RESOURCE_PACK_ACTIVATE.build());
        },
        2 * 20L);
  }

  public void addParticipantToLobby(final Player player, final boolean killer) {
    this.discardPendingJoin(player);

    final MurderRun plugin = this.manager.getPlugin();
    final UUID uuid = player.getUniqueId();
    final PlayerPrepareRunnable task = new PlayerPrepareRunnable(player, killer);
    this.pendingJoins.put(uuid, task);
    task.runTaskTimer(plugin, 0L, 1L);
  }

  public boolean hasPendingJoin(final Player player) {
    final UUID uuid = player.getUniqueId();
    return this.pendingJoins.containsKey(uuid);
  }

  public void discardPendingJoin(final Player player) {
    final UUID uuid = player.getUniqueId();
    this.discardPendingJoin(uuid);
  }

  private void discardPendingJoin(final UUID uuid) {
    final PlayerPrepareRunnable task = this.pendingJoins.remove(uuid);
    if (task == null) {
      return;
    }

    task.cancel();
    final GameManager gameManager = this.manager.getGameManager();
    final Map<UUID, PreGameManager> playerToGame = gameManager.getPlayerToGame();
    playerToGame.remove(uuid);
  }

  private class PlayerPrepareRunnable extends BukkitRunnable {

    private final Player player;
    private final boolean killer;

    PlayerPrepareRunnable(final Player player, final boolean killer) {
      this.player = player;
      this.killer = killer;
    }

    @Override
    public void run() {
      if (!this.player.isOnline() || PreGamePlayerManager.this.locked) {
        PreGamePlayerManager.this.discardPendingJoin(this.player);
        return;
      }

      if (!this.waitUntilReady()) {
        return;
      }

      final UUID uuid = this.player.getUniqueId();
      if (!PreGamePlayerManager.this.pendingJoins.remove(uuid, this)) {
        this.cancel();
        return;
      }

      PreGamePlayerManager.this.participants.add(this.player);
      PreGamePlayerManager.this.bossbar.addPlayer(this.player);
      PreGamePlayerManager.this.scoreboard.addPlayer(this.player);
      PreGamePlayerManager.this.scoreboard.updateScoreboard();
      PreGamePlayerManager.this.clearInventory(this.player);
      PreGamePlayerManager.this.teleportPlayerToLobby(this.player);
      PreGamePlayerManager.this.giveItems(this.player, this.killer);
      PreGamePlayerManager.this.loadResourcePack(this.player);
      PreGamePlayerManager.this.checkIfEnoughPlayers();
      if (PreGamePlayerManager.this.lobbyTimeManager != null) {
        PreGamePlayerManager.this.lobbyTimeManager.resetTime();
      }
      PreGamePlayerManager.this.cancelExpirationTimer();
      this.cancel();
    }

    private boolean waitUntilReady() {
      final GameSettings settings = PreGamePlayerManager.this.manager.getSettings();
      final Lobby lobby = requireNonNull(settings.getLobby());
      final Location spawn = lobby.getLobbySpawn();
      final Block block = spawn.getBlock();
      final int x = block.getX();
      final int z = block.getZ();
      final World world = block.getWorld();
      final Block under = world.getHighestBlockAt(x, z);
      return under.isSolid(); // any block will do as long as it's solid, showing it loaded
    }
  }

  private void checkIfEnoughPlayers() {
    final int count = this.participants.size();
    if (count < this.min) {
      this.cancelTimer();
      return;
    }

    if (this.lobbyTimeManager != null) {
      return;
    }

    this.lobbyTimeManager = new LobbyTimeManager(this.manager);
    this.lobbyTimeManager.startTimer();
  }

  private void cancelTimer() {
    if (this.lobbyTimeManager != null) {
      this.lobbyTimeManager.cancelTimer();
      this.lobbyTimeManager = null;
    }
  }

  private void giveItems(final Player player, final boolean killer) {
    if (killer) {
      this.murderers.add(player);
      this.giveSpecialItems(player);
    } else {
      this.survivors.add(player);
      this.addCurrency(player, false);
    }
    this.giveEmptyAbility(player);
    this.giveLeaveItem(player);
  }

  private void giveLeaveItem(final Player player) {
    final Item.Builder builder = ItemFactory.createLeaveItem();
    final ItemStack stack = builder.build();
    final PlayerInventory inventory = player.getInventory();
    inventory.setItem(LEAVE_SLOT, stack);
  }

  private void giveEmptyAbility(final Player player) {
    final Item.Builder builder = ItemFactory.createEmptyAbility();
    final ItemStack stack = builder.build();
    final PlayerInventory inventory = player.getInventory();
    inventory.setItem(ABILITY_SLOT, stack);
  }

  private void clearInventory(final Player player) {
    final PlayerInventory inventory = player.getInventory();
    inventory.clear();
  }

  private void teleportPlayerToLobby(final Player player) {
    final GameSettings settings = this.manager.getSettings();
    final Lobby lobby = requireNonNull(settings.getLobby());
    final Location spawn = lobby.getLobbySpawn();
    player.teleport(spawn);
  }

  private void addCurrency(final Player player, final boolean killer) {
    final PreGameManager gameManager = this.getManager();
    final GameProperties properties = gameManager.getProperties();
    final int count =
        killer ? properties.getKillerStartingCurrency() : properties.getSurvivorStartingCurrency();
    final PlayerInventory inventory = player.getInventory();
    final ItemStack stack = ItemFactory.createCurrency(properties, 1);
    final int maxStackSize = stack.getMaxStackSize();
    final int start = killer ? KILLER_CURRENCY_SLOT : SURVIVOR_CURRENCY_SLOT;
    int remaining = count;
    int slot = start;
    while (remaining > 0 && slot < LEAVE_SLOT) {
      final int amount = Math.min(remaining, maxStackSize);
      final ItemStack currency = ItemFactory.createCurrency(properties, amount);
      currency.setAmount(amount);
      inventory.setItem(slot, currency);
      remaining -= amount;
      slot++;
    }
    if (remaining > 0) {
      final ItemStack overflow = ItemFactory.createCurrency(properties, remaining);
      overflow.setAmount(remaining);
      inventory.addItem(overflow);
    }
  }

  private void setResourcePack(final Player player) {
    final MurderRun plugin = this.manager.getPlugin();
    final ResourcePackProvider daemon = plugin.getProvider();
    final ResourcePackRequest request = daemon.getResourcePackRequest();
    ComponentUtils.sendPacksLegacy(player, request);
  }

  public boolean hasPlayer(final CommandSender player) {
    if (player instanceof final Player p) {
      return this.participants.contains(p);
    }
    return this.isLeader(player);
  }

  public synchronized void assignRoles() {
    final GameMode mode = this.manager.getMode();
    if (mode == GameMode.DEFAULT || mode == GameMode.FREEZE_TAG) {
      if (this.murderers.isEmpty()) {
        final int size = this.participants.size();
        if (size == 0) {
          return;
        }
        final int index = RandomUtils.generateInt(size);
        final Player random = Iterables.get(this.participants, index);
        final Component msg = Message.KILLER_ASSIGN.build();
        final String raw = ComponentUtils.serializeComponentToLegacyString(msg);
        this.setPlayerToMurderer(random);
        random.sendMessage(raw);
      }
    } else if (mode == GameMode.ONE_BOUNCE) {
      if (this.murderers.isEmpty()) { // assign roles by default
        final int size = this.participants.size();
        if (size == 0) {
          return;
        }
        final int index = RandomUtils.generateInt(size);
        final Player random = Iterables.get(this.participants, index);
        final Component msg = Message.SURVIVOR_ASSIGN.build();
        final String raw = ComponentUtils.serializeComponentToLegacyString(msg);
        random.sendMessage(raw);
        final List<Player> snapshot = new ArrayList<>(this.participants);
        for (final Player player : snapshot) {
          if (player.equals(random)) {
            continue;
          }
          this.setPlayerToMurderer(player);
        }
      }
    }
  }

  public boolean isEnoughPlayers() {
    final int current = this.getCurrentPlayerCount();
    return current >= 2;
  }

  public Collection<Player> getSurvivors() {
    return this.survivors;
  }

  public Collection<Player> getMurderers() {
    return this.murderers;
  }

  public Collection<Player> getParticipants() {
    return this.participants;
  }

  public int getMinimumPlayerCount() {
    return this.min;
  }

  public int getMaximumPlayerCount() {
    return this.max;
  }

  public int getCurrentPlayerCount() {
    return this.participants.size();
  }

  public boolean isQuickJoinable() {
    return this.quickJoinable;
  }

  public boolean isGameFull() {
    final int current = this.getCurrentPlayerCount() + this.pendingJoins.size();
    return current >= this.max;
  }

  public LobbyScoreboard getScoreboard() {
    return this.scoreboard;
  }

  public @Nullable LobbyTimeManager getLobbyTimeManager() {
    return this.lobbyTimeManager;
  }

  public CommandSender getLeader() {
    return this.leader;
  }

  public PreGameManager getManager() {
    return this.manager;
  }

  public boolean isLocked() {
    return this.locked;
  }

  public void lock() {
    this.locked = true;
  }

  public PlayerSelectionManager getSelectionManager() {
    return this.selectionManager;
  }
}
