package tlagraph.tester;

import java.util.ArrayList;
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
 * A random token system whose tokens are decision trees: a node reads one cell and branches on its value; a leaf
 * is undefined or writes values to a set of cells. The read map is the path, so read sets AND write sets depend
 * on values (as TLC's short-circuit evaluation makes them). (FS2) holds by construction.
 */
public final class TreeSystem implements TokenSystem<IntState> {

  abstract static class Node {}

  static final class Leaf extends Node {
    /** null: undefined. */
    final TreeMap<Integer, Integer> writes;

    Leaf(TreeMap<Integer, Integer> writes) {
      this.writes = writes;
    }

    @Override
    public String toString() {
      return writes == null ? "_" : writes.toString();
    }
  }

  static final class Read extends Node {
    final int cell;
    final Node[] kids;

    Read(int cell, Node[] kids) {
      this.cell = cell;
      this.kids = kids;
    }

    @Override
    public String toString() {
      StringBuilder sb = new StringBuilder("c" + cell + "?(");
      for (int i = 0; i < kids.length; i++) {
        sb.append(i).append(':').append(kids[i]).append(i + 1 < kids.length ? " " : ")");
      }
      return sb.toString();
    }
  }

  final int cells;
  final int values;
  final List<IntState> inits;
  final List<Token> tokens;
  final List<Node> trees;

  TreeSystem(int cells, int values, List<IntState> inits, List<Token> tokens, List<Node> trees) {
    this.cells = cells;
    this.values = values;
    this.inits = inits;
    this.tokens = tokens;
    this.trees = trees;
  }

  public static TreeSystem random(Random rnd) {
    int k = 2 + rnd.nextInt(4);
    int v = 2 + rnd.nextInt(2);
    int m = 2 + rnd.nextInt(6);
    double undef = 0.1 + 0.5 * rnd.nextDouble();
    List<Token> toks = new ArrayList<>();
    List<Node> trees = new ArrayList<>();
    for (int i = 0; i < m; i++) {
      toks.add(new Token(rnd.nextInt(3) == 0 ? 0 : i, "t" + i));
      trees.add(gen(rnd, k, v, 1 + rnd.nextInt(4), undef, new TreeMap<>()));
    }
    Set<IntState> is = new LinkedHashSet<>();
    int ni = rnd.nextInt(4) == 0 ? 2 : 1;
    for (int i = 0; i < ni; i++) {
      int[] s = new int[k];
      for (int j = 0; j < k; j++) {
        s[j] = rnd.nextInt(3) == 0 ? rnd.nextInt(v) : 0;
      }
      is.add(new IntState(s));
    }
    return new TreeSystem(k, v, new ArrayList<>(is), toks, trees);
  }

  /** {@code known}: the cells read on the path, with their values (for monotone writes). */
  private static Node gen(Random rnd, int k, int v, int depth, double undef, TreeMap<Integer, Integer> known) {
    if (depth == 0 || rnd.nextInt(3) == 0) {
      if (rnd.nextDouble() < undef) {
        return new Leaf(null);
      }
      TreeMap<Integer, Integer> w = new TreeMap<>();
      int n = 1 + rnd.nextInt(2);
      for (int j = 0; j < n; j++) {
        int c = rnd.nextInt(k);
        Integer cur = known.get(c);
        // monotone: every step increases the sum of the cells, so runs are bounded
        int val = cur == null ? v - 1 : Math.min(v - 1, cur + rnd.nextInt(2));
        w.put(c, val);
      }
      return new Leaf(w);
    }
    int c = rnd.nextInt(k);
    if (known.containsKey(c)) {
      return gen(rnd, k, v, depth - 1, undef, known);
    }
    Node[] kids = new Node[v];
    for (int i = 0; i < v; i++) {
      TreeMap<Integer, Integer> kn = new TreeMap<>(known);
      kn.put(c, i);
      kids[i] = gen(rnd, k, v, depth - 1, undef, kn);
    }
    return new Read(c, kids);
  }

  @Override
  public List<IntState> initialStates() {
    return inits;
  }

  @Override
  public List<Step<IntState>> steps(IntState s) {
    List<Step<IntState>> out = new ArrayList<>();
    for (int i = 0; i < trees.size(); i++) {
      Node n = trees.get(i);
      TreeMap<String, Object> reads = new TreeMap<>();
      while (n instanceof Read) {
        Read r = (Read) n;
        reads.put("c" + r.cell, s.get(r.cell));
        n = r.kids[s.get(r.cell)];
      }
      Leaf l = (Leaf) n;
      if (l.writes == null) {
        continue;
      }
      int[] next = new int[cells];
      for (int c = 0; c < cells; c++) {
        next[c] = s.get(c);
      }
      TreeMap<String, Object> writes = new TreeMap<>();
      boolean changes = false;
      for (Map.Entry<Integer, Integer> w : l.writes.entrySet()) {
        writes.put("c" + w.getKey(), w.getValue());
        changes |= next[w.getKey()] != w.getValue();
        next[w.getKey()] = w.getValue();
      }
      if (changes) {
        out.add(new Step<>(tokens.get(i), reads, writes, new IntState(next)));
      }
    }
    return out;
  }

  @Override
  public SortedMap<String, Object> cells(IntState s) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (int c = 0; c < cells; c++) {
      out.put("c" + c, s.get(c));
    }
    return out;
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder("cells=" + cells + " init=" + inits + "\n");
    for (int i = 0; i < trees.size(); i++) {
      sb.append("  ").append(tokens.get(i).rank()).append(':').append(tokens.get(i).name()).append(' ')
          .append(trees.get(i)).append('\n');
    }
    return sb.toString();
  }
}
