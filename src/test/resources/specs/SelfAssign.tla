---- MODULE SelfAssign ----
\* x' = x is a frame, like UNCHANGED x: A neither reads nor writes x and is independent of B.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
A == y = 0 /\ y' = 1 /\ x' = x
B == x = 0 /\ x' = 1 /\ UNCHANGED y
Next == A \/ B
====
