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
 * Reads of a set variable through a filter on record fields ({@code --cells fine --filters}) by set constructors
 * and guarded universal quantifiers, on specifications written to break the rule (resources
 * {@code /tester/filters2/}).
 *
 * <p>The rule for these constructs: {@code {m \in S : m.f1 = c1 /\ ... /\ R}} and
 * {@code \A m \in S : m.f1 = c1 /\ ... => R}, with {@code S} a set variable written directly and every
 * {@code ci} a string, number or Boolean literal, read only the elements of {@code S} that the tests admit (the
 * present ones, and the absence of all others they admit). The universal quantifier is read this way both when it
 * is evaluated as an expression and when it is a conjunct of an action, where TLC turns its body for every
 * element into a further conjunct. Any other form, and these forms inside {@code ENABLED}, under a prime or over
 * a set declared in an instantiated module, read the whole set.
 *
 * <p>An existential {@code \E m \in S : m.f1 = c1 /\ ... /\ R} that is a conjunct of an action, and so produces
 * its successors, reads the set the same way when witnesses are off.
 *
 * <p>Groups of specifications. Those whose names start with {@code FC}, {@code FA} and {@code FE} use an admitted
 * set constructor, universal quantifier or existential conjunct; with filters they must have fewer complete
 * graphs than with finer cells alone. Those whose names start with {@code WC}, {@code WA} and {@code WE} use a form
 * that reads the whole set, or filters that together admit every element sent; filters must change nothing.
 * Those whose names start with {@code H} combine the constructs with each other, with lazily evaluated sets,
 * with equal values built in different ways and with instantiation. Those whose names start with {@code P} are
 * three protocols, each with a counterpart that keeps one set per class of elements the filters tell apart.
 *
 * <p>For every specification, in both filter modes (with and without {@code --witnesses}): the number of states
 * and the invariant verdict are TLC's own ({@code -deadlock -continue -workers 1}, run separately) without the
 * optional checks; with {@code --reference} and {@code --footprints} both checks pass; and {@link FineC2Main} with
 * filters finds no failed swap and as many classes of maximal runs as complete graphs. For every protocol, the
 * numbers of states, consistent graphs and complete graphs with filters are those of its counterpart with finer
 * cells. For the specifications whose names start with {@code H} and {@code P}, equal states have equal steps
 * however their values were built ({@code tlagraph.tlc.EqualStatesMain}).
 */
public class FilterConstructsTest {

  /** Each specification with TLC's number of distinct states and whether TLC finds the invariant violated. */
  private static final Object[][] CASES = {
    {"FAAssigns", 128, false}, {"FAConjunct", 128, false}, {"FAConsequentDisjunction", 128, false},
    {"FADisjunction", 224, false}, {"FAEmpty", 128, false}, {"FAExpr", 160, false}, {"FANegated", 192, false},
    {"FANestedSame", 128, false}, {"FANestedTwo", 128, false}, {"FAThenUse", 480, false},
    {"FATwoTests", 128, false}, {"FAWholeInBody", 128, false}, {"FAWithExists", 320, false},
    {"FCConjunct", 128, false}, {"FCFilteredAgain", 176, false}, {"FCGuard", 184, false},
    {"FCInFunction", 232, false}, {"FCLetTwice", 208, false}, {"FCMember", 160, false},
    {"FCMemberOther", 128, false}, {"FCStored", 400, false}, {"FCSubset", 208, false}, {"FCUnion", 184, false},
    {"FCWholeInBody", 180, false}, {"FCWithWrite", 160, false},
    {"WAEnabledPrimed", 416, false}, {"WAInWitness", 96, false}, {"WANoImplication", 256, false},
    {"WATwoConjuncts", 128, false}, {"WCCompare", 176, false}, {"WCDisjunction", 208, false},
    {"WCEnabled", 184, false}, {"WCPrimed", 208, false}, {"WCVariable", 168, false},
    {"WCWholeAssign", 160, false},
    {"FEAddsToOther", 144, false}, {"FEAddsToSet", 144, false}, {"FEAssignsSet", 128, false},
    {"FEChooseLet", 496, false}, {"FECompare", 88, false}, {"FEConjunct", 144, false},
    {"FEDisjunction", 240, false}, {"FEInForall", 128, false}, {"FEInIf", 148, false}, {"FELast", 112, false},
    {"FENestedTwo", 104, false}, {"FESplitBody", 224, false}, {"FETwoTests", 80, false},
    {"WEEnabled", 184, false}, {"WEFilterLate", 144, false}, {"WEInstance", 36, false},
    {"WEOuterWhole", 104, false},
    {"HEForallInside", 144, false}, {"HEMemberOther", 64, false}, {"HENestedSame", 104, false},
    {"HENone", 64, false}, {"HETwoConjuncts", 104, false}, {"HEWholeInBody", 196, false},
    {"HInstance", 72, false}, {"HLazyBound", 214, false}, {"HLazyChain", 172, false},
    {"HLazyWrite", 25, false}, {"HRepresentations", 66, false},
    {"PMixed", 72, false}, {"PMixedSplit", 72, false}, {"PQuorum", 159, true}, {"PQuorumSplit", 159, true},
    {"PStops", 252, false}, {"PStopsSplit", 252, false},
  };

  /** The two filter modes: without and with witnesses. */
  private static final String[][] MODES = {
    {"--cells", "fine", "--filters"}, {"--cells", "fine", "--filters", "--witnesses"},
  };

  /** The protocols that read one set through filters, each with its counterpart that has one set per class. */
  private static final String[][] SPLITS = {
    {"PQuorum", "PQuorumSplit"}, {"PStops", "PStopsSplit"}, {"PMixed", "PMixedSplit"},
  };

  /** The results of {@code tlagraph.Main} by specification and options, so that a run is made once. */
  private static final Map<String, Map<String, String>> RUNS = new HashMap<>();

  /** The path of the specification {@code /tester/filters2/<name>/<name>.tla}. */
  static String path(String name) {
    return new File(FilterConstructsTest.class.getResource("/tester/filters2/" + name + "/" + name + ".tla")
        .getPath()).getPath();
  }

  /**
   * The result of {@code tlagraph.Main} on a specification with a bound of 40 and the given options, made once
   * for each specification and list of options.
   */
  static synchronized Map<String, String> main(String name, String... options) throws Exception {
    String key = name + " " + Arrays.toString(options);
    Map<String, String> r = RUNS.get(key);
    if (r == null) {
      List<String> args = new ArrayList<>(List.of("tlagraph.Main", path(name), "--bound", "40"));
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

  /** Fails with the collected failures, one per line, if there are any. */
  private static void check(List<String> failures) {
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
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
    check(failures);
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
    check(failures);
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
            spec.replace(".tla", ".cfg"), "40", "fine", "", witnesses, "filters");
        String what = c[0] + " " + (witnesses.isEmpty() ? "filters" : "filters, witnesses");
        if (r.containsKey("skip")) {
          failures.add(what + ": skipped: " + r.get("skip"));
        } else if (!"0".equals(r.get("swapFailures")) || !"0".equals(r.get("lastStateFailures"))) {
          failures.add(what + ": swaps fail: " + r.get("swapFailures") + " " + r.get("swapFailure.0") + " / "
              + r.get("lastStateFailures"));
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
    check(failures);
  }

  /**
   * In the specifications whose names start with {@code W}, filters leave the number of complete graphs of finer
   * cells unchanged; in those whose names start with {@code F}, they lower it.
   */
  @Test
  public void onlyAdmittedFormsReadLess() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      String name = (String) c[0];
      if (!name.startsWith("W") && !name.startsWith("F")) {
        continue;
      }
      long withFilters = Long.parseLong(main(name, MODES[0]).get("completeGraphs"));
      long without = Long.parseLong(main(name, "--cells", "fine").get("completeGraphs"));
      if (name.startsWith("W") ? withFilters != without : withFilters >= without) {
        failures.add(name + ": complete graphs " + withFilters + " with filters, " + without + " without");
      }
    }
    check(failures);
  }

  /**
   * Each protocol with filters, in both modes, has the numbers of states, consistent graphs and complete graphs
   * of its counterpart with one set per class of elements and finer cells, in the same mode of witnesses.
   */
  @Test
  public void protocolsMatchTheirSplitCounterparts() throws Exception {
    List<String> failures = new ArrayList<>();
    for (String[] pair : SPLITS) {
      for (boolean witnesses : new boolean[] {false, true}) {
        Map<String, String> one = witnesses ? main(pair[0], MODES[1]) : main(pair[0], MODES[0]);
        Map<String, String> split = witnesses ? main(pair[1], "--cells", "fine", "--witnesses")
            : main(pair[1], "--cells", "fine");
        for (String key : new String[] {"states", "consistentGraphs", "completeGraphs"}) {
          if (one.get(key) == null || !one.get(key).equals(split.get(key))) {
            failures.add(pair[0] + (witnesses ? " with witnesses" : "") + ": " + key + " " + one.get(key)
                + ", split " + split.get(key));
          }
        }
      }
    }
    check(failures);
  }

  /**
   * For the specifications whose names start with {@code H} and {@code P}, with filters and without and with
   * witnesses, following every run of up to 8 steps: every state is held in one representation, and every object
   * found for a state has the same steps.
   */
  @Test
  public void equalStatesHaveEqualSteps() throws Exception {
    List<String> failures = new ArrayList<>();
    for (Object[] c : CASES) {
      String name = (String) c[0];
      if (!name.startsWith("H") && !name.startsWith("P")) {
        continue;
      }
      String spec = path(name);
      for (String[] mode : new String[][] {{"fine", "filters"}, {"fine", "witnesses", "filters"}}) {
        List<String> args = new ArrayList<>(List.of("tlagraph.tlc.EqualStatesMain", spec,
            spec.replace(".tla", ".cfg"), "8"));
        args.addAll(Arrays.asList(mode));
        Map<String, String> r = FineCellsTest.process("equal-states:", args.toArray(new String[0]));
        if (!"0".equals(r.get("disagreeing")) || !"0".equals(r.get("exit"))
            || !"1".equals(r.get("mostRepresentations"))) {
          failures.add(name + " " + Arrays.toString(mode) + ": representations " + r.get("mostRepresentations")
              + ", disagreeing " + r.get("disagreeing") + " "
              + r.get("state") + "\n" + r.get("one") + "\n" + r.get("other"));
        }
      }
    }
    check(failures);
  }
}
