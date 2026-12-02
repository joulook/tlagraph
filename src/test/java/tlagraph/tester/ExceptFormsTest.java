package tlagraph.tester;

import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * {@code EXCEPT} on the forms in which the values of a state are stored (resources {@code /tester/except/}).
 *
 * <p>A state holds every non-empty function on {@code 1..n} as a tuple and every other function, records and the
 * empty function included, as a function with an explicit domain, however the specification built the value. The
 * specifications apply {@code EXCEPT} to such values: on a tuple, a record, a function on strings, a sequence of
 * records, functions of functions and the empty function and sequence; with {@code @}, two updates, two updates
 * of one point, paths of two steps through fields and indices, and arguments outside the domain of several kinds;
 * in an assignment, in a guard, in a value chosen from a set and inside {@code ENABLED}.
 *
 * <p>For every specification: the number of states is TLC's own ({@code -deadlock -continue -workers 1}, run
 * separately) with variables as cells, with finer cells, with witnesses and with filters; with finer cells the
 * reference exploration and the footprint check pass; and {@code tlagraph.tlc.EqualStatesMain} finds one
 * representation for every state and equal steps for equal states, with variables as cells and with finer cells
 * and filters.
 */
public class ExceptFormsTest {

  /** Each specification with TLC's number of distinct states. */
  private static final Object[][] CASES = {
    {"XDeepFieldIndex", 5}, {"XDeepOut", 4}, {"XEmptyNested", 2}, {"XEmptySequenceOut", 4},
    {"XEmptyString", 4}, {"XEmptyTupleKey", 4}, {"XFunctionOut", 4}, {"XNestedPath", 5},
    {"XRecordFieldIndex", 5}, {"XRecordOut", 2}, {"XSequenceNestedOut", 2}, {"XSequenceOfRecords", 5},
    {"XStringFunctionField", 4}, {"XTupleAt", 5}, {"XTupleSamePoint", 4}, {"XTupleTwo", 4},
  };

  /** The modes compared with TLC: variables as cells, finer cells, witnesses and filters. */
  private static final String[][] MODES = {
    {}, {"--cells", "fine"}, {"--cells", "fine", "--witnesses"}, {"--cells", "fine", "--filters"},
  };

  /** The path of the specification {@code /tester/except/<name>/<name>.tla}. */
  static String path(String name) {
    return new File(ExceptFormsTest.class.getResource("/tester/except/" + name + "/" + name + ".tla").getPath())
        .getPath();
  }

  /** The result of {@code tlagraph.Main} on a specification with a bound of 10 and the given options. */
  private static Map<String, String> main(String name, String... options) throws Exception {
    List<String> args = new ArrayList<>(List.of("tlagraph.Main", path(name), "--bound", "10"));
    args.addAll(Arrays.asList(options));
    return FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
  }

  /** Fails with the collected failures, one per line, if there are any. */
  private static void check(List<String> failures) {
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /** In every mode, without the optional checks, the number of states is TLC's. */
  @Test
  public void statesAreTlcs() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      for (String[] mode : MODES) {
        Map<String, String> r = main((String) c[0], mode);
        if (!String.valueOf(c[1]).equals(r.get("states"))) {
          failures.add(c[0] + " " + Arrays.toString(mode) + ": states " + r.get("states") + ", TLC " + c[1] + " "
              + r.get("error"));
        }
      }
    }
    check(failures);
  }

  /** With finer cells, the reference exploration agrees and the footprint check finds no violation. */
  @Test
  public void referenceAndFootprintsAgree() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      Map<String, String> r = main((String) c[0], "--cells", "fine", "--reference", "--footprints", "1000");
      if (!"0".equals(r.get("footprint.violations")) || !"true".equals(r.get("reference.agrees"))) {
        failures.add(c[0] + ": footprint violations " + r.get("footprint.violations") + ", reference agrees "
            + r.get("reference.agrees") + " " + r.get("error"));
      }
    }
    check(failures);
  }

  /**
   * Following every run of up to 6 steps, with variables as cells and with finer cells and filters: every state
   * is held in one representation, and every object found for a state has the same steps.
   */
  @Test
  public void equalStatesHaveEqualSteps() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      String spec = path((String) c[0]);
      for (String[] mode : new String[][] {{}, {"fine", "filters"}}) {
        List<String> args = new ArrayList<>(List.of("tlagraph.tlc.EqualStatesMain", spec,
            spec.replace(".tla", ".cfg"), "6"));
        args.addAll(Arrays.asList(mode));
        Map<String, String> r = FineCellsTest.process("equal-states:", args.toArray(new String[0]));
        if (!"1".equals(r.get("mostRepresentations")) || !"0".equals(r.get("disagreeing"))
            || !"0".equals(r.get("exit"))) {
          failures.add(c[0] + " " + Arrays.toString(mode) + ": representations " + r.get("mostRepresentations")
              + ", disagreeing " + r.get("disagreeing"));
        }
      }
    }
    check(failures);
  }
}
