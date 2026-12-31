/*
 * Copyright (c) 2024-2025, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.listOf;
import static mal.MalNode.number;
import static mal.MalNode.symbol;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EnvTest {

  @Test
  void acceptsVariadicParameters() {
    assertDoesNotThrow(() ->
        Env.local(Env.DEFAULT,
            listOf(symbol("a"), symbol("&"), symbol("rest")),
            listOf(number(1), number(2), number(3))));
  }

  @Test
  void acceptsRegularParameters() {
    assertDoesNotThrow(() ->
        Env.local(Env.DEFAULT,
            listOf(symbol("a"), symbol("b")),
            listOf(number(1), number(2))));
  }

  @Test
  void rejectsNonSymbolParameters() {
    assertThrows(MalException.class,
        () -> Env.local(Env.DEFAULT, listOf(number(1)), listOf()));
  }

  @Test
  void rejectsNonSymbolParametersAfterAmpersand() {
    assertThrows(MalException.class,
        () -> Env.local(Env.DEFAULT, listOf(symbol("&"), number(1)), listOf()));
  }

  @Test
  void rejectsMissingVariadicParameter() {
    assertThrows(MalException.class,
        () -> Env.local(Env.DEFAULT, listOf(symbol("&")), listOf()));
  }

  @Test
  void rejectsAmpersandAsVariadicParameter() {
    assertThrows(MalException.class,
        () -> Env.local(Env.DEFAULT, listOf(symbol("&"), symbol("&")), listOf()));
  }

  @Test
  void rejectsNonFinalVariadicParameter() {
    assertThrows(MalException.class,
        () -> Env.local(Env.DEFAULT,
            listOf(symbol("a"), symbol("&"), symbol("rest"), symbol("b")),
            listOf()));
  }
}
