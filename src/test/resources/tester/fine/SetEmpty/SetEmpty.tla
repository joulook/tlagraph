---- MODULE SetEmpty ----
\* A set that starts empty, compared with {} and extended from both sides of \cup.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {} /\ x = 0
A == 1 \notin S /\ S' = S \cup {1} /\ UNCHANGED x
B == x = 0 /\ S = {} /\ x' = 1 /\ UNCHANGED S
C == 2 \notin S /\ S' = {2} \cup S /\ UNCHANGED x
Next == A \/ B \/ C
====
