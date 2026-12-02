package tlagraph.tlc;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import tlc2.value.impl.BoolValue;
import tlc2.value.impl.FcnRcdValue;
import tlc2.value.impl.IntValue;
import tlc2.value.impl.RecordValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.TupleValue;
import tlc2.value.impl.Value;
import util.UniqueString;

/**
 * Which elements a filter admits, against answers written by hand from what TLC does with
 * {@code m.t = "a" /\ m.n = 1} on each element: FALSE on a clean inequality, an error where a field is missing,
 * the element is no record, or the two sides of an equality are of different kinds. An element is outside the
 * family of the filter only in the first case.
 */
public class FieldFilterTest {
  /** A record with the given field names and values in turn (a String, an Integer, a Boolean or a TLC value). */
  private static Value rec(Object... fieldsAndValues) {
    UniqueString[] names = new UniqueString[fieldsAndValues.length / 2];
    Value[] values = new Value[names.length];
    for (int i = 0; i < names.length; i++) {
      names[i] = UniqueString.uniqueStringOf((String) fieldsAndValues[2 * i]);
      values[i] = val(fieldsAndValues[2 * i + 1]);
    }
    return new RecordValue(names, values, false);
  }

  /** The TLC value of a Java String, Integer or Boolean; a TLC value is returned as it is. */
  private static Value val(Object o) {
    return o instanceof String ? new StringValue((String) o) : o instanceof Integer ? IntValue.gen((Integer) o)
        : o instanceof Boolean ? ((Boolean) o ? BoolValue.ValTrue : BoolValue.ValFalse) : (Value) o;
  }

  /** The elements, each with what TLC gives for {@code m.t = "a" /\ m.n = 1}: "T", "F" or "error". */
  private static final Object[][] ELEMENTS = {
    {rec("t", "a", "n", 1), "T"},
    {rec("n", 1, "t", "a"), "T"},
    {rec("t", "a", "n", 1, "more", 7), "T"},
    {rec("t", "b", "n", 1), "F"},
    {rec("t", "a", "n", 2), "F"},
    {rec("t", "b", "n", 2), "F"},
    {rec("t", "b"), "F"},                 // the first test is FALSE; the second is not evaluated
    {rec("t", "a"), "error"},             // the first test is TRUE; the field n is missing
    {rec("n", 1), "error"},               // the field t is missing
    {rec("t", 5, "n", 1), "error"},       // a number compared with a string
    {rec("t", "a", "n", "one"), "error"}, // a string compared with a number
    {rec("t", "b", "n", "one"), "F"},     // FALSE before the comparison that would fail
    {rec("t", true, "n", 1), "error"},
    {IntValue.gen(3), "error"},
    {new StringValue("a"), "error"},
    {new TupleValue(new Value[] {new StringValue("a"), IntValue.gen(1)}), "error"},
    {new SetEnumValue(new Value[] {IntValue.gen(1)}, false), "error"},
    {new FcnRcdValue(new Value[] {new StringValue("n"), new StringValue("t")},
        new Value[] {IntValue.gen(1), new StringValue("a")}, false), "T"},
    {new FcnRcdValue(new Value[] {new StringValue("n"), new StringValue("t")},
        new Value[] {IntValue.gen(1), new StringValue("b")}, false), "F"},
  };

  /** The filter admits every element of the table except those on which TLC's answer is FALSE. */
  @Test
  public void admitsEveryElementButTheCleanlyFalse() {
    FieldFilter f = FieldFilter.of("S", "t", "a", "n", 1);
    assertEquals("\"S\" where \"t\" = \"a\" and \"n\" = 1", f.key());
    assertEquals("S where t = \"a\" and n = 1", f.toString());
    for (Object[] e : ELEMENTS) {
      assertEquals(String.valueOf(e[0]), !e[1].equals("F"), f.admits((Value) e[0]));
    }
  }

  /** The answer for an element does not depend on the calls made before, nor on their order. */
  @Test
  public void sameAnswerInAnyOrder() {
    FieldFilter f = FieldFilter.of("S", "t", "a", "n", 1);
    List<Integer> order = new ArrayList<>();
    for (int i = 0; i < ELEMENTS.length; i++) {
      order.add(i);
    }
    java.util.Random random = new java.util.Random(20261202);
    for (int round = 0; round < 50; round++) {
      Collections.shuffle(order, random);
      for (int i : order) {
        assertEquals(!ELEMENTS[i][1].equals("F"), f.admits((Value) ELEMENTS[i][0]));
      }
    }
  }

  /**
   * One test on a string that contains the text of a second test, and two tests: different filters, with
   * different keys and different answers on the element whose field holds that string.
   */
  @Test
  public void keysTellFiltersApart() {
    FieldFilter one = FieldFilter.of("S", "t", "x\" and n = \"y");
    FieldFilter two = FieldFilter.of("S", "t", "x", "n", "y");
    assertEquals(false, one.key().equals(two.key()));
    Value e = rec("t", "x\" and n = \"y", "n", "z");
    assertEquals(true, one.admits(e));
    assertEquals(false, two.admits(e));
    assertEquals("\"S\" where \"t\" = \"x\" and \"n\" = \"y\"", two.key());
    // Backslashes, a line break, and the words that separate the parts of a key, inside names and constants.
    String[] odd = {"a", "a\\", "a\\\"", "a\nb", "a\" = \"b", "a and b", "a where b", "1", "TRUE", ""};
    java.util.Set<String> keys = new java.util.HashSet<>();
    int filters = 0;
    for (String x : odd) {
      for (String y : odd) {
        keys.add(FieldFilter.of("S", "t", x, "u", y).key());
        keys.add(FieldFilter.of("S", x, y).key());
        keys.add(FieldFilter.of(x, "t", y).key());
        filters += 3;
      }
      keys.add(FieldFilter.of("S", "t", x).key());
      filters++;
    }
    keys.add(FieldFilter.of("S", "t", 1).key());
    keys.add(FieldFilter.of("S", "t", true).key());
    // of("S", x, y) and of(x, "t", y) are the same filter exactly when x is "S" or "t" resp.; none here is.
    assertEquals(filters + 2, keys.size());
    assertEquals(FieldFilter.of("S", "t", "a"), FieldFilter.of("S", "t", "a"));
    assertEquals(false, FieldFilter.of("S", "t", "1").equals(FieldFilter.of("S", "t", 1)));
    assertEquals(false, FieldFilter.of("S", "t", "TRUE").equals(FieldFilter.of("S", "t", true)));
  }

  /** The tests are taken in the order of the text: the first clean inequality decides. */
  @Test
  public void orderOfTheTests() {
    Value e = rec("t", "b", "n", "one");
    assertEquals(false, FieldFilter.of("S", "t", "a", "n", 1).admits(e));
    assertEquals(true, FieldFilter.of("S", "n", 1, "t", "a").admits(e));
    assertEquals(false, FieldFilter.of("S", "ok", true).admits(rec("ok", false)));
    assertEquals(true, FieldFilter.of("S", "ok", true).admits(rec("ok", 1)));
  }
}
