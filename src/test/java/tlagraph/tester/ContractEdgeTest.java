package tlagraph.tester;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import org.junit.Test;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;
import tlagraph.explore.AppendExplorer;
import tlagraph.explore.FootprintCheck;
import tlagraph.explore.ReferenceExplorer;
import tlagraph.explore.RunGraph;
import tlagraph.rules.IntState;

/**
 * Systems that violate the contract in one point each (does FootprintCheck see it, what does the
 * exploration do), and systems that meet it in unusual ways (step order, ties, values).
 */
public class ContractEdgeTest {

  /** A hand-written system over int cells c0..c(k-1): each token is a function from a state to a step or null. */
  static final class Hand implements TokenSystem<IntState> {
    final List<IntState> inits;
    final List<Function<IntState, Step<IntState>>> tokens = new ArrayList<>();

    Hand(IntState... inits) {
      this.inits = Arrays.asList(inits);
    }

    Hand add(Function<IntState, Step<IntState>> f) {
      tokens.add(f);
      return this;
    }

    @Override
    public List<IntState> initialStates() {
      return inits;
    }

    @Override
    public List<Step<IntState>> steps(IntState s) {
      List<Step<IntState>> out = new ArrayList<>();
      for (Function<IntState, Step<IntState>> f : tokens) {
        Step<IntState> a = f.apply(s);
        if (a != null) {
          out.add(a);
        }
      }
      return out;
    }

    @Override
    public SortedMap<String, Object> cells(IntState s) {
      TreeMap<String, Object> m = new TreeMap<>();
      for (int i = 0; i < s.size(); i++) {
        m.put("c" + i, s.get(i));
      }
      return m;
    }
  }

  static Map<String, Object> m(Object... kv) {
    Map<String, Object> out = new HashMap<>();
    for (int i = 0; i < kv.length; i += 2) {
      out.put((String) kv[i], kv[i + 1]);
    }
    return out;
  }

  static IntState set(IntState s, int c, int v) {
    int[] a = new int[s.size()];
    for (int i = 0; i < a.length; i++) {
      a[i] = s.get(i);
    }
    a[c] = v;
    return new IntState(a);
  }

  /** x := y (reads y) and y := 1 (if y = 0); with {@code declareRead} false, the read of y is not declared. */
  static Hand copyAndSet(boolean declareRead) {
    Token tA = new Token(0, "A");
    Token tB = new Token(1, "B");
    return new Hand(new IntState(5, 0))
        .add(s -> s.get(0) == s.get(1) ? null
            : new Step<>(tA, declareRead ? m("c1", s.get(1)) : m(), m("c0", s.get(1)), set(s, 0, s.get(1))))
        .add(s -> s.get(1) != 0 ? null : new Step<>(tB, m("c1", 0), m("c1", 1), set(s, 1, 1)));
  }

  static int appendStates(TokenSystem<IntState> sys, int bound) {
    java.util.Set<IntState> st = new java.util.HashSet<>();
    new AppendExplorer<>(sys, bound, new AppendExplorer.Visitor<IntState>() {
      @Override
      public void onNode(IntState s0, List<Step<IntState>> run, IntState state) {
        st.add(state);
      }
    }).run();
    return st.size();
  }

  @Test
  public void missedReadIsCaughtAndLosesStates() {
    Hand ok = copyAndSet(true);
    Hand bad = copyAndSet(false);
    assertEquals(0, new FootprintCheck<>(ok, 100).run().violations.size());
    assertEquals(5, appendStates(ok, 10)); // [5,0] [0,0] [5,1] [1,1] [0,1]
    assertEquals(5, new Oracle<>(ok, 10, 1000).run().states.size());
    FootprintCheck<IntState> fc = new FootprintCheck<>(bad, 100).run();
    assertFalse("FootprintCheck must see the missed read", fc.violations.isEmpty());
    // observed: the exploration loses [1,1] (B;A is pruned as if A were independent of B)
    assertEquals(5, new Oracle<>(bad, 10, 1000).run().states.size());
    assertEquals(4, appendStates(bad, 10));
  }

  @Test
  public void writeMapMissingACellIsCaught() {
    Token t = new Token(0, "A");
    Hand h = new Hand(new IntState(0, 0))
        .add(s -> s.get(0) == 0 ? new Step<>(t, m("c0", 0), m("c0", 1), new IntState(1, 1)) : null);
    assertFalse(new FootprintCheck<>(h, 100).run().violations.isEmpty());
  }

  @Test
  public void wrongReadValueIsCaught() {
    Token t = new Token(0, "A");
    Hand h = new Hand(new IntState(0))
        .add(s -> s.get(0) == 0 ? new Step<>(t, m("c0", 7), m("c0", 1), new IntState(1)) : null);
    assertFalse(new FootprintCheck<>(h, 100).run().violations.isEmpty());
  }

  @Test
  public void twoStepsOfOneTokenAreCaught() {
    Token t = new Token(0, "A");
    Hand h = new Hand(new IntState(0))
        .add(s -> s.get(0) == 0 ? new Step<>(t, m("c0", 0), m("c0", 1), new IntState(1)) : null)
        .add(s -> s.get(0) == 0 ? new Step<>(new Token(0, "A"), m("c0", 0), m("c0", 2), new IntState(2)) : null);
    assertFalse(new FootprintCheck<>(h, 100).run().violations.isEmpty());
  }

  @Test
  public void stutteringStepIsCaught() {
    Token t = new Token(0, "A");
    Hand h = new Hand(new IntState(0))
        .add(s -> new Step<>(t, m(), m("c0", 0), new IntState(0)));
    assertFalse(new FootprintCheck<>(h, 100).run().violations.isEmpty());
  }

  /**
   * A repeated initial state violates "without repetition"; FootprintCheck does not test it, and the exploration
   * visits every graph twice (observed).
   */
  @Test
  public void repeatedInitialStateIsNotCaught() {
    Hand h = copyAndSet(true);
    Hand twice = new Hand(new IntState(5, 0), new IntState(5, 0));
    twice.tokens.addAll(h.tokens);
    assertEquals(0, new FootprintCheck<>(twice, 100).run().violations.size());
    AppendExplorer.Stats one = new AppendExplorer<>(h, 10, new AppendExplorer.Visitor<IntState>() {}).run();
    AppendExplorer.Stats two = new AppendExplorer<>(twice, 10, new AppendExplorer.Visitor<IntState>() {}).run();
    assertEquals(2 * one.nodes, two.nodes);
  }

  /** The exploration must not depend on the order in which a system lists its steps. */
  @Test
  public void stepOrderDoesNotMatter() {
    int n = 0;
    for (int i = 0; i < 20000; i++) {
      TableSystem base = TableSystem.random(new Random(777000L + i));
      Random shuffle = new Random(i);
      TokenSystem<IntState> sh = new TokenSystem<IntState>() {
        @Override
        public List<IntState> initialStates() {
          return base.initialStates();
        }

        @Override
        public List<Step<IntState>> steps(IntState s) {
          List<Step<IntState>> l = new ArrayList<>(base.steps(s));
          Collections.shuffle(l, shuffle);
          return l;
        }

        @Override
        public SortedMap<String, Object> cells(IntState s) {
          return base.cells(s);
        }
      };
      Oracle<IntState> o;
      try {
        o = new Oracle<>(sh, 9, 60000).run();
      } catch (Oracle.TooBig e) {
        continue;
      }
      n++;
      String r = o.checkAppend();
      if (r != null) {
        fail("seed " + (777000L + i) + ": " + r + "\n" + base);
      }
    }
    assertTrue(n > 10000);
  }

  /**
   * Values without value equality (arrays) break the contract. AppendExplorer does not look at values;
   * FootprintCheck compares with equals and reports the system; RunGraph compares with equals, so one graph built
   * twice is two graphs.
   */
  @Test
  public void valuesWithoutValueEquality() {
    Token t = new Token(0, "A");
    TokenSystem<IntState> h = new TokenSystem<IntState>() {
      @Override
      public List<IntState> initialStates() {
        return Collections.singletonList(new IntState(0));
      }

      @Override
      public List<Step<IntState>> steps(IntState s) {
        if (s.get(0) != 0) {
          return Collections.emptyList();
        }
        return Collections.singletonList(
            new Step<>(t, m("c0", new int[] {0}), m("c0", new int[] {1}), new IntState(1)));
      }

      @Override
      public SortedMap<String, Object> cells(IntState s) {
        TreeMap<String, Object> mm = new TreeMap<>();
        mm.put("c0", new int[] {s.get(0)});
        return mm;
      }
    };
    FootprintCheck<IntState> fc = new FootprintCheck<>(h, 10).run();
    assertFalse(fc.violations.isEmpty()); // a system error, reported as such: acceptable
    RunGraph k1 = RunGraph.of(h.cells(new IntState(0)), h.steps(new IntState(0)));
    RunGraph k2 = RunGraph.of(h.cells(new IntState(0)), h.steps(new IntState(0)));
    assertFalse("values compared with equals: one graph, two RunGraphs", k1.equals(k2));
  }

  /**
   * A value whose printed form imitates the separators of a printed graph does not make two different graphs
   * (different read sets) equal: graphs are compared by structure, not by text.
   */
  @Test
  public void graphsWithForgedValueTextsDiffer() {
    Token t = new Token(0, "T");
    Object forged = new Object() {
      @Override
      public String toString() {
        return "v<init;c1=1";
      }
    };
    Step<IntState> a = new Step<>(t, m("c0", forged), m("c9", 1), new IntState(0));
    Step<IntState> b = new Step<>(t, m("c0", "v", "c1", 1), m("c9", 1), new IntState(0));
    java.util.TreeMap<String, Object> init = new java.util.TreeMap<>();
    RunGraph ka = RunGraph.of(init, Collections.singletonList(a));
    RunGraph kb = RunGraph.of(init, Collections.singletonList(b));
    assertFalse(ka.equals(kb));
  }

  /** Step copies its maps: changing the caller's map after construction changes nothing. */
  @Test
  public void stepMapsAreCopied() {
    Map<String, Object> r = new HashMap<>(m("c0", 1));
    Map<String, Object> w = new HashMap<>(m("c1", 2));
    Step<IntState> a = new Step<>(new Token(0, "A"), r, w, new IntState(0));
    r.put("c5", 5);
    w.put("c6", 6);
    assertEquals(1, a.reads().size());
    assertEquals(1, a.writes().size());
    try {
      a.reads().put("c7", 7);
      fail("reads() is modifiable");
    } catch (UnsupportedOperationException expected) {
      // ok
    }
    assertNull(a.writes().get("c6"));
  }

  /** Both explorers accept the exact bound and refuse one less. */
  @Test
  public void boundSemanticsOfTheTwoExplorers() {
    // S9 of the suite: P after Q only. Runs: Q;P has length 2.
    Hand h = new Hand(new IntState(0, 0))
        .add(s -> s.get(0) == 1 && s.get(1) == 0
            ? new Step<>(new Token(0, "P"), m("c0", 1), m("c1", 1), set(s, 1, 1)) : null)
        .add(s -> s.get(0) == 0 ? new Step<>(new Token(1, "Q"), m(), m("c0", 1), set(s, 0, 1)) : null);
    new AppendExplorer<>(h, 2, new AppendExplorer.Visitor<IntState>() {}).run();
    new ReferenceExplorer<>(h, 2).run();
    try {
      new ReferenceExplorer<>(h, 1).run();
      fail("reference accepted bound 1");
    } catch (AppendExplorer.BoundExceeded expected) {
      // ok
    }
    try {
      new AppendExplorer<>(h, 1, new AppendExplorer.Visitor<IntState>() {}).run();
      fail("append accepted bound 1");
    } catch (AppendExplorer.BoundExceeded expected) {
      // ok
    }
  }
}
