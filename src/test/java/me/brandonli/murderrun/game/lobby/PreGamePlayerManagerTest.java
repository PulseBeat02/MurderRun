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
package me.brandonli.murderrun.game.lobby;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

final class PreGamePlayerManagerTest {

  private static final int MAXIMUM_PLAYERS = 2;

  private static final Path SOURCE =
      Path.of("src/main/java/me/brandonli/murderrun/game/lobby/PreGamePlayerManager.java");

  @Test
  void shouldIgnoreARoleChangeForAPlayerOutsideTheLobby() {
    final PreGamePlayerManager manager = this.createManager();
    final Player stranger = this.stub(Player.class);

    manager.setPlayerToMurderer(stranger);
    manager.setPlayerToInnocent(stranger);

    final Collection<Player> murderers = manager.getMurderers();
    final Collection<Player> survivors = manager.getSurvivors();
    final Collection<Player> participants = manager.getParticipants();
    assertTrue(murderers.isEmpty());
    assertTrue(survivors.isEmpty());
    assertTrue(participants.isEmpty());
  }

  @Test
  void shouldBeFullWhenMoreParticipantsThanTheMaximumJoined() {
    final PreGamePlayerManager manager = this.createManager();
    final Collection<Player> participants = manager.getParticipants();
    participants.add(this.stub(Player.class));
    participants.add(this.stub(Player.class));
    participants.add(this.stub(Player.class));

    final boolean full = manager.isGameFull();

    assertTrue(full);
  }

  @Test
  void shouldNotBeFullBelowTheMaximum() {
    final PreGamePlayerManager manager = this.createManager();
    final Collection<Player> participants = manager.getParticipants();
    participants.add(this.stub(Player.class));

    final boolean full = manager.isGameFull();

    assertFalse(full);
  }

  @Test
  void shouldCancelThePreviousExpirationTimerWhenStartingANewOne() {
    final ServerMock server = MockBukkit.mock();
    try {
      final PreGamePlayerManager manager = this.createManager();
      final Plugin plugin = MockBukkit.createMockPlugin();

      manager.startExpirationTimer(plugin);
      manager.startExpirationTimer(plugin);

      assertEquals(1, this.countActiveTasks(server));
    } finally {
      MockBukkit.unmock();
    }
  }

  @Test
  void shouldStopTheExpirationTimerWhenItIsCancelled() {
    final ServerMock server = MockBukkit.mock();
    try {
      final PreGamePlayerManager manager = this.createManager();
      final Plugin plugin = MockBukkit.createMockPlugin();
      manager.startExpirationTimer(plugin);

      manager.cancelExpirationTimer();
      manager.cancelExpirationTimer();

      assertEquals(0, this.countActiveTasks(server));
    } finally {
      MockBukkit.unmock();
    }
  }

  // shutdown needs an initialized lobby, so the calls are checked in the source
  @Test
  void shouldCancelTheExpirationTimerOnShutdown() throws IOException {
    final String source = Files.readString(SOURCE);

    final String shutdown = this.extractMethod(source, "public void shutdown()");
    assertTrue(shutdown.contains("this.cancelExpirationTimer();"));
  }

  @Test
  void shouldCancelTheExpirationTimerWhenAPendingJoinCompletes() throws IOException {
    final String source = Files.readString(SOURCE);

    final String run = this.extractMethod(source, "public void run()");
    assertTrue(run.contains("PreGamePlayerManager.this.cancelExpirationTimer();"));
  }

  private int countActiveTasks(final ServerMock server) {
    final BukkitScheduler scheduler = server.getScheduler();
    final List<BukkitTask> pending = scheduler.getPendingTasks();
    return (int) pending.stream().filter(task -> !task.isCancelled()).count();
  }

  private String extractMethod(final String source, final String signature) {
    final String normalized = source.replace("\r\n", "\n");
    final int start = normalized.indexOf(signature);
    assertTrue(start >= 0);
    final int end = normalized.indexOf("\n  }\n", start);
    assertTrue(end >= 0);
    return normalized.substring(start, end);
  }

  // the pre-game manager is never reached by these tests
  @SuppressWarnings("nullness")
  private PreGamePlayerManager createManager() {
    final CommandSender leader = this.stub(CommandSender.class);
    return new PreGamePlayerManager(null, leader, 1, MAXIMUM_PLAYERS, false);
  }

  private <Type> Type stub(final Class<Type> type) {
    final ClassLoader loader = type.getClassLoader();
    final Class<?>[] interfaces = new Class<?>[] {type};
    final Object proxy = Proxy.newProxyInstance(loader, interfaces, new StubHandler());
    return type.cast(proxy);
  }

  private static final class StubHandler implements InvocationHandler {

    @Override
    public Object invoke(
        final Object proxy, final Method method, final Object @Nullable [] arguments) {
      final String name = method.getName();
      if (name.equals("hashCode")) {
        return System.identityHashCode(proxy);
      }

      if (name.equals("equals")) {
        final Object[] parameters = requireNonNull(arguments);
        return proxy == parameters[0];
      }

      throw new UnsupportedOperationException(name);
    }
  }
}
