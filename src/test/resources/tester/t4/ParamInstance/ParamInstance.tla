---- MODULE ParamInstance ----
\* A parameterized instance of Inner used with the argument y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
I(w) == INSTANCE Inner WITH v <- w
A == x' = I(y)!Get /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
