---- MODULE AtLambda ----
\* A writes f[1] from @ used inside a LAMBDA.
\* Tests that the old value of the point is read when @ is hidden in a LAMBDA.
EXTENDS Naturals
VARIABLES f, x
Ap(Op(_), v) == Op(v)
Init == f = <<0, 0>> /\ x = 0
A == x = 0 /\ x' = 1 /\ f' = [f EXCEPT ![1] = Ap(LAMBDA v : v + @, 1)]
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED x
Next == A \/ B
====
