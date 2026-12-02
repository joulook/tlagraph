---- MODULE XRecordOut ----
\* f starts as a record; X increments x once. A applies an EXCEPT to f, with a string argument outside its fields,
\* compared with f in a guard. Tests that EXCEPT gives TLC's state count with variables as cells, finer cells,
\* witnesses and filters, that the optional checks pass and that equal states have equal steps.
EXTENDS Naturals, Sequences, TLC
VARIABLES f, x, k
Init == f = [a |-> <<1, 2>>, b |-> 2] /\ x = 0 /\ k = 0
X == x < 1 /\ x' = x + 1 /\ UNCHANGED <<f, k>>
A == k = 0 /\ k' = 1 /\ [f EXCEPT !["z"] = x] # f /\ f' = <<9>> /\ UNCHANGED x
Next == X \/ A
====
