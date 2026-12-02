package tlagraph.core;

import java.util.Objects;

/**
 * A token: a deterministic partial function on states. Tokens are totally ordered, by rank and then by name;
 * the exploration uses this order to choose one representative run per graph.
 */
public final class Token implements Comparable<Token> {
  private final int rank;
  private final String name;

  /**
   * @param rank the position of the token in the order of tokens
   * @param name the name of the token, which tells apart tokens of equal rank
   */
  public Token(int rank, String name) {
    this.rank = rank;
    this.name = Objects.requireNonNull(name);
  }

  /** The position of the token in the order of tokens. */
  public int rank() {
    return rank;
  }

  /** The name of the token. */
  public String name() {
    return name;
  }

  @Override
  public int compareTo(Token o) {
    int c = Integer.compare(rank, o.rank);
    return c != 0 ? c : name.compareTo(o.name);
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Token && rank == ((Token) o).rank && name.equals(((Token) o).name);
  }

  @Override
  public int hashCode() {
    return 31 * rank + name.hashCode();
  }

  @Override
  public String toString() {
    return name;
  }
}
