---- MODULE SetElemTest ----
\* Membership tests on a set variable, one of them on an element chosen from the set itself.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {} /\ x = 0
A == 1 \notin S /\ S' = S \cup {1} /\ UNCHANGED x
B == x = 0 /\ (CHOOSE e \in {1, 2, 3} : e \notin S) \notin S /\ x' = 1 /\ UNCHANGED S
C == x = 0 /\ x' = 2 /\ 2 \notin S /\ UNCHANGED S
D == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED x
Next == A \/ B \/ C \/ D
====
