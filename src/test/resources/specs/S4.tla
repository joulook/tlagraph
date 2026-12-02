---- MODULE S4 ----
\* Two writes of different values to x, each guarded by its own flag. The final value of x depends on the
\* order, so the two orders are different executions.
VARIABLES p, q, x
Init == p = 0 /\ q = 0 /\ x = 0
P == p = 0 /\ p' = 1 /\ x' = 1 /\ UNCHANGED q
Q == q = 0 /\ q' = 1 /\ x' = 2 /\ UNCHANGED p
Next == P \/ Q
====
