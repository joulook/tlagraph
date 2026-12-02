---- MODULE SetElemTest ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {} /\ x = 0
A == 1 \notin S /\ S' = S \cup {1} /\ UNCHANGED x
B == x = 0 /\ (CHOOSE e \in {1, 2, 3} : e \notin S) \notin S /\ x' = 1 /\ UNCHANGED S
C == x = 0 /\ x' = 2 /\ 2 \notin S /\ UNCHANGED S
D == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED x
Next == A \/ B \/ C \/ D
====
