package tlagraph.lock;

import java.util.List;
import java.util.SortedMap;
import tlagraph.core.Token;

/**
 * A token system in the form the lock engine runs: a fixed set of threads, each repeating one section.
 *
 * <p>Thread {@code i} has a fixed set of cells, its lock set. A section of the thread takes the locks of these
 * cells in the order of the cell names, reads the cells, and evaluates {@link #attempt}: a pure function of the
 * values read. If the attempt is a step, the section writes its write map, releases the locks and the thread
 * starts its next section. If not (the guard is false, or the step would change nothing), the section releases
 * the locks and the thread stops for ever.
 *
 * <p>Requirement: the lock set of a thread contains every cell that a step of the thread can read or write.
 */
public interface SectionModel {

  /** A step of a thread: the token and its footprint. */
  final class Attempt {
    /** The token of the step: the action instance or rule that takes it. */
    public final Token token;
    /** The cells the step reads, with the values it read there; every cell is in the lock set of the thread. */
    public final SortedMap<String, Object> reads;
    /** The cells the step writes, with the values written; a successful section stores exactly these values. */
    public final SortedMap<String, Object> writes;

    /**
     * @param token the token of the step
     * @param reads the cells the step read, with their values
     * @param writes the cells the step writes, with their values
     */
    public Attempt(Token token, SortedMap<String, Object> reads, SortedMap<String, Object> writes) {
      this.token = token;
      this.reads = reads;
      this.writes = writes;
    }
  }

  /** The initial valuation: every cell with its value, sorted by cell name. */
  SortedMap<String, Object> initial();

  /** The number of threads. */
  int threads();

  /** The lock set of thread {@code i}, sorted. */
  List<String> lockSet(int i);

  /**
   * The step of thread {@code i} at a valuation of its lock set, or null if it has none there. The write map of
   * a step changes the valuation.
   */
  Attempt attempt(int i, SortedMap<String, Object> view);
}
