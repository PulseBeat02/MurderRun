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
package me.brandonli.murderrun.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.Color;
import org.junit.jupiter.api.Test;

final class RgbParserTest {

  @Test
  void shouldParseAColorWithoutSpaces() {
    final Color color = RgbParser.parse("spawn.color", "255,128,0");

    assertEquals(new Color(255, 128, 0), color);
  }

  @Test
  void shouldParseAColorWithSpacesAfterTheCommas() {
    final Color color = RgbParser.parse("spawn.color", "255, 255, 0");

    assertEquals(new Color(255, 255, 0), color);
  }

  @Test
  void shouldRejectAColorWithTheWrongNumberOfParts() {
    final AssertionError error =
        assertThrows(AssertionError.class, () -> RgbParser.parse("spawn.color", "255, 255"));

    final String message = error.getMessage();
    assertEquals("Invalid color format for key: spawn.color", message);
  }
}
