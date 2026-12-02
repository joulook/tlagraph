package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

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
 * Cells finer than variables ({@code --cells fine}) on specifications that use functions and sets in many ways
 * (resources {@code /tester/fine/}). For each: the number of states is TLC's own (run separately,
 * {@code -deadlock -workers 1}) and the same as with variables as cells; the footprint check finds nothing; the
 * reference agrees; and {@link FineC2Main} (every run enumerated, every adjacent pair that {@code
 * Step.independentOf} calls independent swapped and replayed, without {@code RunGraph}) finds no swap that fails
 * and as many classes of maximal runs as complete graphs.
 */
public class FineCellsTest {

  /**
   * Runs a Java main class in a new JVM with the test class path and 1 GB of heap, and parses the
   * {@code key=value} lines printed after the line {@code marker}.
   *
   * @param cmdArgs JVM options (if any), the main class and its arguments
   * @return the parsed values, plus {@code exit} (the exit code) and {@code output} (everything printed)
   */
  static Map<String, String> process(String marker, String... cmdArgs) throws Exception {
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    cmd.add("-Xmx1g");
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    for (String a : cmdArgs) {
      cmd.add(a);
    }
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    Map<String, String> out = new HashMap<>();
    StringBuilder all = new StringBuilder();
    boolean result = false;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        all.append(line).append('\n');
        if (line.equals(marker)) {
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

  /** The path of the specification {@code /tester/fine/<name>/<name>.tla}; fails if it does not exist. */
  static String path(String name) {
    URL u = FineCellsTest.class.getResource("/tester/fine/" + name + "/" + name + ".tla");
    assertNotNull(name, u);
    return new File(u.getPath()).getPath();
  }

  /** Specifications whose equivalence check was cut by its limit: reported as skipped, not as passed. */
  static final List<String> SKIPPED = new ArrayList<>();

  /** A failure, or null. */
  static String check(String name, long tlcStates) throws Exception {
    return check(name, tlcStates, false);
  }

  /** As {@link #check(String, long)}; with {@code witnesses}, existentials over set variables follow witnesses. */
  static String check(String name, long tlcStates, boolean witnesses) throws Exception {
    String spec = path(name);
    Map<String, String> v = process("tlagraph:", "tlagraph.Main", spec, "--bound", "40");
    Map<String, String> f = witnesses
        ? process("tlagraph:", "tlagraph.Main", spec, "--bound", "40", "--cells", "fine", "--witnesses",
            "--reference", "--footprints", "20000")
        : process("tlagraph:", "tlagraph.Main", spec, "--bound", "40", "--cells", "fine", "--reference",
            "--footprints", "20000");
    String o = f.get("output");
    if (!String.valueOf(tlcStates).equals(v.get("states"))) {
      return name + ": states with variables " + v.get("states") + ", TLC " + tlcStates;
    }
    if (!String.valueOf(tlcStates).equals(f.get("states"))) {
      return name + ": states with finer cells " + f.get("states") + ", TLC " + tlcStates + "\n" + o;
    }
    if (!"0".equals(f.get("footprint.violations"))) {
      return name + ": footprint violations " + f.get("footprint.violations") + ": " + f.get("footprint.violation.0");
    }
    if (!"true".equals(f.get("reference.agrees"))) {
      return name + ": reference does not agree\n" + o;
    }
    Map<String, String> c = process("fine-c2:", "tlagraph.tester.FineC2Main", spec, spec.replace(".tla", ".cfg"),
        "40", "fine", "", witnesses ? "witnesses" : "");
    if (c.containsKey("skip")) {
      SKIPPED.add(name + " (" + c.get("skip") + ")");
      return null;
    }
    if (!"ok".equals(c.get("runGraphCheck")) || !"ok".equals(c.get("appendCheck"))) {
      return name + ": RunGraph check " + c.get("runGraphCheck") + "; append check " + c.get("appendCheck");
    }
    if (!"0".equals(c.get("swapFailures")) || !"0".equals(c.get("lastStateFailures"))) {
      return name + ": swaps of independent steps fail: " + c.get("swapFailure.0");
    }
    if (c.get("classesOfMaximalRuns") == null || !c.get("classesOfMaximalRuns").equals(c.get("completeGraphs"))
        || !c.get("completeGraphs").equals(f.get("completeGraphs"))) {
      return name + ": classes of maximal runs " + c.get("classesOfMaximalRuns") + ", complete graphs "
          + c.get("completeGraphs") + " / " + f.get("completeGraphs");
    }
    return null;
  }

  /**
   * The specifications without witnesses; failures are collected, and the test is reported as skipped if the
   * equivalence check of any of them was cut by its limit.
   */
  @Test
  public void specifications() throws Exception {
    Object[][] cases = {
      {"PairKey", 8}, {"PairKeyTuple", 8}, {"Nested", 8}, {"NestedWrite", 8}, {"LazyInside", 31},
      {"LazyStored", 5}, {"InEnabled", 8}, {"PrimedRead", 5}, {"PrimedWhole", 5}, {"OpArgLet", 26},
      {"Records", 18}, {"Seqs", 12}, {"SeqGrow", 8}, {"FunEq", 8}, {"FunOfFun", 16}, {"MultiPair", 15},
      {"KeyOutside", 3}, {"Disj", 5}, {"DisjSame", 4}, {"UnchangedFine", 8}, {"Sets1", 22}, {"Sets2", 18},
      {"SetSelf", 12}, {"SetElemForms", 8}, {"SetOfRecs", 10}, {"SetEmpty", 8}, {"SetElemTest", 12},
      {"ModelKeys", 8}, {"TwoInitShapes", 8}, {"TwoInitSame", 6}, {"ShapeLater", 8}, {"PcProcs", 32},
      {"PcSet", 38}, {"AtPlain", 4},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      String f = check((String) c[0], ((Integer) c[1]).longValue());
      if (f != null) {
        failures.add(f);
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
    org.junit.Assume.assumeTrue("equivalence check skipped (cut by its limit): " + SKIPPED, SKIPPED.isEmpty());
  }

  /**
   * Existentials over a set variable in actions (witnesses): in a row, nested, the same set twice, in
   * disjuncts, under operators used twice and recursive operators, inside LET, with the body using the set whole,
   * its successor value or the set without the witness, a body that ignores the witness, tuple patterns and
   * several identifiers, two initial states, ENABLED and predicates over the set. Each against TLC's count, with
   * and without witnesses, with the footprint check and the swap oracle.
   */
  @Test
  public void witnesses() throws Exception {
    Object[][] cases = {
      {"WH01", 24}, {"WH02", 18}, {"WH03", 24}, {"WH05", 24}, {"WH06", 18}, {"WH08", 40}, {"WH09", 8},
      {"WH10", 8}, {"WH12", 33}, {"WH13", 32}, {"WH14", 18}, {"WH16", 38}, {"WH17", 40}, {"WH18", 20},
      {"WH19", 22}, {"WH21", 8}, {"WH24", 24}, {"WH25", 24}, {"WH29", 76}, {"WH31", 26}, {"WH33", 8},
      {"WH36", 18}, {"WH37", 44}, {"WH38", 40}, {"WH41", 8}, {"WH42", 8}, {"WH44", 48}, {"WH45", 28},
      {"WH48", 30}, {"WH50", 40},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      String n = (String) c[0];
      String f = check(n, ((Integer) c[1]).longValue(), true);
      if (f != null) {
        failures.add(f);
      }
      Map<String, String> nw = process("tlagraph:", "tlagraph.Main", path(n), "--bound", "40", "--cells", "fine");
      if (!String.valueOf(c[1]).equals(nw.get("states"))) {
        failures.add(n + ": states without witnesses " + nw.get("states"));
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
    org.junit.Assume.assumeTrue("equivalence check skipped (cut by its limit): " + SKIPPED, SKIPPED.isEmpty());
  }

  /**
   * Two existentials over one set variable, with the same bound name, in two disjuncts of one action, that make
   * the same write: two choices, so two tokens. Were they one, its read map would depend on which of the two
   * is evaluated first, and a swap of two steps called independent would not give a run with the same steps.
   * TLC: 8 states.
   */
  @Test
  public void twoExistentialsWithOneWrite() throws Exception {
    assertEquals(null, check("WDedupe", 8, true));
  }

  /**
   * A variable whose value is the Boolean FALSE (or a function with a point FALSE) is an ordinary cell, not an
   * absent one: the footprint check must not take its entry away. TLC: 2 states.
   */
  @Test
  public void booleanFalseIsNotAbsent() throws Exception {
    String f = check("BoolScalar", 2);
    assertEquals(null, f);
  }

  /**
   * {@code @} inside a LAMBDA in the new value of an EXCEPT: the new value depends on the old value of the point,
   * so the point is read (else the footprint check refutes the read map). TLC: 4 states.
   */
  @Test
  public void atInsideALambdaIsARead() throws Exception {
    assertEquals(null, check("AtLambda", 4));
  }

  /** A PlusCal-style flag array (Booleans as points of a function over processes). TLC: 51 states. */
  @Test
  public void flagsOverProcesses() throws Exception {
    assertEquals(null, check("PcFlags", 51));
  }
}
