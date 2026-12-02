package tlagraph.rules;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A token given by the cells it reads and a function of their values.
 *
 * <p>The function is applied to the state with every cell outside {@link #reads} set to 0, so it cannot depend on
 * a cell that is not listed. It returns {@code null} if the token is not defined, otherwise the writes as pairs
 * {@code {cell, value}}; for a cell listed twice the first value counts.
 */
public final class Rule {
  /** The name of the token. */
  final String name;
  /** The cells the function may look at; all other cells are given to it as 0. */
  final int[] reads;
  /**
   * The function of the token: from the state with unlisted cells set to 0, null if the token has no step, else the
   * writes as pairs {@code {cell, value}}.
   */
  final Function<IntState, int[][]> body;

  /**
   * @param name the name of the token
   * @param reads the cells the function may look at
   * @param body the function: null if the token has no step, else the writes as pairs {@code {cell, value}}
   */
  public Rule(String name, int[] reads, Function<IntState, int[][]> body) {
    this.name = name;
    this.reads = reads.clone();
    this.body = body;
  }

  /** A rule with a guard: the writes are made if the guard holds. */
  public static Rule guarded(String name, int[] reads, Predicate<IntState> guard,
      Function<IntState, int[][]> writes) {
    return new Rule(name, reads, s -> guard.test(s) ? writes.apply(s) : null);
  }
}
