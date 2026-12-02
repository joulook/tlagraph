package tlagraph.tester;

import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Reads of a set variable through a filter on record fields ({@code --cells fine --filters}) on specifications
 * written to break the rule (resources {@code /tester/filters/}).
 *
 * <p>The rule: an existential {@code \E m \in S : m.f1 = c1 /\ ... /\ R}, evaluated as a predicate on the current
 * state, with {@code S} a set variable written directly and every {@code ci} a string, number or Boolean literal,
 * reads only the elements of {@code S} that the leading tests admit (the present ones, and the absence of all
 * others they admit). The same holds for a set constructor with such a condition and for a universal quantifier
 * whose body is an implication with such tests as its antecedent. Any other construct over {@code S} reads the
 * whole set.
 *
 * <p>Three groups of specifications. In the specifications whose names start with {@code F}, P records the value
 * of an existential, a set constructor or a universal quantifier of an admitted form; with filters P must have
 * fewer complete graphs than with finer cells alone. In those whose names start with {@code W}, the condition
 * has a form the rule does not admit (a comparison with a variable, a constant, a parameter, a LET, a
 * disjunction, a reversed or bracketed test, an implication under an existential, ENABLED, a bound that is not
 * the variable, and others); filters must change nothing. The specifications whose names start with {@code H}
 * combine filters with other features: representations of one record, model values, several initial states,
 * whole writes, finer writes of the same set, instantiation, lazily evaluated values, ENABLED, UNCHANGED,
 * witnesses, a protocol and an invariant that fails.
 *
 * <p>For every specification, in both filter modes (with and without {@code --witnesses}): the number of states
 * and the invariant verdict are TLC's own ({@code -deadlock -continue -workers 1}, run separately) without the
 * optional checks; with {@code --reference} and {@code --footprints} both checks pass; and {@link FineC2Main} with
 * filters (every run enumerated, every adjacent pair of steps that {@code Step.independentOf} calls independent
 * swapped and replayed) finds no failed swap and as many classes of maximal runs as complete graphs.
 */
public class FilterAttackTest {

  /** Each specification with TLC's number of distinct states and whether TLC finds the invariant violated. */
  private static final Object[][] CASES = {
    {"FContradiction", 64, false}, {"FFilterAndWhole", 78, false}, {"FInChoose", 80, false}, {"FInLambda", 92, false},
    {"FForall", 80, false}, {"FSetBuilder", 92, false},
    {"FInnerUsesOuter", 80, false}, {"FInSetBuilder", 88, false}, {"FNegTwo", 88, false}, {"FNested", 78, false},
    {"FNestedSecond", 72, false}, {"FParams", 92, false}, {"FParenthesized", 80, false}, {"FRepeated", 88, false},
    {"FTrueTail", 92, false}, {"FTwoFilters", 80, false}, {"FTwoTests", 80, false}, {"FType", 92, false},
    {"FVarInBody", 90, false}, {"FWholeInBody", 84, false},
    {"WBracket", 92, false}, {"WConstant", 92, false}, {"WDisjunction", 92, false}, {"WEnabled", 92, false},
    {"WIfBody", 92, false}, {"WImplication", 88, false}, {"WInequality", 92, false},
    {"WLambda", 92, false}, {"WLet", 92, false}, {"WLetBinder", 80, false}, {"WNegatedAtom", 92, false},
    {"WNotTheVariable", 92, false}, {"WOperatorBound", 92, false}, {"WOtherBinder", 92, false},
    {"WOuterBinder", 78, false}, {"WOuterBinderLate", 78, false}, {"WParam", 92, false}, {"WReversed", 92, false},
    {"WSubset", 92, false}, {"WVariable", 87, false},
    {"HEmpty", 9, false}, {"HEnabled", 175, false}, {"HInstance", 142, false}, {"HLazy", 225, false},
    {"HLazyNested", 490, false}, {"HLiterals", 625, false}, {"HModelValues", 52, false},
    {"HRepresentations", 16, false}, {"HSetOfRecords", 50, false}, {"HTwoInit", 35, false}, {"HUnchanged", 28, false},
    {"HVotes", 432, false}, {"HViolated", 50, true}, {"HWholeWrites", 68, false}, {"HWitnesses", 58, false},
    {"HWriteSameSet", 21, false},
  };

  /** The two filter modes: without and with witnesses. */
  private static final String[][] MODES = {
    {"--cells", "fine", "--filters"}, {"--cells", "fine", "--filters", "--witnesses"},
  };

  /** The results of {@code tlagraph.Main} by specification and options, so that a run is made once. */
  private static final Map<String, Map<String, String>> RUNS = new HashMap<>();

  /** The path of the specification {@code /tester/filters/<name>/<name>.tla}. */
  static String path(String name) {
    return new File(FilterAttackTest.class.getResource("/tester/filters/" + name + "/" + name + ".tla").getPath())
        .getPath();
  }

  /**
   * The result of {@code tlagraph.Main} on a specification with a bound of 30 and the given options, made once
   * for each specification and list of options.
   */
  static synchronized Map<String, String> main(String name, String... options) throws Exception {
    String key = name + " " + Arrays.toString(options);
    Map<String, String> r = RUNS.get(key);
    if (r == null) {
      List<String> args = new ArrayList<>(List.of("tlagraph.Main", path(name), "--bound", "30"));
      args.addAll(Arrays.asList(options));
      r = FineCellsTest.process("tlagraph:", args.toArray(new String[0]));
      RUNS.put(key, r);
    }
    return r;
  }

  /** Whether a run found the invariant violated. */
  private static boolean violated(Map<String, String> r) {
    return r.get("invariantViolations") != null && !"0".equals(r.get("invariantViolations"));
  }

  /** Both filter modes, without the optional checks: TLC's number of states and invariant verdict. */
  @Test
  public void statesAndVerdictsAreTlcs() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      for (String[] mode : MODES) {
        Map<String, String> r = main((String) c[0], mode);
        String what = c[0] + " " + Arrays.toString(mode);
        if (!String.valueOf(c[1]).equals(r.get("states"))) {
          failures.add(what + ": states " + r.get("states") + ", TLC " + c[1] + " " + r.get("error"));
        }
        if (violated(r) != (Boolean) c[2]) {
          failures.add(what + ": invariant violated " + violated(r) + ", TLC " + c[2]);
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /** Both filter modes with the reference exploration and the footprint check: both pass. */
  @Test
  public void referenceAndFootprintsAgree() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      for (String[] mode : MODES) {
        List<String> options = new ArrayList<>(Arrays.asList(mode));
        options.addAll(List.of("--reference", "--footprints", "20000"));
        Map<String, String> r = main((String) c[0], options.toArray(new String[0]));
        String what = c[0] + " " + options;
        if (!"0".equals(r.get("footprint.violations"))) {
          failures.add(what + ": footprint violations " + r.get("footprint.violations") + ": "
              + r.get("footprint.violation.0"));
        }
        if (!"true".equals(r.get("reference.agrees"))) {
          failures.add(what + ": reference agrees " + r.get("reference.agrees") + " " + r.get("error"));
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * {@link FineC2Main} with filters, without and with witnesses: no swap of independent steps fails, both orders
   * end in the same state, and the classes of maximal runs are as many as the complete graphs.
   */
  @Test
  public void swapsOfIndependentStepsReplay() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      String spec = path((String) c[0]);
      for (String witnesses : new String[] {"", "witnesses"}) {
        Map<String, String> r = FineCellsTest.process("fine-c2:", "tlagraph.tester.FineC2Main", spec,
            spec.replace(".tla", ".cfg"), "30", "fine", "", witnesses, "filters");
        String what = c[0] + " " + (witnesses.isEmpty() ? "filters" : "filters, witnesses");
        if (r.containsKey("skip")) {
          failures.add(what + ": skipped: " + r.get("skip"));
          continue;
        }
        if (!"0".equals(r.get("swapFailures")) || !"0".equals(r.get("lastStateFailures"))) {
          failures.add(what + ": swaps fail: " + r.get("swapFailures") + " " + r.get("swapFailure.0") + " / "
              + r.get("lastStateFailures") + "\n" + r.get("output"));
        } else if (r.get("classesOfMaximalRuns") == null
            || !r.get("classesOfMaximalRuns").equals(r.get("completeGraphs"))) {
          failures.add(what + ": classes of maximal runs " + r.get("classesOfMaximalRuns") + ", complete graphs "
              + r.get("completeGraphs"));
        } else if (!"ok".equals(r.get("runGraphCheck")) || !"ok".equals(r.get("appendCheck"))) {
          failures.add(what + ": RunGraph check " + r.get("runGraphCheck") + "; append check "
              + r.get("appendCheck"));
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * The forms the rule does not admit read the whole set: in the specifications whose names start with
   * {@code W}, filters leave the number of complete graphs of finer cells unchanged; in those whose names start
   * with {@code F}, they lower it.
   */
  @Test
  public void onlyAdmittedFormsReadLess() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      String name = (String) c[0];
      if (name.startsWith("H")) {
        continue;
      }
      long withFilters = Long.parseLong(main(name, MODES[0]).get("completeGraphs"));
      long without = Long.parseLong(main(name, "--cells", "fine").get("completeGraphs"));
      if (name.startsWith("W") && withFilters != without) {
        failures.add(name + ": complete graphs " + withFilters + " with filters, " + without + " without");
      }
      if (name.startsWith("F") && withFilters >= without) {
        failures.add(name + ": complete graphs " + withFilters + " with filters, " + without + " without");
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }

  /**
   * The lock engine of {@code tlagraph.trust} with finer cells and filters, in both forms, on small
   * specifications: every projection is a consistent graph, every complete graph is a projection, and no graph
   * of the program of sections is run twice.
   */
  @Test
  public void lockEngineWithFilters() throws Exception {
    List<String> failures = new ArrayList<>();
    for (String name : new String[] {"HEmpty", "HRepresentations", "HViolated"}) {
      for (String[] form : new String[][] {{"--native"}, {"--native", "--hold"}}) {
        List<String> args = new ArrayList<>(List.of(path(name), "--bound", "30", "--fine-cells", "--filters"));
        args.addAll(Arrays.asList(form));
        Map<String, String> r = LockAttackTest.runMain("tlagraph.lock.LockMain", "tlagraph-lock:",
            args.toArray(new String[0]));
        if (!"true".equals(r.get("sound")) || !"true".equals(r.get("complete"))
            || !"true".equals(r.get("eachProgramGraphOnce"))) {
          failures.add(name + " " + Arrays.toString(form) + ": sound " + r.get("sound") + ", complete "
              + r.get("complete") + ", each program graph once " + r.get("eachProgramGraphOnce") + "\n"
              + r.get("output"));
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }
}
