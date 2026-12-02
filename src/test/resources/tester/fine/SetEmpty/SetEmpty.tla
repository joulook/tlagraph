---- MODULE SetEmpty ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {} /\ x = 0
A == 1 \notin S /\ S' = S \cup {1} /\ UNCHANGED x
B == x = 0 /\ S = {} /\ x' = 1 /\ UNCHANGED S
C == 2 \notin S /\ S' = {2} \cup S /\ UNCHANGED x
Next == A \/ B \/ C
====
