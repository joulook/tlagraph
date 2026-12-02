package tlagraph.lock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * The execution graphs of a program of locked sections, obtained without a model checker: every order of whole
 * sections is run, and the signatures are collected.
 *
 * <p>Whole sections suffice. A section takes all its locks before it reads and holds them all until it has
 * written; then it releases them one at a time. In any execution, order the sections by their first release
 * (a section without locks may be placed anywhere its thread allows). Of two sections that share a lock, the
 * one that acquired it first has made its first release before the other can finish acquiring, so they are in
 * the order in which they acquired the lock; the sections of one thread are in program order. The serial
 * execution in that order has the same acquisitions per lock, so every section reads the same values, hence the
 * same signature. So the signatures of the serial executions are
 * the signatures of all executions. (The one global order in which locks are taken is needed against deadlock,
 * not for this argument.)
 *
 * <p>This is the number of executions a model checker that visits every graph of the program once must run.
 */
public final class SerialSchedules {
  /** The sections whose serial executions are enumerated. */
  private final SectionModel model;
  /** True for the "hold and block" program, false for "release before block". */
  private final boolean hold;
  /** The greatest number of serial executions enumerated before the enumeration gives up. */
  private final long maxSchedules;
  /** The distinct signatures of the serial executions enumerated so far. */
  private final Set<Signature> signatures = new HashSet<>();
  /** The number of serial executions enumerated so far, counting those with equal signatures. */
  private long schedules;

  /** An enumeration with no execution found yet; created by the static methods {@code of} and {@code ofAwait}. */
  private SerialSchedules(SectionModel model, long maxSchedules, boolean hold) {
    this.model = model;
    this.maxSchedules = maxSchedules;
    this.hold = hold;
  }

  /**
   * The signatures of all executions.
   *
   * @throws IllegalStateException if there are more than {@code maxSchedules} serial executions
   */
  public static Set<Signature> of(SectionModel model, long maxSchedules) {
    return of(model, maxSchedules, false);
  }

  /**
   * The signatures of all executions; with {@code hold}, of the program in which a thread that has no step
   * stops while it holds its locks. There a thread that needs a lock held by a stopped thread stops too,
   * holding the locks it took before (in the order of the cell names); the signature has these acquisitions
   * and no section for it.
   */
  public static Set<Signature> of(SectionModel model, long maxSchedules, boolean hold) {
    SerialSchedules s = new SerialSchedules(model, maxSchedules, hold);
    if (hold) {
      s.runHold(new TreeMap<>(model.initial()), new boolean[model.threads()], new java.util.HashSet<>(),
          new ArrayList<>());
    } else {
      s.run(new TreeMap<>(model.initial()), new boolean[model.threads()], new int[0]);
    }
    return s.signatures;
  }

  /**
   * The signatures of the program in which a section that has no step leaves no trace and its thread waits
   * (the "await" form): the serial orders of sections that have a step, until none has. These are the maximal
   * runs of the model, taken up to the order of sections with disjoint lock sets.
   */
  public static Set<Signature> ofAwait(SectionModel model, long maxSchedules) {
    SerialSchedules s = new SerialSchedules(model, maxSchedules, false);
    s.runAwait(new TreeMap<>(model.initial()), new ArrayList<>());
    return s.signatures;
  }

  /**
   * Extends the serial order {@code order} in every way by a section that has a step at {@code cells}, and records the
   * signature of every order after which no section has one.
   *
   * @param cells the values of the cells after the sections of {@code order}
   * @param order the threads whose sections ran so far, in order; each of these sections had a step
   * @throws IllegalStateException if more than {@link #maxSchedules} serial executions are reached
   */
  private void runAwait(TreeMap<String, Object> cells, List<Integer> order) {
    boolean any = false;
    for (int t = 0; t < model.threads(); t++) {
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : model.lockSet(t)) {
        view.put(c, cells.get(c));
      }
      SectionModel.Attempt a = model.attempt(t, view);
      if (a == null) {
        continue;
      }
      any = true;
      TreeMap<String, Object> c2 = new TreeMap<>(cells);
      c2.putAll(a.writes);
      List<Integer> next = new ArrayList<>(order);
      next.add(t);
      runAwait(c2, next);
    }
    if (!any) {
      if (++schedules > maxSchedules) {
        throw new IllegalStateException("more than " + maxSchedules + " serial executions");
      }
      Signature sig = new Signature(model);
      TreeMap<String, Object> cs = new TreeMap<>(model.initial());
      for (int t : order) {
        TreeMap<String, Object> view = new TreeMap<>();
        for (String c : model.lockSet(t)) {
          sig.acquired(c, t);
          view.put(c, cs.get(c));
        }
        SectionModel.Attempt a = model.attempt(t, view);
        sig.section(t, view, a.writes);
        cs.putAll(a.writes);
      }
      signatures.add(sig);
    }
  }

  /**
   * Extends the serial order {@code order} of "hold and block" in every way by one more step of a thread that has
   * not stopped, and records the signature of every order after which all threads have stopped.
   *
   * @param cells the values of the cells after the steps of {@code order}
   * @param stopped which threads have stopped
   * @param deadLocks the cells whose locks are held by stopped threads, and so are never released
   * @param order the serial steps so far, each the thread and how many of its locks it took: all of them, or
   *     fewer if it got stuck on a lock of {@code deadLocks}
   * @throws IllegalStateException if more than {@link #maxSchedules} serial executions are reached
   */
  private void runHold(TreeMap<String, Object> cells, boolean[] stopped, Set<String> deadLocks,
      List<int[]> order) {
    boolean all = true;
    for (int t = 0; t < stopped.length; t++) {
      if (stopped[t]) {
        continue;
      }
      all = false;
      List<String> lockSet = model.lockSet(t);
      int taken = 0;
      while (taken < lockSet.size() && !deadLocks.contains(lockSet.get(taken))) {
        taken++;
      }
      List<int[]> next = new ArrayList<>(order);
      next.add(new int[] {t, taken});
      boolean[] s2 = stopped.clone();
      if (taken < lockSet.size()) {
        // Stuck on a lock that will never be released: it keeps the locks it took.
        s2[t] = true;
        Set<String> d2 = new java.util.HashSet<>(deadLocks);
        d2.addAll(lockSet.subList(0, taken));
        runHold(cells, s2, d2, next);
        continue;
      }
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : lockSet) {
        view.put(c, cells.get(c));
      }
      SectionModel.Attempt a = model.attempt(t, view);
      if (a == null) {
        s2[t] = true;
        Set<String> d2 = new java.util.HashSet<>(deadLocks);
        d2.addAll(lockSet);
        runHold(cells, s2, d2, next);
      } else {
        TreeMap<String, Object> c2 = new TreeMap<>(cells);
        c2.putAll(a.writes);
        runHold(c2, stopped, deadLocks, next);
      }
    }
    if (all) {
      if (++schedules > maxSchedules) {
        throw new IllegalStateException("more than " + maxSchedules + " serial executions");
      }
      Signature sig = new Signature(model);
      TreeMap<String, Object> cs = new TreeMap<>(model.initial());
      for (int[] step : order) {
        int t = step[0];
        List<String> lockSet = model.lockSet(t);
        for (int k = 0; k < step[1]; k++) {
          sig.acquired(lockSet.get(k), t);
        }
        if (step[1] < lockSet.size()) {
          continue;
        }
        TreeMap<String, Object> view = new TreeMap<>();
        for (String c : lockSet) {
          view.put(c, cs.get(c));
        }
        SectionModel.Attempt a = model.attempt(t, view);
        sig.section(t, view, a == null ? null : a.writes);
        if (a != null) {
          cs.putAll(a.writes);
        }
      }
      signatures.add(sig);
    }
  }

  /** {@code order}: the threads whose sections ran so far, in order. */
  private void run(TreeMap<String, Object> cells, boolean[] stopped, int[] order) {
    boolean all = true;
    for (int t = 0; t < stopped.length; t++) {
      if (stopped[t]) {
        continue;
      }
      all = false;
      List<String> lockSet = model.lockSet(t);
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : lockSet) {
        view.put(c, cells.get(c));
      }
      SectionModel.Attempt a = model.attempt(t, view);
      int[] next = java.util.Arrays.copyOf(order, order.length + 1);
      next[order.length] = t;
      if (a == null) {
        boolean[] s2 = stopped.clone();
        s2[t] = true;
        run(cells, s2, next);
      } else {
        TreeMap<String, Object> c2 = new TreeMap<>(cells);
        c2.putAll(a.writes);
        run(c2, stopped, next);
      }
    }
    if (all) {
      if (++schedules > maxSchedules) {
        throw new IllegalStateException("more than " + maxSchedules + " serial executions");
      }
      signatures.add(replay(order));
    }
  }

  /** The signature of the serial execution in which the sections run in {@code order}. */
  private Signature replay(int[] order) {
    Signature sig = new Signature(model);
    TreeMap<String, Object> cells = new TreeMap<>(model.initial());
    for (int t : order) {
      List<String> lockSet = model.lockSet(t);
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : lockSet) {
        sig.acquired(c, t);
        view.put(c, cells.get(c));
      }
      SectionModel.Attempt a = model.attempt(t, view);
      sig.section(t, view, a == null ? null : a.writes);
      if (a != null) {
        cells.putAll(a.writes);
      }
    }
    return sig;
  }
}
