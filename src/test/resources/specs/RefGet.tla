---- MODULE RefGet ----
EXTENDS TLC, Naturals
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = TLCGet("level")
Next == P
====
