---- MODULE KeyOutside ----
\* An EXCEPT names a key outside the domain of f together with a key inside it.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ f' = [f EXCEPT ![3] = 1, ![1] = 1] /\ x' = 1
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
Next == A \/ B
====
