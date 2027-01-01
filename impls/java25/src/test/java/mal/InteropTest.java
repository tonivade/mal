/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.EMPTY_LIST;
import static mal.MalNode.NIL;
import static mal.MalNode.listOf;
import static mal.MalNode.number;
import static mal.MalNode.string;
import static mal.MalNode.wrap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;

import org.junit.jupiter.api.Test;

import mal.MalNode.MalWrapper;
import mal.fixture.LoadedFixture;

class InteropTest {

  @Test
  void rejectsIntegerOverflow() {
    assertTrue(Interop.convertNumber(Integer.class, Long.MAX_VALUE).isEmpty());
  }

  @Test
  void acceptsIntegerBoundary() {
    assertEquals(Integer.MAX_VALUE,
        Interop.convertNumber(Integer.class, (long) Integer.MAX_VALUE).orElseThrow());
  }

  @Test
  void rejectsLossyDoubleConversion() {
    assertTrue(Interop.convertNumber(Double.class, 9_007_199_254_740_993L).isEmpty());
  }

  @Test
  void acceptsExactDoubleConversion() {
    assertEquals(9_007_199_254_740_992d,
        Interop.convertNumber(Double.class, 9_007_199_254_740_992L).orElseThrow());
  }

  @Test
  void rejectsLossyDoubleConversionAtLongMaxValue() {
    assertTrue(Interop.convertNumber(Double.class, Long.MAX_VALUE).isEmpty());
  }

  @Test
  void rejectsLossyFloatConversion() {
    assertTrue(Interop.convertNumber(Float.class, 16_777_217L).isEmpty());
  }

  @Test
  void acceptsExactFloatConversion() {
    assertEquals(16_777_216f,
        Interop.convertNumber(Float.class, 16_777_216L).orElseThrow());
  }

  @Test
  void acceptsShortMinimumValue() {
    assertEquals(Short.MIN_VALUE,
        Interop.convertNumber(Short.class, (long) Short.MIN_VALUE).orElseThrow());
  }

  @Test
  void acceptsShortMaximumValue() {
    assertEquals(Short.MAX_VALUE,
        Interop.convertNumber(Short.class, (long) Short.MAX_VALUE).orElseThrow());
  }

  @Test
  void rejectsShortOverflow() {
    assertTrue(Interop.convertNumber(Short.class, (long) Short.MAX_VALUE + 1).isEmpty());
  }

  @Test
  void rejectsShortUnderflow() {
    assertTrue(Interop.convertNumber(Short.class, (long) Short.MIN_VALUE - 1).isEmpty());
  }

  @Test
  void acceptsByteMinimumValue() {
    assertEquals(Byte.MIN_VALUE,
        Interop.convertNumber(Byte.class, (long) Byte.MIN_VALUE).orElseThrow());
  }

  @Test
  void acceptsByteMaximumValue() {
    assertEquals(Byte.MAX_VALUE,
        Interop.convertNumber(Byte.class, (long) Byte.MAX_VALUE).orElseThrow());
  }

  @Test
  void rejectsByteOverflow() {
    assertTrue(Interop.convertNumber(Byte.class, (long) Byte.MAX_VALUE + 1).isEmpty());
  }

  @Test
  void rejectsByteUnderflow() {
    assertTrue(Interop.convertNumber(Byte.class, (long) Byte.MIN_VALUE - 1).isEmpty());
  }

  @Test
  void convertsObjectArrayWithNullValues() {
    var result = Interop.toMal(new Object[] {"a", null, "b"});

    assertEquals(
        listOf(string("a"), NIL, string("b")),
        result);
  }

  @Test
  void convertsEmptyObjectArray() {
    var result = Interop.toMal(new Object[0]);

    assertEquals(EMPTY_LIST, result);
  }

  @Test
  void invokesStaticMethod() {
    var method = Interop.method(Fixture.class, "sum", 2);

    var result = method.apply(listOf(number(10), number(20))).run();

    assertEquals(number(30), result);
  }

  @Test
  void invokesInstanceMethod() {
    var fixture = new Fixture("hello");
    var method = Interop.method(Fixture.class, "prefix", 1);

    var result = method.apply(listOf(wrap(fixture), string("world"))).run();

    assertEquals(string("hello world"), result);
  }

  @Test
  void selectsCorrectOverloadForNumber() {
    var method = Interop.method(Fixture.class, "describe", 1);

    var result = method.apply(listOf(number(42))).run();

    assertEquals(string("number:42"), result);
  }

  @Test
  void selectsCorrectOverloadForString() {
    var method = Interop.method(Fixture.class, "describe", 1);

    var result = method.apply(listOf(string("hello"))).run();

    assertEquals(string("string:hello"), result);
  }

  @Test
  void invokesConstructor() {
    var constructor = Interop.constructor(Fixture.class, 1);

    var result = constructor.apply(listOf(string("created"))).run();

    var wrapper = assertInstanceOf(MalWrapper.class, result);
    var fixture = assertInstanceOf(Fixture.class, wrapper.value());

    assertEquals("created", fixture.prefix);
  }

  @Test
  void invokesNoArgumentConstructor() {
    var constructor = Interop.constructor(Fixture.class, 0);

    var result = constructor.apply(EMPTY_LIST).run();

    var wrapper = assertInstanceOf(MalWrapper.class, result);
    var fixture = assertInstanceOf(Fixture.class, wrapper.value());

    assertEquals("default", fixture.prefix);
  }

  @Test
  void throwsWhenMethodDoesNotExist() {
    assertThrows(MalException.class,
        () -> Interop.method(Fixture.class, "missing", 0));
  }

  @Test
  void throwsWhenConstructorDoesNotExist() {
    assertThrows(MalException.class,
        () -> Interop.constructor(Fixture.class, 2));
  }

  @Test
  void reusesCachedMethod() {
    var first = Interop.method(Fixture.class, "sum", 2);
    var second = Interop.method(Fixture.class, "sum", 2);

    assertEquals(number(3), first.apply(listOf(number(1), number(2))).run());
    assertEquals(number(7), second.apply(listOf(number(3), number(4))).run());
  }

  @Test
  void resolvesClassUsingContextClassLoader() throws Exception {
    var classLoader = new URLClassLoader(
        new URL[] { fixtureLocation() },
        ClassLoader.getPlatformClassLoader());

    var current = Thread.currentThread().getContextClassLoader();

    try {
      Thread.currentThread().setContextClassLoader(classLoader);

      var clazz = Interop.resolveClass("mal.fixture.LoadedFixture");

      assertEquals("mal.fixture.LoadedFixture", clazz.getName());
      assertSame(classLoader, clazz.getClassLoader());
    } finally {
      Thread.currentThread().setContextClassLoader(current);
      classLoader.close();
    }
  }

  @Test
  void resolvesSameClassNameUsingDifferentContextClassLoaders() throws Exception {
    var firstLoader = new URLClassLoader(
        new URL[] { fixtureLocation() },
        ClassLoader.getPlatformClassLoader());

    var secondLoader = new URLClassLoader(
        new URL[] { fixtureLocation() },
        ClassLoader.getPlatformClassLoader());

    var current = Thread.currentThread().getContextClassLoader();

    try {
      Thread.currentThread().setContextClassLoader(firstLoader);
      var first = Interop.resolveClass("mal.fixture.LoadedFixture");

      Thread.currentThread().setContextClassLoader(secondLoader);
      var second = Interop.resolveClass("mal.fixture.LoadedFixture");

      assertEquals(first.getName(), second.getName());
      assertNotSame(first, second);
      assertNotSame(first.getClassLoader(), second.getClassLoader());
    } finally {
      Thread.currentThread().setContextClassLoader(current);
      firstLoader.close();
      secondLoader.close();
    }
  }

  @Test
  void fallsBackToInteropClassLoaderWhenContextClassLoaderIsNull() {
    var current = Thread.currentThread().getContextClassLoader();

    try {
      Thread.currentThread().setContextClassLoader(null);

      var clazz = Interop.resolveClass("mal.fixture.LoadedFixture");

      assertEquals(LoadedFixture.class, clazz);
      assertSame(Interop.class.getClassLoader(), clazz.getClassLoader());
    } finally {
      Thread.currentThread().setContextClassLoader(current);
    }
  }

  private static URL fixtureLocation() {
    return LoadedFixture.class
        .getProtectionDomain()
        .getCodeSource()
        .getLocation();
  }

  static class Fixture {

    private final String prefix;

    Fixture() {
      this("default");
    }

    Fixture(String prefix) {
      this.prefix = prefix;
    }

    static int sum(int first, int second) {
      return first + second;
    }

    String prefix(String suffix) {
      return prefix + " " + suffix;
    }

    static String describe(int value) {
      return "number:" + value;
    }

    static String describe(String value) {
      return "string:" + value;
    }
  }
}
