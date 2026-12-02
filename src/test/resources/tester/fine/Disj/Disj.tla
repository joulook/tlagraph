---- MODULE Disj ----
\* A writes f by EXCEPT in one disjunct and with a whole new function in the other.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ x' = 1 /\ (\/ f' = [f EXCEPT ![1] = 1]
                        \/ f' = [i \in 1..2 |-> 1])
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 2] /\ UNCHANGED x
Next == A \/ B
====
