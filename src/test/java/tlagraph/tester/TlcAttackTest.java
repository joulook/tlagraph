package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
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
 * Specifications against TLC. Every expected number of states is TLC's own ("N distinct states found",
 * tla2tools 2026.11.28-40a7882, {@code -deadlock -workers 1}), run in another process.
 *
 * <p>Each test states what TLC finds on the same files.
 */
public class TlcAttackTest {

  /** Runs {@code tlagraph.Main} on a resource {@code /tester/<path>.tla}. */
  static Map<String, String> run(String path, String... options) throws Exception {
    URL u = TlcAttackTest.class.getResource("/tester/" + path + ".tla");
    assertNotNull(path, u);
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add("tlagraph.Main");
    cmd.add(new File(u.getPath()).getPath());
    for (String o : options) {
      cmd.add(o);
    }
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    Map<String, String> out = new HashMap<>();
    StringBuilder all = new StringBuilder();
    boolean result = false;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        all.append(line).append('\n');
        if (line.equals("tlagraph:")) {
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

  /** tlagraph must find TLC's number of states, no footprint violation, and agree with its reference. */
  static void sameAsTlc(String path, long tlcStates) throws Exception {
    Map<String, String> r = run(path, "--bound", "40", "--reference", "--footprints", "20000");
    String o = r.get("output");
    // the specifications end in deadlocks: 11, as TLC, unless the configuration turns the check off
    org.junit.Assert.assertTrue(path + ": exit\n" + o, r.get("exit").equals("0") || r.get("exit").equals("11"));
    assertEquals(path + ": states (TLC: " + tlcStates + ")\n" + o, String.valueOf(tlcStates), r.get("states"));
    assertEquals(path + ": footprint violations\n" + o, "0", r.get("footprint.violations"));
    assertEquals(path + ": reference agrees\n" + o, "true", r.get("reference.agrees"));
  }

  // ---------------------------------------------------------------------------------------------- lazy values

  /**
   * A function constructor is evaluated by TLC on a copy of the current state ({@code FcnLambdaValue} keeps
   * {@code s0.copy()}); its read of {@code y} must be recorded, or B;A is pruned and the state x = [1 |-> 1],
   * y = 1 with its invariant violation is lost. TLC: 3 states, Inv violated.
   */
  @Test
  public void lazyFunctionKeepsInvariantViolation() throws Exception {
    Map<String, String> r = run("LazyInv", "--bound", "10");
    assertEquals(r.get("output"), "3", r.get("states"));
    assertNotEquals(r.get("output"), "0", r.get("invariantViolations"));
  }

  /** A lambda applied at once: x' = [i \in {1} |-> y][1]. TLC: 9 states. */
  @Test
  public void lambdaApplicationRecordsRead() throws Exception {
    sameAsTlc("LamApp", 9);
  }

  /** A read inside a recursive function definition f[n \in 0..5] == ... y .... TLC: 9 states. */
  @Test
  public void recursiveFunctionRecordsRead() throws Exception {
    sameAsTlc("RecFcnState", 9);
  }

  /** A read inside a set of functions with a predicate stored in a variable. TLC: 9 states. */
  @Test
  public void setOfFunctionsPredicateRecordsRead() throws Exception {
    sameAsTlc("SetOfFcnsPred", 9);
  }

  /**
   * The read map of one token at one state must not depend on the path to the state (y last bound by Init, or
   * framed by C): no footprint violation.
   */
  @Test
  public void readMapDoesNotDependOnPath() throws Exception {
    Map<String, String> r = run("PathDep", "--bound", "10", "--footprints", "100");
    assertEquals(r.get("output"), "0", r.get("footprint.violations"));
  }

  /**
   * 0..1 and {0, 1} are one value for TLC: one state, and the step is a stutter, not an event.
   */
  @Test
  public void intervalAndEnumeratedSetAreOneState() throws Exception {
    Map<String, String> r = run("Interval", "--bound", "10");
    assertEquals(r.get("output"), "1", r.get("states"));
    assertEquals(r.get("output"), "1", r.get("consistentGraphs"));
  }

  /**
   * A value TLC cannot enumerate ({v \in Nat : v = y}) cannot be a state: TLC stops with an error, and so must
   * tlagraph (rather than compare such values by their syntactic text).
   */
  @Test
  public void nonEnumerableValueIsRefused() throws Exception {
    Map<String, String> r = run("SetPredNat", "--bound", "10");
    assertNotEquals("tlagraph should refuse a state TLC cannot fingerprint\n" + r.get("output"), "0",
        r.get("exit"));
  }

  /**
   * A writes 0..1, B writes {0, 1}. For TLC both are stutters (1 state); if they were told apart they would
   * alternate forever and the exploration would exceed any bound.
   */
  @Test
  public void equalValuesWithDifferentFormsDoNotAlternate() throws Exception {
    Map<String, String> r = run("Flip", "--bound", "50");
    assertEquals(r.get("output"), "1", r.get("states"));
  }

  /**
   * A run of 10000 steps (x counts to N = 10000; TLC: 10001 states) with the default thread stack.
   */
  @Test
  public void deepRunWithDefaultStack() throws Exception {
    Map<String, String> r = run("Deep", "--bound", "100000");
    assertEquals(r.get("output").substring(0, Math.min(2000, r.get("output").length())), "10001",
        r.get("states"));
  }

  /**
   * A configuration that substitutes a definition for a constant ({@code CONSTANT G <- MyG}, as Toolbox-generated
   * MC.cfg files do). TLC evaluates the definition while it builds its tool. TLC: 3 states.
   */
  @Test
  public void constantSubstitution() throws Exception {
    Map<String, String> r = run("Npe", "--bound", "10");
    assertEquals(r.get("output"), "3", r.get("states"));
  }

  // ------------------------------------------------------------------------------- successors and frames

  /**
   * One action instance with two successors: the first is produced before y is read, so its read map is empty.
   * One read set shared by the successors of an evaluation would give the first one R{y=0}.
   */
  @Test
  public void readMapIsTakenWhenTheSuccessorIsProduced() throws Exception {
    Map<String, String> r = run("FirstBranch", "--steps", "--bound", "5");
    String o = r.get("output");
    org.junit.Assert.assertTrue(o, o.contains("step: 000:A {x=1} | R{} | W{x=1}"));
    org.junit.Assert.assertTrue(o, o.contains("step: 000:A {x=2} | R{y=0} | W{x=2}"));
  }

  /** A state with only a stuttering successor is not a deadlock (TLC: 2 states, no deadlock). */
  @Test
  public void stutteringIsNotADeadlock() throws Exception {
    Map<String, String> r = run("StutterEnd", "--bound", "5");
    assertEquals(r.get("output"), "2", r.get("states"));
    assertEquals(r.get("output"), "0", r.get("deadlocks"));
  }

  /**
   * ENABLED B, where B frames q with UNCHANGED, does not depend on q here, but it would if B went on to use q'
   * (TLC keeps the successor of an ENABLED in a state whose lookups cannot be recorded). So the UNCHANGED inside
   * ENABLED is taken as a read of q: C (which asks ENABLED B and writes w) and D (which writes q) are
   * dependent, and there are two complete graphs where one would do. Sound, not minimal.
   */
  @Test
  public void unchangedInsideEnabledIsARead() throws Exception {
    Map<String, String> r = run("EnF", "--steps", "--bound", "5");
    String o = r.get("output");
    org.junit.Assert.assertTrue(o, o.contains("step: 000:C {w=1} | R{q=0, w=0} | W{w=1}"));
    assertEquals(o, "2", r.get("completeGraphs"));
  }

  /** The specifications of {@code /tester/t4/}, one construct of TLA+ each, against TLC's state counts. */
  @Test
  public void constructsAgreeWithTlc() throws Exception {
    Object[][] cases = {
      {"Box", 8}, {"CaseGuard", 8}, {"ChooseState", 5}, {"Consts", 9}, {"EnabledGuard", 8},
      {"EnabledPrimed", 6}, {"FramePrimed", 9}, {"HigherOrder", 9}, {"IfAction", 8}, {"Instance", 9},
      {"InstanceExpr", 12}, {"LetTop", 6}, {"LetTwice", 6}, {"NestedDisj", 12}, {"NestedExists", 9},
      {"ParamInstance", 9}, {"PermsSort", 8}, {"PrintAssert", 9}, {"QuantBound", 6}, {"QuantBoundOp", 6},
      {"RecOpState", 9}, {"RecSeq", 19}, {"SeqOps", 25}, {"SetOfFcnRead", 6}, {"TwoFrames", 6},
      {"UnchangedAfterWrite", 9}, {"UnchangedFcnOfVar", 6}, {"UnchangedOp", 18}, {"UnchangedSum", 9},
      {"XinS", 9}, {"UnchangedWritten", 4},
    };
    for (Object[] c : cases) {
      String n = (String) c[0];
      sameAsTlc("t4/" + n + "/" + n, ((Integer) c[1]).longValue());
    }
  }
}
