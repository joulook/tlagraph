---- MODULE Fork ----
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x = 0 /\ y = 0 /\ x' = 1 /\ y' = 1
B == x = 0 /\ x' = 2 /\ UNCHANGED y
C == y = 0 /\ y' = 2 /\ UNCHANGED x
Next == A \/ B \/ C
====
