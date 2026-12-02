---- MODULE S9 ----
\* Q enables P: P can fire only after Q has set x.
VARIABLES x, y
Init == x = 0 /\ y = 0
P == x = 1 /\ y' = 1 /\ UNCHANGED x
Q == x' = 1 /\ UNCHANGED y
Next == P \/ Q
====
