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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.UUID;
import me.brandonli.murderrun.RecordingStub;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

final class FreezeTagTrackerTest {

  private static final UUID UUID_ONE = UUID.fromString("00000000-0000-0000-0000-000000000001");

  private FreezeTagTracker tracker;
  private RecordingStub revivalTimer;
  private RecordingStub hologramTask;
  private RecordingStub display;

  @BeforeEach
  void setUp() {
    this.tracker = new FreezeTagTracker();
    this.revivalTimer = RecordingStub.create();
    this.hologramTask = RecordingStub.create();
    this.display = RecordingStub.create();
    this.track(UUID_ONE);
  }

  @Test
  void shouldDropTheDisplayFromTheMapWhenTheHologramIsCancelled() {
    this.tracker.cancelHologram(UUID_ONE);

    final TextDisplay remaining = this.tracker.getHologram(UUID_ONE);
    assertNull(remaining);
    assertEquals(List.of("remove"), this.display.getCalls());
    assertEquals(List.of("cancel"), this.hologramTask.getCalls());
  }

  @Test
  void shouldCancelTheRevivalTimerAndTheHologramWhenReleased() {
    this.tracker.release(UUID_ONE);

    final TextDisplay remaining = this.tracker.getHologram(UUID_ONE);
    assertNull(remaining);
    assertEquals(List.of("cancel"), this.revivalTimer.getCalls());
    assertEquals(List.of("cancel"), this.hologramTask.getCalls());
    assertEquals(List.of("remove"), this.display.getCalls());
  }

  @Test
  void shouldKeepTheHologramWhenOnlyTheRevivalTimerIsCancelled() {
    this.tracker.cancelRevivalTimer(UUID_ONE);

    final TextDisplay remaining = this.tracker.getHologram(UUID_ONE);
    assertNotNull(remaining);
    assertEquals(List.of("cancel"), this.revivalTimer.getCalls());
    assertEquals(List.of(), this.display.getCalls());
  }

  @Test
  void shouldRemoveEveryDisplayAndForgetThemOnClear() {
    this.tracker.clear();

    final TextDisplay remaining = this.tracker.getHologram(UUID_ONE);
    assertNull(remaining);
    assertEquals(List.of("cancel"), this.revivalTimer.getCalls());
    assertEquals(List.of("cancel"), this.hologramTask.getCalls());
    assertEquals(List.of("remove"), this.display.getCalls());
  }

  @Test
  void shouldNotTouchTheDisplayTwiceWhenReleasedAfterClear() {
    this.tracker.clear();
    this.tracker.release(UUID_ONE);

    assertEquals(List.of("remove"), this.display.getCalls());
  }

  private void track(final UUID uuid) {
    this.tracker.putRevivalTimer(uuid, this.revivalTimer.proxy(BukkitTask.class));
    this.tracker.putHologramTask(uuid, this.hologramTask.proxy(BukkitTask.class));
    this.tracker.putHologram(uuid, this.display.proxy(TextDisplay.class));
  }
}
