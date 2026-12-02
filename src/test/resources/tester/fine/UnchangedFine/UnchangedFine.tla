---- MODULE UnchangedFine ----
\* A reads a point of f and leaves f unchanged; B and C write single points.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ f[1] = 0 /\ x' = 1 /\ UNCHANGED f
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 2] /\ UNCHANGED x
C == f[1] = 0 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
Next == A \/ B \/ C
====
