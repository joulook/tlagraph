---- MODULE AtPlain ----
\* A writes f[1] from @ + 1.
\* Tests that an EXCEPT whose value uses @ reads the point it writes.
EXTENDS Naturals
VARIABLES f, x
Init == f = <<0, 0>> /\ x = 0
A == x = 0 /\ x' = 1 /\ f' = [f EXCEPT ![1] = @ + 1]
B == f[1] = 0 /\ f' = [f EXCEPT ![1] = 5] /\ UNCHANGED x
Next == A \/ B
====
