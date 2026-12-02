---- MODULE Inv ----
\* The invariant fails only at x = 1, y = 0: a state inside the one graph of P and Q.
VARIABLES x, y
Init == x = 0 /\ y = 0
P == x = 0 /\ x' = 1 /\ UNCHANGED y
Q == y = 0 /\ y' = 1 /\ UNCHANGED x
Next == P \/ Q
Ok == ~(x = 1 /\ y = 0)
====
