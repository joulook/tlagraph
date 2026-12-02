package tlagraph.lock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
 * The lock engine on models of the suite: the program of locked sections explored by JMC's TruSt, every
 * execution projected to its successful sections. Checked: every projection is a consistent graph; every
 * complete graph is a projection; the executions JMC runs are exactly the graphs of the program of locked
 * sections, each once, where the graphs of the program are enumerated without JMC; and the number of
 * executions (a property of the encoding).
 *
 * <p>JMC keeps a global runtime, so every model runs in a process of its own.
 */
public class LockEngineTest {

  /**
   * Runs the command line of the lock engine in a JVM started without extra options.
   *
   * @param args the arguments of {@code tlagraph.lock.LockMain}; {@code --report} is added
   * @return the {@code key=value} lines printed after {@code tlagraph-lock:}, plus {@code exit} (the exit status)
   *     and {@code output} (everything printed)
   * @throws Exception if the process cannot be started or is interrupted
   */
  static Map<String, String> run(String... args) throws Exception {
    return runJvm(new String[0], args);
  }

  /**
   * Runs the command line of the lock engine in a JVM started with the given options, with the class path of the
   * tests, and collects what it prints as described for {@link #run}.
   */
  static Map<String, String> runJvm(String[] jvmOptions, String... args) throws Exception {
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    for (String o : jvmOptions) {
      cmd.add(o);
    }
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add("tlagraph.lock.LockMain");
    for (String a : args) {
      cmd.add(a);
    }
    cmd.add("--report");
    cmd.add(new File("target/jmc-report").getAbsolutePath());
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    Map<String, String> out = new HashMap<>();
    StringBuilder all = new StringBuilder();
    boolean result = false;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        all.append(line).append('\n');
        if (line.equals("tlagraph-lock:")) {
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
   * Runs the lock engine with JMC on a model of the suite and checks the result: exit status 0, no JMC error,
   * every projection a consistent graph ({@code sound}), every complete graph a projection ({@code complete}), the
   * given numbers of executions and of distinct projections, every execution recorded, no graph of the program run
   * twice, and the executions exactly the graphs of the program, whose number, enumerated apart from JMC, must also
   * equal {@code executions}.
   *
   * @param model the name of the model in {@link tlagraph.rules.Suite}
   * @param global true for one lock for all cells, false for one lock per cell
   * @param executions the expected number of executions: the number of graphs of the program of sections
   * @param projections the expected number of distinct projections of the executions to successful sections
   */
  private static void check(String model, boolean global, int executions, int projections) throws Exception {
    Map<String, String> r = global ? run("--suite", model, "--global") : run("--suite", model);
    String what = model + (global ? " (global lock)" : "");
    assertEquals(what + "\n" + r.get("output"), "0", r.get("exit"));
    assertEquals(what + ": sound", "true", r.get("sound"));
    assertEquals(what + ": complete", "true", r.get("complete"));
    assertEquals(what + ": executions", String.valueOf(executions), r.get("executions"));
    assertEquals(what + ": projections", String.valueOf(projections), r.get("projections"));
    assertEquals(what + ": JMC error", "null", r.get("jmcError"));
    assertEquals(what + ": executions recorded", String.valueOf(executions), r.get("recorded"));
    assertEquals(what + ": no graph of the program twice", "true", r.get("eachProgramGraphOnce"));
    assertEquals(what + ": graphs of the program, enumerated apart", String.valueOf(executions),
        r.get("programGraphsExpected"));
    assertEquals(what + ": exactly the graphs of the program", "true", r.get("allProgramGraphs"));
  }

  /** Two tokens that disable each other: P then two failures in either order, or Q then two failures. */
  @Test
  public void s1() throws Exception {
    check("S1", false, 4, 2);
  }

  /** Two readers of one cell are ordered by its lock: 6 executions for one graph. */
  @Test
  public void s6() throws Exception {
    check("S6", false, 6, 1);
  }

  /**
   * Model {@code fork}: A uses both cells, B and C one each. Both projections are the two complete graphs; one
   * lock per cell gives 12 executions and one global lock, which also orders B and C, gives 30. The numbers of
   * executions are those of the program of sections, which {@link #check} also compares with the enumeration
   * made apart from JMC.
   */
  @Test
  public void fork() throws Exception {
    check("fork", false, 12, 2);
    check("fork", true, 30, 2);
  }

  /** Three writers of three cells: with a lock per cell nothing is shared, one execution. */
  @Test
  public void independentWriters() throws Exception {
    check("S8w(3)", false, 1, 1);
    check("S8w(3)", true, 90, 1);
  }

  /**
   * JMC names a location by a hash that involves the identity hash of an object. In a JVM whose identity hashes
   * are all equal, distinct cells and locks would become one location: three independent writers would be
   * ordered by one lock (90 executions), and a section taking two locks would wait for itself. The program
   * numbers its cells and locks itself, so the results are those of the ordinary JVM.
   */
  @Test
  public void equalIdentityHashes() throws Exception {
    String[] jvm = {"-XX:+UnlockExperimentalVMOptions", "-XX:hashCode=2"};
    Map<String, String> r = runJvm(jvm, "--suite", "S8w(3)");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("1", r.get("executions"));
    assertEquals("true", r.get("allProgramGraphs"));
    r = runJvm(jvm, "--suite", "S6");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("6", r.get("executions"));
    assertEquals("true", r.get("allProgramGraphs"));
  }

  /**
   * Model {@code S13}, mutual exclusion with a lock variable (two processes, each entering and leaving once): 392
   * executions of the program of sections, equal to the enumeration made apart from JMC, projected to 8 distinct
   * consistent graphs that include both complete graphs.
   */
  @Test
  public void mutualExclusion() throws Exception {
    check("S13", false, 392, 8);
  }

  /**
   * Runs the lock engine on a specification of the test resources with bound 8.
   *
   * @param name the name of the specification, without {@code .tla}, in {@code src/test/resources/specs}
   * @param options further arguments of the command line
   * @return what {@link #run} returns
   */
  private static Map<String, String> spec(String name, String... options) throws Exception {
    File spec = new File(LockEngineTest.class.getResource("/specs/" + name + ".tla").getPath());
    String[] args = new String[options.length + 3];
    args[0] = spec.getPath();
    args[1] = "--bound";
    args[2] = "8";
    System.arraycopy(options, 0, args, 3, options.length);
    return run(args);
  }

  /**
   * Checks the result of the lock engine on a specification: exit status 0, the given numbers of threads, of
   * cells summed over the lock sets of all threads, of executions and of distinct projections, and every
   * comparison true: projections consistent, complete graphs covered, no JMC error, no program graph twice, and
   * exactly the graphs of the program run, whose number, enumerated apart from JMC, must also equal
   * {@code executions}.
   *
   * @param r the result of {@link #spec}
   * @param what the name used in failure messages
   */
  private static void checkSpec(Map<String, String> r, String what, int threads, int lockSetCells, int executions,
      int projections) {
    assertEquals(what + "\n" + r.get("output"), "0", r.get("exit"));
    assertEquals(what + ": threads", String.valueOf(threads), r.get("threads"));
    assertEquals(what + ": cells in lock sets", String.valueOf(lockSetCells), r.get("lockSetCells"));
    assertEquals(what + ": executions", String.valueOf(executions), r.get("executions"));
    assertEquals(what + ": projections", String.valueOf(projections), r.get("projections"));
    assertEquals(what, "true", r.get("sound"));
    assertEquals(what, "true", r.get("complete"));
    assertEquals(what + ": JMC error", "null", r.get("jmcError"));
    assertEquals(what, "true", r.get("eachProgramGraphOnce"));
    assertEquals(what + ": graphs of the program, enumerated apart", String.valueOf(executions),
        r.get("programGraphsExpected"));
    assertEquals(what, "true", r.get("allProgramGraphs"));
  }

  /**
   * TLA+ specifications, with the lock sets taken from the text of the actions and one thread per action
   * instance: no state of the specification is visited to build the program.
   */
  @Test
  public void specificationsWithLockSetsFromTheText() throws Exception {
    checkSpec(spec("Fork"), "Fork", 3, 4, 12, 2);
    checkSpec(spec("S5"), "S5", 2, 5, 6, 2);
    checkSpec(spec("S6"), "S6", 2, 4, 6, 1);
    checkSpec(spec("S8w3"), "S8w3", 3, 3, 1, 1);
    checkSpec(spec("Lazy"), "Lazy", 2, 4, 6, 2);
  }

  /**
   * The same specification with one thread per token and the lock sets from the reachable states: the action Q
   * writes two different maps at different states, so it is two tokens and two threads, and the program has
   * more graphs.
   */
  @Test
  public void specificationWithLockSetsFromTheStates() throws Exception {
    checkSpec(spec("S5", "--lock-sets-from-states"), "S5 (tokens)", 3, 8, 29, 3);
  }

  /**
   * {@code --witnesses} and {@code --filters} refine cells finer than variables: without {@code --fine-cells}
   * the command line refuses them with exit status 64 and prints no result.
   */
  @Test
  public void refinementsNeedFinerCells() throws Exception {
    for (String option : new String[] {"--witnesses", "--filters"}) {
      Map<String, String> r = spec("Fork", "--native", option);
      assertEquals(option + "\n" + r.get("output"), "64", r.get("exit"));
      assertEquals(option, null, r.get("executions"));
    }
  }

  /**
   * The program forms "hold and block" and "await", the detailed counts of {@code --stats} and the two options
   * about the places of acquisitions exist on the engine of this repository only: without {@code --native} they
   * are refused with exit status 64, before anything is explored.
   */
  @Test
  public void programFormsNeedTheNativeEngine() throws Exception {
    for (String form : new String[] {"--hold", "--await", "--stats", "--all-places", "--check-places"}) {
      Map<String, String> r = spec("Fork", form);
      assertEquals(form + "\n" + r.get("output"), "64", r.get("exit"));
      assertEquals(form, null, r.get("executions"));
    }
  }

  /**
   * {@code --stats} adds the lines {@code profile.*} and changes nothing else: on mutual exclusion with hold and
   * block, the executions, the projections and the counts of graphs visited, dropped and revisited are those of
   * the run without it. Every graph dropped as inconsistent was built by placing the write of an acquisition,
   * and no read or write of a data cell had more than one source or place.
   */
  @Test
  public void statsChangeNoResult() throws Exception {
    Map<String, String> plain = run("--suite", "S13", "--native", "--hold");
    Map<String, String> stats = run("--suite", "S13", "--native", "--hold", "--stats");
    assertEquals(stats.get("output"), "0", stats.get("exit"));
    for (String key : new String[] {"executions", "projections", "allProgramGraphs", "native.graphsVisited",
        "native.inconsistentDropped", "native.revisitsConsidered", "native.revisitsTaken", "native.fullGraphs"}) {
      assertEquals(key, plain.get(key), stats.get(key));
    }
    assertEquals("56", stats.get("executions"));
    assertEquals(null, plain.get("profile.maxPending"));
    assertEquals("0", stats.get("profile.droppedOther"));
    assertEquals(Long.parseLong(stats.get("native.inconsistentDropped")),
        Long.parseLong(stats.get("profile.droppedAcquisitions"))
            + Long.parseLong(stats.get("profile.droppedAcquisitionsAfterRevisit")));
    assertEquals("108, with a choice 0", stats.get("profile.dataReads"));
    assertEquals("24, with a choice 0, with reads to revisit 0", stats.get("profile.dataWrites"));
  }

  /**
   * {@code --stats} on a specification, whose sections are evaluated by TLC, in the experimental "await" form:
   * the same executions, projections and counts of graphs as without it, and the evaluations of sections are
   * counted.
   */
  @Test
  public void statsOnASpecificationInTheAwaitForm() throws Exception {
    Map<String, String> plain = spec("Fork", "--native", "--await");
    Map<String, String> stats = spec("Fork", "--native", "--await", "--stats");
    assertEquals(stats.get("output"), "0", stats.get("exit"));
    for (String key : new String[] {"executions", "projections", "native.graphsVisited",
        "native.inconsistentDropped", "native.placesLeftOut", "native.sectionsAbandoned", "native.fullGraphs"}) {
      assertEquals(key, plain.get(key), stats.get(key));
    }
    assertEquals("from the text of the actions", stats.get("lockSets"));
    assertTrue(stats.get("output"), stats.get("profile.sectionEvaluations").matches("[1-9][0-9]* by the .*"));
  }

  /** An action instance with a choice inside has two successors at a state: refused. */
  @Test
  public void choiceInsideAnActionIsRefused() throws Exception {
    Map<String, String> r = spec("Foot");
    assertEquals(r.get("output"), "3", r.get("exit"));
  }

  /**
   * The lock engine with cells finer than variables: the cells and the lock sets come from the reachable states,
   * and a use of a whole set locks the presence of every element some reachable state has. Hold and block on
   * the engine of this repository. Checked for both specifications: every projection is a consistent graph,
   * every complete graph is a projection, and no program graph is reported twice. For the first also: the
   * program graphs are exactly those of the separate enumeration. For two-phase commit that enumeration is
   * beyond its limit, so that all program graphs are found is not checked there.
   */
  @Test
  public void finerCells() throws Exception {
    Map<String, String> r = spec("FineInside", "--fine-cells", "--native", "--hold");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("from the reachable states, cells finer than variables", r.get("lockSets"));
    assertEquals("66", r.get("executions"));
    assertEquals("66", r.get("programGraphsExpected"));
    assertEquals("true", r.get("allProgramGraphs"));
    assertEquals("true", r.get("eachProgramGraphOnce"));
    assertEquals("true", r.get("sound"));
    assertEquals("true", r.get("complete"));
    Map<String, String> tp = spec("Commit2", "--fine-cells", "--native", "--hold");
    assertEquals(tp.get("output"), "0", tp.get("exit"));
    assertEquals("true", tp.get("sound"));
    assertEquals("true", tp.get("complete"));
    assertEquals("true", tp.get("eachProgramGraphOnce"));
    assertEquals("12", tp.get("threads"));
    assertEquals("15780", tp.get("executions"));
    assertEquals("unknown", tp.get("allProgramGraphs"));
  }

  /**
   * The lock engine with finer cells and a set read through a filter: the guard that reads only the messages
   * of one type locks only their presence cells. Hold and block and release before block, on the engine of this
   * repository: the program graphs are exactly those of the separate enumeration, each once, and the complete
   * graphs of the specification are all found.
   */
  @Test
  public void finerCellsWithAFilter() throws Exception {
    for (String form : new String[] {"--hold", "--no-hold"}) {
      Map<String, String> r = form.equals("--hold")
          ? spec("FilterType", "--fine-cells", "--filters", "--native", "--hold")
          : spec("FilterType", "--fine-cells", "--filters", "--native");
      assertEquals(form + "\n" + r.get("output"), "0", r.get("exit"));
      assertEquals(form, "true", r.get("sound"));
      assertEquals(form, "true", r.get("complete"));
      assertEquals(form, "true", r.get("eachProgramGraphOnce"));
      assertEquals(form, "true", r.get("allProgramGraphs"));
      assertEquals(form, form.equals("--hold") ? "16" : "24", r.get("executions"));
    }
  }
}
