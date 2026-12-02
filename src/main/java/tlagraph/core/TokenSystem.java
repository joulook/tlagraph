package tlagraph.core;

import java.util.List;
import java.util.SortedMap;

/**
 * A token system: initial states and, at every state, the steps of the eligible tokens.
 *
 * <p>Requirements on an implementation (footprint soundness):
 * <ul>
 *   <li>(FS1) the read map of a step records values of the state at which it is taken;</li>
 *   <li>(FS2) at any state that agrees with the read map of a step, the same token has the same read map and
 *       the same write map, and it has a step there unless the write map changes nothing at that state;</li>
 *   <li>a step changes the state, and the state after it is the state before it with the write map applied;</li>
 *   <li>a token has at most one step at a state.</li>
 * </ul>
 *
 * (FS2) speaks of all states, reachable or not. Behind these requirements is a partial function
 * {@code ev(token, valuation)} that gives a footprint (read map, write map) also where the write map changes
 * nothing, and satisfies (FS1) and (FS2) as in {@code Mazurkiewicz/Tla/System.lean}; {@link #steps} lists
 * exactly its outcomes that change the state, once per token. An implementation that claims the theorems of
 * that development must have such a function; this interface does not show it, and {@code FootprintCheck}
 * cannot test it where no step exists.
 *
 * <p>All methods are functions without side effects: equal states give equal lists. States are immutable. Two
 * states are equal exactly when their {@link #cells} are equal. The lists of initial states and of steps are
 * finite, and so is every valuation. The set of cells is fixed, unless the system has an {@link #absent} value:
 * then the cells are all the names a valuation may have, a valuation lists those that do not have the absent
 * value, and a read map may read a whole family of them at once (see {@link Step}). The explorations need
 * two tests only, whether two steps are independent and whether a step changes the state, and both are
 * decided on the finite maps of the steps; no list of all cells is used.
 *
 * @param <S> the type of states; states must have value equality
 */
public interface TokenSystem<S> {
  /** The initial states, without repetition. */
  List<S> initialStates();

  /** The steps at {@code state}: one for each eligible token. */
  List<Step<S>> steps(S state);

  /**
   * The valuation of a state: the value of every cell, by cell name. Values are immutable and not null, and
   * their {@code equals} and {@code hashCode} are those of the values of the system (two expressions of one
   * value are equal).
   */
  SortedMap<String, Object> cells(S state);

  /**
   * The value of the cells that a valuation leaves out, or null if valuations leave out no cell. A system with
   * cells that come and go (the presence of an element in a set) gives every such cell this value while it is
   * not there: a read map may then give this value to a cell that the valuation has no entry for, and a write
   * of this value takes the entry away.
   */
  default Object absent() {
    return null;
  }

  /** A printable form of a state. */
  default String render(S state) {
    return String.valueOf(state);
  }
}
