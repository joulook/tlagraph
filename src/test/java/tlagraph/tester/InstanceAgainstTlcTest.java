package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Actions of instantiated modules whose declarations are renamed (crossing names, cycles of three), replaced by
 * expressions, instantiated twice with different renamings, through parameters, inside LET, nested, from a
 * module that EXTENDS another, implicitly, and mixed with actions of the main module on the same variables;
 * also a definition overridden in the configuration and an operator named like a variable of another module
 * (resources {@code /tester/instance/}). The number of states and the invariant verdict must be TLC's own
 * ({@code -continue}, run separately) with variables as cells, with finer cells and with witnesses, without the
 * optional checks; then the footprint check must hold.
 */
public class InstanceAgainstTlcTest {

  /** The path of the specification {@code /tester/instance/<n>/<n>.tla}. */
  static String spec(String n) {
    return new File(InstanceAgainstTlcTest.class.getResource("/tester/instance/" + n + "/" + n + ".tla").getPath())
        .getPath();
  }

  /**
   * Every specification of the family in the three cell modes: the state count and the invariant verdict must be
   * TLC's, and, for specifications of at most 2000 states, the footprints must hold.
   */
  @Test
  public void instancesAgainstTlc() throws Exception {
    Object[][] cases = {
      {"Swap", 1726, true}, {"Cycle", 140, true}, {"Param", 88, false}, {"LetInst", 26, true},
      {"Nested", 13, true}, {"Extends", 40, true}, {"Implicit", 88, true}, {"Expr", 142, true},
      {"ExprCross", 35, true}, {"Mixed", 1424, true}, {"C2", 5, false}, {"C3", 5, true}, {"C4", 56, true},
      {"LU", 12, true}, {"LU2", 5, true},
    };
    List<String> failures = new ArrayList<>();
    for (Object[] c : cases) {
      String n = (String) c[0];
      for (String[] mode : new String[][] {{}, {"--cells", "fine"}, {"--cells", "fine", "--witnesses"}}) {
        List<String> args = new ArrayList<>(List.of("tlagraph.Main", spec(n), "--bound", "20"));
        args.addAll(List.of(mode));
        Map<String, String> r = FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
        String what = n + " " + List.of(mode);
        if (!String.valueOf(c[1]).equals(r.get("states"))) {
          failures.add(what + ": states " + r.get("states") + ", TLC " + c[1] + " " + r.get("error"));
        }
        boolean violated = r.get("invariantViolations") != null && !"0".equals(r.get("invariantViolations"));
        if (violated != (Boolean) c[2]) {
          failures.add(what + ": invariant violated " + violated + ", TLC " + c[2]);
        }
        if ((Integer) c[1] <= 2000) {
          args.addAll(List.of("--footprints", "20000"));
          r = FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
          if (!"0".equals(r.get("footprint.violations"))) {
            failures.add(what + ": footprint violations " + r.get("footprint.violations"));
          }
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * The adapter works only with TLC's cache of lazily evaluated values off. If TLC's class for these values was
   * loaded before the adapter could say so, the cache is on for good in that Java machine, and the adapter
   * refuses to give a system; with the switch given on the command line it accepts.
   */
  @Test
  public void refusesWhenTheCacheIsAlreadyOn() throws Exception {
    String spec = spec("TwoUses");
    Map<String, String> on = FineCellsTest.process("preload:", "tlagraph.tester.PreloadMain", spec,
        spec.replace(".tla", ".cfg"));
    assertEquals(on.get("output"), "false", on.get("cacheOffBefore"));
    assertEquals(on.get("output"), "refused", on.get("outcome"));
    Map<String, String> off = FineCellsTest.process("preload:", "-Dtlc2.value.impl.LazyValue.off=true",
        "tlagraph.tester.PreloadMain", spec, spec.replace(".tla", ".cfg"));
    assertEquals(off.get("output"), "true", off.get("cacheOffBefore"));
    assertEquals(off.get("output"), "accepted", off.get("outcome"));
  }

  /**
   * An operator argument used twice ({@code Two(a) == a + a}) depends on the variables of the argument only: the
   * action reads {@code x} and {@code y}, not {@code q}, so it is independent of the action that writes
   * {@code q}, and there is one complete graph, not two. TLC: 4 states.
   */
  @Test
  public void operatorArgumentUsedTwiceReadsOnlyItsVariables() throws Exception {
    Map<String, String> r = FineCellsTest.process("tlagraph:", "tlagraph.Main", spec("TwoUses"), "--bound", "5",
        "--steps");
    String o = r.get("output");
    assertEquals(o, "4", r.get("states"));
    org.junit.Assert.assertTrue(o, o.contains("| R{x=0, y=1} |"));
    assertEquals(o, "1", r.get("completeGraphs"));
  }

  /**
   * The lock engine with lock sets from the text of the actions, on an action of an instantiated module whose
   * declarations are named differently from the variables that replace them: it must run, not stop on the
   * names of the declarations.
   */
  @Test
  public void lockSetsFromTheTextThroughARenamedInstance() throws Exception {
    Map<String, String> r = LockAttackTest.runMain("tlagraph.lock.LockMain", "tlagraph-lock:", spec("LU"), "--bound",
        "20", "--native");
    assertEquals(r.get("output"), "true", r.get("sound"));
    assertEquals(r.get("output"), "true", r.get("complete"));
  }
}
