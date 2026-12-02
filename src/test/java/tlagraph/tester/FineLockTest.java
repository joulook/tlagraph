package tlagraph.tester;

import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * The lock engine of {@code tlagraph.trust} with cells finer than variables ({@link FineLockMain}), release
 * before block and hold and block: the graphs of the program are exactly those of {@link SectionOracle}, each
 * once, {@code SerialSchedules} gives the same set, every projection is the graph of a run, and (release before
 * block) every complete graph is a projection.
 */
public class FineLockTest {

  /** Three specifications with records, sets and functions of functions, in both blocking modes. */
  @Test
  public void specificationsWithFinerCells() throws Exception {
    List<String> failures = new ArrayList<>();
    for (String n : new String[] {"Records", "Sets1", "FunOfFun"}) {
      String spec = new File(FineLockTest.class.getResource("/tester/fine/" + n + "/" + n + ".tla").getPath())
          .getPath();
      for (String form : new String[] {"release", "hold"}) {
        Map<String, String> r = FineCellsTest.process("fine-lock:", "tlagraph.tester.FineLockMain", spec,
            spec.replace(".tla", ".cfg"), "40", form, "per-cell");
        String what = n + " " + form + ": " + r.get("output");
        if (!"0".equals(r.get("lost")) || !"0".equals(r.get("extra")) || !"0".equals(r.get("reportedMoreThanOnce"))
            || !"true".equals(r.get("serialEqualsOracle")) || !"0".equals(r.get("projectionsNotRuns"))
            || !"false".equals(r.get("limitReached"))
            || !(form.equals("hold") || "0".equals(r.get("completeMissing")))) {
          failures.add(what);
        }
      }
    }
    if (!failures.isEmpty()) {
      fail(String.join("\n", failures));
    }
  }
}
