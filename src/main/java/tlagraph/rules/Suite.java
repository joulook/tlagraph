package tlagraph.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * A suite of small models, as rule systems, with their expected numbers: the number of complete graphs
 * ({@code sem}), the number of consistent graphs ({@code valid}) and a bound on the length of runs.
 *
 * <p>The numbers of complete graphs, and the numbers of consistent graphs where {@code validProved} is true,
 * are machine-checked results about these models. The other numbers of consistent graphs were computed, not
 * proved; the reference enumeration of this repository gives the same.
 */
public final class Suite {
  /** Not instantiated: the class has static members only. */
  private Suite() {}

  /** A model with its expected numbers. */
  public static final class Model {
    /** The name of the model, used to print it. */
    public final String name;
    /** The model as a rule system. */
    public final RuleSystem system;
    /** An upper bound on the length of every run of the model. */
    public final int bound;
    /** The expected number of complete graphs (the semantics of the model). */
    public final long sem;
    /** The expected number of consistent graphs, the empty one included. */
    public final long valid;
    /** True if {@link #valid} is a machine-checked result; false if it was computed only. */
    public final boolean validProved;

    /**
     * @param name the name of the model
     * @param system the model
     * @param bound an upper bound on the length of runs
     * @param sem the expected number of complete graphs
     * @param valid the expected number of consistent graphs
     * @param validProved whether {@code valid} is machine-checked
     */
    Model(String name, RuleSystem system, int bound, long sem, long valid, boolean validProved) {
      this.name = name;
      this.system = system;
      this.bound = bound;
      this.sem = sem;
      this.valid = valid;
      this.validProved = validProved;
    }

    /** Returns the name of the model. */
    @Override
    public String toString() {
      return name;
    }
  }

  /** The cells a rule reads, written as a list of arguments. */
  private static int[] r(int... cells) {
    return cells;
  }

  /**
   * The writes of a rule from a flat list {@code cell1, value1, cell2, value2, ...}, as pairs {@code {cell, value}}.
   */
  private static int[][] w(int... pairs) {
    int[][] out = new int[pairs.length / 2][];
    for (int i = 0; i < out.length; i++) {
      out[i] = new int[] {pairs[2 * i], pairs[2 * i + 1]};
    }
    return out;
  }

  /** The state with {@code k} cells, all holding 0. */
  private static IntState zero(int k) {
    return new IntState(new int[k]);
  }

  /** The models of the suite, in a fixed order. */
  public static List<Model> models() {
    List<Model> m = new ArrayList<>();

    m.add(new Model("S1", new RuleSystem(zero(1),
        Rule.guarded("P", r(0), s -> s.get(0) == 0, s -> w(0, 1)),
        Rule.guarded("Q", r(0), s -> s.get(0) == 0, s -> w(0, 2))), 1, 2, 3, true));

    m.add(new Model("S1b", new RuleSystem(zero(1),
        Rule.guarded("P", r(0), s -> s.get(0) == 0, s -> w(0, 1)),
        Rule.guarded("Q", r(0), s -> s.get(0) == 0, s -> w(0, 1))), 1, 2, 3, false));

    m.add(new Model("S2", new RuleSystem(zero(3),
        Rule.guarded("P", r(0), s -> true, s -> w(1, s.get(0) == 0 ? 1 : 2)),
        Rule.guarded("Q", r(), s -> true, s -> w(0, 1)),
        Rule.guarded("R", r(1), s -> s.get(1) == 1, s -> w(2, 1))), 4, 3, 9, false));

    m.add(new Model("S3", new RuleSystem(zero(3),
        Rule.guarded("P", r(0, 1), s -> true, s -> w(2, s.get(0) + s.get(1))),
        Rule.guarded("Q", r(), s -> true, s -> w(0, 1)),
        Rule.guarded("R", r(), s -> true, s -> w(1, 1))), 4, 3, 11, false));

    m.add(new Model("S4", new RuleSystem(zero(3),
        Rule.guarded("P", r(0), s -> s.get(0) == 0, s -> w(0, 1, 2, 1)),
        Rule.guarded("Q", r(1), s -> s.get(1) == 0, s -> w(1, 1, 2, 2))), 2, 2, 5, true));

    m.add(new Model("S4b", new RuleSystem(zero(3),
        Rule.guarded("P", r(0), s -> s.get(0) == 0, s -> w(0, 1, 2, 1)),
        Rule.guarded("Q", r(1), s -> s.get(1) == 0, s -> w(1, 1, 2, 1))), 2, 2, 5, false));

    m.add(new Model("S5", new RuleSystem(zero(4),
        Rule.guarded("P", r(0, 2), s -> s.get(0) == 0, s -> w(0, 1, 2, s.get(2) + 1)),
        Rule.guarded("Q", r(1, 2), s -> s.get(1) == 0, s -> w(1, 1, 3, s.get(2)))), 2, 2, 5, true));

    m.add(new Model("S6", new RuleSystem(zero(3),
        Rule.guarded("P", r(1, 0), s -> s.get(1) == 0 && s.get(0) == 0, s -> w(1, 1)),
        Rule.guarded("Q", r(2, 0), s -> s.get(2) == 0 && s.get(0) == 0, s -> w(2, 1))), 2, 1, 4, true));

    m.add(new Model("S7", new RuleSystem(zero(5),
        Rule.guarded("P", r(0, 4), s -> s.get(0) == 0, s -> w(0, 1, 2, s.get(4), 4, 1)),
        Rule.guarded("Q", r(1, 4), s -> s.get(1) == 0, s -> w(1, 1, 3, s.get(4), 4, 2))), 2, 2, 5, false));

    m.add(new Model("S8w(3)", new RuleSystem(zero(3),
        Rule.guarded("W1", r(0), s -> s.get(0) == 0, s -> w(0, 1)),
        Rule.guarded("W2", r(1), s -> s.get(1) == 0, s -> w(1, 1)),
        Rule.guarded("W3", r(2), s -> s.get(2) == 0, s -> w(2, 1))), 3, 1, 8, true));

    m.add(new Model("S8r(2)", new RuleSystem(zero(3),
        Rule.guarded("R1", r(0, 2), s -> s.get(0) == 0, s -> w(0, 1 + s.get(2))),
        Rule.guarded("R2", r(1, 2), s -> s.get(1) == 0, s -> w(1, 1 + s.get(2))),
        Rule.guarded("W", r(), s -> true, s -> w(2, 1))), 3, 4, 13, false));

    m.add(new Model("S9", new RuleSystem(zero(2),
        Rule.guarded("P", r(0), s -> s.get(0) == 1, s -> w(1, 1)),
        Rule.guarded("Q", r(), s -> true, s -> w(0, 1))), 2, 1, 3, true));

    m.add(new Model("S10", new RuleSystem(zero(2),
        Rule.guarded("P", r(), s -> true, s -> w(0, 1)),
        Rule.guarded("Q", r(), s -> true, s -> w(1, 1))), 2, 1, 4, false));

    m.add(new Model("S11", new RuleSystem(new IntState(1),
        Rule.guarded("P", r(0), s -> s.get(0) == 1, s -> w(0, 1))), 0, 1, 1, false));

    m.add(new Model("S12", new RuleSystem(zero(3),
        Rule.guarded("Q", r(), s -> true, s -> w(0, 1, 1, 1)),
        Rule.guarded("P", r(0, 1), s -> s.get(0) == 1 && s.get(1) == 0, s -> w(2, 1))), 1, 1, 2, false));

    m.add(new Model("S13", new RuleSystem(zero(3),
        Rule.guarded("E1", r(0, 2), s -> s.get(0) == 0 && s.get(2) == 0, s -> w(2, 1, 0, 1)),
        Rule.guarded("X1", r(0), s -> s.get(0) == 1, s -> w(2, 0, 0, 2)),
        Rule.guarded("E2", r(1, 2), s -> s.get(1) == 0 && s.get(2) == 0, s -> w(2, 1, 1, 1)),
        Rule.guarded("X2", r(1), s -> s.get(1) == 1, s -> w(2, 0, 1, 2))), 4, 2, 9, true));

    m.add(new Model("S15", new RuleSystem(zero(2),
        Rule.guarded("P", r(1), s -> s.get(1) == 0, s -> w(0, 1)),
        Rule.guarded("Q", r(0), s -> s.get(0) == 0, s -> w(1, 1))), 1, 2, 3, false));

    m.add(new Model("S16", new RuleSystem(zero(1),
        Rule.guarded("T1", r(0), s -> s.get(0) == 1, s -> w(0, 2)),
        Rule.guarded("T2", r(0), s -> s.get(0) == 1, s -> w(0, 2)),
        Rule.guarded("T3", r(0), s -> s.get(0) == 0, s -> w(0, 1))), 2, 2, 4, false));

    m.add(new Model("fork", new RuleSystem(zero(2),
        Rule.guarded("A", r(0, 1), s -> s.get(0) == 0 && s.get(1) == 0, s -> w(0, 1, 1, 1)),
        Rule.guarded("B", r(0), s -> s.get(0) == 0, s -> w(0, 2)),
        Rule.guarded("C", r(1), s -> s.get(1) == 0, s -> w(1, 2))), 2, 2, 5, true));

    // Two-phase commit with two resource managers. Cells: rm1 = 0, rm2 = 1 (working 0, prepared 1,
    // committed 2, aborted 3), tm = 2 (init 0, committed 1, aborted 2), tp1 = 3, tp2 = 4,
    // prep1 = 5, prep2 = 6, commit = 7, abort = 8.
    m.add(new Model("S14", new RuleSystem(zero(9),
        Rule.guarded("Prepare1", r(0), s -> s.get(0) == 0, s -> w(0, 1, 5, 1)),
        Rule.guarded("Prepare2", r(1), s -> s.get(1) == 0, s -> w(1, 1, 6, 1)),
        Rule.guarded("RcvPrepared1", r(2, 5), s -> s.get(2) == 0 && s.get(5) == 1, s -> w(3, 1)),
        Rule.guarded("RcvPrepared2", r(2, 6), s -> s.get(2) == 0 && s.get(6) == 1, s -> w(4, 1)),
        Rule.guarded("Commit", r(2, 3, 4), s -> s.get(2) == 0 && s.get(3) == 1 && s.get(4) == 1,
            s -> w(2, 1, 7, 1)),
        Rule.guarded("Abort", r(2), s -> s.get(2) == 0, s -> w(2, 2, 8, 1)),
        Rule.guarded("ChooseAbort1", r(0), s -> s.get(0) == 0, s -> w(0, 3)),
        Rule.guarded("ChooseAbort2", r(1), s -> s.get(1) == 0, s -> w(1, 3)),
        Rule.guarded("RcvCommit1", r(7), s -> s.get(7) == 1, s -> w(0, 2)),
        Rule.guarded("RcvCommit2", r(7), s -> s.get(7) == 1, s -> w(1, 2)),
        Rule.guarded("RcvAbort1", r(8), s -> s.get(8) == 1, s -> w(0, 3)),
        Rule.guarded("RcvAbort2", r(8), s -> s.get(8) == 1, s -> w(1, 3))), 7, 17, 69, true));

    // Two-phase commit with three resource managers. Cells: rm_r = r - 1, tm = 3, tp_r = 3 + r,
    // prep_r = 6 + r, commit = 10, abort = 11.
    m.add(new Model("TP3", new RuleSystem(zero(12),
        Rule.guarded("Prepare1", r(0), s -> s.get(0) == 0, s -> w(0, 1, 7, 1)),
        Rule.guarded("Prepare2", r(1), s -> s.get(1) == 0, s -> w(1, 1, 8, 1)),
        Rule.guarded("Prepare3", r(2), s -> s.get(2) == 0, s -> w(2, 1, 9, 1)),
        Rule.guarded("RcvPrepared1", r(3, 7), s -> s.get(3) == 0 && s.get(7) == 1, s -> w(4, 1)),
        Rule.guarded("RcvPrepared2", r(3, 8), s -> s.get(3) == 0 && s.get(8) == 1, s -> w(5, 1)),
        Rule.guarded("RcvPrepared3", r(3, 9), s -> s.get(3) == 0 && s.get(9) == 1, s -> w(6, 1)),
        Rule.guarded("Commit", r(3, 4, 5, 6),
            s -> s.get(3) == 0 && s.get(4) == 1 && s.get(5) == 1 && s.get(6) == 1, s -> w(3, 1, 10, 1)),
        Rule.guarded("Abort", r(3), s -> s.get(3) == 0, s -> w(3, 2, 11, 1)),
        Rule.guarded("ChooseAbort1", r(0), s -> s.get(0) == 0, s -> w(0, 3)),
        Rule.guarded("ChooseAbort2", r(1), s -> s.get(1) == 0, s -> w(1, 3)),
        Rule.guarded("ChooseAbort3", r(2), s -> s.get(2) == 0, s -> w(2, 3)),
        Rule.guarded("RcvCommit1", r(10), s -> s.get(10) == 1, s -> w(0, 2)),
        Rule.guarded("RcvCommit2", r(10), s -> s.get(10) == 1, s -> w(1, 2)),
        Rule.guarded("RcvCommit3", r(10), s -> s.get(10) == 1, s -> w(2, 2)),
        Rule.guarded("RcvAbort1", r(11), s -> s.get(11) == 1, s -> w(0, 3)),
        Rule.guarded("RcvAbort2", r(11), s -> s.get(11) == 1, s -> w(1, 3)),
        Rule.guarded("RcvAbort3", r(11), s -> s.get(11) == 1, s -> w(2, 3))), 10, 65, 415, true));

    return m;
  }
}
