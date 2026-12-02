package tlagraph.core;

/**
 * The meaning of the family keys of a token system.
 *
 * <p>A read map may contain a family key (see {@link Step}): it stands for every cell of the family that the
 * read map does not list, all read with the absent value. This interface says which cells a key stands for.
 *
 * <p>Contract. For one system the interpretation is fixed for the whole exploration:
 * {@link #inFamily(String, String)} is a function of its two arguments only, independent of the state, of the
 * order of calls and of anything learned in the meantime; and whenever it is true, the cell starts with
 * {@link #prefix(String)} of the key. Every step of a system carries the same interpretation. A key the system
 * does not know is an error, never a reason to fall back to another rule: for a key or a cell the system has not
 * made yet both methods may fail, and from the moment they answer the answer is fixed.
 */
public interface Families {
  /**
   * A text that every cell of the family starts with. It only narrows a search among sorted cell names; the
   * empty text is always correct.
   *
   * @param familyKey a family key of a read map
   */
  String prefix(String familyKey);

  /**
   * Whether a cell belongs to a family.
   *
   * @param familyKey a family key of a read map
   * @param cell the name of a cell
   */
  boolean inFamily(String familyKey, String cell);

  /**
   * The interpretation in which a family key is a cell-name prefix followed by {@link Step#FAMILY}, and a cell
   * is in the family iff its name starts with that prefix.
   */
  Families BY_PREFIX = new Families() {
    /** The key without its final {@link Step#FAMILY}. */
    @Override
    public String prefix(String familyKey) {
      return Step.familyPrefix(familyKey);
    }

    /** True iff the name of the cell starts with the prefix of the key. */
    @Override
    public boolean inFamily(String familyKey, String cell) {
      return cell.startsWith(Step.familyPrefix(familyKey));
    }
  };
}
