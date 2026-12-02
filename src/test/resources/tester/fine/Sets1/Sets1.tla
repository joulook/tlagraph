---- MODULE Sets1 ----
\* A set read element by element, with a universal quantifier and with Cardinality.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {1} /\ x = 0
A == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED x
B == 3 \notin S /\ S' = S \cup {3} /\ UNCHANGED x
C == x = 0 /\ (\A e \in S : e < 3) /\ x' = 1 /\ UNCHANGED S
D == x = 0 /\ Cardinality(S) = 2 /\ x' = 2 /\ UNCHANGED S
E == 1 \in S /\ S' = S \ {1} /\ UNCHANGED x
Next == A \/ B \/ C \/ D \/ E
====
