package tlagraph.rules;

import java.util.Arrays;

/** A state of a rule system: one integer for every cell. Immutable, with value equality. */
public final class IntState {
  /** The values of the cells, indexed by cell number; never modified after construction. */
  private final int[] v;

  /** A state with the given values, cell {@code i} holding {@code values[i]}. */
  public IntState(int... values) {
    this.v = values.clone();
  }

  /** The value of a cell. */
  public int get(int cell) {
    return v[cell];
  }

  /** The number of cells. */
  public int size() {
    return v.length;
  }

  /** A fresh copy of the values of the cells, which the caller may modify. */
  int[] copy() {
    return v.clone();
  }

  /** Two states are equal iff they have the same number of cells and the same values. */
  @Override
  public boolean equals(Object o) {
    return o instanceof IntState && Arrays.equals(v, ((IntState) o).v);
  }

  /** A hash code consistent with {@link #equals}, computed from the values. */
  @Override
  public int hashCode() {
    return Arrays.hashCode(v);
  }

  /** The values of the cells in order, as a bracketed list. */
  @Override
  public String toString() {
    return Arrays.toString(v);
  }
}
