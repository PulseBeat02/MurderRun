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
package me.brandonli.murderrun;

import static java.util.Objects.requireNonNull;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class RecordingStub implements InvocationHandler {

  private final List<String> calls;

  private RecordingStub() {
    this.calls = new ArrayList<>();
  }

  public static RecordingStub create() {
    return new RecordingStub();
  }

  public <Type> Type proxy(final Class<Type> type) {
    final ClassLoader loader = type.getClassLoader();
    final Class<?>[] interfaces = new Class<?>[] {type};
    final Object proxy = Proxy.newProxyInstance(loader, interfaces, this);
    return type.cast(proxy);
  }

  public List<String> getCalls() {
    return this.calls;
  }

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

    this.calls.add(name);
    final Class<?> returnType = method.getReturnType();
    if (returnType.equals(boolean.class) || returnType.equals(void.class)) {
      return false;
    }

    final String message = "Method %s has no recorded return value!".formatted(name);
    throw new UnsupportedOperationException(message);
  }
}
