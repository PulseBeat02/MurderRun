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

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class BundledGamePropertiesTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/default.game.properties",
        "/freeze_tag.game.properties",
        "/one_bounce.game.properties"
      })
  void shouldUseTheCorrectIceSpiritSound(final String resource) throws IOException {
    final Properties properties = this.load(resource);

    final String sound = properties.getProperty("ice_spirit.sound");

    assertEquals("entity.zombie.ambient", sound);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/default.game.properties",
        "/freeze_tag.game.properties",
        "/one_bounce.game.properties"
      })
  void shouldNotShipTheUnusedKillerRewindSound(final String resource) throws IOException {
    final Properties properties = this.load(resource);

    final boolean present = properties.containsKey("killer_rewind.sound");

    assertFalse(present);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/default.game.properties",
        "/freeze_tag.game.properties",
        "/one_bounce.game.properties"
      })
  void shouldShipThePoisonSmogRadius(final String resource) throws IOException {
    final Properties properties = this.load(resource);

    final String radius = properties.getProperty("poison_smog.radius");

    assertEquals("10.0", radius);
  }

  @Test
  void shouldShareOneGamePropertiesInstancePerMode() throws IOException {
    final String source =
        Files.readString(Path.of("src/main/java/me/brandonli/murderrun/game/GameMode.java"));

    final boolean shared = source.contains("GameProperties.DEFAULT")
        && source.contains("GameProperties.ONE_BOUNCE")
        && source.contains("GameProperties.FREEZE_TAG");
    final boolean duplicated = source.contains("new GameProperties(");

    assertTrue(shared);
    assertFalse(duplicated);
  }

  private Properties load(final String resource) throws IOException {
    final Properties properties = new Properties();
    final String message = "Resource %s must exist!".formatted(resource);
    try (final InputStream stream =
        requireNonNull(BundledGamePropertiesTest.class.getResourceAsStream(resource), message)) {
      properties.load(stream);
    }
    return properties;
  }
}
