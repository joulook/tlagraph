package tlagraph.tlc;

import java.util.BitSet;

/** What is recorded while TLC evaluates one action on one state. */
public final class Recorder {
  /** True while an action is evaluated. */
  public boolean active;
  /** True while TLC treats an {@code UNCHANGED} expression itself (not what it evaluates or continues with). */
  public boolean inFrame;
  /** The shapes of the variables for cells finer than variables, by location; null when cells are variables. */
  public byte[] shape;
  /** A variable that is one cell: every use reads it whole and every assignment writes it whole. */
  public static final byte SCALAR = 0;
  /** A function with a domain that stays the same: one cell for every point of its domain. */
  public static final byte FUNCTION = 1;
  /** A set: one cell for the presence of every element. */
  public static final byte SET = 2;
  /**
   * The location of a variable whose next lookup on the current state is part of a finer access (one point of
   * a function, one element of a set, or an update of some points or elements), not a read of the whole
   * variable; -1 if none. The lookup sets {@link #consumed} and resets this.
   */
  public int suppress = -1;
  /**
   * Set by the lookup that {@link #suppress} left out of the reads: tells the finer access that asked for it that the
   * variable was indeed looked up on the current state.
   */
  public boolean consumed;
  /** The finer reads so far: for a function the texts of the arguments read, for a set of the elements tested. */
  public final java.util.Map<Integer, java.util.Set<String>> points = new java.util.HashMap<>();
  /** The variables whose whole lookup was left out because their assignment was taken as a finer write. */
  public final BitSet assignedFinely = new BitSet();
  /** A finer write about to be bound: the location of its variable (-1 if none) and what it writes. */
  public int pendingLoc = -1;
  /**
   * What the finer write about to be bound writes; null if none. The bind of the variable at {@link #pendingLoc}
   * attaches it to the successor and clears it.
   */
  public FineWrite pending;

  /**
   * A witness of an existential over a set variable: the node of the existential, the variable, and the text
   * of the element.
   */
  public static final class Witness {
    /** The syntax node of the existential, which identifies it within one evaluation. */
    public final Object node;
    /** The location of the set variable the existential ranges over. */
    public final int loc;
    /** The name of the existential in a token: its bound identifier and its place in the text. */
    public final String name;
    /** The canonical text (see {@link Canon}) of the element chosen. */
    public final String key;

    /**
     * @param node the syntax node of the existential
     * @param loc the location of the set variable
     * @param name the name under which the existential appears in a token
     * @param key the canonical text of the element chosen
     */
    public Witness(Object node, int loc, String name, String key) {
      this.node = node;
      this.loc = loc;
      this.name = name;
      this.key = key;
    }
  }

  /** True if an existential over a set variable in an action is followed witness by witness. */
  public boolean witnesses;
  /**
   * The witnesses this evaluation follows, outermost first: at the existential that is entered with
   * {@link #witnessDepth} of them already taken, only the element of the next one is tried (and no element at
   * all if the existential is another one). Where all are taken, a further existential is not entered: its
   * elements are put into {@link #found}, each to be followed by an evaluation of its own.
   */
  public java.util.List<Witness> follow = java.util.Collections.emptyList();
  /**
   * The number of witnesses of {@link #follow} already taken by the existentials entered on the current path of the
   * evaluation. A successor is kept only if it is produced with all of them taken.
   */
  public int witnessDepth;
  /**
   * The choices of witnesses this evaluation found still to be followed: each is {@link #follow} extended by one
   * element of an existential reached with all of {@link #follow} taken.
   */
  public final java.util.List<java.util.List<Witness>> found = new java.util.ArrayList<>();

  /**
   * True if existentials, set constructors and guarded universal quantifiers over a set variable read the set
   * through the filter of their condition, where they have one.
   */
  public boolean filters;
  /** The filtered reads so far: for a set variable, by location, the filters it was read through. */
  public final java.util.Map<Integer, java.util.Set<FieldFilter>> filtered = new java.util.HashMap<>();
  /**
   * Values of elements that an evaluation named without their being in a state: elements tested for
   * membership, added or removed. By their texts; collected until the owner of the recorder takes them.
   */
  public final java.util.Map<String, tlc2.value.IValue> elements = new java.util.HashMap<>();

  /**
   * A filter waiting for the lookup of its set variable: when the variable at {@link #pendingFilterLoc} is next
   * looked up on the current state as part of a finer access, that lookup is the read through this filter.
   * Null if none. Used where the successors are produced before the caller regains control.
   */
  public FieldFilter pendingFilter;
  /** The location of the set variable of {@link #pendingFilter}, or -1. */
  public int pendingFilterLoc = -1;

  /** Records that the set variable at {@code loc} was read through {@code filter}. */
  public void filtered(int loc, FieldFilter filter) {
    filtered.computeIfAbsent(loc, k -> new java.util.LinkedHashSet<>()).add(filter);
  }

  /** Records a finer read of the variable at {@code loc}. */
  public void point(int loc, String key) {
    points.computeIfAbsent(loc, k -> new java.util.TreeSet<>()).add(key);
  }

  /** The state on which the action is evaluated. */
  public RecState current;
  /** The variables read so far, by location. */
  public final BitSet reads = new BitSet();
  /** The number of the evaluation in progress; successor states made during it carry this number. */
  public long epoch;

  /** Starts recording the evaluation of an action on the state {@code s0}; everything recorded before is dropped. */
  public void begin(RecState s0) {
    current = s0;
    epoch++;
    reads.clear();
    points.clear();
    filtered.clear();
    pendingFilter = null;
    pendingFilterLoc = -1;
    assignedFinely.clear();
    suppress = -1;
    consumed = false;
    pendingLoc = -1;
    pending = null;
    witnessDepth = 0;
    found.clear();
    inFrame = false;
    active = true;
  }

  /** Stops recording. */
  public void end() {
    active = false;
    inFrame = false;
    current = null;
  }
}
