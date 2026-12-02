---- MODULE TwoInitSame ----
\* Two initial states in which f has the same domain.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f \in {[i \in 1..2 |-> 0], [i \in 1..2 |-> 1]} /\ x = 0
A == f[1] < 2 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
B == x = 0 /\ f[2] = 0 /\ x' = 1 /\ UNCHANGED f
Next == A \/ B
====
