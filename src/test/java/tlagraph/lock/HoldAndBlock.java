package tlagraph.lock;

import org.mpi_sws.jmc.api.util.concurrent.JmcReentrantLock;
import org.mpi_sws.jmc.api.util.concurrent.JmcThread;
import org.mpi_sws.jmc.api.util.statements.JmcAssume;
import org.mpi_sws.jmc.checker.JmcCheckerConfiguration;
import org.mpi_sws.jmc.checker.JmcFunctionalTestTarget;
import org.mpi_sws.jmc.checker.JmcModelChecker;
import org.mpi_sws.jmc.checker.JmcModelCheckerReport;
import org.mpi_sws.jmc.runtime.JmcRuntimeUtils;

/**
 * Not a test: a program that shows why the lock engine releases its locks before a thread blocks.
 *
 * <p>Two threads, one cell {@code x} with one lock. Thread {@code i} repeats: lock; read {@code x};
 * {@code assume(x = 0)}; write {@code x := i}; unlock. This is the encoding "lock; reads; assume(guard); writes;
 * unlock" of the tokens {@code P: x = 0 /\ x' = 1} and {@code Q: x = 0 /\ x' = 2}. The thread whose second
 * section fails its assume is blocked while it holds the lock; the other thread then waits for the lock for
 * ever.
 *
 * <p>Observed with JMC at commit c0806023 (2026-12-02): after the first thread blocks, no task can be scheduled;
 * {@code TrustStrategy.nextTask} builds a choice with no task and {@code Algo.updateExternalValue} (Algo.java:214)
 * throws a NullPointerException in the scheduler thread, which ends; the check never returns. Run with a
 * timeout:
 *
 * <pre>
 *   timeout 20 java -cp target/test-classes:target/classes:$(cat target/cp.txt) tlagraph.lock.HoldAndBlock
 * </pre>
 */
public final class HoldAndBlock {
  private HoldAndBlock() {}

  private static final class Cell {
    int v;

    int get() {
      int o = v;
      JmcRuntimeUtils.readEvent("tlagraph/lock/HoldAndBlock$Cell", "v", "I", this);
      return o;
    }

    void set(int x) {
      v = x;
      JmcRuntimeUtils.writeEvent(x, "tlagraph/lock/HoldAndBlock$Cell", "v", "I", this);
    }
  }

  private static void program() {
    Cell x = new Cell();
    x.set(0);
    JmcReentrantLock lock = new JmcReentrantLock();
    JmcThread[] ts = new JmcThread[2];
    for (int i = 1; i <= 2; i++) {
      final int val = i;
      ts[i - 1] = new JmcThread(() -> {
        while (true) {
          lock.lock();
          int cur = x.get();
          JmcAssume.assume(cur == 0);
          x.set(val);
          lock.unlock();
        }
      });
    }
    for (JmcThread t : ts) {
      t.start();
    }
    for (JmcThread t : ts) {
      try {
        t.join1();
      } catch (InterruptedException e) {
        throw new IllegalStateException(e);
      }
    }
  }

  public static void main(String[] args) throws Exception {
    JmcCheckerConfiguration config = new JmcCheckerConfiguration.Builder()
        .numIterations(1000).strategyType("trust").reportPath("target/jmc-report").build();
    JmcModelCheckerReport r = new JmcModelChecker(config).check(
        new JmcFunctionalTestTarget("hold-and-block", HoldAndBlock::program));
    System.out.println("executions=" + r.getTotalIterations() + " blocked=" + r.getBlockedIterations());
  }
}
