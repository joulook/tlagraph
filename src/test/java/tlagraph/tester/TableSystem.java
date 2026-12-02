package tlagraph.tester;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;
import tlagraph.rules.IntState;

/**
 * A random token system given by tables (independent of {@code RuleSystem}). Every rule reads a set
 * of cells and, for each valuation of them, is undefined or writes fixed values to a fixed set of cells. Such a
 * system meets the contract of {@link TokenSystem} by construction: the read map is the whole input of the table.
 * Several initial states are allowed.
 */
public final class TableSystem implements TokenSystem<IntState> {

  /** One rule: reads, writes and the table. */
  public static final class TRule {
    final Token token;
    final int[] reads;
    final int[] writes;
    /** Key: the values of the read cells; value: the values written, or absent if undefined. */
    final Map<List<Integer>, int[]> table;

    TRule(Token token, int[] reads, int[] writes, Map<List<Integer>, int[]> table) {
      this.token = token;
      this.reads = reads;
      this.writes = writes;
      this.table = table;
    }

    TRule withTable(Map<List<Integer>, int[]> t) {
      return new TRule(token, reads, writes, t);
    }

    @Override
    public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append(token.rank()).append(':').append(token.name()).append(" R").append(Arrays.toString(reads))
          .append(" W").append(Arrays.toString(writes)).append(" {");
      for (Map.Entry<String, int[]> e : new TreeMap<>(tableSorted()).entrySet()) {
        sb.append(e.getKey()).append("->").append(Arrays.toString(e.getValue())).append(' ');
      }
      return sb.append('}').toString();
    }

    private Map<String, int[]> tableSorted() {
      Map<String, int[]> m = new HashMap<>();
      for (Map.Entry<List<Integer>, int[]> e : table.entrySet()) {
        m.put(e.getKey().toString(), e.getValue());
      }
      return m;
    }
  }

  final int cells;
  final List<IntState> initial;
  final List<TRule> rules;

  public TableSystem(int cells, List<IntState> initial, List<TRule> rules) {
    this.cells = cells;
    this.initial = initial;
    this.rules = rules;
  }

  /** A random system. */
  public static TableSystem random(Random rnd) {
    int k = 1 + rnd.nextInt(5);
    int v = 2 + rnd.nextInt(3);
    int m = 1 + rnd.nextInt(7);
    double undef = 0.1 + 0.7 * rnd.nextDouble();
    boolean monotone = rnd.nextInt(10) < 7; // every step increases the sum of the cells: bounded
    boolean rich = rnd.nextBoolean();
    if (rich) {
      undef = 0.05 + 0.4 * rnd.nextDouble();
      m = 2 + rnd.nextInt(5);
      k = 2 + rnd.nextInt(3);
    }
    int rankMode = rnd.nextInt(4); // 0 index, 1 shuffled, 2 all equal rank, 3 negative/duplicate ranks
    List<Integer> ranks = new ArrayList<>();
    for (int i = 0; i < m; i++) {
      ranks.add(i);
    }
    if (rankMode == 1) {
      java.util.Collections.shuffle(ranks, rnd);
    }
    List<TRule> rules = new ArrayList<>();
    for (int i = 0; i < m; i++) {
      int rank = rankMode == 2 ? 0 : rankMode == 3 ? (rnd.nextInt(3) - 1) * Integer.MAX_VALUE / 2 : ranks.get(i);
      String name = rankMode == 2 ? String.valueOf((char) ('z' - i)) : "r" + i;
      int[] reads = subset(rnd, k, false);
      int[] writes = subset(rnd, k, true);
      if (rich && rnd.nextInt(4) != 0) {
        // the rule reads the cells it writes (not blind), and usually small read sets
        java.util.TreeSet<Integer> rs = new java.util.TreeSet<>();
        for (int c : writes) {
          rs.add(c);
        }
        if (rnd.nextInt(2) == 0) {
          rs.add(rnd.nextInt(k));
        }
        reads = rs.stream().mapToInt(Integer::intValue).toArray();
        if (writes.length > 2) {
          writes = new int[] {writes[0], writes[1]};
        }
      }
      Map<List<Integer>, int[]> table = new HashMap<>();
      int combos = (int) Math.pow(v, reads.length);
      for (int c = 0; c < combos; c++) {
        List<Integer> key = new ArrayList<>();
        int x = c;
        for (int j = 0; j < reads.length; j++) {
          key.add(x % v);
          x /= v;
        }
        if (rnd.nextDouble() < undef) {
          continue;
        }
        int[] w = new int[writes.length];
        for (int j = 0; j < writes.length; j++) {
          // sometimes copy a read value (writes of the current value), sometimes a constant
          if (reads.length > 0 && rnd.nextInt(4) == 0) {
            w[j] = key.get(rnd.nextInt(reads.length));
          } else {
            w[j] = rnd.nextInt(v);
          }
          if (monotone) {
            int at = indexOf(reads, writes[j]);
            w[j] = at < 0 ? v - 1 : Math.max(w[j], key.get(at));
            if (rich && at >= 0 && rnd.nextBoolean()) {
              w[j] = Math.min(v - 1, key.get(at) + 1);
            }
          }
        }
        table.put(key, w);
      }
      rules.add(new TRule(new Token(rank, name), reads, writes, table));
    }
    Set<IntState> inits = new LinkedHashSet<>();
    int ni = 1 + (rnd.nextInt(3) == 0 ? rnd.nextInt(3) : 0);
    for (int i = 0; i < ni; i++) {
      int[] s = new int[k];
      for (int j = 0; j < k; j++) {
        s[j] = rnd.nextInt(2) == 0 ? 0 : rnd.nextInt(v);
      }
      inits.add(new IntState(s));
    }
    return new TableSystem(k, new ArrayList<>(inits), rules);
  }

  private static int indexOf(int[] a, int x) {
    for (int i = 0; i < a.length; i++) {
      if (a[i] == x) {
        return i;
      }
    }
    return -1;
  }

  private static int[] subset(Random rnd, int k, boolean nonEmpty) {
    while (true) {
      List<Integer> out = new ArrayList<>();
      for (int i = 0; i < k; i++) {
        if (rnd.nextInt(2) == 0) {
          out.add(i);
        }
      }
      if (!nonEmpty || !out.isEmpty()) {
        int[] a = new int[out.size()];
        for (int i = 0; i < a.length; i++) {
          a[i] = out.get(i);
        }
        return a;
      }
    }
  }

  @Override
  public List<IntState> initialStates() {
    return initial;
  }

  @Override
  public List<Step<IntState>> steps(IntState s) {
    List<Step<IntState>> out = new ArrayList<>();
    for (TRule r : rules) {
      List<Integer> key = new ArrayList<>();
      TreeMap<String, Object> reads = new TreeMap<>();
      for (int c : r.reads) {
        key.add(s.get(c));
        reads.put(cell(c), s.get(c));
      }
      int[] w = r.table.get(key);
      if (w == null) {
        continue;
      }
      int[] next = new int[cells];
      for (int c = 0; c < cells; c++) {
        next[c] = s.get(c);
      }
      TreeMap<String, Object> writes = new TreeMap<>();
      boolean changes = false;
      for (int j = 0; j < r.writes.length; j++) {
        writes.put(cell(r.writes[j]), w[j]);
        if (next[r.writes[j]] != w[j]) {
          changes = true;
        }
        next[r.writes[j]] = w[j];
      }
      if (changes) {
        out.add(new Step<>(r.token, reads, writes, new IntState(next)));
      }
    }
    return out;
  }

  @Override
  public SortedMap<String, Object> cells(IntState s) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (int c = 0; c < cells; c++) {
      out.put(cell(c), s.get(c));
    }
    return out;
  }

  static String cell(int c) {
    return "c" + c;
  }

  /** Smaller variants of this system, for shrinking. */
  List<TableSystem> shrinks() {
    List<TableSystem> out = new ArrayList<>();
    for (int i = 0; i < rules.size(); i++) {
      List<TRule> rs = new ArrayList<>(rules);
      rs.remove(i);
      out.add(new TableSystem(cells, initial, rs));
    }
    if (initial.size() > 1) {
      for (int i = 0; i < initial.size(); i++) {
        List<IntState> is = new ArrayList<>(initial);
        is.remove(i);
        out.add(new TableSystem(cells, is, rules));
      }
    }
    for (int i = 0; i < rules.size(); i++) {
      for (List<Integer> key : rules.get(i).table.keySet()) {
        Map<List<Integer>, int[]> t = new HashMap<>(rules.get(i).table);
        t.remove(key);
        List<TRule> rs = new ArrayList<>(rules);
        rs.set(i, rules.get(i).withTable(t));
        out.add(new TableSystem(cells, initial, rs));
      }
    }
    return out;
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder("cells=" + cells + " init=" + initial + "\n");
    for (TRule r : rules) {
      sb.append("  ").append(r).append('\n');
    }
    return sb.toString();
  }
}
