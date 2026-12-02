package tlagraph.tester;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;

/**
 * A random token system with cells that come and go: two sets {@code A} and {@code B} over the elements 0, 1, 2
 * (cell {@code "A has e"}, present with the value TRUE, absent from the valuation otherwise) and two integer
 * cells {@code x0}, {@code x1}. Tokens add or remove one element (reading one other element and an integer), or
 * use a whole set: they read every present element and, as a family ({@code "A has *"}), the absence of every
 * other one, and write an integer or add an element as a function of the content. The behaviour of every token
 * is a table over what it reads, so the system meets the contract by construction.
 */
public final class FamilySystem implements TokenSystem<FamilySystem.St> {
  static final String ABSENT = "absent";
  static final String PRESENT = "TRUE";
  static final String[] SETS = {"A", "B"};
  static final String[] INTS = {"x0", "x1"};

  /** A valuation: the integer cells and the present elements. */
  public static final class St {
    final TreeMap<String, Object> cells;

    St(TreeMap<String, Object> cells) {
      this.cells = cells;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof St && cells.equals(((St) o).cells);
    }

    @Override
    public int hashCode() {
      return cells.hashCode();
    }

    @Override
    public String toString() {
      return cells.toString();
    }
  }

  /** One token. kind 0: add, 1: remove, 2: whole use writing an integer, 3: whole use adding an element. */
  static final class Tok {
    final Token token;
    final int kind;
    final String set;
    final int elem;
    final String otherSet;
    final int otherElem;
    final String intCell;
    final long salt;
    final double undef;

    Tok(Token token, int kind, String set, int elem, String otherSet, int otherElem, String intCell, long salt,
        double undef) {
      this.token = token;
      this.kind = kind;
      this.set = set;
      this.elem = elem;
      this.otherSet = otherSet;
      this.otherElem = otherElem;
      this.intCell = intCell;
      this.salt = salt;
      this.undef = undef;
    }

    @Override
    public String toString() {
      String[] k = {"add", "remove", "whole->int", "whole->add"};
      return token.name() + ":" + k[kind] + " " + set + " " + elem + " reads " + (otherSet == null ? "" : otherSet
          + " has " + otherElem) + " " + (intCell == null ? "" : intCell) + " salt=" + salt;
    }
  }

  final List<Tok> toks = new ArrayList<>();
  final St init;

  FamilySystem(St init) {
    this.init = init;
  }

  static String cell(String set, int e) {
    return set + " has " + e;
  }

  public static FamilySystem random(Random rnd) {
    TreeMap<String, Object> c = new TreeMap<>();
    for (String x : INTS) {
      c.put(x, 0);
    }
    for (String s : SETS) {
      for (int e = 0; e < 3; e++) {
        if (rnd.nextInt(3) == 0) {
          c.put(cell(s, e), PRESENT);
        }
      }
    }
    FamilySystem fs = new FamilySystem(new St(c));
    int m = 3 + rnd.nextInt(4);
    for (int i = 0; i < m; i++) {
      int kind = rnd.nextInt(10) < 4 ? 0 : rnd.nextInt(10) < 3 ? 1 : 2 + rnd.nextInt(2);
      String set = SETS[rnd.nextInt(2)];
      int elem = rnd.nextInt(3);
      String other = rnd.nextBoolean() ? SETS[rnd.nextInt(2)] : null;
      int otherElem = rnd.nextInt(3);
      String intCell = rnd.nextBoolean() || kind == 2 ? INTS[rnd.nextInt(2)] : null;
      fs.toks.add(new Tok(new Token(rnd.nextInt(3) == 0 ? 0 : i, "t" + i), kind, set, elem, other, otherElem,
          intCell, rnd.nextLong(), 0.05 + 0.35 * rnd.nextDouble()));
    }
    return fs;
  }

  @Override
  public List<St> initialStates() {
    return Collections.singletonList(init);
  }

  @Override
  public Object absent() {
    return ABSENT;
  }

  private static Object value(TreeMap<String, Object> c, String cell) {
    Object v = c.get(cell);
    return v == null ? ABSENT : v;
  }

  /** A deterministic pseudo-random number from the token and what it read. */
  private static int table(long salt, Object read, int mod) {
    long h = salt ^ (read.toString().hashCode() * 0x9E3779B97F4A7C15L);
    h ^= h >>> 29;
    h *= 0xBF58476D1CE4E5B9L;
    h ^= h >>> 32;
    return (int) Math.floorMod(h, mod);
  }

  @Override
  public List<Step<St>> steps(St s) {
    List<Step<St>> out = new ArrayList<>();
    for (Tok t : toks) {
      TreeMap<String, Object> reads = new TreeMap<>();
      TreeMap<String, Object> writes = new TreeMap<>();
      if (t.kind <= 1) {
        if (t.otherSet != null) {
          reads.put(cell(t.otherSet, t.otherElem), value(s.cells, cell(t.otherSet, t.otherElem)));
        }
        if (t.intCell != null) {
          reads.put(t.intCell, s.cells.get(t.intCell));
        }
        if (table(t.salt, reads, 1000) < t.undef * 1000) {
          continue;
        }
        writes.put(cell(t.set, t.elem), t.kind == 0 ? PRESENT : ABSENT);
        if (t.intCell != null && table(t.salt + 1, reads, 2) == 0) {
          int v = (Integer) s.cells.get(t.intCell);
          writes.put(t.intCell, Math.min(2, v + 1));
        }
      } else {
        for (int e = 0; e < 3; e++) {
          if (s.cells.containsKey(cell(t.set, e))) {
            reads.put(cell(t.set, e), PRESENT);
          }
        }
        reads.put(t.set + " has " + Step.FAMILY, ABSENT);
        if (t.intCell != null && t.kind == 3) {
          reads.put(t.intCell, s.cells.get(t.intCell));
        }
        if (table(t.salt, reads, 1000) < t.undef * 1000) {
          continue;
        }
        if (t.kind == 2) {
          writes.put(t.intCell, table(t.salt + 2, reads, 3));
        } else {
          writes.put(cell(t.otherSet == null ? t.set : t.otherSet, table(t.salt + 3, reads, 3)), PRESENT);
        }
      }
      TreeMap<String, Object> next = new TreeMap<>(s.cells);
      boolean changes = false;
      for (java.util.Map.Entry<String, Object> w : writes.entrySet()) {
        if (!w.getValue().equals(value(s.cells, w.getKey()))) {
          changes = true;
        }
        if (ABSENT.equals(w.getValue())) {
          next.remove(w.getKey());
        } else {
          next.put(w.getKey(), w.getValue());
        }
      }
      if (changes) {
        out.add(new Step<>(t.token, reads, writes, new St(next)));
      }
    }
    return out;
  }

  @Override
  public SortedMap<String, Object> cells(St s) {
    return s.cells;
  }

  @Override
  public String toString() {
    return "init=" + init + " tokens=" + toks;
  }
}
