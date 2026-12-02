---- MODULE RefProp ----
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
Live == <>(x = 1)
====
