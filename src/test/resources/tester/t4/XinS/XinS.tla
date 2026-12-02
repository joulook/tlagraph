---- MODULE XinS ----
\* x' \in {y, y + 1}: an assignment by membership in a set computed from y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x = 0 /\ x' \in {y, y + 1} /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
