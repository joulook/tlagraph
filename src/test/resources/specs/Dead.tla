---- MODULE Dead ----
\* One action that can fire once. The run ends in a state without successors, which is reported as a
\* deadlock when deadlock checking is on.
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
====
