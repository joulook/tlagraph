---- MODULE LazyInv ----
EXTENDS Naturals
VARIABLES x, y
Init == x = [i \in {1} |-> 0] /\ y = 0
A == x' = [i \in {1} |-> y] /\ UNCHANGED y
B == y = 0 /\ y' = 1 /\ UNCHANGED x
Next == A \/ B
Inv == x[1] = 0
====
