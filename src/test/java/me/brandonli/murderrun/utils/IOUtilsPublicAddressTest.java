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

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

final class IOUtilsPublicAddressTest {

  private static final String FALLBACK = "localhost";

  private final CountDownLatch release = new CountDownLatch(1);

  private @Nullable HttpServer server;

  @AfterEach
  void tearDown() {
    this.release.countDown();
    if (this.server != null) {
      this.server.stop(0);
    }
  }

  @Test
  void shouldTrimTheAddressOfAnIpv4Response() throws IOException {
    final URI uri = this.serve(200, "1.2.3.4\n");

    final String address = IOUtils.getPublicIPAddress0(uri);

    assertEquals("1.2.3.4", address);
  }

  @Test
  void shouldBracketAnIpv6Response() throws IOException {
    final URI uri = this.serve(200, "2001:db8::1\n");

    final String address = IOUtils.getPublicIPAddress0(uri);

    assertEquals("[2001:db8::1]", address);
  }

  @Test
  void shouldFallBackWhenTheBodyIsNotAnAddress() throws IOException {
    final URI uri = this.serve(200, "<html>captive portal</html>");

    final String address = IOUtils.getPublicIPAddress0(uri);

    assertEquals(FALLBACK, address);
  }

  @Test
  void shouldFallBackOnAServerError() throws IOException {
    final URI uri = this.serve(500, "1.2.3.4\n");

    final String address = IOUtils.getPublicIPAddress0(uri);

    assertEquals(FALLBACK, address);
  }

  @Test
  void shouldFallBackWithoutInterruptingWhenNothingListens() throws IOException {
    final int port = this.findClosedPort();
    final URI uri = URI.create("http://127.0.0.1:%d/".formatted(port));

    final String address = IOUtils.getPublicIPAddress0(uri);
    final boolean interrupted = Thread.currentThread().isInterrupted();

    assertEquals(FALLBACK, address);
    assertFalse(interrupted);
  }

  @Test
  void shouldFallBackWhenTheServerStalls() throws IOException {
    final HttpServer created = this.createServer();
    this.server = created;
    created.createContext("/", exchange -> {
      try {
        this.release.await(30, TimeUnit.SECONDS);
      } catch (final InterruptedException exception) {
        Thread.currentThread().interrupt();
      }
      exchange.close();
    });
    created.start();
    final URI uri = this.uriOf(created);

    final String address = IOUtils.getPublicIPAddress0(uri);
    final boolean interrupted = Thread.currentThread().isInterrupted();

    assertEquals(FALLBACK, address);
    assertFalse(interrupted);
  }

  private URI serve(final int status, final String body) throws IOException {
    final HttpServer created = this.createServer();
    this.server = created;
    final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    created.createContext("/", exchange -> {
      exchange.sendResponseHeaders(status, bytes.length);
      try (final OutputStream stream = exchange.getResponseBody()) {
        stream.write(bytes);
      }
    });
    created.start();
    return this.uriOf(created);
  }

  private HttpServer createServer() throws IOException {
    final InetAddress loopback = InetAddress.getByName("127.0.0.1");
    final InetSocketAddress address = new InetSocketAddress(loopback, 0);
    return HttpServer.create(address, 0);
  }

  private URI uriOf(final HttpServer created) {
    final int port = created.getAddress().getPort();
    return URI.create("http://127.0.0.1:%d/".formatted(port));
  }

  private int findClosedPort() throws IOException {
    try (final ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
      return socket.getLocalPort();
    }
  }
}
