package tlagraph.trust;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The TruSt exploration (Kokologiannakis, Marmanis, Gladstein, Vafeiadis, POPL 2022, Algorithm 1) for programs
 * of {@link Program}, under sequential consistency.
 *
 * <p>A graph is extended by one event of a thread at a time. A read tries every write of its location as its
 * source. A write is tried at every place in the order of the writes of its location, and it may revisit a read
 * of its location that is not before it: the events added after that read and not before the write are taken
 * away, and the read reads from the write; this is done only if every event taken away, and the read, was
 * "added maximally" (the paper's condition, which makes every graph reached once). Inconsistent graphs are
 * dropped. A graph in which no thread can go on is reported.
 *
 * <p>A lock acquisition is a read and a write of the lock, adjacent in the thread; the read must read "free".
 * With all options off, this is Algorithm 1 on the program in which a lock is a compare-and-swap that stops the
 * thread when it fails. Three options (on by default) make the lock one that waits:
 * <ul>
 *   <li>{@code postpone}: an acquisition is not attempted while the newest write of the lock is "held"; the
 *       thread waits, without an event. It tries again when a write to the lock is added. When no thread can
 *       run, one waiting acquisition is attempted for real, so that the orders in which it wins are still
 *       found.</li>
 *   <li>{@code newestHeldOnly}: an acquisition reads "held" only from the newest write of the lock, not from
 *       older ones (the thread stops in the same way whichever it reads).</li>
 *   <li>{@code waitOnRevisit}: a read of a lock that a revisit makes read "held" is taken away and the thread
 *       waits; the revisiting write is marked ("pinned") so that no later revisit takes it away.</li>
 * </ul>
 * Postponement and the removal of a failed read follow GenMC's approach. The pin is this implementation's
 * replacement for GenMC's bookkeeping (GenMC marks the prefix of a revisiting write as not revisitable). What
 * can be said for it: in the paper the revisited read would stay in the graph, older than the write and
 * reading from it, and the paper's condition then refuses every later revisit that would take the write away;
 * the pin refuses the same revisits. Where it departs from the paper: the thread's later acquisition is a new
 * read with a new place in the order of additions, so it does not protect the release it reads from as the
 * paper's old read would; whether that can lose or repeat a graph is not settled by an argument.
 *
 * <p>These treatments are tested against enumerations that use no exploration (every graph of the program,
 * each once). A proof that the resulting exploration is complete and reports no graph twice is outstanding:
 * the theorems of the paper are about Algorithm 1 with a fixed order of preference among events, not about
 * this exploration.
 */
public final class Trust {
  /** Receives the graphs in which no thread can go on. */
  public interface Listener {
    /** Receives a graph in which no thread can go on; called once for each such graph, which must not be changed. */
    void full(Graph g);
  }

  /** Counts of one exploration. */
  public static final class Stats {
    /** Graphs in which no thread can go on. */
    public long full;
    /** Calls on a consistent graph. */
    public long visited;
    /** Graphs dropped as inconsistent. */
    public long inconsistent;
    /** Places of the write of an acquisition that were not built because the graph would be inconsistent. */
    public long placesLeftOut;
    /** Revisits considered, and those that passed the condition. */
    public long revisitsConsidered;
    /** Revisits that passed the condition and were made. */
    public long revisitsTaken;
    /** Acquisitions attempted because nothing else could run. */
    public long rescheduled;
    /** Sections given up because they had no step ("await" form). */
    public long abandoned;
  }

  /**
   * Detailed counts and times of one exploration, collected only after {@link #profiling} was called: where the
   * work of the exploration goes. A read "with a choice" is one for which more than one source was tried; a write
   * "with a choice" is one tried at more than one place of the order of its location. The graphs that a write
   * builds by revisiting a read are not counted as a choice. Times are in nanoseconds and include the cost of
   * reading the clock; they overlap (the evaluations of sections, counted by the program, happen while it is
   * asked for the next operation or inside the listener) and do not add up to the time of the exploration.
   */
  public static final class Profile {
    /** Graphs dropped as inconsistent that were built by placing the write of an acquisition without a revisit. */
    public long droppedAcquisitions;
    /** Graphs dropped as inconsistent that were built by placing the write of an acquisition after a revisit. */
    public long droppedAcquisitionsAfterRevisit;
    /** Reads of data locations added. */
    public long dataReads;
    /** Reads of data locations with a choice of source. */
    public long dataReadsWithChoice;
    /** Reads of locks (the first half of an acquisition) added. */
    public long lockReads;
    /** Reads of locks with a choice of source. */
    public long lockReadsWithChoice;
    /** Writes of data locations added. */
    public long dataWrites;
    /** Writes of data locations with a choice of place. */
    public long dataWritesWithChoice;
    /** Writes of data locations that had a read they might revisit. */
    public long dataWritesWithCandidates;
    /** Writes of acquisitions added. */
    public long acquisitions;
    /** Writes of acquisitions with a choice of place. */
    public long acquisitionsWithChoice;
    /** Writes of acquisitions that had a read they might revisit. */
    public long acquisitionsWithCandidates;
    /** Releases added. */
    public long releases;
    /** Releases with a choice of place. */
    public long releasesWithChoice;
    /** Releases that had a read they might revisit. */
    public long releasesWithCandidates;
    /** Revisits refused because an event to be taken away, or the read, was not added maximally. */
    public long refusedByCondition;
    /** Revisits refused because an event to be taken away, or the read, is pinned. */
    public long refusedByPin;
    /** The greatest number of graphs scheduled and not yet visited. */
    public long maxPending;
    /** Time in the consistency check. */
    public long nanosConsistent;
    /** Time computing the events before an event. */
    public long nanosPrefix;
    /** Time building the graphs of revisits, with the test of the condition. */
    public long nanosRevisit;
    /** Time copying graphs. */
    public long nanosCopy;
    /** Time asking the program for the next operation of a thread. */
    public long nanosNext;
    /** Time in the listener of full graphs. */
    public long nanosListener;
  }

  /** The program explored. */
  private final Program program;
  /** The {@code postpone} option described in the class comment. */
  private final boolean postpone;
  /** The {@code newestHeldOnly} option described in the class comment. */
  private final boolean newestHeldOnly;
  /** The {@code waitOnRevisit} option described in the class comment. */
  private final boolean waitOnRevisit;
  /** Experimental "await" form: a lock write that revisits is marked, whatever becomes of the read. */
  private boolean pinRevisitingLockWrites;

  /**
   * True (the default) if a place of the write of an acquisition that would separate another acquisition from
   * its source is not built; false if the write is placed wherever it comes right after its own source. See
   * {@link #atomicPlace}.
   */
  private boolean leaveOutBrokenPlaces = true;
  /**
   * True if every place of the write of an acquisition that {@link #leaveOutBrokenPlaces} leaves out is still
   * built and checked to be inconsistent; an exception reports one that is not. For tests.
   */
  private boolean checkPlacesLeftOut;

  /**
   * Chooses whether a place of the write of an acquisition that would separate another acquisition from its
   * source is left out (the default) or built. The graphs reported are the same: such a graph is dropped as
   * inconsistent at its next visit. One difference remains: a graph with more events than the exploration
   * admits is reported by an exception when it is visited, so a graph that is left out cannot raise it.
   */
  public Trust leavingOutBrokenPlaces(boolean leaveOut) {
    this.leaveOutBrokenPlaces = leaveOut;
    return this;
  }

  /**
   * Makes the exploration build every place of the write of an acquisition that it leaves out and check that
   * the graph is inconsistent, so that a run shows, on every graph it reaches, that nothing consistent is left
   * out. An {@link IllegalStateException} reports a consistent one.
   */
  public Trust checkingPlacesLeftOut() {
    this.checkPlacesLeftOut = true;
    return this;
  }

  /** Turns on what the experimental "await" form of a program of sections needs. */
  public Trust forAwait() {
    this.pinRevisitingLockWrites = true;
    return this;
  }
  /** Receives every full graph. */
  private final Listener listener;
  /** The counts of this exploration, updated as it goes. */
  private final Stats stats = new Stats();
  /** The detailed counts and times of this exploration, or null if they are not collected. */
  private Profile profile;
  /** The greatest number of full graphs reported; one more ends the exploration with {@link LimitReached}. */
  private final long maxFull;
  /** A guard against a program that does not end: no graph may have more events. */
  private int maxEvents = 10_000;

  /**
   * @param program the program to explore
   * @param postpone postpone an acquisition while the lock is held, and attempt it when nothing else can run
   * @param newestHeldOnly a failed acquisition reads only the newest write of the lock
   * @param waitOnRevisit an acquisition that a revisit turns into a failed one is removed, and the thread waits
   * @param maxFull the greatest number of complete executions to report
   * @param listener receives every complete execution
   */
  public Trust(Program program, boolean postpone, boolean newestHeldOnly, boolean waitOnRevisit, long maxFull,
      Listener listener) {
    this.program = program;
    this.postpone = postpone;
    this.newestHeldOnly = newestHeldOnly;
    this.waitOnRevisit = waitOnRevisit;
    this.maxFull = maxFull;
    this.listener = listener;
  }

  /** Thrown when more full graphs than the limit were reached. */
  public static final class LimitReached extends RuntimeException {
    /** The serialization version of this exception class. */
    private static final long serialVersionUID = 1L;

    /** An exception for an exploration that reached more than {@code limit} full graphs. */
    LimitReached(long limit) {
      super("more than " + limit + " full graphs");
    }
  }

  /**
   * Explores. The graphs still to be visited are kept on a stack of this object, not on the Java stack: the
   * depth of the exploration is the number of events of a graph, which can be large.
   */
  public Stats run() {
    todo.clear();
    visit(new Graph(program));
    while (!todo.isEmpty()) {
      visit0(todo.pop());
    }
    return stats;
  }

  /** The graphs scheduled but not visited yet, used as a stack, so that the exploration is depth first. */
  private final java.util.ArrayDeque<Graph> todo = new java.util.ArrayDeque<>();

  /** Schedules {@code g}, which the exploration owns from now on, to be visited. */
  private void visit(Graph g) {
    todo.push(g);
    if (profile != null && todo.size() > profile.maxPending) {
      profile.maxPending = todo.size();
    }
  }

  /** Counters of the exploration so far. */
  public Stats stats() {
    return stats;
  }

  /** Makes this exploration collect the detailed counts and times of {@link Profile}; it changes no result. */
  public Trust profiling() {
    this.profile = new Profile();
    return this;
  }

  /** The detailed counts and times so far, or null if {@link #profiling} was not called. */
  public Profile profile() {
    return profile;
  }

  /** The clock, if times are collected; else 0. */
  private long clock() {
    return profile == null ? 0 : System.nanoTime();
  }

  /** A copy of {@code g}, with the time it took counted. */
  private Graph copy(Graph g) {
    long t0 = clock();
    Graph h = g.copy();
    if (profile != null) {
      profile.nanosCopy += System.nanoTime() - t0;
    }
    return h;
  }

  /** The events before {@code e} in {@code g}, with the time it took counted. */
  private Set<Integer> prefix(Graph g, Ev e) {
    long t0 = clock();
    Set<Integer> p = g.prefix(e);
    if (profile != null) {
      profile.nanosPrefix += System.nanoTime() - t0;
    }
    return p;
  }

  /** The number of operations a thread has completed and its next operation, or null. */
  private Op nextOp(Graph g, int t) {
    int done = 0;
    for (Ev e : g.threads.get(t)) {
      if (e.kind == Ev.READ || e.kind == Ev.WRITE || e.kind == Ev.LOCK_WRITE || e.kind == Ev.UNLOCK
          || e.kind == Ev.BEGIN) {
        done++;
      }
    }
    long t0 = clock();
    Op op = program.next(t, done, g.readValues(t));
    if (profile != null) {
      profile.nanosNext += System.nanoTime() - t0;
    }
    return op;
  }

  /** Visits one graph: drops it if inconsistent, else extends it by the next event in every way. */
  private void visit0(Graph g) {
    if (g.size() > maxEvents) {
      throw new IllegalStateException("a graph with more than " + maxEvents + " events: " + g);
    }
    long t0 = clock();
    boolean consistent = g.consistent();
    if (profile != null) {
      profile.nanosConsistent += System.nanoTime() - t0;
    }
    if (!consistent) {
      stats.inconsistent++;
      if (profile != null && g.origin == Graph.ACQUISITION) {
        profile.droppedAcquisitions++;
      } else if (profile != null && g.origin == Graph.ACQUISITION_AFTER_REVISIT) {
        profile.droppedAcquisitionsAfterRevisit++;
      }
      return;
    }
    stats.visited++;
    int n = program.threads();
    // The write of a lock acquisition comes right after its read.
    for (int t = 0; t < n; t++) {
      Ev last = g.last(t);
      if (last != null && last.kind == Ev.LOCK_READ && Graph.FREE.equals(g.valueRead(last))) {
        write(g, t, Ev.LOCK_WRITE, last.loc, Graph.HELD);
        return;
      }
    }
    for (int t = 0; t < n; t++) {
      Ev last = g.last(t);
      if (last != null && (last.kind == Ev.BLOCK || last.kind == Ev.PARK || last.kind == Ev.AWAIT)) {
        continue;
      }
      Op op = nextOp(g, t);
      if (op == null) {
        continue;
      }
      if (op.kind == Op.Kind.LOCK && postpone && Graph.HELD.equals(g.valueOf(g.coMax(op.loc), op.loc))) {
        g.append(t, Ev.PARK, op.loc, null, Ev.NONE);
        continue;
      }
      step(g, t, op);
      return;
    }
    // Nothing can run. A waiting acquisition is attempted for real.
    for (int t = 0; t < n; t++) {
      Ev last = g.last(t);
      if (last != null && last.kind == Ev.PARK) {
        stats.rescheduled++;
        g.removeLast(t);
        acquire(g, t, last.loc);
        return;
      }
    }
    stats.full++;
    if (stats.full > maxFull) {
      throw new LimitReached(maxFull);
    }
    long t1 = clock();
    listener.full(g);
    if (profile != null) {
      profile.nanosListener += System.nanoTime() - t1;
    }
  }

  /**
   * Adds the event of operation {@code op} of thread {@code t} to {@code g} in every way the operation allows and
   * schedules each resulting graph. The exploration owns {@code g} from now on: it may be changed and scheduled itself.
   */
  private void step(Graph g, int t, Op op) {
    switch (op.kind) {
      case READ: {
        List<Integer> sources = new ArrayList<>(g.order(op.loc));
        int built = 0;
        for (int i = sources.size() - 1; i >= oldestSource(g, t, op.loc); i--) {
          Graph h = copy(g);
          h.append(t, Ev.READ, op.loc, null, i < 0 ? Ev.INIT : sources.get(i));
          visit(h);
          built++;
        }
        if (profile != null) {
          profile.dataReads++;
          profile.dataReadsWithChoice += built > 1 ? 1 : 0;
        }
        return;
      }
      case LOCK:
        acquire(g, t, op.loc);
        return;
      case WRITE:
        write(g, t, Ev.WRITE, op.loc, op.value);
        return;
      case UNLOCK:
        write(g, t, Ev.UNLOCK, op.loc, Graph.FREE);
        return;
      case BLOCK:
        g.append(t, Ev.BLOCK, null, null, Ev.NONE);
        visit(g);
        return;
      case BEGIN:
        g.append(t, Ev.BEGIN, null, null, Ev.NONE);
        visit(g);
        return;
      case ABANDON:
        abandon(g, t, op);
        visit(g);
        return;
      default:
        throw new IllegalStateException();
    }
  }

  /**
   * The oldest write of {@code loc}, as a position in its coherence order (-1 for the initial value), that the
   * next event of thread {@code t} can read from: a write that comes before a write that is already before the
   * thread's last event would close a cycle. (GenMC and JMC prune the candidates of a read in the same way.)
   */
  private int oldestSource(Graph g, int t, String loc) {
    Ev last = g.last(t);
    if (last == null) {
      return -1;
    }
    Set<Integer> before = prefix(g, last);
    before.add(last.id());
    List<Integer> writes = g.order(loc);
    for (int i = writes.size() - 1; i >= 0; i--) {
      if (before.contains(writes.get(i))) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Takes the events of the section thread {@code t} is in out of the graph and makes the thread wait. The
   * section has only acquired locks and read: its lock writes are the newest of their locks and nothing reads
   * from them.
   */
  private void abandon(Graph g, int t, Op op) {
    ArrayList<Ev> th = g.threads.get(t);
    stats.abandoned++;
    while (true) {
      Ev e = th.get(th.size() - 1);
      if (e.kind == Ev.LOCK_WRITE && (e.pinned || e.anchor)) {
        // The section placed itself before another by a revisit with this lock write. What it did after is
        // taken out; the lock stays held, and the thread waits there for a write that gives it a step.
        break;
      }
      th.remove(th.size() - 1);
      if (e.kind == Ev.LOCK_WRITE) {
        ArrayList<Integer> o = g.co.get(e.loc);
        if (o.get(o.size() - 1) != e.id()) {
          throw new IllegalStateException("an abandoned section holds a lock that was written again: " + e);
        }
        o.remove(o.size() - 1);
        for (int u = 0; u < program.threads(); u++) {
          Ev last = g.last(u);
          if (u != t && last != null && last.kind == Ev.PARK && last.loc.equals(e.loc)) {
            g.removeLast(u);
          }
        }
      } else if (e.kind == Ev.WRITE || e.kind == Ev.UNLOCK) {
        throw new IllegalStateException("an abandoned section has written: " + e);
      }
      if (e.kind == Ev.BEGIN) {
        break;
      }
    }
    g.append(t, Ev.AWAIT, null, op.value, Ev.NONE);
  }

  /** The read of a lock acquisition, from every source allowed. */
  private void acquire(Graph g, int t, String lock) {
    List<Integer> sources = new ArrayList<>(g.order(lock));
    int newest = g.coMax(lock);
    int built = 0;
    for (int i = sources.size() - 1; i >= oldestSource(g, t, lock); i--) {
      int w = i < 0 ? Ev.INIT : sources.get(i);
      boolean held = Graph.HELD.equals(g.valueOf(w, lock));
      if (held && newestHeldOnly && w != newest) {
        continue;
      }
      Graph h = copy(g);
      h.append(t, Ev.LOCK_READ, lock, null, w);
      if (held) {
        h.append(t, Ev.BLOCK, null, null, Ev.NONE);
      }
      visit(h);
      built++;
    }
    if (profile != null) {
      profile.lockReads++;
      profile.lockReadsWithChoice += built > 1 ? 1 : 0;
    }
  }

  /** Adds a write of thread {@code t}: every place in the coherence order, and every revisit it may make. */
  private void write(Graph base, int t, byte kind, String loc, Object value) {
    Ev a = base.append(t, kind, loc, value, Ev.NONE);
    // A thread waiting for this lock tries again; so does a thread waiting for a write of this location.
    for (int u = 0; u < program.threads(); u++) {
      Ev last = base.last(u);
      if (last != null && last.kind == Ev.PARK && last.loc.equals(loc)) {
        base.removeLast(u);
      } else if (last != null && last.kind == Ev.AWAIT && kind == Ev.WRITE
          && ((java.util.Set<?>) last.value).contains(loc)) {
        base.removeLast(u);
      }
    }
    Set<Integer> prefix = prefix(base, a);
    int places = base.order(loc).size();
    // A place before a write that is before this one would close a cycle: such places are not tried.
    int firstPlace = 0;
    List<Integer> writes = base.order(loc);
    for (int i = writes.size() - 1; i >= 0; i--) {
      if (prefix.contains(writes.get(i))) {
        firstPlace = i + 1;
        break;
      }
    }
    // The reads this write may revisit, found before the graph is changed by the calls below.
    List<Ev> candidates = new ArrayList<>();
    for (ArrayList<Ev> th : base.threads) {
      for (Ev r : th) {
        if (r.isRead() && r.loc.equals(loc) && !prefix.contains(r.id()) && r.id() != a.id()) {
          candidates.add(r);
        }
      }
    }
    int built = 0;
    for (int pos = places; pos >= firstPlace; pos--) {
      if (kind == Ev.LOCK_WRITE && !atomicPlace(base, a, pos)) {
        continue;
      }
      Graph h = copy(base);
      h.co.computeIfAbsent(loc, k -> new ArrayList<>()).add(pos, a.id());
      h.origin = kind == Ev.LOCK_WRITE ? Graph.ACQUISITION : Graph.OTHER;
      visit(h);
      built++;
    }
    if (profile != null) {
      int choice = built > 1 ? 1 : 0;
      int revisiting = candidates.isEmpty() ? 0 : 1;
      if (kind == Ev.WRITE) {
        profile.dataWrites++;
        profile.dataWritesWithChoice += choice;
        profile.dataWritesWithCandidates += revisiting;
      } else if (kind == Ev.LOCK_WRITE) {
        profile.acquisitions++;
        profile.acquisitionsWithChoice += choice;
        profile.acquisitionsWithCandidates += revisiting;
      } else {
        profile.releases++;
        profile.releasesWithChoice += choice;
        profile.releasesWithCandidates += revisiting;
      }
    }
    for (Ev r : candidates) {
      stats.revisitsConsidered++;
      long t0 = clock();
      Graph h = revisit(base, a, r, prefix);
      if (profile != null) {
        profile.nanosRevisit += System.nanoTime() - t0;
      }
      if (h == null) {
        continue;
      }
      stats.revisitsTaken++;
      if (pinRevisitingLockWrites && a.kind == Ev.LOCK_WRITE) {
        ArrayList<Ev> th = h.threads.get(a.thread);
        th.set(a.index, th.get(a.index).pin());
      }
      int n = h.order(loc).size();
      for (int pos = n; pos >= 0; pos--) {
        if (kind == Ev.LOCK_WRITE && !atomicPlace(h, a, pos)) {
          continue;
        }
        Graph k = copy(h);
        k.co.computeIfAbsent(loc, x -> new ArrayList<>()).add(pos, a.id());
        k.origin = kind == Ev.LOCK_WRITE ? Graph.ACQUISITION_AFTER_REVISIT : Graph.OTHER;
        visit(k);
      }
    }
  }

  /**
   * True if the write {@code a} of an acquisition may be placed at {@code pos} in the coherence order of its
   * lock in {@code g}, in which it is not placed yet.
   *
   * <p>An acquisition is atomic: no write of the lock may come between the write its read read from and its
   * own write. So {@code a} must come right after its source. If the write that would follow it there is the
   * write of another acquisition, that one came right after the same source (or its own acquisition was already
   * broken), and putting {@code a} between the two breaks it: the graph would be dropped as inconsistent at its
   * next visit, and with {@link #leaveOutBrokenPlaces} it is not built. That other acquisition cannot read from
   * {@code a}: {@code a} is new, and the one read a revisit makes read from it loses its own write. In a program
   * whose lock locations are written only by acquisitions and their properly matched releases, a write that
   * follows a free source is always such an acquisition, so the write of an acquisition is then placed only at
   * the end of the order of its lock. Only the place is left out: the revisits of {@code a} are found before,
   * from the graph in which it is not placed.
   */
  private boolean atomicPlace(Graph g, Ev a, int pos) {
    Ev read = g.threads.get(a.thread).get(a.index - 1);
    List<Integer> order = g.order(a.loc);
    int before = pos == 0 ? Ev.INIT : order.get(pos - 1);
    if (before != read.rf) {
      return false;
    }
    if (pos == order.size() || !leaveOutBrokenPlaces || g.get(order.get(pos)).kind != Ev.LOCK_WRITE) {
      return true;
    }
    stats.placesLeftOut++;
    if (checkPlacesLeftOut) {
      Graph h = g.copy();
      h.co.computeIfAbsent(a.loc, k -> new ArrayList<>()).add(pos, a.id());
      if (h.consistent()) {
        throw new IllegalStateException("a consistent place of an acquisition was left out: " + a + " at "
            + pos + " in " + h);
      }
    }
    return false;
  }

  /**
   * The graph in which the write {@code a} (not yet placed in the coherence order) revisits the read {@code r},
   * or null if the revisit is not allowed.
   */
  private Graph revisit(Graph base, Ev a, Ev r, Set<Integer> prefix) {
    List<Ev> deleted = new ArrayList<>();
    for (ArrayList<Ev> th : base.threads) {
      for (Ev e : th) {
        if (e.stamp > r.stamp && !prefix.contains(e.id()) && e.id() != a.id()) {
          deleted.add(e);
        }
      }
    }
    if (!maximallyAdded(base, r, prefix)) {
      refused(r);
      return null;
    }
    for (Ev e : deleted) {
      if (!maximallyAdded(base, e, prefix)) {
        refused(e);
        return null;
      }
    }
    Graph h = new Graph(program);
    h.stamp = base.stamp;
    java.util.HashSet<Integer> gone = new java.util.HashSet<>();
    for (Ev e : deleted) {
      gone.add(e.id());
    }
    for (int t = 0; t < base.threads.size(); t++) {
      for (Ev e : base.threads.get(t)) {
        if (gone.contains(e.id())) {
          break; // what is taken away is the end of the thread
        }
        h.threads.get(t).add(e.id() == r.id() ? e.withRf(a.id()) : e);
      }
    }
    for (java.util.Map.Entry<String, ArrayList<Integer>> e : base.co.entrySet()) {
      ArrayList<Integer> o = new ArrayList<>();
      for (int id : e.getValue()) {
        if (!gone.contains(id)) {
          o.add(id);
        }
      }
      h.co.put(e.getKey(), o);
    }
    for (int t = 0; t < h.threads.size(); t++) {
      ArrayList<Ev> th = h.threads.get(t);
      for (int i = 0; i < th.size(); i++) {
        if (th.get(i).index != i) {
          throw new IllegalStateException("a revisit left a gap in thread " + t);
        }
      }
    }
    if (r.kind == Ev.LOCK_READ && Graph.HELD.equals(a.value)) {
      // The acquisition now reads "held".
      if (waitOnRevisit) {
        h.removeLast(r.thread);
        if (pinRevisitingLockWrites) {
          // Experimental "await" form: the section of the revisited thread is cut in the middle. The locks it
          // already took stay taken whatever happens: its last lock write is marked like a revisiting one.
          Ev before = h.last(r.thread);
          if (before != null && before.kind == Ev.LOCK_WRITE) {
            ArrayList<Ev> cut = h.threads.get(r.thread);
            cut.set(before.index, before.anchored());
          }
        }
        h.append(r.thread, Ev.PARK, r.loc, null, Ev.NONE);
        ArrayList<Ev> th = h.threads.get(a.thread);
        th.set(a.index, th.get(a.index).pin());
      } else {
        h.append(r.thread, Ev.BLOCK, null, null, Ev.NONE);
      }
    }
    return h;
  }

  /** Counts a revisit refused because of the event {@code e}: by its pin, or by the paper's condition. */
  private void refused(Ev e) {
    if (profile == null) {
      return;
    }
    if ((e.isRead() || e.isWrite()) && e.pinned) {
      profile.refusedByPin++;
    } else {
      profile.refusedByCondition++;
    }
  }

  /**
   * The paper's condition for an event {@code e} with respect to the revisiting write, whose strict prefix is
   * {@code prefix}. "Previous" is the set of the events added no later than {@code e}, with those of the
   * prefix. A write must not be read by a read of Previous, and must be the newest write of its location in
   * Previous. A read must read from a write of Previous that is the newest write of its location in Previous.
   * Other events pass.
   */
  private static boolean maximallyAdded(Graph g, Ev e, Set<Integer> prefix) {
    if (!e.isRead() && !e.isWrite()) {
      return true;
    }
    if (e.pinned) {
      return false;
    }
    if (e.isWrite()) {
      for (ArrayList<Ev> th : g.threads) {
        for (Ev x : th) {
          if (x.isRead() && x.rf == e.id() && (x.stamp <= e.stamp || prefix.contains(x.id()))) {
            return false;
          }
        }
      }
    }
    int w = e.isRead() ? e.rf : e.id();
    if (w != Ev.INIT) {
      Ev we = g.get(w);
      if (!(we.stamp <= e.stamp || prefix.contains(w))) {
        return false;
      }
    }
    List<Integer> order = g.order(e.loc);
    int pos = w == Ev.INIT ? -1 : order.indexOf(w);
    if (w != Ev.INIT && pos < 0) {
      throw new IllegalStateException("a write that is not in its coherence order: " + g.get(w));
    }
    for (int j = pos + 1; j < order.size(); j++) {
      Ev later = g.get(order.get(j));
      if (later.stamp <= e.stamp || prefix.contains(later.id())) {
        return false;
      }
    }
    return true;
  }
}
