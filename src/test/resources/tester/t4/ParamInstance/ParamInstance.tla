---- MODULE ParamInstance ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
I(w) == INSTANCE Inner WITH v <- w
A == x' = I(y)!Get /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
