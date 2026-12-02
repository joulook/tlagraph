---- MODULE Box ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
vars == <<x, y>>
Init == x = 0 /\ y = 0
A == x < 2 /\ x' = x + y /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
Spec == Init /\ [][Next]_vars
====
