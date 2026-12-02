package tlagraph.trust;

import java.util.List;
import java.util.SortedMap;

/**
 * A program for the exploration: a fixed number of threads over shared locations and locks. A thread is a
 * function: its next operation depends only on how many operations it has done and on the values its reads
 * returned. So an execution can be cut back to any point and continued with other values, without real threads.
 */
public interface Program {
  /** The initial value of every data location. A lock is a location of its own and is free at the start. */
  SortedMap<String, Object> initial();

  /** The number of threads. */
  int threads();

  /**
   * The next operation of thread {@code t}, or null if it has finished.
   *
   * @param done the number of operations the thread has completed
   * @param reads the values its {@link Op.Kind#READ} operations returned, in order
   */
  Op next(int t, int done, List<Object> reads);
}
