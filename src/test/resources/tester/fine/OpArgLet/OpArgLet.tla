---- MODULE OpArgLet ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, x, y
Init == f = [i \in 1..2 |-> 0] /\ x = 0 /\ y = 0
Op(v) == v + 1
A == x = 0 /\ x' = Op(f[2]) /\ UNCHANGED <<f, y>>
D == y = 0 /\ LET a == f[2] IN y' = a + a + 1 /\ UNCHANGED <<f, x>>
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 5] /\ UNCHANGED <<x, y>>
C == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C \/ D
====
