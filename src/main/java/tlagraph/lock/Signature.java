package tlagraph.lock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The execution graph of a program of locked sections, in a form that can be compared: for every lock the
 * threads that acquired it, in order; for every thread, for each of its sections in order, the values it read
 * and the map it wrote (empty for the section after which the thread stopped).
 *
 * <p>Why this is the graph: a thread's events are fixed by what its sections read; every access to a cell is made
 * under the lock of the cell, so the source of every read and the order of the writes of a cell follow from the
 * order of the acquisitions of its lock; and the source of every acquisition is the release before it in that
 * order. Two executions with equal signatures have the same events and the same reads-from and write orders.
 */
public final class Signature {
  /** For every cell, the threads that acquired its lock, in the order of the acquisitions. */
  private final SortedMap<String, List<Integer>> acquisitions = new TreeMap<>();
  /** For every thread, its sections in order, each the pair of the values read and the map written. */
  private final List<List<List<Object>>> sections = new ArrayList<>();

  /** An empty signature for an execution of the program of the given model. */
  public Signature(SectionModel model) {
    for (String c : model.initial().keySet()) {
      acquisitions.put(c, Collections.synchronizedList(new ArrayList<>()));
    }
    for (int i = 0; i < model.threads(); i++) {
      sections.add(Collections.synchronizedList(new ArrayList<>()));
    }
  }

  /** Thread {@code thread} has acquired the lock of {@code cell}. */
  public void acquired(String cell, int thread) {
    acquisitions.get(cell).add(thread);
  }

  /** A section of {@code thread} read {@code view} and wrote {@code writes} (null: it wrote nothing and stopped). */
  public void section(int thread, SortedMap<String, Object> view, Map<String, Object> writes) {
    sections.get(thread).add(List.of(new TreeMap<>(view), writes == null ? new TreeMap<>() : new TreeMap<>(writes)));
  }

  /**
   * Returns a snapshot of the signature as nested lists, the pair of the acquisition orders and the sections; equality,
   * hashing and printing use it.
   */
  private List<Object> structure() {
    List<Object> acq = new ArrayList<>();
    for (Map.Entry<String, List<Integer>> e : acquisitions.entrySet()) {
      acq.add(List.of(e.getKey(), new ArrayList<>(e.getValue())));
    }
    List<Object> sec = new ArrayList<>();
    for (List<List<Object>> s : sections) {
      sec.add(new ArrayList<>(s));
    }
    return List.of(acq, sec);
  }

  /**
   * Two signatures are equal if every lock has the same order of acquiring threads and every thread the same sections.
   */
  @Override
  public boolean equals(Object o) {
    return o instanceof Signature && structure().equals(((Signature) o).structure());
  }

  /** Returns a hash of the same snapshot that {@link #equals} compares. */
  @Override
  public int hashCode() {
    return structure().hashCode();
  }

  /** Renders the acquisition orders and the sections as nested lists. */
  @Override
  public String toString() {
    return structure().toString();
  }
}
