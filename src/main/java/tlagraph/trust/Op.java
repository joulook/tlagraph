package tlagraph.trust;

/** The next operation of a thread of a program. */
public final class Op {
  /** The kinds of operation. */
  public enum Kind {
    /** Reads a location. */
    READ,
    /** Writes a value to a location. */
    WRITE,
    /** Acquires a lock: waits until it is free, then holds it. */
    LOCK,
    /** Releases a lock. */
    UNLOCK,
    /** Stops the thread for ever, as {@code assume(false)}. */
    BLOCK,
    /** Marks the start of a section (experimental "await" form of a program of sections). */
    BEGIN,
    /**
     * The section the thread is in has no step: its events since the last {@link #BEGIN} are taken out of the
     * graph, and the thread waits until one of the given locations is written. Allowed only while the thread
     * has written nothing but locks in the section and holds every lock it took in it.
     */
    ABANDON
  }

  /** What the operation does. */
  public final Kind kind;
  /**
   * The location: a data location, or the location of a lock for {@link Kind#LOCK} and {@link Kind#UNLOCK};
   * null for {@link Kind#BLOCK}, {@link Kind#BEGIN} and {@link Kind#ABANDON}.
   */
  public final String loc;
  /**
   * The value written, for {@link Kind#WRITE}; for {@link Kind#ABANDON}, the set of locations whose writes wake
   * the thread; else null.
   */
  public final Object value;

  /** An operation with the given fields; created through the static factory methods. */
  private Op(Kind kind, String loc, Object value) {
    this.kind = kind;
    this.loc = loc;
    this.value = value;
  }

  /** A read of a location. */
  public static Op read(String loc) {
    return new Op(Kind.READ, loc, null);
  }

  /** A write of a value to a location. */
  public static Op write(String loc, Object value) {
    return new Op(Kind.WRITE, loc, value);
  }

  /** An acquisition of the lock at a location. */
  public static Op lock(String loc) {
    return new Op(Kind.LOCK, loc, null);
  }

  /** A release of the lock at a location. */
  public static Op unlock(String loc) {
    return new Op(Kind.UNLOCK, loc, null);
  }

  /** The thread stops for good. */
  public static Op block() {
    return new Op(Kind.BLOCK, null, null);
  }

  /** The start of a section (used by the experimental form in which a refused section leaves no events). */
  public static Op begin() {
    return new Op(Kind.BEGIN, null, null);
  }

  /** @param cells the locations whose writes wake the thread (a {@code java.util.Set} of names) */
  public static Op abandon(java.util.Set<String> cells) {
    return new Op(Kind.ABANDON, null, cells);
  }
}
