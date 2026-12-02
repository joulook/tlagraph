---- MODULE InEnabled ----
\* A reads a point of f inside ENABLED; B and C write single points.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x, y
Init == f = [i \in 1..2 |-> 0] /\ x = 0 /\ y = 0
A == x = 0 /\ ENABLED (f[2] = 0 /\ y' = 1) /\ x' = 1 /\ UNCHANGED <<f, y>>
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 5] /\ UNCHANGED <<x, y>>
C == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C
====
