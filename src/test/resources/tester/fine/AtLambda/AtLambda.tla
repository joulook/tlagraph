---- MODULE AtLambda ----
EXTENDS Naturals
VARIABLES f, x
Ap(Op(_), v) == Op(v)
Init == f = <<0, 0>> /\ x = 0
A == x = 0 /\ x' = 1 /\ f' = [f EXCEPT ![1] = Ap(LAMBDA v : v + @, 1)]
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED x
Next == A \/ B
====
