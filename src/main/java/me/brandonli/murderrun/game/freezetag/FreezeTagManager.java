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
package me.brandonli.murderrun.game.freezetag;

import static java.util.Objects.requireNonNull;
import static net.kyori.adventure.text.Component.empty;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.TextColor.color;

import java.util.UUID;
import me.brandonli.murderrun.game.Game;
import me.brandonli.murderrun.game.GameProperties;
import me.brandonli.murderrun.game.player.GamePlayer;
import me.brandonli.murderrun.game.player.GamePlayerManager;
import me.brandonli.murderrun.game.player.PlayerAudience;
import me.brandonli.murderrun.game.player.Survivor;
import me.brandonli.murderrun.game.player.death.DeathManager;
import me.brandonli.murderrun.game.scheduler.GameScheduler;
import me.brandonli.murderrun.game.scheduler.reference.NullReference;
import me.brandonli.murderrun.game.scheduler.reference.OnlinePlayerReference;
import me.brandonli.murderrun.locale.Message;
import net.citizensnpcs.api.npc.NPC;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class FreezeTagManager {

  private static final int TOTAL_BARS = 10;
  private static final int GRAY_COLOR = 0x444444;

  private final Game game;
  private final FreezeTagTracker tracker;
  private @Nullable BukkitTask reviveUpdateTask;

  public FreezeTagManager(final Game game) {
    this.game = game;
    this.tracker = new FreezeTagTracker();
    this.startReviveUpdateTask(game);
  }

  private void startReviveUpdateTask(final Game game) {
    final GameScheduler scheduler = game.getScheduler();
    final NullReference reference = NullReference.of();
    final GamePlayerManager manager = game.getPlayerManager();
    this.reviveUpdateTask = scheduler.scheduleRepeatedTask(
        () -> manager
            .getSurvivors()
            .filter(GamePlayer::isAlive)
            .map(p -> (Survivor) p)
            .filter(Survivor::isFrozen)
            .filter(s -> s.getRevivingPlayer() != null)
            .forEach(this::updateRevive),
        0L,
        20L,
        reference);
  }

  public void freezeSurvivor(final Survivor survivor) {
    if (survivor.isFrozen() || !survivor.isAlive()) {
      return;
    }

    survivor.setFrozen(true);
    survivor.setFrozenTime(System.currentTimeMillis());
    survivor.setGameMode(GameMode.SPECTATOR);
    survivor.setWalkSpeed(0f);
    survivor.setFlySpeed(0f);
    survivor.setAllowFlight(true);
    survivor.setGravity(false);
    survivor.setFreezeTicks(Integer.MAX_VALUE);

    final Component message = Message.FREEZE_TAG_FROZEN.build();
    final PlayerAudience provider = survivor.getAudience();
    provider.sendMessage(message);

    this.startRevivalTimer(survivor);
    this.startHologramTask(survivor);
  }

  private void unfreezeSurvivor(final Survivor survivor) {
    if (!survivor.isFrozen()) {
      return;
    }

    final UUID reviverId = survivor.getRevivingPlayer();

    this.resetFrozenState(survivor);
    survivor.setGameMode(GameMode.SURVIVAL);

    final UUID uuid = survivor.getUUID();
    this.cancelRevivalTimer(uuid);
    this.cancelHologramTask(uuid);
    this.destroyCorpse(survivor);

    final PlayerAudience survivorAudience = survivor.getAudience();
    survivorAudience.sendMessage(Message.FREEZE_TAG_REVIVED.build());
    if (reviverId != null) {
      final GamePlayerManager manager = this.game.getPlayerManager();
      final GamePlayer reviver = manager.getGamePlayer(reviverId);
      final PlayerAudience reviverAudience = reviver.getAudience();
      reviverAudience.sendMessage(Message.FREEZE_TAG_REVIVED_REVIVER.build());
      reviverAudience.showTitle(empty(), empty());
    }
  }

  private void startRevivalTimer(final Survivor survivor) {
    final UUID uuid = survivor.getUUID();
    this.cancelRevivalTimer(uuid);

    final GameProperties properties = this.game.getProperties();
    final int reviveTimer = properties.getFreezeTagReviveTimer();
    final GameScheduler scheduler = this.game.getScheduler();
    final OnlinePlayerReference reference = OnlinePlayerReference.of(survivor);

    final BukkitTask task = scheduler.scheduleTask(
        () -> {
          if (survivor.isFrozen()) {
            this.killFrozenSurvivor(survivor);
          }
        },
        reviveTimer,
        reference);

    this.tracker.putRevivalTimer(uuid, task);
  }

  private void destroyCorpse(final Survivor survivor) {
    final DeathManager deathManager = survivor.getDeathManager();
    deathManager.destroyCorpse();
  }

  public void releaseSurvivor(final UUID uuid) {
    this.tracker.release(uuid);
  }

  private void resetFrozenState(final Survivor survivor) {
    survivor.setFrozen(false);
    survivor.setRevivingPlayer(null);
    survivor.setReviveStartTime(0);
    survivor.setWalkSpeed(0.2f);
    survivor.setFlySpeed(0.1f);
    survivor.setGravity(true);
    survivor.setAllowFlight(false);
    survivor.setFreezeTicks(0);
  }

  public void releaseDepartingSurvivor(final GamePlayer gamePlayer) {
    final UUID uuid = gamePlayer.getUUID();
    this.releaseSurvivor(uuid);
    if (gamePlayer instanceof final Survivor survivor && survivor.isAlive()) {
      this.destroyCorpse(survivor);
      if (survivor.isFrozen()) {
        this.resetFrozenState(survivor);
      }
    }
  }

  private void killFrozenSurvivor(final Survivor survivor) {
    this.destroyCorpse(survivor);
    this.resetFrozenState(survivor);
    survivor.setAlive(false);
    survivor.setHealth(0);

    final Component message = Message.FREEZE_TAG_DIED.build();
    final PlayerAudience audience = survivor.getAudience();
    audience.sendMessage(message);

    final UUID uuid = survivor.getUUID();
    this.cancelRevivalTimer(uuid);
    this.cancelHologramTask(uuid);
  }

  private void cancelRevivalTimer(final UUID uuid) {
    this.tracker.cancelRevivalTimer(uuid);
  }

  private void startHologramTask(final Survivor survivor) {
    final UUID uuid = survivor.getUUID();
    this.cancelHologramTask(uuid);

    final Location location = requireNonNull(survivor.getDeathLocation());
    final World world = location.getWorld();
    final Location spawn = location.add(-1, 2, 0);
    final TextDisplay display = world.spawn(spawn, TextDisplay.class);
    display.setAlignment(TextDisplay.TextAlignment.CENTER);
    display.setBillboard(Display.Billboard.CENTER);
    display.setBackgroundColor(Color.fromRGB(0x000000));
    display.setSeeThrough(true);
    display.setLineWidth(Integer.MAX_VALUE);
    this.tracker.putHologram(uuid, display);

    final GameScheduler scheduler = this.game.getScheduler();
    final OnlinePlayerReference reference = OnlinePlayerReference.of(survivor);
    final BukkitTask task =
        scheduler.scheduleRepeatedTask(() -> this.updateHologram(survivor), 0L, 10L, reference);
    this.tracker.putHologramTask(uuid, task);
  }

  private void updateHologram(final Survivor survivor) {
    if (!survivor.isFrozen()) {
      return;
    }

    final GameProperties properties = this.game.getProperties();
    final int reviveTimerTicks = properties.getFreezeTagReviveTimer();
    final int reviveTimerSeconds = reviveTimerTicks / 20;
    final long frozenTime = survivor.getFrozenTime();
    final long currentTime = System.currentTimeMillis();
    final long elapsed = (currentTime - frozenTime) / 1000;
    final long remaining = reviveTimerSeconds - elapsed;
    if (remaining <= 0) {
      return;
    }

    final String raw = String.valueOf(remaining);
    final Component hologramText = Message.FREEZE_TAG_HOLOGRAM.build(raw);
    final UUID uuid = survivor.getUUID();
    final TextDisplay display = this.tracker.getHologram(uuid);
    if (display == null) {
      return;
    }
    display.text(hologramText);

    final Component timerText = Message.FREEZE_TAG_WAITING.build(raw);
    final PlayerAudience audience = survivor.getAudience();
    audience.setActionBar(timerText);
  }

  private void cancelHologramTask(final UUID uuid) {
    this.tracker.cancelHologram(uuid);
  }

  public void startRevive(final Survivor frozen, final Survivor reviver) {
    if (!frozen.isFrozen()) {
      return;
    }

    final UUID reviving = frozen.getRevivingPlayer();
    if (reviving != null) {
      return;
    }

    final UUID reviverId = reviver.getUUID();
    final long current = System.currentTimeMillis();
    frozen.setRevivingPlayer(reviverId);
    frozen.setReviveStartTime(current);

    final Component message = Message.FREEZE_TAG_REVIVING_START.build();
    final PlayerAudience reviverAudience = reviver.getAudience();
    final PlayerAudience frozenAudience = frozen.getAudience();
    frozenAudience.sendMessage(message);
    reviverAudience.sendMessage(message);
  }

  public void stopRevive(final Survivor frozen) {
    if (!frozen.isFrozen()) {
      return;
    }

    final UUID reviverId = frozen.getRevivingPlayer();
    if (reviverId == null) {
      return;
    }

    frozen.setRevivingPlayer(null);
    frozen.setReviveStartTime(0);

    final Component message = Message.FREEZE_TAG_REVIVING_STOPPED.build();
    final PlayerAudience frozenAudience = frozen.getAudience();
    frozenAudience.sendMessage(message);

    final GamePlayerManager manager = this.game.getPlayerManager();
    if (manager.checkPlayerExists(reviverId)) {
      final GamePlayer reviver = manager.getGamePlayer(reviverId);
      final PlayerAudience reviverAudience = reviver.getAudience();
      reviverAudience.sendMessage(message);
      reviverAudience.showTitle(empty(), empty());
    }
  }

  public void updateRevive(final Survivor frozen) {
    if (!frozen.isFrozen()) {
      return;
    }

    final UUID reviverId = frozen.getRevivingPlayer();
    if (reviverId == null) {
      return;
    }

    final GamePlayerManager manager = this.game.getPlayerManager();
    if (!manager.checkPlayerExists(reviverId)) {
      this.stopRevive(frozen);
      return;
    }

    final GamePlayer reviverPlayer = manager.getGamePlayer(reviverId);
    final Location location = reviverPlayer.getLocation();
    final boolean nearCorpse = this.isNearCorpse(location, frozen);
    final boolean isSneaking = reviverPlayer.isSneaking();
    final boolean frozenReviver =
        reviverPlayer instanceof final Survivor survivor && survivor.isFrozen();
    final boolean alive = reviverPlayer.isAlive();
    if (isReviveInterrupted(alive, frozenReviver, isSneaking, nearCorpse)) {
      this.stopRevive(frozen);
      return;
    }

    final GameProperties properties = this.game.getProperties();
    final int revivalTimeTicks = properties.getFreezeTagRevivalTime();
    final int revivalTimeSeconds = revivalTimeTicks / 20;
    final long reviveStart = frozen.getReviveStartTime();
    final long currentTime = System.currentTimeMillis();
    final long elapsed = (currentTime - reviveStart) / 1000;
    if (elapsed >= revivalTimeSeconds) {
      this.unfreezeSurvivor(frozen);
      return;
    }

    final Component bar = createProgressBar((double) elapsed, revivalTimeSeconds);
    final PlayerAudience frozenAudience = frozen.getAudience();
    final PlayerAudience reviverAudience = reviverPlayer.getAudience();
    frozenAudience.showTitle(empty(), bar);
    reviverAudience.showTitle(empty(), bar);
  }

  static boolean isReviveInterrupted(
      final boolean reviverAlive,
      final boolean reviverFrozen,
      final boolean sneaking,
      final boolean nearCorpse) {
    return !reviverAlive || reviverFrozen || !sneaking || !nearCorpse;
  }

  private static Component createProgressBar(
      final double elapsed, final double revivalTimeSeconds) {
    final double fraction = Math.min(1.0, Math.max(0.0, elapsed / revivalTimeSeconds));
    Component bar = empty();
    final int startR = 0xFF, startG = 0x00, startB = 0x00;
    final int endR = 0x00, endG = 0xFF, endB = 0x00;
    final int grayR = (GRAY_COLOR >> 16) & 0xFF;
    final int grayG = (GRAY_COLOR >> 8) & 0xFF;
    final int grayB = GRAY_COLOR & 0xFF;
    for (int i = 0; i < TOTAL_BARS; i++) {
      double blockFill = fraction * TOTAL_BARS - i;
      blockFill = Math.max(0.0, Math.min(1.0, blockFill));
      final double posT = (TOTAL_BARS == 1) ? 0.0 : (double) i / (double) (TOTAL_BARS - 1);
      final int baseR = (int) Math.round(startR + (endR - startR) * posT);
      final int baseG = (int) Math.round(startG + (endG - startG) * posT);
      final int baseB = (int) Math.round(startB + (endB - startB) * posT);
      final int r = (int) Math.round(grayR + (baseR - grayR) * blockFill);
      final int g = (int) Math.round(grayG + (baseG - grayG) * blockFill);
      final int b = (int) Math.round(grayB + (baseB - grayB) * blockFill);
      bar = bar.append(text("█").color(color(r, g, b)));
    }
    return bar;
  }

  public boolean isNearCorpse(final Location playerLoc, final Survivor frozen) {
    final DeathManager deathManager = frozen.getDeathManager();
    final NPC corpse = deathManager.getCorpse();
    if (corpse == null) {
      return false;
    }

    final Entity entity = corpse.getEntity();
    if (entity == null || entity.isDead()) {
      return false;
    }

    final Location corpseLoc = entity.getLocation();
    final World playerWorld = playerLoc.getWorld();
    final World corpseWorld = corpseLoc.getWorld();
    if (playerWorld == null || !playerWorld.equals(corpseWorld)) {
      return false;
    }

    final GameProperties properties = this.game.getProperties();
    final double reviveDistance = properties.getFreezeTagReviveRadius();
    final double reviveDistanceSquared = reviveDistance * reviveDistance;
    return playerLoc.distanceSquared(corpseLoc) <= reviveDistanceSquared;
  }

  public boolean checkAllSurvivorsFrozen() {
    final GamePlayerManager manager = this.game.getPlayerManager();
    return manager
        .getSurvivors()
        .filter(GamePlayer::isAlive)
        .allMatch(survivor -> ((Survivor) survivor).isFrozen());
  }

  public void shutdown() {
    this.tracker.clear();
    if (this.reviveUpdateTask != null) {
      this.reviveUpdateTask.cancel();
    }
  }

  public Game getGame() {
    return this.game;
  }
}
