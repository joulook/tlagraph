---- MODULE LetTop ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Next == LET v == y IN \/ (x' = v /\ UNCHANGED y)
                       \/ (y < 2 /\ y' = y + 1 /\ UNCHANGED x)
====
