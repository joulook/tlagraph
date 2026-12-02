---- MODULE S5 ----
\* P increments x and Q copies x into y: Q reads the cell P writes.
EXTENDS Naturals
VARIABLES p, q, x, y
Init == p = 0 /\ q = 0 /\ x = 0 /\ y = 0
P == p = 0 /\ p' = 1 /\ x' = x + 1 /\ UNCHANGED <<q, y>>
Q == q = 0 /\ q' = 1 /\ y' = x /\ UNCHANGED <<p, x>>
Next == P \/ Q
====
