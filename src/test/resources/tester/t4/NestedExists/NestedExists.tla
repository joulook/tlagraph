---- MODULE NestedExists ----
\* An existential over constants nested under a conjunction, with a guard on y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x = 0 /\ y < 2 /\ \E v \in {1, 2} : (v > y /\ x' = v) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
