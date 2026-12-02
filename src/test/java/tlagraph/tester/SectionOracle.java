package tlagraph.tester;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import tlagraph.lock.SectionModel;
import tlagraph.lock.Signature;

/**
 * The execution graphs of a program of locked sections, from an interleaving of single lock acquisitions (not of
 * whole sections): a thread takes the locks of its lock set one at a time, in the order of the list, each only
 * while it is free; with all of them it reads its cells and either makes its step (writes, releases all, starts
 * again) or stops. On "release before block" a stopping thread releases its locks; on "hold and block" it keeps
 * them, and every thread that waits for one of them waits for ever. An execution ends when no thread can move.
 * Its graph is given by, for every lock, the threads that took it in order, and for every thread what each of
 * its sections read and wrote ({@link Signature}).
 *
 * <p>The search is exhaustive and memoized on the cells, the locks held, the stopped threads and the graph built so
 * far, so two interleavings that differ only in the order of independent events are explored once. It serves as an
 * independent reference for the lock engine: the set of graphs it finds must equal the set of graphs the engine
 * reports. Typical use: {@code new SectionOracle(model, hold, maxStates).run().graphs}.
 */
public final class SectionOracle {
  /** The program of locked sections. */
  private final SectionModel model;
  /** True for "hold and block", false for "release before block". */
  private final boolean hold;
  /** The largest number of configurations visited before {@link #run} gives up. */
  private final long maxStates;
  /** The keys of the configurations visited: cells, locks, stopped threads and the graph so far. */
  private final Set<String> seen = new HashSet<>();
  /** The graphs of all executions, filled by {@link #run}. */
  public final Set<Signature> graphs = new HashSet<>();
  /** The number of terminal configurations reached, counted with repetitions of equal graphs. */
  public long terminals;

  /**
   * Creates an oracle; nothing is computed until {@link #run}.
   *
   * @param model the program of locked sections
   * @param hold true for "hold and block" (a stopped thread keeps its locks), false for "release before block"
   * @param maxStates the largest number of configurations to visit; more make {@link #run} throw
   *     {@link IllegalStateException}
   */
  public SectionOracle(SectionModel model, boolean hold, long maxStates) {
    this.model = model;
    this.hold = hold;
    this.maxStates = maxStates;
  }

  /** One acquisition (thread, cell) or one section (thread, view, writes or null). */
  private static final class Event {
    /** The thread of the event. */
    final int thread;
    /** The lock acquired, or null if the event is a section. */
    final String cell;
    /** For a section, the values of the cells of the thread's lock set when it ran; null for an acquisition. */
    final TreeMap<String, Object> view;
    /** For a section, the values it wrote; null for an acquisition or for a section that stopped the thread. */
    final TreeMap<String, Object> writes;

    /** Creates an acquisition ({@code cell} not null) or a section ({@code cell} null). */
    Event(int thread, String cell, TreeMap<String, Object> view, TreeMap<String, Object> writes) {
      this.thread = thread;
      this.cell = cell;
      this.view = view;
      this.writes = writes;
    }

    /** {@code A<thread><cell>} for an acquisition, {@code S<thread><view><writes>} for a section. */
    @Override
    public String toString() {
      return cell != null ? "A" + thread + cell : "S" + thread + view + writes;
    }
  }

  /**
   * Explores every execution from the initial cells and collects the graphs of those that end.
   *
   * @return this oracle
   * @throws IllegalStateException if more than {@code maxStates} configurations are visited
   */
  public SectionOracle run() {
    int n = model.threads();
    explore(new TreeMap<>(model.initial()), new int[n], new boolean[n], new TreeMap<>(), new ArrayList<>());
    return this;
  }

  /**
   * Explores every move from one configuration: a thread that lacks a lock of its lock set takes the next one if
   * it is free; a thread with all of its locks runs its section. A configuration where no thread can move is
   * terminal, and the graph of its trace is added to {@link #graphs}.
   *
   * @param cells the current values of the cells
   * @param taken for each thread, the number of locks of its lock set it holds
   * @param stopped for each thread, whether it has stopped
   * @param holder the thread holding each held lock
   * @param trace the events so far
   */
  private void explore(TreeMap<String, Object> cells, int[] taken, boolean[] stopped, TreeMap<String, Integer> holder,
      List<Event> trace) {
    // The state and the graph so far (in a form independent of the interleaving of independent events).
    String key = cells + java.util.Arrays.toString(taken) + java.util.Arrays.toString(stopped) + holder
        + canonical(trace);
    if (!seen.add(key)) {
      return;
    }
    if (seen.size() > maxStates) {
      throw new IllegalStateException("more than " + maxStates + " states of the oracle");
    }
    boolean moved = false;
    for (int t = 0; t < taken.length; t++) {
      if (stopped[t]) {
        continue;
      }
      List<String> ls = model.lockSet(t);
      if (taken[t] < ls.size()) {
        String c = ls.get(taken[t]);
        if (holder.containsKey(c)) {
          continue;
        }
        moved = true;
        TreeMap<String, Integer> h2 = new TreeMap<>(holder);
        h2.put(c, t);
        int[] k2 = taken.clone();
        k2[t]++;
        List<Event> tr = new ArrayList<>(trace);
        tr.add(new Event(t, c, null, null));
        explore(cells, k2, stopped, h2, tr);
        continue;
      }
      moved = true;
      TreeMap<String, Object> view = new TreeMap<>();
      for (String c : ls) {
        view.put(c, cells.get(c));
      }
      SectionModel.Attempt a = model.attempt(t, view);
      List<Event> tr = new ArrayList<>(trace);
      tr.add(new Event(t, null, view, a == null ? null : new TreeMap<>(a.writes)));
      int[] k2 = taken.clone();
      TreeMap<String, Integer> h2 = new TreeMap<>(holder);
      if (a == null) {
        boolean[] s2 = stopped.clone();
        s2[t] = true;
        if (!hold) {
          for (String c : ls) {
            h2.remove(c);
          }
          k2[t] = 0;
        }
        explore(cells, k2, s2, h2, tr);
      } else {
        TreeMap<String, Object> c2 = new TreeMap<>(cells);
        c2.putAll(a.writes);
        for (String c : ls) {
          h2.remove(c);
        }
        k2[t] = 0;
        explore(c2, k2, stopped, h2, tr);
      }
    }
    if (!moved) {
      terminals++;
      Signature sig = new Signature(model);
      for (Event e : trace) {
        if (e.cell != null) {
          sig.acquired(e.cell, e.thread);
        } else {
          sig.section(e.thread, e.view, e.writes);
        }
      }
      graphs.add(sig);
    }
  }

  /** Per lock the acquirers in order, per thread its sections in order. */
  private String canonical(List<Event> trace) {
    TreeMap<String, List<Integer>> acq = new TreeMap<>();
    TreeMap<Integer, List<String>> sec = new TreeMap<>();
    for (Event e : trace) {
      if (e.cell != null) {
        acq.computeIfAbsent(e.cell, k -> new ArrayList<>()).add(e.thread);
      } else {
        sec.computeIfAbsent(e.thread, k -> new ArrayList<>()).add(e.view + "" + e.writes);
      }
    }
    return acq + "|" + sec;
  }
}
