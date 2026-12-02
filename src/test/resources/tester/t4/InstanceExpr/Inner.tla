---- MODULE Inner ----
\* Helper module instantiated by InstanceExpr: declares v, a value of v and an action on v.
EXTENDS Naturals
VARIABLE v
Get == v + 10
Inc == v < 2 /\ v' = v + 1
====
