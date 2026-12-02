package tlagraph.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A token system with cells that come and go, seen with a fixed set of cells: every cell that some reachable
 * state has, or that some step at a reachable state reads or writes. A valuation gives the absent value to the
 * cells the state does not have, and a read of a family of cells (see {@link Step}) becomes a read, with the
 * absent value, of every cell of the family that the read map does not list.
 *
 * <p>The states, the tokens and the write maps are those of the given system. Two steps are independent here
 * iff they are in the given system, as long as both are steps at reachable states: a write into a family is a
 * write of one of the cells that the read of the family now lists.
 *
 * <p>The set of cells is found by visiting the reachable states.
 *
 * @param <S> the type of states
 */
public final class ExpandedSystem<S> implements TokenSystem<S> {
  /** The system whose valuations leave out absent cells. */
  private final TokenSystem<S> system;
  /** The value that the given system gives to cells a valuation leaves out; never null. */
  private final Object absent;
  /**
   * The fixed set of cells: every cell of a valuation of a reachable state and every cell read (other than by a family
   * key) or written by a step at a reachable state, sorted by name.
   */
  private final TreeSet<String> universe = new TreeSet<>();
  /** The number of reachable states visited while the set of cells was collected. */
  private final int states;

  /**
   * @param system a system whose {@link TokenSystem#absent} is not null
   * @param maxStates a limit on the number of reachable states visited
   */
  public ExpandedSystem(TokenSystem<S> system, int maxStates) {
    this.system = system;
    this.absent = system.absent();
    if (absent == null) {
      throw new IllegalArgumentException("the system has no absent value");
    }
    Set<S> seen = new HashSet<>(system.initialStates());
    ArrayDeque<S> queue = new ArrayDeque<>(seen);
    while (!queue.isEmpty()) {
      S s = queue.poll();
      universe.addAll(system.cells(s).keySet());
      for (Step<S> a : system.steps(s)) {
        for (String c : a.reads().keySet()) {
          if (!Step.isFamily(c)) {
            universe.add(c);
          }
        }
        universe.addAll(a.writes().keySet());
        if (seen.add(a.next())) {
          if (seen.size() > maxStates) {
            throw new IllegalStateException("more than " + maxStates + " reachable states");
          }
          queue.add(a.next());
        }
      }
    }
    this.states = seen.size();
  }

  /** The number of reachable states visited. */
  public int states() {
    return states;
  }

  /** Returns the initial states of the given system. */
  @Override
  public List<S> initialStates() {
    return system.initialStates();
  }

  /**
   * Returns the steps of the given system with every family read replaced by reads, with the absent value, of the cells
   * of the fixed set that belong to the family and are not listed in the read map. The tokens, write maps and next
   * states are unchanged.
   */
  @Override
  public List<Step<S>> steps(S state) {
    List<Step<S>> out = new ArrayList<>();
    for (Step<S> a : system.steps(state)) {
      TreeMap<String, Object> reads = new TreeMap<>();
      for (Map.Entry<String, Object> r : a.reads().entrySet()) {
        if (!Step.isFamily(r.getKey())) {
          reads.put(r.getKey(), r.getValue());
        }
      }
      for (String r : a.reads().keySet()) {
        if (Step.isFamily(r)) {
          String prefix = a.families().prefix(r);
          for (String c : universe.tailSet(prefix)) {
            if (!c.startsWith(prefix)) {
              break;
            }
            if (a.families().inFamily(r, c)) {
              reads.putIfAbsent(c, absent);
            }
          }
        }
      }
      out.add(new Step<>(a.token(), reads, a.writes(), a.next()));
    }
    return out;
  }

  /**
   * Returns the valuation over the whole fixed set of cells: the valuation of the given system, with the absent value
   * for every cell it leaves out.
   */
  @Override
  public SortedMap<String, Object> cells(S state) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (String c : universe) {
      out.put(c, absent);
    }
    out.putAll(system.cells(state));
    return out;
  }

  /** Returns the printed form that the given system gives the state. */
  @Override
  public String render(S state) {
    return system.render(state);
  }
}
