---- MODULE RecFcnState ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
f[n \in 0..5] == IF n = 0 THEN y ELSE f[n-1] + 1
A == x' = f[2] /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
