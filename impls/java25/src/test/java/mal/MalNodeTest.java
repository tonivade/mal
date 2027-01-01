/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.map;
import static mal.MalNode.number;
import static mal.MalNode.symbol;
import static mal.MalNode.vectorOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MalNodeTest {

  @Test
  void equalsHandlesDeeplyNestedSequences() {
    MalNode first = number(42);
    MalNode second = number(42);

    for (int i = 0; i < 50_000; i++) {
      first = vectorOf(first);
      second = vectorOf(second);
    }

    assertTrue(MalNode.equals(first, second));
  }

  @Test
  void equalsDetectsDifferencesInDeeplyNestedSequences() {
    MalNode first = number(42);
    MalNode second = number(43);

    for (int i = 0; i < 50_000; i++) {
      first = vectorOf(first);
      second = vectorOf(second);
    }

    assertFalse(MalNode.equals(first, second));
  }

  @Test
  void equalsHandlesDeeplyNestedMaps() {
    MalNode first = number(42);
    MalNode second = number(42);

    for (int i = 0; i < 50_000; i++) {
      first = map(symbol("key"), first);
      second = map(symbol("key"), second);
    }

    assertTrue(MalNode.equals(first, second));
  }

  @Test
  void equalsDetectsDifferencesInDeeplyNestedMaps() {
    MalNode first = number(42);
    MalNode second = number(43);

    for (int i = 0; i < 50_000; i++) {
      first = map(symbol("key"), first);
      second = map(symbol("key"), second);
    }

    assertFalse(MalNode.equals(first, second));
  }
}
