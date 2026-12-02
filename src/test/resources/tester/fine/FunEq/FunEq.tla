---- MODULE FunEq ----
\* A compares two function variables as wholes; B and C change one point of each.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, g, x
Init == f = [i \in 1..2 |-> 0] /\ g = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ f = g /\ x' = 1 /\ UNCHANGED <<f, g>>
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 1] /\ UNCHANGED <<g, x>>
C == g[2] = 0 /\ g' = [g EXCEPT ![2] = 1] /\ UNCHANGED <<f, x>>
Next == A \/ B \/ C
====
