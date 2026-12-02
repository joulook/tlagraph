---- MODULE PrintAssert ----
\* An action with PrintT and Assert over a variable it does not write.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x < 2 /\ PrintT(<<"A", y>>) /\ Assert(y < 5, "y") /\ x' = x + 1 /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
