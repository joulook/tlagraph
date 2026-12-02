package tlagraph.explore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import tlagraph.core.Step;
import tlagraph.rules.IntState;
import tlagraph.rules.Suite;

/**
 * The append-only exploration on the models of the suite, against their expected numbers of graphs and against
 * the reference enumeration.
 */
public class SuiteTest {

  /** The graphs of the runs of one exploration. */
  private static final class Collect implements AppendExplorer.Visitor<IntState> {
    /** The system explored; it gives the valuation of the cells of an initial state. */
    final tlagraph.rules.RuleSystem sys;

    /**
     * Creates an empty collector.
     *
     * @param sys the system whose runs are collected
     */
    Collect(tlagraph.rules.RuleSystem sys) {
      this.sys = sys;
    }

    /** The distinct graphs of all runs visited, the empty run included: the consistent graphs. */
    final Set<RunGraph> nodes = new HashSet<>();
    /** The distinct graphs of the maximal runs visited: the complete graphs. */
    final Set<RunGraph> complete = new HashSet<>();
    /** The number of calls of {@link #onNode}; a graph visited twice counts twice here, once in {@link #nodes}. */
    long nodeCalls;
    /** The number of calls of {@link #onComplete}, counted like {@link #nodeCalls}. */
    long completeCalls;

    /** Counts the call and adds the graph of the run to {@link #nodes}. */
    @Override
    public void onNode(IntState s0, List<Step<IntState>> run, IntState state) {
      nodeCalls++;
      nodes.add(RunGraph.of(sys.cells(s0), run));
    }

    /** Counts the call and adds the graph of the maximal run to {@link #complete}. */
    @Override
    public void onComplete(IntState s0, List<Step<IntState>> run, IntState state) {
      completeCalls++;
      complete.add(RunGraph.of(sys.cells(s0), run));
    }
  }

  /**
   * Explores every model of the suite up to its bound and checks the counters of the exploration: the numbers of
   * complete and of consistent graphs equal the expected numbers recorded with the model in {@link Suite}, the
   * longest run has exactly the length of the bound, no graph is visited twice (the counters equal the numbers of
   * distinct graphs collected), and every append tried is either accepted or rejected (the accepted appends are the
   * consistent graphs less the empty run).
   */
  @Test
  public void countsOfTheSuite() {
    for (Suite.Model m : Suite.models()) {
      Collect c = new Collect(m.system);
      AppendExplorer.Stats st = new AppendExplorer<>(m.system, m.bound, c).run();
      assertEquals(m.name + ": graphs of the semantics", m.sem, st.complete);
      assertEquals(m.name + ": consistent graphs", m.valid, st.nodes);
      assertEquals(m.name + ": the bound is reached", m.bound, st.maxLength);
      assertEquals(m.name + ": no complete graph twice", st.complete, c.complete.size());
      assertEquals(m.name + ": no consistent graph twice", st.nodes, c.nodes.size());
      assertEquals(m.name + ": tried = accepted + rejected", st.tried, (st.nodes - 1) + st.rejected);
    }
  }

  /**
   * Checks that the bound recorded with each model of the suite is tight: exploring with a bound one smaller throws
   * {@link AppendExplorer.BoundExceeded} instead of silently cutting the runs short. Models with bound 0 are
   * skipped.
   */
  @Test
  public void aSmallerBoundIsRejected() {
    for (Suite.Model m : Suite.models()) {
      if (m.bound == 0) {
        continue;
      }
      try {
        new AppendExplorer<>(m.system, m.bound - 1, new Collect(m.system)).run();
        fail(m.name + ": the bound " + (m.bound - 1) + " was accepted");
      } catch (AppendExplorer.BoundExceeded expected) {
        // the model has a run of length m.bound
      }
    }
  }

  /**
   * Checks, for every model of the suite except {@code TP3}, that the exploration visits exactly the same sets of
   * complete and of consistent graphs as the reference enumeration, which enumerates every run and takes its graph.
   */
  @Test
  public void sameGraphsAsTheReference() {
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("TP3")) {
        continue; // the reference enumeration of TP3 is large; see referenceOfTwoPhaseThree
      }
      Collect c = new Collect(m.system);
      new AppendExplorer<>(m.system, m.bound, c).run();
      ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(m.system, m.bound).run();
      assertEquals(m.name + ": complete graphs", ref.complete, c.complete);
      assertEquals(m.name + ": consistent graphs", ref.consistent, c.nodes);
    }
  }

  /**
   * Two-phase commit with three resource managers ({@code TP3}) against the reference enumeration (some seconds):
   * the same sets of graphs, with 65 complete and 415 consistent graphs, the numbers recorded for the model in
   * {@link Suite}.
   */
  @Test
  public void referenceOfTwoPhaseThree() {
    for (Suite.Model m : Suite.models()) {
      if (!m.name.equals("TP3")) {
        continue;
      }
      Collect c = new Collect(m.system);
      new AppendExplorer<>(m.system, m.bound, c).run();
      ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(m.system, m.bound).run();
      assertEquals(ref.complete, c.complete);
      assertEquals(ref.consistent, c.nodes);
      assertEquals(65, ref.complete.size());
      assertEquals(415, ref.consistent.size());
    }
  }

  /**
   * A read of a family of cells: a step that reads "every other cell whose name starts with p is absent"
   * depends on a step that writes such a cell, and the graph of a run records which of these writes came
   * before the read.
   */
  @Test
  public void familyReads() {
    tlagraph.core.Token t1 = new tlagraph.core.Token(0, "reader");
    tlagraph.core.Token t2 = new tlagraph.core.Token(1, "adder");
    tlagraph.core.Token t3 = new tlagraph.core.Token(2, "other");
    java.util.Map<String, Object> none = new java.util.TreeMap<>();
    Step<String> reader = new Step<>(t1, java.util.Map.of("s has *", "FALSE"), java.util.Map.of("x", 1), "a");
    Step<String> adder = new Step<>(t2, none, java.util.Map.of("s has 5", "TRUE"), "b");
    Step<String> other = new Step<>(t3, none, java.util.Map.of("t has 5", "TRUE"), "c");
    assertTrue(!reader.independentOf(adder));
    assertTrue(!adder.independentOf(reader));
    assertTrue(reader.independentOf(other));
    assertTrue(adder.independentOf(other));
    java.util.TreeMap<String, Object> init = new java.util.TreeMap<>(java.util.Map.of("x", 0));
    RunGraph readFirst = RunGraph.of(init, java.util.List.of(reader, adder));
    RunGraph addFirst = RunGraph.of(init, java.util.List.of(adder, reader));
    assertTrue(!readFirst.equals(addFirst));
    assertEquals(RunGraph.of(init, java.util.List.of(reader, other)),
        RunGraph.of(init, java.util.List.of(other, reader)));
  }

  /**
   * Runs the footprint check on every model of the suite (at most 100000 reachable states each): every step must
   * depend only on the cells it is recorded to read, and no violation may be reported.
   */
  @Test
  public void footprintsOfTheSuite() {
    for (Suite.Model m : Suite.models()) {
      FootprintCheck<IntState> fc = new FootprintCheck<>(m.system, 100000).run();
      assertEquals(m.name + ": " + fc.violations, 0, fc.violations.size());
    }
  }

  /**
   * The reference enumeration on two-phase commit with two resource managers (model {@code S14}): 56 reachable
   * states, the number TLC finds for the same specification; 276 runs of which 112 are maximal; and 17 complete
   * and 69 consistent graphs, the numbers recorded for the model in {@link Suite}.
   */
  @Test
  public void referenceOfTwoPhase() {
    Suite.Model s14 = null;
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("S14")) {
        s14 = m;
      }
    }
    ReferenceExplorer<IntState> ref = new ReferenceExplorer<>(s14.system, s14.bound).run();
    // Two-phase commit with two resource managers: 56 states (as TLC finds), 112 maximal runs, 17 graphs of
    // maximal runs, 69 consistent graphs.
    assertEquals(56, ref.states.size());
    assertEquals(112, ref.maximalRuns);
    assertEquals(17, ref.complete.size());
    assertEquals(69, ref.consistent.size());
    assertEquals(276, ref.runs);
  }
}
