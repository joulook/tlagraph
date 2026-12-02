---- MODULE LazyInside ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x, y
Init == f = [i \in 1..2 |-> 0] /\ x = 0 /\ y = 0
A == x = 0 /\ x' = [i \in {1} |-> f[2]][1] + 1 /\ UNCHANGED <<f, y>>
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 5] /\ UNCHANGED <<x, y>>
C == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED <<x, y>>
D == y = 0 /\ y' = Cardinality({i \in 1..2 : f[i] = 5}) + 1 /\ UNCHANGED <<f, x>>
Next == A \/ B \/ C \/ D
====
