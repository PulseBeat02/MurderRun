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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class FreezeTagManagerTest {

  private static final Path MANAGER =
      Path.of("src/main/java/me/brandonli/murderrun/game/freezetag/FreezeTagManager.java");
  private static final Path GAME_MANAGER =
      Path.of("src/main/java/me/brandonli/murderrun/game/lobby/GameManager.java");
  private static final Path LEAVE_EVENT =
      Path.of("src/main/java/me/brandonli/murderrun/game/map/event/GamePlayerLeaveEvent.java");

  private static final String KILL = "setHealth(";
  private static final String RELEASE = "releaseDepartingSurvivor(";

  @Test
  void shouldContinueTheReviveWhileTheReviverIsAliveSneakingAndNear() {
    final boolean interrupted = FreezeTagManager.isReviveInterrupted(true, false, true, true);

    assertFalse(interrupted);
  }

  @Test
  void shouldInterruptTheReviveWhenTheReviverIsDead() {
    final boolean interrupted = FreezeTagManager.isReviveInterrupted(false, false, true, true);

    assertTrue(interrupted);
  }

  @Test
  void shouldInterruptTheReviveWhenTheReviverIsFrozen() {
    final boolean interrupted = FreezeTagManager.isReviveInterrupted(true, true, true, true);

    assertTrue(interrupted);
  }

  @Test
  void shouldInterruptTheReviveWhenTheReviverStopsSneaking() {
    final boolean interrupted = FreezeTagManager.isReviveInterrupted(true, false, false, true);

    assertTrue(interrupted);
  }

  @Test
  void shouldInterruptTheReviveWhenTheReviverLeavesTheCorpse() {
    final boolean interrupted = FreezeTagManager.isReviveInterrupted(true, false, true, false);

    assertTrue(interrupted);
  }

  // the manager needs a running game, so the order of the calls is checked in the source
  @Test
  void shouldDestroyTheFreezeCorpseBeforeKillingAFrozenSurvivor() throws IOException {
    final String source = Files.readString(MANAGER);
    final int method = source.indexOf("private void killFrozenSurvivor(");

    final int destroy = source.indexOf("this.destroyCorpse(survivor);", method);
    final int kill = source.indexOf(KILL, method);
    assertTrue(method >= 0);
    assertTrue(destroy > method);
    assertTrue(destroy < kill);
  }

  @Test
  void shouldReleaseALeavingSurvivorBeforeTheLeaveCommandKillsThem() throws IOException {
    final String source = Files.readString(GAME_MANAGER);
    final int method = source.indexOf("public boolean leaveGame(");

    final int mark = source.indexOf("this.markLeaving(game, player);", method);
    final int kill = source.indexOf(KILL, method);
    final int release = source.indexOf(RELEASE);
    assertTrue(mark > method);
    assertTrue(mark < kill);
    assertTrue(release >= 0);
  }

  @Test
  void shouldResetFrozenStateWhenReleasingAFrozenDepartingSurvivor() throws IOException {
    final String source = Files.readString(MANAGER);
    final int releaseMethod = source.indexOf("public void releaseDepartingSurvivor(");
    final int resetCall = source.indexOf("this.resetFrozenState(survivor);", releaseMethod);
    assertTrue(releaseMethod >= 0);
    assertTrue(resetCall > releaseMethod);
  }

  @Test
  void shouldReleaseAQuittingSurvivorBeforeTheQuitKillsThem() throws IOException {
    final String source = Files.readString(LEAVE_EVENT);

    final int release = source.indexOf(RELEASE);
    final int kill = source.indexOf(KILL);
    assertTrue(release >= 0);
    assertTrue(release < kill);
  }
}
