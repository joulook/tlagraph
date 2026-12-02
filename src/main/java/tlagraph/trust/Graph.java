package tlagraph.trust;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An execution graph under construction: the events of every thread in program order, for every location the
 * order of its writes, for every read the write it reads from, and the order in which the events were added.
 */
public final class Graph {
  /** The value of a lock that is free. */
  public static final Object FREE = Boolean.FALSE;
  /** The value of a lock that is held. */
  public static final Object HELD = Boolean.TRUE;

  /** The program this graph is an execution of; it gives the number of threads and the initial values. */
  final Program program;
  /**
   * The entries of each thread in program order, indexed by thread; the entry at position {@code i} has index
   * {@code i}.
   */
  final ArrayList<ArrayList<Ev>> threads = new ArrayList<>();
  /** For every location that has writes: their identities in coherence order. */
  final HashMap<String, ArrayList<Integer>> co = new HashMap<>();
  /**
   * The stamp the next appended entry receives. It only grows, also across revisits, so stamps order the entries by the
   * time they were added.
   */
  int stamp;
  /** How this graph was built, for the counts of dropped graphs: one of the three constants below. */
  byte origin = OTHER;

  /** A graph built in any way not named by the other constants. */
  static final byte OTHER = 0;
  /** A graph built by placing the write of an acquisition in the order of its lock, without a revisit. */
  static final byte ACQUISITION = 1;
  /** A graph built by placing the write of an acquisition in the order of its lock, after a revisit. */
  static final byte ACQUISITION_AFTER_REVISIT = 2;

  /** An empty graph of {@code program}: no entries and no writes. */
  Graph(Program program) {
    this.program = program;
    for (int t = 0; t < program.threads(); t++) {
      threads.add(new ArrayList<>());
    }
  }

  /** Returns a copy that can be changed apart from this graph; the entries, which are immutable, are shared. */
  Graph copy() {
    Graph g = new Graph(program);
    for (int t = 0; t < threads.size(); t++) {
      g.threads.get(t).addAll(threads.get(t));
    }
    for (Map.Entry<String, ArrayList<Integer>> e : co.entrySet()) {
      g.co.put(e.getKey(), new ArrayList<>(e.getValue()));
    }
    g.stamp = stamp;
    return g;
  }

  /** Returns the entry with identity {@code id} (see {@link Ev#id(int, int)}). */
  Ev get(int id) {
    return threads.get(Ev.threadOf(id)).get(Ev.indexOf(id));
  }

  /** The last entry of a thread, or null. */
  Ev last(int t) {
    ArrayList<Ev> th = threads.get(t);
    return th.isEmpty() ? null : th.get(th.size() - 1);
  }

  /** Adds an entry at the end of a thread, as the newest. */
  Ev append(int t, byte kind, String loc, Object value, int rf) {
    Ev e = new Ev(t, threads.get(t).size(), kind, loc, value, rf, stamp++);
    threads.get(t).add(e);
    return e;
  }

  /**
   * Removes the last entry of thread {@code t}. The caller ensures that it is not in a coherence order and that nothing
   * reads from it.
   */
  void removeLast(int t) {
    ArrayList<Ev> th = threads.get(t);
    th.remove(th.size() - 1);
  }

  /**
   * Returns the identities of the writes of {@code loc} in coherence order, or an empty list if it has none. A
   * non-empty list is the one this graph keeps and must not be modified by the caller.
   */
  List<Integer> order(String loc) {
    ArrayList<Integer> o = co.get(loc);
    return o == null ? List.of() : o;
  }

  /** The newest write of a location in coherence order, or {@link Ev#INIT}. */
  int coMax(String loc) {
    List<Integer> o = order(loc);
    return o.isEmpty() ? Ev.INIT : o.get(o.size() - 1);
  }

  /** The value of a write, or the initial value of the location for {@link Ev#INIT}. */
  Object valueOf(int write, String loc) {
    if (write == Ev.INIT) {
      Object v = program.initial().get(loc);
      return v != null ? v : FREE;
    }
    return get(write).value;
  }

  /** The value of the newest write of a location, or its initial value. */
  public Object newestValue(String loc) {
    return valueOf(coMax(loc), loc);
  }

  /** The value a read returns. */
  Object valueRead(Ev read) {
    return valueOf(read.rf, read.loc);
  }

  /** The events from which {@code e} is reachable by program order and reads-from, {@code e} excluded. */
  Set<Integer> prefix(Ev e) {
    Set<Integer> out = new HashSet<>();
    ArrayList<Ev> todo = new ArrayList<>();
    todo.add(e);
    while (!todo.isEmpty()) {
      Ev x = todo.remove(todo.size() - 1);
      if (x.index > 0) {
        Ev p = threads.get(x.thread).get(x.index - 1);
        if (out.add(p.id())) {
          todo.add(p);
        }
      }
      if (x.isRead() && x.rf != Ev.INIT) {
        Ev w = get(x.rf);
        if (out.add(w.id())) {
          todo.add(w);
        }
      }
    }
    return out;
  }

  /**
   * Sequential consistency with atomic lock acquisitions: program order, reads-from, the coherence orders and
   * from-read (a read before the writes that come after its source) have no cycle; and the write of a lock
   * acquisition comes right after the write its read read from.
   */
  boolean consistent() {
    Map<Integer, Integer> number = new HashMap<>();
    List<Ev> all = new ArrayList<>();
    for (ArrayList<Ev> th : threads) {
      for (Ev e : th) {
        number.put(e.id(), all.size());
        all.add(e);
      }
    }
    int n = all.size();
    List<List<Integer>> succ = new ArrayList<>(n);
    int[] indeg = new int[n];
    for (int i = 0; i < n; i++) {
      succ.add(new ArrayList<>(3));
    }
    for (Ev e : all) {
      int me = number.get(e.id());
      if (e.index > 0) {
        edge(succ, indeg, number.get(Ev.id(e.thread, e.index - 1)), me);
      }
      if (e.isRead()) {
        List<Integer> o = order(e.loc);
        int pos;
        if (e.rf == Ev.INIT) {
          pos = -1;
        } else {
          edge(succ, indeg, number.get(e.rf), me);
          pos = o.indexOf(e.rf);
          if (pos < 0) {
            continue; // the source is a write not placed yet: no from-read edge yet
          }
        }
        if (pos + 1 < o.size()) {
          int next = o.get(pos + 1);
          if (next != e.id()) {
            edge(succ, indeg, me, number.get(next));
          }
        }
      }
      if (e.kind == Ev.LOCK_WRITE) {
        Ev read = threads.get(e.thread).get(e.index - 1);
        List<Integer> o = order(e.loc);
        int pos = o.indexOf(e.id());
        if (pos >= 0) {
          int before = pos == 0 ? Ev.INIT : o.get(pos - 1);
          if (before != read.rf) {
            return false;
          }
        }
      }
    }
    for (ArrayList<Integer> o : co.values()) {
      for (int i = 0; i + 1 < o.size(); i++) {
        edge(succ, indeg, number.get(o.get(i)), number.get(o.get(i + 1)));
      }
    }
    int[] queue = new int[n];
    int head = 0;
    int tail = 0;
    for (int i = 0; i < n; i++) {
      if (indeg[i] == 0) {
        queue[tail++] = i;
      }
    }
    while (head < tail) {
      int x = queue[head++];
      for (int y : succ.get(x)) {
        if (--indeg[y] == 0) {
          queue[tail++] = y;
        }
      }
    }
    return tail == n;
  }

  /**
   * Adds the edge from node {@code from} to node {@code to} to the successor lists {@code succ} and counts it in the
   * in-degree of {@code to}.
   */
  private static void edge(List<List<Integer>> succ, int[] indeg, int from, int to) {
    succ.get(from).add(to);
    indeg[to]++;
  }

  /**
   * The events in an order that respects program order, reads-from, the coherence orders and from-read: an
   * order in which the execution can have happened. The graph must be consistent.
   */
  List<Ev> linearization() {
    java.util.Map<Integer, Integer> number = new HashMap<>();
    List<Ev> all = new ArrayList<>();
    for (ArrayList<Ev> th : threads) {
      for (Ev e : th) {
        number.put(e.id(), all.size());
        all.add(e);
      }
    }
    int n = all.size();
    List<List<Integer>> succ = new ArrayList<>(n);
    int[] indeg = new int[n];
    for (int i = 0; i < n; i++) {
      succ.add(new ArrayList<>(3));
    }
    for (Ev e : all) {
      int me = number.get(e.id());
      if (e.index > 0) {
        edge(succ, indeg, number.get(Ev.id(e.thread, e.index - 1)), me);
      }
      if (e.isRead()) {
        List<Integer> o = order(e.loc);
        int pos = -1;
        if (e.rf != Ev.INIT) {
          edge(succ, indeg, number.get(e.rf), me);
          pos = o.indexOf(e.rf);
        }
        if (pos + 1 < o.size() && (e.rf == Ev.INIT || pos >= 0)) {
          edge(succ, indeg, me, number.get(o.get(pos + 1)));
        }
      }
    }
    for (ArrayList<Integer> o : co.values()) {
      for (int i = 0; i + 1 < o.size(); i++) {
        edge(succ, indeg, number.get(o.get(i)), number.get(o.get(i + 1)));
      }
    }
    List<Ev> out = new ArrayList<>(n);
    java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
    for (int i = 0; i < n; i++) {
      if (indeg[i] == 0) {
        queue.add(i);
      }
    }
    while (!queue.isEmpty()) {
      int x = queue.poll();
      out.add(all.get(x));
      for (int y : succ.get(x)) {
        if (--indeg[y] == 0) {
          queue.add(y);
        }
      }
    }
    if (out.size() != n) {
      throw new IllegalStateException("the graph has a cycle");
    }
    return out;
  }

  /** The number of events of the program in the graph (waiting marks apart). */
  public int size() {
    int n = 0;
    for (ArrayList<Ev> th : threads) {
      for (Ev e : th) {
        if (e.kind != Ev.PARK && e.kind != Ev.AWAIT && e.kind != Ev.BEGIN) {
          n++;
        }
      }
    }
    return n;
  }

  /** The values the reads of data locations of a thread returned, in order. */
  public List<Object> readValues(int t) {
    List<Object> out = new ArrayList<>();
    for (Ev e : threads.get(t)) {
      if (e.kind == Ev.READ) {
        out.add(valueRead(e));
      }
    }
    return out;
  }

  /** The threads that acquired a lock, in the order of their acquisitions. */
  public List<Integer> acquirers(String lock) {
    return acquirers(lock, false);
  }

  /**
   * The threads that acquired a lock, in order; with {@code releasedOnly}, only the acquisitions that were
   * followed by a release of the lock by the same thread.
   */
  public List<Integer> acquirers(String lock, boolean releasedOnly) {
    List<Integer> out = new ArrayList<>();
    for (int id : order(lock)) {
      Ev w = get(id);
      if (w.kind != Ev.LOCK_WRITE) {
        continue;
      }
      if (releasedOnly) {
        boolean released = false;
        ArrayList<Ev> th = threads.get(w.thread);
        for (int i = w.index + 1; i < th.size() && !released; i++) {
          released = th.get(i).kind == Ev.UNLOCK && th.get(i).loc.equals(lock);
        }
        if (!released) {
          continue;
        }
      }
      out.add(w.thread);
    }
    return out;
  }

  /**
   * True if every thread that read a lock as held and stopped there read it from the newest write of the lock.
   * With locks that wait, a thread waits for ever exactly when the lock is held at the end; of the graphs that
   * differ only in which "held" write such a thread read, the one in which it read the newest is the
   * representative, and the others are left out.
   */
  public boolean failedAcquisitionsAreFinal() {
    for (ArrayList<Ev> th : threads) {
      for (Ev e : th) {
        if (e.kind == Ev.LOCK_READ && HELD.equals(valueRead(e)) && e.rf != coMax(e.loc)) {
          return false;
        }
      }
    }
    return true;
  }

  /** True if thread {@code t} stopped for ever. */
  public boolean stopped(int t) {
    Ev last = last(t);
    return last != null && last.kind == Ev.BLOCK;
  }

  /** True if some thread stopped for ever. */
  public boolean someThreadStopped() {
    for (int t = 0; t < threads.size(); t++) {
      if (stopped(t)) {
        return true;
      }
    }
    return false;
  }

  /** True if some thread read a lock as held and stopped there. */
  public boolean hasFailedAcquisition() {
    for (ArrayList<Ev> th : threads) {
      for (Ev e : th) {
        if (e.kind == Ev.LOCK_READ && HELD.equals(valueRead(e))) {
          return true;
        }
      }
    }
    return false;
  }

  /** Renders the entries of every thread and the coherence orders. */
  @Override
  public String toString() {
    return threads.toString() + " co=" + co;
  }
}
