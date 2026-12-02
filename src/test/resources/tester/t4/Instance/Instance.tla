---- MODULE Instance ----
\* An instance of Inner with v <- y, used both for a value and for an action.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
I == INSTANCE Inner WITH v <- y
A == x' = I!Get /\ UNCHANGED y
B == I!Inc /\ UNCHANGED x
Next == A \/ B
====
