---- MODULE RefOverride ----
\* A refused operator substituted by the configuration.
EXTENDS TLC
CONSTANT Pick(_)
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = Pick({1, 2})
Next == P
====
