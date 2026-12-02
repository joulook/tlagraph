---- MODULE UnchangedAfterWrite ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x' = y /\ UNCHANGED x /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
C == x < 2 /\ x' = x + 1 /\ UNCHANGED y
Next == A \/ B \/ C
====
