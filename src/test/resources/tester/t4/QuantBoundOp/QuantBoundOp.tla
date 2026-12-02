---- MODULE QuantBoundOp ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, T
Init == S = {1} /\ T = {}
Add(i) == i \notin T /\ T' = T \cup {i} /\ UNCHANGED S
B == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED T
Next == (\E i \in S : Add(i)) \/ B
====
