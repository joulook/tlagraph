package tlagraph.rules;

import java.util.Arrays;

/** A state of a rule system: one integer for every cell. Immutable, with value equality. */
public final class IntState {
  private final int[] v;

  public IntState(int... values) {
    this.v = values.clone();
  }

  public int get(int cell) {
    return v[cell];
  }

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
