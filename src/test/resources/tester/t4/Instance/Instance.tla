---- MODULE Instance ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
I == INSTANCE Inner WITH v <- y
A == x' = I!Get /\ UNCHANGED y
B == I!Inc /\ UNCHANGED x
Next == A \/ B
====
