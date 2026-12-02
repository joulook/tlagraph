---- MODULE SequenceAndModelValues ----
\* A known limitation. The function f on {1} is compared with a function on a set that holds a model value.
\* TLC holds f with an explicit domain, compares the two domains element by element, finds 1 different from the
\* model value, and answers FALSE: two states, and the invariant holds. This tool stores f as the tuple <<0>>
\* it equals; in this example the comparison of a tuple rejects the domain with the model value and stops with
\* an error, as it does in TLC itself when f is written <<0>>. Tuples are kept because TLC binds a tuple of
\* identifiers to a tuple only. The specifications SequenceAndModelValuesSet, SequenceAndModelValuesInit and
\* SequenceAndModelValuesInvariant reach the same error on other paths; SequenceAndModelValuesSizes is the
\* control in which the comparison is answered.
EXTENDS Naturals
CONSTANT mv
VARIABLES f, p, out

Init == f = [i \in {1} |-> 0] /\ p = 0 /\ out = 0

Next == p = 0 /\ p' = 1 /\ out' = (f = [i \in {mv} |-> 0]) /\ UNCHANGED f

Inv == p = 0 \/ out = FALSE
====
