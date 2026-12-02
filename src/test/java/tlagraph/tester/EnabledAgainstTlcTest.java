package tlagraph.tester;

import static org.junit.Assert.fail;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Actions whose result depends on {@code ENABLED} of a sub-action that reaches the current state only through
 * {@code UNCHANGED}, an assignment of the current value, a prime, a subscript, a nested {@code ENABLED}, an
 * {@code INSTANCE} substitution or a lazy value (resources {@code /tester/enabled/}). In each, P writes a value
 * computed from the {@code ENABLED}, Q changes the variable it depends on, R is independent of both. The number
 * of states must be TLC's own ({@code -workers 1}, run separately) with variables as cells and with finer cells,
 * without the optional checks; with {@code --footprints} the footprints must hold.
 */
public class EnabledAgainstTlcTest {

  /** Every specification of the family, with variables as cells and with finer cells; failures are collected. */
  @Test
  public void enabledOfSubActions() throws Exception {
    Object[][] cases = {
      {"E01", 10}, {"E03", 10}, {"E05", 10}, {"E09", 10}, {"E11", 10}, {"E12", 10}, {"E13", 10}, {"E15", 10},
      {"E16", 10}, {"E18", 10}, {"E20", 10}, {"E24", 10}, {"F04", 8}, {"F09", 11}, {"F15", 10}, {"F17", 11},
      {"I01", 10},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      String n = (String) c[0];
      URL u = EnabledAgainstTlcTest.class.getResource("/tester/enabled/" + n + "/" + n + ".tla");
      String spec = new File(u.getPath()).getPath();
      String want = String.valueOf(c[1]);
      for (String[] opts : new String[][] {{}, {"--cells", "fine"}}) {
        List<String> args = new ArrayList<>(List.of("tlagraph.Main", spec, "--bound", "20"));
        args.addAll(List.of(opts));
        Map<String, String> r = FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
        if (!want.equals(r.get("states"))) {
          failures.add(n + " " + List.of(opts) + ": states " + r.get("states") + ", TLC " + want);
        }
        args.addAll(List.of("--footprints", "1000"));
        r = FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
        if (!"0".equals(r.get("footprint.violations"))) {
          failures.add(n + " " + List.of(opts) + ": footprint violations " + r.get("footprint.violations"));
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }
}
