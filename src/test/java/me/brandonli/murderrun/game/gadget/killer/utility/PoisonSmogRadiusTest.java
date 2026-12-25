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
package me.brandonli.murderrun.game.gadget.killer.utility;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class PoisonSmogRadiusTest {

  private static final Path SOURCE =
      Path.of("src/main/java/me/brandonli/murderrun/game/gadget/killer/utility/PoisonSmog.java");

  // GameProperties needs a running plugin, so the radius getter is checked in the source
  @Test
  void shouldReadItsOwnRadiusInsteadOfTheTrapSeekerRadius() throws IOException {
    final String source = Files.readString(SOURCE);

    final boolean ownRadius = source.contains("getPoisonSmogRadius()");
    final boolean trapSeekerRadius = source.contains("getTrapSeekerRadius()");
    assertTrue(ownRadius);
    assertFalse(trapSeekerRadius);
  }
}
