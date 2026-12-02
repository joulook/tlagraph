---- MODULE SetOfFcnRead ----
\* The cardinality of a set of functions filtered by a predicate over y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x' = Cardinality({f \in [{1,2} -> 0..2] : f[1] = y}) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
