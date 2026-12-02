---- MODULE PairKeyTuple ----
\* A function on pairs addressed both as f[a, b] and as f[<<a, b>>].
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x
Init == f = [p \in {1,2} \X {1,2} |-> 0] /\ x = 0
A == x = 0 /\ f[<<1,2>>] = 0 /\ x' = 1 /\ UNCHANGED f
B == f[1,2] = 0 /\ f' = [f EXCEPT ![<<1,2>>] = 1] /\ UNCHANGED x
C == f[<<2,1>>] = 0 /\ f' = [f EXCEPT ![2,1] = 1] /\ UNCHANGED x
Next == A \/ B \/ C
====
