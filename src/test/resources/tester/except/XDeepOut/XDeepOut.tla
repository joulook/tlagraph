---- MODULE XDeepOut ----
\* f starts as a function on strings of sequences; X increments x once. A applies an EXCEPT to f, with a string
\* argument outside its domain, assigned to f' inside ENABLED. Tests that EXCEPT gives TLC's state count with
\* variables as cells, finer cells, witnesses and filters, that the optional checks pass and that equal states have
\* equal steps.
EXTENDS Naturals, Sequences, TLC
VARIABLES f, x, k
Init == f = [z \in {"a"} |-> [y \in 1..2 |-> y]] /\ x = 0 /\ k = 0
X == x < 1 /\ x' = x + 1 /\ UNCHANGED <<f, k>>
A == k = 0 /\ k' = 1 /\ f' = (IF ENABLED (f' = [f EXCEPT !["z"] = x] /\ x' = x) THEN <<8>> ELSE <<7>>) /\ UNCHANGED x
Next == X \/ A
====
