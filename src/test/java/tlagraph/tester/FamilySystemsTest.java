package tlagraph.tester;

import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import tlagraph.core.Step;
import tlagraph.explore.FootprintCheck;

/**
 * Family reads in the core: random systems with cells that come and go ({@link FamilySystem}) against the
 * brute-force oracle with its own family-aware independence. Checked: the swap of two adjacent independent
 * steps is a run (the oracle's independence), {@code Step.independentOf} agrees with the oracle's on every
 * adjacent pair, {@code RunGraph} equality is the equivalence of runs, the append-only exploration visits every
 * class once and nothing else, and the footprint check finds nothing on these correct systems.
 * {@code -Dtester.familySystems=N} (default 3000).
 */
public class FamilySystemsTest {

  /**
   * Checks one random system.
   *
   * @return a description of the first failure, or null if there is none or the system is too big for the oracle
   */
  static String check(FamilySystem s) {
    Oracle<FamilySystem.St> o;
    try {
      o = new Oracle<>(s, 10, 100_000).run();
    } catch (Oracle.TooBig e) {
      return null;
    }
    if (!o.diamondFailures.isEmpty()) {
      return "a swap of independent steps is not a run: " + o.diamondFailures.get(0);
    }
    for (List<Step<FamilySystem.St>> run : o.stepsOf) {
      for (int i = 0; i + 1 < run.size(); i++) {
        boolean mine = Oracle.independent(run.get(i), run.get(i + 1));
        boolean theirs = run.get(i).independentOf(run.get(i + 1));
        if (mine != theirs) {
          return "independence differs (oracle " + mine + "): " + run.get(i) + " | " + run.get(i + 1);
        }
      }
    }
    String r = o.checkRunGraph();
    if (r != null) {
      return r;
    }
    r = o.checkAppend();
    if (r != null) {
      return r;
    }
    FootprintCheck<FamilySystem.St> fc = new FootprintCheck<>(s, 100_000).run();
    if (!fc.violations.isEmpty()) {
      return "footprint check on a correct system: " + fc.violations.get(0);
    }
    return null;
  }

  /** Random systems with seeds from 31000 on; up to five failures are collected before the test fails. */
  @Test
  public void randomFamilySystems() {
    int n = Integer.getInteger("tester.familySystems", 3000);
    List<String> failures = new ArrayList<>();
    int checked = 0;
    long runs = 0;
    for (int i = 0; i < n && failures.size() < 5; i++) {
      FamilySystem s = FamilySystem.random(new Random(31_000L + i));
      String f = check(s);
      try {
        runs += new Oracle<>(s, 10, 100_000).run().runCount();
        checked++;
      } catch (Oracle.TooBig e) {
        continue;
      }
      if (f != null) {
        failures.add("seed " + (31_000L + i) + ": " + f + "\n  " + s);
      }
    }
    System.out.println("familySystems: checked=" + checked + " runs=" + runs + " failures=" + failures.size());
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }
}
