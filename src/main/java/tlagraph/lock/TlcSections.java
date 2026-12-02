package tlagraph.lock;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeSet;
import tlagraph.core.Step;
import tlagraph.tlc.TlcSystem;
import tlagraph.tlc.Unsupported;

/**
 * The sections of a TLA+ specification, without visiting its states: one thread per action instance of TLC.
 *
 * <p><b>Lock sets.</b> The lock set of an action instance is the set of variables that occur in its text, frames
 * apart ({@link TlcSystem#mentioned}); with {@code global}, all variables.
 *
 * <p><b>A section.</b> The thread has read the variables of its lock set. TLC evaluates the action instance at
 * the state that has these values (and, for the other variables, the values of the initial state, which the
 * evaluation must not look at). No successor that changes the state: the thread stops. One: its write map is
 * written. More than one: refused, because a thread of this engine cannot choose.
 *
 * <p>Checked at every section, whether it has a step or not: the evaluation looked only at variables of the
 * lock set, and a step writes only variables of the lock set. A failure means the lock set from the text is
 * wrong, and is an error, not a result.
 */
public final class TlcSections implements SectionModel {
  /** The TLC front end of the specification; it evaluates the action instances, one thread each. */
  private final TlcSystem system;
  /**
   * The single initial state; at the evaluation of a section it supplies the values of the variables outside the lock
   * set, which the evaluation must not read.
   */
  private final TlcSystem.State initial;
  /**
   * The lock set of each action instance, indexed by its number in {@link #system}: the variables its text names, or
   * all variables with {@code global}; sorted by name.
   */
  private final List<List<String>> lockSets = new ArrayList<>();

  /**
   * @param system the system of a specification with exactly one initial state
   * @param global true for one lock set made of all variables
   */
  public TlcSections(TlcSystem system, boolean global) {
    this.system = system;
    List<TlcSystem.State> inits = system.initialStates();
    if (inits.size() != 1) {
      throw new IllegalArgumentException("the lock engine takes one initial state, not " + inits.size());
    }
    this.initial = inits.get(0);
    SortedSet<String> all = new TreeSet<>(system.cells(initial).keySet());
    for (int i = 0; i < system.actionCount(); i++) {
      SortedSet<String> ls = global ? all : system.mentioned(i);
      if (!all.containsAll(ls)) {
        throw new IllegalStateException("the text of " + system.actionName(i) + " names an unknown variable");
      }
      lockSets.add(new ArrayList<>(ls));
    }
    // An action instance with a choice is refused when a section meets it. Most show it at the initial state
    // already: these are refused here, before the exploration starts.
    for (int i = 0; i < system.actionCount(); i++) {
      attempt(i, restrict(system.cells(initial), lockSets.get(i)));
    }
  }

  /** Returns the valuation {@code cells} restricted to the variables of {@code to}, as a new map sorted by name. */
  private static SortedMap<String, Object> restrict(SortedMap<String, Object> cells, List<String> to) {
    java.util.TreeMap<String, Object> out = new java.util.TreeMap<>();
    for (String c : to) {
      out.put(c, cells.get(c));
    }
    return out;
  }

  /** Returns the values of the variables at the single initial state. */
  @Override
  public SortedMap<String, Object> initial() {
    return system.cells(initial);
  }

  /** Returns the number of action instances of the specification: one thread for each. */
  @Override
  public int threads() {
    return lockSets.size();
  }

  /**
   * Returns the lock set of action instance {@code i}, sorted by name; the list is the one this object keeps and must
   * not be modified.
   */
  @Override
  public List<String> lockSet(int i) {
    return lockSets.get(i);
  }

  /**
   * Evaluates action instance {@code i} with TLC at the initial state with the variables of {@code view} replaced by
   * their values there, and checks that the evaluation read and assigned only variables of the lock set.
   *
   * @throws IllegalStateException if the evaluation or its step reads or writes a variable outside the lock set
   * @throws Unsupported if the action instance has more than one successor that changes the state
   */
  @Override
  public Attempt attempt(int i, SortedMap<String, Object> view) {
    List<Step<TlcSystem.State>> steps = system.stepsOf(system.stateWith(initial, view), i);
    List<String> lockSet = lockSets.get(i);
    // Whatever the evaluation produced, it must have looked only at variables of the lock set: the others had
    // the values of the initial state, not the current ones.
    if (!lockSet.containsAll(system.lastReads())) {
      throw new IllegalStateException("the evaluation of " + system.actionName(i) + " reads "
          + system.lastReads() + ", outside its lock set " + lockSet);
    }
    // And it must have assigned only variables of the lock set, also where the value assigned is the one the
    // variable has here (then there is no step to show the assignment).
    if (!lockSet.containsAll(system.lastWrites())) {
      throw new IllegalStateException("the evaluation of " + system.actionName(i) + " writes "
          + system.lastWrites() + ", outside its lock set " + lockSet);
    }
    if (steps.isEmpty()) {
      return null;
    }
    if (steps.size() > 1) {
      throw new Unsupported("the action instance " + system.actionName(i) + " has " + steps.size()
          + " successors at one state; the lock engine takes action instances with at most one");
    }
    Step<TlcSystem.State> a = steps.get(0);
    List<String> ls = lockSets.get(i);
    if (!ls.containsAll(a.reads().keySet()) || !ls.containsAll(a.writes().keySet())) {
      throw new IllegalStateException("a step of " + system.actionName(i) + " reads " + a.reads().keySet()
          + " and writes " + a.writes().keySet() + ", outside its lock set " + ls);
    }
    return new Attempt(a.token(), a.reads(), a.writes());
  }
}
