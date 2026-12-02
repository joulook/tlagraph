---- MODULE Nested ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..3 |-> 1] /\ x = 0
A == x = 0 /\ f[f[1]] = 1 /\ x' = 1 /\ UNCHANGED f
B == f[1] = 1 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
C == f[2] = 1 /\ f' = [f EXCEPT ![2] = 3] /\ UNCHANGED x
Next == A \/ B \/ C
====
