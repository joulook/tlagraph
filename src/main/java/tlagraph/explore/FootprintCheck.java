package tlagraph.explore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;

/**
 * A test of the requirements of {@link TokenSystem} on the reachable states of a system. It is a test, not a
 * proof. It does not try: states that are not reachable, although (FS2) speaks of all states; the footprint a
 * token would have where it has no step; whether {@code steps} gives the same list when called again; whether
 * the equality of states is the equality of their cells. A system can pass it and still not meet the contract.
 *
 * <p>Checked at every reachable state {@code s} and every step {@code a} at {@code s}:
 * <ol>
 *   <li>the read map of {@code a} agrees with {@code s};</li>
 *   <li>the state after {@code a} is {@code s} with the write map applied, and differs from {@code s};</li>
 *   <li>no other step at {@code s} has the token of {@code a};</li>
 *   <li>at every reachable state {@code t} that agrees with the read map of {@code a}: if the write map changes
 *       {@code t}, the token of {@code a} has a step at {@code t} with the same read map and write map; if not,
 *       it has no step at {@code t}.</li>
 * </ol>
 */
public final class FootprintCheck<S> {
  /** The system checked. */
  private final TokenSystem<S> system;
  /** The greatest number of reachable states visited; one more makes {@link #run} throw. */
  private final int maxStates;
  /** The violations found, at most {@link #MAX_VIOLATIONS}. */
  public final List<String> violations = new ArrayList<>();
  /** The number of reachable states visited. */
  public int states;
  /** The number of pairs (step, state) tried for requirement 4. */
  public long pairs;
  /** The greatest number of violations kept in {@link #violations}; later ones are dropped. */
  private static final int MAX_VIOLATIONS = 20;

  /**
   * @param system the system to check
   * @param maxStates the greatest number of reachable states to visit
   */
  public FootprintCheck(TokenSystem<S> system, int maxStates) {
    this.system = system;
    this.maxStates = maxStates;
    this.absent = system.absent();
  }

  /** The value of the cells a valuation leaves out, or null (see {@link TokenSystem#absent}). */
  private final Object absent;

  /** Runs the check. Throws if the system has more than {@code maxStates} reachable states. */
  public FootprintCheck<S> run() {
    Map<S, List<Step<S>>> stepsAt = new LinkedHashMap<>();
    ArrayDeque<S> queue = new ArrayDeque<>();
    for (S s0 : system.initialStates()) {
      if (!stepsAt.containsKey(s0)) {
        if (stepsAt.size() >= maxStates) {
          throw new IllegalStateException("more than " + maxStates + " reachable states");
        }
        stepsAt.put(s0, null);
        queue.add(s0);
      }
    }
    while (!queue.isEmpty()) {
      S s = queue.poll();
      List<Step<S>> steps = system.steps(s);
      stepsAt.put(s, steps);
      for (Step<S> a : steps) {
        if (!stepsAt.containsKey(a.next())) {
          if (stepsAt.size() >= maxStates) {
            throw new IllegalStateException("more than " + maxStates + " reachable states");
          }
          stepsAt.put(a.next(), null);
          queue.add(a.next());
        }
      }
    }
    states = stepsAt.size();
    Map<S, SortedMap<String, Object>> cells = new HashMap<>();
    for (S s : stepsAt.keySet()) {
      cells.put(s, system.cells(s));
    }
    for (Map.Entry<S, List<Step<S>>> e : stepsAt.entrySet()) {
      S s = e.getKey();
      SortedMap<String, Object> cs = cells.get(s);
      Set<Token> seen = new HashSet<>();
      for (Step<S> a : e.getValue()) {
        String where = a.token().name() + " at [" + system.render(s) + "]";
        if (!agrees(cs, a.reads(), a.families())) {
          report("read map does not agree with the state: " + where + " reads " + a.reads());
        }
        TreeMap<String, Object> applied = new TreeMap<>(cs);
        applied.putAll(a.writes());
        if (absent != null) {
          applied.values().removeIf(absent::equals); // a write of the absent value takes the entry away
        } else if (!cs.keySet().containsAll(a.writes().keySet())) {
          report("write to an unknown cell: " + where + " writes " + a.writes());
        }
        if (applied.equals(cs)) {
          report("step that changes nothing: " + where);
        }
        if (!applied.equals(system.cells(a.next()))) {
          report("successor is not the state with the write map applied: " + where + " writes " + a.writes()
              + " gives [" + system.render(a.next()) + "]");
        }
        if (!seen.add(a.token())) {
          report("two steps of one token: " + where);
        }
        for (Map.Entry<S, List<Step<S>>> f : stepsAt.entrySet()) {
          S t = f.getKey();
          SortedMap<String, Object> ct = cells.get(t);
          if (t.equals(s) || !agrees(ct, a.reads(), a.families())) {
            continue;
          }
          pairs++;
          boolean changes = false;
          for (Map.Entry<String, Object> w : a.writes().entrySet()) {
            if (!w.getValue().equals(value(ct, w.getKey()))) {
              changes = true;
            }
          }
          Step<S> same = null;
          for (Step<S> b : f.getValue()) {
            if (b.token().equals(a.token())) {
              same = b;
            }
          }
          if (changes && same == null) {
            report("(FS2) no step: " + where + " reads " + a.reads() + ", but not at [" + system.render(t) + "]");
          } else if (!changes && same != null) {
            report("(FS2) a step where the write map changes nothing: " + where + ", at [" + system.render(t) + "]");
          } else if (same != null && (!same.reads().equals(a.reads()) || !same.writes().equals(a.writes()))) {
            report("(FS2) another footprint: " + where + " " + a.reads() + " " + a.writes() + ", at ["
                + system.render(t) + "] " + same.reads() + " " + same.writes());
          }
        }
      }
    }
    return this;
  }

  /** The value of a cell in a valuation: its entry, or the absent value of the system if it has none. */
  private Object value(SortedMap<String, Object> cells, String cell) {
    Object v = cells.get(cell);
    return v != null ? v : absent;
  }

  /**
   * True if the valuation {@code cells} agrees with the read map {@code reads}: every listed cell has the value the
   * read map gives it (the absent value if the valuation has no entry), and for every family key every cell of the
   * family that the valuation has is listed in the read map. Which cells a family has is decided by
   * {@code families}.
   */
  private boolean agrees(SortedMap<String, Object> cells, SortedMap<String, Object> reads,
      tlagraph.core.Families families) {
    for (Map.Entry<String, Object> r : reads.entrySet()) {
      if (Step.isFamily(r.getKey())) {
        // Every cell of the family that the valuation has must be listed in the read map (with its value,
        // which the other entries check): the others are read as absent.
        String prefix = families.prefix(r.getKey());
        for (String c : cells.tailMap(prefix).keySet()) {
          if (!c.startsWith(prefix)) {
            break;
          }
          if (families.inFamily(r.getKey(), c) && !reads.containsKey(c)) {
            return false;
          }
        }
      } else if (!r.getValue().equals(value(cells, r.getKey()))) {
        return false;
      }
    }
    return true;
  }

  /** Records the violation {@code v}, unless {@link #MAX_VIOLATIONS} have been recorded already. */
  private void report(String v) {
    if (violations.size() < MAX_VIOLATIONS) {
      violations.add(v);
    }
  }
}
