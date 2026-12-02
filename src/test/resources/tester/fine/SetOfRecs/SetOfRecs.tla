---- MODULE SetOfRecs ----
\* A set of records with membership tests, removal and SUBSET of the whole set.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {[a |-> 1]} /\ x = 0
A == [a |-> 2] \notin S /\ S' = S \cup {[a |-> 2]} /\ UNCHANGED x
B == x = 0 /\ [a |-> 1] \in S /\ x' = 1 /\ UNCHANGED S
C == [a |-> 1] \in S /\ S' = S \ {[a |-> 1]} /\ UNCHANGED x
D == x = 0 /\ SUBSET S # {} /\ Cardinality(SUBSET S) = 4 /\ x' = 2 /\ UNCHANGED S
Next == A \/ B \/ C \/ D
====
