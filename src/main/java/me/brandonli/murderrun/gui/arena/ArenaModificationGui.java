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
package me.brandonli.murderrun.gui.arena;

import static java.util.Objects.requireNonNull;
import static net.kyori.adventure.text.Component.empty;

import dev.triumphteam.gui.components.InteractionModifier;
import dev.triumphteam.gui.components.util.GuiFiller;
import dev.triumphteam.gui.guis.GuiItem;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import me.brandonli.murderrun.MurderRun;
import me.brandonli.murderrun.game.arena.ArenaManager;
import me.brandonli.murderrun.game.arena.drops.TerrainDropAnalyzer;
import me.brandonli.murderrun.gui.PatternGui;
import me.brandonli.murderrun.locale.AudienceProvider;
import me.brandonli.murderrun.locale.Message;
import me.brandonli.murderrun.locale.PaperAudiences;
import me.brandonli.murderrun.utils.ComponentUtils;
import me.brandonli.murderrun.utils.IOUtils;
import me.brandonli.murderrun.utils.PDCUtils;
import me.brandonli.murderrun.utils.item.Item;
import me.brandonli.murderrun.utils.item.ItemFactory;
import me.brandonli.murderrun.utils.map.MapUtils;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.checkerframework.checker.initialization.qual.UnderInitialization;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class ArenaModificationGui extends PatternGui implements Listener {

  private static final List<String> CREATE_ARENA_PATTERN =
      List.of("111111111", "123451161", "111111111", "111171111");

  private final MurderRun plugin;
  private final Player watcher;
  private final Audience audience;
  private final boolean editMode;
  private final AtomicInteger currentMode;
  private final String originalName;

  private WandListener listener;
  private final ArenaCreation creation;
  private final AtomicReference<InputState> state;

  enum InputState {
    IDLE,
    NAME,
    BREAKS,
    ITEMS
  }

  public ArenaModificationGui(
      final MurderRun plugin, final Player watcher, final boolean editMode) {
    this(
        plugin,
        watcher,
        "None",
        watcher.getLocation(),
        watcher.getLocation(),
        watcher.getLocation(),
        watcher.getLocation(),
        ConcurrentHashMap.newKeySet(),
        editMode);
  }

  @SuppressWarnings("initialization.fields.uninitialized")
  public ArenaModificationGui(
      final MurderRun plugin,
      final Player watcher,
      final String arenaName,
      final Location spawn,
      final Location truck,
      final Location first,
      final Location second,
      final Collection<Location> itemLocations,
      final boolean editMode) {
    super(Message.CREATE_ARENA_GUI_TITLE.build(), 4, InteractionModifier.VALUES);
    final UUID uuid = watcher.getUniqueId();
    this.originalName = arenaName;
    this.audience = this.getAudience(plugin, watcher);
    this.plugin = plugin;
    this.watcher = watcher;
    this.state = new AtomicReference<>(InputState.IDLE);
    this.editMode = editMode;
    this.currentMode = new AtomicInteger(0);
    if (!editMode) {
      final ArenaCreationManager manager = plugin.getArenaCreationManager();
      final Map<UUID, ArenaCreation> arenas = manager.getArenas();
      if (!arenas.containsKey(uuid)) {
        manager.addArena(uuid, arenaName, spawn, truck, first, second, itemLocations);
      }
      this.creation = requireNonNull(arenas.get(uuid));
    } else {
      this.creation = new ArenaCreation(arenaName, spawn, truck, first, second, itemLocations);
    }
  }

  public void registerEvents() {
    final MurderRun plugin = requireNonNull(this.plugin);
    final Server server = plugin.getServer();
    final PluginManager manager = server.getPluginManager();
    final Collection<Location> locations = this.creation.getItemLocations();
    this.listener = new WandListener(
        this.plugin, this.watcher, locations, this::removeItemLocation, this::addItemLocation);
    this.listener.registerEvents();
    this.listener.runScheduledTask();
    manager.registerEvents(this, this.plugin);
  }

  private Audience getAudience(
      @UnderInitialization ArenaModificationGui this,
      final MurderRun plugin,
      final HumanEntity watcher) {
    final AudienceProvider provider = plugin.getAudience();
    final PaperAudiences audiences = provider.retrieve();
    final UUID uuid = watcher.getUniqueId();
    return audiences.player(uuid);
  }

  @Override
  public void update() {
    super.update();
    this.createPane();
    this.setCloseGuiAction(this::onInventoryClose);
    this.popularize(CREATE_ARENA_PATTERN);
  }

  public void addItemLocation(final Player sender, final Location location) {
    if (!sender.equals(this.watcher)) {
      return;
    }

    final Block block = location.getBlock();
    final Location blockLoc = block.getLocation();
    final Collection<Location> locations = this.creation.getItemLocations();
    locations.add(blockLoc);

    final Component msg = ComponentUtils.createLocationComponent(Message.ARENA_ITEM_ADD, blockLoc);
    this.audience.sendMessage(msg);
  }

  public void removeItemLocation(final Player sender, final Location location) {
    if (!sender.equals(this.watcher)) {
      return;
    }

    final Block block = location.getBlock();
    final Location blockLoc = block.getLocation();
    final Collection<Location> locations = this.creation.getItemLocations();
    if (locations.remove(blockLoc)) {
      final Component msg =
          ComponentUtils.createLocationComponent(Message.ARENA_ITEM_REMOVE, blockLoc);
      this.audience.sendMessage(msg);
    } else {
      final Component err = Message.ARENA_ITEM_REMOVE_ERROR.build();
      this.audience.sendMessage(err);
    }
  }

  private void createPane() {
    final GuiFiller filler = this.getFiller();
    filler.fill(new GuiItem(Item.AIR_STACK));
    this.map('1', this.createBorderStack());
    this.map('2', this.createEditNameStack());
    this.map('3', this.createEditSpawnStack());
    this.map('4', this.createWandStack());
    this.map('5', this.createDeleteStack());
    this.map('6', this.createApplyStack());
    this.map('7', this.createCloseStack());
  }

  private void onInventoryClose(final InventoryCloseEvent event) {
    if (this.state.get() != InputState.IDLE) {
      return;
    }
    this.unregisterEvents();
  }

  @EventHandler(priority = EventPriority.LOWEST)
  public void onPlayerQuit(final PlayerQuitEvent event) {
    final Player player = event.getPlayer();
    if (!player.equals(this.watcher)) {
      return;
    }

    this.state.set(InputState.IDLE);
    this.unregisterEvents();
  }

  private void unregisterEvents() {
    HandlerList.unregisterAll(this);
    this.listener.unregister();
  }

  @EventHandler(priority = EventPriority.LOWEST)
  public void onPlayerChat(final AsyncChatEvent event) {
    final Player player = event.getPlayer();
    if (!player.equals(this.watcher)) {
      return;
    }

    final InputState current = this.state.get();
    if (current == InputState.IDLE) {
      return;
    }
    event.setCancelled(true);

    final Component component = event.message();
    final String msg = ComponentUtils.serializeComponentToPlain(component);
    final String upper = msg.toUpperCase(Locale.getDefault());
    switch (current) {
      case BREAKS -> {
        if (upper.equals("SKIP")) {
          final Location location = player.getLocation();
          this.sendProperMessage(location, true);
        }
      }
      case ITEMS -> {
        if (upper.equals("DONE")) {
          this.state.set(InputState.IDLE);
          this.showAsync();
        }
      }
      case NAME -> {
        this.creation.setArenaName(msg);
        this.state.set(InputState.IDLE);
        this.showAsync();
      }
      case IDLE -> {}
    }
  }

  private void showAsync() {
    final BukkitScheduler scheduler = Bukkit.getScheduler();
    final Future<?> _ = scheduler.callSyncMethod(this.plugin, () -> {
      this.update();
      this.open(this.watcher);
      return null;
    });
  }

  @EventHandler(priority = EventPriority.LOWEST)
  public void onPlayerInteract(final BlockBreakEvent event) {
    final Player player = event.getPlayer();
    if (!player.equals(this.watcher)) {
      return;
    }

    if (this.state.get() != InputState.BREAKS) {
      return;
    }
    event.setCancelled(true);

    final Block block = event.getBlock();
    final Location location = block.getLocation();
    this.sendProperMessage(location, false);
  }

  private GuiItem createWandStack() {
    return new GuiItem(
        Item.builder(Material.ANVIL)
            .name(Message.CREATE_ARENA_GUI_WAND_DISPLAY.build())
            .lore(Message.CREATE_ARENA_GUI_WAND_LORE.build())
            .build(),
        this::giveWandStack);
  }

  private void giveWandStack(final InventoryClickEvent event) {
    this.state.set(InputState.ITEMS);
    this.watcher.closeInventory();

    final Player player = (Player) this.watcher;
    final PlayerInventory inventory = player.getInventory();
    final ItemStack stack = ItemFactory.createItemLocationWand();
    inventory.addItem(stack);

    final Component msg = Message.CREATE_ARENA_GUI_WAND.build();
    this.audience.sendMessage(msg);
  }

  private GuiItem createCloseStack() {
    return new GuiItem(
        Item.builder(Material.BARRIER).name(Message.SHOP_GUI_CANCEL.build()).build(),
        event -> this.close(this.watcher));
  }

  private GuiItem createApplyStack() {
    return new GuiItem(
        Item.builder(Material.GREEN_WOOL)
            .name(Message.CREATE_ARENA_GUI_APPLY.build())
            .build(),
        this::createNewArena);
  }

  private void createNewArena(final InventoryClickEvent event) {
    final String name = this.creation.getArenaName();
    if (name.isEmpty() || name.equals("None")) {
      final Component msg = Message.ARENA_NAME_ERROR.build();
      this.audience.sendMessage(msg);
      return;
    }

    if (!IOUtils.isSafeFileName(name)) {
      final Component msg = Message.ARENA_NAME_INVALID.build();
      this.audience.sendMessage(msg);
      return;
    }

    final ArenaManager arenaManager = this.plugin.getArenaManager();
    if (!name.equals(this.originalName) && arenaManager.getArena(name) != null) {
      final Component msg = Message.ARENA_NAME_EXISTS.build();
      this.audience.sendMessage(msg);
      return;
    }

    this.watcher.closeInventory();
    this.clearWands();

    final Component loadMsg = Message.ARENA_CREATE_LOAD.build();
    this.audience.sendMessage(loadMsg);

    final Location first = this.creation.getFirst();
    final Location second = this.creation.getSecond();
    final Location spawn = this.creation.getSpawn();
    final Location truck = this.creation.getTruck();
    final Collection<Location> locations = this.creation.getItemLocations();
    final Location[] corners = {first, second};
    final Location[] drops = locations.toArray(new Location[0]);

    final CompletableFuture<Location[]> future;
    if (drops.length == 0) {
      final TerrainDropAnalyzer analyzer = new TerrainDropAnalyzer(this.plugin, corners, spawn);
      future = analyzer.getRandomDrops();
    } else {
      future = CompletableFuture.completedFuture(drops);
    }

    final Location actual = MapUtils.getSafeSpawn(spawn);
    final CompletableFuture<Boolean> saved =
        future.thenApply(items -> this.saveArena(name, corners, items, actual, truck));
    final CompletableFuture<Boolean> _ = saved.whenComplete(this::finishSave);
  }

  private boolean saveArena(
      final String name,
      final Location[] corners,
      final Location[] items,
      final Location spawn,
      final Location truck) {
    final ArenaManager manager = this.plugin.getArenaManager();
    final boolean added = manager.addArena(name, corners, items, spawn, truck);
    if (!added) {
      return false;
    }

    if (!name.equals(this.originalName)) {
      manager.removeArena(this.originalName);
    }

    this.plugin.updatePluginData();
    return true;
  }

  private void finishSave(final @Nullable Boolean saved, final @Nullable Throwable throwable) {
    if (throwable != null) {
      final Logger logger = this.plugin.getLogger();
      logger.log(Level.SEVERE, "Could not save the arena.", throwable);
    }

    if (throwable != null || !Boolean.TRUE.equals(saved)) {
      final Component error = Message.ARENA_SAVE_ERROR.build();
      this.audience.sendMessage(error);
      return;
    }

    if (!this.editMode) {
      final ArenaCreationManager manager = this.plugin.getArenaCreationManager();
      final UUID uuid = this.watcher.getUniqueId();
      manager.removeArena(uuid);
    }

    final Component built = Message.ARENA_BUILT.build();
    this.audience.sendMessage(built);
  }

  private void clearWands() {
    final Player player = (Player) this.watcher;
    final PlayerInventory inv = player.getInventory();
    final @Nullable ItemStack[] contents = inv.getContents();
    for (final ItemStack item : contents) {
      if (item == null) {
        continue;
      }
      if (PDCUtils.isWand(item)) {
        inv.remove(item);
      }
    }
  }

  private GuiItem createDeleteStack() {
    if (this.editMode) {
      return new GuiItem(
          Item.builder(Material.RED_WOOL)
              .name(Message.CREATE_ARENA_GUI_DELETE.build())
              .build(),
          this::deleteAndCreateArena);
    } else {
      return this.createBorderStack();
    }
  }

  private void sendProperMessage(final Location location, final boolean skip) {
    final int current = this.currentMode.get();
    if (!skip) {
      switch (current) {
        case 0 -> this.creation.setFirst(location);
        case 1 -> this.creation.setSecond(location);
        case 2 -> this.creation.setTruck(location);
        case 3 -> this.creation.setSpawn(location);
        default -> throw new IllegalStateException();
      }
    }

    switch (current) {
      case 0 -> this.audience.sendMessage(Message.CREATE_ARENA_GUI_EDIT_SECOND.build());
      case 1 -> this.audience.sendMessage(Message.CREATE_ARENA_GUI_EDIT_TRUCK.build());
      case 2 -> this.audience.sendMessage(Message.CREATE_ARENA_GUI_EDIT_SPAWN.build());
      case 3 -> {
        this.state.set(InputState.IDLE);
        this.showAsync();
      }
      default -> throw new IllegalStateException();
    }

    this.currentMode.incrementAndGet();
  }

  private void deleteAndCreateArena(final InventoryClickEvent event) {
    final ArenaManager manager = this.plugin.getArenaManager();
    manager.removeArena(this.originalName);
    this.watcher.closeInventory();
    final Component msg = Message.ARENA_REMOVE.build(this.originalName);
    this.audience.sendMessage(msg);
  }

  private GuiItem createEditSpawnStack() {
    final Location first = this.creation.getFirst();
    final Location second = this.creation.getSecond();
    final Location spawn = this.creation.getSpawn();
    final Location truck = this.creation.getTruck();
    final Component title = Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_DISPLAY.build();
    final Component tooltip = Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_LORE1.build();
    final Component space = empty();
    final Component spawnMsg = ComponentUtils.createLocationComponent(
        Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_LORE2, spawn);
    final Component truckMsg = ComponentUtils.createLocationComponent(
        Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_LORE3, truck);
    final Component firstMsg = ComponentUtils.createLocationComponent(
        Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_LORE4, first);
    final Component secondMsg = ComponentUtils.createLocationComponent(
        Message.CREATE_ARENA_GUI_EDIT_LOCATIONS_LORE5, second);
    final List<Component> lore = List.of(tooltip, space, spawnMsg, truckMsg, firstMsg, secondMsg);
    return new GuiItem(
        Item.builder(Material.ANVIL).name(title).lore(lore).build(), this::listenForBlockBreak);
  }

  private void listenForBlockBreak(final InventoryClickEvent event) {
    this.currentMode.set(0);
    this.state.set(InputState.BREAKS);
    this.watcher.closeInventory();
    final Component msg = Message.CREATE_ARENA_GUI_EDIT_FIRST.build();
    this.audience.sendMessage(msg);
  }

  private GuiItem createEditNameStack() {
    final String name = this.creation.getArenaName();
    return new GuiItem(
        Item.builder(Material.ANVIL)
            .name(Message.CREATE_ARENA_GUI_EDIT_NAME_DISPLAY.build(name))
            .lore(Message.CREATE_ARENA_GUI_EDIT_NAME_LORE.build())
            .build(),
        this::listenForMessage);
  }

  private void listenForMessage(final InventoryClickEvent event) {
    this.state.set(InputState.NAME);
    this.watcher.closeInventory();
    final Component msg = Message.CREATE_ARENA_GUI_EDIT_NAME.build();
    this.audience.sendMessage(msg);
  }

  private GuiItem createBorderStack() {
    return new GuiItem(
        Item.builder(Material.GRAY_STAINED_GLASS_PANE).name(empty()).build());
  }
}
