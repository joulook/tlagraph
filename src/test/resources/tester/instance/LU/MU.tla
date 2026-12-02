---- MODULE MU ----
\* Helper module instantiated by LU: declares u and v and defines two actions over them.
EXTENDS Naturals
VARIABLES u, v
Act == v = 0 /\ v' = 1 /\ UNCHANGED u
Act2 == v' = u /\ UNCHANGED u
====
