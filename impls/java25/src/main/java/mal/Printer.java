/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

import static java.util.Objects.requireNonNullElse;
import static java.util.stream.Collectors.joining;
import static mal.Trampoline.done;
import static mal.Trampoline.more;
import static mal.Trampoline.traverse;
import static mal.Trampoline.zip;

import mal.MalNode.MalAtom;
import mal.MalNode.MalConstant;
import mal.MalNode.MalError;
import mal.MalNode.MalFiber;
import mal.MalNode.MalFunction;
import mal.MalNode.MalKeyword;
import mal.MalNode.MalMacro;
import mal.MalNode.MalMap;
import mal.MalNode.MalNumber;
import mal.MalNode.MalSequence;
import mal.MalNode.MalString;
import mal.MalNode.MalSymbol;
import mal.MalNode.MalTransducer;
import mal.MalNode.MalVector;
import mal.MalNode.MalWrapper;

class Printer {

  static String print(MalNode val, boolean pretty) {
    return safePrint(val, pretty).run();
  }

  static Trampoline<String> safePrint(MalNode val, boolean pretty) {
    return more(() -> {
      return switch (val) {
        case MalConstant(var name) -> done(name);
        case MalSymbol(var name, _) -> done(name);
        case MalString(var value, _) when !pretty -> done(value);
        case MalString(var value, _) -> done("\"" + escape(value) + "\"");
        case MalKeyword(var value, _) -> done(":" + value);
        case MalNumber number -> done(Long.toString(number.asLong()));
        case MalVector(var list, _) -> {
          yield traverse(list, m -> safePrint(m, pretty))
            .map(l -> l.stream().collect(joining(" ", "[", "]")));
        }
        case MalSequence sequence when sequence.isEmpty() -> done("()");
        case MalSequence sequence -> {
          yield traverse(sequence, m -> safePrint(m, pretty))
            .map(l -> l.stream().collect(joining(" ", "(", ")")));
        }
        case MalMap(var map, _) -> {
          yield traverse(map.entrySet(), entry -> zip(safePrint(entry.getKey(), pretty), safePrint(entry.getValue(), pretty), Printer::concat))
            .map(l -> l.stream().collect(joining(" ", "{", "}")));
        }
        case MalAtom atom -> safePrint(atom.getValue(), pretty).map(str -> "(atom " + str + ")");
        case MalFunction _ -> done("#function");
        case MalMacro _ -> done("#function");
        case MalFiber _ -> done("#fiber");
        case MalTransducer _ -> done("#transducer");
        case MalWrapper(var wrapped, _) when !pretty -> done(wrapped.toString());
        case MalWrapper(var wrapped, _) -> done("\"" + escape(wrapped.toString()) + "\"");
        case MalError(var exception, _) when exception instanceof MalException malException -> done(malException.getMessage(pretty));
        case MalError(var exception, _) -> done(message(exception));
      };
    });
  }

  // some java exceptions have no message, the class name is better than printing null
  static String message(Throwable e) {
    return requireNonNullElse(e.getMessage(), e.getClass().getName());
  }

  private static String concat(String a, String b) {
    return a + " " + b;
  }

  // mal only escapes backslash, double quote and newline, any other character is printed as is
  private static String escape(String value) {
    return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
  }
}
