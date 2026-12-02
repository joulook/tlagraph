---- MODULE SetSelf ----
\* A set extended by elements computed from itself, emptied by S \ S and extended twice.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, x
Init == S = {1} /\ x = 0
A == 2 \notin S /\ x = 0 /\ S' = S \cup {e + 1 : e \in S} /\ UNCHANGED x
B == 5 \notin S /\ S' = S \cup {5} /\ UNCHANGED x
C == x = 0 /\ 1 \in S /\ x' = 1 /\ S' = S \ S
D == x = 0 /\ 3 \notin S /\ S' = (S \cup {3}) \cup {4} /\ x' = 2
Next == A \/ B \/ C \/ D
====
