---- MODULE Dead ----
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
====
