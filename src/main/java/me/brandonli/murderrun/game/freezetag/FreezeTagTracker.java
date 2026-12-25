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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.checkerframework.checker.nullness.qual.Nullable;

final class FreezeTagTracker {

  private final Map<UUID, BukkitTask> revivalTimers;
  private final Map<UUID, BukkitTask> hologramTasks;
  private final Map<UUID, TextDisplay> holograms;

  FreezeTagTracker() {
    this.revivalTimers = new ConcurrentHashMap<>();
    this.hologramTasks = new ConcurrentHashMap<>();
    this.holograms = new ConcurrentHashMap<>();
  }

  void putRevivalTimer(final UUID uuid, final BukkitTask task) {
    this.revivalTimers.put(uuid, task);
  }

  void putHologram(final UUID uuid, final TextDisplay display) {
    this.holograms.put(uuid, display);
  }

  void putHologramTask(final UUID uuid, final BukkitTask task) {
    this.hologramTasks.put(uuid, task);
  }

  @Nullable
  TextDisplay getHologram(final UUID uuid) {
    return this.holograms.get(uuid);
  }

  void cancelRevivalTimer(final UUID uuid) {
    final BukkitTask task = this.revivalTimers.remove(uuid);
    if (task != null) {
      task.cancel();
    }
  }

  void cancelHologram(final UUID uuid) {
    final BukkitTask task = this.hologramTasks.remove(uuid);
    if (task != null) {
      task.cancel();
    }

    final TextDisplay display = this.holograms.remove(uuid);
    if (display != null) {
      display.remove();
    }
  }

  void release(final UUID uuid) {
    this.cancelRevivalTimer(uuid);
    this.cancelHologram(uuid);
  }

  void clear() {
    this.revivalTimers.values().forEach(BukkitTask::cancel);
    this.revivalTimers.clear();
    this.hologramTasks.values().forEach(BukkitTask::cancel);
    this.hologramTasks.clear();
    this.holograms.values().forEach(Entity::remove);
    this.holograms.clear();
  }
}
