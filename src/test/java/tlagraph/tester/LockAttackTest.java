package tlagraph.tester;

import static org.junit.Assert.assertEquals;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * The lock engine on random systems and specifications, against the independent count of
 * {@link LockAttackMain}: JMC runs exactly one execution per execution graph of the program of locked sections,
 * the projections are exactly the runs of the section-level simulation, every projection is the graph of a run,
 * and every complete graph is a projection. The seeds are {@code -Dtester.lockSeeds=a..b} (default 1..12).
 */
public class LockAttackTest {

  /** Runs {@link LockAttackMain} with the given arguments in a new process and returns its result block. */
  static Map<String, String> run(String... args) throws Exception {
    return runMain("tlagraph.tester.LockAttackMain", "result:", args);
  }

  /**
   * Runs a main class in a new JVM with the test class path, appends the report directory
   * {@code target/jmc-report} (after {@code --report} for {@code tlagraph.lock.LockMain}), and parses the
   * {@code key=value} lines printed after the line {@code marker}.
   *
   * @return the parsed values, plus {@code exit} (the exit code) and {@code output} (everything printed)
   */
  static Map<String, String> runMain(String main, String marker, String... args) throws Exception {
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    cmd.add("-Xmx1g");
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add(main);
    for (String a : args) {
      cmd.add(a);
    }
    if (main.equals("tlagraph.lock.LockMain")) {
      cmd.add("--report");
    }
    cmd.add(new File("target/jmc-report").getAbsolutePath());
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

  /**
   * Runs {@link LockAttackMain} and asserts its result: a skipped system passes, a system with several initial
   * states must be refused, and otherwise the engine must report no error and no limit, and its threads,
   * executions and projections must be the expected ones.
   */
  static void check(String... args) throws Exception {
    Map<String, String> r = run(args);
    String what = String.join(" ", args) + "\n" + r.get("output");
    assertEquals(what, "0", r.get("exit"));
    if (r.containsKey("skip")) {
      return;
    }
    if (r.containsKey("multipleInitRefused")) {
      assertEquals(what, "true", r.get("multipleInitRefused"));
      return;
    }
    assertEquals(what, "null", r.get("jmcError"));
    assertEquals(what, "false", r.get("limitReached"));
    assertEquals(what, r.get("expectedThreads"), r.get("threads"));
    assertEquals(what, r.get("expectedExecutions"), r.get("executions"));
    assertEquals(what, "true", r.get("sameProjections"));
    assertEquals(what, "0", r.get("projectionsNotRuns"));
    assertEquals(what, "0", r.get("completeGraphsMissing"));
  }

  /** Table and tree systems for each seed with lock sets from footprints, and two systems with global locks. */
  @Test
  public void randomSystems() throws Exception {
    String[] range = System.getProperty("tester.lockSeeds", "1..12").split("\\.\\.");
    for (long seed = Long.parseLong(range[0]); seed <= Long.parseLong(range[1]); seed++) {
      check("table", String.valueOf(seed), "per-cell");
      check("tree", String.valueOf(seed), "per-cell");
    }
    check("table", "2", "global");
    check("tree", "3", "global");
  }

  /** S1 has 4 executions: a limit of 3 cuts the exploration, and LockMain must not call it complete. */
  @Test
  public void limitBelowTheCountIsReported() throws Exception {
    Map<String, String> r =
        runMain("tlagraph.lock.LockMain", "tlagraph-lock:", "--suite", "S1", "--max-executions", "3");
    assertEquals(r.get("output"), "3", r.get("executions"));
    assertEquals(r.get("output"), "true", r.get("limitReached"));
    assertEquals(r.get("output"), "false", r.get("complete"));
  }

  /** Three specifications whose actions use an existential, an ENABLED guard and ENABLED with UNCHANGED. */
  @Test
  public void specifications() throws Exception {
    for (String s : new String[] {"t4/NestedExists/NestedExists", "t4/EnabledGuard/EnabledGuard", "EnF"}) {
      check("tla", new File(LockAttackTest.class.getResource("/tester/" + s + ".tla").getPath()).getPath(),
          "per-cell");
    }
  }
}
