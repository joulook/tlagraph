---- MODULE UnchangedFine ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> 0] /\ x = 0
A == x = 0 /\ f[1] = 0 /\ x' = 1 /\ UNCHANGED f
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 2] /\ UNCHANGED x
C == f[1] = 0 /\ f' = [f EXCEPT ![1] = 2] /\ UNCHANGED x
Next == A \/ B \/ C
====
