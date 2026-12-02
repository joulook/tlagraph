package tlagraph.research;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import tlagraph.core.Step;
import tlagraph.core.TokenSystem;
import tlagraph.rules.IntState;
import tlagraph.rules.Suite;

/**
 * Not a test: a measurement. How many classes do the runs of a model have when two events may also be swapped
 * although they write a common cell, provided they write the same value there?
 *
 * <p>Two adjacent events {@code a b} of a run, {@code a} taken at state {@code s}, are swapped if their tokens
 * differ, neither writes a cell the other reads, their write maps agree on the cells both write, and each of
 * them changes {@code s} at a cell the other does not write. (Without a common written cell this is the usual
 * independence.) The swapped word is replayed: it must be a run with the same events and the same last state,
 * else a failure is counted.
 *
 * <p>Printed per model: the maximal runs, their classes under the usual independence (the complete graphs),
 * their classes under the wider relation, the same two numbers for all runs, and the failures.
 */
public final class SameValueWrites {
  private SameValueWrites() {}

  /**
   * A union-find structure over runs, each run named by {@link SameValueWrites#name}; a class is a set of runs
   * that are equivalent under the relation whose swaps were merged.
   */
  private static final class Uf {
    /** The parent of every element added so far; a root is its own parent. */
    final Map<String, String> parent = new HashMap<>();

    /** Returns the root of the class of {@code x}, adding {@code x} as a class of its own if it is new. */
    String find(String x) {
      parent.putIfAbsent(x, x);
      String r = x;
      while (!parent.get(r).equals(r)) {
        r = parent.get(r);
      }
      String c = x;
      while (!parent.get(c).equals(r)) {
        String n = parent.get(c);
        parent.put(c, r);
        c = n;
      }
      return r;
    }

    /** Merges the classes of {@code a} and {@code b}. */
    void union(String a, String b) {
      parent.put(find(a), find(b));
    }

    /** Returns the number of distinct classes the elements of {@code of} fall into. */
    int classes(Set<String> of) {
      Set<String> roots = new HashSet<>();
      for (String x : of) {
        roots.add(find(x));
      }
      return roots.size();
    }
  }

  /** Names a run by the sequence of its tokens, each as {@code rank/name;}: two runs with one name are one word. */
  private static <S> String name(List<Step<S>> run) {
    StringBuilder sb = new StringBuilder();
    for (Step<S> a : run) {
      sb.append(a.token().rank()).append('/').append(a.token().name()).append(';');
    }
    return sb.toString();
  }

  /** Returns true if the two sets of cells have no element in common. */
  private static boolean disjoint(Set<String> a, Set<String> b) {
    for (String x : a) {
      if (b.contains(x)) {
        return false;
      }
    }
    return true;
  }

  /** 0: not swappable; 1: usual independence; 2: only by the wider relation. */
  private static <S> int relation(Step<S> a, Step<S> b, SortedMap<String, Object> s) {
    if (a.token().equals(b.token())) {
      return 0;
    }
    if (!disjoint(a.writes().keySet(), b.reads().keySet()) || !disjoint(b.writes().keySet(), a.reads().keySet())) {
      return 0;
    }
    Set<String> common = new HashSet<>(a.writes().keySet());
    common.retainAll(b.writes().keySet());
    if (common.isEmpty()) {
      return 1;
    }
    for (String c : common) {
      if (!a.writes().get(c).equals(b.writes().get(c))) {
        return 0;
      }
    }
    return changesOutside(a, common, s) && changesOutside(b, common, s) ? 2 : 0;
  }

  /**
   * Returns true if step {@code a} writes, at some cell outside {@code common}, a value different from the value
   * of that cell in {@code s}: the step has an effect that the other step of the pair does not overwrite.
   */
  private static <S> boolean changesOutside(Step<S> a, Set<String> common, SortedMap<String, Object> s) {
    for (Map.Entry<String, Object> w : a.writes().entrySet()) {
      if (!common.contains(w.getKey()) && !w.getValue().equals(s.get(w.getKey()))) {
        return true;
      }
    }
    return false;
  }

  /** The step of the system at {@code state} with the token and maps of {@code a}, or null. */
  private static <S> Step<S> same(TokenSystem<S> sys, S state, Step<S> a) {
    for (Step<S> b : sys.steps(state)) {
      if (b.token().equals(a.token()) && b.reads().equals(a.reads()) && b.writes().equals(a.writes())) {
        return b;
      }
    }
    return null;
  }

  /**
   * Enumerates depth-first every run from {@code state} (the system must be bounded) and appends each one, the
   * empty run included, to {@code runs}, its states (the first state included) to {@code statesOf}, and whether
   * it is maximal to {@code maximal}; the three lists stay index-aligned.
   *
   * @param run the steps of the current run; restored on return
   * @param states the states of the current run, starting with its first state; restored on return
   */
  private static <S> void collect(TokenSystem<S> sys, S state, List<Step<S>> run, List<S> states,
      List<List<Step<S>>> runs, List<List<S>> statesOf, List<Boolean> maximal) {
    List<Step<S>> steps = sys.steps(state);
    runs.add(new ArrayList<>(run));
    statesOf.add(new ArrayList<>(states));
    maximal.add(steps.isEmpty());
    for (Step<S> a : steps) {
      run.add(a);
      states.add(a.next());
      collect(sys, a.next(), run, states, runs, statesOf, maximal);
      run.remove(run.size() - 1);
      states.remove(states.size() - 1);
    }
  }

  /**
   * Measures one model from its first initial state: enumerates all runs, merges the runs related by one swap of
   * adjacent events under the usual independence and, separately, under the wider relation, and counts the
   * swaps whose replay does not give a run with the same last state as failures.
   *
   * @param model the name printed at the start of the line
   * @param sys the system, whose runs must be finite
   * @return one line with the numbers listed in the class comment
   */
  static <S> String measure(String model, TokenSystem<S> sys) {
    S s0 = sys.initialStates().get(0);
    List<List<Step<S>>> runs = new ArrayList<>();
    List<List<S>> statesOf = new ArrayList<>();
    List<Boolean> maximal = new ArrayList<>();
    List<S> st = new ArrayList<>();
    st.add(s0);
    collect(sys, s0, new ArrayList<>(), st, runs, statesOf, maximal);
    Uf usual = new Uf();
    Uf wider = new Uf();
    Set<String> all = new HashSet<>();
    Set<String> max = new HashSet<>();
    int failures = 0;
    int widerSwaps = 0;
    for (int r = 0; r < runs.size(); r++) {
      List<Step<S>> run = runs.get(r);
      List<S> states = statesOf.get(r);
      String n = name(run);
      all.add(n);
      if (maximal.get(r)) {
        max.add(n);
      }
      usual.find(n);
      wider.find(n);
      for (int i = 0; i + 1 < run.size(); i++) {
        Step<S> a = run.get(i);
        Step<S> b = run.get(i + 1);
        int rel = relation(a, b, sys.cells(states.get(i)));
        if (rel == 0) {
          continue;
        }
        // Replay b then a from the state before a.
        Step<S> b2 = same(sys, states.get(i), b);
        Step<S> a2 = b2 == null ? null : same(sys, b2.next(), a);
        if (a2 == null || !sys.cells(a2.next()).equals(sys.cells(states.get(i + 2)))) {
          failures++;
          continue;
        }
        List<Step<S>> swapped = new ArrayList<>(run);
        swapped.set(i, b2);
        swapped.set(i + 1, a2);
        String m = name(swapped);
        if (rel == 1) {
          usual.union(n, m);
        } else {
          widerSwaps++;
        }
        wider.union(n, m);
      }
    }
    return String.format("%-8s maximal runs %6d  graphs %4d  wider classes %4d | all runs %7d  graphs %5d  "
        + "wider classes %5d | swaps by the wider relation only %5d  failures %d",
        model, max.size(), usual.classes(max), wider.classes(max), all.size(), usual.classes(all),
        wider.classes(all), widerSwaps, failures);
  }

  /**
   * Prints the line of {@link #measure} for every model of {@link Suite}; the large model {@code TP3} is measured
   * only if some argument is given.
   *
   * @param args any argument includes {@code TP3}
   */
  public static void main(String[] args) {
    for (Suite.Model m : Suite.models()) {
      if (m.name.equals("TP3") && args.length == 0) {
        continue;
      }
      System.out.println(SameValueWrites.<IntState>measure(m.name, m.system));
    }
  }
}
