---- MODULE BadInit ----
\* The initial predicate gives no value to y.
VARIABLES x, y
Init == x = 0
Next == x' = x /\ y' = y
====
