---- MODULE UnchangedFcnOfVar ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
F(v) == v % 2
A == y < 3 /\ y' = y + 2 /\ UNCHANGED F(y) /\ UNCHANGED x
B == x' = y /\ UNCHANGED y
Next == A \/ B
====
