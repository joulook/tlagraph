---- MODULE TwoInitShapes ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f \in {[i \in 1..2 |-> 0], [i \in 1..3 |-> 0]} /\ x = 0
A == f[1] = 0 /\ f' = [f EXCEPT ![1] = 1] /\ UNCHANGED x
B == x = 0 /\ f[2] = 0 /\ x' = 1 /\ UNCHANGED f
Next == A \/ B
====
