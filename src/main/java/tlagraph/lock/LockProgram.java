package tlagraph.lock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import org.mpi_sws.jmc.api.util.concurrent.JmcReentrantLock;
import org.mpi_sws.jmc.api.util.concurrent.JmcThread;
import org.mpi_sws.jmc.api.util.statements.JmcAssume;
import org.mpi_sws.jmc.runtime.JmcRuntimeUtils;
import tlagraph.core.Step;

/**
 * The program of locked sections of a {@link SectionModel}, written against JMC's API. JMC sees: one shared
 * location and one lock per cell, the acquisitions and releases, the reads and writes of the cells, and the
 * {@code assume(false)} of a thread that stops.
 *
 * <pre>
 *   thread i:  loop
 *                lock the cells of lockSet(i), in the order of their names
 *                read the cells of lockSet(i)
 *                a := attempt(i, values read)
 *                if a is no step:  unlock all;  assume(false)
 *                write the write map of a
 *                unlock all
 * </pre>
 *
 * <p>A thread that has no step releases its locks before it blocks. With the {@code assume} before the release
 * (the thread blocks holding its locks), the threads waiting for these locks wait for ever, and the version of
 * JMC this project builds against does not end such an execution.
 */
public final class LockProgram {
  /**
   * The internal name of the class of the cells, which JMC's runtime takes as the owner of the field read and written.
   */
  private static final String OWNER = "tlagraph/lock/LockProgram$Cell";

  /**
   * JMC names a location by the hash of the text made of a number of the object and the name of the field
   * (the number is {@code jmcHashCode()} if the object has that method, else its {@code hashCode()}). Two
   * objects whose texts have the same hash would be one location for JMC. So every cell and every lock of this
   * program has a number of its own, chosen so that all these hashes differ; the numbers are the same in every
   * execution.
   */
  private static int locationHash(int number, String field) {
    return (number + field).hashCode();
  }

  /** Numbers for {@code count} cells and {@code count} locks: cells first, then locks. */
  private static int[] numbers(int count) {
    int[] out = new int[2 * count];
    java.util.Set<Integer> used = new java.util.HashSet<>();
    int next = 1;
    for (int k = 0; k < out.length; k++) {
      String field = k < count ? "value" : "token";
      while (!used.add(locationHash(next, field))) {
        next++;
      }
      out[k] = next++;
    }
    return out;
  }

  /** A shared location. */
  private static final class Cell {
    /**
     * The number from which JMC derives the location of this cell; distinct from the numbers of every other cell and
     * lock.
     */
    private final int number;
    /** The current value of the cell. */
    private Object value;

    /** A cell with the given number for JMC and no value yet. */
    Cell(int number) {
      this.number = number;
    }

    /** The number JMC uses for this object. */
    public int jmcHashCode() {
      return number;
    }

    /** Returns the value of the cell and reports the read of its field {@code value} to JMC. */
    Object get() {
      Object out = value;
      JmcRuntimeUtils.readEvent(OWNER, "value", "Ljava/lang/Object;", this);
      return out;
    }

    /** Stores {@code v} in the cell and reports the write of its field {@code value} to JMC. */
    void set(Object v) {
      value = v;
      JmcRuntimeUtils.writeEvent(v, OWNER, "value", "Ljava/lang/Object;", this);
    }
  }

  /** What one execution did, as the program itself saw it. */
  public static final class Trace {
    /** The successful sections, in the order in which they wrote. */
    public final List<Step<Object>> steps = Collections.synchronizedList(new ArrayList<>());
    /**
     * The graph of the execution, up to the order of independent sections: for every lock the threads that
     * acquired it, in order, and for every thread the values each of its sections read and what it then wrote
     * (an empty map for the section that stopped the thread). See {@link SerialSchedules}.
     */
    public final Signature signature;

    /** An empty trace for an execution of the program of {@code model}. */
    Trace(SectionModel model) {
      this.signature = new Signature(model);
    }
  }

  /**
   * A lock with a number of its own for JMC. The constructor of JMC's lock already reports an event (the
   * initial write of the lock), before a field of this class can be set; so the number is handed over in
   * {@link #pending} for the time of the construction.
   */
  private static final class Lock extends JmcReentrantLock {
    /**
     * The number of the lock under construction, returned by {@link #jmcHashCode} while {@link #number} is not set yet.
     */
    private static int pending;
    /** The number from which JMC derives the location of this lock; zero only while the superclass constructor runs. */
    private final int number;

    /** A lock with the given number; created only through {@link #make}, which sets {@link #pending} first. */
    private Lock(int number) {
      this.number = number;
    }

    /**
     * Creates a lock with the given number, published in {@link #pending} first so that the event the superclass
     * constructor reports already carries it. Not thread-safe: locks are created by one thread.
     */
    static Lock make(int number) {
      pending = number;
      return new Lock(number);
    }

    /** The number JMC uses for this object. */
    public int jmcHashCode() {
      return number != 0 ? number : pending;
    }
  }

  /** The sections the threads of the program run. */
  private final SectionModel model;
  /**
   * The numbers for JMC of the cells and then of the locks, each group in the order of the cell names; see
   * {@link #numbers(int)}.
   */
  private final int[] numbers;
  /** The trace of the current execution; replaced by a new one at every {@link #takeTrace}. */
  private Trace trace;
  /**
   * The first exception a call of {@link SectionModel#attempt} threw in any execution, or null; set by the threads of
   * the program.
   */
  private volatile RuntimeException failure;

  /** The first exception a section's attempt threw, or null. An execution after it must not be trusted. */
  public RuntimeException failure() {
    return failure;
  }

  /** The program of locked sections for the given model. */
  public LockProgram(SectionModel model) {
    this.model = model;
    this.numbers = numbers(model.initial().size());
    this.trace = new Trace(model);
  }

  /** The trace of the last execution; then starts a new one. */
  public Trace takeTrace() {
    Trace out = trace;
    trace = new Trace(model);
    return out;
  }

  /** One execution of the program. Called by JMC once per iteration, on its main task. */
  public void run() {
    SortedMap<String, Object> init = model.initial();
    Map<String, Cell> cells = new TreeMap<>();
    Map<String, JmcReentrantLock> locks = new TreeMap<>();
    int number = 0;
    for (Map.Entry<String, Object> e : init.entrySet()) {
      Cell c = new Cell(numbers[number++]);
      c.set(e.getValue());
      cells.put(e.getKey(), c);
    }
    for (String name : init.keySet()) {
      locks.put(name, Lock.make(numbers[number++]));
    }
    final Trace mine = trace;
    JmcThread[] threads = new JmcThread[model.threads()];
    for (int t = 0; t < threads.length; t++) {
      final int i = t;
      final List<String> lockSet = model.lockSet(i);
      threads[t] = new JmcThread(() -> {
        while (true) {
          for (String c : lockSet) {
            locks.get(c).lock();
            mine.signature.acquired(c, i);
          }
          TreeMap<String, Object> view = new TreeMap<>();
          for (String c : lockSet) {
            view.put(c, cells.get(c).get());
          }
          SectionModel.Attempt a;
          try {
            a = model.attempt(i, view);
          } catch (RuntimeException e) {
            // The model failed (not JMC): the thread stops as if it had no step, so that the execution ends,
            // and the engine reports the failure instead of a result.
            if (failure == null) {
              failure = e;
            }
            a = null;
          }
          mine.signature.section(i, view, a == null ? null : a.writes);
          if (a == null) {
            for (int k = lockSet.size() - 1; k >= 0; k--) {
              locks.get(lockSet.get(k)).unlock();
            }
            JmcAssume.assume(false);
            throw new IllegalStateException("assume(false) returned");
          }
          for (Map.Entry<String, Object> w : a.writes.entrySet()) {
            cells.get(w.getKey()).set(w.getValue());
          }
          mine.steps.add(new Step<>(a.token, a.reads, a.writes, a.writes));
          for (int k = lockSet.size() - 1; k >= 0; k--) {
            locks.get(lockSet.get(k)).unlock();
          }
        }
      });
    }
    for (JmcThread t : threads) {
      t.start();
    }
    for (JmcThread t : threads) {
      try {
        t.join1();
      } catch (InterruptedException e) {
        throw new IllegalStateException(e);
      }
    }
  }
}
