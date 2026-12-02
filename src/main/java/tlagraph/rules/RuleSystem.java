package tlagraph.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;

/**
 * The token system of a list of rules, with one initial state (as {@code Tla.ofRules}). The order of the tokens
 * is the order of the rules. Footprint soundness holds by construction, because a rule's function sees only the cells
 * it lists, provided that function is total and deterministic, has no side effects, and names valid cells.
 */
public final class RuleSystem implements TokenSystem<IntState> {
  private final IntState initial;
  private final List<Rule> rules;
  private final Token[] tokens;

  /**
   * @param initial the initial state
   * @param rules the tokens, in their order
   */
  public RuleSystem(IntState initial, Rule... rules) {
    this.initial = initial;
    this.rules = List.of(rules);
    this.tokens = new Token[rules.length];
    for (int i = 0; i < rules.length; i++) {
      tokens[i] = new Token(i, rules[i].name);
    }
  }

  @Override
  public List<IntState> initialStates() {
    return Collections.singletonList(initial);
  }

  @Override
  public List<Step<IntState>> steps(IntState s) {
    List<Step<IntState>> out = new ArrayList<>();
    for (int i = 0; i < rules.size(); i++) {
      Rule r = rules.get(i);
      int[] masked = new int[s.size()];
      TreeMap<String, Object> reads = new TreeMap<>();
      for (int c : r.reads) {
        masked[c] = s.get(c);
        reads.put(cell(c), s.get(c));
      }
      int[][] ws = r.body.apply(new IntState(masked));
      if (ws == null) {
        continue;
      }
      TreeMap<String, Object> writes = new TreeMap<>();
      int[] next = s.copy();
      boolean changes = false;
      for (int[] w : ws) {
        if (writes.containsKey(cell(w[0]))) {
          continue;
        }
        writes.put(cell(w[0]), w[1]);
        if (s.get(w[0]) != w[1]) {
          changes = true;
        }
        next[w[0]] = w[1];
      }
      if (changes) {
        out.add(new Step<>(tokens[i], reads, writes, new IntState(next)));
      }
    }
    return out;
  }

  @Override
  public SortedMap<String, Object> cells(IntState s) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (int c = 0; c < s.size(); c++) {
      out.put(cell(c), s.get(c));
    }
    return out;
  }

  private static String cell(int c) {
    return String.format("c%03d", c);
  }
}
