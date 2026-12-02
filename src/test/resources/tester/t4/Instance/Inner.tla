---- MODULE Inner ----
\* Helper module instantiated by Instance: declares v, a value of v and an action that increments v.
EXTENDS Naturals
VARIABLE v
Get == v + 10
Inc == v < 2 /\ v' = v + 1
====
