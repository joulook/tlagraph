package tlagraph.tlc;

/** The specification or its configuration uses something this tool refuses. */
public final class Unsupported extends RuntimeException {
  /** Serialization version of the exception class. */
  private static final long serialVersionUID = 1L;

  /** @param what the construct that is not supported, as it is shown to the user */
  public Unsupported(String what) {
    super(what);
  }
}
