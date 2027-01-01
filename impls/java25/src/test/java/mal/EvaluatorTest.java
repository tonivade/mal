/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.function;
import static mal.MalNode.listOf;
import static mal.MalNode.number;
import static mal.MalNode.symbol;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EvaluatorTest {

  @Test
  void tryCatchesMalException() {
    var env = Env.local(Env.DEFAULT);
    env.set(symbol("fail"), function(_ -> {
      throw new MalException("mal error");
    }));

    var form = listOf(
        symbol("try*"),
        listOf(symbol("fail")),
        listOf(symbol("catch*"), symbol("e"), number(42)));

    assertEquals(number(42), Evaluator.eval(form, env));
  }

  @Test
  void tryDoesNotCatchUnexpectedJavaException() {
    var env = Env.local(Env.DEFAULT);
    env.set(symbol("fail"), function(_ -> {
      throw new IllegalStateException("unexpected error");
    }));

    var form = listOf(
        symbol("try*"),
        listOf(symbol("fail")),
        listOf(symbol("catch*"), symbol("e"), number(42)));

    var exception = assertThrows(
        IllegalStateException.class,
        () -> Evaluator.eval(form, env));

    assertEquals("unexpected error", exception.getMessage());
  }
}
