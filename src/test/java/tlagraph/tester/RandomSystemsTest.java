package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Random;
import org.junit.Test;
import tlagraph.explore.FootprintCheck;
import tlagraph.rules.IntState;
import tlagraph.rules.Suite;

/**
 * The append-only exploration and RunGraph against an independent oracle (classes of runs under
 * adjacent swaps, brute force), on the suite and on thousands of random table systems with fixed seeds. The
 * number of systems is {@code -Dtester.systems=N} (default 3000).
 *
 * <p>For each system the {@link Oracle} enumerates the runs up to 12 steps (systems with more runs are skipped);
 * then the swaps of independent steps must be runs, no class may mix maximal and non-maximal runs,
 * {@link FootprintCheck} must report nothing, {@link tlagraph.explore.RunGraph} must identify exactly the classes,
 * and the append-only exploration must visit each class once. A failing table system is shrunk before it is
 * reported. The first seed is {@code -Dtester.seed=S} (default 20261202); system {@code i} uses seed {@code S + i}.
 */
public class RandomSystemsTest {
  /** The largest number of steps of a run enumerated by the oracle. */
  private static final int BOUND = 12;
  /** The largest number of runs the oracle enumerates; bigger systems are skipped. */
  private static final int MAX_RUNS = 60000;

  /**
   * Checks one system that meets the contract.
   *
   * @return a description of the first failure, or null if there is none or the system is too big for the oracle
   */
  static String check(tlagraph.core.TokenSystem<IntState> s) {
    Oracle<IntState> o;
    try {
      o = new Oracle<>(s, BOUND, MAX_RUNS).run();
    } catch (Oracle.TooBig e) {
      return null; // skipped
    }
    if (!o.diamondFailures.isEmpty()) {
      return "diamond fails (contract-meeting system!): " + o.diamondFailures.get(0);
    }
    if (o.mixedClasses() != 0) {
      return "a class mixes maximal and non-maximal runs";
    }
    FootprintCheck<IntState> fc = new FootprintCheck<>(s, 100000).run();
    if (!fc.violations.isEmpty()) {
      return "FootprintCheck reports a violation on a contract-meeting system: " + fc.violations.get(0);
    }
    String r = o.checkRunGraph();
    if (r != null) {
      return r;
    }
    return o.checkAppend();
  }

  /** Reduces a failing system, one rule, initial state or table entry at a time, while it still fails. */
  static TableSystem shrink(TableSystem s) {
    boolean progress = true;
    while (progress) {
      progress = false;
      for (TableSystem t : s.shrinks()) {
        if (check(t) != null) {
          s = t;
          progress = true;
          break;
        }
      }
    }
    return s;
  }

  /**
   * The models of the suite (except the largest) against the oracle: the numbers of classes and of complete
   * classes must be the numbers the suite gives.
   */
  @Test
  public void suiteAgainstOracle() {
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("TP3")) {
        continue;
      }
      Oracle<IntState> o = new Oracle<>(m.system, m.bound, 2_000_000).run();
      assertEquals(m.name, 0, o.diamondFailures.size());
      assertEquals(m.name, null, o.checkRunGraph());
      assertEquals(m.name, null, o.checkAppend());
      assertEquals(m.name + " sem", m.sem, o.completeClasses().size());
      assertEquals(m.name + " valid", m.valid, o.classes().size());
    }
  }

  /** Random table systems: value-dependent writes over fixed read and write sets. */
  @Test
  public void randomTableSystems() {
    int n = Integer.getInteger("tester.systems", 3000);
    long seed0 = Long.getLong("tester.seed", 20261202L);
    int checked = 0;
    int skipped = 0;
    long runs = 0;
    int[] hist = new int[7];
    for (int i = 0; i < n; i++) {
      TableSystem s = TableSystem.random(new Random(seed0 + i));
      Oracle<IntState> o;
      try {
        o = new Oracle<>(s, BOUND, MAX_RUNS).run();
      } catch (Oracle.TooBig e) {
        skipped++;
        continue;
      }
      runs += o.runCount();
      hist[Math.min(6, (int) Math.log10(o.runCount()))]++;
      checked++;
      String r = check(s);
      if (r != null) {
        TableSystem m = shrink(s);
        fail("seed " + (seed0 + i) + ": " + r + "\nminimal system:\n" + m + "failure on it: " + check(m));
      }
    }
    System.out.println("randomTableSystems: checked=" + checked + " skipped=" + skipped + " runs=" + runs
        + " histogram(log10 runs)=" + java.util.Arrays.toString(hist));
  }

  /** Value-dependent read and write sets (decision trees). {@code -Dtester.trees=N} (default 20000). */
  @Test
  public void randomTreeSystems() {
    int n = Integer.getInteger("tester.trees", 20000);
    long seed0 = Long.getLong("tester.seed", 20261202L);
    int checked = 0;
    long runs = 0;
    int[] hist = new int[7];
    for (int i = 0; i < n; i++) {
      TreeSystem s = TreeSystem.random(new Random(seed0 + i));
      Oracle<IntState> o;
      try {
        o = new Oracle<>(s, BOUND, MAX_RUNS).run();
      } catch (Oracle.TooBig e) {
        continue;
      }
      runs += o.runCount();
      hist[Math.min(6, (int) Math.log10(o.runCount()))]++;
      checked++;
      String r = check(s);
      if (r != null) {
        fail("tree seed " + (seed0 + i) + ": " + r + "\nsystem:\n" + s);
      }
    }
    System.out.println("randomTreeSystems: checked=" + checked + " runs=" + runs
        + " histogram(log10 runs)=" + java.util.Arrays.toString(hist));
  }

  /** Lists systems (for the report). */
  static void dump(List<TableSystem> l) {
    for (TableSystem s : l) {
      System.out.println(s);
    }
  }
}
