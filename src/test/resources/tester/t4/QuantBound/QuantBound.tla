---- MODULE QuantBound ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, T
Init == S = {1} /\ T = {}
A == \E i \in S : i \notin T /\ T' = T \cup {i} /\ UNCHANGED S
B == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED T
Next == A \/ B
====
