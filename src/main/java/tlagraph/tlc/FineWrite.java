package tlagraph.tlc;

import java.util.Set;
import java.util.TreeSet;

/**
 * What an assignment writes when it is finer than its variable: for a function, the arguments whose values it
 * sets ({@code f' = [f EXCEPT ![k] = v]}); for a set, the elements it adds ({@code S' = S \cup T}) or removes
 * ({@code S' = S \ T}). The other points and elements are carried over.
 */
public final class FineWrite {
  /** Texts of the arguments set, or of the elements added. */
  public final Set<String> set = new TreeSet<>();
  /** Texts of the elements removed (sets only). */
  public final Set<String> removed = new TreeSet<>();
}
