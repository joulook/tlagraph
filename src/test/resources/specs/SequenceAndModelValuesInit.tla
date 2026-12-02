---- MODULE SequenceAndModelValuesInit ----
\* The known limitation of SequenceAndModelValues in an initial state: the variable S holds a function on {1}
\* and a function on a set that holds a model value. TLC keeps both with explicit domains: two states, and the
\* invariant holds. Here the first becomes the tuple <<0>> when the initial state is stored, the two elements
\* can no longer be ordered, and the run stops with an error before any step.
EXTENDS Naturals, FiniteSets
CONSTANT mv
VARIABLES S, p, out

Init == S = {[i \in {1} |-> 0], [i \in {mv} |-> 0]} /\ p = 0 /\ out = 0

Next == p = 0 /\ p' = 1 /\ out' = Cardinality(S) /\ UNCHANGED S

Inv == p = 0 \/ out = 2
====
