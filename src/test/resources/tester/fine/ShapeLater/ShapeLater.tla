---- MODULE ShapeLater ----
\* A replaces f by a function with a larger domain.
\* Tests that f is then taken as one cell and the result equals TLC's.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ x' = 1 /\ f' = [i \in 1..3 |-> 0]
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 1] /\ UNCHANGED x
C == f[2] = 0 /\ f' = [f EXCEPT ![2] = 1] /\ UNCHANGED x
Next == A \/ B \/ C
====
