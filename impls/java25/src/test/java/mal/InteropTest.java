/*
 * Copyright (c) 2024-2025, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static org.junit.jupiter.api.Assertions.*;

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
}
