---- MODULE FunOfFun ----
\* A function of functions updated by nested paths, by a whole inner function and with @.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..2 |-> [j \in 1..2 |-> 0]] /\ x = 0
A == f[1][2] = 0 /\ f' = [f EXCEPT ![1][2] = 1] /\ UNCHANGED x
B == x = 0 /\ f[1][1] = 0 /\ x' = 1 /\ UNCHANGED f
C == f[2][1] = 0 /\ f' = [f EXCEPT ![2] = [j \in 1..2 |-> 3]] /\ UNCHANGED x
D == f[1][1] = 0 /\ f' = [f EXCEPT ![1][1] = @ + 2] /\ UNCHANGED x
Next == A \/ B \/ C \/ D
====
