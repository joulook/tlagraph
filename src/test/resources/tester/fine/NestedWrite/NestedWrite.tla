---- MODULE NestedWrite ----
\* A writes the point of f whose key is the current value of f[2].
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..3 |-> 1] /\ x = 0
A == x = 0 /\ x' = 1 /\ f' = [f EXCEPT ![f[2]] = 3]
B == f[1] = 1 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
C == f[2] = 1 /\ f' = [f EXCEPT ![2] = 2] /\ UNCHANGED x
Next == A \/ B \/ C
====
