package tlagraph.tlc;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import tlagraph.core.Step;
import tlc2.value.impl.FcnRcdValue;
import tlc2.value.impl.RecordValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.TupleValue;
import tlc2.value.impl.Value;

/**
 * Checks that equal states have equal steps, however their values were built.
 *
 * <p>Two states are equal when their variables have equal values, but TLC can hold equal values in objects of
 * different classes (a set as an enumeration, as a union, as a set of records; a sequence as a tuple or as a
 * function), and it evaluates some expressions differently for different classes. A system must not let this
 * show: the steps at a state are a function of the state. The usual checks visit one object for every state
 * and cannot see a difference.
 *
 * <p>This program follows every run of the system from every initial state, up to a given length, and keeps
 * the state object that each run ends in: equal states reached by different runs are not merged, and no run is
 * left out because its last state was seen before. For every state it compares, over all the objects found for
 * it, the steps: the sorted list of their tokens, read maps, write maps and next states, or the error with
 * which their evaluation fails. It also counts, for every state, the different trees of the classes of its
 * values; a system that stores its values in one representation has one tree for every state. With cells finer
 * than variables, a variable whose shape changes is taken whole and the check starts again, as the command
 * line does.
 *
 * <p>What the check does not show: it compares the state objects of the system with one another, so it says
 * nothing about a difference between the form in which the system stores a value and the form in which TLC
 * would hold it; the initial states come from the system already merged; and a difference that needs a longer
 * run than the given length is not found. A state at which the evaluation of the steps fails is counted and
 * not followed further: where failures are reported, the transition system was not covered.
 *
 * <pre>
 *   java -cp ... tlagraph.tlc.EqualStatesMain Spec.tla Spec.cfg LENGTH [fine] [witnesses] [filters]
 * </pre>
 *
 * <p>Prints, after the line {@code equal-states:}, the number of states, the number of runs followed, the
 * greatest number of representations of one state, the number of states whose objects disagree on the steps
 * with the first disagreement, the number of runs at whose end the evaluation fails with the first failure,
 * and the variables taken whole. The exit status is 1 if there is a disagreement, and 0 otherwise.
 */
public final class EqualStatesMain {

  /** Not instantiated. */
  private EqualStatesMain() {}

  /** The beginning of the text that stands for the steps at a state when their evaluation fails. */
  private static final String FAILS = "fails: ";

  /**
   * The tree of the classes of a value: the class of the value and, for an enumerated set, a record, a tuple
   * and a function given by its values, the trees of the components. For a function it also tells whether the
   * domain is held as an interval or as a list of values, with the trees of those values. A value of any other
   * class is described by its class alone.
   */
  private static String representation(Value v) {
    StringBuilder b = new StringBuilder(v.getClass().getSimpleName());
    Value[] parts = null;
    if (v instanceof SetEnumValue) {
      SetEnumValue s = (SetEnumValue) v;
      parts = new Value[s.elems.size()];
      for (int i = 0; i < parts.length; i++) {
        parts[i] = s.elems.elementAt(i);
      }
    } else if (v instanceof RecordValue) {
      parts = ((RecordValue) v).values;
    } else if (v instanceof TupleValue) {
      parts = ((TupleValue) v).elems;
    } else if (v instanceof FcnRcdValue) {
      FcnRcdValue f = (FcnRcdValue) v;
      parts = f.values;
      if (f.intv != null) {
        b.append("[interval]");
      } else {
        b.append('[');
        for (Value d : f.domain) {
          b.append(representation(d)).append(' ');
        }
        b.append(']');
      }
    }
    if (parts != null) {
      b.append('(');
      for (Value p : parts) {
        b.append(representation(p)).append(' ');
      }
      b.append(')');
    }
    return b.toString();
  }

  /** The representations of the values of all variables of a state, in the order of the variables. */
  private static String representation(TlcSystem.State s) {
    StringBuilder b = new StringBuilder();
    for (int v = 0; v < RecState.varCount(); v++) {
      b.append(representation((Value) s.rec.value(v))).append(" | ");
    }
    return b.toString();
  }

  /**
   * The steps at a state as text: for every step its token, read map, write map and next state, sorted and with
   * repetitions kept; or, if the steps cannot be evaluated, the class and the message of the failure. A change
   * of the shape of a variable is not such a failure and is passed on.
   */
  private static String signature(TlcSystem sys, TlcSystem.State s) {
    List<String> lines = new ArrayList<>();
    try {
      for (Step<TlcSystem.State> a : sys.steps(s)) {
        lines.add(a.token().name() + " R" + a.reads() + " W" + a.writes() + " -> " + a.next());
      }
    } catch (TlcSystem.ShapeChanged e) {
      throw e;
    } catch (RuntimeException e) {
      return FAILS + e.getClass().getSimpleName() + ": " + e.getMessage();
    }
    Collections.sort(lines);
    return String.join("\n", lines);
  }

  /** A state object with the number of steps of the run that reached it. */
  private static final class Reached {
    /** The state object the run ends in. */
    final TlcSystem.State state;
    /** The number of steps of the run. */
    final int length;

    /**
     * @param state the state object the run ends in
     * @param length the number of steps of the run
     */
    Reached(TlcSystem.State state, int length) {
      this.state = state;
      this.length = length;
    }
  }

  /** The lines of the result of one check, in the order in which they are printed. */
  private static List<String> check(TlcSystem sys, int length) {
    Map<TlcSystem.State, String> signatureOf = new HashMap<>();
    Map<TlcSystem.State, Set<String>> representationsOf = new HashMap<>();
    Set<TlcSystem.State> disagreeing = new HashSet<>();
    List<String> first = new ArrayList<>();
    String firstFailure = null;
    ArrayDeque<Reached> todo = new ArrayDeque<>();
    for (TlcSystem.State s : sys.initialStates()) {
      todo.add(new Reached(s, 0));
    }
    long runs = 0;
    long failed = 0;
    while (!todo.isEmpty()) {
      Reached r = todo.poll();
      TlcSystem.State s = r.state;
      runs++;
      representationsOf.computeIfAbsent(s, k -> new HashSet<>()).add(representation(s));
      String signature = signature(sys, s);
      String known = signatureOf.putIfAbsent(s, signature);
      if (known != null && !known.equals(signature) && disagreeing.add(s) && first.isEmpty()) {
        first.add("state=" + s);
        first.add("one=" + known.replace("\n", " ;; "));
        first.add("other=" + signature.replace("\n", " ;; "));
      }
      if (signature.startsWith(FAILS)) {
        failed++;
        if (firstFailure == null) {
          firstFailure = signature.replace("\n", " ") + " at " + s;
        }
      } else if (r.length < length) {
        for (Step<TlcSystem.State> a : sys.steps(s)) {
          todo.add(new Reached(a.next(), r.length + 1));
        }
      }
    }
    int most = 0;
    for (Set<String> r : representationsOf.values()) {
      most = Math.max(most, r.size());
    }
    List<String> out = new ArrayList<>();
    out.add("states=" + representationsOf.size());
    out.add("runs=" + runs);
    out.add("mostRepresentations=" + most);
    out.add("disagreeing=" + disagreeing.size());
    out.addAll(first);
    out.add("failed=" + failed);
    if (firstFailure != null) {
      out.add("firstFailure=" + firstFailure);
    }
    return out;
  }

  /**
   * Runs the check on one specification.
   *
   * @param args the specification, its configuration, the greatest length of a run, and optionally
   *     {@code fine} (cells finer than variables), {@code witnesses} and {@code filters}
   */
  public static void main(String[] args) {
    TlcSystem sys = new TlcSystem(new File(args[0]), new File(args[1]));
    int length = Integer.parseInt(args[2]);
    boolean fine = false;
    for (int i = 3; i < args.length; i++) {
      if (args[i].equals("fine")) {
        fine = true;
      } else if (args[i].equals("witnesses")) {
        sys.witnesses(true);
      } else if (args[i].equals("filters")) {
        sys.filters(true);
      } else {
        throw new IllegalArgumentException(args[i]);
      }
    }
    Set<String> whole = new TreeSet<>();
    List<String> result;
    while (true) {
      if (fine) {
        sys.fineCells(whole);
      }
      try {
        result = check(sys, length);
        break;
      } catch (TlcSystem.ShapeChanged e) {
        if (!whole.add(e.variable)) {
          throw e;
        }
      }
    }
    System.out.println("equal-states:");
    for (String line : result) {
      System.out.println(line);
    }
    System.out.println("whole=" + whole);
    System.exit(result.contains("disagreeing=0") ? 0 : 1);
  }
}
