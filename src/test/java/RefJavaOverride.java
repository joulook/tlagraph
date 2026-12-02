import tlc2.value.impl.IntValue;
import tlc2.value.impl.Value;

/**
 * A Java override of the operator {@code Flip} of the module {@code RefJavaOverride} of the test resources: TLC
 * loads a class with the name of a module from the class path and replaces the operators that have a static
 * method of their name. This one is not a function of its argument. The scan must refuse the specification.
 */
public final class RefJavaOverride {
  /** The number of calls of {@link #Flip} so far; its parity decides the result, so equal arguments differ. */
  private static int calls;

  private RefJavaOverride() {}

  /** The Java implementation of the operator {@code Flip}: not a function of the state, so it must be refused. */
  public static Value Flip(Value v) {
    return IntValue.gen(1 + (++calls % 2));
  }
}
