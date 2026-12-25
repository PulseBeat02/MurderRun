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

import static java.util.Objects.requireNonNull;

import com.google.common.io.MoreFiles;
import com.google.common.io.RecursiveDeleteOption;
import com.google.common.net.InetAddresses;
import it.unimi.dsi.fastutil.io.FastBufferedInputStream;
import it.unimi.dsi.fastutil.io.FastBufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Formatter;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import me.brandonli.murderrun.MurderRun;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.checkerframework.checker.nullness.qual.NonNull;

public final class IOUtils {

  private static final String IP_URL = "https://ipv4.icanhazip.com/";
  private static final String LOCAL_ADDRESS = "localhost";
  private static final Duration IP_TIMEOUT = Duration.ofSeconds(5);
  private static final long MAX_FILE_SIZE = 100 * 1024 * 1024L;
  private static final long MAX_TOTAL_SIZE = 500 * 1024 * 1024L;

  private IOUtils() {
    throw new UnsupportedOperationException("Utility class cannot be instantiated");
  }

  public static boolean deleteFileIfExisting(final Path path) {
    if (Files.exists(path)) {
      try {
        return Files.deleteIfExists(path);
      } catch (final IOException e) {
        throw new AssertionError(e);
      }
    }
    return false;
  }

  public static boolean deleteExistingDirectory(final Path path) {
    try {
      MoreFiles.deleteRecursively(path, RecursiveDeleteOption.ALLOW_INSECURE);
    } catch (final IOException e) {
      throw new AssertionError(e);
    }
    return true;
  }

  public static String getPublicIPAddress() {
    final String ip = Bukkit.getIp();
    return ip.isEmpty() ? getPublicIPAddress0() : ip;
  }

  private static String getPublicIPAddress0() {
    final URI uri = URI.create(IP_URL);
    return getPublicIPAddress0(uri);
  }

  static String getPublicIPAddress0(final URI uri) {
    final HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(IP_TIMEOUT);
    try (final HttpClient client = builder.build()) {
      final HttpRequest request =
          HttpRequest.newBuilder().uri(uri).timeout(IP_TIMEOUT).build();
      final HttpResponse.BodyHandler<String> handler = HttpResponse.BodyHandlers.ofString();
      final HttpResponse<String> response = client.send(request, handler);
      final String ip = response.body().trim();
      final boolean valid =
          response.statusCode() == HttpURLConnection.HTTP_OK && InetAddresses.isInetAddress(ip);
      if (!valid) {
        return LOCAL_ADDRESS;
      }

      final InetAddress address = InetAddresses.forString(ip);
      return InetAddresses.toUriString(address);
    } catch (final IOException e) {
      return LOCAL_ADDRESS;
    } catch (final InterruptedException e) {
      final Thread current = Thread.currentThread();
      current.interrupt();
      return LOCAL_ADDRESS;
    }
  }

  public static Path resolveChild(final Path folder, final String name) {
    final Path resolved = folder.resolve(name).normalize();
    final Path normalizedFolder = folder.normalize();
    if (!normalizedFolder.equals(resolved.getParent())) {
      final String message = "Name %s must be a direct child of %s!".formatted(name, folder);
      throw new IllegalArgumentException(message);
    }
    return resolved;
  }

  public static boolean isSafeFileName(final String name) {
    if (name.isEmpty() || name.equals(".") || name.equals("..")) {
      return false;
    }
    return name.indexOf('/') == -1 && name.indexOf('\\') == -1 && name.indexOf('\0') == -1;
  }

  public static String getSHA1Hash(final URI uri) {
    try {
      final MessageDigest digest = createSha1Digest();
      final URL url = uri.toURL();
      final HttpURLConnection urlConnection = (HttpURLConnection) url.openConnection();
      urlConnection.setConnectTimeout(1000);
      urlConnection.setReadTimeout(1000);
      try (final InputStream stream = urlConnection.getInputStream();
          final InputStream fast = new FastBufferedInputStream(stream)) {
        final byte[] buffer = new byte[8192];
        int read = fast.read(buffer);
        while (read != -1) {
          digest.update(buffer, 0, read);
          read = fast.read(buffer);
        }
        final byte[] hash = digest.digest();
        return bytesToString(hash);
      }
    } catch (final IOException e) {
      throw new AssertionError(e);
    }
  }

  private static MessageDigest createSha1Digest() {
    try {
      return MessageDigest.getInstance("SHA-1");
    } catch (final NoSuchAlgorithmException e) {
      throw new AssertionError(e);
    }
  }

  private static String bytesToString(final byte[] arr) {
    final StringBuilder builder = new StringBuilder(arr.length * 2);
    try (final Formatter fmt = new Formatter(builder, Locale.ROOT)) {
      for (final byte b : arr) {
        fmt.format("%02x", b & 0xff);
      }
    }
    return builder.toString();
  }

  public static String getSHA1Hash(final Path path) {
    try {
      final MessageDigest digest = createSha1Digest();
      try (final InputStream stream = Files.newInputStream(path);
          final InputStream fast = new FastBufferedInputStream(stream)) {
        final byte[] bytes = fast.readAllBytes();
        final byte[] hash = digest.digest(bytes);
        return bytesToHex(hash);
      }
    } catch (final IOException e) {
      throw new AssertionError(e);
    }
  }

  public static String bytesToHex(final byte[] bytes) {
    final int size = bytes.length;
    final StringBuilder hexString = new StringBuilder(2 * size);
    for (final byte b : bytes) {
      final String hex = Integer.toHexString(0xff & b);
      if (hex.length() == 1) {
        hexString.append('0');
      }
      hexString.append(hex);
    }
    return hexString.toString();
  }

  public static String getFileName(final String url) {
    return url.substring(url.lastIndexOf('/') + 1);
  }

  public static InputStream getResourceAsStream(final String name) {
    final Class<IOUtils> clazz = IOUtils.class;
    final ClassLoader loader = requireNonNull(clazz.getClassLoader());
    final InputStream stream = requireNonNull(loader.getResourceAsStream(name));
    return new FastBufferedInputStream(stream);
  }

  public static String generateFileHash(final Path path) throws IOException {
    final MessageDigest digest = createSha1Digest();
    try (final InputStream fileStream = Files.newInputStream(path);
        final InputStream stream = new FastBufferedInputStream(fileStream)) {
      final byte[] bytes = stream.readAllBytes();
      final byte[] hash = digest.digest(bytes);
      return bytesToString(hash);
    }
  }

  public static boolean createFile(final Path path) {
    final Path parent = requireNonNull(path.getParent());
    try {
      Files.createDirectories(parent);
      if (Files.notExists(path)) {
        Files.createFile(path);
        return true;
      }
    } catch (final IOException e) {
      throw new AssertionError(e);
    }
    return false;
  }

  public static boolean createFolder(final Path path) {
    if (Files.notExists(path)) {
      try {
        Files.createDirectories(path);
        return true;
      } catch (final IOException e) {
        throw new AssertionError(e);
      }
    }
    return false;
  }

  public static Path getPluginDataFolderPath() {
    final Plugin plugin = JavaPlugin.getProvidingPlugin(MurderRun.class);
    final File file = plugin.getDataFolder();
    final Path path = file.toPath();
    return path.toAbsolutePath();
  }

  public static Path createTemporaryPath(final String prefix, final String suffix)
      throws IOException {
    final String os = System.getProperty("os.name").toLowerCase(Locale.getDefault());

    if (os.contains("nix") || os.contains("nux") || os.contains("mac")) {
      final Set<PosixFilePermission> permissions = PosixFilePermissions.fromString("rwx------");
      final FileAttribute<Set<PosixFilePermission>> attr =
          PosixFilePermissions.asFileAttribute(permissions);
      return Files.createTempFile(prefix, suffix, attr);
    } else {
      final File parent = new File("murderrun");
      if (!parent.exists() && !parent.mkdirs()) {
        throw new IOException("Failed to create parent directory for temporary file!");
      }

      final File file = File.createTempFile(prefix, suffix, parent);
      final boolean executable = file.setExecutable(true, true);
      final boolean writable = file.setWritable(true, true);
      final boolean readable = file.setReadable(true, true);
      if (!executable || !writable || !readable) {
        throw new IOException("Failed to set file permissions of non-unix system!");
      }

      return file.toPath();
    }
  }

  public static String getName(final Path path) {
    return requireNonNull(path.getFileName()).toString();
  }

  public static void unzip(final Path src, final Path dest) throws IOException {
    long totalSize = 0;
    try (final InputStream fis = Files.newInputStream(src);
        final FastBufferedInputStream fast = new FastBufferedInputStream(fis);
        final ZipInputStream zis = new ZipInputStream(fast)) {
      ZipEntry entry;
      while ((entry = zis.getNextEntry()) != null) {
        final String name = entry.getName();
        final Path path = dest.resolve(name);
        final Path resolvedPath = path.normalize();
        if (!resolvedPath.startsWith(dest)) {
          final String msg = "Invalid Entry %s".formatted(name);
          throw new AssertionError(msg);
        }
        if (entry.isDirectory()) {
          Files.createDirectories(resolvedPath);
        } else {
          final Path parent = resolvedPath.getParent();
          if (parent != null && Files.notExists(parent)) {
            Files.createDirectories(parent);
          }
          try (final OutputStream os = Files.newOutputStream(resolvedPath)) {
            final byte[] buffer = new byte[8192];
            int bytesRead;
            long fileSize = 0;
            while ((bytesRead = zis.read(buffer)) != -1) {
              fileSize += bytesRead;
              totalSize += bytesRead;
              if (fileSize > MAX_FILE_SIZE) {
                final String msg = "File exceeds maximum size: %s".formatted(name);
                throw new AssertionError(msg);
              }
              if (totalSize > MAX_TOTAL_SIZE) {
                final String msg = "Total extracted size exceeds limit";
                throw new AssertionError(msg);
              }
              os.write(buffer, 0, bytesRead);
            }
          }
        }
        zis.closeEntry();
      }
    }
  }

  public static void zip(final Path src, final Path dest) throws IOException {
    try (final OutputStream fis = Files.newOutputStream(dest);
        final FastBufferedOutputStream fast = new FastBufferedOutputStream(fis);
        final ZipOutputStream zip = new ZipOutputStream(fast)) {
      {
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
          @Override
          public @NonNull FileVisitResult preVisitDirectory(
              final @NonNull Path dir, final @NonNull BasicFileAttributes attrs)
              throws IOException {
            final Path rel = src.relativize(dir);
            final String relName = rel.toString();
            if (!relName.isEmpty()) {
              final String replaced = relName.replace("\\", "/");
              final String entryName = replaced + "/";
              final ZipEntry entry = new ZipEntry(entryName);
              zip.putNextEntry(entry);
              zip.closeEntry();
            }
            return FileVisitResult.CONTINUE;
          }

          @Override
          public @NonNull FileVisitResult visitFile(
              final @NonNull Path file, final @NonNull BasicFileAttributes attrs)
              throws IOException {
            final Path rel = src.relativize(file);
            final String relName = rel.toString();
            final String replaced = relName.replace("\\", "/");
            final ZipEntry entry = new ZipEntry(replaced);
            zip.putNextEntry(entry);
            Files.copy(file, zip);
            zip.closeEntry();
            return FileVisitResult.CONTINUE;
          }
        });
      }
    }
  }
}
