package tlagraph.tester;

import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import tlagraph.core.ExpandedSystem;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.RuleSections;
import tlagraph.lock.SerialSchedules;
import tlagraph.lock.Signature;
import tlagraph.tlc.TlcSystem;
import tlagraph.trust.TrustEngine;

/**
 * The lock engine of {@code tlagraph.trust} on a specification with cells finer than variables (through
 * {@link ExpandedSystem}), against {@link SectionOracle} (an interleaving of single acquisitions) and
 * {@link SerialSchedules}: the graphs of the program reported are exactly the oracle's, each once; every
 * projection is the graph of a run of the expanded system ({@link Oracle}, all runs); with release before block,
 * every complete graph is a projection.
 *
 * <pre>
 *   FineLockMain Spec.tla Spec.cfg BOUND (release|hold) (per-cell|global)
 * </pre>
 * Prints {@code key=value} lines after a line {@code fine-lock:}.
 */
public final class FineLockMain {
  /** Not instantiable: the class only has a {@code main} method. */
  private FineLockMain() {}

  /**
   * Checks one specification. Variables whose shape changes are taken whole, and the expansion is built again.
   * A specification with more than one initial state prints {@code skip=...}. Ends the process with
   * {@link System#exit}.
   */
  public static void main(String[] args) {
    File spec = new File(args[0]);
    File cfg = new File(args[1]);
    int bound = Integer.parseInt(args[2]);
    boolean hold = args[3].equals("hold");
    boolean global = args[4].equals("global");
    TlcSystem sys = new TlcSystem(spec, cfg);
    Set<String> whole = new TreeSet<>();
    ExpandedSystem<TlcSystem.State> fine;
    while (true) {
      sys.fineCells(whole);
      try {
        fine = new ExpandedSystem<>(sys, 100_000);
        break;
      } catch (TlcSystem.ShapeChanged e) {
        if (!whole.add(e.variable)) {
          throw e;
        }
      }
    }
    System.out.println("fine-lock:");
    if (fine.initialStates().size() != 1) {
      System.out.println("skip=initial states " + fine.initialStates().size());
      System.exit(0);
    }
    RuleSections<TlcSystem.State> model = new RuleSections<>(fine, global, 100_000);
    SectionOracle so;
    try {
      so = new SectionOracle(model, hold, 3_000_000).run();
    } catch (IllegalStateException e) {
      System.out.println("skip=" + e.getMessage());
      System.exit(0);
      return;
    }
    TrustEngine.Extra extra = new TrustEngine.Extra();
    LockEngine.Result r = TrustEngine.explore(model, hold, true, true, true, 2_000_000, extra);
    Set<Signature> serial = SerialSchedules.of(model, 20_000_000, hold);
    int multiple = 0;
    for (Map.Entry<Signature, Integer> e : r.programGraphs.entrySet()) {
      if (e.getValue() != 1) {
        multiple++;
      }
    }
    Set<Signature> lost = new HashSet<>(so.graphs);
    lost.removeAll(r.programGraphs.keySet());
    Set<Signature> extraG = new HashSet<>(r.programGraphs.keySet());
    extraG.removeAll(so.graphs);
    Oracle<TlcSystem.State> o;
    String runCheck;
    try {
      o = new Oracle<>(fine, bound, 400_000);
      o.stepIndependence = true;
      o.run();
      Set<RunGraph> runs = new HashSet<>();
      Set<RunGraph> complete = new HashSet<>();
      for (int i = 0; i < o.words.size(); i++) {
        RunGraph g = RunGraph.of(fine.cells(fine.initialStates().get(0)), o.stepsOf.get(i));
        runs.add(g);
        if (o.maximal.get(i)) {
          complete.add(g);
        }
      }
      int outside = 0;
      for (RunGraph g : r.projections.keySet()) {
        if (!runs.contains(g)) {
          outside++;
        }
      }
      int missing = 0;
      for (RunGraph g : complete) {
        if (!r.projections.containsKey(g)) {
          missing++;
        }
      }
      runCheck = "projectionsNotRuns=" + outside + "\ncompleteMissing=" + (hold ? "n/a" : String.valueOf(missing))
          + "\nswapFailures=" + o.diamondFailures.size();
    } catch (Oracle.TooBig e) {
      runCheck = "runCheck=skipped";
    }
    System.out.println("takenWhole=" + whole);
    System.out.println("threads=" + model.threads());
    System.out.println("limitReached=" + r.limitReached);
    System.out.println("graphs=" + r.programGraphs.size());
    System.out.println("oracleGraphs=" + so.graphs.size());
    System.out.println("serialEqualsOracle=" + serial.equals(so.graphs));
    System.out.println("lost=" + lost.size());
    System.out.println("extra=" + extraG.size());
    System.out.println("reportedMoreThanOnce=" + multiple);
    System.out.println(runCheck);
    System.out.flush();
    System.exit(0);
  }
}
