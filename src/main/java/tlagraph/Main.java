package tlagraph;

import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import tlagraph.core.Step;
import tlagraph.explore.AppendExplorer;
import tlagraph.explore.FootprintCheck;
import tlagraph.explore.ReferenceExplorer;
import tlagraph.explore.RunGraph;
import tlagraph.tlc.TlcSystem;
import tlagraph.tlc.Unsupported;

/**
 * Command line: explores a TLA+ specification with the append-only exploration and prints what it found.
 *
 * <pre>
 *   java -cp ... tlagraph.Main Spec.tla [Spec.cfg] [--bound N] [--reference] [--runs] [--steps]
 *       [--footprints N] [--cells fine [--witnesses] [--filters]] [--filters-report]
 * </pre>
 *
 * <p>{@code --witnesses} and {@code --filters} refine cells finer than variables and are refused, with exit
 * status 64, without {@code --cells fine}.
 *
 * <p>The result is printed as lines {@code key=value} after a line {@code tlagraph:}. Because TLC keeps global
 * tables, one process handles one specification.
 *
 * <p>Exit status, with TLC's numbers where TLC has one: 0 nothing found; 12 an invariant is violated; 11 a
 * deadlock (unless the configuration says {@code CHECK_DEADLOCK FALSE}); 10 a false assumption; 2 a run longer
 * than the bound and nothing found before it; 3 the specification uses something that is refused; 30 a check
 * that was asked for failed ({@code --reference} disagrees, or {@code --footprints} found a violation): then no
 * other number printed is to be trusted; also 30, when nothing else was found, if {@code --footprints N} could
 * not run because the specification has more than N reachable states ({@code footprint.notRun} is printed, and
 * the other numbers stand); 1 any other error; 64 bad arguments.
 *
 * <p>What the numbers are: {@code states} is the number of distinct states at the ends of the consistent graphs
 * visited (kept in memory, unlike the exploration itself, which keeps one run); {@code deadlocks} is the number
 * of complete graphs whose last state has no successor at all, not a number of states; at most ten violations
 * of invariants and twenty of footprints are printed, and {@code invariantViolations} counts those printed.
 */
public final class Main {
  /** Not instantiated: the class has static members only. */
  private Main() {}

  /** Cells finer than variables (points of functions, elements of sets); set by {@code --cells fine}. */
  static boolean fineCells;
  /**
   * With finer cells: an existential over a set variable that is evaluated as a predicate reads the set
   * through its filter; {@code --filters}.
   */
  static boolean filters;
  /** Print the filters found in the text of the specification; {@code --filters-report}. */
  static boolean filtersReport;
  /** With finer cells: an existential over a set variable reads its witness only; {@code --witnesses}. */
  static boolean witnesses;

  /**
   * Explores a specification and returns the result lines, in print order, as a map from key to value; the key
   * {@code status} holds the exit status. With finer cells, a variable that stops having the shape its cells
   * were built for is taken whole and the exploration starts again, until no variable changes shape.
   *
   * @param spec the {@code .tla} file
   * @param cfg the TLC configuration file
   * @param bound the greatest admitted length of a run
   * @param reference also run the reference enumeration and compare its graphs and states with the exploration
   * @param printRuns print every complete run, as a line {@code run:} with its token names
   * @param printSteps print the steps at every initial state before exploring
   * @param footprintStates if positive, run the footprint check on at most this many reachable states
   * @param out where the optional lines are printed
   * @throws AppendExplorer.BoundExceeded if a run is longer than {@code bound} and nothing was found before
   * @throws Unsupported if the specification uses something that is refused
   */
  static Map<String, String> explore(File spec, File cfg, int bound, boolean reference, boolean printRuns,
      boolean printSteps, int footprintStates, PrintStream out) {
    TlcSystem sys = new TlcSystem(spec, cfg);
    if (filtersReport) {
      for (String line : sys.filterReport()) {
        out.println("filter: " + line);
      }
    }
    if (!fineCells) {
      return explore(sys, bound, reference, printRuns, printSteps, footprintStates, out);
    }
    // A variable that stops being a function with its first domain, or a set, is taken whole, and the
    // exploration starts again.
    java.util.Set<String> whole = new java.util.TreeSet<>();
    sys.witnesses(witnesses);
    sys.filters(filters);
    while (true) {
      sys.fineCells(whole);
      try {
        Map<String, String> r = explore(sys, bound, reference, printRuns, printSteps, footprintStates, out);
        r.put("cells", "finer than variables" + (whole.isEmpty() ? "" : "; taken whole: " + whole));
        r.put("filters", filters ? "on" : "off");
        r.put("tokens", witnesses ? "action instance, witnesses of existentials over set variables, values "
            + "written" : "action instance, values written");
        return r;
      } catch (TlcSystem.ShapeChanged e) {
        if (!whole.add(e.variable)) {
          throw e;
        }
      }
    }
  }

  /**
   * Explores the system {@code sys} with the cells it is configured with, and collects the counts, the invariant
   * violations, the deadlocks and the results of the requested checks into result lines. If the bound is exceeded after
   * an invariant violation or a counted deadlock was found, the counts are those of the partial exploration and
   * {@code boundExceeded} is true; otherwise the exception propagates. The parameters are those of
   * {@link #explore(File, File, int, boolean, boolean, boolean, int, PrintStream)}.
   */
  private static Map<String, String> explore(TlcSystem sys, int bound, boolean reference, boolean printRuns,
      boolean printSteps, int footprintStates, PrintStream out) {
    if (printSteps) {
      for (TlcSystem.State s0 : sys.initialStates()) {
        out.println("state: " + s0);
        for (Step<TlcSystem.State> a : sys.steps(s0)) {
          out.println("step: " + a.token().name() + " | R" + a.reads() + " | W" + a.writes());
        }
      }
    }
    Set<SortedMap<String, Object>> states = new HashSet<>();
    Set<RunGraph> nodeGraphs = new HashSet<>();
    Set<RunGraph> completeGraphs = new HashSet<>();
    List<String> violations = new ArrayList<>();
    long[] deadlocks = new long[1];
    long start = System.nanoTime();
    boolean boundExceeded = false;
    AppendExplorer<TlcSystem.State> explorer =
        new AppendExplorer<>(sys, bound, new AppendExplorer.Visitor<TlcSystem.State>() {
      /**
       * Adds the last state of the run to the states found and, the first time it is found, records the
       * invariants it violates (at most ten violations in all); with {@code reference}, keeps the graph.
       */
      @Override
      public void onNode(TlcSystem.State s0, List<Step<TlcSystem.State>> run, TlcSystem.State s) {
        if (states.add(sys.cells(s))) {
          for (String inv : sys.violatedInvariants(s)) {
            if (violations.size() < 10) {
              violations.add(inv + " at [" + s + "] after " + names(run));
            }
          }
        }
        if (reference) {
          nodeGraphs.add(RunGraph.of(sys.cells(s0), run));
        }
      }

      /**
       * Counts the run as a deadlock if its last state has no successor at all; with {@code reference},
       * keeps the graph; with {@code printRuns}, prints the run.
       */
      @Override
      public void onComplete(TlcSystem.State s0, List<Step<TlcSystem.State>> run, TlcSystem.State s) {
        if (sys.isDeadlock(s)) {
          deadlocks[0]++;
        }
        if (reference) {
          completeGraphs.add(RunGraph.of(sys.cells(s0), run));
        }
        if (printRuns) {
          out.println("run: " + names(run));
        }
      }
    });
    AppendExplorer.Stats st;
    try {
      st = explorer.run();
    } catch (AppendExplorer.BoundExceeded e) {
      if (violations.isEmpty() && !(deadlocks[0] > 0 && sys.checkDeadlock())) {
        throw e;
      }
      // A violation or a deadlock was found before the bound was reached: it stands; the counts are of a
      // partial exploration.
      boundExceeded = true;
      st = explorer.stats();
    }
    long millis = (System.nanoTime() - start) / 1_000_000;

    Map<String, String> r = new LinkedHashMap<>();
    r.put("actions", String.valueOf(sys.actionCount()));
    r.put("boundExceeded", String.valueOf(boundExceeded));
    r.put("states", String.valueOf(states.size()));
    r.put("consistentGraphs", String.valueOf(st.nodes));
    r.put("completeGraphs", String.valueOf(st.complete));
    r.put("deadlocks", String.valueOf(deadlocks[0]));
    r.put("appendsTried", String.valueOf(st.tried));
    r.put("appendsRejected", String.valueOf(st.rejected));
    r.put("deadEnds", String.valueOf(st.deadEnds));
    r.put("maxLength", String.valueOf(st.maxLength));
    r.put("invariantViolations", String.valueOf(violations.size()));
    for (int i = 0; i < violations.size(); i++) {
      r.put("violation." + i, violations.get(i));
    }
    boolean checkFailed = false;
    boolean checkNotRun = false;
    if (reference && !boundExceeded) {
      ReferenceExplorer<TlcSystem.State> ref = new ReferenceExplorer<>(sys, bound).run();
      r.put("reference.states", String.valueOf(ref.states.size()));
      r.put("reference.maximalRuns", String.valueOf(ref.maximalRuns));
      r.put("reference.consistentGraphs", String.valueOf(ref.consistent.size()));
      r.put("reference.completeGraphs", String.valueOf(ref.complete.size()));
      boolean same = ref.consistent.equals(nodeGraphs) && ref.complete.equals(completeGraphs)
          && ref.states.equals(states) && nodeGraphs.size() == st.nodes && completeGraphs.size() == st.complete;
      r.put("reference.agrees", String.valueOf(same));
      checkFailed |= !same;
    }
    FootprintCheck<TlcSystem.State> fc = null;
    if (footprintStates > 0) {
      try {
        fc = new FootprintCheck<>(sys, footprintStates).run();
      } catch (IllegalStateException e) {
        // More reachable states than the check was allowed: it did not run; what was found stands.
        r.put("footprint.notRun", String.valueOf(e.getMessage()));
        checkNotRun = true;
      }
    }
    if (fc != null) {
      r.put("footprint.states", String.valueOf(fc.states));
      r.put("footprint.pairs", String.valueOf(fc.pairs));
      r.put("footprint.violations", String.valueOf(fc.violations.size()));
      checkFailed |= !fc.violations.isEmpty();
      for (int i = 0; i < fc.violations.size(); i++) {
        r.put("footprint.violation." + i, fc.violations.get(i));
      }
    }
    r.put("evaluations", String.valueOf(sys.evaluations()));
    r.put("millis", String.valueOf(millis));
    int status = checkFailed ? 30 : !violations.isEmpty() ? 12 : (deadlocks[0] > 0 && sys.checkDeadlock()) ? 11
        : checkNotRun ? 30 : 0;
    r.put("status", String.valueOf(status));
    return r;
  }

  /** The token names of the steps of a run, separated by {@code " ; "}. */
  private static String names(List<Step<TlcSystem.State>> run) {
    StringBuilder sb = new StringBuilder();
    for (Step<TlcSystem.State> a : run) {
      if (sb.length() > 0) {
        sb.append(" ; ");
      }
      sb.append(a.token().name());
    }
    return sb.toString();
  }

  /** Runs the command line described in the class comment and exits with the status described there. */
  public static void main(String[] args) {
    File spec = null;
    File cfg = null;
    int bound = 1000;
    boolean reference = false;
    boolean runs = false;
    boolean steps = false;
    int footprints = 0;
    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--bound":
          bound = number(args, ++i);
          break;
        case "--reference":
          reference = true;
          break;
        case "--runs":
          runs = true;
          break;
        case "--filters":
          filters = true;
          break;
        case "--filters-report":
          filtersReport = true;
          break;
        case "--steps":
          steps = true;
          break;
        case "--witnesses":
          witnesses = true;
          break;
        case "--cells":
          i++;
          if (i < args.length && args[i].equals("fine")) {
            fineCells = true;
          } else if (i >= args.length || !args[i].equals("variables")) {
            usage();
          }
          break;
        case "--footprints":
          footprints = number(args, ++i);
          break;
        default:
          if (args[i].startsWith("--")) {
            usage();
          }
          if (spec == null) {
            spec = new File(args[i]);
          } else if (cfg == null) {
            cfg = new File(args[i]);
          } else {
            usage();
          }
      }
    }
    if (spec == null) {
      usage();
    }
    if ((witnesses || filters) && !fineCells) {
      System.err.println("--witnesses and --filters need --cells fine");
      System.exit(64);
    }
    if (cfg == null) {
      String n = spec.getName();
      cfg = new File(spec.getAbsoluteFile().getParentFile(),
          (n.endsWith(".tla") ? n.substring(0, n.length() - 4) : n) + ".cfg");
    }
    PrintStream out = System.out;
    try {
      Map<String, String> r = explore(spec, cfg, bound, reference, runs, steps, footprints, out);
      out.println("tlagraph:");
      for (Map.Entry<String, String> e : r.entrySet()) {
        out.println(e.getKey() + "=" + e.getValue());
      }
      out.flush();
      System.exit(Integer.parseInt(r.get("status")));
    } catch (AppendExplorer.BoundExceeded e) {
      fail(out, e, 2);
    } catch (Unsupported e) {
      fail(out, e, 3);
    } catch (IllegalStateException e) {
      fail(out, e, String.valueOf(e.getMessage()).startsWith("an assumption") ? 10 : 1);
    } catch (RuntimeException e) {
      fail(out, e, 1);
    } catch (Error e) {
      // Out of memory, or a stack overflow inside TLC's evaluator: reported like any other failure.
      fail(out, new RuntimeException(e.toString()), 1);
    }
  }

  /**
   * Prints the result of a failed exploration (the message, the class of the exception and the status) after a line
   * {@code tlagraph:}, and exits with {@code status}.
   */
  private static void fail(PrintStream out, RuntimeException e, int status) {
    out.println("tlagraph:");
    out.println("error=" + String.valueOf(e.getMessage()).replace('\n', ' '));
    out.println("errorClass=" + e.getClass().getName());
    out.println("status=" + status);
    out.flush();
    System.exit(status);
  }

  /** The non-negative number at position {@code i} of the arguments. */
  private static int number(String[] args, int i) {
    try {
      int n = Integer.parseInt(args[i]);
      if (n >= 0) {
        return n;
      }
    } catch (RuntimeException e) {
      // not a number, or no argument
    }
    usage();
    return 0;
  }

  /** Prints the usage line to standard error and exits with status 64. */
  private static void usage() {
    System.err.println("usage: tlagraph.Main Spec.tla [Spec.cfg] [--bound N] [--reference] [--runs] [--steps]"
        + " [--footprints N] [--cells fine [--witnesses] [--filters]] [--filters-report]");
    System.exit(64);
  }
}
