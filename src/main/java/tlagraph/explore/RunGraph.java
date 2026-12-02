package tlagraph.explore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import tlagraph.core.Step;

/**
 * The execution graph of a run: the initial valuation, the events, the reads-from function and the coherence
 * order.
 *
 * <p>An event is a step of the run with its identity (token, index among the events of the token, from 0). For
 * each cell an event reads, {@code rf} is the last earlier event writing that cell, or the initial state. For
 * each cell, {@code co} is the list of the events writing it, in the order of the run.
 *
 * <p>Within one fixed interpretation of family keys (see {@link tlagraph.core.Families}), two runs have equal
 * {@code RunGraph}s iff they have the same graph; graphs of systems that interpret a key differently must not be
 * compared. Equality is structural: the initial
 * valuation, and for every event its identity, its read map with the source of every read, and its write map;
 * and the list of writers of every cell. Names and values are compared with {@code equals}, never by their
 * printed form; the events are kept by identity, not by position in the run. ({@code po} is the order of the
 * indices of a token, and {@code fr} is determined by {@code rf} and {@code co}.) A read of a family of cells
 * (see {@link Step}) has, as its source, the last writer of every cell of the family written before it.
 */
public final class RunGraph {
  /** The identity of the initial state as the source of a read. */
  private static final List<Object> INIT = Collections.unmodifiableList(new ArrayList<>(List.of("init")));

  /**
   * The structural form of the graph, compared by {@code equals}: the initial valuation, the map from the identity of
   * every event to its read map (each value paired with the source of the read) and its write map, and the map from
   * every written cell to its list of writers in run order.
   */
  private final List<Object> structure;
  /** The number of events, which is the length of the run. */
  private final int events;
  /** The hash code of {@link #structure}, computed once. */
  private final int hash;

  /**
   * @param structure the structural form of the graph
   * @param events the number of events
   */
  private RunGraph(List<Object> structure, int events) {
    this.structure = structure;
    this.events = events;
    this.hash = structure.hashCode();
  }

  /** The number of events. */
  public int size() {
    return events;
  }

  /** The graph of a run from the initial valuation {@code initial} (see {@code TokenSystem.cells}). */
  public static <S> RunGraph of(SortedMap<String, Object> initial, List<Step<S>> run) {
    Map<List<Object>, Integer> count = new HashMap<>();
    Map<String, List<Object>> lastWriter = new HashMap<>();
    TreeMap<String, List<Object>> co = new TreeMap<>();
    Map<List<Object>, List<Object>> events = new HashMap<>();
    for (Step<S> a : run) {
      if (a.families() != run.get(0).families()) {
        throw new IllegalArgumentException("the steps of a run have one interpretation of family keys");
      }
      List<Object> tok = List.of(a.token().rank(), a.token().name());
      int idx = count.merge(tok, 1, Integer::sum) - 1;
      List<Object> id = List.of(a.token().rank(), a.token().name(), idx);
      TreeMap<String, Object> reads = new TreeMap<>();
      for (Map.Entry<String, Object> r : a.reads().entrySet()) {
        if (Step.isFamily(r.getKey())) {
          // A read of a family of cells: its sources are the last writers of all the cells of the family
          // written so far (the cells never written are read from the initial state).
          String prefix = a.families().prefix(r.getKey());
          TreeMap<String, Object> sources = new TreeMap<>();
          for (Map.Entry<String, List<Object>> w : lastWriter.entrySet()) {
            if (w.getKey().startsWith(prefix) && a.families().inFamily(r.getKey(), w.getKey())) {
              sources.put(w.getKey(), w.getValue());
            }
          }
          reads.put(r.getKey(), List.of(r.getValue(), sources));
        } else {
          reads.put(r.getKey(), List.of(r.getValue(), lastWriter.getOrDefault(r.getKey(), INIT)));
        }
      }
      if (events.put(id, List.of(reads, new TreeMap<>(a.writes()))) != null) {
        throw new IllegalStateException("two events with one identity");
      }
      for (String c : a.writes().keySet()) {
        lastWriter.put(c, id);
        co.computeIfAbsent(c, k -> new ArrayList<>()).add(id);
      }
    }
    // A map from identity to event has structural equality whatever its iteration order.
    List<Object> structure = List.of(new TreeMap<>(initial), events, co);
    return new RunGraph(structure, run.size());
  }

  /** Two graphs are equal iff their structural forms are equal; the cached hash codes are compared first. */
  @Override
  public boolean equals(Object o) {
    return o instanceof RunGraph && hash == ((RunGraph) o).hash && structure.equals(((RunGraph) o).structure);
  }

  /** Returns the hash code of the structural form, computed at construction. */
  @Override
  public int hashCode() {
    return hash;
  }

  /** A printed form, for people. It is not used to compare graphs. */
  @Override
  public String toString() {
    return structure.toString();
  }
}
