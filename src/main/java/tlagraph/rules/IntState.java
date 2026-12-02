package tlagraph.rules;

import java.util.Arrays;

/** A state of a rule system: one integer for every cell. Immutable, with value equality. */
public final class IntState {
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

  int[] copy() {
    return v.clone();
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof IntState && Arrays.equals(v, ((IntState) o).v);
  }

  @Override
  public int hashCode() {
    return Arrays.hashCode(v);
  }

  @Override
  public String toString() {
    return Arrays.toString(v);
  }
}
