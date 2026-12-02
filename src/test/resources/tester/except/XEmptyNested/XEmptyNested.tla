---- MODULE XEmptyNested ----
\* f starts as the empty function; X increments x once. A applies an EXCEPT to f, with the path ![1]["z"], compared
\* with f in a guard. Tests that EXCEPT gives TLC's state count with variables as cells, finer cells, witnesses and
\* filters, that the optional checks pass and that equal states have equal steps.
EXTENDS Naturals, Sequences, TLC
VARIABLES f, x, k
Init == f = [z \in {} |-> 0] /\ x = 0 /\ k = 0
X == x < 1 /\ x' = x + 1 /\ UNCHANGED <<f, k>>
A == k = 0 /\ k' = 1 /\ [f EXCEPT ![1]["z"] = x] # f /\ f' = <<9>> /\ UNCHANGED x
Next == X \/ A
====
