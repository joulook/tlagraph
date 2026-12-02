---- MODULE RefProp ----
\* The configuration declares a temporal property. Only invariants are checked: the specification is
\* refused.
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
Live == <>(x = 1)
====
