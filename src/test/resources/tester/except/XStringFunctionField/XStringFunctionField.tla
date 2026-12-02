---- MODULE XStringFunctionField ----
\* f starts as a function on strings built with :> and @@; X increments x once. A applies an EXCEPT to f, with !.a =
\* @, assigned to f' inside ENABLED. Tests that EXCEPT gives TLC's state count with variables as cells, finer cells,
\* witnesses and filters, that the optional checks pass and that equal states have equal steps.
EXTENDS Naturals, Sequences, TLC
VARIABLES f, x, k
Init == f = "a" :> <<1, 2>> @@ "b" :> 2 /\ x = 0 /\ k = 0
X == x < 1 /\ x' = x + 1 /\ UNCHANGED <<f, k>>
A == k = 0 /\ k' = 1 /\ f' = (IF ENABLED (f' = [f EXCEPT !.a = @] /\ x' = x) THEN <<8>> ELSE <<7>>) /\ UNCHANGED x
Next == X \/ A
====
