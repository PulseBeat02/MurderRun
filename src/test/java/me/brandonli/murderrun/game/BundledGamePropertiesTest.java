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
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class BundledGamePropertiesTest {

  @ParameterizedTest
  @ValueSource(
      strings = {"/default.game.properties", "/freeze_tag.game.properties", "/one_bounce.game.properties"})
  void shouldUseTheCorrectIceSpiritSound(final String resource) throws IOException {
    final Properties properties = this.load(resource);

    final String sound = properties.getProperty("ice_spirit.sound");

    assertEquals("entity.zombie.ambient", sound);
  }

  private Properties load(final String resource) throws IOException {
    final Properties properties = new Properties();
    try (final InputStream stream = BundledGamePropertiesTest.class.getResourceAsStream(resource)) {
      assertNotNull(stream);
      properties.load(stream);
    }
    return properties;
  }
}
