package tlagraph.tester;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import tlagraph.core.Step;
import tlagraph.core.TokenSystem;
import tlagraph.explore.AppendExplorer;
import tlagraph.explore.RunGraph;

/**
 * An oracle: every run of a token system (as a word of actions from an initial state), and the classes
 * of runs under swapping adjacent independent actions, by brute force (union-find over the set of runs). It does
 * not use {@link RunGraph} and does not trust {@link Step#independentOf}.
 */
public final class Oracle<S> {

  /** Thrown when the system has too many runs or longer runs than the bound. */
  public static final class TooBig extends RuntimeException {
    private static final long serialVersionUID = 1L;

    TooBig(String m) {
      super(m);
    }
  }

  private final TokenSystem<S> sys;
  private final int bound;
  private final int maxRuns;

  /** Run id by (initial index, word). */
  final Map<List<String>, Integer> ids = new HashMap<>();
  final List<List<String>> words = new ArrayList<>();
  final List<List<Step<S>>> stepsOf = new ArrayList<>();
  final List<Boolean> maximal = new ArrayList<>();
  final List<Integer> initOf = new ArrayList<>();
  private int[] parent;
  /** Swaps of adjacent independent actions that are not runs (the diamond fails). */
  public final List<String> diamondFailures = new ArrayList<>();
  /** States reachable (BFS). */
  public final Set<S> states = new LinkedHashSet<>();

  /** True: two adjacent steps are swapped when {@link Step#independentOf} says so (families included). */
  public boolean stepIndependence;
  /** The state at the end of every run, by run id. */
  final List<S> lastStates = new ArrayList<>();
  /** Swaps whose swapped word is a run that ends in another state. */
  public final List<String> lastStateFailures = new ArrayList<>();

  public Oracle(TokenSystem<S> sys, int bound, int maxRuns) {
    this.sys = sys;
    this.bound = bound;
    this.maxRuns = maxRuns;
  }

  /** The text of an action: token, read map, write map. */
  static String action(Step<?> a) {
    return a.token().rank() + "\u0001" + a.token().name() + "\u0001" + a.reads() + "\u0001" + a.writes();
  }

  /** Independence, written again. */
  public static boolean independent(Step<?> a, Step<?> b) {
    if (a.token().rank() == b.token().rank() && a.token().name().equals(b.token().name())) {
      return false;
    }
    return disjoint(a.writes(), b.reads()) && disjoint(a.writes(), b.writes()) && disjoint(b.writes(), a.reads());
  }

  /**
   * True if no key of {@code writes} is a key of {@code other}; a key of {@code other} that ends with "*" (a
   * read of a whole family of cells) meets every written cell whose name starts with the part before it.
   */
  private static boolean disjoint(SortedMap<String, ?> writes, SortedMap<String, ?> other) {
    for (String c : writes.keySet()) {
      if (other.containsKey(c)) {
        return false;
      }
      for (String k : other.keySet()) {
        if (k.endsWith("*") && c.startsWith(k.substring(0, k.length() - 1))) {
          return false;
        }
      }
    }
    return true;
  }

  public Oracle<S> run() {
    List<S> inits = sys.initialStates();
    for (int i = 0; i < inits.size(); i++) {
      List<String> w = new ArrayList<>();
      w.add("#init" + i);
      enumerate(i, inits.get(i), w, new ArrayList<>());
    }
    parent = new int[words.size()];
    for (int i = 0; i < parent.length; i++) {
      parent[i] = i;
    }
    for (int id = 0; id < words.size(); id++) {
      List<String> w = words.get(id);
      List<Step<S>> st = stepsOf.get(id);
      for (int i = 0; i + 1 < st.size(); i++) {
        boolean ind = stepIndependence ? st.get(i).independentOf(st.get(i + 1)) : independent(st.get(i), st.get(i + 1));
        if (ind) {
          List<String> w2 = new ArrayList<>(w);
          Collections.swap(w2, i + 1, i + 2);
          Integer other = ids.get(w2);
          if (other == null) {
            diamondFailures.add(w.toString().replace('\u0001', ' ') + " at " + i);
          } else {
            union(id, other);
            List<String> p1 = new ArrayList<>(w.subList(0, i + 3));
            List<String> p2 = new ArrayList<>(w2.subList(0, i + 3));
            Integer a1 = ids.get(p1);
            Integer a2 = ids.get(p2);
            if (a1 != null && a2 != null && !lastStates.get(a1).equals(lastStates.get(a2))) {
              lastStateFailures.add(w.toString().replace('\u0001', ' ') + " at " + i);
            }
          }
        }
      }
    }
    // BFS of states
    ArrayDeque<S> q = new ArrayDeque<>();
    for (S s : inits) {
      if (states.add(s)) {
        q.add(s);
      }
    }
    while (!q.isEmpty()) {
      S s = q.poll();
      for (Step<S> a : sys.steps(s)) {
        if (states.add(a.next())) {
          q.add(a.next());
        }
      }
    }
    return this;
  }

  private void enumerate(int init, S state, List<String> w, List<Step<S>> st) {
    if (words.size() >= maxRuns) {
      throw new TooBig("more than " + maxRuns + " runs");
    }
    List<Step<S>> steps = sys.steps(state);
    ids.put(new ArrayList<>(w), words.size());
    lastStates.add(state);
    words.add(new ArrayList<>(w));
    stepsOf.add(new ArrayList<>(st));
    maximal.add(steps.isEmpty());
    initOf.add(init);
    if (!steps.isEmpty() && st.size() >= bound) {
      throw new TooBig("a run longer than " + bound);
    }
    for (Step<S> a : steps) {
      w.add(action(a));
      st.add(a);
      enumerate(init, a.next(), w, st);
      w.remove(w.size() - 1);
      st.remove(st.size() - 1);
    }
  }

  private int find(int x) {
    while (parent[x] != x) {
      parent[x] = parent[parent[x]];
      x = parent[x];
    }
    return x;
  }

  private void union(int a, int b) {
    parent[find(a)] = find(b);
  }

  /** The class of a run given by its initial index and steps; -1 if it is not a run. */
  public int classOf(int init, List<Step<S>> run) {
    List<String> w = new ArrayList<>();
    w.add("#init" + init);
    for (Step<S> a : run) {
      w.add(action(a));
    }
    Integer id = ids.get(w);
    return id == null ? -1 : find(id);
  }

  public int runCount() {
    return words.size();
  }

  /** The classes of all runs. */
  public Set<Integer> classes() {
    Set<Integer> out = new HashSet<>();
    for (int i = 0; i < words.size(); i++) {
      out.add(find(i));
    }
    return out;
  }

  /** The classes that contain a maximal run. */
  public Set<Integer> completeClasses() {
    Set<Integer> out = new HashSet<>();
    for (int i = 0; i < words.size(); i++) {
      if (maximal.get(i)) {
        out.add(find(i));
      }
    }
    return out;
  }

  /** Classes that mix maximal and non-maximal runs (impossible under the contract). */
  public int mixedClasses() {
    Map<Integer, Set<Boolean>> m = new HashMap<>();
    for (int i = 0; i < words.size(); i++) {
      m.computeIfAbsent(find(i), k -> new HashSet<>()).add(maximal.get(i));
    }
    int n = 0;
    for (Set<Boolean> b : m.values()) {
      if (b.size() > 1) {
        n++;
      }
    }
    return n;
  }

  /**
   * Checks RunGraph equality against the classes both ways. Returns a description of the first disagreement, or
   * null.
   */
  public String checkRunGraph() {
    Map<RunGraph, Integer> classByGraph = new HashMap<>();
    Map<Integer, RunGraph> graphByClass = new HashMap<>();
    List<S> inits = sys.initialStates();
    for (int i = 0; i < words.size(); i++) {
      RunGraph g = RunGraph.of(sys.cells(inits.get(initOf.get(i))), stepsOf.get(i));
      int c = find(i);
      Integer c0 = classByGraph.putIfAbsent(g, c);
      if (c0 != null && c0 != c) {
        return "RunGraph too coarse: one graph for two classes, run " + words.get(i);
      }
      RunGraph g0 = graphByClass.putIfAbsent(c, g);
      if (g0 != null && !g0.equals(g)) {
        return "RunGraph too fine: one class, two graphs, run " + words.get(i);
      }
    }
    return null;
  }

  /** Runs AppendExplorer and checks it against the classes. Returns a description of a failure, or null. */
  public String checkAppend() {
    List<S> inits = sys.initialStates();
    Map<S, Integer> initIdx = new HashMap<>();
    for (int i = 0; i < inits.size(); i++) {
      initIdx.put(inits.get(i), i);
    }
    Map<Integer, Integer> nodeVisits = new HashMap<>();
    Map<Integer, Integer> completeVisits = new HashMap<>();
    List<String> errors = new ArrayList<>();
    Set<S> seenStates = new HashSet<>();
    Set<List<String>> visitedWords = new HashSet<>();
    Set<List<String>> completeWords = new HashSet<>();
    AppendExplorer.Stats st;
    try {
      st = new AppendExplorer<>(sys, bound, new AppendExplorer.Visitor<S>() {
        @Override
        public void onNode(S s0, List<Step<S>> run, S state) {
          seenStates.add(state);
          visitedWords.add(word(initIdx.get(s0), run));
          int c = classOf(initIdx.get(s0), run);
          if (c < 0) {
            errors.add("visited a word that is not a run: " + run);
          }
          nodeVisits.merge(c, 1, Integer::sum);
        }

        @Override
        public void onComplete(S s0, List<Step<S>> run, S state) {
          completeWords.add(word(initIdx.get(s0), run));
          int c = classOf(initIdx.get(s0), run);
          completeVisits.merge(c, 1, Integer::sum);
        }
      }).run();
    } catch (AppendExplorer.BoundExceeded e) {
      return "append: " + e.getMessage();
    }
    if (!errors.isEmpty()) {
      return errors.get(0);
    }
    for (Map.Entry<Integer, Integer> e : nodeVisits.entrySet()) {
      if (e.getValue() > 1) {
        return "class visited " + e.getValue() + " times: " + example(e.getKey());
      }
    }
    for (Map.Entry<Integer, Integer> e : completeVisits.entrySet()) {
      if (e.getValue() > 1) {
        return "complete class visited " + e.getValue() + " times: " + example(e.getKey());
      }
    }
    for (int c : classes()) {
      if (!nodeVisits.containsKey(c)) {
        return "class never visited: " + example(c);
      }
    }
    for (int c : completeClasses()) {
      if (!completeVisits.containsKey(c)) {
        return "complete class never visited: " + example(c);
      }
    }
    if (!completeVisits.keySet().equals(completeClasses())) {
      return "onComplete on a non-complete class";
    }
    if (!seenStates.equals(states)) {
      return "states differ: append " + seenStates.size() + " vs BFS " + states.size();
    }
    long accepted = st.nodes - inits.size();
    if (st.tried != accepted + st.rejected) {
      return "stats: tried " + st.tried + " != accepted " + accepted + " + rejected " + st.rejected;
    }
    Set<List<String>> parents = new HashSet<>();
    int maxLen = 0;
    for (List<String> w : visitedWords) {
      if (w.size() > 1) {
        parents.add(w.subList(0, w.size() - 1));
      }
      maxLen = Math.max(maxLen, w.size() - 1);
    }
    long dead = 0;
    for (List<String> w : visitedWords) {
      if (!completeWords.contains(w) && !parents.contains(w)) {
        dead++;
      }
    }
    if (dead != st.deadEnds) {
      return "stats: deadEnds " + st.deadEnds + ", counted " + dead;
    }
    if (maxLen != st.maxLength) {
      return "stats: maxLength " + st.maxLength + ", counted " + maxLen;
    }
    if (st.nodes != classes().size() || st.complete != completeClasses().size()) {
      return "stats " + st + " vs classes " + classes().size() + "/" + completeClasses().size();
    }
    return null;
  }

  private static <S> List<String> word(int init, List<Step<S>> run) {
    List<String> w = new ArrayList<>();
    w.add("#init" + init);
    for (Step<S> a : run) {
      w.add(action(a));
    }
    return w;
  }

  private String example(int c) {
    for (int i = 0; i < words.size(); i++) {
      if (find(i) == c) {
        return words.get(i).toString().replace('\u0001', ' ');
      }
    }
    return "?";
  }
}
