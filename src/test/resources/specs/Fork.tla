---- MODULE Fork ----
\* Three actions on two cells. A needs both cells unchanged and writes both; B and C each need and write
\* one cell and are independent of each other.
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x = 0 /\ y = 0 /\ x' = 1 /\ y' = 1
B == x = 0 /\ x' = 2 /\ UNCHANGED y
C == y = 0 /\ y' = 2 /\ UNCHANGED x
Next == A \/ B \/ C
====
