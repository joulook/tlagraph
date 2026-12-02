package tlagraph.tester;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.RuleSections;
import tlagraph.rules.IntState;

/**
 * One random system through the lock engine, against an independent count (one model per process: JMC keeps a
 * global runtime).
 *
 * <pre>
 *   LockAttackMain (table|tree) SEED [global|per-cell] REPORTDIR
 *   LockAttackMain tla SPEC [global|per-cell] REPORTDIR
 * </pre>
 *
 * <p>The expected numbers come from a section-level simulation of the program of locked sections, written here
 * without the engine's classes: one thread per token that has a step at some reachable state; its lock set is
 * the union of the footprints of the token at the reachable states (all cells with {@code global}); a section
 * of a thread takes its locks, and either makes the step of its token at the current state or stops the thread.
 * Sections whose lock sets overlap are ordered by their locks (taken in one fixed order, so no deadlock and every
 * execution is equivalent to a sequence of whole sections). An execution graph of the program is determined by,
 * for every lock, the sequence of the sections that took it; the expected number of executions is the number of
 * distinct such tuples over all sequences of sections. The projections are the runs of successful sections.
 *
 * <p>The process prints the system, then a line {@code result:} followed by {@code key=value} lines: the numbers
 * of threads, executions and projections reported by the engine and expected here, whether the projections are the
 * same, whether the engine reported an error or reached its limit, and, against the brute-force {@link Oracle},
 * the number of projections that are not graphs of runs and of complete graphs the engine missed. Systems with
 * several initial states only report whether the engine refused them; systems with fewer than two or more than
 * four threads, or with runs longer than four steps, print {@code skip=...}. With {@code tla} in place of the
 * kind, the second argument is a specification, explored with the configuration next to it.
 */
public final class LockAttackMain {
  /** Not instantiable: the class only has a {@code main} method and static helpers. */
  private LockAttackMain() {}

  /** The random system of the given kind ({@code tree} or {@code table}) made from the given seed. */
  static TokenSystem<IntState> system(String kind, long seed) {
    return kind.equals("tree") ? TreeSystem.random(new Random(seed)) : TableSystem.random(new Random(seed));
  }

  /** The tokens that fire somewhere, their lock sets, and the reachable states. */
  static final class Shape {
    /** The tokens that have a step at some reachable state, ordered by rank and then name; one thread each. */
    final List<Token> tokens = new ArrayList<>();
    /** The lock set of each thread, in the order of {@link #tokens}. */
    final List<TreeSet<String>> lockSets = new ArrayList<>();
    /** The number of reachable states. */
    int states;
  }

  /**
   * Explores the reachable states from the first initial state and builds the threads and their lock sets.
   *
   * @param global true to give every thread every cell as its lock set
   */
  static <S> Shape shape(TokenSystem<S> sys, boolean global) {
    Shape sh = new Shape();
    S s0 = sys.initialStates().get(0);
    Map<S, List<Step<S>>> at = new LinkedHashMap<>();
    ArrayDeque<S> q = new ArrayDeque<>();
    at.put(s0, null);
    q.add(s0);
    TreeMap<String, TreeSet<String>> ls = new TreeMap<>();
    Map<String, Token> tok = new HashMap<>();
    while (!q.isEmpty()) {
      S s = q.poll();
      List<Step<S>> st = sys.steps(s);
      at.put(s, st);
      for (Step<S> a : st) {
        String key = String.format("%011d:%s", (long) a.token().rank() + Integer.MAX_VALUE, a.token().name());
        tok.put(key, a.token());
        TreeSet<String> l = ls.computeIfAbsent(key, k -> new TreeSet<>());
        l.addAll(a.reads().keySet());
        l.addAll(a.writes().keySet());
        if (!at.containsKey(a.next())) {
          at.put(a.next(), null);
          q.add(a.next());
        }
      }
    }
    sh.states = at.size();
    for (Map.Entry<String, TreeSet<String>> e : ls.entrySet()) {
      sh.tokens.add(tok.get(e.getKey()));
      sh.lockSets.add(global ? new TreeSet<>(sys.cells(s0).keySet()) : e.getValue());
    }
    return sh;
  }

  /** The expected executions and projections. */
  static final class Expect {
    /** The distinct executions: for each cell, the threads whose sections took its lock, in order. */
    final Set<List<List<Integer>>> executions = new HashSet<>();
    /** The distinct graphs of the runs made by the successful sections of an execution. */
    final Set<RunGraph> projections = new HashSet<>();
    /** The number of sequences of whole sections simulated, counting equal executions again. */
    long sequences;
  }

  /** Simulates every sequence of whole sections of the threads of {@code sh} and collects the expectations. */
  static <S> Expect expect(TokenSystem<S> sys, Shape sh) {
    Expect ex = new Expect();
    List<String> cells = new ArrayList<>(sys.cells(sys.initialStates().get(0)).keySet());
    Map<String, Integer> cellIdx = new HashMap<>();
    for (int i = 0; i < cells.size(); i++) {
      cellIdx.put(cells.get(i), i);
    }
    List<List<Integer>> logs = new ArrayList<>();
    for (int i = 0; i < cells.size(); i++) {
      logs.add(new ArrayList<>());
    }
    simulate(sys, sh, cellIdx, sys.initialStates().get(0), new boolean[sh.tokens.size()], logs, new ArrayList<>(),
        ex);
    return ex;
  }

  /**
   * Extends a sequence of sections by one section of each thread that has not stopped, recursively. The section
   * records its thread in the log of every cell of its lock set, then makes the step of its token or, if the
   * token has no step, stops the thread. When every thread has stopped, the logs and the run are recorded.
   *
   * @param cellIdx the index of each cell in {@code logs}
   * @param s the current state
   * @param stopped for each thread, whether it has stopped
   * @param logs for each cell, the threads that took its lock so far
   * @param run the steps made so far
   * @param ex where the results are collected
   */
  private static <S> void simulate(TokenSystem<S> sys, Shape sh, Map<String, Integer> cellIdx, S s,
      boolean[] stopped, List<List<Integer>> logs, List<Step<S>> run, Expect ex) {
    boolean any = false;
    for (int t = 0; t < stopped.length; t++) {
      if (stopped[t]) {
        continue;
      }
      any = true;
      for (String c : sh.lockSets.get(t)) {
        logs.get(cellIdx.get(c)).add(t);
      }
      Step<S> mine = null;
      for (Step<S> a : sys.steps(s)) {
        if (a.token().equals(sh.tokens.get(t))) {
          mine = a;
        }
      }
      if (mine == null) {
        stopped[t] = true;
        simulate(sys, sh, cellIdx, s, stopped, logs, run, ex);
        stopped[t] = false;
      } else {
        run.add(mine);
        simulate(sys, sh, cellIdx, mine.next(), stopped, logs, run, ex);
        run.remove(run.size() - 1);
      }
      for (String c : sh.lockSets.get(t)) {
        List<Integer> l = logs.get(cellIdx.get(c));
        l.remove(l.size() - 1);
      }
    }
    if (!any) {
      ex.sequences++;
      List<List<Integer>> copy = new ArrayList<>();
      for (List<Integer> l : logs) {
        copy.add(new ArrayList<>(l));
      }
      ex.executions.add(copy);
      ex.projections.add(RunGraph.of(sys.cells(sys.initialStates().get(0)), run));
    }
  }

  /**
   * Checks one system; the arguments are {@code (table|tree) SEED [global|per-cell] REPORTDIR} or
   * {@code tla SPEC [global|per-cell] REPORTDIR}, with one lock per cell if neither word is given. Ends the
   * process with {@link System#exit} so that the engine's runtime does not keep it alive. A wrong number of
   * arguments or another word in the place of the lock mode prints the usage and ends with status 64.
   */
  public static void main(String[] args) throws Exception {
    if (args.length < 3 || args.length > 4
        || args.length == 4 && !args[2].equals("global") && !args[2].equals("per-cell")) {
      System.err.println("usage: LockAttackMain (table|tree) SEED [global|per-cell] REPORTDIR"
          + " | tla SPEC [global|per-cell] REPORTDIR");
      System.exit(64);
    }
    String kind = args[0];
    long seed = kind.equals("tla") ? 0 : Long.parseLong(args[1]);
    boolean global = args.length > 3 && args[2].equals("global");
    String report = args[args.length - 1];
    if (kind.equals("tla")) {
      check(new tlagraph.tlc.TlcSystem(new java.io.File(args[1]), new java.io.File(args[1].replace(".tla", ".cfg"))),
          global, report);
      return;
    }
    check(system(kind, seed), global, report);
  }

  /**
   * Runs the lock engine on {@code sys}, compares it with the simulation and the oracle, prints the result block
   * and exits the process.
   *
   * @param global true to give every section every cell as its lock set
   * @param report the directory where the engine writes its report
   */
  static <S> void check(TokenSystem<S> sys, boolean global, String report) throws Exception {
    System.out.println("system:\n" + sys);
    if (sys.initialStates().size() != 1) {
      try {
        new RuleSections<>(sys, global, 100000);
        System.out.println("result:\nmultipleInitRefused=false");
      } catch (IllegalArgumentException e) {
        System.out.println("result:\nmultipleInitRefused=true");
      }
      System.out.flush();
      System.exit(0);
    }
    Shape sh = shape(sys, global);
    try {
      new Oracle<>(sys, 4, 100000).run();
    } catch (Oracle.TooBig e) {
      System.out.println("result:\nskip=long");
      System.exit(0);
    }
    if (sh.tokens.size() < 2 || sh.tokens.size() > 4) {
      System.out.println("result:\nskip=tokens");
      System.exit(0);
    }
    Expect ex = expect(sys, sh);
    RuleSections<S> sections = new RuleSections<>(sys, global, 100000);
    LockEngine.Result res = LockEngine.explore(sections, 200000, report);
    Map<String, String> r = new LinkedHashMap<>();
    r.put("threads", String.valueOf(sections.threads()));
    r.put("expectedThreads", String.valueOf(sh.tokens.size()));
    r.put("executions", String.valueOf(res.executions));
    r.put("expectedExecutions", String.valueOf(ex.executions.size()));
    r.put("sequences", String.valueOf(ex.sequences));
    r.put("projections", String.valueOf(res.projections.size()));
    r.put("expectedProjections", String.valueOf(ex.projections.size()));
    r.put("sameProjections", String.valueOf(res.projections.keySet().equals(ex.projections)));
    r.put("jmcError", String.valueOf(res.error));
    r.put("limitReached", String.valueOf(res.limitReached));
    // Soundness against the brute-force oracle: every projection is the graph of a run.
    Oracle<S> o = new Oracle<>(sys, 50, 2_000_000).run();
    Set<RunGraph> runGraphs = new HashSet<>();
    Set<RunGraph> completeGraphs = new HashSet<>();
    for (int i = 0; i < o.words.size(); i++) {
      RunGraph g = RunGraph.of(sys.cells(sys.initialStates().get(0)), o.stepsOf.get(i));
      runGraphs.add(g);
      if (o.maximal.get(i)) {
        completeGraphs.add(g);
      }
    }
    int outside = 0;
    for (RunGraph g : res.projections.keySet()) {
      if (!runGraphs.contains(g)) {
        outside++;
      }
    }
    int missing = 0;
    for (RunGraph g : completeGraphs) {
      if (!res.projections.containsKey(g)) {
        missing++;
      }
    }
    r.put("projectionsNotRuns", String.valueOf(outside));
    r.put("completeGraphsMissing", String.valueOf(missing));
    r.put("completeGraphs", String.valueOf(completeGraphs.size()));
    System.out.println("result:");
    for (Map.Entry<String, String> e : r.entrySet()) {
      System.out.println(e.getKey() + "=" + e.getValue());
    }
    System.out.flush();
    System.exit(0);
  }
}
