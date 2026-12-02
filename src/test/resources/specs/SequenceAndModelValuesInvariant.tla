---- MODULE SequenceAndModelValuesInvariant ----
\* The known limitation of SequenceAndModelValues in an invariant: the comparison of the function f on {1}
\* with a function on a set that holds a model value is made by the invariant, not by an action. TLC answers
\* that they differ: two states, and the invariant holds. Here f is stored as the tuple <<0>> and the
\* evaluation of the invariant stops with an error; the run must end with that error and without a result.
EXTENDS Naturals
CONSTANT mv
VARIABLES f, p

Init == f = [i \in {1} |-> 0] /\ p = 0

Next == p = 0 /\ p' = 1 /\ UNCHANGED f

Inv == p = 0 \/ f # [i \in {mv} |-> 0]
====
