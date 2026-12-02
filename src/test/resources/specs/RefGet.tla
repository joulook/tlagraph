---- MODULE RefGet ----
\* Uses TLCGet, whose value is not a function of the state: the specification is refused.
EXTENDS TLC, Naturals
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = TLCGet("level")
Next == P
====
