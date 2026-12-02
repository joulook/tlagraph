package tlagraph.tester;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Map;
import org.junit.Test;

/**
 * The system's interpretation of its family keys against the second interpretation of
 * {@code tlagraph.tlc.FamilyPartitionMain}: on every maximal run of a few small specifications the two must join
 * and separate runs in the same way, and answer alike for every pair of a family key and a cell, with and
 * without witnesses.
 */
public class FamilyPartitionTest {
  /**
   * Runs the comparison on a specification of the test resources and checks that the two interpretations agree
   * on every run and give the expected number of classes of maximal runs.
   *
   * @param name the name of the specification
   * @param runs the number of maximal runs of the specification, or null if it is not checked
   * @param classes the number of complete graphs with filters on
   * @param witnesses whether existentials in actions follow witnesses
   */
  private static void check(String name, String runs, String classes, boolean witnesses) throws Exception {
    String spec = new File(FamilyPartitionTest.class.getResource("/specs/" + name + ".tla").getPath()).getPath();
    Map<String, String> r = witnesses
        ? FineCellsTest.process("family-partition:", "tlagraph.tlc.FamilyPartitionMain", spec,
            spec.replace(".tla", ".cfg"), "witnesses")
        : FineCellsTest.process("family-partition:", "tlagraph.tlc.FamilyPartitionMain", spec,
            spec.replace(".tla", ".cfg"));
    String o = r.get("output");
    assertEquals(o, "0", r.get("exit"));
    assertEquals(o, "0", r.get("mismatches"));
    assertEquals(o, "0", r.get("pointwiseMismatches"));
    org.junit.Assert.assertTrue(o, Long.parseLong(r.get("pairs")) > 0);
    if (runs != null) {
      assertEquals(o, runs, r.get("runs"));
    }
    assertEquals(o, classes, r.get("classesBySystem"));
    assertEquals(o, classes, r.get("classesByRule"));
  }

  /** A guard that is entirely a filter: 18 maximal runs in 2 classes. */
  @Test
  public void guardThatIsAFilter() throws Exception {
    check("FilterWhole", "18", "2", false);
    check("FilterWhole", "18", "2", true);
  }

  /** A guard whose filter is the type of a message only: 18 maximal runs in 3 classes. */
  @Test
  public void guardFilteredByType() throws Exception {
    check("FilterType", "18", "3", false);
    check("FilterType", "18", "3", true);
  }

  /** The same guard written as a set constructor and as a guarded universal quantifier. */
  @Test
  public void guardAsConstructorAndAsUniversal() throws Exception {
    check("FilterTypeSet", "18", "3", false);
    check("FilterTypeAll", "18", "3", false);
  }

  /**
   * The conditions of the protocol with two filters written as set constructors and as guarded universal
   * quantifiers, one of each with a filter on two fields: 5040 maximal runs in 112 classes, as with existentials.
   */
  @Test
  public void twoFieldFiltersInConstructorsAndUniversals() throws Exception {
    check("FilterMixedSet", "5040", "112", false);
    check("FilterMixedAll", "5040", "112", false);
  }

  /**
   * Set constructors in several positions (9240 maximal runs in 337 classes) and universal quantifiers with and
   * without a filter, inside ENABLED and under a prime (25200 maximal runs in 2748 classes): the classes are the
   * complete graphs that the exploration reports for the two specifications.
   */
  @Test
  public void constructorsAndUniversalsAtTheirEdges() throws Exception {
    check("FilterSets", "9240", "337", false);
    check("FilterForalls", "25200", "2748", false);
  }

  /**
   * A filtered set constructor over a set whose form changes when a rejected record is added: 6 maximal runs in
   * 2 classes.
   */
  @Test
  public void constructorOverSeveralFormsOfASet() throws Exception {
    check("FilterSetForms", "6", "2", false);
    check("FilterSetForms", "6", "2", true);
  }

  /**
   * Single-decree Paxos with two acceptors and two ballots, whose records hold model values: 13 classes with
   * witnesses and 62 without.
   */
  @Test
  public void paxos() throws Exception {
    check("Synod", null, "13", true);
    check("Synod", null, "62", false);
  }

  /**
   * Existentials that produce the successors of an action, with filters on one and on two fields, without a
   * filter, beside another disjunct and nested: 3600 maximal runs in 240 classes.
   */
  @Test
  public void existentialsThatProduceSuccessors() throws Exception {
    check("FilterActions", "3600", "240", false);
  }

  /**
   * Two filters, a read of the whole set and a removal of an element that is never present, over one set: 5040
   * maximal runs in 112 classes, the number of complete graphs of the same protocol written with one set for
   * each class of messages.
   */
  @Test
  public void filtersAndWholeReadsOfOneSet() throws Exception {
    check("FilterMixed", "5040", "112", false);
    check("FilterMixed", "5040", "112", true);
  }
}
