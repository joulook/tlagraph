package tlagraph.lock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.mpi_sws.jmc.checker.JmcCheckerConfiguration;
import org.mpi_sws.jmc.checker.JmcFunctionalTestTarget;
import org.mpi_sws.jmc.checker.JmcModelChecker;
import org.mpi_sws.jmc.checker.JmcModelCheckerReport;
import tlagraph.core.Step;
import tlagraph.explore.RunGraph;

/**
 * The lock engine: the program of locked sections of a model, explored by JMC's TruSt as it is.
 *
 * <p>Every execution JMC runs is projected to its successful sections, in the order in which they wrote: a run
 * of the token system. The result is the set of the graphs of these runs, with the number of executions that
 * project to each.
 */
public final class LockEngine {
  /** What one exploration found. */
  public static final class Result {
    /** The number of executions JMC ran. */
    public int executions;
    /**
     * The number of executions JMC reports as blocked (some thread stopped at an assume). JMC counts an
     * execution as blocked when the next one starts: at a limit on the number of executions, this counter may
     * omit the last execution if that execution was blocked.
     */
    public int blocked;
    /** JMC's error message, or null. */
    public String error;
    /** True if JMC stopped because it reached the limit on the number of executions. */
    public boolean limitReached;
    /** The number of executions this engine recorded; it must equal {@link #executions}. */
    public int recorded;
    /** The graphs of the executions of the program of sections (see {@link Signature}), with multiplicity. */
    public final Map<Signature, Integer> programGraphs = new LinkedHashMap<>();
    /** The graphs of the projections, each with the number of executions projecting to it. */
    public final Map<RunGraph, Integer> projections = new LinkedHashMap<>();
    /** The longest projection. */
    public int maxLength;
    /** The wall-clock time of the exploration, in milliseconds. */
    public long millis;
  }

  private LockEngine() {}

  /**
   * @param model the sections
   * @param maxExecutions a limit on the number of executions
   * @param reportPath a directory for JMC's report files
   */
  public static Result explore(SectionModel model, int maxExecutions, String reportPath)
      throws Exception {
    Result r = new Result();
    LockProgram program = new LockProgram(model);
    boolean[] started = new boolean[1];
    Runnable flush = () -> {
      LockProgram.Trace trace = program.takeTrace();
      if (r.recorded == maxExecutions) {
        // The execution after the limit: it only shows that the exploration was not finished at the limit.
        r.limitReached = true;
        return;
      }
      List<Step<Object>> run = new java.util.ArrayList<>(trace.steps);
      r.recorded++;
      r.programGraphs.merge(trace.signature, 1, Integer::sum);
      r.projections.merge(RunGraph.of(model.initial(), run), 1, Integer::sum);
      r.maxLength = Math.max(r.maxLength, run.size());
    };
    JmcCheckerConfiguration config = new JmcCheckerConfiguration.Builder()
        .numIterations(maxExecutions + 1) // one more, to tell "exactly the limit" from "cut at the limit"
        .strategyType("trust")
        .reportPath(reportPath)
        .build();
    long start = System.nanoTime();
    JmcModelCheckerReport report;
    try {
      report = new JmcModelChecker(config).check(new JmcFunctionalTestTarget("locks", () -> {
        if (started[0]) {
          flush.run();
        }
        if (program.failure() != null) {
          // The model failed in the execution before this one: stop the check.
          throw program.failure();
        }
        started[0] = true;
        program.run();
      }));
    } catch (Exception | Error e) {
      if (program.failure() != null) {
        throw program.failure();
      }
      throw e;
    }
    if (started[0]) {
      flush.run();
    }
    if (program.failure() != null) {
      throw program.failure();
    }
    r.millis = (System.nanoTime() - start) / 1_000_000;
    r.executions = report.getTotalIterations() == null ? -1 : report.getTotalIterations();
    r.blocked = report.getBlockedIterations() == null ? -1 : report.getBlockedIterations();
    r.error = report.getErrorMessage();
    r.limitReached = r.limitReached || r.executions > maxExecutions;
    r.executions = Math.min(r.executions, maxExecutions);
    return r;
  }
}
