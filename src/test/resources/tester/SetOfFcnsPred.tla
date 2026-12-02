---- MODULE SetOfFcnsPred ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y

Init == x = {5} /\ y = 0
A == x' = ({f \in [{1} -> 0..2] : f[1] = y}) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
