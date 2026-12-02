package tlagraph.tlc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import tlc2.value.IValue;
import tlc2.value.impl.BoolValue;
import tlc2.value.impl.FcnRcdValue;
import tlc2.value.impl.IntValue;
import tlc2.value.impl.ModelValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.Value;

/**
 * The canonical text of a TLC value: two values have the same text exactly when they are equal in TLA+.
 *
 * <p>TLC prints equal values in different ways ({@code 1..2} and {@code {1, 2}}; a tuple and the function with
 * the same graph), so its printed text cannot identify a value. Here a value is first brought to one of three
 * shapes, as TLC does when it fingerprints a value: an atom (integer, boolean, string, model value), a function
 * (tuples and records are functions) or a set, and every function and set is enumerated.
 *
 * <ul>
 *   <li>integer: its digits; boolean: {@code TRUE}, {@code FALSE}; string: in double quotes, with {@code \}
 *       and {@code "} escaped; model value: {@code @} and its name as a string (a model value can have any
 *       name, also {@code TRUE} or {@code 1}; the mark keeps it apart from every other value);</li>
 *   <li>set: {@code {e1, ..., en}}, the texts of the elements sorted and without repetition;</li>
 *   <li>function with domain {@code 1..n}, n &gt; 0: {@code <<v1, ..., vn>>}; the function with the empty
 *       domain: {@code <<>>}; any other function: {@code (k1 :> v1 @@ ... @@ kn :> vn)}, sorted by the texts
 *       of the keys.</li>
 * </ul>
 * A value that is none of these (an operator, a value of a Java module) is refused.
 */
public final class Canon {
  /** Not instantiated: the class has static members only. */
  private Canon() {}

  /** The canonical text of a value: equal values have equal texts, different values different texts. */
  public static String text(IValue value) {
    StringBuilder sb = new StringBuilder();
    append(sb, (Value) value);
    return sb.toString();
  }

  /**
   * The points of a function (tuples, sequences and records are functions): the text of every argument with
   * the text of its value, in the order of the texts of the arguments. Null for a value that is not a function
   * and for the function with the empty domain.
   */
  public static java.util.SortedMap<String, String> points(IValue value) {
    Value v = (Value) value;
    if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue) {
      return null;
    }
    Value f = v.toFcnRcd();
    if (!(f instanceof FcnRcdValue)) {
      return null;
    }
    FcnRcdValue fr = (FcnRcdValue) f;
    fr.normalize();
    int n = fr.values.length;
    java.util.TreeMap<String, String> out = new java.util.TreeMap<>();
    for (int i = 0; i < n; i++) {
      String key = fr.intv != null ? Integer.toString(fr.intv.low + i) : text(fr.domain[i]);
      out.put(key, text(fr.values[i]));
    }
    return n == 0 ? null : out;
  }

  /** The texts of the elements of a set, sorted; null for a value that is not a set. */
  public static java.util.SortedSet<String> elements(IValue value) {
    Value v = (Value) value;
    if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue
        || v.toFcnRcd() != null) {
      return null;
    }
    Value s = v.toSetEnum();
    if (!(s instanceof SetEnumValue)) {
      return null;
    }
    SetEnumValue se = (SetEnumValue) s;
    se.normalize();
    java.util.TreeSet<String> out = new java.util.TreeSet<>();
    for (int i = 0; i < se.elems.size(); i++) {
      out.add(text(se.elems.elementAt(i)));
    }
    return out;
  }

  /** Appends {@code s} in double quotes, with every {@code "} and {@code \} preceded by {@code \}. */
  private static void quote(StringBuilder sb, String s) {
    sb.append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '"' || c == '\\') {
        sb.append('\\');
      }
      sb.append(c);
    }
    sb.append('"');
  }

  /**
   * Appends the canonical text of {@code v}, as described in the class comment.
   *
   * @throws Unsupported if the value is not an atom, a function or a set
   */
  private static void append(StringBuilder sb, Value v) {
    if (v instanceof IntValue) {
      sb.append(((IntValue) v).val);
      return;
    }
    if (v instanceof BoolValue) {
      sb.append(((BoolValue) v).val ? "TRUE" : "FALSE");
      return;
    }
    if (v instanceof StringValue) {
      quote(sb, ((StringValue) v).val.toString());
      return;
    }
    if (v instanceof ModelValue) {
      sb.append('@');
      quote(sb, ((ModelValue) v).val.toString());
      return;
    }
    Value f = v.toFcnRcd();
    if (f instanceof FcnRcdValue) {
      FcnRcdValue fr = (FcnRcdValue) f;
      fr.normalize();
      int n = fr.values.length;
      List<String[]> entries = new ArrayList<>();
      boolean tuple = n > 0;
      for (int i = 0; i < n; i++) {
        String key = fr.intv != null ? Integer.toString(fr.intv.low + i) : text(fr.domain[i]);
        entries.add(new String[] {key, text(fr.values[i])});
      }
      Collections.sort(entries, (a, b) -> a[0].compareTo(b[0]));
      if (tuple) {
        // The domain is 1..n iff its texts are exactly the numerals 1..n.
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String[] e : entries) {
          keys.add(e[0]);
        }
        for (int i = 1; i <= n && tuple; i++) {
          tuple = keys.contains(Integer.toString(i));
        }
        tuple = tuple && keys.size() == n;
      }
      if (n == 0) {
        sb.append("<<>>");
      } else if (tuple) {
        String[] byIndex = new String[n];
        for (String[] e : entries) {
          byIndex[Integer.parseInt(e[0]) - 1] = e[1];
        }
        sb.append("<<");
        for (int i = 0; i < n; i++) {
          sb.append(i == 0 ? "" : ", ").append(byIndex[i]);
        }
        sb.append(">>");
      } else {
        sb.append('(');
        for (int i = 0; i < n; i++) {
          sb.append(i == 0 ? "" : " @@ ").append(entries.get(i)[0]).append(" :> ").append(entries.get(i)[1]);
        }
        sb.append(')');
      }
      return;
    }
    Value s = v.toSetEnum();
    if (s instanceof SetEnumValue) {
      SetEnumValue se = (SetEnumValue) s;
      se.normalize();
      java.util.TreeSet<String> elems = new java.util.TreeSet<>();
      for (int i = 0; i < se.elems.size(); i++) {
        elems.add(text(se.elems.elementAt(i)));
      }
      sb.append('{');
      boolean first = true;
      for (String e : elems) {
        sb.append(first ? "" : ", ").append(e);
        first = false;
      }
      sb.append('}');
      return;
    }
    throw new Unsupported("a value that is not an atom, a function or a set: " + v.getClass().getSimpleName());
  }
}
