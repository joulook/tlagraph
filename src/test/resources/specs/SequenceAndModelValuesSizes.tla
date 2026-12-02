---- MODULE SequenceAndModelValuesSizes ----
\* The control of SequenceAndModelValues: the function f is on {1, 2} and the function it is compared with on
\* a set of one model value. The two domains differ in size, the comparison is answered FALSE before any
\* element is looked at, whether f is held as a tuple or with an explicit domain: two states and the invariant
\* holds, in TLC and here.
EXTENDS Naturals
CONSTANT mv
VARIABLES f, p, out

Init == f = [i \in {1, 2} |-> 0] /\ p = 0 /\ out = 0

Next == p = 0 /\ p' = 1 /\ out' = (f = [i \in {mv} |-> 0]) /\ UNCHANGED f

Inv == p = 0 \/ out = FALSE
====
