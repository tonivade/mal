/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

interface Reducer {

  sealed interface Step {

    record Stop(MalNode value) implements Step {}

    record Next(MalNode value) implements Step {}
  }

  static Step stop(MalNode value) {
    return new Step.Stop(value);
  }

  static Step next(MalNode value) {
    return new Step.Next(value);
  }

  default Trampoline<Step> start(MalNode accumulator) {
    return Trampoline.done(next(accumulator));
  }

  Trampoline<Step> step(MalNode accumulator, MalNode value);

  default Trampoline<MalNode> complete(MalNode accumulator) {
    return Trampoline.done(accumulator);
  }
}