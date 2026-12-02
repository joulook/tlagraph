package tlagraph.tester;

import java.io.File;
import tlagraph.tlc.TlcSystem;

/**
 * Touches TLC's class of lazily evaluated values before the adapter can turn its cache off, then asks for the
 * system of a specification: the adapter must refuse. Prints {@code preload:} and what happened.
 */
public final class PreloadMain {
  /** Not instantiable: the class only has a {@code main} method. */
  private PreloadMain() {}

  /**
   * Reads TLC's switch for the cache, which loads its class, prints whether the cache was already off, and then
   * prints whether the adapter accepted or refused the specification.
   *
   * @param args the specification and its configuration file
   */
  public static void main(String[] args) {
    boolean off = tlc2.value.impl.LazyValue.LAZYEVAL_OFF;
    System.out.println("preload:");
    System.out.println("cacheOffBefore=" + off);
    try {
      new TlcSystem(new File(args[0]), new File(args[1]));
      System.out.println("outcome=accepted");
    } catch (IllegalStateException e) {
      System.out.println("outcome=refused");
    }
  }
}
