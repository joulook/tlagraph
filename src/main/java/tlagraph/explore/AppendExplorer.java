package tlagraph.explore;

import java.util.ArrayList;
import java.util.List;
import tlagraph.core.Step;
import tlagraph.core.TokenSystem;

/**
 * The append-only exploration: every consistent graph of the token system is reached by exactly one run.
 *
 * <p>A run is extended only at its end. An append of the action {@code a} is accepted iff, among the events of
 * the new graph that have no successor, the new event has the greatest key (token, then index). On the word of
 * actions this is the test of {@link #accepts}: every action of an event without successor that is independent
 * of {@code a} has a smaller token. The exploration, the test and their correctness are those of
 * {@code Mazurkiewicz/Tla/Enum.lean} ({@code nodes}, {@code acceptB}, {@code stepTops}, {@code mem_nodes_iff},
 * {@code enumC_spec}); this class is a transcription, and is tested against the counts proved there.
 *
 * <p>The theorems there are proved for a finite list of all cells, which they use for two tests only: whether
 * two actions are independent, and whether an action changes the state. For a system with a fixed set of
 * cells this class is that enumeration. For a system whose read maps may read a family of cells (see
 * {@link Step}) the two tests are decided on the family itself, which is equivalent to listing the cells of the
 * family; that the theorems carry over with these tests is argued, not proved in Lean, and is tested against
 * enumerations of all runs.
 *
 * <p>No refused token leaves anything behind: eligibility is asked again at every state. The search keeps one
 * run in memory. It visits every consistent graph, complete or not, so its size is the number of consistent
 * graphs, which can be exponential where the number of complete graphs is small.
 *
 * @param <S> the type of states
 */
public final class AppendExplorer<S> {

  /** Receives the runs of the exploration. A run is given as its list of steps; do not keep the list. */
  public interface Visitor<S> {
    /** Called once for every run of the exploration (every consistent graph), the empty run included. */
    default void onNode(S initial, List<Step<S>> run, S state) {}

    /** Called once for every maximal run of the exploration (every complete graph). */
    default void onComplete(S initial, List<Step<S>> run, S state) {}
  }

  /** Counters of one exploration. */
  public static final class Stats {
    /** Runs of the exploration: the consistent graphs. */
    public long nodes;
    /** Maximal runs of the exploration: the complete graphs. */
    public long complete;
    /** Appends tried. */
    public long tried;
    /** Appends rejected by the test. */
    public long rejected;
    /** Runs that are not maximal and have no accepted append. */
    public long deadEnds;
    /** The greatest length of a run. */
    public int maxLength;

    @Override
    public String toString() {
      return "nodes=" + nodes + " complete=" + complete + " tried=" + tried + " rejected=" + rejected
          + " deadEnds=" + deadEnds + " maxLength=" + maxLength;
    }
  }

  /** Thrown when a run exceeds the bound on its length: the system is not bounded by it. */
  public static final class BoundExceeded extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BoundExceeded(int bound) {
      super("a run of the exploration has more than " + bound + " steps");
    }
  }

  private final TokenSystem<S> system;
  private final int bound;
  private final Visitor<S> visitor;
  private final Stats stats = new Stats();

  /**
   * @param system the token system
   * @param bound the greatest admitted length of a run; a longer run raises {@link BoundExceeded}
   * @param visitor receives the runs
   */
  public AppendExplorer(TokenSystem<S> system, int bound, Visitor<S> visitor) {
    this.system = system;
    this.bound = bound;
    this.visitor = visitor;
  }

  /** The counts so far; after an exception of {@link #run}, those of the part explored. */
  public Stats stats() {
    return stats;
  }

  /** Explores from every initial state. The depth-first search keeps its own stack, so a long run is no deep recursion. */
  public Stats run() {
    for (S s0 : system.initialStates()) {
      explore(s0);
    }
    return stats;
  }

  /**
   * The test of the exploration: every action in {@code tops} that is independent of {@code a} has a smaller
   * token. {@code tops} lists the actions of the events without successor of the graph of the run.
   */
  static <S> boolean accepts(List<Step<S>> tops, Step<S> a) {
    for (Step<S> b : tops) {
      if (b.independentOf(a) && b.token().compareTo(a.token()) >= 0) {
        return false;
      }
    }
    return true;
  }

  /** The actions of the events without successor after one more action. */
  static <S> List<Step<S>> stepTops(List<Step<S>> tops, Step<S> a) {
    List<Step<S>> out = new ArrayList<>(tops.size() + 1);
    for (Step<S> b : tops) {
      if (b.independentOf(a)) {
        out.add(b);
      }
    }
    out.add(a);
    return out;
  }

  /** One node of the search: a state with its steps, the next step to try, and the tops of the run so far. */
  private static final class Frame<S> {
    final List<Step<S>> steps;
    final List<Step<S>> tops;
    int next;
    boolean any;

    Frame(List<Step<S>> steps, List<Step<S>> tops) {
      this.steps = steps;
      this.tops = tops;
    }
  }

  /** Visits a node: counts it, reports it, and returns its frame, or null if the run is maximal. */
  private Frame<S> enter(S s0, S state, List<Step<S>> run, List<Step<S>> tops) {
    stats.nodes++;
    stats.maxLength = Math.max(stats.maxLength, run.size());
    visitor.onNode(s0, run, state);
    List<Step<S>> steps = system.steps(state);
    if (steps.isEmpty()) {
      stats.complete++;
      visitor.onComplete(s0, run, state);
      return null;
    }
    for (int i = 0; i < steps.size(); i++) {
      for (int j = 0; j < i; j++) {
        if (steps.get(i).token().equals(steps.get(j).token())) {
          throw new IllegalStateException("two steps of the token " + steps.get(i).token().name()
              + " at [" + system.render(state) + "]");
        }
      }
    }
    return new Frame<>(steps, tops);
  }

  private void explore(S s0) {
    List<Step<S>> run = new ArrayList<>();
    ArrayList<Frame<S>> stack = new ArrayList<>();
    Frame<S> root = enter(s0, s0, run, new ArrayList<>());
    if (root != null) {
      stack.add(root);
    }
    while (!stack.isEmpty()) {
      Frame<S> f = stack.get(stack.size() - 1);
      if (f.next == f.steps.size()) {
        if (!f.any) {
          stats.deadEnds++;
        }
        stack.remove(stack.size() - 1);
        if (!run.isEmpty()) {
          run.remove(run.size() - 1);
        }
        continue;
      }
      Step<S> a = f.steps.get(f.next++);
      stats.tried++;
      if (!accepts(f.tops, a)) {
        stats.rejected++;
        continue;
      }
      if (run.size() >= bound) {
        throw new BoundExceeded(bound);
      }
      f.any = true;
      run.add(a);
      Frame<S> child = enter(s0, a.next(), run, stepTops(f.tops, a));
      if (child != null) {
        stack.add(child);
      } else {
        run.remove(run.size() - 1);
      }
    }
  }
}
