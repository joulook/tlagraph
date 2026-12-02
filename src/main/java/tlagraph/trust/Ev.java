package tlagraph.trust;

/** An event of an execution graph. Immutable. */
final class Ev {
  /** A read of a data location. */
  static final byte READ = 0;
  /** A write of a data location. */
  static final byte WRITE = 1;
  /** The read of a lock acquisition: it must read "free" for the acquisition to go on. */
  static final byte LOCK_READ = 2;
  /** The write of a lock acquisition ("held"), right after its read in the thread. */
  static final byte LOCK_WRITE = 3;
  /** The release of a lock: a write of "free". */
  static final byte UNLOCK = 4;
  /** The thread stopped for ever. */
  static final byte BLOCK = 5;
  /**
   * Not an event of the program: the thread waits for a lock that is held. It is the last entry of its thread
   * and is taken away when a write to the lock is added, or when nothing else can run.
   */
  static final byte PARK = 6;

  /** The start of a section (a mark of the program, neither read nor write). */
  static final byte BEGIN = 7;
  /**
   * Not an event of the program: the thread gave up a section that had no step and waits until one of the
   * locations in {@link #value} (a set of names) is written.
   */
  static final byte AWAIT = 8;
  /** What is left of an {@link #AWAIT} once the thread was woken: it keeps the time the waiting started. */
  static final byte WOKEN = 9;

  /** The source of a read that reads the initial value. */
  static final int INIT = -1;
  /** The value of {@link #rf} for an entry that is not a read. */
  static final int NONE = -2;
  /**
   * The number of low bits of an identity that hold the index in the thread; a thread can have at most {@code 1 << 20}
   * entries.
   */
  private static final int SHIFT = 20;

  /** The thread of the entry. */
  final int thread;
  /** The position of the entry in its thread, from 0. */
  final int index;
  /** The kind of the entry, one of the byte constants of this class. */
  final byte kind;
  /**
   * The location accessed: a data location, or the location of a lock for lock entries and {@link #PARK}; null for
   * {@link #BLOCK}, {@link #BEGIN}, {@link #AWAIT} and {@link #WOKEN}.
   */
  final String loc;
  /**
   * The value written, for a write; for {@link #AWAIT}, the set of locations whose writes wake the thread; else
   * null.
   */
  final Object value;
  /** For a read: the identity of the write it reads from, or {@link #INIT}. Else {@link #NONE}. */
  final int rf;
  /** The position in the order in which the events were added. */
  final int stamp;
  /**
   * True for a write that revisited the read of an acquisition which was then taken away (the thread waits
   * instead). The read that would show the revisit is gone, so the write itself remembers it: it must not be
   * taken away by a later revisit, as if a read added before it read from it.
   */
  final boolean pinned;
  /**
   * Experimental "await" form: true for the lock write at which a section was cut by another's revisit. A
   * section that then turns out to have no step is taken out of the graph only back to this point: the thread
   * keeps the locks it held when it was cut. Unlike a pinned write, it may be taken away by a later revisit.
   */
  final boolean anchor;

  /** An entry that is neither pinned nor an anchor. */
  Ev(int thread, int index, byte kind, String loc, Object value, int rf, int stamp) {
    this(thread, index, kind, loc, value, rf, stamp, false, false);
  }

  /** An entry with every field given. */
  Ev(int thread, int index, byte kind, String loc, Object value, int rf, int stamp, boolean pinned,
      boolean anchor) {
    this.pinned = pinned;
    this.anchor = anchor;
    this.thread = thread;
    this.index = index;
    this.kind = kind;
    this.loc = loc;
    this.value = value;
    this.rf = rf;
    this.stamp = stamp;
  }

  /**
   * Returns the identity of the entry at position {@code index} of thread {@code thread}: the two packed into one int.
   */
  static int id(int thread, int index) {
    return (thread << SHIFT) | index;
  }

  /** Returns the thread of the entry with identity {@code id}. */
  static int threadOf(int id) {
    return id >> SHIFT;
  }

  /** Returns the position in its thread of the entry with identity {@code id}. */
  static int indexOf(int id) {
    return id & ((1 << SHIFT) - 1);
  }

  /** Returns the identity of this entry. */
  int id() {
    return id(thread, index);
  }

  /** True for a read of a data location and for the read of a lock acquisition. */
  boolean isRead() {
    return kind == READ || kind == LOCK_READ;
  }

  /** True for a write of a data location, for the write of a lock acquisition and for a release. */
  boolean isWrite() {
    return kind == WRITE || kind == LOCK_WRITE || kind == UNLOCK;
  }

  /** Returns a copy of this entry that reads from the write {@code newRf}. */
  Ev withRf(int newRf) {
    return new Ev(thread, index, kind, loc, value, newRf, stamp, pinned, anchor);
  }

  /** Returns a copy of this entry marked as {@link #pinned}. */
  Ev pin() {
    return new Ev(thread, index, kind, loc, value, rf, stamp, true, anchor);
  }

  /** Returns a copy of this entry marked as an {@link #anchor}. */
  Ev anchored() {
    return new Ev(thread, index, kind, loc, value, rf, stamp, pinned, true);
  }

  /**
   * Renders the entry as thread, index, kind, location, the value written or the source read, and stamp; for example
   * {@code t0.3:R(x)<-1.2@7} is a read of {@code x} by thread 0 that reads from entry 2 of thread 1.
   */
  @Override
  public String toString() {
    String[] names = {"R", "W", "LR", "LW", "U", "BLOCK", "PARK", "BEGIN", "AWAIT", "WOKEN"};
    return "t" + thread + "." + index + ":" + names[kind] + (loc == null ? "" : "(" + loc + ")")
        + (isWrite() ? "=" + value : "") + (isRead() ? "<-" + (rf == INIT ? "init" : threadOf(rf) + "." + indexOf(rf)) : "")
        + "@" + stamp;
  }
}
