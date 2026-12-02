package tlagraph.explore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import tlagraph.core.Step;
import tlagraph.core.TokenSystem;

/**
 * The reference enumeration: every run of the token system, without any reduction.
 *
 * <p>It collects the graphs of all runs (the consistent graphs), the graphs of the maximal runs (the complete
 * graphs, the semantics), and the states reached. It is exponential and exists to test the other explorations on
 * small systems.
 *
 * @param <S> the type of states
 */
public final class ReferenceExplorer<S> {
  /** The token system whose runs are enumerated. */
  private final TokenSystem<S> system;
  /** The greatest admitted number of steps of a run. */
  private final int bound;

  /** The graphs of all runs. */
  public final Set<RunGraph> consistent = new LinkedHashSet<>();
  /** The graphs of the maximal runs. */
  public final Set<RunGraph> complete = new LinkedHashSet<>();
  /** The valuations of the states reached. */
  public final Set<SortedMap<String, Object>> states = new LinkedHashSet<>();
  /** The number of runs. */
  public long runs;
  /** The number of maximal runs. */
  public long maximalRuns;

  /**
   * @param system the system whose runs are enumerated
   * @param bound the greatest length of a run; a longer run is an error
   */
  public ReferenceExplorer(TokenSystem<S> system, int bound) {
    this.system = system;
    this.bound = bound;
  }

  /** Enumerates every run from every initial state and fills the result fields; returns this. */
  public ReferenceExplorer<S> run() {
    for (S s0 : system.initialStates()) {
      explore(s0);
    }
    return this;
  }

  /** Visits a run: records its graph and state, and returns the steps at its end (empty if it is maximal). */
  private List<Step<S>> enter(SortedMap<String, Object> initial, S state, List<Step<S>> run) {
    runs++;
    states.add(system.cells(state));
    RunGraph g = RunGraph.of(initial, run);
    consistent.add(g);
    List<Step<S>> steps = system.steps(state);
    if (steps.isEmpty()) {
      maximalRuns++;
      complete.add(g);
    } else if (run.size() >= bound) {
      throw new AppendExplorer.BoundExceeded(bound);
    }
    return steps;
  }

  /** Depth-first over all runs, with a stack of its own (a long run is no deep recursion). */
  private void explore(S s0) {
    SortedMap<String, Object> initial = system.cells(s0);
    List<Step<S>> run = new ArrayList<>();
    ArrayList<List<Step<S>>> stepsAt = new ArrayList<>();
    ArrayList<int[]> nextAt = new ArrayList<>();
    stepsAt.add(enter(initial, s0, run));
    nextAt.add(new int[1]);
    while (!stepsAt.isEmpty()) {
      int top = stepsAt.size() - 1;
      List<Step<S>> steps = stepsAt.get(top);
      int[] next = nextAt.get(top);
      if (next[0] == steps.size()) {
        stepsAt.remove(top);
        nextAt.remove(top);
        if (!run.isEmpty()) {
          run.remove(run.size() - 1);
        }
        continue;
      }
      Step<S> a = steps.get(next[0]++);
      run.add(a);
      stepsAt.add(enter(initial, a.next(), run));
      nextAt.add(new int[1]);
    }
  }
}
