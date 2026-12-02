---- MODULE LetTwice ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == LET v == y IN x' = v + v /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
