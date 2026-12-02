---- MODULE HigherOrder ----
\* A higher-order operator applied to an operator that reads y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Ap(Op(_), v) == Op(v)
Add(v) == v + y
A == x' = Ap(Add, 1) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
