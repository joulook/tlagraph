---- MODULE UnchangedAfterWrite ----
\* UNCHANGED x after x has been assigned in the same action.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x' = y /\ UNCHANGED x /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
C == x < 2 /\ x' = x + 1 /\ UNCHANGED y
Next == A \/ B \/ C
====
