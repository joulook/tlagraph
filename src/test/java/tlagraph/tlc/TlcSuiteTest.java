package tlagraph.tlc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/**
 * Models of the suite written in TLA+ and read through TLC, against their expected numbers of graphs; the
 * expected numbers of states are those TLC finds, and the expected numbers of maximal runs come from an
 * enumeration of the runs made apart from this code.
 *
 * <p>TLC keeps global tables, so every specification is explored in a process of its own, through the command
 * line {@code tlagraph.Main}.
 */
public class TlcSuiteTest {

  /** Runs {@code tlagraph.Main} on a specification of the test resources and returns what it printed. */
  static Map<String, String> run(String name, String... options) throws Exception {
    URL u = TlcSuiteTest.class.getResource("/specs/" + name + ".tla");
    assertNotNull(name, u);
    File spec = new File(u.getPath());
    java.util.List<String> cmd = new java.util.ArrayList<>();
    cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add("tlagraph.Main");
    cmd.add(spec.getPath());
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

  /**
   * Runs a specification with the reference enumeration and the footprint check and compares the result with the
   * expected numbers. Also required: exit status 0, the longest run exactly as long as the bound, agreement with
   * the reference enumeration and no footprint violation.
   *
   * @param name the name of the specification in the test resources
   * @param bound the bound on the length of runs, which must be reached
   * @param sem the expected number of complete graphs
   * @param valid the expected number of consistent graphs
   * @param states the expected number of states, as TLC finds
   * @param maximalRuns the expected number of maximal runs (interleavings) of the reference enumeration
   */
  private static void check(String name, int bound, long sem, long valid, long states, long maximalRuns)
      throws Exception {
    Map<String, String> r = run(name, "--bound", String.valueOf(bound), "--reference", "--footprints", "10000");
    assertEquals(name + ": exit\n" + r.get("output"), "0", r.get("exit"));
    assertEquals(name + ": graphs of the semantics", String.valueOf(sem), r.get("completeGraphs"));
    assertEquals(name + ": consistent graphs", String.valueOf(valid), r.get("consistentGraphs"));
    assertEquals(name + ": states", String.valueOf(states), r.get("states"));
    assertEquals(name + ": bound", String.valueOf(bound), r.get("maxLength"));
    assertEquals(name + ": maximal runs", String.valueOf(maximalRuns), r.get("reference.maximalRuns"));
    assertEquals(name + ": agrees with the reference", "true", r.get("reference.agrees"));
    assertEquals(name + ": footprints\n" + r.get("output"), "0", r.get("footprint.violations"));
  }

  /**
   * {@code S1.tla}, two actions that disable each other: 3 states, 2 maximal runs (P or Q), 2 complete and 3
   * consistent graphs, the numbers of the model {@code S1} of {@link tlagraph.rules.Suite}.
   */
  @Test
  public void s1() throws Exception {
    check("S1", 1, 2, 3, 3, 2);
  }

  /**
   * {@code S4.tla}, two writes of different values to one variable: 5 states, 2 maximal runs, and 2 complete and 5
   * consistent graphs (the two orders differ), the numbers of the model {@code S4} of the suite.
   */
  @Test
  public void s4() throws Exception {
    check("S4", 2, 2, 5, 5, 2);
  }

  /**
   * {@code S5.tla}, an increment of {@code x} and a copy of {@code x}: 5 states, 2 maximal runs, and 2 complete
   * and 5 consistent graphs (the copy reads what the increment writes), the numbers of the model {@code S5} of the
   * suite.
   */
  @Test
  public void s5() throws Exception {
    check("S5", 2, 2, 5, 5, 2);
  }

  /**
   * {@code S6.tla}, two actions that only read a common variable: 4 states, 2 maximal runs, and 1 complete and 4
   * consistent graphs (the actions are independent), the numbers of the model {@code S6} of the suite.
   */
  @Test
  public void s6() throws Exception {
    check("S6", 2, 1, 4, 4, 2);
  }

  /**
   * {@code S9.tla}, an action enabled by the other: 3 states, 1 maximal run (Q then P), and 1 complete and 3
   * consistent graphs, the numbers of the model {@code S9} of the suite.
   */
  @Test
  public void s9() throws Exception {
    check("S9", 2, 1, 3, 3, 1);
  }

  /**
   * {@code S13.tla}, mutual exclusion with a lock variable: 8 states, 2 maximal runs (either process first), and
   * 2 complete and 9 consistent graphs, the numbers of the model {@code S13} of the suite (the two complete
   * graphs end in the same state, hence 9 graphs for 8 states).
   */
  @Test
  public void s13() throws Exception {
    check("S13", 4, 2, 9, 8, 2);
  }

  /**
   * {@code Fork.tla}, one action on two variables against two independent actions on one each: 5 states, 3
   * maximal runs (A; B then C; C then B), and 2 complete and 5 consistent graphs, the numbers of the model
   * {@code fork} of the suite.
   */
  @Test
  public void fork() throws Exception {
    check("Fork", 2, 2, 5, 5, 3);
  }

  /**
   * {@code S8w3.tla}, three independent writers: 8 states, 3! = 6 maximal runs, and 1 complete and 8 consistent
   * graphs, the numbers of the model {@code S8w(3)} of the suite.
   */
  @Test
  public void s8w3() throws Exception {
    check("S8w3", 3, 1, 8, 8, 6);
  }

  /** The footprints TLC's evaluation gives to the constructs of {@code Foot.tla}, at its initial state. */
  @Test
  public void footprints() throws Exception {
    Map<String, String> r = run("Foot", "--bound", "5", "--steps", "--reference", "--footprints", "10000");
    assertEquals(r.get("output"), "0", r.get("exit"));
    String[] expected = {
      "step: 000:Incr {a=1, pc=1} | R{a=0, pc=0} | W{a=1, pc=1}",
      "step: 001:Blind {b=7} | R{} | W{b=7}",
      "step: 002:Primed {c=10, pc=2} | R{a=0, pc=0} | W{c=10, pc=2}",
      "step: 003:Chain {b=3, c=4, pc=3} | R{pc=0} | W{b=3, c=4, pc=3}",
      "step: 004:Pick {d=1, pc=4} | R{pc=0} | W{d=1, pc=4}",
      "step: 004:Pick {d=2, pc=4} | R{pc=0} | W{d=2, pc=4}",
      "step: 005:Upd {f=<<5, 0>>, pc=5} | R{f=<<0, 0>>, pc=0} | W{f=<<5, 0>>, pc=5}",
      "step: 006:Cond {c=20, pc=6} | R{a=0, pc=0} | W{c=20, pc=6}",
      "step: 007:Self {pc=7} | R{pc=0} | W{pc=7}",
      "step: 008:En {pc=8} | R{d=0, pc=0} | W{pc=8}",
    };
    java.util.List<String> steps = new java.util.ArrayList<>();
    for (String line : r.get("output").split("\n")) {
      if (line.startsWith("step: ")) {
        steps.add(line);
      }
    }
    assertEquals(java.util.Arrays.asList(expected), steps);
    assertEquals("true", r.get("reference.agrees"));
    assertEquals("0", r.get("footprint.violations"));
  }

  /** Runs a specification with the reference and the footprint check and requires that both pass. */
  private static Map<String, String> sound(String name, int bound, String exit) throws Exception {
    Map<String, String> r = run(name, "--bound", String.valueOf(bound), "--steps", "--reference", "--footprints",
        "10000");
    assertEquals(name + ": exit\n" + r.get("output"), exit, r.get("exit"));
    assertEquals(name + ": agrees with the reference", "true", r.get("reference.agrees"));
    assertEquals(name + ": footprints\n" + r.get("output"), "0", r.get("footprint.violations"));
    return r;
  }

  /**
   * A function built from a state variable: TLC evaluates its body on a copy of the state. The read of
   * {@code y} must be in the footprint of B; without it the run B;A is pruned and the violation is missed.
   */
  @Test
  public void lazyFunction() throws Exception {
    Map<String, String> r = sound("Lazy", 2, "12");
    assertTrue(r.get("output"),
        r.get("output").contains("step: 001:B {b=1, x=<<0, 0>>} | R{b=0, y=0} | W{b=1, x=<<0, 0>>}"));
    assertEquals("5", r.get("states"));
    assertEquals("2", r.get("completeGraphs"));
    assertEquals("1", r.get("invariantViolations"));
    assertEquals("Inv at [b = 1, x = <<0, 0>>, y = 1] after 001:B {b=1, x=<<0, 0>>} ; 000:A {y=1}",
        r.get("violation.0"));
  }

  /** A set built by a predicate over a state variable, and a function applied without being enumerated. */
  @Test
  public void lazySetAndApplication() throws Exception {
    Map<String, String> r = sound("LazySet", 3, "0");
    assertTrue(r.get("output"), r.get("output").contains("step: 001:B {b=1, s={1, 2}} | R{b=0, y=0} |"));
    assertTrue(r.get("output"), r.get("output").contains("step: 002:C {c=1, z=2} | R{c=0, y=0} |"));
    assertEquals("13", r.get("states"));
    assertEquals("4", r.get("completeGraphs"));
  }

  /**
   * {@code TwoInit.tla}, two initial states, from one of which P is never enabled. Derived by hand: 4 states from
   * {@code x = 0} and 2 from {@code x = 5}, 6 in all; the consistent graphs are the empty graph, P, Q and P with Q
   * from the first, the empty graph and Q from the second, 6 in all, of which 2 are complete; the maximal runs
   * are P;Q, Q;P and Q, 3 in all.
   */
  @Test
  public void twoInitialStates() throws Exception {
    Map<String, String> r = sound("TwoInit", 2, "0");
    assertEquals("6", r.get("states"));
    assertEquals("6", r.get("consistentGraphs"));
    assertEquals("2", r.get("completeGraphs"));
    assertEquals("3", r.get("reference.maximalRuns"));
  }

  /** The invariant fails only at a state inside the one graph of P and Q, not at its end. */
  @Test
  public void invariantInsideAGraph() throws Exception {
    Map<String, String> r = sound("Inv", 2, "12");
    assertEquals("1", r.get("completeGraphs"));
    assertEquals("1", r.get("invariantViolations"));
    assertEquals("Ok at [x = 1, y = 0] after 000:P {x=1}", r.get("violation.0"));
  }

  /**
   * {@code Dead.tla}, one action that fires once with deadlock checking on: the run ends in a state without
   * successors, reported as one deadlock with TLC's exit status 11.
   */
  @Test
  public void deadlock() throws Exception {
    Map<String, String> r = sound("Dead", 1, "11");
    assertEquals("1", r.get("deadlocks"));
  }

  /** A terminal state with a stuttering step is not a deadlock in TLC's sense. */
  @Test
  public void stutteringIsNotDeadlock() throws Exception {
    Map<String, String> r = sound("Stutter", 1, "0");
    assertEquals("0", r.get("deadlocks"));
    assertEquals("2", r.get("states"));
  }

  /** Two expressions of one value are one value: no step, one state. */
  @Test
  public void valueIdentity() throws Exception {
    Map<String, String> r = sound("SetIdentity", 0, "0");
    assertEquals("1", r.get("states"));
    assertEquals("0", r.get("maxLength"));
    r = sound("ValueIdentity", 1, "0");
    assertEquals("2", r.get("states"));
    assertTrue(r.get("output"),
        r.get("output").contains("| R{done=0} | W{a=<<7, 8>>, b=(\"k\" :> 1), c={1, 2, 3}, done=1}"));
  }

  /** The operators of the module TLC that are functions of their arguments are accepted. */
  @Test
  public void pureOperatorsOfTlc() throws Exception {
    Map<String, String> r = sound("UsesTlc", 1, "0");
    assertEquals("2", r.get("states"));
    r = sound("LetInstance", 1, "0");
    assertEquals("2", r.get("states"));
  }

  /** A violation found before the bound is exceeded is reported. */
  @Test
  public void violationBeforeTheBound() throws Exception {
    Map<String, String> r = run("Inv", "--bound", "1");
    assertEquals(r.get("output"), "12", r.get("exit"));
    assertEquals("true", r.get("boundExceeded"));
    assertEquals("Ok at [x = 1, y = 0] after 000:P {x=1}", r.get("violation.0"));
  }

  /** A deadlock found before the bound is exceeded is reported. */
  @Test
  public void deadlockBeforeTheBound() throws Exception {
    Map<String, String> r = run("DeadBeforeBound", "--bound", "1");
    assertEquals(r.get("output"), "11", r.get("exit"));
    assertEquals("true", r.get("boundExceeded"));
    assertEquals("0", run("DeadBeforeBound", "--bound", "2", "--footprints", "100").get("footprint.violations"));
    assertEquals("11", run("DeadBeforeBound", "--bound", "2").get("exit"));
  }

  /** A model value named TRUE is not the boolean TRUE. */
  @Test
  public void modelValueIsNotABoolean() throws Exception {
    Map<String, String> r = sound("ModelCollision", 1, "12");
    assertEquals("2", r.get("states"));
    assertEquals("1", r.get("maxLength"));
  }

  /** One action that fires twice: two tokens, named by what they write. */
  @Test
  public void repeatedAction() throws Exception {
    Map<String, String> r = sound("Repeat", 3, "0");
    assertEquals("5", r.get("states"));
    assertEquals("5", r.get("consistentGraphs"));
    assertEquals("2", r.get("completeGraphs"));
    assertEquals("3", r.get("maxLength"));
  }

  /** A run of 20000 steps: the search must not depend on the depth of the Java stack. */
  @Test
  public void longRun() throws Exception {
    Map<String, String> r = run("Deep", "--bound", "20000");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("20001", r.get("states"));
    assertEquals("20000", r.get("maxLength"));
  }

  /** A constant replaced by a definition in the configuration: TLC evaluates it while the tool is built. */
  @Test
  public void constantSubstitution() throws Exception {
    Map<String, String> r = sound("ConstSubst", 2, "0");
    assertEquals("3", r.get("states"));
  }

  /** As {@link #fine}, with existentials over set variables followed witness by witness. */
  private static Map<String, String> witness(String name, int bound) throws Exception {
    Map<String, String> r = run(name, "--bound", String.valueOf(bound), "--cells", "fine", "--witnesses",
        "--reference", "--footprints", "10000");
    assertEquals(name + ": agrees with the reference", "true", r.get("reference.agrees"));
    assertEquals(name + ": footprints\n" + r.get("output"), "0", r.get("footprint.violations"));
    return r;
  }

  /**
   * As {@link #fine}, with sets read through filters; further options (such as {@code --witnesses}) may follow.
   */
  private static Map<String, String> filtered(String name, int bound, String... more) throws Exception {
    java.util.List<String> args = new java.util.ArrayList<>(java.util.Arrays.asList("--bound", String.valueOf(bound),
        "--cells", "fine", "--filters", "--reference", "--footprints", "20000"));
    args.addAll(java.util.Arrays.asList(more));
    Map<String, String> r = run(name, args.toArray(new String[0]));
    assertEquals(name + ": exit\n" + r.get("output"), "0", r.get("exit"));
    assertEquals(name + ": agrees with the reference", "true", r.get("reference.agrees"));
    assertEquals(name + ": footprints\n" + r.get("output"), "0", r.get("footprint.violations"));
    assertEquals(name, "on", r.get("filters"));
    return r;
  }

  /**
   * An existential evaluated as a predicate whose condition starts with a filter reads the set through the
   * filter. In {@code FilterWhole} the whole guard is a filter: the guarded action depends on one message only,
   * and there are 2 complete graphs (derived in the specification) against 5 without filters. In
   * {@code FilterType} only the type is a filter: 3 complete and 20 consistent graphs, exactly the numbers of the
   * same protocol written with one set per type and no filter ({@code FilterTypeSplit}). The states are the 16
   * that TLC finds, in every mode.
   */
  @Test
  public void existentialReadsASetThroughItsFilter() throws Exception {
    assertEquals("5", fine("FilterWhole", 6).get("completeGraphs"));
    Map<String, String> whole = filtered("FilterWhole", 6);
    assertEquals("16", whole.get("states"));
    assertEquals("2", whole.get("completeGraphs"));
    assertEquals("16", whole.get("consistentGraphs"));
    Map<String, String> type = filtered("FilterType", 6);
    assertEquals("16", type.get("states"));
    assertEquals("3", type.get("completeGraphs"));
    assertEquals("20", type.get("consistentGraphs"));
    Map<String, String> split = fine("FilterTypeSplit", 6);
    assertEquals("16", split.get("states"));
    assertEquals(type.get("completeGraphs"), split.get("completeGraphs"));
    assertEquals(type.get("consistentGraphs"), split.get("consistentGraphs"));
    Map<String, String> steps = run("FilterType", "--bound", "6", "--cells", "fine", "--filters", "--steps");
    assertTrue(steps.get("output"), steps.get("output")
        .contains("step: 003:Close {closed=1} | R{S has {\"S\" where \"t\" = \"b\"}*=no, closed=0} | W{closed=1}"));
  }

  /**
   * Two filters, a whole read and a removal over one set ({@code FilterMixed}): the 370 states that TLC finds,
   * and the 112 complete and 898 consistent graphs of the same protocol written with one set for each class of
   * messages that the filters tell apart and no filter ({@code FilterMixedSplit}).
   */
  @Test
  public void severalReadsOfOneSet() throws Exception {
    Map<String, String> r = filtered("FilterMixed", 9);
    assertEquals("370", r.get("states"));
    assertEquals("112", r.get("completeGraphs"));
    assertEquals("898", r.get("consistentGraphs"));
    Map<String, String> split = fine("FilterMixedSplit", 9);
    assertEquals("370", split.get("states"));
    assertEquals(r.get("completeGraphs"), split.get("completeGraphs"));
    assertEquals(r.get("consistentGraphs"), split.get("consistentGraphs"));
  }

  /**
   * The same protocol with the two conditions written as set constructors ({@code FilterMixedSet}) and as
   * guarded universal quantifiers ({@code FilterMixedAll}), one of each with a filter on two fields: the
   * numbers of {@code FilterMixed} and of the protocol with one set for each class of messages.
   */
  @Test
  public void severalReadsOfOneSetByConstructorsAndUniversals() throws Exception {
    for (String name : new String[] {"FilterMixedSet", "FilterMixedAll"}) {
      Map<String, String> r = filtered(name, 9);
      assertEquals(name, "370", r.get("states"));
      assertEquals(name, "112", r.get("completeGraphs"));
      assertEquals(name, "898", r.get("consistentGraphs"));
    }
  }

  /**
   * {@code --witnesses} and {@code --filters} refine cells finer than variables: without {@code --cells fine}
   * the command line refuses them with exit status 64 and prints no result.
   */
  @Test
  public void refinementsNeedFinerCells() throws Exception {
    for (String option : new String[] {"--witnesses", "--filters"}) {
      Map<String, String> r = run("FilterType", "--bound", "6", option);
      assertEquals(option + "\n" + r.get("output"), "64", r.get("exit"));
      assertEquals(option, null, r.get("states"));
      assertTrue(r.get("output"), r.get("output").contains("need --cells fine"));
    }
  }

  /**
   * A set constructor and a guarded universal quantifier read a set through their filter as an existential
   * does. {@code FilterTypeSet} and {@code FilterTypeAll} are {@code FilterType} with the guard written in those
   * two ways: the same 16 states, 3 complete and 20 consistent graphs as the protocol with one set per type.
   */
  @Test
  public void setConstructorAndUniversalReadThroughAFilter() throws Exception {
    for (String name : new String[] {"FilterTypeSet", "FilterTypeAll"}) {
      Map<String, String> r = filtered(name, 6);
      assertEquals(name, "16", r.get("states"));
      assertEquals(name, "3", r.get("completeGraphs"));
      assertEquals(name, "20", r.get("consistentGraphs"));
    }
  }

  /**
   * A set constructor reads a set through its filter whatever the form in which TLC holds the set
   * ({@code FilterSetForms}): after a record that the filter rejects is added by a union with a set of records,
   * the constructor still reads what its condition reads on every admitted element. The 8 states that TLC
   * finds, and 2 complete graphs: the two orders of the action that uses the set and the action that writes
   * what the condition reads.
   */
  @Test
  public void filteredConstructorWhateverTheFormOfTheSet() throws Exception {
    for (String witnesses : new String[] {"", "--witnesses"}) {
      Map<String, String> r = witnesses.isEmpty() ? filtered("FilterSetForms", 6)
          : filtered("FilterSetForms", 6, witnesses);
      assertEquals("8", r.get("states"));
      assertEquals("2", r.get("completeGraphs"));
      assertEquals("10", r.get("consistentGraphs"));
    }
  }

  /**
   * Set constructors (as a guard, in a LET used twice and filtered again, stored in a variable, counted) and
   * universal quantifiers (guarded, in a condition and as a conjunct of the action; a conjunction, which has no
   * filter; a constructor inside ENABLED and a primed one, which read the whole set): the states are those TLC
   * finds (518 and 598), with and without witnesses, and the footprint check passes.
   */
  @Test
  public void constructorsAndUniversalsAtTheirEdges() throws Exception {
    String[][] cases = {{"FilterSets", "518", "337"}, {"FilterForalls", "598", "2748"}};
    for (String[] c : cases) {
      assertEquals(c[0], c[1], run(c[0], "--bound", "12").get("states"));
      for (String witnesses : new String[] {"", "--witnesses"}) {
        Map<String, String> r = witnesses.isEmpty()
            ? run(c[0], "--bound", "12", "--cells", "fine", "--filters", "--footprints", "20000")
            : run(c[0], "--bound", "12", "--cells", "fine", "--filters", "--witnesses", "--footprints", "20000");
        assertEquals(c[0] + "\n" + r.get("output"), "0", r.get("exit"));
        assertEquals(c[0], c[1], r.get("states"));
        assertEquals(c[0], c[2], r.get("completeGraphs"));
        assertEquals(c[0], "0", r.get("footprint.violations"));
      }
    }
  }

  /**
   * Single-decree Paxos with one set of messages, read through filters by the type of a message: the proposer
   * no longer depends on the messages of the types it does not read. With witnesses the numbers are those of
   * the protocol written with one set per type and no filter ({@code SynodSplit}): 13 complete and 114
   * consistent graphs, against 21 and 155 without filters. The states are the 81 that TLC finds.
   */
  @Test
  public void paxosThroughFilters() throws Exception {
    Map<String, String> r = filtered("Synod", 20, "--witnesses");
    assertEquals("81", r.get("states"));
    assertEquals("13", r.get("completeGraphs"));
    assertEquals("114", r.get("consistentGraphs"));
    assertEquals("0", r.get("invariantViolations"));
    Map<String, String> split = witness("SynodSplit", 20);
    assertEquals(r.get("completeGraphs"), split.get("completeGraphs"));
    assertEquals(r.get("consistentGraphs"), split.get("consistentGraphs"));
  }

  /**
   * The same without witnesses: the existentials by which the acceptors take a message produce the successors
   * of their actions, and read the set of messages through their filters too. 62 complete and 398 consistent
   * graphs, the numbers of the protocol with one set per type, against 460 and 1612 when only the existentials
   * evaluated as predicates are read through filters.
   */
  @Test
  public void paxosThroughFiltersWithoutWitnesses() throws Exception {
    Map<String, String> r = filtered("Synod", 20);
    assertEquals("81", r.get("states"));
    assertEquals("62", r.get("completeGraphs"));
    assertEquals("398", r.get("consistentGraphs"));
    assertEquals("0", r.get("invariantViolations"));
    Map<String, String> split = fine("SynodSplit", 20);
    assertEquals(r.get("completeGraphs"), split.get("completeGraphs"));
    assertEquals(r.get("consistentGraphs"), split.get("consistentGraphs"));
  }

  /**
   * Seven small systems, each written twice: with one set of messages read through filters ({@code PairX}), and
   * with one set for every message and no filter ({@code PairXSplit}). The two forms must have the same numbers
   * of states and of consistent and complete graphs. Covered: a test of the type that is no filter because it
   * follows another conjunct ({@code Late}, the whole set is read in both forms), an existential that removes
   * the element it takes ({@code Take}), one beside another disjunct ({@code Beside}), one evaluated after the
   * assignments ({@code After}), one on two fields ({@code Both}), two nested ones ({@code Nested}), and one
   * inside a guarded universal quantifier ({@code Within}).
   */
  @Test
  public void oneSetThroughFiltersAgainstOneSetPerMessage() throws Exception {
    String[] names = {"Late", "Take", "Beside", "After", "Both", "Nested", "Within"};
    String[] complete = {"16", "4", "8", "1", "1", "8", "6"};
    for (int i = 0; i < names.length; i++) {
      String name = "Pair" + names[i];
      Map<String, String> one = filtered(name, 12);
      Map<String, String> split = fine(name + "Split", 12);
      assertEquals(name + ": complete graphs", complete[i], one.get("completeGraphs"));
      assertEquals(name + ": states", split.get("states"), one.get("states"));
      assertEquals(name + ": complete graphs of the split form", split.get("completeGraphs"),
          one.get("completeGraphs"));
      assertEquals(name + ": consistent graphs of the split form", split.get("consistentGraphs"),
          one.get("consistentGraphs"));
    }
  }

  /**
   * Existentials that produce the successors of an action ({@code FilterActions}): a filter on one field with a
   * body that removes the element taken, a filter on two fields with a body that adds an element, a comparison
   * after a test of a variable (no filter), an existential beside another disjunct, and two nested ones. The
   * 228 states that TLC finds in every mode; 816 complete graphs with finer cells, 240 with filters, and 160
   * with witnesses, where an existential reads its witness only and filters change nothing.
   */
  @Test
  public void existentialsThatProduceSuccessors() throws Exception {
    assertEquals("228", run("FilterActions", "--bound", "14").get("states"));
    Map<String, String> plain = fine("FilterActions", 14);
    assertEquals("228", plain.get("states"));
    assertEquals("816", plain.get("completeGraphs"));
    Map<String, String> r = filtered("FilterActions", 14);
    assertEquals("228", r.get("states"));
    assertEquals("240", r.get("completeGraphs"));
    assertEquals("1404", r.get("consistentGraphs"));
    Map<String, String> w = filtered("FilterActions", 14, "--witnesses");
    assertEquals("228", w.get("states"));
    assertEquals("160", w.get("completeGraphs"));
    assertEquals(witness("FilterActions", 14).get("completeGraphs"), w.get("completeGraphs"));
  }

  /**
   * Conditions that are no filter (a comparison with a variable or with an operator parameter, a disjunction)
   * and existentials that are not evaluated on the current state (inside ENABLED, primed) read the whole set:
   * the numbers of graphs are those without filters, and the states are the 338 that TLC finds.
   */
  @Test
  public void conditionsThatAreNoFilterReadTheWholeSet() throws Exception {
    Map<String, String> plain = fine("FilterRefused", 12);
    Map<String, String> r = filtered("FilterRefused", 12);
    assertEquals("338", r.get("states"));
    assertEquals("338", plain.get("states"));
    assertEquals(plain.get("completeGraphs"), r.get("completeGraphs"));
    assertEquals(plain.get("consistentGraphs"), r.get("consistentGraphs"));
  }

  /**
   * Filters at their edges: the body or the continuation uses the set again, the existential is the value of a
   * LET used twice, a second existential stands inside the first, an element has a model value where the filter
   * expects a string, an element is removed or tested that no state has. The states are the 4792 that TLC
   * finds, with and without witnesses, and both checks pass. (Without the checks, to keep the test short, the
   * mode with variables as cells is run for its states only.)
   */
  @Test
  public void filtersAtTheirEdges() throws Exception {
    assertEquals("4792", run("FilterEdges", "--bound", "12").get("states"));
    Map<String, String> r = run("FilterEdges", "--bound", "12", "--cells", "fine", "--filters", "--footprints",
        "20000");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("4792", r.get("states"));
    assertEquals("0", r.get("footprint.violations"));
    assertEquals("32146", r.get("completeGraphs"));
    Map<String, String> w = run("FilterEdges", "--bound", "12", "--cells", "fine", "--filters", "--witnesses",
        "--footprints", "20000");
    assertEquals("4792", w.get("states"));
    assertEquals("0", w.get("footprint.violations"));
  }

  /** Runs a specification with cells finer than variables, the reference and the footprint check. */
  private static Map<String, String> fine(String name, int bound) throws Exception {
    Map<String, String> r = run(name, "--bound", String.valueOf(bound), "--cells", "fine", "--reference",
        "--footprints", "10000");
    assertEquals(name + ": exit\n" + r.get("output"), "0", r.get("exit"));
    assertEquals(name + ": agrees with the reference", "true", r.get("reference.agrees"));
    assertEquals(name + ": footprints\n" + r.get("output"), "0", r.get("footprint.violations"));
    return r;
  }

  /**
   * Two-phase commit with two resource managers. With variables as cells every message sent orders the
   * senders; with a cell for every resource manager's state and for the presence of every message, the
   * specification has the 17 complete graphs and 69 consistent graphs of the model written by hand with those
   * cells (the model S14 of the suite). The states are the same 56 either way.
   */
  @Test
  public void twoPhaseCommitWithFinerCells() throws Exception {
    Map<String, String> coarse = sound("Commit2", 7, "0");
    assertEquals("56", coarse.get("states"));
    assertEquals("98", coarse.get("completeGraphs"));
    assertEquals("250", coarse.get("consistentGraphs"));
    Map<String, String> r = fine("Commit2", 7);
    assertEquals("56", r.get("states"));
    assertEquals("17", r.get("completeGraphs"));
    assertEquals("69", r.get("consistentGraphs"));
    assertEquals("finer than variables", r.get("cells"));
  }

  /** Points of a function: f[i] reads one point, EXCEPT writes the points it names. */
  @Test
  public void pointsOfAFunction() throws Exception {
    assertEquals("66", sound("FinePoints", 8, "0").get("completeGraphs"));
    Map<String, String> r = fine("FinePoints", 8);
    assertEquals("22", r.get("states"));
    assertEquals("13", r.get("completeGraphs"));
    Map<String, String> steps = run("FinePoints", "--bound", "8", "--cells", "fine", "--steps");
    assertTrue(steps.get("output"),
        steps.get("output").contains("step: 000:Step[i->1, i->1] {f[1]=1} | R{f[1]=0} | W{f[1]=1}"));
  }

  /** Elements of a set: tests, insertions and removals of single elements; uses of the whole set. */
  @Test
  public void elementsOfASet() throws Exception {
    assertEquals("60", sound("FineElements", 9, "0").get("completeGraphs"));
    Map<String, String> r = fine("FineElements", 9);
    assertEquals("26", r.get("states"));
    assertEquals("32", r.get("completeGraphs"));
  }

  /** A function whose domain changes cannot have a cell for every point: the variable is taken whole. */
  @Test
  public void functionWhoseDomainGrows() throws Exception {
    Map<String, String> r = run("FineGrows", "--bound", "3", "--cells", "fine", "--reference", "--footprints",
        "100");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("finer than variables; taken whole: [f]", r.get("cells"));
    assertEquals("true", r.get("reference.agrees"));
    assertEquals("0", r.get("footprint.violations"));
    assertEquals("4", r.get("states"));
  }

  /**
   * A function used through a LET: TLC keeps the value of the LET, so only the variable written directly is
   * taken point by point; the comparison of the whole function is a read of every point.
   */
  @Test
  public void functionThroughALet() throws Exception {
    Map<String, String> r = fine("FineAlias", 3);
    assertEquals("4", r.get("states"));
    assertEquals("2", r.get("completeGraphs"));
    Map<String, String> steps = run("FineAlias", "--bound", "3", "--cells", "fine", "--steps");
    assertTrue(steps.get("output"), steps.get("output").contains("| R{a=0, f[1]=0, f[2]=0} |"));
  }

  /** The variable inside its own index (two points read) and inside the element tested (the whole set read). */
  @Test
  public void variableInsideItsOwnIndex() throws Exception {
    assertEquals("6", sound("FineInside", 6, "0").get("completeGraphs"));
    Map<String, String> r = fine("FineInside", 6);
    assertEquals("24", r.get("states"));
    assertEquals("4", r.get("completeGraphs"));
    Map<String, String> steps = run("FineInside", "--bound", "6", "--cells", "fine", "--steps");
    assertTrue(steps.get("output"), steps.get("output").contains("| R{a=0, f[1]=2, f[2]=0} |"));
    assertTrue(steps.get("output"), steps.get("output").contains("| R{S has *=no, S has 1=yes, c=0} |"));
  }

  /**
   * Peterson's algorithm in the shape PlusCal gives (program counters and flags as functions of the process):
   * the same 26 states, 12 complete graphs with variables as cells and 4 with a cell for every process's counter
   * and flag. Flags are FALSE and TRUE: values of points that must not be taken for the absence of an element.
   */
  @Test
  public void petersonWithFinerCells() throws Exception {
    Map<String, String> coarse = sound("Peterson", 8, "0");
    assertEquals("26", coarse.get("states"));
    assertEquals("12", coarse.get("completeGraphs"));
    Map<String, String> r = fine("Peterson", 8);
    assertEquals("26", r.get("states"));
    assertEquals("4", r.get("completeGraphs"));
    assertEquals("0", r.get("invariantViolations"));
  }

  /**
   * x' = x, with the variable written directly on both sides, is a frame like UNCHANGED x: the action that
   * says it neither reads nor writes x, and is independent of the action that changes x (one complete graph).
   * The second specification has the forms where x' already has a value (a comparison) or is used afterwards
   * (a read of x): 15 states, as TLC finds.
   */
  @Test
  public void assignmentOfAVariableToItselfIsAFrame() throws Exception {
    Map<String, String> r = sound("SelfAssign", 3, "0");
    assertEquals("4", r.get("states"));
    assertEquals("1", r.get("completeGraphs"));
    Map<String, String> steps = run("SelfAssign", "--bound", "3", "--steps");
    assertTrue(steps.get("output"), steps.get("output").contains("step: 000:A {y=1} | R{y=0} | W{y=1}"));
    for (String cells : new String[] {"variables", "fine"}) {
      Map<String, String> two = run("SelfAssign2", "--bound", "8", "--cells", cells, "--reference", "--footprints",
          "1000");
      assertEquals(two.get("output"), "0", two.get("exit"));
      assertEquals("15", two.get("states"));
      assertEquals("true", two.get("reference.agrees"));
      assertEquals("0", two.get("footprint.violations"));
    }
  }

  /**
   * UNCHANGED x inside ENABLED is a read of x: TLC keeps the successor it builds for an ENABLED in a state of
   * its own, so a later use of x' there depends on x. In each specification the other action changes what the
   * ENABLED says; the state reached that way violates the invariant, and it must be found without the
   * reference or the footprint check being asked for, with variables as cells and with finer cells.
   */
  @Test
  public void unchangedInsideEnabledIsARead() throws Exception {
    for (String name : new String[] {"EnabledFrameMiss", "FineEnabledKey", "FineEnabledRhs"}) {
      for (String cells : new String[] {"variables", "fine"}) {
        Map<String, String> plain = run(name, "--bound", "4", "--cells", cells);
        assertEquals(name + " " + cells + "\n" + plain.get("output"), "12", plain.get("exit"));
        assertEquals(name + " " + cells, "5", plain.get("states"));
        assertEquals(name + " " + cells, "1", plain.get("invariantViolations"));
        assertEquals(name + " " + cells, "2", plain.get("completeGraphs"));
        Map<String, String> checked = run(name, "--bound", "4", "--cells", cells, "--reference", "--footprints",
            "1000");
        assertEquals(name + " " + cells, "true", checked.get("reference.agrees"));
        assertEquals(name + " " + cells + "\n" + checked.get("output"), "0", checked.get("footprint.violations"));
      }
    }
  }

  /**
   * A use of a whole set against additions of single elements, with numbers derived by hand in the
   * specification: three additions and one count give 2^3 = 8 complete graphs with finer cells (the count
   * depends on every addition, the additions are independent), and 4! = 24 with the set as one cell.
   */
  @Test
  public void wholeSetAgainstAdditions() throws Exception {
    Map<String, String> coarse = sound("WholeSet", 5, "0");
    assertEquals("24", coarse.get("completeGraphs"));
    Map<String, String> r = fine("WholeSet", 5);
    assertEquals(coarse.get("states"), r.get("states"));
    assertEquals("8", r.get("completeGraphs"));
  }

  /**
   * An existential over a set variable in an action reads the presence of its witness, not the whole set, and
   * the witness is part of the token. {@code Witness.tla}: two chains "send i, receive i" are independent: one
   * complete graph (derived in the specification), against 4 when the existential reads the whole set and 6
   * with variables as cells. The states are the same in the three modes. The rule is asked for with
   * {@code --witnesses}: it changes what a token is, and a count with it is not comparable with one without.
   */
  @Test
  public void existentialOverASetReadsItsWitness() throws Exception {
    Map<String, String> coarse = sound("Witness", 5, "0");
    assertEquals("9", coarse.get("states"));
    assertEquals("6", coarse.get("completeGraphs"));
    Map<String, String> whole = fine("Witness", 5);
    assertEquals("9", whole.get("states"));
    assertEquals("4", whole.get("completeGraphs"));
    Map<String, String> r = witness("Witness", 5);
    assertEquals("0", r.get("exit"));
    assertEquals("9", r.get("states"));
    assertEquals("1", r.get("completeGraphs"));
    Map<String, String> steps = run("Witness3", "--bound", "5", "--cells", "fine", "--witnesses", "--steps");
    assertTrue(steps.get("output"), steps.get("output")
        .contains("step: 000:Act [m@Witness3:7:21 = 2 in S] {y=3} | R{S has 2=yes, x=0, y=0} | W{y=3}"));
  }

  /**
   * Single-decree Paxos with two acceptors and two ballots (81 states, which TLC finds too). An acceptor
   * answers a message it finds in the set of messages: with the message as witness the acceptors do not depend
   * on the messages they do not answer. 21 complete graphs, against 520 when the existential reads the whole
   * set (with finer cells or with variables as cells: every action then uses the set of messages whole).
   */
  @Test
  public void paxosWithWitnesses() throws Exception {
    Map<String, String> r = witness("Synod", 20);
    assertEquals("0", r.get("exit"));
    assertEquals("81", r.get("states"));
    assertEquals("21", r.get("completeGraphs"));
    assertEquals("155", r.get("consistentGraphs"));
    assertEquals("0", r.get("invariantViolations"));
    Map<String, String> whole = run("Synod", "--bound", "20", "--cells", "fine", "--reference", "--footprints",
        "5000");
    assertEquals(whole.get("output"), "0", whole.get("exit"));
    assertEquals("81", whole.get("states"));
    assertEquals("520", whole.get("completeGraphs"));
    assertEquals("true", whole.get("reference.agrees"));
    assertEquals("0", whole.get("footprint.violations"));
  }

  /**
   * Inside an instantiated module a declared variable stands for what the instantiation gives it. Taking the
   * declaration for the variable of that name made a swap of two variables look like two frames, and a set
   * built from a variable look like the variable: in both specifications a state that violates the invariant
   * was missed. Every mode must find the violation without the optional checks, and pass them.
   */
  @Test
  public void variablesOfAnInstantiatedModule() throws Exception {
    String[][] modes = {{"--cells", "variables"}, {"--cells", "fine"}, {"--cells", "fine", "--witnesses"}};
    for (String name : new String[] {"SwapInstance", "WitnessSubstitution"}) {
      for (String[] mode : modes) {
        java.util.List<String> args = new java.util.ArrayList<>(java.util.Arrays.asList("--bound", "5"));
        args.addAll(java.util.Arrays.asList(mode));
        Map<String, String> plain = run(name, args.toArray(new String[0]));
        String what = name + " " + java.util.Arrays.toString(mode);
        assertEquals(what + "\n" + plain.get("output"), "12", plain.get("exit"));
        assertEquals(what, "1", plain.get("invariantViolations"));
        assertEquals(what, name.equals("SwapInstance") ? "2" : "5", plain.get("states"));
        args.addAll(java.util.Arrays.asList("--reference", "--footprints", "1000"));
        Map<String, String> checked = run(name, args.toArray(new String[0]));
        assertEquals(what, "true", checked.get("reference.agrees"));
        assertEquals(what + "\n" + checked.get("output"), "0", checked.get("footprint.violations"));
      }
    }
  }

  /**
   * A module instantiated with its variables renamed across each other (a for b, f for g), whose actions use
   * points, elements, EXCEPT, unions and an existential: nothing inside it may be taken for the variable of the
   * same name. 70 states in every mode, as TLC finds, and the footprint check passes.
   */
  @Test
  public void renamedInstanceIsNotRefined() throws Exception {
    String[][] modes = {{"--cells", "variables"}, {"--cells", "fine"}, {"--cells", "fine", "--witnesses"}};
    for (String[] mode : modes) {
      java.util.List<String> args = new java.util.ArrayList<>(java.util.Arrays.asList("--bound", "12"));
      args.addAll(java.util.Arrays.asList(mode));
      args.addAll(java.util.Arrays.asList("--reference", "--footprints", "5000"));
      Map<String, String> r = run("RenamedInstance", args.toArray(new String[0]));
      String what = java.util.Arrays.toString(mode);
      assertEquals(what + "\n" + r.get("output"), "70", r.get("states"));
      assertEquals(what, "true", r.get("reference.agrees"));
      assertEquals(what + "\n" + r.get("output"), "0", r.get("footprint.violations"));
    }
  }

  /**
   * Two existentials with the same identifier over the same set are different choices: their witnesses are
   * different tokens, although they print the same element and write the same value. Taken for one token, the
   * two had two footprints at one state, and a graph was lost.
   */
  @Test
  public void twoExistentialsAreTwoChoices() throws Exception {
    Map<String, String> r = witness("WitnessCollision", 4);
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("4", r.get("states"));
    assertEquals("2", r.get("completeGraphs"));
  }

  /**
   * The same protocol with one set of messages for every type of message (the same 81 states): the proposer
   * no longer depends on the messages of the other types. 13 complete graphs with witnesses against 21 with
   * one set, and 62 against 520 without witnesses. A rule that reads one set through a filter by the type of
   * the message would have to give these numbers on {@code Synod.tla}.
   */
  @Test
  public void paxosWithOneSetPerTypeOfMessage() throws Exception {
    Map<String, String> r = witness("SynodSplit", 20);
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("81", r.get("states"));
    assertEquals("13", r.get("completeGraphs"));
    assertEquals("114", r.get("consistentGraphs"));
    Map<String, String> whole = fine("SynodSplit", 20);
    assertEquals("81", whole.get("states"));
    assertEquals("62", whole.get("completeGraphs"));
    assertEquals("398", whole.get("consistentGraphs"));
  }

  /**
   * The filters of the form {@code m.f = c} found in the text: the longest beginning of conjuncts for an
   * existential and a set constructor, the whole antecedent for a universal quantifier, and nothing where a
   * conjunct uses a variable, a constant, a parameter or another bound identifier, where the body is a
   * disjunction, or where a universal quantifier has no implication. Nothing uses the filters yet.
   */
  @Test
  public void filtersFoundInTheText() throws Exception {
    Map<String, String> r = run("Filters", "--bound", "3", "--filters-report");
    java.util.List<String> found = new java.util.ArrayList<>();
    for (String line : r.get("output").split("\n")) {
      if (line.startsWith("filter: ")) {
        found.add(line.substring(line.indexOf(' ', 8) + 1));
      }
    }
    assertEquals(java.util.Arrays.asList(
        "EXISTS \"S\" where \"t\" = \"a\"",
        "EXISTS \"S\" where \"t\" = \"a\" and \"n\" = 1 and \"ok\" = TRUE",
        "EXISTS \"S\" where \"t\" = \"a\" and \"n\" = 2",
        "EXISTS S whole", "EXISTS S whole", "EXISTS S whole", "EXISTS S whole", "EXISTS S whole",
        "EXISTS S whole", "EXISTS S whole", "EXISTS S whole", "EXISTS S whole",
        "EXISTS \"S\" where \"t\" = \"b\"",
        "FORALL \"S\" where \"t\" = \"a\"",
        "FORALL \"S\" where \"t\" = \"a\" and \"n\" = 1",
        "FORALL S whole", "FORALL S whole",
        "SET \"S\" where \"t\" = \"a\"",
        "SET S whole",
        "SET \"S\" where \"t\" = \"b\"",
        // one test on a string that contains the text of a second test, and two tests: two keys
        "EXISTS \"S\" where \"t\" = \"a\\\" and u = \\\"b\"",
        "EXISTS \"S\" where \"t\" = \"a\" and \"u\" = \"b\""), found);
    Map<String, String> paxos = run("Synod", "--bound", "20", "--filters-report");
    String o = paxos.get("output");
    assertTrue(o, o.contains("EXISTS \"msgs\" where \"type\" = \"1a\""));
    assertTrue(o, o.contains("EXISTS \"msgs\" where \"type\" = \"2a\""));
    assertTrue(o, o.contains("SET \"msgs\" where \"type\" = \"1b\""));
  }

  /**
   * Existentials over set variables in a row, nested, in two disjuncts, under an operator used twice, with a
   * body that ignores the witness, and with an operator argument that reads a variable: the same states as with
   * variables as cells (509 and 16, which TLC finds too), and both checks pass.
   */
  @Test
  public void existentialsInSeveralPositions() throws Exception {
    Map<String, String> coarse = sound("Witness2", 8, "0");
    assertEquals("509", coarse.get("states"));
    Map<String, String> r = witness("Witness2", 8);
    assertEquals("509", r.get("states"));
    assertEquals("240", r.get("completeGraphs"));
    assertEquals("16", sound("Witness3", 5, "0").get("states"));
    Map<String, String> three = witness("Witness3", 5);
    assertEquals("16", three.get("states"));
    assertEquals("4", three.get("completeGraphs"));
  }

  /** A record variable: a field is a point; DOMAIN of a variable with a cell for every point reads nothing. */
  @Test
  public void fieldsOfARecord() throws Exception {
    assertEquals("6", sound("FineRecord", 4, "0").get("completeGraphs"));
    Map<String, String> r = fine("FineRecord", 4);
    assertEquals("8", r.get("states"));
    assertEquals("1", r.get("completeGraphs"));
    Map<String, String> steps = run("FineRecord", "--bound", "4", "--cells", "fine", "--steps");
    assertTrue(steps.get("output"), steps.get("output").contains("step: 002:Fields {seen=1} | R{seen=0} | W{seen=1}"));
    assertTrue(steps.get("output"), steps.get("output").contains("| R{r[\"b\"]=0} | W{r[\"b\"]=2}"));
  }

  /** Every specification of the tests gives the same states and passes both checks with finer cells. */
  @Test
  public void finerCellsOnTheOtherSpecifications() throws Exception {
    String[][] cases = {
      {"S1", "1"}, {"S4", "2"}, {"S5", "2"}, {"S6", "2"}, {"S9", "2"}, {"S13", "4"}, {"Fork", "2"}, {"S8w3", "3"},
      {"Foot", "5"}, {"LazySet", "3"}, {"TwoInit", "2"}, {"Repeat", "3"}, {"UsesTlc", "1"}, {"ValueIdentity", "1"},
      {"ConstSubst", "2"},
    };
    for (String[] c : cases) {
      Map<String, String> coarse = run(c[0], "--bound", c[1]);
      Map<String, String> r = fine(c[0], Integer.parseInt(c[1]));
      assertEquals(c[0] + ": states", coarse.get("states"), r.get("states"));
    }
  }

  /** A negative bound, a missing bound value and an unknown option are rejected with exit status 64. */
  @Test
  public void badArguments() throws Exception {
    assertEquals("64", run("Inv", "--bound", "-1").get("exit"));
    assertEquals("64", run("Inv", "--bound").get("exit"));
    assertEquals("64", run("Inv", "--nonsense").get("exit"));
  }

  /**
   * Specifications that use something unsupported are refused before any exploration, with exit status 3 and the
   * message given in {@code error}: a state constraint, a temporal property, operators whose value is not a
   * function of the variables ({@code TLCGet}, {@code ToString}, {@code RandomElement} reached through a named
   * instance, a configuration override, a {@code LAMBDA}, or a user module named like a standard module, and an
   * operator overridden by a Java class). A false assumption gives exit status 10 and an initial state that does
   * not give a value to every variable exit status 1.
   */
  @Test
  public void refusals() throws Exception {
    String[][] cases = {
      {"RefConstraint", "3", "state or action constraints"},
      {"RefGet", "3", "operators that are not functions of the variables: [TLC!TLCGet]"},
      {"RefProp", "3", "temporal properties"},
      {"BadAssume", "10", "an assumption of the specification is false or cannot be evaluated"},
      {"RefInstance", "3", "operators that are not functions of the variables: [TLC!RandomElement]"},
      {"RefOverride", "3", "operators that are not functions of the variables: [TLC!RandomElement]"},
      {"BadInit", "1", "an initial state does not give a value to every variable"},
      {"RefLambda", "3", "operators that are not functions of the variables: [TLC!RandomElement]"},
      {"RefToString", "3", "operators that are not functions of the variables: [TLC!ToString]"},
      {"RefJavaOverride", "3", "operators that are not functions of the variables: [RefJavaOverride!Flip]"},
      {"shadow/Bags", "3", "operators that are not functions of the variables: [TLC!RandomElement]"},
    };
    for (String[] c : cases) {
      Map<String, String> r = run(c[0], "--bound", "5");
      assertEquals(c[0] + "\n" + r.get("output"), c[1], r.get("exit"));
      assertEquals(c[0], c[2], r.get("error"));
    }
  }

  /**
   * {@code S13.tla} has runs of length 4: with bound 3 the exploration stops with exit status 2 (a run longer
   * than the bound and nothing found before it).
   */
  @Test
  public void aSmallerBoundIsRefused() throws Exception {
    Map<String, String> r = run("S13", "--bound", "3");
    assertEquals("2", r.get("exit"));
  }
  /**
   * Values built in several forms: a set as an enumeration, as a set of records and by unions with either
   * ({@code SetForms}; inside a record and a function in {@code SetFormsNested}); a sequence as a tuple and as a
   * function ({@code FunctionForms}); a record as a record and as a function ({@code RecordForms}); a pair
   * matched by bound identifiers as a tuple and as a function ({@code TupleForms}); and the new value of a
   * variable used while the action still has a choice to make ({@code PrimedForms}); EXCEPT with an argument of
   * another kind than the arguments of the function ({@code ExceptForms}) and equality between functions of
   * different kinds ({@code CompareForms}), which TLC evaluates on the functions as these specifications write
   * them. In both cell modes: the states that TLC finds, no invariant violated, and the numbers of graphs that
   * follow when an action reads the same whatever the form of a value.
   */
  @Test
  public void valuesBuiltInSeveralForms() throws Exception {
    String[][] cases = {{"SetForms", "26", "36"}, {"SetFormsNested", "18", "12"}, {"FunctionForms", "10", "3"},
        {"RecordForms", "9", "6"}, {"TupleForms", "7", "6"}, {"PrimedForms", "3", "2"}, {"ExceptForms", "5", "1"},
        {"CompareForms", "2", "1"}};
    for (String[] c : cases) {
      Map<String, String> r = run(c[0], "--bound", "12", "--reference", "--footprints", "5000");
      assertEquals(c[0] + "\n" + r.get("output"), "0", r.get("exit"));
      assertEquals(c[0], c[1], r.get("states"));
      assertEquals(c[0], c[2], r.get("completeGraphs"));
      assertEquals(c[0], "0", r.get("invariantViolations"));
      assertEquals(c[0], "true", r.get("reference.agrees"));
      assertEquals(c[0], "0", r.get("footprint.violations"));
      Map<String, String> f = fine(c[0], 12);
      assertEquals(c[0], c[1], f.get("states"));
      assertEquals(c[0], c[2], f.get("completeGraphs"));
    }
  }

  /**
   * A specification that TLC checks without error only because it evaluates a set constructor lazily over a set
   * of records ({@code SetFormsLazy}): the values of a state are stored as enumerations, so the condition is
   * evaluated for every element and the run stops with the evaluation error, as TLC does when the same set is
   * written as an enumeration.
   */
  @Test
  public void lazilyHiddenErrorIsReported() throws Exception {
    Map<String, String> r = run("SetFormsLazy", "--bound", "4");
    assertEquals(r.get("output"), "1", r.get("exit"));
    assertTrue(r.get("output"), r.get("error").contains("\\div"));
  }

  /**
   * A kind of specification on which TLC stops and this tool does not ({@code PatternForms}): a
   * pair of bound identifiers over a function on {@code {1, 2}} that is not written as a tuple. TLC matches
   * the pattern against tuples only and reports an error after 2 states; the function is stored as the tuple it
   * equals, the pattern matches, and the run has 3 states.
   */
  @Test
  public void patternOverAFunctionThatIsATuple() throws Exception {
    Map<String, String> r = run("PatternForms", "--bound", "4");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("3", r.get("states"));
  }

  /**
   * Another kind of specification on which TLC stops and this tool does not ({@code ExceptKinds}): EXCEPT
   * with an argument of another kind than the arguments of a value written as a tuple or as a record. TLC
   * reports an error at the first such step; here the value is left unchanged, as TLC leaves the same value
   * when it is written as a function, and the run has 4 states with the invariant true.
   */
  @Test
  public void exceptWithAnArgumentOfAnotherKind() throws Exception {
    Map<String, String> r = run("ExceptKinds", "--bound", "4");
    assertEquals(r.get("output"), "0", r.get("exit"));
    assertEquals("4", r.get("states"));
    assertEquals("0", r.get("invariantViolations"));
  }

  /**
   * The known case in which this tool stops and TLC does not: a function on {@code {1}} that TLC holds with an
   * explicit domain, compared with a function whose domain holds a model value. TLC compares the two domains
   * and answers; the function is stored as the tuple it equals, and the comparison of a tuple rejects that
   * domain, as in TLC when the function is written as a tuple. Four paths to the comparison, each with
   * variables and with finer cells: an action ({@code SequenceAndModelValues}), a set that holds both functions
   * ({@code ...Set}), an initial state ({@code ...Init}) and an invariant ({@code ...Invariant}). Every run
   * must end with exit status 1 and the error, and must not print the result of an exploration. In the control
   * ({@code ...Sizes}) the domains differ in size and the comparison is answered: 2 states, as in TLC.
   */
  @Test
  public void sequenceComparedWithAFunctionOnModelValues() throws Exception {
    for (String path : new String[] {"", "Set", "Init", "Invariant"}) {
      for (String cells : new String[] {"variables", "fine"}) {
        String name = "SequenceAndModelValues" + path;
        Map<String, String> r = run(name, "--bound", "4", "--cells", cells);
        String what = name + " (" + cells + ")\n" + r.get("output");
        assertEquals(what, "1", r.get("exit"));
        assertTrue(what, r.get("error").contains("with non-integer"));
        assertEquals(what, null, r.get("completeGraphs"));
        assertEquals(what, null, r.get("invariantViolations"));
      }
    }
    for (String cells : new String[] {"variables", "fine"}) {
      Map<String, String> r = run("SequenceAndModelValuesSizes", "--bound", "4", "--cells", cells);
      assertEquals(r.get("output"), "0", r.get("exit"));
      assertEquals("2", r.get("states"));
      assertEquals("0", r.get("invariantViolations"));
    }
  }
}
