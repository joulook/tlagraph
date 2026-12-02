---- MODULE FineElements ----
\* Elements of a set: insertions, tests, a removal, a use of the whole set, and an assignment of the whole set.
EXTENDS Naturals, FiniteSets
VARIABLES S, seen, n, cleared
Init == S = {} /\ seen = 0 /\ n = 0 /\ cleared = 0
Add(i) == i \notin S /\ cleared = 0 /\ seen < 2 /\ S' = S \cup {i} /\ UNCHANGED <<seen, n, cleared>>
See == seen = 0 /\ 1 \in S /\ seen' = 1 /\ UNCHANGED <<S, n, cleared>>
Drop == 2 \in S /\ seen = 1 /\ S' = S \ {2} /\ seen' = 2 /\ UNCHANGED <<n, cleared>>
Count == n = 0 /\ Cardinality(S) = 2 /\ n' = 2 /\ UNCHANGED <<S, seen, cleared>>
Clear == cleared = 0 /\ n = 2 /\ cleared' = 1 /\ S' = {} /\ UNCHANGED <<seen, n>>
Next == (\E i \in {1, 2, 3} : Add(i)) \/ See \/ Drop \/ Count \/ Clear
====
