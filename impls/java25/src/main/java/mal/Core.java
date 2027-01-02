/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static java.util.Map.entry;
import static java.util.stream.Collectors.joining;
import static mal.MalNode.EMPTY_LIST;
import static mal.MalNode.FALSE;
import static mal.MalNode.NIL;
import static mal.MalNode.TRUE;
import static mal.MalNode.bool;
import static mal.MalNode.function;
import static mal.MalNode.lambda;
import static mal.MalNode.lazy;
import static mal.MalNode.list;
import static mal.MalNode.listOf;
import static mal.MalNode.number;
import static mal.MalNode.string;
import static mal.MalNode.toVector;
import static mal.MalNode.vector;
import static mal.MalNode.vectorOf;
import static mal.Printer.print;
import static mal.Reader.read;
import static mal.Trampoline.done;
import static mal.Trampoline.more;
import static mal.Trampoline.traverse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.pcollections.PMap;
import org.pcollections.PVector;

import mal.MalNode.MalAtom;
import mal.MalNode.MalCollection;
import mal.MalNode.MalConstant;
import mal.MalNode.MalError;
import mal.MalNode.MalFiber;
import mal.MalNode.MalFunction;
import mal.MalNode.MalKey;
import mal.MalNode.MalKeyword;
import mal.MalNode.MalLambda;
import mal.MalNode.MalList;
import mal.MalNode.MalMacro;
import mal.MalNode.MalMap;
import mal.MalNode.MalNumber;
import mal.MalNode.MalReduced;
import mal.MalNode.MalSequence;
import mal.MalNode.MalString;
import mal.MalNode.MalSymbol;
import mal.MalNode.MalVector;
import mal.MalNode.MalWithLambda;
import mal.MalNode.MalWrapper;

interface Core {

  static MalNode prn(MalList args) {
    var str = args.values().stream()
        .map(m -> print(m, true))
        .collect(joining(" "));
    IO.println(str);
    return NIL;
  }

  static MalNode println(MalList args) {
    var str = args.values().stream()
        .map(m -> print(m, false))
        .collect(joining(" "));
    IO.println(str);
    return NIL;
  }

  static MalNode isList(MalList args) {
    return bool(args.get(0) instanceof MalList);
  }

  static MalNode isEmpty(MalList args) {
    if (args.get(0) == NIL) {
      return TRUE;
    }
    if (args.get(0) instanceof MalString(var value, _)) {
      return bool(value.isEmpty());
    }
    if (args.get(0) instanceof MalMap(var values, _)) {
      return bool(values.isEmpty());
    }
    var seq = (MalSequence) args.get(0);
    return bool(seq.seq() == null);
  }

  static MalNode count(MalList args) {
    var first = args.get(0);
    if (first == NIL) {
      return number(0);
    }
    if (first instanceof MalString(var value, _)) {
      return number(value.length());
    }
    if (first instanceof MalMap(var values, _)) {
      return number(values.size());
    }
    return number(((MalSequence) first).size());
  }

  static MalNode eq(MalList args) {
    return bool(MalNode.equals(args.get(0), args.get(1)));
  }

  static MalNode gt(MalList args) {
    var first = (MalNumber) args.get(0);
    var second = (MalNumber) args.get(1);
    return bool(first.gt(second));
  }

  static MalNode gte(MalList args) {
    var first = (MalNumber) args.get(0);
    var second = (MalNumber) args.get(1);
    return bool(first.gte(second));
  }

  static MalNode lt(MalList args) {
    var first = (MalNumber) args.get(0);
    var second = (MalNumber) args.get(1);
    return bool(first.lt(second));
  }

  static MalNode lte(MalList args) {
    var first = (MalNumber) args.get(0);
    var second = (MalNumber) args.get(1);
    return bool(first.lte(second));
  }

  static MalNode sum(MalList args) {
    var arg1 = (MalNumber) args.get(0);
    var arg2 = (MalNumber) args.get(1);
    return arg1.sum(arg2);
  }

  static MalNode sub(MalList args) {
    var arg1 = (MalNumber) args.get(0);
    var arg2 = (MalNumber) args.get(1);
    return arg1.sub(arg2);
  }

  static MalNode mul(MalList args) {
    var arg1 = (MalNumber) args.get(0);
    var arg2 = (MalNumber) args.get(1);
    return arg1.mul(arg2);
  }

  static MalNode div(MalList args) {
    var arg1 = (MalNumber) args.get(0);
    var arg2 = (MalNumber) args.get(1);
    return arg1.div(arg2);
  }

  static MalNode mod(MalList args) {
    var arg1 = (MalNumber) args.get(0);
    var arg2 = (MalNumber) args.get(1);
    return arg1.mod(arg2);
  }

  static MalNode prStr(MalList args) {
    var str = args.values().stream()
        .map(m -> print(m, true))
        .collect(joining(" "));
    return string(str);
  }

  static MalNode str(MalList args) {
    var str = args.values().stream()
        .map(m -> print(m, false))
        .collect(joining());
    return string(str);
  }

  static MalNode readString(MalList args) {
    var string = (MalString) args.get(0);
    return read(string.value());
  }

  static MalNode slurp(MalList args) {
    var fileName = (MalString) args.get(0);
    try {
      var content = Files.readString(Paths.get(fileName.value()));
      return string(content);
    } catch (NoSuchFileException e) {
      throw new MalException("slurp: file not found: " + fileName.value(), e);
    } catch (IOException e) {
      // some IOExceptions only carry the path as message, then the class name says what went wrong
      var reason = fileName.value().equals(e.getMessage()) ? e.getClass().getSimpleName() : e.getMessage();
      throw new MalException("slurp: cannot read " + fileName.value() + ": " + reason, e);
    }
  }

  static MalAtom atom(MalList args) {
    return MalNode.atom(args.get(0));
  }

  static MalNode isAtom(MalList args) {
    return bool(args.get(0) instanceof MalAtom);
  }

  static MalNode deref(MalList args) {
    var atom = (MalAtom) args.get(0);
    return atom.getValue();
  }

  static MalNode reset(MalList args) {
    var atom = (MalAtom) args.get(0);
    var newValue = args.get(1);
    atom.setValue(newValue);
    return newValue;
  }

  static Trampoline<MalNode> swap(MalList args) {
    var atom = (MalAtom) args.get(0);
    var function = (MalWithLambda) args.get(1);
    return swapLoop(atom, function, args.values().minus(0).minus(0));
  }

  // compare-and-set loop: if another fiber changed the atom while the function was running,
  // the function is applied again to the new value
  private static Trampoline<MalNode> swapLoop(MalAtom atom, MalWithLambda function, PVector<MalNode> extraArgs) {
    var current = atom.getValue();
    return function.lambda().apply(list(extraArgs.plus(0, current))).flatMap(newValue -> {
      if (atom.compareAndSet(current, newValue)) {
        return done(newValue);
      }
      return swapLoop(atom, function, extraArgs);
    });
  }

  static MalNode cons(MalList args) {
    var item = args.get(0);
    var seq = (MalSequence) args.get(1);
    return seq.cons(item);
  }

  static MalNode concat(MalList args) {
    var seqs = args.values().stream().map(Core::toSeq).toList();
    if (seqs.isEmpty()) {
      return EMPTY_LIST;
    }
    if (seqs.stream().allMatch(MalCollection.class::isInstance)) {
      return list(seqs.stream()
          .map(s -> ((MalCollection) s).values())
          .reduce(PVector::plusAll)
          .orElseThrow());
    }
    return lazy(() -> concatStep(list(seqs)));
  }

  private static MalNode concatStep(MalList seqs) {
    if (seqs.size() == 1) {
      return seqs.get(0);
    }

    if (seqs.size() == 2) {
      // here in case of a lazy-seq this will unwrap only one level
      var seq = ((MalSequence) seqs.head()).seq();
      var tail = seqs.tail();

      // if is null means the list is empty
      if (seq == null) {
        return concat(tail);
      }

      return MalNode.cons(
          seq.head(),
          (MalSequence) concat(
              list(tail.values().plus(0, seq.tail()))
          )
      );
    }

    var first = ((MalSequence) seqs.head());
    var second = ((MalSequence) seqs.tail().head());
    var rest = seqs.tail().tail();

    return concat(listOf(first, concat(listOf(second, concat(rest)))));
  }

  static MalNode vec(MalList args) {
    var list = (MalSequence) args.get(0);
    return toVector(list);
  }

  static MalNode isMacro(MalList args) {
    return bool(args.get(0) instanceof MalMacro);
  }

  static MalNode nth(MalList args) {
    var item = args.get(0);
    var index = ((MalNumber) args.get(1));
    // same error for strings, lists, vectors and lazy seqs, reporting the requested index
    try {
      // nothing can be that long, and asInt would silently truncate it to a valid index
      if (index.asLong() < Integer.MIN_VALUE || index.asLong() > Integer.MAX_VALUE) {
        throw new IndexOutOfBoundsException();
      }
      if (item instanceof MalString(var value, _)) {
        var ch = value.charAt(index.asInt());
        return string(Character.toString(ch));
      }
      if (item instanceof MalCollection col && (index.asLong() < 0 || index.asLong() >= col.size())) {
        throw new IndexOutOfBoundsException();
      }
      return ((MalSequence) item).get(index.asInt());
    } catch (IndexOutOfBoundsException e) {
      throw new MalException("nth: index out of bounds: " + index.asLong());
    }
  }

  static MalNode first(MalList args) {
    if (args.get(0).equals(NIL)) {
      return NIL;
    }
    if (args.get(0) instanceof MalString(var value, _) && value.isEmpty()) {
      return NIL;
    }
    if (args.get(0) instanceof MalString(var value, _)) {
      var ch = value.charAt(0);
      return string(Character.toString(ch));
    }
    if (args.get(0) instanceof MalMap(var values, _) && values.isEmpty()) {
      return NIL;
    }
    if (args.get(0) instanceof MalMap(var values, _)) {
      var firstKey = values.keySet().iterator().next();
      return vectorOf(firstKey, values.get(firstKey));
    }
    // seq() is null for empty sequences, including lazy ones
    var seq = ((MalSequence) args.get(0)).seq();
    return seq != null ? seq.head() : NIL;
  }

  static MalNode rest(MalList args) {
    if (args.get(0).equals(NIL)) {
      return EMPTY_LIST;
    }
    if (args.get(0) instanceof MalString(var value, _) && value.isEmpty()) {
      return EMPTY_LIST;
    }
    if (args.get(0) instanceof MalString(var value, _)) {
      return asList(value.substring(1));
    }
    if (args.get(0) instanceof MalMap(var values, _) && values.isEmpty()) {
      return EMPTY_LIST;
    }
    if (args.get(0) instanceof MalMap(var values, _)) {
      var firstKey = values.keySet().iterator().next();
      return asList(values.minus(firstKey));
    }
    var seq = ((MalSequence) args.get(0)).seq();
    return seq != null ? seq.tail() : EMPTY_LIST;
  }

  static MalNode raise(MalList args) {
    throw new MalException(args.get(0));
  }

  static Trampoline<MalNode> apply(MalList args) {
    var function = (MalWithLambda) args.get(0);
    var remaining = args.tail();
    PVector<MalNode> arguments = ArrayPVector.empty();

    for (var i = 0; i < remaining.size() - 1; i++) {
      arguments = arguments.plus(remaining.get(i));
    }

    var last = remaining.get(remaining.size() - 1);
    if (last instanceof MalSequence seq) {
      for (var value : seq) {
        arguments = arguments.plus(value);
      }
    } else {
      arguments = arguments.plus(last);
    }

    return function.apply(list(arguments));
  }

  static Trampoline<MalNode> map(MalList args) {
    var function = (MalWithLambda) args.get(0);

    if (args.size() == 1) {
      return done(transducer(rf -> reducingFn(
          (acc, value) -> function.apply(listOf(value)).flatMap(mapped -> step(rf, acc, mapped)),
          acc -> complete(rf, acc))));
    }

    var seq = toSeq(args.get(1));
    if (seq instanceof MalCollection col) {
      return traverse(col.values(), current -> function.apply(listOf(current))).map(MalNode::list);
    }
    return done(mapLazy(function, seq));
  }

  private static MalNode mapLazy(MalWithLambda function, MalSequence elements) {
    return lazy(() -> mapStep(function, elements.seq()));
  }

  private static MalNode mapStep(MalWithLambda function, MalSequence seq) {
    if (seq == null) {
      return EMPTY_LIST;
    }
    return MalNode.cons(
        function.apply(listOf(seq.head())).run(),
        (MalSequence) mapLazy(function, seq.tail()));
  }

  static Trampoline<MalNode> filter(MalList args) {
    var predicate = (MalWithLambda) args.get(0);

    if (args.size() == 1) {
      return done(filterTransducer(predicate));
    }

    var sequence = toSeq(args.get(1));

    return done(filterLazy(predicate, sequence));
  }

  static Trampoline<MalNode> remove(MalList args) {
    var predicate = (MalWithLambda) args.get(0);

    var inverse = function(
        stepArgs -> predicate.apply(stepArgs).map(result -> bool(!Evaluator.isTruthy(result))));

    if (args.size() == 1) {
      return done(filterTransducer(inverse));
    }

    var sequence = toSeq(args.get(1));

    return done(filterLazy(inverse, sequence));
  }

  private static MalFunction filterTransducer(MalWithLambda predicate) {
    return transducer(rf -> reducingFn(
        (acc, value) -> predicate.apply(listOf(value)).flatMap(result ->
            Evaluator.isTruthy(result) ? step(rf, acc, value) : done(acc)),
        acc -> complete(rf, acc)));
  }

  private static MalNode filterLazy(MalWithLambda predicate, MalSequence sequence) {
    return lazy(() -> filterStep(predicate, sequence.seq()));
  }

  private static MalNode filterStep(MalWithLambda predicate, MalSequence sequence) {
    while (sequence != null) {
      var current = sequence.head();

      if (Evaluator.isTruthy(predicate.apply(listOf(current)).run())) {
        return MalNode.cons(
            current,
            (MalSequence) filterLazy(predicate, sequence.tail()));
      }

      sequence = sequence.tail().seq();
    }

    return EMPTY_LIST;
  }

  static Trampoline<MalNode> take(MalList args) {
    var count = ((MalNumber) args.get(0)).asLong();

    if (count < 0) {
      throw new MalException("take: count must be non-negative");
    }

    if (args.size() == 1) {
      return done(transducer(rf -> {
        var remaining = new AtomicLong(count);
        return reducingFn(
            (acc, value) -> {
              long left = remaining.getAndUpdate(n -> Math.max(n - 1, 0));
              if (left == 0) {
                return done(MalNode.reduced(acc));
              }
              return step(rf, acc, value).map(result ->
                  left == 1 && !(result instanceof MalReduced) ? MalNode.reduced(result) : result);
            },
            acc -> complete(rf, acc));
      }));
    }

    return done(takeLazy(count, toSeq(args.get(1))));
  }

  private static MalNode takeLazy(long count, MalSequence sequence) {
    return lazy(() -> {
      if (count == 0) {
        return EMPTY_LIST;
      }
      return takeStep(count, sequence.seq());
    });
  }

  private static MalNode takeStep(long count, MalSequence sequence) {
    if (count <= 0 || sequence == null) {
      return EMPTY_LIST;
    }

    return MalNode.cons(
        sequence.head(),
        (MalSequence) takeLazy(count - 1, sequence.tail()));
  }

  static Trampoline<MalNode> drop(MalList args) {
    var count = ((MalNumber) args.get(0)).asLong();

    if (count < 0) {
      throw new MalException("drop: count must be non-negative");
    }

    if (args.size() == 1) {
      return done(transducer(rf -> {
        var remaining = new AtomicLong(count);
        return reducingFn(
            (acc, value) -> remaining.getAndUpdate(n -> Math.max(n - 1, 0)) > 0
                ? done(acc)
                : step(rf, acc, value),
            acc -> complete(rf, acc));
      }));
    }

    return done(dropLazy(count, toSeq(args.get(1))));
  }

  private static MalNode dropLazy(long count, MalSequence sequence) {
    return lazy(() -> dropStep(count, sequence.seq()));
  }

  private static MalNode dropStep(long count, MalSequence sequence) {
    while (count > 0 && sequence != null) {
      sequence = sequence.tail().seq();
      count--;
    }

    return sequence != null ? sequence : EMPTY_LIST;
  }

  static Trampoline<MalNode> takeWhile(MalList args) {
    var predicate = (MalWithLambda) args.get(0);

    if (args.size() == 1) {
      return done(transducer(rf -> reducingFn(
          (acc, value) -> predicate.apply(listOf(value)).flatMap(result ->
              Evaluator.isTruthy(result)
                  ? step(rf, acc, value)
                  : done(MalNode.reduced(acc))),
          acc -> complete(rf, acc))));
    }

    return done(takeWhileLazy(predicate, toSeq(args.get(1))));
  }

  private static MalNode takeWhileLazy(MalWithLambda predicate, MalSequence sequence) {
    return lazy(() -> takeWhileStep(predicate, sequence.seq()));
  }

  private static MalNode takeWhileStep(MalWithLambda predicate, MalSequence sequence) {
    if (sequence == null) {
      return EMPTY_LIST;
    }

    var current = sequence.head();

    if (!Evaluator.isTruthy(predicate.apply(listOf(current)).run())) {
      return EMPTY_LIST;
    }

    return MalNode.cons(
        current,
        (MalSequence) takeWhileLazy(predicate, sequence.tail()));
  }

  static Trampoline<MalNode> dropWhile(MalList args) {
    var predicate = (MalWithLambda) args.get(0);

    if (args.size() == 1) {
      return done(transducer(rf -> {
        var dropping = new AtomicBoolean(true);
        return reducingFn(
            (acc, value) -> {
              if (!dropping.get()) {
                return step(rf, acc, value);
              }

              return predicate.apply(listOf(value)).flatMap(result -> {
                if (Evaluator.isTruthy(result)) {
                  return done(acc);
                }

                dropping.set(false);
                return step(rf, acc, value);
              });
            },
            acc -> complete(rf, acc));
      }));
    }

    return done(dropWhileLazy(predicate, toSeq(args.get(1))));
  }

  private static MalNode dropWhileLazy(MalWithLambda predicate, MalSequence sequence) {
    return lazy(() -> dropWhileStep(predicate, sequence.seq()));
  }

  private static MalNode dropWhileStep(MalWithLambda predicate, MalSequence sequence) {
    var current = sequence;

    while (current != null) {
      if (!Evaluator.isTruthy(predicate.apply(listOf(current.head())).run())) {
        return current;
      }
      current = current.tail().seq();
    }

    return EMPTY_LIST;
  }

  static Trampoline<MalNode> partitionAll(MalList args) {
    var size = ((MalNumber) args.get(0)).asLong();
    if (size <= 0) {
      throw new MalException("partition-all: size must be positive");
    }

    if (args.size() == 2) {
      return done(partitionLazy(size, toSeq(args.get(1))));
    }

    return done(transducer(rf -> {
      var buffer = new ArrayList<MalNode>();
      return reducingFn(
          (acc, value) -> {
            buffer.add(value);
            if (buffer.size() < size) {
              return done(acc);
            }
            var chunk = vector(buffer);
            buffer.clear();
            return step(rf, acc, chunk);
          },
          acc -> {
            if (buffer.isEmpty()) {
              return complete(rf, acc);
            }
            var chunk = vector(buffer);
            buffer.clear();
            return step(rf, acc, chunk).flatMap(result -> complete(rf, unwrap(result)));
          });
    }));
  }

  private static MalNode partitionLazy(long size, MalSequence sequence) {
    return lazy(() -> {
      var chunk = new ArrayList<MalNode>();
      var current = sequence;
      while (chunk.size() < size && current.seq() != null) {
        chunk.add(current.head());
        current = current.tail();
      }
      if (chunk.isEmpty()) {
        return EMPTY_LIST;
      }
      return MalNode.cons(vector(chunk), (MalSequence) partitionLazy(size, current));
    });
  }

  private static MalFunction reducingFn(
      BiFunction<MalNode, MalNode, Trampoline<MalNode>> step,
      Function<MalNode, Trampoline<MalNode>> completion) {
    return function(args -> switch (args.size()) {
      case 1 -> completion.apply(args.get(0));
      case 2 -> step.apply(args.get(0), args.get(1));
      default -> throw new MalException("reducing fn: expected 1..2 arguments but got " + args.size());
    });
  }

  private static Trampoline<MalNode> step(MalWithLambda rf, MalNode acc, MalNode value) {
    return rf.apply(listOf(acc, value));
  }

  private static Trampoline<MalNode> complete(MalWithLambda rf, MalNode acc) {
    return rf.apply(listOf(acc));
  }

  private static MalNode unwrap(MalNode node) {
    return node instanceof MalReduced(var value) ? value : node;
  }

  static Trampoline<MalNode> transduce(MalList args) {
    var transducer = (MalWithLambda) args.get(0);
    var f = (MalWithLambda) args.get(1);
    var init = args.get(2);
    var sequence = toSeq(args.get(3));

    var base = reducingFn(
        (acc, value) -> step(f, acc, value),
        Trampoline::done);

    return transducer.apply(listOf(base)).flatMap(result -> {
      if (result instanceof MalWithLambda rf) {
        return reduceLoop(sequence.iterator(), rf, init)
            .flatMap(acc -> complete(rf, acc));
      }
      throw new MalException("transduce: invalid transducer result");
    });
  }

  static Trampoline<MalNode> reduce(MalList args) {
    var reducer = (MalWithLambda) args.get(0);
    var collection = toSeq(args.get(args.size() - 1));
    var iterator = collection.iterator();

    if (args.size() == 3) {
      return reduceLoop(iterator, reducer, args.get(1));
    }

    if (!iterator.hasNext()) {
      return reducer.apply(EMPTY_LIST);
    }

    return reduceLoop(iterator, reducer, iterator.next());
  }

  private static Trampoline<MalNode> reduceLoop(
      Iterator<MalNode> iterator, MalWithLambda reducer, MalNode accumulator) {
    return more(() -> {
      if (!iterator.hasNext()) {
        return done(accumulator);
      }

      var value = iterator.next();

      return reducer.apply(listOf(accumulator, value)).flatMap(result ->
          switch (result) {
            case MalReduced(var v) -> done(v);
            default -> reduceLoop(iterator, reducer, result);
          });
    });
  }

  static Trampoline<MalNode> comp(MalList args) {
    var functions = args.values().stream().map(MalWithLambda.class::cast).toList();

    return done(function(input -> {
      Trampoline<MalNode> result = done(input.get(0));
      for (var current : functions.reversed()) {
        result = result.flatMap(value -> current.apply(listOf(value)));
      }
      return result;
    }));
  }

  static MalNode newReducingFn(MalList args) {
    var onStep = (MalWithLambda) args.get(0);
    var onComplete = (MalWithLambda) args.get(1);
    return reducingFn(
        (acc, value) -> step(onStep, acc, value),
        acc -> complete(onComplete, acc));
  }

  static Trampoline<MalNode> into(MalList args) {
    if (!(args.get(0) instanceof MalCollection target)) {
      throw new MalException("invalid target value");
    }

    MalWithLambda transducer;
    MalNode collection;

    if (args.size() == 2) {
      transducer = function(rfArgs -> done(rfArgs.get(0)));
      collection = args.get(1);
    } else {
      transducer = (MalWithLambda) args.get(1);
      collection = args.get(2);
    }

    var reducer = function(reducerArgs -> done(conj(reducerArgs)));

    return transduce(listOf(transducer, reducer, target, collection));
  }

  static MalNode isNil(MalList args) {
    return bool(args.get(0).equals(NIL));
  }

  static MalNode isTrue(MalList args) {
    return bool(args.get(0).equals(TRUE));
  }

  static MalNode isFalse(MalList args) {
    return bool(args.get(0).equals(FALSE));
  }

  static MalNode isSymbol(MalList args) {
    return bool(args.get(0) instanceof MalSymbol);
  }

  static MalNode isKeyword(MalList args) {
    return bool(args.get(0) instanceof MalKeyword);
  }

  static MalNode isVector(MalList args) {
    return bool(args.get(0) instanceof MalVector);
  }

  static MalNode isSequential(MalList args) {
    return bool(args.get(0) instanceof MalSequence);
  }

  static MalNode isMap(MalList args) {
    return bool(args.get(0) instanceof MalMap);
  }

  static MalNode get(MalList args) {
    if (args.get(0).equals(NIL)) {
      return NIL;
    }
    var map = (MalMap) args.get(0);
    var key = (MalKey) args.get(1);
    return map.get(key);
  }

  static MalNode contains(MalList args) {
    var map = (MalMap) args.get(0);
    var key = (MalKey) args.get(1);
    return bool(map.contains(key));
  }

  static MalNode keys(MalList args) {
    var map = (MalMap) args.get(0);
    return list(map.keys());
  }

  static MalNode vals(MalList args) {
    var map = (MalMap) args.get(0);
    return list(map.values());
  }

  static MalNode symbol(MalList args) {
    var name = (MalString) args.get(0);
    return MalNode.symbol(name.value());
  }

  static MalNode keyword(MalList args) {
    var param = args.get(0);
    if (param instanceof MalKeyword keyword) {
      return keyword;
    }
    var name = (MalString) param;
    return MalNode.keyword(name.value());
  }

  static MalNode assoc(MalList args) {
    var map = (MalMap) args.get(0);
    var entries = MalNode.map(args.values().minus(0));
    return map.addAll(entries.map());
  }

  static MalNode dissoc(MalList args) {
    var map = (MalMap) args.get(0);
    var keys = args.values().minus(0).stream().map(MalKey.class::cast).toList();
    return map.removeAll(keys);
  }

  static MalNode readLine(MalList args) {
    var prompt = (MalString) args.get(0);
    return Readline.safeReadline(prompt.value());
  }

  static MalNumber timeMs() {
    return number(System.currentTimeMillis());
  }

  static MalNode meta(MalList args) {
    var meta = args.get(0).meta();
    return meta != null ? meta : NIL;
  }

  static MalNode withMeta(MalList args) {
    return args.get(0).withMeta(args.get(1));
  }

  static MalNode isFunction(MalList args) {
    return bool(args.get(0) instanceof MalFunction);
  }

  static MalNode isString(MalList args) {
    return bool(args.get(0) instanceof MalString);
  }

  static MalNode isNumber(MalList args) {
    return bool(args.get(0) instanceof MalNumber);
  }

  static MalNode seq(MalList args) {
    return switch (args.get(0)) {
      case MalList(var values, _) when values.isEmpty() -> NIL;
      case MalVector(var values, _) when values.isEmpty() -> NIL;
      case MalString(var value, _) when value.isEmpty() -> NIL;
      case MalMap(var values, _) when values.isEmpty() -> NIL;
      case MalVector(var values, _) -> list(values);
      case MalString(var value, _) -> asList(value);
      case MalMap(var values, _) -> asList(values);
      case MalSequence seq when seq.seq() == null -> NIL;
      default -> args.get(0);
    };
  }

  static MalNode conj(MalList args) {
    return switch (args.get(0)) {
      case MalList(var values, _) -> {
        var newValues = values;
        for (var i : args.tail()) {
          newValues = newValues.plus(0, i);
        }
        yield list(newValues);
      }
      case MalVector(var values, _) -> {
        var newValues = values;
        for (var i : args.tail()) {
          newValues = newValues.plus(i);
        }
        yield vector(newValues);
      }
      default -> throw invalidArgumentTypes("conj", args, null);
    };
  }

  static MalNode typeOf(MalList args) {
    if (args.isEmpty()) {
      return NIL;
    }
    return string(args.get(0).getClass().getSimpleName());
  }

  static MalNode join(MalList args) {
    var fiber = (MalFiber) args.get(0);
    return fiber.join();
  }

  static MalNode cancel(MalList args) {
    var fiber = (MalFiber) args.get(0);
    return bool(fiber.cancel());
  }

  static MalNode sleep(MalList args) {
    var seconds = (MalNumber) args.get(0);
    try {
      Thread.sleep(Duration.ofSeconds(seconds.asInt()));
    } catch (InterruptedException e) {
      throw new Trampoline.Interrupted();
    }
    return NIL;
  }

  static MalNode isInstance(MalList args) {
    var obj = (MalWrapper) args.get(0);
    var className = (MalString) args.get(1);
    try {
      var clazz = Class.forName(className.value());
      return bool(clazz.isInstance(obj.value()));
    } catch (ClassNotFoundException e) {
      throw new MalException("class not found: " + className.value(), e);
    }
  }

  static MalNode reduced(MalList args) {
    return MalNode.reduced(args.get(0));
  }

  static MalNode isReduced(MalList args) {
    return bool(args.get(0) instanceof MalReduced);
  }

  // max number of arguments for functions that accept any number of them
  int MANY = Integer.MAX_VALUE;

  Map<String, MalNode> NS = Map.ofEntries(
    def("prn", 0, MANY, lambda(Core::prn)),
    def("println", 0, MANY, lambda(Core::println)),
    def("list", 0, MANY, lambda(MalNode::toList)),
    def("list?", 1, 1, lambda(Core::isList)),
    def("empty?", 1, 1, lambda(Core::isEmpty)),
    def("count", 1, 1, lambda(Core::count)),
    def("+", 2, 2, lambda(Core::sum)),
    def("-", 2, 2, lambda(Core::sub)),
    def("*", 2, 2, lambda(Core::mul)),
    def("/", 2, 2, lambda(Core::div)),
    def("%", 2, 2, lambda(Core::mod)),
    def("=", 2, 2, lambda(Core::eq)),
    def(">", 2, 2, lambda(Core::gt)),
    def(">=", 2, 2, lambda(Core::gte)),
    def("<", 2, 2, lambda(Core::lt)),
    def("<=", 2, 2, lambda(Core::lte)),
    def("pr-str", 0, MANY, lambda(Core::prStr)),
    def("str", 0, MANY, lambda(Core::str)),
    def("read-string", 1, 1, lambda(Core::readString)),
    def("slurp", 1, 1, lambda(Core::slurp)),
    def("atom", 1, 1, lambda(Core::atom)),
    def("atom?", 1, 1, lambda(Core::isAtom)),
    def("deref", 1, 1, lambda(Core::deref)),
    def("reset!", 2, 2, lambda(Core::reset)),
    def("swap!", 2, MANY, Core::swap),
    def("cons", 2, 2, lambda(Core::cons)),
    def("concat", 0, MANY, lambda(Core::concat)),
    def("vec", 1, 1, lambda(Core::vec)),
    def("macro?", 1, 1, lambda(Core::isMacro)),
    def("nth", 2, 2, lambda(Core::nth)),
    def("first", 1, 1, lambda(Core::first)),
    def("rest", 1, 1, lambda(Core::rest)),
    def("throw", 1, 1, lambda(Core::raise)),
    def("apply", 2, MANY, Core::apply),
    def("map", 1, 2, Core::map),
    def("filter", 1, 2, Core::filter),
    def("remove", 1, 2, Core::remove),
    def("take", 1, 2, Core::take),
    def("drop", 1, 2, Core::drop),
    def("take-while", 1, 2, Core::takeWhile),
    def("drop-while", 1, 2, Core::dropWhile),
    def("partition-all", 1, 2, Core::partitionAll),
    def("transduce", 4, 4, Core::transduce),
    def("into", 2, 3, Core::into),
    def("reduce", 2, 3, Core::reduce),
    def("comp", 1, MANY, Core::comp),
    def("reducing-fn", 2, 2, lambda(Core::newReducingFn)),
    def("nil?", 1, 1, lambda(Core::isNil)),
    def("true?", 1, 1, lambda(Core::isTrue)),
    def("false?", 1, 1, lambda(Core::isFalse)),
    def("symbol?", 1, 1, lambda(Core::isSymbol)),
    def("keyword?", 1, 1, lambda(Core::isKeyword)),
    def("vector?", 1, 1, lambda(Core::isVector)),
    def("sequential?", 1, 1, lambda(Core::isSequential)),
    def("map?", 1, 1, lambda(Core::isMap)),
    def("contains?", 2, 2, lambda(Core::contains)),
    def("symbol", 1, 1, lambda(Core::symbol)),
    def("keyword", 1, 1, lambda(Core::keyword)),
    def("vector", 0, MANY, lambda(MalNode::toVector)),
    def("get", 1, 2, lambda(Core::get)),
    def("keys", 1, 1, lambda(Core::keys)),
    def("vals", 1, 1, lambda(Core::vals)),
    def("hash-map", 0, MANY, lambda(MalNode::map)),
    def("assoc", 1, MANY, lambda(Core::assoc)),
    def("dissoc", 1, MANY, lambda(Core::dissoc)),
    def("readline", 1, 1, lambda(Core::readLine)),
    def("time-ms", 0, 0, lambda(_ -> timeMs())),
    def("meta", 1, 1, lambda(Core::meta)),
    def("with-meta", 2, 2, lambda(Core::withMeta)),
    def("fn?", 1, 1, lambda(Core::isFunction)),
    def("string?", 1, 1, lambda(Core::isString)),
    def("number?", 1, 1, lambda(Core::isNumber)),
    def("seq", 1, 1, lambda(Core::seq)),
    def("conj", 1, MANY, lambda(Core::conj)),
    def("type-of", 1, 1, lambda(Core::typeOf)),
    def("join", 1, 1, lambda(Core::join)),
    def("cancel", 1, 1, lambda(Core::cancel)),
    def("sleep", 1, 1, lambda(Core::sleep)),
    def("instance?", 2, 2, lambda(Core::isInstance)),
    def("reduced", 1, 1, lambda(Core::reduced)),
    def("reduced?", 1, 1, lambda(Core::isReduced))
  );

  // checks the number of arguments, and reports wrong argument types as a mal error
  // instead of the java ClassCastException thrown by the casts in the functions above
  private static Map.Entry<String, MalNode> def(String name, int min, int max, MalLambda lambda) {
    return entry(name, function(args -> {
      int n = args.size();
      if (n < min || n > max) {
        throw new MalException(name + ": expected " + expectedArgs(min, max) + " argument(s) but got " + n);
      }
      try {
        return lambda.apply(args);
      } catch (ClassCastException e) {
        throw invalidArgumentTypes(name, args, e);
      }
    }));
  }

  private static MalException invalidArgumentTypes(String name, MalList args, Throwable cause) {
    var types = args.values().stream().map(Core::typeName).collect(joining(", "));
    return new MalException(name + ": invalid argument types: " + types, cause);
  }

  private static String expectedArgs(int min, int max) {
    if (min == max) {
      return String.valueOf(min);
    }
    if (max == MANY) {
      return "at least " + min;
    }
    return min + ".." + max;
  }

  private static String typeName(MalNode node) {
    return switch (node) {
      case MalConstant(var name) when name.equals("nil") -> "nil";
      case MalConstant _ -> "boolean";
      case MalNumber _ -> "number";
      case MalString _ -> "string";
      case MalKeyword _ -> "keyword";
      case MalSymbol _ -> "symbol";
      case MalList _ -> "list";
      case MalVector _ -> "vector";
      case MalSequence _ -> "seq";
      case MalMap _ -> "map";
      case MalAtom _ -> "atom";
      case MalMacro _ -> "macro";
      case MalFunction _ -> "function";
      case MalFiber _ -> "fiber";
      case MalWrapper _ -> "object";
      case MalError _ -> "error";
      case MalReduced _ -> "reduced";
    };
  }

  // nil, strings and maps can be used where a sequence is expected, like in seq
  private static MalSequence toSeq(MalNode node) {
    return switch (node) {
      case MalConstant _ when node == NIL -> EMPTY_LIST;
      case MalString(var value, _) -> asList(value);
      case MalMap(var values, _) -> asList(values);
      default -> (MalSequence) node;
    };
  }

  private static MalList asList(String string) {
    return list(string.chars().mapToObj(Character::toString).map(MalNode::string).toList());
  }

  private static MalList asList(PMap<MalKey, MalNode> map) {
    return list(map.entrySet().stream().map(Core::entryToVector).toList());
  }

  private static MalVector entryToVector(Map.Entry<MalKey, MalNode> entry) {
    return vectorOf(entry.getKey(), entry.getValue());
  }

  private static MalFunction transducer(Function<MalWithLambda, MalNode> transform) {
    return function(rfArgs -> {
      var rf = (MalWithLambda) rfArgs.get(0);
      return done(transform.apply(rf));
    });
  }
}
