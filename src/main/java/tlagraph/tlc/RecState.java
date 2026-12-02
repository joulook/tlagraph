package tlagraph.tlc;

import java.util.HashSet;
import java.util.Set;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.StateVec;
import tlc2.tool.TLCState;
import tlc2.util.FP64;
import tlc2.value.IValue;
import tlc2.value.impl.Value;
import util.UniqueString;

/**
 * A TLC state that tells the recorder how it is used while an action is evaluated.
 *
 * <p>TLC evaluates an action on a current state {@code s0} and builds the successor {@code s1} by binding its
 * variables. With this class as TLC's state class:
 * <ul>
 *   <li>a lookup of a variable on {@code s0}, or on a copy of it (TLC's lazy values keep a copy of the state
 *       they were made at and evaluate their bodies on it), is a read, unless it is made by TLC's treatment of
 *       {@code UNCHANGED} (then the variable is only carried over: a frame);</li>
 *   <li>a bind on {@code s1} is a write, unless it is made by the treatment of {@code UNCHANGED} (a frame);</li>
 *   <li>a lookup on {@code s1} of a variable that is a frame returns the value of the current state, so it is a
 *       read; and the treatment of {@code UNCHANGED} for a variable that is already written compares the written
 *       value with the current one, which is a read as well.</li>
 * </ul>
 * A lookup on any other state (one kept inside a value from an earlier evaluation) is not a read of the current
 * state and is not recorded. The values TLC caches on a state are not kept: a cached value would hide the reads
 * of a later evaluation.
 */
public final class RecState extends TLCState {
  /** Serialization version of the state class. */
  private static final long serialVersionUID = 1L;

  /** The kind of a variable that has no value in this state. */
  static final byte NONE = 0;
  /** The kind of a variable bound outside the treatment of {@code UNCHANGED}: a write. */
  static final byte WRITE = 1;
  /** The kind of a variable bound by the treatment of {@code UNCHANGED}: carried over from the current state. */
  static final byte FRAME = 2;

  /** The recorder of the tool in use, or null. */
  static Recorder recorder;

  /** The value of every variable, indexed by TLC's location of the variable; null for a variable not bound yet. */
  private final IValue[] values;
  /** How every variable got its value, indexed by location: {@link #NONE}, {@link #WRITE} or {@link #FRAME}. */
  private final byte[] kind;
  /** For a variable assigned by a finer write (see {@link FineWrite}): what it writes; else null. */
  private FineWrite[] fine;
  /** The state this one was copied from, through any number of copies; null for a state that is not a copy. */
  private RecState root;
  /** For a successor under construction and its copies: the number of the evaluation that made it; else 0. */
  private long epoch;

  /**
   * @param values the values of the variables, used without a copy
   * @param kind how each variable got its value, used without a copy
   */
  private RecState(IValue[] values, byte[] kind) {
    this.values = values;
    this.kind = kind;
  }

  /**
   * Makes {@code child} a copy of this state for the recorder: it gets the same root (this state, if this is not a
   * copy), the same evaluation number and a copy of the finer writes. Returns {@code child}.
   */
  private RecState derived(RecState child) {
    child.root = root != null ? root : this;
    child.epoch = epoch;
    child.fine = fine == null ? null : fine.clone();
    return child;
  }

  /** True if a lookup on this state is a lookup on the state the recorder's action is evaluated on. */
  public boolean isCurrentFor(Recorder rec) {
    return this == rec.current || root == rec.current;
  }

  /** True if the variable at {@code loc} has a value in this state. Not a read. */
  public boolean hasValue(int loc) {
    return values[loc] != null;
  }

  /** What the assignment of the variable at {@code loc} writes, if it is finer than the variable; else null. */
  FineWrite fine(int loc) {
    return fine == null ? null : fine[loc];
  }

  /** A state with the given values, one per variable in TLC's order; every variable counts as written. */
  static RecState of(IValue[] values) {
    byte[] kind = new byte[values.length];
    java.util.Arrays.fill(kind, WRITE);
    return new RecState(values.clone(), kind);
  }

  /**
   * A copy that has no relation to this state, used as a state of the system. The copy holds every value in the
   * one representation of {@link Canon#normal}, so that what later actions read depends on the values of the
   * state only and not on how they were built. This state keeps its own values: TLC may still be evaluating
   * with it. Call {@link #force} first, and call this while the step that produced the state is still recorded.
   */
  public RecState detached() {
    IValue[] normal = values.clone();
    for (int i = 0; i < normal.length; i++) {
      if (normal[i] != null) {
        normal[i] = Canon.normal((Value) normal[i]);
      }
    }
    RecState c = new RecState(normal, kind.clone());
    c.fine = fine == null ? null : fine.clone();
    return c;
  }

  /**
   * Evaluates every value completely, as TLC does when it fingerprints a state. A value that cannot be
   * enumerated makes TLC fail here, as it would in TLC.
   */
  public void force() {
    for (IValue v : values) {
      if (v != null) {
        v.deepNormalize();
        v.fingerPrint(FP64.New());
      }
    }
  }

  /** Makes this class the state class of TLC. Call after the tool is constructed. */
  public static void install(Recorder rec) {
    recorder = rec;
    int n = vars.length;
    TLCState.Empty = new RecState(new IValue[n], new byte[n]);
  }

  /** The number of state variables of the specification. */
  static int varCount() {
    return vars.length;
  }

  /** The name of the state variable at location {@code loc}. */
  public static String varName(int loc) {
    return vars[loc].getName().toString();
  }

  /** The value of the variable at {@code loc}, or null; unlike {@link #lookup}, never recorded as a read. */
  IValue value(int loc) {
    return values[loc];
  }

  /** How the variable at {@code loc} got its value: {@link #NONE}, {@link #WRITE} or {@link #FRAME}. */
  byte kind(int loc) {
    return kind[loc];
  }

  /**
   * Returns a state without values; while an action is evaluated it carries the number of the evaluation, so that
   * lookups on it count as lookups on a successor under construction.
   */
  @Override
  public TLCState createEmpty() {
    int n = vars.length;
    RecState s = new RecState(new IValue[n], new byte[n]);
    Recorder rec = recorder;
    if (rec != null && rec.active) {
      s.epoch = rec.epoch;
    }
    return s;
  }

  /**
   * Binds the variable {@code name}: a write, or a frame while TLC treats {@code UNCHANGED}. If a finer write is
   * pending for this variable (and no {@code UNCHANGED} is treated), it is attached to the variable and the recorder's
   * pending write is cleared; otherwise any finer write attached earlier is dropped.
   */
  @Override
  public TLCState bind(UniqueString name, IValue value) {
    int loc = name.getVarLoc();
    values[loc] = value;
    Recorder rec = recorder;
    kind[loc] = rec != null && rec.inFrame ? FRAME : WRITE;
    if (rec != null && rec.pendingLoc == loc && rec.pending != null && !rec.inFrame) {
      if (fine == null) {
        fine = new FineWrite[values.length];
      }
      fine[loc] = rec.pending;
      rec.pending = null;
      rec.pendingLoc = -1;
      if (rec.suppress == loc) {
        rec.suppress = -1; // the assignment is over: no later lookup is part of it
      }
    } else if (fine != null) {
      fine[loc] = null;
    }
    return this;
  }

  /**
   * Not used by the evaluation this class serves.
   *
   * @throws UnsupportedOperationException always
   */
  @Override
  public TLCState bind(SymbolNode id, IValue value) {
    throw new UnsupportedOperationException("bind by symbol node");
  }

  /** Takes the value of the variable {@code name} away; it has no kind and no finer write any more. */
  @Override
  public TLCState unbind(UniqueString name) {
    int loc = name.getVarLoc();
    values[loc] = null;
    kind[loc] = NONE;
    if (fine != null) {
      fine[loc] = null;
    }
    return this;
  }

  /**
   * Returns the value of {@code var} (null for a name that is not a state variable) and records the lookup as the class
   * comment describes: on the current state or a copy of it, a read unless {@code UNCHANGED} is treated or the lookup
   * is part of a finer access; on a successor of the evaluation in progress, a read of a framed variable outside
   * {@code UNCHANGED}, of a written variable inside it, and of a variable assigned by a finer write.
   */
  @Override
  public IValue lookup(UniqueString var) {
    int loc = var.getVarLoc();
    if (loc < 0) {
      return null;
    }
    IValue v = values[loc];
    Recorder rec = recorder;
    if (rec != null && rec.active) {
      if (this == rec.current || root == rec.current) {
        if (!rec.inFrame) {
          if (rec.suppress == loc) {
            // Part of a finer access: recorded by whoever asked for it, not as a read of the whole variable.
            rec.suppress = -1;
            rec.consumed = true;
            if (rec.pendingFilter != null && rec.pendingFilterLoc == loc) {
              // The lookup of the bound of a quantifier that reads this set through a filter.
              rec.filtered(loc, rec.pendingFilter);
              rec.pendingFilter = null;
              rec.pendingFilterLoc = -1;
            }
          } else {
            rec.reads.set(loc);
          }
        }
      } else if (epoch == rec.epoch && v != null) {
        if ((kind[loc] == FRAME && !rec.inFrame) || (kind[loc] == WRITE && rec.inFrame)) {
          rec.reads.set(loc);
        } else if (!rec.inFrame && fine != null && fine[loc] != null) {
          // The variable was assigned by a finer write: its other points or elements are carried over from
          // the current state, so its successor value depends on them.
          rec.reads.set(loc);
        }
      }
    }
    return v;
  }

  /** True if {@code var} is a state variable with a value in this state. Not a read. */
  @Override
  public boolean containsKey(UniqueString var) {
    int loc = var.getVarLoc();
    return loc >= 0 && values[loc] != null;
  }

  /** A shallow copy that keeps the relation to the original: lookups on it are recorded as on the original. */
  @Override
  public TLCState copy() {
    return copy(derived(new RecState(values.clone(), kind.clone())));
  }

  /**
   * A copy with deep copies of the values that keeps the relation to the original: lookups on it are recorded as on the
   * original.
   */
  @Override
  public TLCState deepCopy() {
    IValue[] vals = new IValue[values.length];
    for (int i = 0; i < vals.length; i++) {
      if (values[i] != null) {
        vals[i] = values[i].deepCopy();
      }
    }
    return deepCopy(derived(new RecState(vals, kind.clone())));
  }

  /** Adds a copy of this state, which keeps the relation to this state, to {@code states}. */
  @Override
  public StateVec addToVec(StateVec states) {
    return states.addElement(this.copy());
  }

  /** Normalizes every value that is bound. */
  @Override
  public void deepNormalize() {
    for (IValue v : values) {
      if (v != null) {
        v.deepNormalize();
      }
    }
  }

  /**
   * TLC's fingerprint of the values of all variables, in location order.
   *
   * @throws IllegalStateException if a variable has no value
   */
  @Override
  public long fingerPrint() {
    long fp = FP64.New();
    for (IValue v : values) {
      if (v == null) {
        throw new IllegalStateException("a state with a variable that has no value has no fingerprint");
      }
      fp = v.fingerPrint(fp);
    }
    return fp;
  }

  /** True if every variable has a value. */
  @Override
  public boolean allAssigned() {
    for (IValue v : values) {
      if (v == null) {
        return false;
      }
    }
    return true;
  }

  /** The declarations of the variables that have no value. */
  @Override
  public Set<OpDeclNode> getUnassigned() {
    Set<OpDeclNode> out = new HashSet<>();
    for (int i = 0; i < values.length; i++) {
      if (values[i] == null) {
        out.add(vars[i]);
      }
    }
    return out;
  }

  /** Always null: no value is cached on this state, since a cached value would hide the reads of a later evaluation. */
  @Override
  public Value getCached(int key) {
    return null;
  }

  /** Returns {@code value} without caching it (see {@link #getCached}). */
  @Override
  public Value setCached(int key, Value value) {
    return value;
  }

  /**
   * Two states are equal iff every variable is unbound in both or has equal values in both; the kinds and the relations
   * to other states do not count.
   */
  @Override
  public boolean equals(Object obj) {
    if (!(obj instanceof RecState)) {
      return false;
    }
    RecState o = (RecState) obj;
    for (int i = 0; i < values.length; i++) {
      if (values[i] == null ? o.values[i] != null : (o.values[i] == null || !values[i].equals(o.values[i]))) {
        return false;
      }
    }
    return true;
  }

  /** The fingerprint, cut to an {@code int}; consistent with {@link #equals} for states with all variables bound. */
  @Override
  public int hashCode() {
    return (int) fingerPrint();
  }

  /** The canonical text of the state: its variables with their normalized values. */
  String text() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < values.length; i++) {
      if (i > 0) {
        sb.append(", ");
      }
      sb.append(varName(i)).append(" = ").append(valueText(i));
    }
    return sb.toString();
  }

  /** The canonical text of the value of a variable: equal texts exactly for equal values (see {@link Canon}). */
  String valueText(int loc) {
    IValue v = values[loc];
    if (v == null) {
      return "?";
    }
    return Canon.text(v);
  }

  /** Returns the canonical text of the state. */
  @Override
  public String toString() {
    return text();
  }

  /** Returns the canonical text of the state; the previous state is ignored. */
  @Override
  public String toString(TLCState lastState) {
    return text();
  }

  /** Returns the canonical text of the state; the variable list and the previous state are ignored. */
  @Override
  public String toString(UniqueString[] vs, TLCState lastState) {
    return text();
  }
}
