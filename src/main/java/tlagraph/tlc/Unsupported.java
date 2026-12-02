package tlagraph.tlc;

/** The specification or its configuration uses something this tool refuses. */
public final class Unsupported extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public Unsupported(String what) {
    super(what);
  }
}
