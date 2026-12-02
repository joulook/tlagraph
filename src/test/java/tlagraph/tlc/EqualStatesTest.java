package tlagraph.tlc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Equal states have equal steps, however their values were built: {@link EqualStatesMain} on specifications
 * that build one value in several forms, following every run of up to 12 steps. TLC keeps global tables, so
 * every check is a process of its own.
 */
public class EqualStatesTest {

  /**
   * Runs {@link EqualStatesMain} on a specification of the test resources.
   *
   * @param name the name of the specification, without {@code .tla}, in {@code src/test/resources/specs}
   * @param modes the modes of the system: {@code fine}, {@code witnesses}, {@code filters}
   * @return the {@code key=value} lines printed after {@code equal-states:}, plus {@code exit} (the exit status)
   *     and {@code output} (everything printed)
   * @throws Exception if the process cannot be started or is interrupted
   */
  static Map<String, String> check(String name, String... modes) throws Exception {
    URL u = EqualStatesTest.class.getResource("/specs/" + name + ".tla");
    assertNotNull(name, u);
    File spec = new File(u.getPath());
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add("tlagraph.tlc.EqualStatesMain");
    cmd.add(spec.getPath());
    cmd.add(new File(spec.getParentFile(), name + ".cfg").getPath());
    cmd.add("12");
    for (String m : modes) {
      cmd.add(m);
    }
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    Map<String, String> out = new HashMap<>();
    StringBuilder all = new StringBuilder();
    boolean result = false;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        all.append(line).append('\n');
        if (line.equals("equal-states:")) {
          result = true;
        } else if (result) {
          int i = line.indexOf('=');
          if (i > 0) {
            out.put(line.substring(0, i), line.substring(i + 1));
          }
        }
      }
    }
    out.put("exit", String.valueOf(p.waitFor()));
    out.put("output", all.toString());
    return out;
  }

  /**
   * Checks one specification in one mode: the given number of states, no state whose objects disagree on its
   * steps, no state at which the evaluation of the steps fails, and one representation for every state.
   */
  private static void agree(String name, String states, String... modes) throws Exception {
    Map<String, String> r = check(name, modes);
    String what = name + " " + String.join(" ", modes) + "\n" + r.get("output");
    assertEquals(what, "0", r.get("exit"));
    assertEquals(what, states, r.get("states"));
    assertEquals(what, "0", r.get("disagreeing"));
    assertEquals(what, "0", r.get("failed"));
    assertEquals(what, "1", r.get("mostRepresentations"));
  }

  /**
   * A set assigned as an enumeration and as a set of records, and extended by a union with either form
   * ({@code SetForms}, the 26 states that TLC finds): a set constructor over it reads the same in every case.
   */
  @Test
  public void oneSetInSeveralForms() throws Exception {
    agree("SetForms", "26");
    agree("SetForms", "26", "fine");
    agree("SetForms", "26", "fine", "witnesses");
    agree("SetForms", "26", "fine", "filters");
  }

  /**
   * A set read through a filter by a set constructor, after a record that the filter rejects was added by a
   * union with a set of records ({@code FilterSetForms}, the 8 states that TLC finds).
   */
  @Test
  public void filteredConstructorOverSeveralForms() throws Exception {
    agree("FilterSetForms", "8", "fine", "filters");
    agree("FilterSetForms", "8", "fine", "filters", "witnesses");
  }

  /**
   * The same set stored in a field of a record and as a value of a function ({@code SetFormsNested}, the 18
   * states that TLC finds).
   */
  @Test
  public void setsInsideOtherValues() throws Exception {
    agree("SetFormsNested", "18");
    agree("SetFormsNested", "18", "fine");
  }
  /**
   * A function built as a tuple, on an interval and on an enumerated set ({@code FunctionForms}, the 10 states
   * that TLC finds), and a record built as a record and as a function on strings ({@code RecordForms}, 9
   * states).
   */
  @Test
  public void functionsAndRecordsInSeveralForms() throws Exception {
    agree("FunctionForms", "10");
    agree("FunctionForms", "10", "fine");
    agree("RecordForms", "9");
    agree("RecordForms", "9", "fine");
  }

  /**
   * A pair built as a tuple and as a function, as an element of a set and as an argument of a function, and
   * matched by a pair of bound identifiers ({@code TupleForms}, the 7 states that TLC finds): the evaluation
   * succeeds and gives the same steps for every form.
   */
  @Test
  public void pairsInSeveralForms() throws Exception {
    agree("TupleForms", "7");
    agree("TupleForms", "7", "fine");
  }
  /**
   * EXCEPT with an argument of another kind than the arguments of the function ({@code ExceptForms}, 5 states),
   * and equality between a function on a string and a pair ({@code CompareForms}, 2 states): TLC evaluates both
   * on the functions as the specifications write them, and so does the system on the forms it stores.
   */
  @Test
  public void lookupsAndComparisonsAcrossForms() throws Exception {
    agree("ExceptForms", "5");
    agree("ExceptForms", "5", "fine");
    agree("CompareForms", "2");
    agree("CompareForms", "2", "fine");
  }
}
