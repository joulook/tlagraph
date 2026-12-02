---- MODULE SetOfFcnsPred ----
\* A writes a set of functions filtered by a predicate over y.
\* Tests that reads made inside a lazily evaluated set are recorded.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y

Init == x = {5} /\ y = 0
A == x' = ({f \in [{1} -> 0..2] : f[1] = y}) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
