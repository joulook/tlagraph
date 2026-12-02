---- MODULE RecOpState ----
\* A recursive operator whose base case reads y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
RECURSIVE g(_)
g(n) == IF n = 0 THEN y ELSE g(n-1) + 1
A == x' = g(2) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
