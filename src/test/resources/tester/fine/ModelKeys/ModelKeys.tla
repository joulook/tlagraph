---- MODULE ModelKeys ----
\* A function whose domain is a set of model values, written point by point.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS P, p1, p2
VARIABLES f, x
Init == f = [p \in P |-> 0] /\ x = 0
A(p) == f[p] = 0 /\ f' = [f EXCEPT ![p] = 1] /\ UNCHANGED x
B == x = 0 /\ f[p1] = 0 /\ x' = 1 /\ UNCHANGED f
Next == (\E p \in P : A(p)) \/ B
====
