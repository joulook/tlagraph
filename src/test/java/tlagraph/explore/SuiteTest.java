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
 * The append-only exploration on the models of the suite, against the numbers of
 * {@code Mazurkiewicz/Tla/Suite.lean} and against the reference enumeration.
 */
public class SuiteTest {

  /** The graphs of the runs of one exploration. */
  private static final class Collect implements AppendExplorer.Visitor<IntState> {
    final tlagraph.rules.RuleSystem sys;

    Collect(tlagraph.rules.RuleSystem sys) {
      this.sys = sys;
    }

    final Set<RunGraph> nodes = new HashSet<>();
    final Set<RunGraph> complete = new HashSet<>();
    long nodeCalls;
    long completeCalls;

    @Override
    public void onNode(IntState s0, List<Step<IntState>> run, IntState state) {
      nodeCalls++;
      nodes.add(RunGraph.of(sys.cells(s0), run));
    }

    @Override
    public void onComplete(IntState s0, List<Step<IntState>> run, IntState state) {
      completeCalls++;
      complete.add(RunGraph.of(sys.cells(s0), run));
    }
  }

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

  /** Two-phase commit with three resource managers against the reference enumeration (some seconds). */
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
    assertEquals(RunGraph.of(init, java.util.List.of(reader, other)), RunGraph.of(init, java.util.List.of(other, reader)));
  }

  @Test
  public void footprintsOfTheSuite() {
    for (Suite.Model m : Suite.models()) {
      FootprintCheck<IntState> fc = new FootprintCheck<>(m.system, 100000).run();
      assertEquals(m.name + ": " + fc.violations, 0, fc.violations.size());
    }
  }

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
