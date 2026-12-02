---- MODULE QuantBound ----
\* An existential whose bound is a set variable that another action changes.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, T
Init == S = {1} /\ T = {}
A == \E i \in S : i \notin T /\ T' = T \cup {i} /\ UNCHANGED S
B == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED T
Next == A \/ B
====
