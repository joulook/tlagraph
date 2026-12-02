---- MODULE Records ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES r, x
Init == r = [a |-> 0, b |-> 0] /\ x = 0
A == r.a = 0 /\ r' = [r EXCEPT !.a = 1] /\ UNCHANGED x
B == x = 0 /\ r.b = 0 /\ x' = 1 /\ UNCHANGED r
C == r.b < 2 /\ r' = [r EXCEPT !.b = @ + 1] /\ UNCHANGED x
D == x = 0 /\ r["a"] = 0 /\ x' = 2 /\ UNCHANGED r
Next == A \/ B \/ C \/ D
====
