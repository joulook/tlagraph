---- MODULE ModelKeys ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS P, p1, p2
VARIABLES f, x
Init == f = [p \in P |-> 0] /\ x = 0
A(p) == f[p] = 0 /\ f' = [f EXCEPT ![p] = 1] /\ UNCHANGED x
B == x = 0 /\ f[p1] = 0 /\ x' = 1 /\ UNCHANGED f
Next == (\E p \in P : A(p)) \/ B
====
