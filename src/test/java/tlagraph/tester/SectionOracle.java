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
 */
public final class SectionOracle {
  private final SectionModel model;
  private final boolean hold;
  private final long maxStates;
  private final Set<String> seen = new HashSet<>();
  public final Set<Signature> graphs = new HashSet<>();
  public long terminals;

  public SectionOracle(SectionModel model, boolean hold, long maxStates) {
    this.model = model;
    this.hold = hold;
    this.maxStates = maxStates;
  }

  /** One acquisition (thread, cell) or one section (thread, view, writes or null). */
  private static final class Event {
    final int thread;
    final String cell;
    final TreeMap<String, Object> view;
    final TreeMap<String, Object> writes;

    Event(int thread, String cell, TreeMap<String, Object> view, TreeMap<String, Object> writes) {
      this.thread = thread;
      this.cell = cell;
      this.view = view;
      this.writes = writes;
    }

    @Override
    public String toString() {
      return cell != null ? "A" + thread + cell : "S" + thread + view + writes;
    }
  }

  public SectionOracle run() {
    int n = model.threads();
    explore(new TreeMap<>(model.initial()), new int[n], new boolean[n], new TreeMap<>(), new ArrayList<>());
    return this;
  }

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
