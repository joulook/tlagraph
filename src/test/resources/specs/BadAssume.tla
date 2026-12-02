---- MODULE BadAssume ----
\* An assumption that is false. The specification must be rejected before any exploration.
EXTENDS Naturals
VARIABLES x
ASSUME 1 + 1 = 3
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
====
