---- MODULE HigherOrder ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Ap(Op(_), v) == Op(v)
Add(v) == v + y
A == x' = Ap(Add, 1) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
