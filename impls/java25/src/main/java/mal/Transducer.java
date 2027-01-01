/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static mal.MalNode.listOf;
import static mal.MalNode.transducer;
import static mal.Reducer.next;
import static mal.Reducer.stop;
import static mal.Trampoline.done;

import mal.MalNode.MalTransducer;
import mal.MalNode.MalWithLambda;

@FunctionalInterface
interface Transducer {

  Reducer apply(Reducer reducer);

  static MalTransducer map(MalWithLambda function) {
    return transducer(reducer -> new Reducer() {

      @Override
      public Trampoline<Step> start(MalNode accumulator) {
        return reducer.start(accumulator);
      }

      @Override
      public Trampoline<Step> step(MalNode accumulator, MalNode value) {
        return function.apply(listOf(value)).flatMap(mapped -> reducer.step(accumulator, mapped));
      }

      @Override
      public Trampoline<MalNode> complete(MalNode accumulator) {
        return reducer.complete(accumulator);
      }
    });
  }

  static MalTransducer filter(MalWithLambda predicate) {
    return transducer(reducer -> new Reducer() {

      @Override
      public Trampoline<Step> start(MalNode accumulator) {
        return reducer.start(accumulator);
      }

      @Override
      public Trampoline<Step> step(MalNode accumulator, MalNode value) {
        return predicate.apply(listOf(value)).flatMap(result -> {
          if (Evaluator.isTruthy(result)) {
            return reducer.step(accumulator, value);
          }
          return done(next(accumulator));
        });
      }

      @Override
      public Trampoline<MalNode> complete(MalNode accumulator) {
        return reducer.complete(accumulator);
      }
    });
  }

  static MalTransducer take(long count) {
    return transducer(reducer -> new Reducer() {

      private long remaining = count;

      @Override
      public Trampoline<Step> start(MalNode accumulator) {
        if (remaining == 0) {
          return done(stop(accumulator));
        }
        return reducer.start(accumulator);
      }

      @Override
      public Trampoline<Step> step(MalNode accumulator, MalNode value) {
        if (remaining == 0) {
          return done(stop(accumulator));
        }

        return reducer.step(accumulator, value).map(step -> switch (step) {
          case Step.Stop _ -> step;
          case Step.Next(var result) -> {
            remaining--;
            yield remaining == 0 ? stop(result) : next(result);
          }
        });
      }

      @Override
      public Trampoline<MalNode> complete(MalNode accumulator) {
        return reducer.complete(accumulator);
      }
    });
  }
}