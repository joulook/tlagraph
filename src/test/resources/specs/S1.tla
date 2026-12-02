---- MODULE S1 ----
VARIABLE x
Init == x = 0
P == x = 0 /\ x' = 1
Q == x = 0 /\ x' = 2
Next == P \/ Q
====
