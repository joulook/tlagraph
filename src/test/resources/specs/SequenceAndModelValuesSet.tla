---- MODULE SequenceAndModelValuesSet ----
\* The known limitation of SequenceAndModelValues on another path: the function f on {1} is not compared by
\* an operator but put into one set with a function on a set that holds a model value. TLC orders the two
\* elements by their explicit domains: two states, and the invariant holds. This tool stores f as the tuple
\* <<0>>, and ordering a tuple against such a function stops with an error, as it does in TLC itself when f is
\* written <<0>>.
EXTENDS Naturals, FiniteSets
CONSTANT mv
VARIABLES f, p, out

Init == f = [i \in {1} |-> 0] /\ p = 0 /\ out = {}

Next == p = 0 /\ p' = 1 /\ out' = {f, [i \in {mv} |-> 0]} /\ UNCHANGED f

Inv == p = 0 \/ Cardinality(out) = 2
====
