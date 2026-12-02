package tlagraph.tester;

import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import tlagraph.core.TokenSystem;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.RuleSections;
import tlagraph.lock.SerialSchedules;
import tlagraph.lock.Signature;
import tlagraph.rules.IntState;
import tlagraph.trust.TrustEngine;

/**
 * The exploration of {@code tlagraph.trust} on the programs of locked sections of random table and
 * decision-tree systems, in both forms, with a lock per cell and with one lock, under every combination of the
 * three treatments of acquisitions: the graphs reported must be exactly those of {@link SectionOracle} (an
 * interleaving of single acquisitions, independent of {@link SerialSchedules}), each once; SerialSchedules must
 * give the same set; every projection must be the graph of a run and every complete graph a projection.
 * {@code -Dtester.trustSystems=N} (default 10) per kind.
 */
public class RandomTrustTest {

  /**
   * The eight combinations of the treatments of acquisitions, each as {@code {postpone, newestHeldOnly,
   * waitOnRevisit}}; the first enables all three.
   */
  static final boolean[][] OPTIONS = {
    {true, true, true}, {false, false, false}, {true, false, false}, {false, true, false}, {false, false, true},
    {true, true, false}, {true, false, true}, {false, true, true},
  };

  /** A failure, or null; {@code counts} receives what was checked. */
  static String check(TokenSystem<IntState> sys, boolean global, boolean hold, boolean[] opt, long[] counts) {
    if (sys.initialStates().size() != 1) {
      return null;
    }
    Oracle<IntState> o;
    try {
      o = new Oracle<>(sys, 4, 100000).run();
    } catch (Oracle.TooBig e) {
      return null;
    }
    RuleSections<IntState> model = new RuleSections<>(sys, global, 100000);
    if (model.threads() < 1 || model.threads() > 4) {
      return null;
    }
    SectionOracle so;
    try {
      so = new SectionOracle(model, hold, 2_000_000).run();
    } catch (IllegalStateException e) {
      return null;
    }
    TrustEngine.Extra extra = new TrustEngine.Extra();
    extra.checkPlacesLeftOut = true;
    LockEngine.Result r;
    try {
      r = TrustEngine.explore(model, hold, opt[0], opt[1], opt[2], 500_000, extra);
    } catch (RuntimeException | StackOverflowError e) {
      return "exception " + e;
    }
    counts[0]++;
    counts[1] += so.graphs.size();
    if (r.limitReached) {
      return "limit reached";
    }
    Set<Signature> got = r.programGraphs.keySet();
    if (!got.equals(so.graphs)) {
      Set<Signature> lost = new HashSet<>(so.graphs);
      lost.removeAll(got);
      Set<Signature> extraG = new HashSet<>(got);
      extraG.removeAll(so.graphs);
      return "graphs differ from the oracle: " + so.graphs.size() + " expected, " + got.size() + " reported, lost "
          + lost.size() + " " + (lost.isEmpty() ? "" : lost.iterator().next()) + ", extra " + extraG.size() + " "
          + (extraG.isEmpty() ? "" : extraG.iterator().next());
    }
    for (Map.Entry<Signature, Integer> e : r.programGraphs.entrySet()) {
      if (e.getValue() != 1) {
        return "graph reported " + e.getValue() + " times: " + e.getKey();
      }
    }
    Set<Signature> serial = SerialSchedules.of(model, 5_000_000, hold);
    if (!serial.equals(so.graphs)) {
      return "SerialSchedules differs from the oracle: " + serial.size() + " vs " + so.graphs.size();
    }
    Set<RunGraph> runs = new HashSet<>();
    Set<RunGraph> complete = new HashSet<>();
    for (int i = 0; i < o.words.size(); i++) {
      RunGraph g = RunGraph.of(sys.cells(sys.initialStates().get(0)), o.stepsOf.get(i));
      runs.add(g);
      if (o.maximal.get(i)) {
        complete.add(g);
      }
    }
    if (!runs.containsAll(r.projections.keySet())) {
      return "a projection that is not a run";
    }
    if (!hold && !r.projections.keySet().containsAll(complete)) {
      return "a complete graph that is no projection";
    }
    return null;
  }

  /** A one-line description of a configuration: lock granularity, blocking mode and the three treatments. */
  static String describe(boolean global, boolean hold, boolean[] opt) {
    return (global ? "global" : "per-cell") + (hold ? " hold" : " release") + " postpone=" + opt[0]
        + " newestHeldOnly=" + opt[1] + " waitOnRevisit=" + opt[2];
  }

  /** Shrinks a table system for which {@code check} fails in one configuration. */
  static TableSystem shrink(TableSystem s, boolean global, boolean hold, boolean[] opt) {
    boolean progress = true;
    while (progress) {
      progress = false;
      for (TableSystem t : s.shrinks()) {
        if (check(t, global, hold, opt, new long[2]) != null) {
          s = t;
          progress = true;
          break;
        }
      }
    }
    return s;
  }

  /**
   * Hold and block with only some of the three treatments: a thread that waits for ever on a lock can read
   * "held" from several writes, which are several graphs of the exploration but one graph of the program; so
   * the same graph of the program is reported more than once. (With all three treatments it is not.)
   */
  @Test
  public void holdWithoutAllTreatments() {
    TableSystem s = TableSystem.random(new Random(20261212L));
    boolean[] opt = {true, true, false};
    String f = check(s, false, true, opt, new long[2]);
    TableSystem m = shrink(s, false, true, opt);
    System.out.println("holdWithoutAllTreatments: " + f + "\nminimal:\n" + m + "on it: "
        + check(m, false, true, opt, new long[2]));
    org.junit.Assert.assertNull(f);
  }

  /**
   * Every table and tree system for each seed in every configuration. Hold and block is checked only with all
   * three treatments unless {@code -Dtester.holdAllOptions=true}; the first seed is {@code -Dtester.seed=S}
   * (default 20261202).
   */
  @Test
  public void randomSystems() {
    int n = Integer.getInteger("tester.trustSystems", 10);
    long seed0 = Long.getLong("tester.seed", 20261202L);
    long[] counts = new long[2];
    List<String> failures = new ArrayList<>();
    for (String kind : new String[] {"table", "tree"}) {
      for (int i = 0; i < n && failures.size() < 20; i++) {
        long seed = seed0 + i;
        TokenSystem<IntState> sys = kind.equals("table") ? TableSystem.random(new Random(seed))
            : TreeSystem.random(new Random(seed));
        for (boolean global : new boolean[] {false, true}) {
          for (boolean hold : new boolean[] {false, true}) {
            for (boolean[] opt : OPTIONS) {
              if (hold && !(opt[0] && opt[1] && opt[2]) && !Boolean.getBoolean("tester.holdAllOptions")) {
                continue; // see holdWithoutAllTreatments
              }
              String f = check(sys, global, hold, opt, counts);
              if (f != null) {
                failures.add(kind + " " + seed + " " + describe(global, hold, opt) + ": " + f);
              }
            }
          }
        }
      }
    }
    System.out.println("randomTrust: explorations=" + counts[0] + " graphs=" + counts[1] + " failures="
        + failures.size());
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }
}
