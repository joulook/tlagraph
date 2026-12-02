package tlagraph.tester;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Map;
import org.junit.Test;

/**
 * The membership function of a filter against TLC: for 6 filters and 30 elements (records with matching,
 * differing, missing and ill-typed fields, records given as functions, values that are no records), TLC
 * evaluates the filter on the element, and the filter found in the text must admit every element on which TLC
 * does not answer FALSE.
 */
public class FilterOracleTest {
  /**
   * Runs the comparison in a process of its own and checks its counts: no element refused unless TLC says
   * FALSE, and the numbers of TRUE, FALSE and error outcomes of the fixed table of filters and elements.
   */
  @Test
  public void admitsUnlessTlcSaysFalse() throws Exception {
    String spec = new File(FilterOracleTest.class.getResource("/tester/filter/FilterOracle.tla").getPath()).getPath();
    Map<String, String> r = FineCellsTest.process("filter-oracle:", "tlagraph.tlc.FilterAgainstTlcMain", spec);
    String o = r.get("output");
    assertEquals(o, "0", r.get("exit"));
    assertEquals(o, "6", r.get("filters"));
    assertEquals(o, "30", r.get("elements"));
    assertEquals(o, "0", r.get("unsound"));
    assertEquals(o, "0", r.get("unstable"));
    // The comparison is not empty in any direction: TLC answers TRUE, FALSE and with an error.
    assertEquals(o, "23", r.get("tlcTrue"));
    assertEquals(o, "57", r.get("tlcFalse"));
    assertEquals(o, "100", r.get("tlcError"));
    assertEquals(o, "50", r.get("refused"));
    // The seven elements admitted although TLC says FALSE have a field that holds a model value.
    assertEquals(o, "7", r.get("admittedAlthoughFalse"));
  }
}
