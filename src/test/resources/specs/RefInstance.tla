---- MODULE RefInstance ----
\* A named instance of TLC does not hide a refused operator.
T == INSTANCE TLC
VARIABLES x
Init == x = 0
P == x = 0 /\ x' = T!RandomElement({1, 2})
Next == P
====
