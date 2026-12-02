package tlagraph.tester;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import tlagraph.core.Step;
import tlagraph.explore.AppendExplorer;
import tlagraph.tlc.TlcSystem;

/**
 * One specification with cells finer than variables, against an oracle that does not use {@code RunGraph}: every
 * run is enumerated through {@code TlcSystem.steps}; for every two adjacent steps that {@code Step.independentOf}
 * calls independent the swapped word must be a run with the same steps and the same state after the pair; the
 * classes of maximal runs under these swaps must be as many as the complete graphs the exploration reports.
 *
 * <pre>
 *   FineC2Main Spec.tla Spec.cfg BOUND [whole|fine] [variables taken whole, comma-separated] [witnesses]
 * </pre>
 * Prints {@code key=value} lines after a line {@code fine-c2:}: the numbers of runs, states, failed swaps, swaps
 * that end in different states, classes of runs and of maximal runs, the graphs the exploration reports, and the
 * results of {@link Oracle#checkRunGraph} and {@link Oracle#checkAppend}. A specification with too many runs
 * prints {@code skip=...} instead.
 */
public final class FineC2Main {
  /** Not instantiable: the class only has a {@code main} method. */
  private FineC2Main() {}

  /**
   * Checks one specification. When a variable changes its shape during the enumeration, it is taken whole and
   * the check starts again. Ends the process with {@link System#exit}.
   */
  public static void main(String[] args) {
    File spec = new File(args[0]);
    File cfg = new File(args[1]);
    int bound = Integer.parseInt(args[2]);
    boolean fine = args.length < 4 || args[3].equals("fine");
    TlcSystem sys = new TlcSystem(spec, cfg);
    Set<String> whole = new TreeSet<>();
    if (args.length > 4 && !args[4].isEmpty()) {
      whole.addAll(java.util.Arrays.asList(args[4].split(",")));
    }
    while (true) {
      if (fine) {
        sys.witnesses(args.length > 5 && args[5].equals("witnesses"));
        sys.filters(args.length > 6 && args[6].equals("filters"));
        sys.fineCells(whole);
      }
      try {
        Oracle<TlcSystem.State> o = new Oracle<>(sys, bound, 400_000);
        o.stepIndependence = true;
        o.run();
        long[] complete = new long[1];
        AppendExplorer.Stats st = new AppendExplorer<>(sys, bound, new AppendExplorer.Visitor<TlcSystem.State>() {
          /** Counts the complete graphs the exploration reports. */
          @Override
          public void onComplete(TlcSystem.State s0, List<Step<TlcSystem.State>> run, TlcSystem.State s) {
            complete[0]++;
          }
        }).run();
        System.out.println("fine-c2:");
        System.out.println("takenWhole=" + whole);
        System.out.println("runs=" + o.runCount());
        System.out.println("states=" + o.states.size());
        System.out.println("swapFailures=" + o.diamondFailures.size());
        for (int i = 0; i < Math.min(3, o.diamondFailures.size()); i++) {
          System.out.println("swapFailure." + i + "=" + o.diamondFailures.get(i));
        }
        System.out.println("lastStateFailures=" + o.lastStateFailures.size());
        System.out.println("classesOfMaximalRuns=" + o.completeClasses().size());
        System.out.println("completeGraphs=" + st.complete);
        System.out.println("classesOfRuns=" + o.classes().size());
        System.out.println("consistentGraphs=" + st.nodes);
        System.out.println("mixedClasses=" + o.mixedClasses());
        String rg = o.checkRunGraph();
        String ap = o.checkAppend();
        System.out.println("runGraphCheck=" + (rg == null ? "ok" : rg.replace('\n', ' ')));
        System.out.println("appendCheck=" + (ap == null ? "ok" : ap.replace('\n', ' ')));
        System.out.flush();
        System.exit(0);
      } catch (TlcSystem.ShapeChanged e) {
        if (!whole.add(e.variable)) {
          throw e;
        }
      } catch (Oracle.TooBig e) {
        System.out.println("fine-c2:");
        System.out.println("skip=" + e.getMessage());
        System.exit(0);
      }
    }
  }
}
