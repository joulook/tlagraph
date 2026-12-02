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
import tlc2.value.impl.TupleValue;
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

  /**
   * The one representation of a value: a value equal to {@code v} whose form depends on the value alone.
   * <ul>
   *   <li>A number, a string, a Boolean and a model value are kept.</li>
   *   <li>A set is an explicit enumeration of the representations of its elements.</li>
   *   <li>A function whose domain is {@code 1..n} with {@code n > 0} is a tuple.</li>
   *   <li>Any other function, a record and the empty function included, is an explicit list of the
   *       representations of its arguments, in TLC's order, and of its values.</li>
   * </ul>
   * The value itself is returned when it already has this form.
   *
   * <p>TLC holds equal values in objects of several classes (a set as an enumeration, a union, a set of records
   * or a set constructor that is not yet evaluated; a sequence as a tuple or as a function; a record as a record
   * or as a function) and evaluates some expressions differently for different classes: a set constructor over an
   * enumeration is evaluated at once on every element and over another class only on the elements that are asked
   * for later; a tuple of bound identifiers is matched against a tuple only; a record cannot be compared with a
   * function whose domain holds an untyped model value, while a function with an explicit domain can. What an
   * action reads, and whether its evaluation succeeds, would then depend on how the value of a variable was
   * built. The values of a state are therefore stored in this form. A tuple is chosen for a non-empty sequence
   * because some of TLC's paths that bind a tuple of identifiers or build a function require that class. Explicit
   * domains avoid the restrictions of TLC's records on comparisons and lookups. The lookup of an argument that is
   * no integer by EXCEPT, which a tuple refuses, is evaluated by {@code RecordingTool} through an explicit
   * domain.
   *
   * <p>A known limitation remains. The equality and the order of a tuple reject a function of the same size whose
   * domain holds an untyped model value, where two functions with explicit domains are compared element by
   * element. A non-empty function on {@code 1..n} that TLC holds with an explicit domain can therefore be
   * compared with such a function in TLC and not here; this also shows in membership, in comparisons of values
   * that contain the two, and when a set that holds both is ordered. The methods of TLC's tuple that decide this
   * are final, so a subclass cannot remove the limitation in the TLC this tool is built on.
   *
   * <p>The value is expected to have been evaluated completely before (see {@link RecState#force}). A part
   * that TLC did not keep from that evaluation is evaluated again here, with the same result and the same
   * reads, so the caller must still be recording the step that produced the value.
   */
  public static Value normal(Value v) {
    if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue) {
      return v;
    }
    if (v instanceof TupleValue && ((TupleValue) v).elems.length > 0) {
      TupleValue t = (TupleValue) v;
      Value[] elems = normalAll(t.elems);
      return elems == t.elems ? t : new TupleValue(elems);
    }
    Value f = v.toFcnRcd();
    if (f instanceof FcnRcdValue) {
      FcnRcdValue g = (FcnRcdValue) f;
      if (g.values.length > 0) {
        Value tuple = g.toTuple();
        if (tuple instanceof TupleValue) {
          return new TupleValue(normalAll(((TupleValue) tuple).elems));
        }
      }
      g.normalize();
      Value[] domain;
      if (g.intv != null) {
        domain = new Value[g.intv.size()];
        for (int i = 0; i < domain.length; i++) {
          domain[i] = IntValue.gen(g.intv.low + i);
        }
      } else {
        domain = normalAll(g.domain);
      }
      Value[] values = normalAll(g.values);
      return v == g && g.intv == null && domain == g.domain && values == g.values ? g
          : new FcnRcdValue(domain, values, true);
    }
    Value e = v.toSetEnum();
    if (e instanceof SetEnumValue) {
      SetEnumValue se = (SetEnumValue) e;
      se.normalize();
      Value[] elems = new Value[se.elems.size()];
      boolean same = v instanceof SetEnumValue;
      for (int i = 0; i < elems.length; i++) {
        Value x = se.elems.elementAt(i);
        elems[i] = normal(x);
        same &= elems[i] == x;
      }
      if (same) {
        return v;
      }
      SetEnumValue out = new SetEnumValue(elems, false);
      out.normalize();
      return out;
    }
    return v;
  }

  /** {@link #normal} of every value of {@code values}: the array itself if none changes, else a new array. */
  private static Value[] normalAll(Value[] values) {
    Value[] out = values;
    for (int i = 0; i < values.length; i++) {
      Value n = normal(values[i]);
      if (n != values[i]) {
        if (out == values) {
          out = values.clone();
        }
        out[i] = n;
      }
    }
    return out;
  }

  /** The texts of the elements of a set, sorted; null for a value that is not a set. */
  public static java.util.SortedSet<String> elements(IValue value) {
    java.util.SortedMap<String, Value> values = elementValues(value);
    return values == null ? null : new java.util.TreeSet<>(values.keySet());
  }

  /**
   * The elements of a set by their texts, in the order of the texts; null for a value that is not a set. Two
   * elements with the same text are equal values, and the map keeps one of them.
   */
  public static java.util.SortedMap<String, Value> elementValues(IValue value) {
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
    java.util.TreeMap<String, Value> out = new java.util.TreeMap<>();
    for (int i = 0; i < se.elems.size(); i++) {
      Value e = se.elems.elementAt(i);
      out.putIfAbsent(text(e), e);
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
