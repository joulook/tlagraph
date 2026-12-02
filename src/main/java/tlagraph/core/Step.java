package tlagraph.core;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * A step of a token at a state: the action (token, read map, write map) and the state after it.
 *
 * <p>The read map gives, for every cell the evaluation used, the value it had; the write map gives, for every
 * cell of the logical write, the value written. A step changes the state: a token whose writes all equal the
 * current values is refused and has no step. Cells are named by strings; values must have value equality.
 *
 * <p><b>Families.</b> A system whose valuations leave out cells (see {@code TokenSystem.absent}) may read a
 * whole family of cells at once: a key of the read map that ends with {@code *} stands for the cells that this
 * step's {@link Families#inFamily} selects and that the read map does not list; all of them are read with the
 * absent value. Such a read depends on any write to a cell of the family. {@link Families#prefix} only narrows
 * the names to look at. No cell has a name that ends with {@code *}, and a write map has no such key.
 *
 * @param <S> the type of states
 */
public final class Step<S> {
  /** The token that takes the step. */
  private final Token token;
  /**
   * The read map, sorted by cell name and unmodifiable: every cell the step depends on with the value it has, and
   * possibly keys ending with {@link #FAMILY} for reads of whole families of absent cells.
   */
  private final SortedMap<String, Object> reads;
  /**
   * The write map, sorted by cell name and unmodifiable: every cell the step assigns, with the value assigned; never
   * empty.
   */
  private final SortedMap<String, Object> writes;
  /** The state after the step. */
  private final S next;
  /** The meaning of the family keys of the read map; the same object for every step of a system. */
  private final Families families;

  /**
   * A step of a system whose family keys are cell-name prefixes ({@link Families#BY_PREFIX}).
   *
   * @param token the token that takes the step
   * @param reads the cells the step depends on, with the values they have
   * @param writes the cells the step assigns, with the values assigned
   * @param next the state after the step
   */
  public Step(Token token, Map<String, ?> reads, Map<String, ?> writes, S next) {
    this(token, reads, writes, next, Families.BY_PREFIX);
  }

  /**
   * @param token the token that takes the step
   * @param reads the cells the step depends on, with the values they have
   * @param writes the cells the step assigns, with the values assigned
   * @param next the state after the step
   * @param families the meaning of the family keys of {@code reads} in the system of this step
   */
  public Step(Token token, Map<String, ?> reads, Map<String, ?> writes, S next, Families families) {
    this.families = Objects.requireNonNull(families);
    this.token = Objects.requireNonNull(token);
    this.reads = Collections.unmodifiableSortedMap(new TreeMap<>(reads));
    this.writes = Collections.unmodifiableSortedMap(new TreeMap<>(writes));
    this.next = Objects.requireNonNull(next);
    if (this.writes.isEmpty()) {
      throw new IllegalArgumentException("a step writes at least one cell: " + token);
    }
  }

  /** The meaning of the family keys of the read map. */
  public Families families() {
    return families;
  }

  /** The token that takes the step. */
  public Token token() {
    return token;
  }

  /** The read map: every cell the step depends on, with its value (unmodifiable). */
  public SortedMap<String, Object> reads() {
    return reads;
  }

  /** The write map: every cell the step assigns, with the value assigned (unmodifiable). */
  public SortedMap<String, Object> writes() {
    return writes;
  }

  /** The state after the step. */
  public S next() {
    return next;
  }

  /**
   * Independence of two actions: different tokens, and neither writes a cell that the other reads or writes.
   * Two reads of one cell do not conflict.
   */
  public boolean independentOf(Step<?> other) {
    if (token.equals(other.token)) {
      return false;
    }
    for (String c : writes.keySet()) {
      if (other.reads.containsKey(c) || other.writes.containsKey(c)) {
        return false;
      }
    }
    for (String c : other.writes.keySet()) {
      if (reads.containsKey(c) || writes.containsKey(c)) {
        return false;
      }
    }
    return !writesIntoAFamilyReadBy(this, other) && !writesIntoAFamilyReadBy(other, this);
  }

  /** The suffix of a key of a read map that stands for a family of cells. */
  public static final String FAMILY = "*";

  /** True if {@code key} stands for a family of cells. */
  public static boolean isFamily(String key) {
    return key.endsWith(FAMILY);
  }

  /**
   * For a key of the interpretation {@link Families#BY_PREFIX} only: the common start of the names of the cells of
   * the family, which is the key without its final {@link #FAMILY}.
   */
  public static String familyPrefix(String key) {
    return key.substring(0, key.length() - FAMILY.length());
  }

  /**
   * True if {@code writer} writes a cell of a family that {@code reader} reads with a family key of its read map. The
   * candidate writes are found by the prefix the reader's interpretation gives for the key (the write map is
   * sorted), and each candidate is then tested with the reader's membership function.
   */
  private static boolean writesIntoAFamilyReadBy(Step<?> writer, Step<?> reader) {
    for (String r : reader.reads.keySet()) {
      if (isFamily(r)) {
        String prefix = reader.families.prefix(r);
        // The names that start with the prefix are next to each other in the sorted map.
        for (String w : writer.writes.tailMap(prefix).keySet()) {
          if (!w.startsWith(prefix)) {
            break;
          }
          if (reader.families.inFamily(r, w)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  /** A printed form for diagnostics: the token, the read map and the write map. */
  @Override
  public String toString() {
    return token + " " + reads + " -> " + writes;
  }
}
