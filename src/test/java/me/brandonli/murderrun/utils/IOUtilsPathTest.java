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
package me.brandonli.murderrun.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class IOUtilsPathTest {

  private static final Path FOLDER = Path.of("schematics", "arenas");

  @Test
  void shouldKeepNamesWithSpacesAndNonLatinLetters() {
    final Path spaced = IOUtils.resolveChild(FOLDER, "Old Mill");
    final Path unicode = IOUtils.resolveChild(FOLDER, "竞技场");

    assertEquals(FOLDER.resolve("Old Mill"), spaced);
    assertEquals(FOLDER.resolve("竞技场"), unicode);
  }

  @Test
  void shouldRejectATraversalName() {
    assertThrows(
        IllegalArgumentException.class, () -> IOUtils.resolveChild(FOLDER, "../../config.yml"));
  }

  @Test
  void shouldRejectANestedName() {
    assertThrows(IllegalArgumentException.class, () -> IOUtils.resolveChild(FOLDER, "a/b"));
  }

  @Test
  void shouldRejectTheFolderItself() {
    assertThrows(IllegalArgumentException.class, () -> IOUtils.resolveChild(FOLDER, ".."));
  }

  @Test
  void shouldAcceptAPlainName() {
    final boolean safe = IOUtils.isSafeFileName("Old Mill");

    assertTrue(safe);
  }

  @Test
  void shouldRejectUnsafeNames() {
    assertFalse(IOUtils.isSafeFileName("../../config.yml"));
    assertFalse(IOUtils.isSafeFileName("a/b"));
    assertFalse(IOUtils.isSafeFileName("a\\b"));
    assertFalse(IOUtils.isSafeFileName(".."));
    assertFalse(IOUtils.isSafeFileName(""));
  }
}
