---- MODULE FirstBranch ----
\* One action instance with two successors; the first is produced before y is read.
\* Tests that each successor's read map is the set of variables read up to the point it was produced.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
A == /\ \/ x' = 1
        \/ (y = 0 /\ x' = 2)
     /\ UNCHANGED y
Next == A
====
