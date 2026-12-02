---- MODULE LazyInv ----
\* A writes a function constructor over y; B changes y once.
\* Tests that the read of y inside the constructor is recorded, so that B;A and its invariant violation are found.
EXTENDS Naturals
VARIABLES x, y
Init == x = [i \in {1} |-> 0] /\ y = 0
A == x' = [i \in {1} |-> y] /\ UNCHANGED y
B == y = 0 /\ y' = 1 /\ UNCHANGED x
Next == A \/ B
Inv == x[1] = 0
====
