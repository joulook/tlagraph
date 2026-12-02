---- MODULE FineGrows ----
\* A function whose domain grows: it cannot have a cell for every point; it is taken whole.
EXTENDS Naturals, TLC
VARIABLES f, x
Init == f = (1 :> 0) /\ x = 0
Grow == 2 \notin DOMAIN f /\ f' = f @@ (2 :> 7) /\ UNCHANGED x
Use == x = 0 /\ f[1] = 0 /\ x' = 1 /\ UNCHANGED f
Next == Grow \/ Use
====
