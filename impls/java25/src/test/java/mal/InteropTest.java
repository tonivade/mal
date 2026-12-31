/*
 * Copyright (c) 2024-2025, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.EMPTY_LIST;
import static mal.MalNode.NIL;
import static mal.MalNode.listOf;
import static mal.MalNode.string;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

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
}
