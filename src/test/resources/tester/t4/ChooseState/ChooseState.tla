---- MODULE ChooseState ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, S
Init == x = 0 /\ S = {3}
A == x' = (CHOOSE v \in S : TRUE) /\ UNCHANGED S
B == 1 \notin S /\ S' = {1} /\ UNCHANGED x
Next == A \/ B
====
