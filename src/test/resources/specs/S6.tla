---- MODULE S6 ----
VARIABLES x, y, z
Init == x = 0 /\ y = 0 /\ z = 0
P == y = 0 /\ x = 0 /\ y' = 1 /\ UNCHANGED <<x, z>>
Q == z = 0 /\ x = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
Next == P \/ Q
====
