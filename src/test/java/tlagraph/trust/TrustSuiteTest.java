package tlagraph.trust;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import tlagraph.explore.ReferenceExplorer;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.RuleSections;
import tlagraph.lock.SerialSchedules;
import tlagraph.lock.Signature;
import tlagraph.rules.IntState;
import tlagraph.rules.Suite;

/**
 * The exploration of this package on the programs of locked sections of the suite. For every model and both
 * forms of the program ("release before block", "hold and block"):
 * <ul>
 *   <li>the graphs reported are exactly the graphs of the program, enumerated without any exploration
 *       ({@link SerialSchedules}), each reported once;</li>
 *   <li>every projection to successful sections is a consistent graph of the model, and every complete graph of
 *       the model is a projection.</li>
 * </ul>
 * The three ways of treating lock acquisitions must not change the graphs reported, only the work. (Not every
 * combination is run on every model: the two-phase commit models are left out except where named, the global
 * lock is not run on S8r(2), S2 and S3, and the paper's algorithm without the treatments is run on release
 * before block only and not on S13 and S8r(2).)
 */
public class TrustSuiteTest {

  /** The result of one exploration together with its additional counters. */
  private static final class Outcome {
    /** The executions, graphs of the program and projections reported by the exploration. */
    LockEngine.Result result;
    /** The additional counters of the exploration, among them the full graphs reached and those left out. */
    TrustEngine.Extra extra = checking();
  }

  /**
   * Counters for an exploration that also builds every place of an acquisition it leaves out and fails if one is
   * consistent, so that every test of this class checks that rule on all the graphs it reaches.
   */
  private static TrustEngine.Extra checking() {
    TrustEngine.Extra extra = new TrustEngine.Extra();
    extra.checkPlacesLeftOut = true;
    return extra;
  }

  /**
   * Explores the program of locked sections of a model of the suite and checks the two properties listed in the
   * class comment: no limit reached, the graphs reported exactly those of {@link SerialSchedules}, each once,
   * every projection a consistent graph and every complete graph a projection.
   *
   * @param m the model
   * @param global true for one lock for all cells, false for one lock per cell
   * @param hold true for "hold and block", false for "release before block"
   * @param postpone the first treatment: an acquisition is postponed while the lock is held
   * @param newestHeldOnly the second treatment: a failed acquisition reads only the newest write of the lock
   * @param waitOnRevisit the third treatment: an acquisition that a revisit makes fail is removed and the thread
   *     waits
   * @return the result and counters of the exploration
   */
  private static Outcome explore(Suite.Model m, boolean global, boolean hold, boolean postpone,
      boolean newestHeldOnly, boolean waitOnRevisit) {
    RuleSections<IntState> sections = new RuleSections<>(m.system, global, 100_000);
    Outcome o = new Outcome();
    o.result = TrustEngine.explore(sections, hold, postpone, newestHeldOnly, waitOnRevisit, 5_000_000, o.extra);
    String what = m.name + (global ? " global" : "") + (hold ? " hold" : " release") + " postpone=" + postpone
        + " newestHeldOnly=" + newestHeldOnly + " waitOnRevisit=" + waitOnRevisit;
    assertFalse(what + ": limit", o.result.limitReached);
    Set<Signature> expected = SerialSchedules.of(sections, 5_000_000, hold);
    assertEquals(what + ": the graphs of the program", expected, o.result.programGraphs.keySet());
    for (int n : o.result.programGraphs.values()) {
      assertEquals(what + ": every graph once", 1, n);
    }
    ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(m.system, m.bound).run();
    for (RunGraph g : o.result.projections.keySet()) {
      assertTrue(what + ": a projection that is no consistent graph", ref.consistent.contains(g));
    }
    assertTrue(what + ": a complete graph that is no projection",
        o.result.projections.keySet().containsAll(ref.complete));
    return o;
  }

  /**
   * The places of the write of an acquisition that the exploration leaves out change no result. On every small
   * model, in the three forms of the program, with one lock per cell and with one lock for all, and with the
   * three treatments on and off: with the places built ({@code allPlaces}) and left out, the graphs of the
   * program with their numbers, the projections with theirs, the executions and the consistent graphs visited
   * are equal; and the graphs dropped as inconsistent with the places built are those dropped without them
   * plus the places left out.
   */
  @Test
  public void placesLeftOutChangeNoResult() {
    for (Suite.Model m : Suite.models()) {
      if (!small(m)) {
        continue;
      }
      for (int form = 0; form < 3; form++) {
        for (boolean global : new boolean[] {false, true}) {
          for (boolean treatments : new boolean[] {true, false}) {
            if (form == 2 && !treatments) {
              continue; // the "await" form is defined with the treatments
            }
            RuleSections<IntState> sections = new RuleSections<>(m.system, global, 100_000);
            TrustEngine.Extra built = new TrustEngine.Extra();
            built.allPlaces = true;
            TrustEngine.Extra left = checking();
            LockEngine.Result a = TrustEngine.explore(sections, form == 1, form == 2, treatments, treatments,
                treatments, 5_000_000, built);
            LockEngine.Result b = TrustEngine.explore(sections, form == 1, form == 2, treatments, treatments,
                treatments, 5_000_000, left);
            String what = m.name + " form " + form + (global ? " global" : "") + " treatments=" + treatments;
            assertFalse(what + ": limit", a.limitReached || b.limitReached);
            assertEquals(what + ": graphs of the program", a.programGraphs, b.programGraphs);
            assertEquals(what + ": projections", a.projections, b.projections);
            assertEquals(what + ": executions", a.executions, b.executions);
            assertEquals(what + ": consistent graphs visited", built.visited, left.visited);
            assertEquals(what + ": full graphs", built.fullGraphs, left.fullGraphs);
            assertEquals(what + ": graphs dropped with the places built", built.inconsistent,
                left.inconsistent + left.placesLeftOut);
            assertEquals(what + ": no place left out when all are built", 0, built.placesLeftOut);
          }
        }
      }
    }
  }

  /**
   * The full graphs of the program of {@code sections}, as texts, in the order in which the exploration
   * reports them.
   *
   * @param form 0 for "release before block", 1 for "hold and block", 2 for the experimental "await" form
   * @param postpone the first treatment of acquisitions
   * @param newestHeldOnly the second treatment
   * @param waitOnRevisit the third treatment
   * @param leaveOut true to leave out the places of an acquisition that break another (and to check each one
   *     left out), false to build them
   */
  static List<String> stream(tlagraph.lock.SectionModel sections, int form, boolean postpone,
      boolean newestHeldOnly, boolean waitOnRevisit, boolean leaveOut) {
    SectionProgram program = new SectionProgram(sections, form == 1);
    if (form == 2) {
      program.awaiting();
    }
    List<String> out = new ArrayList<>();
    Trust trust = new Trust(program, postpone, newestHeldOnly, waitOnRevisit, 5_000_000,
        g -> out.add(g.toString())).leavingOutBrokenPlaces(leaveOut);
    if (leaveOut) {
      trust.checkingPlacesLeftOut();
    }
    if (form == 2) {
      trust.forAwait();
    }
    trust.run();
    return out;
  }

  /**
   * Leaving out the places of an acquisition that break another keeps the full graphs and their order: on every
   * small model, with one lock per cell and with one lock for all, the list of full graphs is the same with the
   * places built and left out, in "release before block" and "hold and block" with each of the eight settings
   * of the three treatments, and in the "await" form with the treatments on.
   */
  @Test
  public void placesLeftOutKeepTheOrderOfTheGraphs() {
    for (Suite.Model m : Suite.models()) {
      if (!small(m)) {
        continue;
      }
      for (boolean global : new boolean[] {false, true}) {
        RuleSections<IntState> sections = new RuleSections<>(m.system, global, 100_000);
        for (int form = 0; form < 3; form++) {
          for (int setting = 0; setting < 8; setting++) {
            boolean postpone = (setting & 1) == 0;
            boolean newest = (setting & 2) == 0;
            boolean wait = (setting & 4) == 0;
            if (form == 2 && setting != 0) {
              continue;
            }
            String what = m.name + " form " + form + (global ? " global" : "") + " postpone=" + postpone
                + " newestHeldOnly=" + newest + " waitOnRevisit=" + wait;
            assertEquals(what, stream(sections, form, postpone, newest, wait, false),
                stream(sections, form, postpone, newest, wait, true));
          }
        }
      }
    }
  }

  /** True for every model of the suite except the two-phase commit models {@code S14} and {@code TP3}. */
  private static boolean small(Suite.Model m) {
    return !m.name.equals("S14") && !m.name.equals("TP3");
  }

  /**
   * "Release before block" with per-cell locks and the three treatments, on every small model: the checks of
   * {@link #explore}, and in addition no full graph is left out, so every full graph reached is an execution.
   */
  @Test
  public void releaseBeforeBlock() {
    for (Suite.Model m : Suite.models()) {
      if (small(m)) {
        Outcome o = explore(m, false, false, true, true, true);
        assertEquals(m.name + ": nothing left out", 0, o.extra.gaveUp);
        assertEquals(m.name + ": every full graph is a result", o.extra.fullGraphs, o.result.executions);
      }
    }
  }

  /**
   * "Hold and block" with per-cell locks and the three treatments, on every small model: the checks of
   * {@link #explore}.
   */
  @Test
  public void holdAndBlock() {
    for (Suite.Model m : Suite.models()) {
      if (small(m)) {
        explore(m, false, true, true, true, true);
      }
    }
  }

  /**
   * Both forms with one global lock and the three treatments, on every small model except {@code S8r(2)},
   * {@code S2} and {@code S3}: the checks of {@link #explore}.
   */
  @Test
  public void oneGlobalLock() {
    for (Suite.Model m : Suite.models()) {
      if (small(m) && !m.name.equals("S8r(2)") && !m.name.equals("S2") && !m.name.equals("S3")) {
        explore(m, true, false, true, true, true);
        explore(m, true, true, true, true, true);
      }
    }
  }

  /** The numbers of graphs of some programs, as counted by hand from the definition of the programs. */
  @Test
  public void counts() {
    for (Suite.Model m : Suite.models()) {
      switch (m.name) {
        case "S1":
          assertEquals(4, explore(m, false, false, true, true, true).result.executions);
          assertEquals(4, explore(m, false, true, true, true, true).result.executions);
          break;
        case "S6":
          assertEquals(6, explore(m, false, false, true, true, true).result.executions);
          assertEquals(6, explore(m, false, true, true, true, true).result.executions);
          break;
        case "S13":
          assertEquals(392, explore(m, false, false, true, true, true).result.executions);
          assertEquals(56, explore(m, false, true, true, true, true).result.executions);
          assertEquals(28, explore(m, true, true, true, true, true).result.executions);
          break;
        case "S8w(3)":
          assertEquals(1, explore(m, false, false, true, true, true).result.executions);
          assertEquals(90, explore(m, true, false, true, true, true).result.executions);
          assertEquals(33, explore(m, true, true, true, true, true).result.executions);
          break;
        default:
      }
    }
  }

  /**
   * Without the three treatments of acquisitions the exploration is the paper's algorithm on locks that give
   * up. It reaches more full graphs; those in which a thread gave up on a lock released later are left out; the
   * rest are the same graphs, each once.
   */
  @Test
  public void thePapersAlgorithm() {
    for (Suite.Model m : Suite.models()) {
      if (small(m) && !m.name.equals("S13") && !m.name.equals("S8r(2)")) {
        Outcome plain = explore(m, false, false, false, false, false);
        Outcome fast = explore(m, false, false, true, true, true);
        assertTrue(m.name + ": the treatments never add work",
            plain.extra.fullGraphs >= fast.extra.fullGraphs);
        explore(m, false, false, true, false, false);
        explore(m, false, false, true, true, false);
        // (Hold and block is not tried without the treatments: there a waiting thread may read "held" from
        // several writes, which are several graphs for the paper's algorithm and one for locks that wait.)
      }
    }
  }

  /**
   * The experimental "await" form: on every model the distinct graphs reported are exactly the maximal runs of
   * the model up to the order of sections with disjoint lock sets, and their projections are exactly the
   * complete graphs of the model. On the small models every graph is reported once; on two-phase commit some
   * are reported more than once. Executions that do not end in a state where no
   * section has a step are left out. This holds on the suite only: on random systems the await form loses a
   * graph now and then (see the other test of this package), so it is not complete in general.
   */
  @Test
  public void awaitFormIsSoundAndCompleteOnTheSuite() {
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("TP3")) {
        continue;
      }
      for (boolean global : new boolean[] {false, true}) {
        if (global && !small(m)) {
          continue;
        }
        RuleSections<IntState> sections = new RuleSections<>(m.system, global, 100_000);
        TrustEngine.Extra extra = checking();
        LockEngine.Result r = TrustEngine.explore(sections, false, true, true, true, true, 5_000_000, extra);
        String what = m.name + (global ? " global" : "");
        assertFalse(what, r.limitReached);
        assertEquals(what + ": the graphs", SerialSchedules.ofAwait(sections, 5_000_000), r.programGraphs.keySet());
        if (small(m)) {
          for (int n : r.programGraphs.values()) {
            assertEquals(what + ": every graph once", 1, n);
          }
        }
        ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(m.system, m.bound).run();
        assertEquals(what + ": the projections are the complete graphs", ref.complete, r.projections.keySet());
      }
    }
  }

  /** A thread without locks has one section, after which it stops; it is in the signature of the graph. */
  @Test
  public void threadWithoutLocks() {
    tlagraph.lock.SectionModel model = new tlagraph.lock.SectionModel() {
      /** One cell {@code x} with value 0. */
      @Override
      public java.util.SortedMap<String, Object> initial() {
        java.util.TreeMap<String, Object> m = new java.util.TreeMap<>();
        m.put("x", 0);
        return m;
      }

      /** One thread. */
      @Override
      public int threads() {
        return 1;
      }

      /** No locks: the lock set is empty. */
      @Override
      public java.util.List<String> lockSet(int i) {
        return java.util.List.of();
      }

      /** No step: the first section fails and the thread stops. */
      @Override
      public Attempt attempt(int i, java.util.SortedMap<String, Object> view) {
        return null;
      }
    };
    for (boolean hold : new boolean[] {false, true}) {
      LockEngine.Result r = TrustEngine.explore(model, hold, true, true, true, 100, checking());
      assertEquals(SerialSchedules.of(model, 100, hold), r.programGraphs.keySet());
    }
  }

  /** A cell may not be named like the lock of a cell. */
  @Test(expected = IllegalArgumentException.class)
  public void cellNamedLikeALock() {
    tlagraph.lock.SectionModel model = new tlagraph.lock.SectionModel() {
      /** A cell {@code x} and a cell named {@code lock x}, the name of the lock of {@code x}. */
      @Override
      public java.util.SortedMap<String, Object> initial() {
        java.util.TreeMap<String, Object> m = new java.util.TreeMap<>();
        m.put("x", 0);
        m.put("lock x", true);
        return m;
      }

      /** No threads: only the names of the cells matter. */
      @Override
      public int threads() {
        return 0;
      }

      /** Never called, as there are no threads; an empty lock set. */
      @Override
      public java.util.List<String> lockSet(int i) {
        return java.util.List.of();
      }

      /** Never called, as there are no threads; no step. */
      @Override
      public Attempt attempt(int i, java.util.SortedMap<String, Object> view) {
        return null;
      }
    };
    new SectionProgram(model, false);
  }

  /**
   * Hold and block without the removal of revisited lock reads: a waiting thread may then read "held" from an
   * older write; only the graph in which it reads the newest is reported, so every graph is still reported
   * once.
   */
  @Test
  public void holdAndBlockWithoutWaitOnRevisit() {
    for (Suite.Model m : Suite.models()) {
      if (small(m) && !m.name.equals("S8r(2)")) {
        explore(m, false, true, true, true, false);
      }
    }
  }

  /** Two-phase commit with two resource managers, hold and block: 17 complete graphs among 6341 executions. */
  @Test
  public void twoPhaseCommitHoldAndBlock() {
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("S14")) {
        RuleSections<IntState> sections = new RuleSections<>(m.system, false, 100_000);
        TrustEngine.Extra extra = checking();
        LockEngine.Result r = TrustEngine.explore(sections, true, true, true, true, 5_000_000, extra);
        assertEquals(6341, r.executions);
        assertEquals(6341, r.programGraphs.size());
        ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(m.system, m.bound).run();
        assertTrue(r.projections.keySet().containsAll(ref.complete));
        assertTrue(ref.consistent.containsAll(r.projections.keySet()));
        assertEquals(17, ref.complete.size());
      }
    }
  }
}
