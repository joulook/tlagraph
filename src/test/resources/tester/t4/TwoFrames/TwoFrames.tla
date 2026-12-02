---- MODULE TwoFrames ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == \/ (x' = 1 /\ UNCHANGED y)
     \/ (x' = 1 /\ y' = y)
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
