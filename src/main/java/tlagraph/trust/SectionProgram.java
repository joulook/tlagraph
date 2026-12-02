package tlagraph.trust;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;
import tlagraph.lock.SectionModel;
import tlagraph.lock.Signature;

/**
 * The program of locked sections of a {@link SectionModel}, for the exploration of this package.
 *
 * <pre>
 *   thread i:  loop
 *                lock the cells of lockSet(i), in the order of their names
 *                read the cells of lockSet(i)
 *                a := attempt(i, values read)
 *                if a is no step:   release before block:  unlock all;  stop
 *                                   hold and block:        stop (holding the locks)
 *                write the write map of a
 *                unlock all
 * </pre>
 */
public final class SectionProgram implements Program {
  /** The sections the threads run. */
  private final SectionModel model;
  /** True for "hold and block", false for "release before block". */
  private final boolean hold;
  /** True in the experimental "await" form, set by {@link #awaiting}. */
  private boolean await;
  /** The counts of the evaluations of sections, or null if they are not collected (see {@link #counting}). */
  private Attempts attempts;

  /** Counts of the evaluations of sections by one program, collected only after {@link #counting} was called. */
  public static final class Attempts {
    /** Evaluations asked for by the exploration, to find the next operation of a thread. */
    public long byExploration;
    /** Among them, those with a pair of thread and values read that no earlier one had. */
    public long distinct;
    /** Evaluations made to report a full graph: its signature, its projection, and the test of its end. */
    public long byReports;
    /** Time in all these evaluations, in nanoseconds, including the cost of reading the clock. */
    public long nanos;
    /** The pairs of thread and values read that the exploration has asked for. */
    private final java.util.HashSet<List<Object>> seen = new java.util.HashSet<>();
  }

  /** Makes this program count the evaluations of its sections; it changes no result. */
  public SectionProgram counting() {
    this.attempts = new Attempts();
    return this;
  }

  /** The counts of the evaluations of sections so far, or null if {@link #counting} was not called. */
  public Attempts attempts() {
    return attempts;
  }

  /**
   * The attempt of the model for thread {@code t} at the values {@code view}, counted if counts are collected.
   *
   * @param exploring true if the exploration asks, false if a full graph is being reported
   */
  private SectionModel.Attempt attempt(int t, SortedMap<String, Object> view, boolean exploring) {
    if (attempts == null) {
      return model.attempt(t, view);
    }
    long t0 = System.nanoTime();
    SectionModel.Attempt a = model.attempt(t, view);
    attempts.nanos += System.nanoTime() - t0;
    if (!exploring) {
      attempts.byReports++;
    } else {
      attempts.byExploration++;
      if (attempts.seen.add(List.of(t, new TreeMap<>(view)))) {
        attempts.distinct++;
      }
    }
    return a;
  }

  /**
   * Experimental: the "await" form. A section that has no step leaves no events: what it did is taken out of
   * the graph, and the thread waits until a cell of its lock set is written, then tries again. If the section
   * had placed itself before another section by a revisit, or was cut in the middle by another's revisit, the
   * locks it held at that point stay held (the thread waits there); a section cut by another's revisit may
   * still be taken away by a later revisit, one that placed itself may not. An execution is a result only if
   * no section has a step at its last values. The results are meant to be the maximal runs of the model up to
   * the order of sections with disjoint lock sets. Every result is one (that is checked at the end of each
   * execution); but no proof covers this form. Measured: on the suite it reports exactly these graphs (on the
   * two-phase commit models some of them more than once); on random systems about one in five reports some
   * graph more than once, and systems are known on which a graph is missing (two of the random systems of the
   * tests whose tokens are decision trees).
   */
  public SectionProgram awaiting() {
    this.await = true;
    return this;
  }

  /**
   * @param hold true for "hold and block": a thread that has no step stops while it holds its locks; false for
   *     "release before block"
   */
  public SectionProgram(SectionModel model, boolean hold) {
    this.model = model;
    this.hold = hold;
    for (String cell : model.initial().keySet()) {
      if (cell.startsWith(LOCK_PREFIX)) {
        throw new IllegalArgumentException("a cell named like the lock of a cell: " + cell);
      }
    }
  }

  /** Lock locations are named with this prefix; no cell of the model may have a name that starts with it. */
  private static final String LOCK_PREFIX = "lock ";

  /** The location of the lock of a cell. */
  public static String lockOf(String cell) {
    return LOCK_PREFIX + cell;
  }

  /** Returns the initial values of the cells of the model; the lock locations are not in it and so start free. */
  @Override
  public SortedMap<String, Object> initial() {
    return model.initial();
  }

  /** Returns the number of threads of the model. */
  @Override
  public int threads() {
    return model.threads();
  }

  /**
   * Rebuilds the operations of thread {@code t} section by section, deciding each section by the attempt of the model
   * at the values it read, until operation {@code done} is known.
   *
   * @throws IllegalStateException if {@code reads} has fewer values than the operations done require
   */
  @Override
  public Op next(int t, int done, List<Object> reads) {
    List<String> ls = model.lockSet(t);
    int k = ls.size();
    List<Op> ops = new ArrayList<>();
    int r = 0;
    while (true) {
      if (await) {
        ops.add(Op.begin());
      }
      for (String c : ls) {
        ops.add(Op.lock(lockOf(c)));
      }
      for (String c : ls) {
        ops.add(Op.read(c));
      }
      if (done < ops.size()) {
        return ops.get(done);
      }
      if (reads.size() < r + k) {
        throw new IllegalStateException("thread " + t + " did " + done + " operations with " + reads.size()
            + " values read");
      }
      TreeMap<String, Object> view = new TreeMap<>();
      for (int j = 0; j < k; j++) {
        view.put(ls.get(j), reads.get(r + j));
      }
      r += k;
      SectionModel.Attempt a = attempt(t, view, true);
      if (a == null && await) {
        ops.add(Op.abandon(new java.util.TreeSet<>(ls)));
        return done < ops.size() ? ops.get(done) : null;
      }
      if (a == null) {
        if (!hold) {
          for (int j = k - 1; j >= 0; j--) {
            ops.add(Op.unlock(lockOf(ls.get(j))));
          }
        }
        ops.add(Op.block());
        return done < ops.size() ? ops.get(done) : null;
      }
      for (Map.Entry<String, Object> w : a.writes.entrySet()) {
        ops.add(Op.write(w.getKey(), w.getValue()));
      }
      for (int j = k - 1; j >= 0; j--) {
        ops.add(Op.unlock(lockOf(ls.get(j))));
      }
      if (done < ops.size()) {
        return ops.get(done);
      }
    }
  }

  /** True if, at the newest values of the cells in {@code g}, some thread's section has a step. */
  public boolean someSectionHasAStepAtTheEnd(Graph g) {
    for (int t = 0; t < model.threads(); t++) {
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : model.lockSet(t)) {
        view.put(c, g.newestValue(c));
      }
      if (attempt(t, view, false) != null) {
        return true;
      }
    }
    return false;
  }

  /**
   * The graph of an execution in the form shared with the other lock engine: for every lock the threads that
   * acquired it, in order; for every thread, what each of its sections read and wrote.
   */
  public Signature signature(Graph g) {
    Signature sig = new Signature(model);
    for (String cell : model.initial().keySet()) {
      // In the await form a thread may be left holding locks of a section that never got a step: like a
      // section refused at the end, it is no part of the result.
      for (int t : g.acquirers(lockOf(cell), await)) {
        sig.acquired(cell, t);
      }
    }
    for (int t = 0; t < model.threads(); t++) {
      List<String> ls = model.lockSet(t);
      List<Object> reads = g.readValues(t);
      if (ls.isEmpty()) {
        // A thread without locks reads nothing: it has no step (a step would change a cell of its lock set)
        // and its one section is the one after which it stopped.
        if (g.stopped(t)) {
          sig.section(t, new TreeMap<>(), null);
        }
        continue;
      }
      for (int r = 0; r + ls.size() <= reads.size(); r += ls.size()) {
        TreeMap<String, Object> view = new TreeMap<>();
        for (int j = 0; j < ls.size(); j++) {
          view.put(ls.get(j), reads.get(r + j));
        }
        SectionModel.Attempt a = attempt(t, view, false);
        sig.section(t, view, a == null ? null : a.writes);
      }
    }
    return sig;
  }

  /**
   * The successful sections of an execution, in an order in which they can have happened: a run of the token
   * system. A section is placed where its first write is.
   */
  public List<Step<Object>> projection(Graph g) {
    // For every thread, its successful attempts in order.
    Map<Integer, List<SectionModel.Attempt>> attempts = new HashMap<>();
    for (int t = 0; t < model.threads(); t++) {
      List<String> ls = model.lockSet(t);
      List<Object> reads = g.readValues(t);
      List<SectionModel.Attempt> mine = new ArrayList<>();
      for (int r = 0; r + ls.size() <= reads.size() && !ls.isEmpty(); r += ls.size()) {
        TreeMap<String, Object> view = new TreeMap<>();
        for (int j = 0; j < ls.size(); j++) {
          view.put(ls.get(j), reads.get(r + j));
        }
        SectionModel.Attempt a = attempt(t, view, false);
        if (a == null) {
          break;
        }
        mine.add(a);
      }
      attempts.put(t, mine);
    }
    // A section is complete in the graph when all its writes are there; it is placed at its first write.
    List<Step<Object>> out = new ArrayList<>();
    int[] section = new int[model.threads()];
    int[] written = new int[model.threads()];
    for (Ev e : g.linearization()) {
      if (e.kind != Ev.WRITE) {
        continue;
      }
      int t = e.thread;
      SectionModel.Attempt a = attempts.get(t).get(section[t]);
      if (written[t] == 0) {
        out.add(new Step<>(a.token, a.reads, a.writes, a.writes));
      }
      if (++written[t] == a.writes.size()) {
        written[t] = 0;
        section[t]++;
      }
    }
    return out;
  }
}
