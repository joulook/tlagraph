package tlagraph.lock;

import java.io.File;
import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.Map;
import tlagraph.core.TokenSystem;
import tlagraph.explore.ReferenceExplorer;
import tlagraph.rules.Suite;
import tlagraph.tlc.TlcSystem;

/**
 * Command line of the lock engine.
 *
 * <pre>
 *   java -cp ... tlagraph.lock.LockMain (--suite NAME | Spec.tla [Spec.cfg]) [--bound N]
 *       [--global] [--lock-sets-from-states] [--fine-cells [--witnesses] [--filters]]
 *       [--native [--hold | --await] [--plain] [--no-postpone] [--no-newest-only] [--no-wait-on-revisit]
 *           [--stats] [--all-places] [--check-places]]
 *       [--max-executions N] [--max-states N] [--max-schedules N] [--report DIR]
 * </pre>
 *
 * <p>By default the program of sections is explored by JMC ({@link LockEngine}); with {@code --native}, by the
 * exploration of {@link tlagraph.trust.TrustEngine}, which also takes the program forms {@code --hold} and
 * {@code --await} and the options of lock acquisition described in {@link tlagraph.trust.Trust}. The two
 * program forms are refused, with exit status 64, without {@code --native}: JMC runs the program in which a
 * section without a step releases its locks, and its executions cannot be compared with the graphs of another
 * program. {@code --bound} is the greatest length of a run of a specification (1000 if it is not given); a model
 * of the suite has its own bound, and {@code --bound} is ignored for it. {@code --stats}, also with
 * {@code --native} only, adds lines {@code profile.*} with detailed counts and times of the exploration (see
 * {@link tlagraph.trust.Trust.Profile}); it changes no result. {@code --all-places} turns off the rule that
 * the write of an acquisition is not placed where it breaks another acquisition, and {@code --check-places}
 * checks that rule on every graph of the run (see {@link tlagraph.trust.Trust#checkingPlacesLeftOut}); both
 * are for tests and measurements, and neither changes a result.
 *
 * <p>{@code --witnesses} and {@code --filters} refine cells finer than variables and are refused, with exit
 * status 64, without {@code --fine-cells}.
 *
 * <p>For a specification, the threads are the action instances and the lock sets come from the text of the
 * actions ({@link TlcSections}); with {@code --lock-sets-from-states}, and always for a model of the suite, the
 * threads are the tokens and the lock sets come from the reachable states ({@link RuleSections}).
 *
 * <p>Prints, after a line {@code tlagraph-lock:}, the numbers of executions and of distinct projections, and two
 * comparisons. With the reference enumeration of the token system: every projection must be a consistent graph
 * ({@code sound}), and every complete graph must be a projection ({@code complete}). With the program of
 * sections itself: no graph of the program is run twice ({@code eachProgramGraphOnce}), and the graphs run are
 * exactly those of the program, enumerated apart from JMC by {@link SerialSchedules} ({@code allProgramGraphs};
 * {@code unknown} when there are more than {@code --max-schedules} serial executions). One process handles one
 * model.
 */
public final class LockMain {
  private LockMain() {}

  /** How the program of sections is explored. */
  private static String engine = "jmc";
  /** Set by {@code --stats}: the exploration of this repository also reports detailed counts and times. */
  private static boolean stats;
  /**
   * Set by {@code --all-places}: the write of an acquisition is placed wherever it comes right after its source,
   * also where that breaks another acquisition (see {@link tlagraph.trust.Trust#leavingOutBrokenPlaces}).
   */
  private static boolean allPlaces;
  /** Set by {@code --check-places}: every place left out is built and checked to be inconsistent. */
  private static boolean checkPlaces;
  /**
   * Set by {@code --hold}: the program is "hold and block" (a thread whose section has no step blocks while it holds
   * its locks) instead of "release before block".
   */
  private static boolean hold;
  /** Cells finer than variables for a specification (points of functions, elements of sets). */
  private static boolean fineCells;
  /** With finer cells: an existential over a set variable reads its witness, which is part of the token. */
  private static boolean witnesses;
  /** With finer cells: an existential evaluated as a predicate reads a set variable through its filter. */
  private static boolean filters;
  /**
   * Set by {@code --await}: the experimental form in which a section without a step leaves no events and its thread
   * waits for a write to its lock set.
   */
  private static boolean await;
  /**
   * For {@code --native}: postpone an acquisition while its lock is held (see {@link tlagraph.trust.Trust}); turned off
   * by {@code --no-postpone} and {@code --plain}.
   */
  private static boolean postpone = true;
  /**
   * For {@code --native}: a failed acquisition reads only the newest write of its lock; turned off by
   * {@code --no-newest-only} and {@code --plain}.
   */
  private static boolean newestOnly = true;
  /**
   * For {@code --native}: an acquisition that a revisit makes fail is removed and its thread waits; turned off by
   * {@code --no-wait-on-revisit} and {@code --plain}.
   */
  private static boolean waitOnRevisit = true;

  /**
   * Explores the program of {@code sections} with the selected engine and compares the result with the reference
   * enumeration of {@code system} and with the enumeration of {@link SerialSchedules}.
   *
   * @param system the token system the sections are made from
   * @param sections the sections of the system
   * @param lockSets where the lock sets come from, as printed
   * @param bound the bound of the reference enumeration
   * @param global whether every lock set is the set of all cells, as printed
   * @param maxExecutions a limit on the number of executions of the engine
   * @param maxSchedules a limit on the number of serial executions enumerated
   * @param report a directory for JMC's report files
   * @return the output lines as keys and values, in the order in which they are printed
   */
  private static <S> Map<String, String> run(TokenSystem<S> system, SectionModel sections, String lockSets,
      int bound, boolean global, int maxExecutions, long maxSchedules, String report) throws Exception {
    ReferenceExplorer<S> ref = new ReferenceExplorer<>(system, bound).run();
    LockEngine.Result res;
    tlagraph.trust.TrustEngine.Extra extra = new tlagraph.trust.TrustEngine.Extra();
    extra.profiling = stats;
    extra.allPlaces = allPlaces;
    extra.checkPlacesLeftOut = checkPlaces;
    if (engine.equals("native")) {
      res = tlagraph.trust.TrustEngine.explore(sections, hold, await, postpone, newestOnly, waitOnRevisit,
          maxExecutions, extra);
    } else {
      res = LockEngine.explore(sections, maxExecutions, report);
    }
    Map<String, String> r = new LinkedHashMap<>();
    r.put("engine", engine + (engine.equals("native")
        ? (await ? ", await (EXPERIMENT: every result is a maximal run, but a graph can be missing or reported twice)"
            : hold ? ", hold and block" : ", release before block")
        + ", postpone=" + postpone + ", newestHeldOnly=" + newestOnly + ", waitOnRevisit=" + waitOnRevisit
        : ", release before block"));
    r.put("threads", String.valueOf(sections.threads()));
    r.put("locks", global ? "global" : "per cell");
    r.put("lockSets", lockSets);
    int lockSetCells = 0;
    for (int i = 0; i < sections.threads(); i++) {
      lockSetCells += sections.lockSet(i).size();
    }
    r.put("lockSetCells", String.valueOf(lockSetCells));
    r.put("executions", String.valueOf(res.executions));
    if (engine.equals("native")) {
      r.put("executionsWithAStoppedThread", String.valueOf(res.blocked));
    } else {
      r.put("jmcReportedBlocked",
          String.valueOf(res.blocked) + (res.limitReached ? " (may omit the last execution)" : ""));
    }
    r.put("limitReached", String.valueOf(res.limitReached));
    r.put("jmcError", String.valueOf(res.error));
    r.put("projections", String.valueOf(res.projections.size()));
    int outside = 0;
    int completeSeen = 0;
    int executionsOfComplete = 0;
    for (Map.Entry<tlagraph.explore.RunGraph, Integer> e : res.projections.entrySet()) {
      if (!ref.consistent.contains(e.getKey())) {
        outside++;
      }
      if (ref.complete.contains(e.getKey())) {
        completeSeen++;
        executionsOfComplete += e.getValue();
      }
    }
    r.put("projectionsNotConsistent", String.valueOf(outside));
    r.put("reference.consistentGraphs", String.valueOf(ref.consistent.size()));
    r.put("reference.completeGraphs", String.valueOf(ref.complete.size()));
    r.put("completeGraphsProjected", String.valueOf(completeSeen));
    r.put("executionsProjectingToComplete", String.valueOf(executionsOfComplete));
    r.put("sound", String.valueOf(outside == 0));
    r.put("complete", String.valueOf(completeSeen == ref.complete.size() && !res.limitReached));
    // The program of sections itself: every execution JMC ran is recorded, no graph of the program is run
    // twice, and the graphs run are exactly those of the program (enumerated apart from JMC).
    r.put("recorded", String.valueOf(res.recorded));
    r.put("programGraphsRun", String.valueOf(res.programGraphs.size()));
    boolean once = res.recorded == res.executions && res.programGraphs.size() == res.executions;
    r.put("eachProgramGraphOnce", String.valueOf(once));
    String all;
    if (engine.equals("native")) {
      r.putAll(tlagraph.trust.TrustEngine.lines(extra));
    }
    try {
      java.util.Set<Signature> expected = await ? SerialSchedules.ofAwait(sections, maxSchedules)
          : SerialSchedules.of(sections, maxSchedules, hold);
      r.put("programGraphsExpected", String.valueOf(expected.size()));
      all = String.valueOf(expected.equals(res.programGraphs.keySet()));
    } catch (IllegalStateException e) {
      r.put("programGraphsExpected", "not computed: " + e.getMessage());
      all = "unknown";
    }
    r.put("allProgramGraphs", all);
    r.put("maxLength", String.valueOf(res.maxLength));
    r.put("states", String.valueOf(ref.states.size()));
    r.put("millis", String.valueOf(res.millis));
    return r;
  }

  /** Runs the command line described in the class comment; exit status 0 if every comparison holds. */
  public static void main(String[] args) throws Exception {
    String suite = null;
    File spec = null;
    File cfg = null;
    int bound = 1000;
    boolean global = false;
    boolean fromStates = false;
    int maxExecutions = 1_000_000;
    int maxStates = 100_000;
    long maxSchedules = 2_000_000;
    String report = "target/jmc-report";
    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--suite":
          suite = args[++i];
          break;
        case "--bound":
          bound = Integer.parseInt(args[++i]);
          break;
        case "--global":
          global = true;
          break;
        case "--lock-sets-from-states":
          fromStates = true;
          break;
        case "--fine-cells":
          fineCells = true;
          break;
        case "--witnesses":
          witnesses = true;
          break;
        case "--filters":
          filters = true;
          break;
        case "--native":
          engine = "native";
          break;
        case "--hold":
          hold = true;
          break;
        case "--stats":
          stats = true;
          break;
        case "--all-places":
          allPlaces = true;
          break;
        case "--check-places":
          checkPlaces = true;
          break;
        case "--await":
          await = true;
          break;
        case "--plain":
          postpone = false;
          newestOnly = false;
          waitOnRevisit = false;
          break;
        case "--no-postpone":
          postpone = false;
          break;
        case "--no-newest-only":
          newestOnly = false;
          break;
        case "--no-wait-on-revisit":
          waitOnRevisit = false;
          break;
        case "--max-executions":
          maxExecutions = Integer.parseInt(args[++i]);
          if (maxExecutions < 1) {
            System.err.println("--max-executions takes a number of at least 1");
            System.exit(64);
          }
          break;
        case "--max-states":
          maxStates = Integer.parseInt(args[++i]);
          break;
        case "--max-schedules":
          maxSchedules = Long.parseLong(args[++i]);
          break;
        case "--report":
          report = args[++i];
          break;
        default:
          if (spec == null) {
            spec = new File(args[i]);
          } else {
            cfg = new File(args[i]);
          }
      }
    }
    if ((witnesses || filters) && !fineCells) {
      System.err.println("--witnesses and --filters need --fine-cells");
      System.exit(64);
    }
    if ((hold || await || stats || allPlaces || checkPlaces) && !engine.equals("native")) {
      System.err.println("--hold, --await, --stats, --all-places and --check-places need --native");
      System.exit(64);
    }
    PrintStream out = System.out;
    Map<String, String> r;
    try {
      r = dispatch(suite, spec, cfg, bound, global, fromStates, maxExecutions, maxStates, maxSchedules, report);
    } catch (tlagraph.tlc.Unsupported e) {
      out.println("tlagraph-lock:");
      out.println("error=" + e.getMessage());
      out.flush();
      System.exit(3);
      return;
    }
    out.println("tlagraph-lock:");
    for (Map.Entry<String, String> e : r.entrySet()) {
      out.println(e.getKey() + "=" + e.getValue());
    }
    out.flush();
    boolean ok = "true".equals(r.get("sound")) && "true".equals(r.get("complete"))
        && "true".equals(r.get("eachProgramGraphOnce")) && !"false".equals(r.get("allProgramGraphs"));
    System.exit(ok ? 0 : 20);
  }

  /**
   * Builds the token system and the sections that the arguments select and runs {@link #run} on them. A model of the
   * suite takes its lock sets from the reachable states and is explored with its own bound, not {@code bound}. A
   * specification takes its configuration from {@code cfg}, or else from the {@code .cfg} file next to it, and its lock
   * sets from the text of its actions, from its reachable states ({@code fromStates}), or over cells finer than
   * variables ({@code --fine-cells}). Exits the process with status 64 if the suite has no such model or if neither a
   * suite model nor a specification is given.
   */
  private static Map<String, String> dispatch(String suite, File spec, File cfg, int bound, boolean global,
      boolean fromStates, int maxExecutions, int maxStates, long maxSchedules, String report) throws Exception {
    Map<String, String> r;
    if (suite != null) {
      Suite.Model model = null;
      for (Suite.Model m : Suite.models()) {
        if (m.name.equals(suite)) {
          model = m;
        }
      }
      if (model == null) {
        System.err.println("no model " + suite + " in the suite");
        System.exit(64);
        return null;
      }
      r = run(model.system, new RuleSections<>(model.system, global, maxStates), "from the reachable states",
          model.bound, global, maxExecutions, maxSchedules, report);
    } else if (spec != null) {
      if (cfg == null) {
        String n = spec.getName();
        cfg = new File(spec.getAbsoluteFile().getParentFile(),
            (n.endsWith(".tla") ? n.substring(0, n.length() - 4) : n) + ".cfg");
      }
      TlcSystem sys = new TlcSystem(spec, cfg);
      if (fineCells) {
        // Cells finer than variables: the cells and the lock sets come from the reachable states. A variable
        // whose shape changes is taken whole, and the visit starts again.
        java.util.Set<String> whole = new java.util.TreeSet<>();
        sys.witnesses(witnesses);
        sys.filters(filters);
        tlagraph.core.ExpandedSystem<TlcSystem.State> fine;
        while (true) {
          sys.fineCells(whole);
          try {
            fine = new tlagraph.core.ExpandedSystem<>(sys, maxStates);
            break;
          } catch (TlcSystem.ShapeChanged e) {
            if (!whole.add(e.variable)) {
              throw e;
            }
          }
        }
        r = run(fine, new RuleSections<>(fine, global, maxStates), "from the reachable states, cells finer than "
            + "variables" + (whole.isEmpty() ? "" : " (taken whole: " + whole + ")"), bound, global, maxExecutions,
            maxSchedules, report);
        r.put("filters", filters ? "on" : "off");
        r.put("tokens", witnesses ? "action instance, witnesses of existentials over set variables, values "
            + "written" : "action instance, values written");
      } else if (fromStates) {
        r = run(sys, new RuleSections<>(sys, global, maxStates), "from the reachable states", bound, global,
            maxExecutions, maxSchedules, report);
      } else {
        r = run(sys, new TlcSections(sys, global), "from the text of the actions", bound, global, maxExecutions,
            maxSchedules, report);
      }
    } else {
      System.err.println("usage: tlagraph.lock.LockMain (--suite NAME | Spec.tla [Spec.cfg]) [--bound N]\n"
          + "    [--global] [--lock-sets-from-states] [--fine-cells [--witnesses] [--filters]]\n"
          + "    [--native [--hold | --await] [--plain] [--no-postpone] [--no-newest-only] [--no-wait-on-revisit]\n"
          + "        [--stats] [--all-places] [--check-places]]\n"
          + "    [--max-executions N] [--max-states N] [--max-schedules N] [--report DIR]");
      System.exit(64);
      return null;
    }
    return r;
  }
}
