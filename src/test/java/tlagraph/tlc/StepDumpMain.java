package tlagraph.tlc;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import tlagraph.core.Step;

/**
 * Prints every reachable state of a specification with the read and write maps of its steps, over an explicit,
 * fixed set of cells, so that two ways of writing one protocol can be compared state by state.
 *
 * <p>The specification is explored with cells finer than variables. Every family key of a read map is replaced by
 * explicit entries, one for every cell of the family that the read map does not list, with the absent value.
 * Which cells a family has is decided here, by rules written for the two protocols this program is used on, and
 * not by the system's own interpretation of its keys:
 * <ul>
 *   <li>{@code X has *} is every cell {@code X has e};</li>
 *   <li>{@code S has {"S" where "t" = "b"}*} is every cell {@code S has e} whose element {@code e} is a record
 *       with the field {@code t} equal to {@code "b"}.</li>
 * </ul>
 * Any other family key is an error.
 *
 * <p>With the argument {@code one-set} the cells of the single set {@code S} are renamed: {@code S has e}
 * becomes {@code Sa has e} if the field {@code t} of {@code e} is {@code "a"} and {@code Sb has e} if it is
 * {@code "b"}. The output of the one-set protocol read through its filter must then be the output of the
 * protocol written with the two sets {@code Sa} and {@code Sb}.
 *
 * <p>Output, after a line {@code step-dump:}: for every state, in the order of the texts, a line
 * {@code state <cells>} followed by a line {@code step <rank> R<reads> W<writes>} for each of its steps. One
 * process handles one specification.
 */
public final class StepDumpMain {
  private StepDumpMain() {}

  /** The text that marks, in the canonical text of a record, the field {@code t} with the value {@code "a"}. */
  private static final String TYPE_A = "\"t\" :> \"a\"";
  /** The text that marks, in the canonical text of a record, the field {@code t} with the value {@code "b"}. */
  private static final String TYPE_B = "\"t\" :> \"b\"";
  /** The family key of the one-set protocol's filter by the type {@code "b"}. */
  private static final String FILTER_B = "S has {\"S\" where \"t\" = \"b\"}*";

  /** Whether the cell is in the family, by the rules of the class comment. */
  private static boolean inFamily(String key, String cell) {
    if (key.equals(FILTER_B)) {
      return cell.startsWith("S has ") && cell.contains(TYPE_B);
    }
    if (key.endsWith(" has *") && !key.contains("{")) {
      return cell.startsWith(key.substring(0, key.length() - 1));
    }
    throw new IllegalStateException("a family key this program has no rule for: " + key);
  }

  /** The name of a cell of the one-set protocol in the two-set protocol; other names are unchanged. */
  private static String rename(String cell, boolean oneSet) {
    if (!oneSet || !cell.startsWith("S has ")) {
      return cell;
    }
    String element = cell.substring("S has ".length());
    if (element.contains(TYPE_A)) {
      return "Sa has " + element;
    }
    if (element.contains(TYPE_B)) {
      return "Sb has " + element;
    }
    throw new IllegalStateException("an element of neither type: " + cell);
  }

  /** A map with its cells renamed, in the order of the new names. */
  private static SortedMap<String, Object> renamed(Map<String, Object> cells, boolean oneSet) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (Map.Entry<String, Object> e : cells.entrySet()) {
      out.put(rename(e.getKey(), oneSet), e.getValue());
    }
    return out;
  }

  /**
   * Explores the specification {@code args[0]} with the configuration {@code args[1]} and prints the dump.
   * Further arguments: {@code filters} turns on the reading of sets through filters, {@code one-set} the
   * renaming of the cells of {@code S}.
   */
  public static void main(String[] args) {
    boolean filters = false;
    boolean oneSet = false;
    for (int i = 2; i < args.length; i++) {
      filters |= args[i].equals("filters");
      oneSet |= args[i].equals("one-set");
    }
    TlcSystem sys = new TlcSystem(new File(args[0]), new File(args[1]));
    sys.filters(filters);
    sys.fineCells(new HashSet<>());
    // The reachable states with their steps, and every cell that a state has or a step names.
    Map<TlcSystem.State, List<Step<TlcSystem.State>>> stepsAt = new java.util.LinkedHashMap<>();
    ArrayDeque<TlcSystem.State> queue = new ArrayDeque<>(sys.initialStates());
    TreeSet<String> universe = new TreeSet<>();
    Set<TlcSystem.State> seen = new HashSet<>(queue);
    while (!queue.isEmpty()) {
      TlcSystem.State s = queue.poll();
      List<Step<TlcSystem.State>> steps = sys.steps(s);
      stepsAt.put(s, steps);
      universe.addAll(sys.cells(s).keySet());
      for (Step<TlcSystem.State> a : steps) {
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
    Object absent = sys.absent();
    TreeMap<String, List<String>> blocks = new TreeMap<>();
    for (Map.Entry<TlcSystem.State, List<Step<TlcSystem.State>>> e : stepsAt.entrySet()) {
      TreeMap<String, Object> cells = new TreeMap<>();
      for (String c : universe) {
        cells.put(c, absent);
      }
      cells.putAll(sys.cells(e.getKey()));
      List<String> lines = new ArrayList<>();
      for (Step<TlcSystem.State> a : e.getValue()) {
        TreeMap<String, Object> reads = new TreeMap<>();
        for (Map.Entry<String, Object> r : a.reads().entrySet()) {
          if (!Step.isFamily(r.getKey())) {
            reads.put(r.getKey(), r.getValue());
          }
        }
        for (String r : a.reads().keySet()) {
          if (Step.isFamily(r)) {
            for (String c : universe) {
              if (inFamily(r, c)) {
                reads.putIfAbsent(c, absent);
              }
            }
          }
        }
        lines.add("step " + a.token().rank() + " R" + renamed(reads, oneSet) + " W" + renamed(a.writes(), oneSet));
      }
      java.util.Collections.sort(lines);
      blocks.put("state " + renamed(cells, oneSet), lines);
    }
    System.out.println("step-dump:");
    for (Map.Entry<String, List<String>> b : blocks.entrySet()) {
      System.out.println(b.getKey());
      for (String line : b.getValue()) {
        System.out.println(line);
      }
    }
  }
}
