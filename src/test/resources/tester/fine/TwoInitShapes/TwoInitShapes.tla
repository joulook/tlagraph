---- MODULE TwoInitShapes ----
\* Two initial states in which f has different domains, so it is one cell.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f \in {[i \in 1..2 |-> 0], [i \in 1..3 |-> 0]} /\ x = 0
A == f[1] = 0 /\ f' = [f EXCEPT ![1] = 1] /\ UNCHANGED x
B == x = 0 /\ f[2] = 0 /\ x' = 1 /\ UNCHANGED f
Next == A \/ B
====
