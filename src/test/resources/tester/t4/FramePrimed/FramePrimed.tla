---- MODULE FramePrimed ----
\* A frames y and then reads y' to compute x'.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == UNCHANGED y /\ x' = y' + 1
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
