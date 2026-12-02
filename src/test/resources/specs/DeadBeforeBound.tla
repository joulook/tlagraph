---- MODULE DeadBeforeBound ----
\* A deadlock is found on the first branch; the second branch exceeds the bound 1.
VARIABLE x
Init == x = 0
A == x = 0 /\ x' = 3
B == x = 0 /\ x' = 1
C == x = 1 /\ x' = 2
Next == A \/ B \/ C
====
