---- MODULE MultiPair ----
\* One EXCEPT with several pairs, a repeated key and a value that uses @.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [i \in 1..3 |-> 0] /\ x = 0
A == f[1] = 0 /\ f' = [f EXCEPT ![1] = 1, ![2] = @ + 1, ![1] = 2] /\ UNCHANGED x
B == x = 0 /\ f[2] = 0 /\ x' = 1 /\ UNCHANGED f
C == x = 0 /\ f[3] = 0 /\ x' = 2 /\ UNCHANGED f
D == f[3] = 0 /\ f' = [f EXCEPT ![3] = f[2] + 1] /\ UNCHANGED x
Next == A \/ B \/ C \/ D
====
