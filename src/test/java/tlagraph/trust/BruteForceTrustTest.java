package tlagraph.trust;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import org.junit.Test;

/**
 * The exploration without the treatments of acquisitions against a brute-force enumeration of the graphs of a
 * program: every interleaving of single operations under sequential consistency is run, a lock acquisition being
 * a compare-and-swap that stops the thread when it reads "held"; the graph of an interleaving is, for every
 * thread, its events with the write each read reads from, and for every location the order of its writes. The
 * exploration must report every graph of the enumeration exactly once and nothing else.
 */
public class BruteForceTrustTest {

  /**
   * The code of the threads of a program as one function: the next operation of a thread, which may depend on
   * the values the thread has read.
   */
  interface Fn {
    /** The next operation of thread {@code t}, as {@link Program#next} defines it; null when the thread ends. */
    Op next(int t, int done, List<Object> reads);
  }

  /**
   * Builds a program from its initial values, its number of threads and the function that gives the operations.
   *
   * @param init the initial value of every data location
   * @param threads the number of threads
   * @param fn the next operation of each thread
   * @return the program
   */
  static Program program(SortedMap<String, Object> init, int threads, Fn fn) {
    return new Program() {
      /** Returns the initial values given to {@link BruteForceTrustTest#program}. */
      @Override
      public SortedMap<String, Object> initial() {
        return init;
      }

      /** Returns the number of threads given to {@link BruteForceTrustTest#program}. */
      @Override
      public int threads() {
        return threads;
      }

      /** Delegates to the function given to {@link BruteForceTrustTest#program}. */
      @Override
      public Op next(int t, int done, List<Object> reads) {
        return fn.next(t, done, reads);
      }
    };
  }

  /** Straight-line threads (no dependence on values). */
  static Program straight(SortedMap<String, Object> init, List<List<Op>> threads) {
    return program(init, threads.size(), (t, done, reads) -> done < threads.get(t).size()
        ? threads.get(t).get(done) : null);
  }

  // ------------------------------------------------------------------------------------------ brute force

  /** An event of the enumeration: kind, location, value written, source of a read ("t.i" or "init"). */
  private static final class BEv {
    /**
     * The kind: {@code R} a read, {@code W} a write, {@code LR} and {@code LW} the read and the write of a lock
     * acquisition, {@code U} the write of a release, {@code BLOCK} the end of a thread that stopped; the
     * canonical form of a graph of the exploration may also contain {@code PARK}.
     */
    final String kind;
    /** The location accessed, or null for {@code BLOCK}. */
    final String loc;
    /** The value written, or null for an event that does not write. */
    final Object value;
    /**
     * The write a read reads from, as {@code t.i} (event {@code i} of thread {@code t}) or {@code init} for the
     * initial value; null for an event that does not read.
     */
    final String rf;

    /** Creates an event with the given kind, location, value written and source of the read. */
    BEv(String kind, String loc, Object value, String rf) {
      this.kind = kind;
      this.loc = loc;
      this.value = value;
      this.rf = rf;
    }

    /**
     * Returns the event as {@code kind(loc=value<-rf)}, with the parts that are null left out; this text is part of
     * the canonical form of a graph, so equal events print equally.
     */
    @Override
    public String toString() {
      return kind + "(" + loc + (value != null ? "=" + value : "") + (rf != null ? "<-" + rf : "") + ")";
    }
  }

  /**
   * Whether the enumeration models waiting locks: a thread whose acquisition would read "held" does not run, and
   * when no thread can run every thread that waits ends with an acquisition that reads the newest write of the
   * lock. When false, an acquisition that reads "held" stops the thread at once. Set only for the duration of
   * {@link #randomProgramsWithWaitingLocks}.
   */
  static boolean wait;

  /**
   * Enumerates all interleavings of the operations of a program under sequential consistency and returns the
   * canonical forms (see {@link #key(List, Map)}) of the graphs of the interleavings that cannot be continued.
   *
   * @param p the program
   * @param maxStates the greatest number of distinct partial graphs to visit
   * @return the set of canonical forms of the complete graphs
   * @throws IllegalStateException if more than {@code maxStates} partial graphs are visited
   */
  static Set<String> bruteForce(Program p, int maxStates) {
    Set<String> graphs = new HashSet<>();
    List<List<BEv>> threads = new ArrayList<>();
    for (int t = 0; t < p.threads(); t++) {
      threads.add(new ArrayList<>());
    }
    brute(p, threads, new TreeMap<>(), new HashMap<>(), graphs, new HashSet<>(), maxStates);
    return graphs;
  }

  /**
   * The canonical form of a graph: the events of every thread in program order, each read with its source, and
   * for every location the order of its writes (coherence order), with the locations sorted.
   */
  private static String key(List<List<BEv>> threads, Map<String, List<String>> co) {
    return threads + " co=" + new TreeMap<>(co);
  }

  /**
   * Visits one partial graph of the enumeration: continues it with the next operation of every thread that can
   * run, each read reading the newest write of its location, and records its canonical form in {@code graphs}
   * when no thread can run. Partial graphs already in {@code seen} are not visited again.
   *
   * @param threads the events of every thread so far
   * @param co the order of the writes of every location so far
   * @param last the newest write of every location written so far, as {@code t.i}
   * @param graphs receives the canonical forms of the complete graphs
   * @param seen the canonical forms of the partial graphs visited
   * @param maxStates the greatest size of {@code seen}
   * @throws IllegalStateException if {@code seen} grows beyond {@code maxStates}
   */
  private static void brute(Program p, List<List<BEv>> threads, TreeMap<String, List<String>> co,
      Map<String, String> last, Set<String> graphs, Set<String> seen, int maxStates) {
    String k = key(threads, co);
    if (!seen.add(k)) {
      return;
    }
    if (seen.size() > maxStates) {
      throw new IllegalStateException("too many states");
    }
    boolean moved = false;
    for (int t = 0; t < threads.size(); t++) {
      List<BEv> th = threads.get(t);
      if (!th.isEmpty() && th.get(th.size() - 1).kind.equals("BLOCK")) {
        continue;
      }
      int done = 0;
      List<Object> reads = new ArrayList<>();
      for (BEv e : th) {
        if (e.kind.equals("R")) {
          done++;
          reads.add(valueOf(p, threads, e.rf, e.loc));
        } else if (e.kind.equals("W") || e.kind.equals("LW") || e.kind.equals("U")) {
          done++;
        }
      }
      Op op = p.next(t, done, reads);
      if (op == null) {
        continue;
      }
      if (wait && op.kind == Op.Kind.LOCK
          && Graph.HELD.equals(valueOf(p, threads, last.getOrDefault(op.loc, "init"), op.loc))) {
        continue; // the thread waits
      }
      moved = true;
      List<List<BEv>> t2 = copy(threads);
      TreeMap<String, List<String>> co2 = copyCo(co);
      Map<String, String> last2 = new HashMap<>(last);
      List<BEv> mine = t2.get(t);
      String src = last.getOrDefault(op.loc, "init");
      switch (op.kind) {
        case READ:
          mine.add(new BEv("R", op.loc, null, src));
          break;
        case WRITE:
          write(t, mine, co2, last2, "W", op.loc, op.value);
          break;
        case UNLOCK:
          write(t, mine, co2, last2, "U", op.loc, Graph.FREE);
          break;
        case LOCK: {
          Object v = valueOf(p, threads, src, op.loc);
          mine.add(new BEv("LR", op.loc, null, src));
          if (Graph.HELD.equals(v)) {
            mine.add(new BEv("BLOCK", null, null, null));
          } else {
            write(t, mine, co2, last2, "LW", op.loc, Graph.HELD);
          }
          break;
        }
        case BLOCK:
          mine.add(new BEv("BLOCK", null, null, null));
          break;
        default:
          throw new IllegalStateException();
      }
      brute(p, t2, co2, last2, graphs, seen, maxStates);
    }
    if (!moved) {
      if (wait) {
        // Every thread that waits for a held lock waits for ever: its acquisition reads the newest write.
        List<List<BEv>> t2 = copy(threads);
        for (int t = 0; t < t2.size(); t++) {
          List<BEv> th = t2.get(t);
          if (!th.isEmpty() && th.get(th.size() - 1).kind.equals("BLOCK")) {
            continue;
          }
          int done = 0;
          List<Object> reads = new ArrayList<>();
          for (BEv e : th) {
            if (e.kind.equals("R")) {
              done++;
              reads.add(valueOf(p, threads, e.rf, e.loc));
            } else if (e.kind.equals("W") || e.kind.equals("LW") || e.kind.equals("U")) {
              done++;
            }
          }
          Op op = p.next(t, done, reads);
          if (op != null && op.kind == Op.Kind.LOCK) {
            th.add(new BEv("LR", op.loc, null, last.getOrDefault(op.loc, "init")));
            th.add(new BEv("BLOCK", null, null, null));
          }
        }
        graphs.add(key(t2, co));
      } else {
        graphs.add(key(threads, co));
      }
    }
  }

  /**
   * Appends a write event of thread {@code t} to its events {@code mine}, appends it to the coherence order of
   * its location and makes it the newest write there.
   */
  private static void write(int t, List<BEv> mine, TreeMap<String, List<String>> co, Map<String, String> last,
      String kind, String loc, Object value) {
    String id = t + "." + mine.size();
    mine.add(new BEv(kind, loc, value, null));
    co.computeIfAbsent(loc, x -> new ArrayList<>()).add(id);
    last.put(loc, id);
  }

  /**
   * The value a read with source {@code rf} returns: the value of the write {@code t.i}, or for {@code init} the
   * initial value of the location, which is {@link Graph#FREE} for a lock.
   */
  private static Object valueOf(Program p, List<List<BEv>> threads, String rf, String loc) {
    if (rf.equals("init")) {
      Object v = p.initial().get(loc);
      return v != null ? v : Graph.FREE;
    }
    String[] ti = rf.split("\\.");
    return threads.get(Integer.parseInt(ti[0])).get(Integer.parseInt(ti[1])).value;
  }

  /** A copy of the events of all threads, with new lists and the same (immutable) events. */
  private static List<List<BEv>> copy(List<List<BEv>> threads) {
    List<List<BEv>> out = new ArrayList<>();
    for (List<BEv> th : threads) {
      out.add(new ArrayList<>(th));
    }
    return out;
  }

  /** A copy of the coherence orders, with new lists. */
  private static TreeMap<String, List<String>> copyCo(TreeMap<String, List<String>> co) {
    TreeMap<String, List<String>> out = new TreeMap<>();
    for (Map.Entry<String, List<String>> e : co.entrySet()) {
      out.put(e.getKey(), new ArrayList<>(e.getValue()));
    }
    return out;
  }

  /** The same canonical form for a graph of the exploration. */
  static String key(Graph g) {
    List<List<BEv>> threads = new ArrayList<>();
    String[] kinds = {"R", "W", "LR", "LW", "U", "BLOCK", "PARK"};
    for (ArrayList<Ev> th : g.threads) {
      List<BEv> l = new ArrayList<>();
      for (Ev e : th) {
        String rf = e.isRead() ? (e.rf == Ev.INIT ? "init" : Ev.threadOf(e.rf) + "." + Ev.indexOf(e.rf)) : null;
        l.add(new BEv(kinds[e.kind], e.loc, e.isWrite() ? e.value : null, rf));
      }
      threads.add(l);
    }
    TreeMap<String, List<String>> co = new TreeMap<>();
    for (Map.Entry<String, ArrayList<Integer>> e : g.co.entrySet()) {
      List<String> l = new ArrayList<>();
      for (int id : e.getValue()) {
        l.add(Ev.threadOf(id) + "." + Ev.indexOf(id));
      }
      if (!l.isEmpty()) {
        co.put(e.getKey(), l);
      }
    }
    return key(threads, co);
  }

  /** Runs the brute-force enumeration and the exploration; a failure description or null. */
  static String compare(String name, Program p, boolean postpone, boolean newest, boolean wait) {
    return compare(name, p, bruteForce(p, 3_000_000), postpone, newest, wait);
  }

  /**
   * Runs the exploration and compares the graphs it reports with {@code expected}, the graphs of the brute-force
   * enumeration; a failure description or null.
   */
  static String compare(String name, Program p, Set<String> expected, boolean postpone, boolean newest,
      boolean wait) {
    Map<String, Integer> got = new HashMap<>();
    Trust trust = new Trust(p, postpone, newest, wait, 1_000_000, g -> got.merge(key(g), 1, Integer::sum))
        .checkingPlacesLeftOut();
    try {
      trust.run();
    } catch (RuntimeException | StackOverflowError e) {
      return name + ": exception " + e;
    }
    for (Map.Entry<String, Integer> e : got.entrySet()) {
      if (e.getValue() != 1) {
        return name + ": graph reported " + e.getValue() + " times: " + e.getKey();
      }
    }
    if (!got.keySet().equals(expected)) {
      Set<String> lost = new HashSet<>(expected);
      lost.removeAll(got.keySet());
      Set<String> extra = new HashSet<>(got.keySet());
      extra.removeAll(expected);
      return name + ": expected " + expected.size() + ", reported " + got.size() + "; lost " + lost.size()
          + (lost.isEmpty() ? "" : " e.g. " + lost.iterator().next()) + "; extra " + extra.size()
          + (extra.isEmpty() ? "" : " e.g. " + extra.iterator().next());
    }
    return null;
  }

  /**
   * Builds a map of initial values from alternating names and values, for example {@code init("x", 0, "y", 0)}.
   */
  static SortedMap<String, Object> init(Object... kv) {
    TreeMap<String, Object> m = new TreeMap<>();
    for (int i = 0; i < kv.length; i += 2) {
      m.put((String) kv[i], kv[i + 1]);
    }
    return m;
  }

  // ------------------------------------------------------------------------------------------ litmus tests

  /** A read of location {@code l}. */
  static Op r(String l) {
    return Op.read(l);
  }

  /** A write of {@code v} to location {@code l}. */
  static Op w(String l, int v) {
    return Op.write(l, v);
  }

  /** The operation lists of the threads of a straight-line program, one argument per thread. */
  @SafeVarargs
  static List<List<Op>> th(List<Op>... ts) {
    List<List<Op>> out = new ArrayList<>();
    Collections.addAll(out, ts);
    return out;
  }

  /**
   * Litmus programs without locks: w+w+rr, r+ww, store buffering, message passing, coherence tests. Each runs
   * without and with the treatments of acquisitions, which must change nothing in a program that takes no lock.
   */
  @Test
  public void litmus() {
    SortedMap<String, Object> xy = init("x", 0, "y", 0);
    Object[][] cases = {
      {"w+w+rr", straight(xy, th(List.of(w("x", 1)), List.of(w("x", 2)), List.of(r("x"), r("x"))))},
      {"r+ww", straight(xy, th(List.of(r("x")), List.of(w("x", 1), w("x", 2))))},
      {"sb", straight(xy, th(List.of(w("x", 1), r("y")), List.of(w("y", 1), r("x"))))},
      {"mp", straight(xy, th(List.of(w("x", 1), w("y", 1)), List.of(r("y"), r("x"))))},
      {"corr", straight(xy, th(List.of(w("x", 1)), List.of(r("x"), r("x")), List.of(w("x", 2))))},
      {"iriw", straight(xy, th(List.of(w("x", 1)), List.of(w("y", 1)), List.of(r("x"), r("y")),
          List.of(r("y"), r("x"))))},
      {"2+2w", straight(xy, th(List.of(w("x", 1), w("y", 2)), List.of(w("y", 1), w("x", 2))))},
      {"w+rw+r", straight(xy, th(List.of(w("x", 1)), List.of(r("x"), w("x", 2)), List.of(r("x"))))},
      {"same value", straight(xy, th(List.of(w("x", 0)), List.of(w("x", 0)), List.of(r("x"))))},
      {"rmw-like", straight(xy, th(List.of(r("x"), w("x", 1)), List.of(r("x"), w("x", 2)), List.of(r("x"))))},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      for (boolean[] opt : new boolean[][] {{false, false, false}, {true, true, true}}) {
        String f = compare((String) c[0] + " " + java.util.Arrays.toString(opt), (Program) c[1], opt[0], opt[1],
            opt[2]);
        if (f != null) {
          failures.add(f);
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /** Locks as compare-and-swap that stop the thread, the paper's algorithm without the treatments. */
  @Test
  public void locksThatGiveUp() {
    SortedMap<String, Object> xy = init("x", 0, "y", 0);
    Object[][] cases = {
      {"two lockers", straight(xy, th(List.of(Op.lock("l"), w("x", 1), Op.unlock("l")),
          List.of(Op.lock("l"), w("x", 2), Op.unlock("l"))))},
      {"lock and plain", straight(xy, th(List.of(Op.lock("l"), w("x", 1), Op.unlock("l")),
          List.of(r("x"), Op.lock("l"), r("x"), Op.unlock("l"))))},
      {"three lockers", straight(xy, th(List.of(Op.lock("l"), Op.unlock("l")), List.of(Op.lock("l"),
          Op.unlock("l")), List.of(Op.lock("l"), Op.unlock("l"))))},
      {"two locks", straight(xy, th(List.of(Op.lock("l"), Op.lock("m"), w("x", 1), Op.unlock("m"),
          Op.unlock("l")), List.of(Op.lock("m"), w("x", 2), Op.unlock("m")), List.of(Op.lock("l"), r("x"),
          Op.unlock("l"))))},
      {"relock", straight(xy, th(List.of(Op.lock("l"), Op.unlock("l"), Op.lock("l"), Op.unlock("l")),
          List.of(Op.lock("l"), Op.unlock("l"))))},
      {"held forever", straight(xy, th(List.of(Op.lock("l"), w("x", 1)), List.of(Op.lock("l"), w("x", 2)),
          List.of(r("x"))))},
      {"release without acquisition", straight(xy, th(List.of(Op.unlock("l")), List.of(Op.lock("l"))))},
      {"release without acquisition, two lockers", straight(xy, th(List.of(Op.unlock("l")),
          List.of(Op.lock("l"), w("x", 1)), List.of(Op.lock("l"), w("x", 2))))},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      String f = compare((String) c[0], (Program) c[1], false, false, false);
      if (f != null) {
        failures.add(f);
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * Random straight-line and value-dependent programs of 2 or 3 threads over 2 locations and 1 or 2 locks, of
   * 1 to 4 operations each, without the treatments. {@code -Dtester.bruteSystems=N} (default 400).
   */
  @Test
  public void randomPrograms() {
    int n = Integer.getInteger("tester.bruteSystems", 400);
    descriptions.clear();
    List<String> failures = new ArrayList<>();
    long graphs = 0;
    int skipped = 0;
    for (int i = 0; i < n && failures.size() < 10; i++) {
      Random rnd = new Random(5000L + i);
      Program p = randomProgram(rnd, rnd.nextBoolean());
      Set<String> all;
      try {
        all = bruteForce(p, 300_000);
      } catch (IllegalStateException e) {
        skipped++;
        continue;
      }
      String f = compare("seed " + (5000L + i), p, all, false, false, false);
      if (f != null) {
        failures.add(f + "\n  program: " + describe(p));
      }
      graphs += all.size();
    }
    System.out.println("bruteForce randomPrograms: programs=" + n + " skipped=" + skipped + " graphs=" + graphs);
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * A random program. With {@code locks}, each thread may take a lock around part of its operations (and may
   * not release it). A thread's write values may depend on what it read (value-dependent programs).
   */
  static Program randomProgram(Random rnd, boolean locks) {
    int threads = 2 + rnd.nextInt(2);
    String[] locs = {"x", "y"};
    String[] lks = {"l", "m"};
    List<List<int[]>> code = new ArrayList<>();
    for (int t = 0; t < threads; t++) {
      List<int[]> ops = new ArrayList<>();
      int len = 1 + rnd.nextInt(4);
      List<Integer> held = new ArrayList<>();
      for (int i = 0; i < len; i++) {
        int k = rnd.nextInt(locks ? 5 : 2);
        int loc = rnd.nextInt(2);
        if (k == 0) {
          ops.add(new int[] {0, loc, 0});
        } else if (k == 1) {
          ops.add(new int[] {1, loc, 1 + rnd.nextInt(2)});
        } else if (k == 2 || k == 3) {
          int lk = rnd.nextInt(2);
          if (held.contains(lk)) {
            ops.add(new int[] {3, lk, 0});
            held.remove((Integer) lk);
          } else {
            ops.add(new int[] {2, lk, 0});
            held.add(lk);
          }
        } else {
          ops.add(new int[] {4, loc, rnd.nextInt(2)}); // a write of (last value read + c), or c
        }
      }
      if (rnd.nextBoolean()) {
        for (int lk : held) {
          ops.add(new int[] {3, lk, 0});
        }
      }
      code.add(ops);
    }
    SortedMap<String, Object> init = init("x", 0, "y", 0);
    Program p = program(init, threads, (t, done, reads) -> {
      if (done >= code.get(t).size()) {
        return null;
      }
      int[] o = code.get(t).get(done);
      switch (o[0]) {
        case 0:
          return Op.read(locs[o[1]]);
        case 1:
          return Op.write(locs[o[1]], o[2]);
        case 2:
          return Op.lock(lks[o[1]]);
        case 3:
          return Op.unlock(lks[o[1]]);
        default:
          int base = reads.isEmpty() ? 0 : (Integer) reads.get(reads.size() - 1);
          return Op.write(locs[o[1]], (base + o[2]) % 3);
      }
    });
    descriptions.put(p, code);
    return p;
  }

  /**
   * The code of every program made by {@link #randomProgram}, by identity, for {@link #describe}: per thread a
   * list of operations {@code {kind, location or lock, constant}}. Emptied at the start of every test that makes
   * random programs.
   */
  private static final Map<Program, List<List<int[]>>> descriptions = new java.util.IdentityHashMap<>();

  /**
   * A readable form of a program made by {@link #randomProgram}, for failure messages: per thread the operations
   * {@code R}, {@code W}, {@code LOCK}, {@code UNLOCK} and {@code Wdep} (a write of the last value read plus a
   * constant, modulo 3) with their locations and constants.
   */
  static String describe(Program p) {
    List<List<int[]>> code = descriptions.get(p);
    StringBuilder sb = new StringBuilder();
    String[] names = {"R", "W", "LOCK", "UNLOCK", "Wdep"};
    for (List<int[]> th : code) {
      sb.append("[");
      for (int[] o : th) {
        sb.append(names[o[0]]).append(o[0] >= 2 && o[0] <= 3 ? (o[1] == 0 ? "l" : "m") : (o[1] == 0 ? "x" : "y"))
            .append(o[0] == 1 || o[0] == 4 ? "," + o[2] : "").append(' ');
      }
      sb.append("] ");
    }
    return sb.toString();
  }

  /**
   * With the three treatments, locks wait: a thread whose lock is held does not run until it is released, and
   * a thread that waits for ever ends with an acquisition that reads the newest write of the lock. Random
   * programs with locks, against the brute force with waiting locks. {@code -Dtester.bruteSystems=N}.
   */
  @Test
  public void randomProgramsWithWaitingLocks() {
    int n = Integer.getInteger("tester.bruteSystems", 400);
    descriptions.clear();
    List<String> failures = new ArrayList<>();
    long graphs = 0;
    int skipped = 0;
    try {
      for (int i = 0; i < n && failures.size() < 10; i++) {
        Random rnd = new Random(9000L + i);
        Program p = randomProgram(rnd, true);
        Set<String> all;
        wait = true;
        try {
          all = bruteForce(p, 300_000);
        } catch (IllegalStateException e) {
          skipped++;
          continue;
        }
        String f = compare("seed " + (9000L + i), p, all, true, true, true);
        if (f != null) {
          failures.add(f + "\n  program: " + describe(p));
        }
        graphs += all.size();
      }
    } finally {
      wait = false;
    }
    System.out.println("bruteForce waiting locks: programs=" + n + " skipped=" + skipped + " graphs=" + graphs);
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * The counts of the profile on a program without threads: its one graph is full at once, and it was the one
   * graph pending.
   */
  @Test
  public void profileOfAProgramWithoutThreads() {
    Program p = straight(init("x", 0), th());
    Trust trust = new Trust(p, true, true, true, 10, g -> { }).profiling();
    assertEquals(1, trust.run().full);
    assertEquals(1, trust.profile().maxPending);
  }

  /**
   * A check of the enumeration itself on two writers of {@code x} and one reader: 6 graphs, derived by hand from
   * the two orders of the writes times the three writes the read can read from (the initial value, 1 or 2).
   */
  @Test
  public void oneProgramSanity() {
    // Two writers and a reader: the reader reads init, 1 or 2; the two writes in two orders.
    Program p = straight(init("x", 0), th(List.of(w("x", 1)), List.of(w("x", 2)), List.of(r("x"))));
    assertEquals(6, bruteForce(p, 1000).size());
  }
}
