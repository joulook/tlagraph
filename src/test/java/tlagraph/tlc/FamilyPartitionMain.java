package tlagraph.tlc;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tlagraph.core.Step;
import tlagraph.explore.RunGraph;

/**
 * Checks the system's interpretation of its family keys against a second interpretation written here, on all
 * maximal runs of a small specification explored with finer cells and filters.
 *
 * <p>Every maximal run is turned into two graphs. The first is the graph of the run as the system gives its
 * steps, with family keys in the read maps: its sources come from the system's own membership function. The
 * second is the graph of the same run after every family key has been replaced by explicit entries for the
 * cells the rule of this class puts into the family ({@link #inFamily}); that graph has no family key and uses
 * no membership function of the system. Two runs must have the same first graph exactly when they have the
 * same second graph. An incorrect membership answer is detected by this comparison when it changes the partition
 * of the maximal runs enumerated here; agreement does not establish that every single answer is right, nor that
 * the steps and the construction of graphs, which both sides share, are.
 *
 * <p>For that reason every single answer is compared as well: for every family key that occurs in a read map
 * of a reachable step and every cell that a reachable state has or a reachable step names, the system's
 * membership function must give the answer of the rule of this class, also for cells that are never written.
 *
 * <p>The rule of this class reads the text of an element as a flat record (fields with strings, model values,
 * numbers or Booleans as values). It is meant for specifications whose set elements are such records, and refuses any
 * other element.
 *
 * <p>Output, after a line {@code family-partition:}: the number of maximal runs, of classes of runs under each
 * of the two graphs, of runs on which the two disagree, and of pairs of a family key and a cell compared and
 * answered differently. One process handles one specification.
 */
public final class FamilyPartitionMain {
  private FamilyPartitionMain() {}

  /** One test of a filtered family key: a quoted field name, an equals sign, and a literal. */
  private static final Pattern TEST =
      Pattern.compile("\"(\\w+)\" = (\"(?:[^\"\\\\]|\\\\.)*\"|-?\\d+|TRUE|FALSE)");

  /** The canonical text of a string, a model value, a number or a Boolean. */
  private static final String VALUE = "(@?\"(?:[^\"\\\\]|\\\\.)*\"|-?\\d+|TRUE|FALSE)";

  /** The canonical text of a record whose fields hold strings, model values, numbers or Booleans. */
  private static final Pattern FLAT_RECORD = Pattern.compile(
      "\\(\"\\w+\" :> " + VALUE + "( @@ \"\\w+\" :> " + VALUE + ")*\\)");

  /** The kind of a value by its text: a string, a model value, a Boolean or a number. */
  private static char kind(String literal) {
    return literal.startsWith("\"") ? 's' : literal.startsWith("@") ? 'm'
        : literal.equals("TRUE") || literal.equals("FALSE") ? 'b' : 'n';
  }

  /**
   * The rule of this class for the cells of a family. The key {@code X has *} stands for every cell
   * {@code X has e}. A key {@code X has {... where "f1" = c1 and "f2" = c2 ...}*} stands for the cells
   * {@code X has e} whose element, read as the text of a record, passes the tests in order: a test passes if the
   * field is there with the constant as its value; the element is in the family at once if the field is not
   * there or holds a value of another kind (a model value is of a kind of its own); and it is out of the family
   * at the first field that holds another value of the constant's kind.
   */
  static boolean inFamily(String key, String cell) {
    String variable = key.substring(0, key.indexOf(" has "));
    String prefix = variable + " has ";
    if (!cell.startsWith(prefix)) {
      return false;
    }
    if (key.equals(prefix + "*")) {
      return true;
    }
    String element = cell.substring(prefix.length());
    if (!FLAT_RECORD.matcher(element).matches()) {
      throw new IllegalStateException("the rule of this program is for flat records, not for " + element);
    }
    Matcher tests = TEST.matcher(key.substring(key.indexOf(" where ")));
    while (tests.find()) {
      String field = tests.group(1);
      String constant = tests.group(2);
      Matcher value = Pattern.compile("\"" + field + "\" :> " + VALUE).matcher(element);
      if (!value.find() || kind(value.group(1)) != kind(constant)) {
        return true;
      }
      if (!value.group(1).equals(constant)) {
        return false;
      }
    }
    return true;
  }

  /** The step with every family key of its read map replaced by entries for the cells of the family. */
  private static Step<TlcSystem.State> explicit(Step<TlcSystem.State> a, TreeSet<String> universe, Object absent) {
    TreeMap<String, Object> reads = new TreeMap<>();
    for (Map.Entry<String, Object> r : a.reads().entrySet()) {
      if (!Step.isFamily(r.getKey())) {
        reads.put(r.getKey(), r.getValue());
      }
    }
    for (String key : a.reads().keySet()) {
      if (Step.isFamily(key)) {
        for (String c : universe) {
          if (inFamily(key, c)) {
            reads.putIfAbsent(c, absent);
          }
        }
      }
    }
    return new Step<>(a.token(), reads, a.writes(), a.next());
  }

  /** The numbers this program prints, filled while the runs are enumerated. */
  private static final class Counts {
    /** The number of maximal runs. */
    long runs;
    /** The number of runs whose two graphs are paired differently from an earlier run with one of them. */
    long mismatches;
    /** For every graph built from the system's steps, the graph built by the rule for the runs that have it. */
    final Map<RunGraph, RunGraph> ruleGraphOf = new HashMap<>();
    /** For every graph built by the rule, the graph built from the system's steps for the runs that have it. */
    final Map<RunGraph, RunGraph> systemGraphOf = new HashMap<>();
    /** The number of pairs of a family key and a cell on which the system and the rule were compared. */
    long pairs;
    /** The number of those pairs on which the system's answer differs from the rule's. */
    long pointwiseMismatches;
  }

  /**
   * Explores the specification {@code args[0]} with the configuration {@code args[1]}, with finer cells and
   * filters, and with witnesses if {@code args[2]} is {@code witnesses}; prints the comparison and exits with
   * status 1 if the two interpretations disagree on a run.
   */
  public static void main(String[] args) {
    TlcSystem sys = new TlcSystem(new File(args[0]), new File(args[1]));
    sys.witnesses(args.length > 2 && args[2].equals("witnesses"));
    sys.filters(true);
    sys.fineCells(new HashSet<>());
    TreeSet<String> universe = new TreeSet<>();
    Set<TlcSystem.State> seen = new HashSet<>(sys.initialStates());
    ArrayDeque<TlcSystem.State> queue = new ArrayDeque<>(seen);
    while (!queue.isEmpty()) {
      TlcSystem.State s = queue.poll();
      universe.addAll(sys.cells(s).keySet());
      for (Step<TlcSystem.State> a : sys.steps(s)) {
        for (String c : a.reads().keySet()) {
          if (!Step.isFamily(c)) {
            universe.add(c);
          }
        }
        universe.addAll(a.writes().keySet());
        if (seen.add(a.next())) {
          queue.add(a.next());
        }
      }
    }
    Counts counts = new Counts();
    // Every single answer of the system's membership function, against the rule.
    Set<String> compared = new HashSet<>();
    for (TlcSystem.State s : seen) {
      for (Step<TlcSystem.State> a : sys.steps(s)) {
        for (String key : a.reads().keySet()) {
          if (Step.isFamily(key) && compared.add(key)) {
            for (String c : universe) {
              counts.pairs++;
              if (a.families().inFamily(key, c) != inFamily(key, c)) {
                counts.pointwiseMismatches++;
              }
            }
          }
        }
      }
    }
    for (TlcSystem.State s0 : sys.initialStates()) {
      TreeMap<String, Object> cells = new TreeMap<>();
      for (String c : universe) {
        cells.put(c, sys.absent());
      }
      cells.putAll(sys.cells(s0));
      extend(sys, universe, s0, cells, s0, new ArrayList<>(), new ArrayList<>(), counts);
    }
    System.out.println("family-partition:");
    System.out.println("runs=" + counts.runs);
    System.out.println("classesBySystem=" + counts.ruleGraphOf.size());
    System.out.println("classesByRule=" + counts.systemGraphOf.size());
    System.out.println("mismatches=" + counts.mismatches);
    System.out.println("pairs=" + counts.pairs);
    System.out.println("pointwiseMismatches=" + counts.pointwiseMismatches);
    System.exit(counts.mismatches == 0 && counts.pointwiseMismatches == 0
        && counts.ruleGraphOf.size() == counts.systemGraphOf.size() ? 0 : 1);
  }

  /**
   * Extends the run that has reached {@code s} by every step in turn and, where the run is maximal, records its
   * two graphs.
   *
   * @param s0 the initial state of the run, and {@code cells0} its valuation over the fixed set of cells
   * @param run the steps so far as the system gives them, and {@code explicitRun} the same steps with their
   *     families written out
   */
  private static void extend(TlcSystem sys, TreeSet<String> universe, TlcSystem.State s0,
      TreeMap<String, Object> cells0, TlcSystem.State s, List<Step<TlcSystem.State>> run,
      List<Step<TlcSystem.State>> explicitRun, Counts counts) {
    List<Step<TlcSystem.State>> steps = sys.steps(s);
    if (steps.isEmpty()) {
      counts.runs++;
      RunGraph system = RunGraph.of(sys.cells(s0), run);
      RunGraph rule = RunGraph.of(cells0, explicitRun);
      RunGraph oldRule = counts.ruleGraphOf.putIfAbsent(system, rule);
      RunGraph oldSystem = counts.systemGraphOf.putIfAbsent(rule, system);
      if ((oldRule != null && !oldRule.equals(rule)) || (oldSystem != null && !oldSystem.equals(system))) {
        counts.mismatches++;
      }
      return;
    }
    if (run.size() > 60) {
      throw new IllegalStateException("a run longer than 60 steps");
    }
    for (Step<TlcSystem.State> a : steps) {
      run.add(a);
      explicitRun.add(explicit(a, universe, sys.absent()));
      extend(sys, universe, s0, cells0, a.next(), run, explicitRun, counts);
      run.remove(run.size() - 1);
      explicitRun.remove(explicitRun.size() - 1);
    }
  }
}
