/*
 * Copyright (c) 2024-2027, Antonio Gabriel Muñoz Conejo <me at tonivade dot es>
 * Distributed under the terms of the MIT License
 */
package mal;

@FunctionalInterface
interface Transducer {

  Reducer apply(Reducer reducer);
}