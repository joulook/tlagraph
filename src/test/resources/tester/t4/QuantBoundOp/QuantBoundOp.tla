---- MODULE QuantBoundOp ----
\* The same as QuantBound, with the body of the existential in an operator.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, T
Init == S = {1} /\ T = {}
Add(i) == i \notin T /\ T' = T \cup {i} /\ UNCHANGED S
B == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED T
Next == (\E i \in S : Add(i)) \/ B
====
