package tlagraph.tlc;

import java.io.File;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import tlc2.tool.Action;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.StateVec;
import tlc2.tool.TLCState;
import tlc2.output.EC;
import tlc2.tool.impl.RecordingTool;
import tlc2.tool.impl.Tool;
import tlc2.util.FP64;
import tlc2.value.IValue;
import tlagraph.core.Step;
import tlagraph.core.Token;
import tlagraph.core.TokenSystem;
import util.SimpleFilenameToStream;

/**
 * The token system of a TLA+ specification, through TLC's evaluator. The specification and its configuration are
 * taken as TLC takes them.
 *
 * <p><b>Cells.</b> A cell is a state variable by default (the coarsest sound choice). With {@link #fineCells},
 * a variable that is a function has a cell for every point and a variable that is a set has a cell for the
 * presence of every element; a variable whose shape changes is taken whole, and the exploration starts again.
 *
 * <p><b>Tokens.</b> TLC splits the next-state relation into action instances. A token is an action instance
 * together with the values it writes: one instance can have several successors at a state (an existential or a
 * disjunction inside it), and they are told apart by what they write. Tokens are ordered by the position of
 * their action instance, then by name.
 * With {@link #witnesses} (and finer cells) a token also contains, in order, the existentials over set variables
 * that the successor was found under, each named by its place in the text, with the element chosen. That is
 * another token system: its graphs are not those of the system without witnesses, and there can be more of
 * them as well as fewer.
 *
 * <p><b>Footprints.</b> While TLC evaluates an action instance on a state, {@link RecState} records the
 * variables it reads, writes and frames. For a successor, the read map is every variable read from the start of
 * the evaluation of the instance up to the point where the successor is produced; this includes reads made for
 * other successors produced earlier, which is more than the successor needs and keeps the read map sufficient to
 * determine it. The write map is every variable that is assigned and not framed; a variable assigned its own
 * value by an expression is a write.
 *
 * <p>A successor is evaluated completely (as TLC does when it fingerprints a state) before its read map is
 * taken, so the reads of lazily evaluated functions and sets are in it.
 *
 * <p>Refused, with {@link Unsupported}: state and action constraints, symmetry, a view, temporal properties and
 * properties checked on steps or initial states, postconditions, TLC's action composition, and the uses of
 * operators that {@link SpecScan} catches. That evaluation is deterministic and depends only on values (also
 * for any Java code TLC loads in place of an operator) remains a requirement on the caller; the scan is a
 * safeguard. Assumptions are checked; a false one is an error.
 */
public final class TlcSystem implements TokenSystem<TlcSystem.State> {
  static {
    // TLC keeps the value of an operator argument or a LET definition after its first use and, at every later
    // use, compares the whole current state with the state the value was computed on. Every lookup of that
    // comparison would be recorded as a read: an action that uses an argument twice would read every variable.
    // With the cache off, every use evaluates the expression again, and what it reads is what is recorded.
    // The price: definitions nested in each other and used more than once are evaluated again and again, which
    // can take time exponential in the depth of the nesting.
    // The switch is read once, when TLC's class for these values is loaded: it must be set before, and it
    // holds for every use of TLC in this Java machine.
    System.setProperty("tlc2.value.impl.LazyValue.off", "true");
  }


  /** A state: TLC's state with its canonical text. */
  public static final class State {
    /** TLC's state, detached from any evaluation. */
    final RecState rec;
    /** The canonical text of the state, which decides equality. */
    private final String text;

    /** @param rec TLC's state, which is not modified afterwards */
    State(RecState rec) {
      this.rec = rec;
      this.text = rec.text();
    }

    /** Remembers the values of the state by their canonical texts. */
    State remember(Map<String, IValue> pool) {
      for (int v = 0; v < RecState.varCount(); v++) {
        pool.putIfAbsent(rec.valueText(v), rec.value(v));
      }
      return this;
    }

    /** Two states are equal iff their canonical texts are equal, that is iff their variables have equal values. */
    @Override
    public boolean equals(Object o) {
      return o instanceof State && text.equals(((State) o).text);
    }

    /** The hash code of the canonical text. */
    @Override
    public int hashCode() {
      return text.hashCode();
    }

    /** Returns the canonical text of the state. */
    @Override
    public String toString() {
      return text;
    }
  }

  /** TLC's tool for the specification, with the recorder. */
  private final RecordingTool tool;
  /** The action instances of the specification, as TLC splits the next-state relation; a token's rank is its index. */
  private final Action[] actions;
  /** The name of every action instance: its index in three digits, its name and the values of its parameters. */
  private final String[] actionNames;
  /** False if the configuration says {@code CHECK_DEADLOCK FALSE}. */
  private final boolean checkDeadlock;
  /**
   * The variables, by location, looked up as reads during the last evaluation of an action instance, over all
   * its choices of witnesses (see {@link #lastReads()}).
   */
  private BitSet lastReads = new BitSet();
  /**
   * The variables, by location, assigned in some successor of the last evaluation of an action instance (see
   * {@link #lastWrites()}).
   */
  private BitSet lastWrites = new BitSet();
  /** The values met so far, by canonical text: to make a state from the texts of a valuation. */
  private final Map<String, IValue> pool = new HashMap<>();
  /**
   * The values of the elements of set variables, by their texts: every element of a state that was looked at,
   * and every element an action tested, added or removed. The first value for a text is kept, in the one
   * representation of {@link Canon#normal}. A filtered family is decided on these values.
   */
  private final Map<String, IValue> elementPool = new HashMap<>();
  /** The filters of the filtered families read so far, by family key. */
  private final Map<String, FieldFilter> filterOf = new HashMap<>();
  /** True if existentials evaluated as predicates read a set variable through a filter. */
  private boolean filters;

  /**
   * The meaning of this system's family keys. {@code S has *} is every element cell of the set variable
   * {@code S}. {@code S has {filter}*} is every element cell of {@code S} whose element the filter admits
   * ({@link FieldFilter#admits}); the answer depends only on the filter and on the element named by the cell.
   */
  private final tlagraph.core.Families families = new tlagraph.core.Families() {
    /**
     * The name of the set variable of the key, with the separator: what every element cell of it starts with.
     * Fails for a key that is neither the plain family of a variable nor a filtered family read before.
     */
    @Override
    public String prefix(String familyKey) {
      int has = familyKey.indexOf(HAS);
      if (has < 0) {
        throw new IllegalStateException("not a family key of this system: " + familyKey);
      }
      String prefix = familyKey.substring(0, has + HAS.length());
      if (!familyKey.equals(prefix + Step.FAMILY) && !filterOf.containsKey(familyKey)) {
        throw new IllegalStateException("unknown family " + familyKey);
      }
      return prefix;
    }

    /**
     * For a filtered key: whether the cell is an element cell of the key's set variable whose element the
     * filter admits. Fails if the key was never read or the element of the cell has no known value.
     */
    @Override
    public boolean inFamily(String familyKey, String cell) {
      String prefix = prefix(familyKey);
      if (!cell.startsWith(prefix)) {
        return false;
      }
      if (familyKey.equals(prefix + Step.FAMILY)) {
        return true;
      }
      FieldFilter filter = filterOf.get(familyKey);
      IValue element = elementPool.get(cell.substring(prefix.length()));
      if (element == null) {
        throw new IllegalStateException("no value is known for the element of the cell " + cell);
      }
      return filter.admits(element);
    }
  };

  /** What separates the name of a set variable from the text of an element in the name of a cell. */
  private static final String HAS = " has ";
  /** The number of evaluations of an action instance on a state so far (see {@link #evaluations()}). */
  private long evaluations;

  /**
   * @param spec the specification file ({@code .tla})
   * @param config the configuration file ({@code .cfg})
   */
  public TlcSystem(File spec, File config) {
    FP64.Init();
    String dir = spec.getAbsoluteFile().getParent();
    String specName = strip(spec.getName(), ".tla");
    String cfgName = strip(config.getName(), ".cfg");
    if (!config.getAbsoluteFile().getParent().equals(dir)) {
      throw new IllegalArgumentException("the configuration must be in the directory of the specification");
    }
    if (Boolean.getBoolean(Tool.CDOT_KEY)) {
      throw new Unsupported("TLC's action composition (" + Tool.CDOT_KEY + ")");
    }
    if (!tlc2.value.impl.LazyValue.LAZYEVAL_OFF) {
      throw new IllegalStateException("TLC's cache of lazily evaluated values is on: its class was loaded before "
          + "this one; start the Java machine with -Dtlc2.value.impl.LazyValue.off=true");
    }
    this.tool = new RecordingTool(dir, specName, cfgName, new SimpleFilenameToStream(dir));
    if (tool.hasStateOrActionConstraints()) {
      throw new Unsupported("state or action constraints");
    }
    if (tool.hasSymmetry()) {
      throw new Unsupported("symmetry");
    }
    if (tool.getViewSpec() != null) {
      throw new Unsupported("a view");
    }
    if (tool.getTemporals().length > 0 || tool.getImpliedTemporals().length > 0) {
      throw new Unsupported("temporal properties");
    }
    if (tool.getImpliedActions().length > 0 || tool.getImpliedInits().length > 0) {
      throw new Unsupported("properties checked on steps or on initial states");
    }
    if (tool.getPostConditionSpecs().length > 0) {
      throw new Unsupported("postconditions");
    }
    Set<String> refused = SpecScan.refusedOperators(
        tool.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes(),
        tool.getModelConfig().getOverrides(), tool.getModelConfig().getModOverrides(), tool.getId());
    if (!refused.isEmpty()) {
      throw new Unsupported("operators that are not functions of the variables: " + refused);
    }
    if (tool.checkAssumptions() != EC.NO_ERROR) {
      throw new IllegalStateException("an assumption of the specification is false or cannot be evaluated");
    }
    this.checkDeadlock = tool.getModelConfig().getCheckDeadlock();
    this.actions = tool.getActions();
    this.actionNames = new String[actions.length];
    for (int i = 0; i < actions.length; i++) {
      Action a = actions[i];
      String name = a.getName() == null ? "action" : a.getName().toString();
      String ctx = a.con == null ? "" : a.con.toString();
      actionNames[i] = String.format("%03d:%s%s", i, name, ctx.isEmpty() || ctx.equals("[]") ? "" : ctx);
    }
  }

  /** {@code name} without the extension {@code ext}, if it ends with it. */
  private static String strip(String name, String ext) {
    return name.endsWith(ext) ? name.substring(0, name.length() - ext.length()) : name;
  }

  /** The number of action instances of the specification, as TLC splits them. */
  public int actionCount() {
    return actions.length;
  }

  /** True unless the configuration says {@code CHECK_DEADLOCK FALSE}. */
  public boolean checkDeadlock() {
    return checkDeadlock;
  }

  /** The number of evaluations of an action instance on a state so far. */
  public long evaluations() {
    return evaluations;
  }

  /**
   * Returns the initial states TLC computes, without repetition, each evaluated completely. Their values are remembered
   * for {@link #stateWith}.
   *
   * @throws IllegalStateException if an initial state leaves a variable without value
   */
  @Override
  public List<State> initialStates() {
    StateVec init = tool.getInitStates();
    List<State> out = new ArrayList<>();
    Set<State> seen = new HashSet<>();
    for (int i = 0; i < init.size(); i++) {
      RecState r = (RecState) init.elementAt(i);
      if (!r.allAssigned()) {
        throw new IllegalStateException("an initial state does not give a value to every variable");
      }
      r.force();
      State s = new State(r.detached()).remember(pool);
      if (seen.add(s)) {
        out.add(s);
      }
    }
    return out;
  }

  /** One successor as TLC produced it, with what was recorded for it. */
  private static final class Emitted {
    /** The successor, detached from the evaluation. */
    final RecState next;
    /** The variables, by location, read as a whole from the start of the evaluation up to this successor. */
    final BitSet reads;
    /** Finer reads (points of functions, elements of sets), by location; see {@link Recorder#points}. */
    final Map<Integer, Set<String>> points = new HashMap<>();
    /**
     * The variables, by location, whose assignment was taken as a finer write, so that their whole lookup was left out
     * of {@link #reads}.
     */
    final BitSet assignedFinely;
    /** The witnesses of the existentials over set variables that the successor was found with, as text. */
    final String witness;
    /** The filtered reads: for a set variable, by location, the filters it was read through. */
    final Map<Integer, Set<FieldFilter>> filtered = new HashMap<>();

    /**
     * Copies what the recorder holds when the successor is produced.
     *
     * @param next the successor, already detached
     * @param rec the recorder of the evaluation in progress
     */
    Emitted(RecState next, Recorder rec) {
      this.next = next;
      this.reads = (BitSet) rec.reads.clone();
      for (Map.Entry<Integer, Set<String>> e : rec.points.entrySet()) {
        points.put(e.getKey(), new java.util.TreeSet<>(e.getValue()));
      }
      this.assignedFinely = (BitSet) rec.assignedFinely.clone();
      StringBuilder sb = new StringBuilder();
      for (Recorder.Witness w : rec.follow) {
        sb.append(" [").append(w.name).append(" = ").append(w.key).append(" in ")
            .append(RecState.varName(w.loc)).append("]");
      }
      this.witness = sb.toString();
      for (Map.Entry<Integer, Set<FieldFilter>> f : rec.filtered.entrySet()) {
        filtered.put(f.getKey(), new java.util.LinkedHashSet<>(f.getValue()));
      }
    }
  }

  /** Thrown when a variable taken as a function or a set stops being one, or a function changes its domain. */
  public static final class ShapeChanged extends RuntimeException {
    /** Serialization version of the exception class. */
    private static final long serialVersionUID = 1L;
    /** The name of the variable that changed its shape; it is to be taken whole. */
    public final String variable;

    /**
     * @param variable the name of the variable
     * @param why what the variable was and the value it has now
     */
    ShapeChanged(String variable, String why) {
      super("the variable " + variable + " cannot have cells of its own: " + why);
      this.variable = variable;
    }
  }

  /**
   * The value of a cell that a valuation leaves out: an element that is not in a set. Neither this nor the
   * value of a cell for an element that is in the set is the text of a TLA+ value (a string is written with
   * quotes, a model value with a mark), so no variable and no point of a function can have them.
   */
  public static final String ABSENT = "no";
  /** The value of the cell of an element that is in a set. */
  private static final String PRESENT = "yes";

  /** With cells finer than variables: per variable its shape, and for a function the texts of its domain. */
  private byte[] shape;
  /**
   * For a variable with one cell per point: the texts of the points of its domain, by location; null for the other
   * variables.
   */
  private List<Set<String>> domain;
  /** The names of the variables kept as one cell each, whatever their values. */
  private final Set<String> keptWhole = new HashSet<>();

  /**
   * Turns on cells finer than variables. A variable whose value in the initial states is a function (also a
   * tuple, a sequence or a record) gets one cell for every point of its domain, which must then stay the same
   * (a sequence that grows is found out during the exploration and then taken whole); a variable whose
   * value is a set gets one cell for the presence of every element (an element that is not in the set has no
   * entry in a valuation). The other variables, and those named in {@code wholeVariables}, are one cell
   * each.
   *
   * <p>What is finer: {@code f[e]} reads the point {@code e}; {@code e \in S} and {@code e \notin S} read the
   * presence of {@code e}; {@code f' = [f EXCEPT ![k] = v]} writes the point {@code k}; {@code S' = S \cup T}
   * and {@code S' = S \ T} write the presence of the elements of {@code T}. Every other use of the variable
   * reads all its points, or all its elements, and every other assignment writes them all.
   *
   * <p>A use of a whole set reads the presence of every element it has and, as a family, the absence of every
   * other element (see {@link Step}): it depends on any step that adds or removes an element, while two steps
   * that add elements stay independent. An assignment of a whole set also reads the whole set (which elements
   * it removes depends on which are there).
   */
  public void fineCells(Set<String> wholeVariables) {
    keptWhole.addAll(wholeVariables);
    List<State> inits = initialStates();
    int n = RecState.varCount();
    shape = new byte[n];
    domain = new ArrayList<>();
    for (int v = 0; v < n; v++) {
      domain.add(null);
      if (keptWhole.contains(RecState.varName(v))) {
        continue;
      }
      byte sh = -1;
      Set<String> dom = null;
      for (State s : inits) {
        IValue val = s.rec.value(v);
        SortedMap<String, String> pts = Canon.points(val);
        byte here = pts != null ? Recorder.FUNCTION : Canon.elements(val) != null ? Recorder.SET : Recorder.SCALAR;
        if (sh == -1) {
          sh = here;
          dom = pts == null ? null : pts.keySet();
        } else if (sh != here || (pts != null && !pts.keySet().equals(dom))) {
          sh = Recorder.SCALAR;
        }
      }
      shape[v] = sh == -1 ? Recorder.SCALAR : sh;
      domain.set(v, shape[v] == Recorder.FUNCTION ? new java.util.TreeSet<>(dom) : null);
    }
    tool.recorder.shape = shape;
    tool.recorder.witnesses = witnesses;
    tool.recorder.filters = filters;
  }

  /** True if existentials over set variables are followed witness by witness (see {@link #witnesses(boolean)}). */
  private boolean witnesses;

  /**
   * Whether, with cells finer than variables, an existential ({@code \E m \in S : G /\ R}), a set constructor
   * ({@code {m \in S : G /\ R}}) and a guarded universal quantifier ({@code \A m \in S : G => R}) over a set
   * variable, with {@code G} a filter ({@link FieldFilter}), read only the elements the filter admits: those
   * present, and the absence of all others the filter admits. This holds for the three constructs evaluated as
   * expressions, for a universal quantifier that is a conjunct of an action, and, when witnesses are off, for an
   * existential that produces the successors of an action. Adding or removing an element the filter does not
   * admit then creates no conflict with this read; other reads, writes and the identity of tokens may still
   * create one. Off by default; to be set before {@link #fineCells(Set)}.
   */
  public void filters(boolean on) {
    filters = on;
  }

  /** The key of the family of the element cells of the set variable at {@code v} that {@code filter} admits. */
  private static String filteredFamily(int v, FieldFilter filter) {
    return RecState.varName(v) + HAS + "{" + filter.key() + "}" + Step.FAMILY;
  }

  /**
   * Whether, with cells finer than variables, an existential over a set variable in an action is followed
   * witness by witness: {@code \E x \in S : ...} with {@code S} written directly then reads the presence of
   * its witness and not the whole set, and the witness is part of the token (two witnesses that lead to the
   * same successor are two tokens: the number of graphs can go up as well as down). Off by default; to be set
   * before {@link #fineCells(Set)}.
   */
  public void witnesses(boolean on) {
    witnesses = on;
  }

  /** The filters found in the text of the specification (see {@link FieldFilter#report}); for inspection. */
  public List<String> filterReport() {
    return FieldFilter.report(tool.getSpecProcessor().getRootModule());
  }

  /** True if cells finer than variables are on. */
  public boolean fineCells() {
    return shape != null;
  }

  /** {@link #ABSENT} with cells finer than variables; null with one cell per variable, where no cell is left out. */
  @Override
  public Object absent() {
    return shape == null ? null : ABSENT;
  }

  /** The name of the cell of the point {@code key} of the function variable at {@code v}: {@code f[key]}. */
  private static String point(int v, String key) {
    return RecState.varName(v) + "[" + key + "]";
  }

  /** The name of the cell of the element {@code el} of the set variable at {@code v}: {@code S has el}. */
  private static String element(int v, String el) {
    return RecState.varName(v) + " has " + el;
  }

  /** The key of a read map for "every other element of the set is absent". */
  private static String otherElements(int v) {
    return RecState.varName(v) + " has " + Step.FAMILY;
  }

  /** The points of a function variable in a state; fails if it is no function with the domain of the start. */
  private SortedMap<String, String> pointsOf(RecState r, int v) {
    SortedMap<String, String> pts = Canon.points(r.value(v));
    if (pts == null || !pts.keySet().equals(domain.get(v))) {
      throw new ShapeChanged(RecState.varName(v), "it was a function with the domain " + domain.get(v)
          + " and has the value " + r.valueText(v));
    }
    return pts;
  }

  /**
   * The texts of the elements of a set variable in a state; fails if it is no longer a set.
   *
   * @throws ShapeChanged if the value of the variable is not a set
   */
  private java.util.SortedSet<String> elementsOf(RecState r, int v) {
    return new java.util.TreeSet<>(elementValuesOf(r, v).keySet());
  }

  /** The elements of a set variable in a state, by their texts; their values are kept in the element pool. */
  private SortedMap<String, tlc2.value.impl.Value> elementValuesOf(RecState r, int v) {
    SortedMap<String, tlc2.value.impl.Value> els = Canon.elementValues(r.value(v));
    if (els == null) {
      throw new ShapeChanged(RecState.varName(v), "it was a set and has the value " + r.valueText(v));
    }
    for (Map.Entry<String, tlc2.value.impl.Value> e : els.entrySet()) {
      elementPool.putIfAbsent(e.getKey(), e.getValue());
    }
    return els;
  }

  /** The step for one successor with cells finer than variables; null if it changes nothing. */
  private Step<State> fineStep(State s, int i, Emitted e, Set<String> names) {
    int n = RecState.varCount();
    TreeMap<String, Object> reads = new TreeMap<>();
    TreeMap<String, Object> writes = new TreeMap<>();
    BitSet whole = (BitSet) e.reads.clone();
    // Writes. A finer write is used only if the two values of the variable differ exactly as it says.
    for (int v = 0; v < n; v++) {
      if (e.next.kind(v) == RecState.FRAME) {
        continue;
      }
      if (e.next.kind(v) != RecState.WRITE) {
        throw new IllegalStateException("variable " + RecState.varName(v) + " is neither written nor framed");
      }
      FineWrite fw = e.next.fine(v);
      if (shape[v] == Recorder.SCALAR) {
        writes.put(RecState.varName(v), e.next.valueText(v));
      } else if (shape[v] == Recorder.FUNCTION) {
        SortedMap<String, String> before = pointsOf(s.rec, v);
        SortedMap<String, String> after = pointsOf(e.next, v);
        boolean fits = fw != null;
        if (fits) {
          for (String k : after.keySet()) {
            if (!fw.set.contains(k) && !after.get(k).equals(before.get(k))) {
              fits = false;
            }
          }
        }
        if (!fits) {
          if (e.assignedFinely.get(v)) {
            whole.set(v); // its lookup was left out of the reads
          }
          for (Map.Entry<String, String> p : after.entrySet()) {
            writes.put(point(v, p.getKey()), p.getValue());
          }
        } else {
          for (String k : fw.set) {
            if (after.containsKey(k)) {
              writes.put(point(v, k), after.get(k));
            }
          }
        }
      } else {
        java.util.SortedSet<String> before = elementsOf(s.rec, v);
        java.util.SortedSet<String> after = elementsOf(e.next, v);
        boolean fits = fw != null;
        if (fits) {
          java.util.TreeSet<String> expect = new java.util.TreeSet<>(before);
          expect.addAll(fw.set);
          expect.removeAll(fw.removed);
          fits = expect.equals(after);
        }
        if (!fits) {
          whole.set(v);
          for (String el : after) {
            writes.put(element(v, el), PRESENT);
          }
          for (String el : before) {
            if (!after.contains(el)) {
              writes.put(element(v, el), ABSENT);
            }
          }
        } else {
          for (String el : fw.set) {
            writes.put(element(v, el), PRESENT);
          }
          for (String el : fw.removed) {
            writes.put(element(v, el), ABSENT);
          }
        }
      }
    }
    // Reads of whole variables.
    for (int v = whole.nextSetBit(0); v >= 0; v = whole.nextSetBit(v + 1)) {
      if (shape[v] == Recorder.SCALAR) {
        reads.put(RecState.varName(v), s.rec.valueText(v));
      } else if (shape[v] == Recorder.FUNCTION) {
        for (Map.Entry<String, String> p : pointsOf(s.rec, v).entrySet()) {
          reads.put(point(v, p.getKey()), p.getValue());
        }
      } else {
        for (String el : elementsOf(s.rec, v)) {
          reads.put(element(v, el), PRESENT);
        }
        reads.put(otherElements(v), ABSENT);
      }
    }
    // Finer reads.
    for (Map.Entry<Integer, Set<String>> pr : e.points.entrySet()) {
      int v = pr.getKey();
      if (shape[v] == Recorder.FUNCTION) {
        SortedMap<String, String> pts = pointsOf(s.rec, v);
        for (String k : pr.getValue()) {
          if (pts.containsKey(k)) {
            reads.put(point(v, k), pts.get(k));
          }
        }
      } else if (shape[v] == Recorder.SET) {
        java.util.SortedSet<String> els = elementsOf(s.rec, v);
        for (String el : pr.getValue()) {
          reads.put(element(v, el), els.contains(el) ? PRESENT : ABSENT);
        }
      }
    }
    // Reads through a filter: the elements the filter admits, present or absent.
    for (Map.Entry<Integer, Set<FieldFilter>> fr : e.filtered.entrySet()) {
      int v = fr.getKey();
      SortedMap<String, tlc2.value.impl.Value> els = elementValuesOf(s.rec, v);
      for (FieldFilter filter : fr.getValue()) {
        for (Map.Entry<String, tlc2.value.impl.Value> el : els.entrySet()) {
          if (filter.admits(el.getValue())) {
            reads.put(element(v, el.getKey()), PRESENT);
          }
        }
        String key = filteredFamily(v, filter);
        filterOf.putIfAbsent(key, filter);
        reads.put(key, ABSENT);
      }
    }
    // A step changes the state.
    SortedMap<String, Object> now = cells(s);
    boolean changes = false;
    for (Map.Entry<String, Object> w : writes.entrySet()) {
      Object old = now.get(w.getKey());
      if (!w.getValue().equals(old == null ? ABSENT : old)) {
        changes = true;
      }
    }
    if (!changes) {
      return null;
    }
    String name = actionNames[i] + e.witness + " " + writes;
    if (!names.add(name)) {
      return null;
    }
    return new Step<>(new Token(i, name), reads, writes, new State(e.next).remember(pool), families);
  }

  /**
   * The variables that occur in the text of an action instance, frames apart (see {@link StaticFootprint}):
   * a set meant to contain the footprint of every step of the instance. Whoever uses it checks, at every step,
   * that the step stays inside it.
   */
  public SortedSet<String> mentioned(int action) {
    SortedSet<String> names = StaticFootprint.of(actions[action].pred, tool.getId());
    // A declaration of an instantiated module is no variable of the specification: it stands for the
    // expression the instantiation gives it, whose variables the walk has found too.
    Set<String> variables = new HashSet<>();
    for (int v = 0; v < RecState.varCount(); v++) {
      variables.add(RecState.varName(v));
    }
    names.retainAll(variables);
    return names;
  }

  /**
   * The variables assigned (not framed) in some successor that the last evaluation of an action instance
   * produced, also in a successor that changes nothing and is therefore no step.
   */
  public SortedSet<String> lastWrites() {
    java.util.TreeSet<String> out = new java.util.TreeSet<>();
    for (int v = lastWrites.nextSetBit(0); v >= 0; v = lastWrites.nextSetBit(v + 1)) {
      out.add(RecState.varName(v));
    }
    return out;
  }

  /**
   * The variables looked up during the last evaluation of an action instance, whatever it produced (also
   * nothing, or only a successor that changes nothing). With witnesses the instance is evaluated once for every
   * choice of witnesses, and the variables of all these evaluations are given.
   */
  public SortedSet<String> lastReads() {
    java.util.TreeSet<String> out = new java.util.TreeSet<>();
    for (int v = lastReads.nextSetBit(0); v >= 0; v = lastReads.nextSetBit(v + 1)) {
      out.add(RecState.varName(v));
    }
    return out;
  }

  /** The name of an action instance: its position, its name and the values of its parameters. */
  public String actionName(int action) {
    return actionNames[action];
  }

  /**
   * The state that has the values of {@code view} for the variables it names and those of {@code base} for the
   * others. Every value of {@code view} must be the value of a cell of a state of this system or of a write
   * map of one of its steps.
   */
  public State stateWith(State base, SortedMap<String, Object> view) {
    IValue[] vals = new IValue[RecState.varCount()];
    for (int v = 0; v < vals.length; v++) {
      Object text = view.get(RecState.varName(v));
      if (text == null) {
        vals[v] = base.rec.value(v);
      } else {
        vals[v] = pool.get(text);
        if (vals[v] == null) {
          throw new IllegalArgumentException("a value this system never produced: " + text);
        }
      }
    }
    return new State(RecState.of(vals));
  }

  /** The successors of one action instance at a state, stuttering ones included, in TLC's order. */
  private List<Emitted> evaluate(State s, int action) {
    evaluations++;
    List<Emitted> out = new ArrayList<>();
    final BitSet written = new BitSet();
    lastWrites = written;
    Recorder rec = tool.recorder;
    INextStateFunctor f = new INextStateFunctor() {
      /**
       * Keeps a successor that TLC produced with all the witnesses this evaluation follows: evaluates it
       * completely (as a read, not a frame), notes the variables it writes, and records it with a copy of
       * what the recorder holds at this point.
       */
      @Override
      public Object addElement(TLCState s0, Action a, TLCState s1) {
        if (rec.witnessDepth != rec.follow.size()) {
          return this; // found with fewer witnesses than this evaluation follows: another evaluation has it
        }
        if (!s1.allAssigned()) {
          throw new IllegalStateException("a successor of " + actionNames[action]
              + " does not give a value to every variable");
        }
        // The successor is evaluated completely and copied in its normal representation while the step is still
        // recorded. TLC's own state is left as it is: TLC goes on evaluating with it for its other successors.
        boolean wasInFrame = rec.inFrame;
        rec.inFrame = false;
        RecState next;
        try {
          ((RecState) s1).force();
          next = ((RecState) s1).detached();
        } finally {
          rec.inFrame = wasInFrame;
        }
        for (int v = 0; v < RecState.varCount(); v++) {
          if (((RecState) s1).kind(v) == RecState.WRITE) {
            written.set(v);
          }
        }
        out.add(new Emitted(next, rec));
        return this;
      }
    };
    // One evaluation for every choice of witnesses (see Recorder.follow); without existentials over set
    // variables, or with variables as cells, there is one evaluation.
    java.util.ArrayDeque<List<Recorder.Witness>> todo = new java.util.ArrayDeque<>();
    todo.add(java.util.Collections.emptyList());
    BitSet looked = new BitSet();
    while (!todo.isEmpty()) {
      rec.follow = todo.poll();
      rec.begin(s.rec);
      try {
        tool.getNextStates(f, s.rec, actions[action]);
        for (Map.Entry<String, IValue> el : rec.elements.entrySet()) {
          if (!elementPool.containsKey(el.getKey())) {
            // An element that an action tested, added or removed comes from an expression, not from a state.
            elementPool.put(el.getKey(), Canon.normal((tlc2.value.impl.Value) el.getValue()));
          }
        }
        rec.elements.clear();
        for (List<Recorder.Witness> more : rec.found) {
          todo.add(more);
        }
      } finally {
        looked.or(rec.reads);
        lastReads = looked;
        rec.end();
        rec.follow = java.util.Collections.emptyList();
      }
    }
    return out;
  }

  /** Returns the steps of every action instance at the state, in the order of the instances (see {@link #stepsOf}). */
  @Override
  public List<Step<State>> steps(State s) {
    List<Step<State>> out = new ArrayList<>();
    for (int i = 0; i < actions.length; i++) {
      out.addAll(stepsOf(s, i));
    }
    return out;
  }

  /** The steps of one action instance at a state: one for every successor that changes the state. */
  public List<Step<State>> stepsOf(State s, int i) {
    List<Step<State>> out = new ArrayList<>();
    int n = RecState.varCount();
    {
      Set<String> names = new HashSet<>();
      for (Emitted e : evaluate(s, i)) {
        if (shape != null) {
          Step<State> a = fineStep(s, i, e, names);
          if (a != null) {
            out.add(a);
          }
          continue;
        }
        TreeMap<String, Object> writes = new TreeMap<>();
        boolean changes = false;
        for (int v = 0; v < n; v++) {
          if (e.next.kind(v) == RecState.WRITE) {
            String val = e.next.valueText(v);
            pool.putIfAbsent(val, e.next.value(v));
            writes.put(RecState.varName(v), val);
            if (!val.equals(s.rec.valueText(v))) {
              changes = true;
            }
          } else if (e.next.kind(v) != RecState.FRAME) {
            throw new IllegalStateException("variable " + RecState.varName(v) + " is neither written nor framed");
          }
        }
        if (!changes) {
          continue; // a stuttering step is not an event
        }
        String name = actionNames[i] + " " + writes;
        if (!names.add(name)) {
          continue; // the same successor produced twice
        }
        TreeMap<String, Object> reads = new TreeMap<>();
        for (int v = e.reads.nextSetBit(0); v >= 0; v = e.reads.nextSetBit(v + 1)) {
          reads.put(RecState.varName(v), s.rec.valueText(v));
        }
        out.add(new Step<>(new Token(i, name), reads, writes, new State(e.next)));
      }
    }
    return out;
  }

  /**
   * True if no action instance has any successor at the state, a stuttering one included: a deadlock in TLC's
   * sense.
   */
  public boolean isDeadlock(State s) {
    for (int i = 0; i < actions.length; i++) {
      if (!evaluate(s, i).isEmpty()) {
        return false;
      }
    }
    return true;
  }

  /** The names of the invariants of the configuration that do not hold at the state. */
  public List<String> violatedInvariants(State s) {
    List<String> out = new ArrayList<>();
    Action[] invs = tool.getInvariants();
    String[] names = tool.getInvNames();
    for (int i = 0; i < invs.length; i++) {
      if (!tool.isValid(invs[i], s.rec)) {
        out.add(names[i]);
      }
    }
    return out;
  }

  /**
   * Returns the valuation of the state: with one cell per variable, the canonical text of every variable; with finer
   * cells, the text of every point of a function variable and {@link #PRESENT} for every element of a set variable
   * (absent elements have no entry), and the text of every other variable.
   */
  @Override
  public SortedMap<String, Object> cells(State s) {
    TreeMap<String, Object> out = new TreeMap<>();
    for (int v = 0; v < RecState.varCount(); v++) {
      if (shape == null || shape[v] == Recorder.SCALAR) {
        out.put(RecState.varName(v), s.rec.valueText(v));
      } else if (shape[v] == Recorder.FUNCTION) {
        for (Map.Entry<String, String> p : pointsOf(s.rec, v).entrySet()) {
          out.put(point(v, p.getKey()), p.getValue());
        }
      } else {
        for (String el : elementsOf(s.rec, v)) {
          out.put(element(v, el), PRESENT);
        }
      }
    }
    return out;
  }

  /** Returns the canonical text of the state. */
  @Override
  public String render(State s) {
    return s.toString();
  }
}
