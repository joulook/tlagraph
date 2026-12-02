---- MODULE PathDep ----
EXTENDS Naturals
VARIABLES x, y, z
Init == x = 5 /\ y = 0 /\ z = 0
A == x = 5 /\ x' = [i \in {1} |-> y][1] /\ UNCHANGED <<y, z>>
C == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
Next == A \/ C
====
