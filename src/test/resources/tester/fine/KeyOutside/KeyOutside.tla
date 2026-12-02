---- MODULE KeyOutside ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ f' = [f EXCEPT ![3] = 1, ![1] = 1] /\ x' = 1
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
Next == A \/ B
====
