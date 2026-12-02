---- MODULE MU ----
EXTENDS Naturals
VARIABLES u, v
Act == v = 0 /\ v' = 1 /\ UNCHANGED u
Act2 == v' = u /\ UNCHANGED u
====
