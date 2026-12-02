---- MODULE S9 ----
VARIABLES x, y
Init == x = 0 /\ y = 0
P == x = 1 /\ y' = 1 /\ UNCHANGED x
Q == x' = 1 /\ UNCHANGED y
Next == P \/ Q
====
