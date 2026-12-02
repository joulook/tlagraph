---- MODULE LamApp ----
\* A writes the application of a function constructor over y.
\* Tests that a read made inside a lazily evaluated function is recorded.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y

Init == x = 5 /\ y = 0
A == x' = ([i \in {1} |-> y][1]) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
