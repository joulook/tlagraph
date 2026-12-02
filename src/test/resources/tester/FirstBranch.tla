---- MODULE FirstBranch ----
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
A == /\ \/ x' = 1
        \/ (y = 0 /\ x' = 2)
     /\ UNCHANGED y
Next == A
====
