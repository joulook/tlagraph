package tlagraph.lock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import tlagraph.core.Step;
import tlagraph.core.TokenSystem;

/**
 * The sections of a token system whose tokens are known in advance and have at most one step at a state: one
 * thread per token.
 *
 * <p><b>Threads.</b> One repeating thread for every token that takes a step at some reachable state. A token
 * that never does has no thread. (With no thread at all there is one execution, and it is not blocked.)
 *
 * <p><b>Lock sets.</b> The lock set of a token is every cell that a step of the token reads or writes at some
 * reachable state. It is obtained here by visiting the reachable states, which a real engine cannot do. These
 * are the smallest lock sets under the policy of this engine, an exclusive lock for every cell a section reads
 * or writes; they are not a lower bound for every sound encoding (two sections that only read a common cell
 * need not exclude each other). With {@code global}, every lock set is the set of all cells (one section at a
 * time).
 *
 * <p>An attempt needs the step of the token at a valuation of its lock set only. It is found among the steps of
 * the token at the reachable states that agree with that valuation; by (FS2) they all have the same footprint.
 */
public final class RuleSections<S> implements SectionModel {
  private final SortedMap<String, Object> initial;
  private final List<String> tokenNames = new ArrayList<>();
  private final List<TreeSet<String>> lockSets = new ArrayList<>();
  /** Per thread: the steps of its token at the reachable states, by the valuation of its lock set. */
  private final List<java.util.Map<SortedMap<String, Object>, Attempt>> table = new ArrayList<>();
  /** Per thread: the valuations of its lock set at reachable states (to tell "no step" from "never seen"). */
  private final List<Set<SortedMap<String, Object>>> seen = new ArrayList<>();
  private final boolean global;
  private final int states;

  /**
   * @param system a token system with one initial state
   * @param global true for one lock set made of all cells
   * @param maxStates a limit on the number of reachable states visited
   */
  public RuleSections(TokenSystem<S> system, boolean global, int maxStates) {
    List<S> inits = system.initialStates();
    if (inits.size() != 1) {
      throw new IllegalArgumentException("the lock engine takes one initial state, not " + inits.size());
    }
    this.global = global;
    this.initial = system.cells(inits.get(0));
    // The reachable states and their steps.
    java.util.Map<S, List<Step<S>>> stepsAt = new java.util.LinkedHashMap<>();
    ArrayDeque<S> queue = new ArrayDeque<>();
    stepsAt.put(inits.get(0), null);
    queue.add(inits.get(0));
    java.util.Map<String, Integer> index = new TreeMap<>();
    java.util.Map<String, tlagraph.core.Token> tokens = new java.util.HashMap<>();
    while (!queue.isEmpty()) {
      S s = queue.poll();
      List<Step<S>> steps = system.steps(s);
      stepsAt.put(s, steps);
      for (Step<S> a : steps) {
        String key = String.format("%06d:%s", a.token().rank(), a.token().name());
        index.putIfAbsent(key, 0);
        tokens.putIfAbsent(key, a.token());
        if (!stepsAt.containsKey(a.next())) {
          if (stepsAt.size() >= maxStates) {
            throw new IllegalStateException("more than " + maxStates + " reachable states");
          }
          stepsAt.put(a.next(), null);
          queue.add(a.next());
        }
      }
    }
    this.states = stepsAt.size();
    int n = 0;
    for (String key : index.keySet()) {
      index.put(key, n++);
      tokenNames.add(tokens.get(key).name());
      lockSets.add(new TreeSet<>());
      table.add(new java.util.HashMap<>());
      seen.add(new HashSet<>());
    }
    for (List<Step<S>> steps : stepsAt.values()) {
      for (Step<S> a : steps) {
        TreeSet<String> ls = lockSets.get(index.get(String.format("%06d:%s", a.token().rank(), a.token().name())));
        ls.addAll(a.reads().keySet());
        ls.addAll(a.writes().keySet());
      }
    }
    if (global) {
      for (TreeSet<String> ls : lockSets) {
        ls.clear();
        ls.addAll(initial.keySet());
      }
    }
    for (java.util.Map.Entry<S, List<Step<S>>> e : stepsAt.entrySet()) {
      SortedMap<String, Object> cells = system.cells(e.getKey());
      for (int i = 0; i < n; i++) {
        seen.get(i).add(restrict(cells, lockSets.get(i)));
      }
      for (Step<S> a : e.getValue()) {
        int i = index.get(String.format("%06d:%s", a.token().rank(), a.token().name()));
        Attempt at = new Attempt(a.token(), a.reads(), a.writes());
        Attempt old = table.get(i).put(restrict(cells, lockSets.get(i)), at);
        if (old != null && (!old.reads.equals(at.reads) || !old.writes.equals(at.writes))) {
          throw new IllegalStateException("token " + a.token().name() + " has two footprints at one valuation of "
              + "its lock set: the system does not meet (FS2)");
        }
      }
    }
  }

  private static SortedMap<String, Object> restrict(SortedMap<String, Object> cells, Set<String> to) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (String c : to) {
      out.put(c, cells.get(c));
    }
    return out;
  }

  /** The number of reachable states visited to build the lock sets. */
  public int states() {
    return states;
  }

  /** The name of the token that thread {@code i} runs. */
  public String threadName(int i) {
    return tokenNames.get(i);
  }

  /** True if every lock set is the set of all cells. */
  public boolean global() {
    return global;
  }

  @Override
  public SortedMap<String, Object> initial() {
    return initial;
  }

  @Override
  public int threads() {
    return lockSets.size();
  }

  @Override
  public List<String> lockSet(int i) {
    return new ArrayList<>(lockSets.get(i));
  }

  @Override
  public Attempt attempt(int i, SortedMap<String, Object> view) {
    Attempt a = table.get(i).get(view);
    if (a == null && !seen.get(i).contains(view)) {
      throw new IllegalStateException("thread " + tokenNames.get(i) + " reached a valuation of its lock set that "
          + "no reachable state has: " + view);
    }
    return a;
  }
}
