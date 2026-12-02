---- MODULE WholeSet ----
\* Three actions each add one element to a set, once; one action counts the elements, once. The additions are
\* independent of each other, and the count depends on each of them. A complete graph is fixed by which
\* additions come before the count: 2 * 2 * 2 = 8. With the set as one cell the four actions are pairwise
\* dependent: 4! = 24.
EXTENDS Naturals, FiniteSets
VARIABLES S, n
Init == S = {} /\ n = 0
Add(i) == i \notin S /\ S' = S \cup {i} /\ UNCHANGED n
Count == n = 0 /\ n' = Cardinality(S) + 1 /\ UNCHANGED S
Next == (\E i \in {1, 2, 3} : Add(i)) \/ Count
====
