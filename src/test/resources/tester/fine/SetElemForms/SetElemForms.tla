---- MODULE SetElemForms ----
\* A set of sets whose elements are written as an interval and as an enumeration.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {1..2} /\ x = 0
A == {1, 2} \in S /\ S' = S \ {{1, 2}} /\ UNCHANGED x
B == x = 0 /\ (1..2) \in S /\ x' = 1 /\ UNCHANGED S
C == {3} \notin S /\ S' = S \cup {{3}} /\ UNCHANGED x
Next == A \/ B \/ C
====
