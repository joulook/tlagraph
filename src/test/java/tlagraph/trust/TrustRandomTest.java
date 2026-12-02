package tlagraph.trust;

import static org.junit.Assert.fail;

import java.util.Random;
import java.util.Set;
import org.junit.Test;
import tlagraph.core.TokenSystem;
import tlagraph.explore.ReferenceExplorer;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.RuleSections;
import tlagraph.lock.SerialSchedules;
import tlagraph.lock.Signature;
import tlagraph.rules.IntState;
import tlagraph.tester.Oracle;
import tlagraph.tester.TableSystem;
import tlagraph.tester.TreeSystem;

/**
 * The exploration of this package on the programs of locked sections of random token systems, in three forms
 * (release before block, hold and block, and the experimental await form), with per-cell locks and with one
 * global lock. For every program the graphs reported must be exactly those enumerated without exploration; for
 * the two forms with blocking, each exactly once; the projections must be sound and complete. The await form
 * has no proof and does lose graphs on some of these systems: its failures are counted and printed, and do not
 * fail the test.
 *
 * <p>{@code -Dtrust.systems=N} sets the number of systems of each kind (default 60; with 300, about 190 table
 * systems are small enough and the run takes about half an hour); {@code -Dtrust.seed=S} the first seed.
 */
public class TrustRandomTest {
  /** The bound on the length of runs: a random system with a longer run is skipped. */
  private static final int BOUND = 6;
  /** The greatest number of runs of a random system that is checked; larger systems are skipped. */
  private static final int MAX_RUNS = 300;
  /** The greatest number of graphs of the program the exploration may report before a comparison is capped. */
  private static final long MAX_GRAPHS = 20_000;

  /** Returned by {@link #check} when a limit was reached and nothing was compared. */
  private static final String CAPPED = "capped";

  /**
   * Null if the program of the system passes in the given form; {@link #CAPPED} if it was too large to
   * compare; else what failed.
   */
  private static String check(TokenSystem<IntState> s, boolean global, int form) {
    RuleSections<IntState> sections = new RuleSections<>(s, global, 10_000);
    TrustEngine.Extra extra = new TrustEngine.Extra();
    extra.checkPlacesLeftOut = true;
    LockEngine.Result r = TrustEngine.explore(sections, form == 1, form == 2, true, true, true, MAX_GRAPHS, extra);
    if (r.limitReached) {
      return CAPPED;
    }
    Set<Signature> expected;
    try {
      expected = form == 2 ? SerialSchedules.ofAwait(sections, 200_000) : SerialSchedules.of(sections, 200_000,
          form == 1);
    } catch (IllegalStateException e) {
      return CAPPED;
    }
    String what = (global ? "global, " : "per cell, ") + new String[] {"release", "hold", "await"}[form] + ": ";
    if (!expected.equals(r.programGraphs.keySet())) {
      Set<Signature> missing = new java.util.HashSet<>(expected);
      missing.removeAll(r.programGraphs.keySet());
      Set<Signature> extraGraphs = new java.util.HashSet<>(r.programGraphs.keySet());
      extraGraphs.removeAll(expected);
      return what + missing.size() + " graphs of the program are not reported, " + extraGraphs.size()
          + " reported graphs are not of the program (expected " + expected.size() + ")";
    }
    if (form != 2) {
      for (int n : r.programGraphs.values()) {
        if (n != 1) {
          return what + "a graph is reported " + n + " times";
        }
      }
    }
    ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(s, BOUND).run();
    for (RunGraph g : r.projections.keySet()) {
      if (!ref.consistent.contains(g)) {
        return what + "a projection is no consistent graph";
      }
    }
    if (!r.projections.keySet().containsAll(ref.complete)) {
      return what + "a complete graph is no projection";
    }
    if (form == 2 && !ref.complete.equals(r.projections.keySet())) {
      return what + "the projections are not exactly the complete graphs";
    }
    return null;
  }

  /**
   * Generates the random systems of one kind, with consecutive seeds, skips those with more than one initial state
   * or too many or too long runs, and runs {@link #check} on each remaining one in the three forms with per-cell
   * locks and with one global lock. A failure of the release or hold form fails the test; failures of the await
   * form are only counted and printed. Fails also if fewer than a tenth of the systems were small enough.
   *
   * @param trees true for systems whose tokens are decision trees, false for systems given by tables
   */
  private static void run(boolean trees) {
    int n = Integer.getInteger("trust.systems", 60);
    long seed0 = Long.getLong("trust.seed", 20261202L);
    int checked = 0;
    int awaitFailures = 0;
    String firstAwaitFailure = null;
    int compared = 0;
    int capped = 0;
    for (int i = 0; i < n; i++) {
      long seed = seed0 + i;
      TokenSystem<IntState> s = trees ? TreeSystem.random(new Random(seed)) : TableSystem.random(new Random(seed));
      if (s.initialStates().size() != 1) {
        continue;
      }
      try {
        new Oracle<>(s, BOUND, MAX_RUNS).run();
      } catch (Oracle.TooBig e) {
        continue;
      }
      checked++;
      for (boolean global : new boolean[] {false, true}) {
        for (int form = 0; form < 3; form++) {
          String failure = check(s, global, form);
          if (CAPPED.equals(failure)) {
            capped++;
            continue;
          }
          compared++;
          if (failure != null && form == 2) {
            // The await form is an experiment without a proof: its failures are counted, not fatal.
            awaitFailures++;
            if (firstAwaitFailure == null) {
              firstAwaitFailure = "seed " + seed + ": " + failure;
            }
          } else if (failure != null) {
            fail((trees ? "tree" : "table") + " system, seed " + seed + ": " + failure + "\n" + s);
          }
        }
      }
    }
    System.out.println("TrustRandomTest " + (trees ? "trees" : "tables") + ": systems=" + checked
        + ", comparisons completed=" + compared + " (three forms, per-cell and global locks), too large to"
        + " compare=" + capped + "; release before block and hold and block: every completed comparison exact;"
        + " await form (experimental): " + awaitFailures + " comparisons fail"
        + (firstAwaitFailure == null ? "" : ", first: " + firstAwaitFailure));
    if (checked < n / 10) {
      fail("too few systems were small enough: " + checked + " of " + n);
    }
  }

  /**
   * The two random systems on which the experimental "await" form is known to lose a graph (decision trees,
   * seeds 20263085 and 20263087): leaving out the places of an acquisition that break another changes nothing
   * there either. In the three forms, with one lock per cell and with one lock for all, the list of full graphs
   * is the same, in the same order, with the places built and left out.
   */
  @Test
  public void placesLeftOutOnTheSystemsThatLoseAGraph() {
    for (long seed : new long[] {20263085L, 20263087L}) {
      TokenSystem<IntState> s = TreeSystem.random(new Random(seed));
      for (boolean global : new boolean[] {false, true}) {
        RuleSections<IntState> sections = new RuleSections<>(s, global, 10_000);
        for (int form = 0; form < 3; form++) {
          org.junit.Assert.assertEquals("seed " + seed + (global ? ", global" : ", per cell") + ", form " + form,
              TrustSuiteTest.stream(sections, form, true, true, true, false),
              TrustSuiteTest.stream(sections, form, true, true, true, true));
        }
      }
    }
  }

  /** The checks of {@link #run} on random token systems given by tables. */
  @Test
  public void randomTableSystems() {
    run(false);
  }

  /** The checks of {@link #run} on random token systems whose tokens are decision trees. */
  @Test
  public void randomTreeSystems() {
    run(true);
  }
}
