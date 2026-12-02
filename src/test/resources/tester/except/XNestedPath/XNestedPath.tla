---- MODULE XNestedPath ----
\* f starts as a function of functions built with :>; X increments x once. A applies an EXCEPT to f, with the path
\* ![1][2], assigned to f'. Tests that EXCEPT gives TLC's state count with variables as cells, finer cells, witnesses
\* and filters, that the optional checks pass and that equal states have equal steps.
EXTENDS Naturals, Sequences, TLC
VARIABLES f, x, k
Init == f = 1 :> (2 :> 3) /\ x = 0 /\ k = 0
X == x < 1 /\ x' = x + 1 /\ UNCHANGED <<f, k>>
A == k = 0 /\ k' = 1 /\ f' = [f EXCEPT ![1][2] = x] /\ UNCHANGED x
Next == X \/ A
====
