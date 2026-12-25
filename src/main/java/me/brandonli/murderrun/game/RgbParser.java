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

import com.google.common.base.Splitter;
import java.awt.Color;
import java.util.List;

final class RgbParser {

  private static final Splitter COMMA_SPLITTER = Splitter.on(',').trimResults();

  private RgbParser() {
    throw new UnsupportedOperationException("Utility class cannot be instantiated!");
  }

  static Color parse(final String key, final String value) {
    final List<String> split = COMMA_SPLITTER.splitToList(value);
    if (split.size() != 3) {
      final String msg = "Invalid color format for key: %s".formatted(key);
      throw new AssertionError(msg);
    }
    final int r = Integer.parseInt(split.get(0));
    final int g = Integer.parseInt(split.get(1));
    final int b = Integer.parseInt(split.get(2));
    return new Color(r, g, b);
  }
}
