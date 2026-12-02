---- MODULE RefConstraint ----
\* The configuration declares a state constraint. Constraints are not supported: the specification is
\* refused.
EXTENDS Naturals
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
C == x < 5
====
