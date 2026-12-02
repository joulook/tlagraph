---- MODULE TwoFrames ----
\* Two disjuncts with the same successor, one framing y and one assigning y' = y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == \/ (x' = 1 /\ UNCHANGED y)
     \/ (x' = 1 /\ y' = y)
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
