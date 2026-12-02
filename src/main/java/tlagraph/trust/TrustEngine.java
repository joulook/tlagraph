package tlagraph.trust;

import java.util.LinkedHashMap;
import java.util.Map;
import tlagraph.explore.RunGraph;
import tlagraph.lock.LockEngine;
import tlagraph.lock.SectionModel;

/**
 * The lock engine on the exploration of this package instead of JMC: the program of locked sections of a model
 * is explored by {@link Trust}; every full graph is projected to its successful sections.
 */
public final class TrustEngine {
  private TrustEngine() {}

  /** Counts of the exploration that the other engine does not have. */
  public static final class Extra {
    /** Consistent graphs visited (see {@link Trust.Stats#visited}). */
    public long visited;
    /** Graphs dropped as inconsistent. */
    public long inconsistent;
    /** Revisits considered. */
    public long revisitsConsidered;
    /** Revisits that passed the condition and were made. */
    public long revisitsTaken;
    /** Postponed acquisitions attempted because nothing else could run. */
    public long rescheduled;
    /** Sections given up because they had no step (the experimental "await" form). */
    public long abandoned;
    /** Results in which some thread stopped for ever. */
    public long blockedResults;
    /** All full graphs reached. */
    public long fullGraphs;
    /** Full graphs in which some acquisition read "held" and its thread stopped there. */
    public long withFailedAcquisition;
    /** Among them, those in which the lock was released later: left out of the results. */
    public long gaveUp;
    /** The largest number of events of a full graph. */
    public int maxEvents;
  }

  /**
   * Explores the program of locked sections of {@code model} with {@link Trust} and collects the graphs of the
   * program and their projections, as {@link LockEngine#explore} does with JMC.
   *
   * @param model the sections
   * @param hold "hold and block" instead of "release before block"
   * @param postpone the {@code postpone} treatment of lock acquisitions described in {@link Trust}
   * @param newestHeldOnly the {@code newestHeldOnly} treatment of lock acquisitions described in {@link Trust}
   * @param waitOnRevisit the {@code waitOnRevisit} treatment of lock acquisitions described in {@link Trust}
   * @param maxFull a limit on the number of full graphs
   * @param extra receives the counts that only this engine has
   */
  public static LockEngine.Result explore(SectionModel model, boolean hold, boolean postpone,
      boolean newestHeldOnly, boolean waitOnRevisit, long maxFull, Extra extra) {
    return explore(model, hold, false, postpone, newestHeldOnly, waitOnRevisit, maxFull, extra);
  }

  /** As above; with {@code await}, the experimental form in which a section without a step leaves no events. */
  public static LockEngine.Result explore(SectionModel model, boolean hold, boolean await, boolean postpone,
      boolean newestHeldOnly, boolean waitOnRevisit, long maxFull, Extra extra) {
    LockEngine.Result r = new LockEngine.Result();
    SectionProgram program = new SectionProgram(model, hold);
    if (await) {
      program.awaiting();
    }
    long start = System.nanoTime();
    Trust.Listener listener = g -> {
      extra.fullGraphs++;
      if (await && program.someSectionHasAStepAtTheEnd(g)) {
        // A thread was kept from a section that has a step at the last values (a lock it needs is held for
        // ever by a section that never got one): not a maximal run. Otherwise what is left unfinished at the
        // end, sections holding locks and threads waiting behind them, is sections without a step: no part of
        // the result.
        extra.gaveUp++;
        return;
      }
      if (g.hasFailedAcquisition()) {
        extra.withFailedAcquisition++;
        if (!g.failedAcquisitionsAreFinal()) {
          // A thread gave up on a lock that was released later: not an execution of locks that wait.
          extra.gaveUp++;
          return;
        }
      }
      r.recorded++;
      if (g.someThreadStopped()) {
        extra.blockedResults++;
      }
      r.programGraphs.merge(program.signature(g), 1, Integer::sum);
      java.util.List<tlagraph.core.Step<Object>> run = program.projection(g);
      r.projections.merge(RunGraph.of(model.initial(), run), 1, Integer::sum);
      r.maxLength = Math.max(r.maxLength, run.size());
      extra.maxEvents = Math.max(extra.maxEvents, g.size());
    };
    Trust trust = new Trust(program, postpone, newestHeldOnly, waitOnRevisit, maxFull, listener);
    if (await) {
      trust.forAwait();
    }
    Trust.Stats st;
    try {
      st = trust.run();
    } catch (Trust.LimitReached e) {
      st = trust.stats();
      r.limitReached = true;
    }
    r.millis = (System.nanoTime() - start) / 1_000_000;
    r.executions = r.recorded;
    r.blocked = (int) extra.blockedResults;
    extra.visited = st.visited;
    extra.inconsistent = st.inconsistent;
    extra.revisitsConsidered = st.revisitsConsidered;
    extra.revisitsTaken = st.revisitsTaken;
    extra.rescheduled = st.rescheduled;
    extra.abandoned = st.abandoned;
    return r;
  }

  /** The counts as lines for a command line. */
  public static Map<String, String> lines(Extra x) {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("native.graphsVisited", String.valueOf(x.visited));
    m.put("native.inconsistentDropped", String.valueOf(x.inconsistent));
    m.put("native.revisitsConsidered", String.valueOf(x.revisitsConsidered));
    m.put("native.revisitsTaken", String.valueOf(x.revisitsTaken));
    m.put("native.acquisitionsRescheduled", String.valueOf(x.rescheduled));
    m.put("native.sectionsAbandoned", String.valueOf(x.abandoned));
    m.put("native.fullGraphs", String.valueOf(x.fullGraphs));
    m.put("native.fullGraphsWithFailedAcquisition", String.valueOf(x.withFailedAcquisition));
    m.put("native.fullGraphsLeftOut", String.valueOf(x.gaveUp));
    m.put("native.maxEvents", String.valueOf(x.maxEvents));
    return m;
  }
}
