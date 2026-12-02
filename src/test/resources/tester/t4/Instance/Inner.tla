---- MODULE Inner ----
EXTENDS Naturals
VARIABLE v
Get == v + 10
Inc == v < 2 /\ v' = v + 1
====
