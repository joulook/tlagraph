package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Map;
import org.junit.Test;

/**
 * A protocol with one set of messages read through a filter by the type of a message (by an existential, a set
 * constructor or a guarded universal quantifier), against the same protocol written with one set per type. At
 * every reachable state the steps of the two must have the same read and write maps once the families are
 * written out cell by cell and the cells of the single set are renamed. The families are written out by
 * {@code tlagraph.tlc.StepDumpMain} with rules of its own, so the comparison does not rest on the system's
 * interpretation of its family keys.
 */
public class StepDumpTest {
  /** The path of a specification of the test resources. */
  private static String spec(String name) {
    return new File(StepDumpTest.class.getResource("/specs/" + name + ".tla").getPath()).getPath();
  }

  /** The dump of a specification: the lines printed after {@code step-dump:}. */
  private static String dump(String name, String... options) throws Exception {
    String[] args = new String[options.length + 3];
    args[0] = "tlagraph.tlc.StepDumpMain";
    args[1] = spec(name);
    args[2] = spec(name).replace(".tla", ".cfg");
    System.arraycopy(options, 0, args, 3, options.length);
    Map<String, String> r = FineCellsTest.process("step-dump:", args);
    assertEquals(r.get("output"), "0", r.get("exit"));
    String o = r.get("output");
    return o.substring(o.indexOf("step-dump:"));
  }

  /**
   * With the filter the one-set protocol has, state by state, the steps of the two-set protocol; without the
   * filter it has not (its guard then reads the message of the other type too), which shows that the comparison
   * can fail.
   */
  @Test
  public void oneSetThroughAFilterIsTheTwoSetProtocol() throws Exception {
    String two = dump("FilterTypeSplit");
    assertTrue(two, two.split("\n").length > 40);
    assertEquals(two, dump("FilterType", "filters", "one-set"));
    assertNotEquals(two, dump("FilterType", "one-set"));
    // The guard written as a set constructor and as a guarded universal quantifier.
    assertEquals(two, dump("FilterTypeSet", "filters", "one-set"));
    assertNotEquals(two, dump("FilterTypeSet", "one-set"));
    assertEquals(two, dump("FilterTypeAll", "filters", "one-set"));
    assertNotEquals(two, dump("FilterTypeAll", "one-set"));
  }
}
