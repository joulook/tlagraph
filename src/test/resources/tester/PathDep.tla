---- MODULE PathDep ----
\* A reads y inside a function constructor; C changes an unrelated variable z.
\* Tests that A's read map at a state does not depend on the path by which the state was reached.
EXTENDS Naturals
VARIABLES x, y, z
Init == x = 5 /\ y = 0 /\ z = 0
A == x = 5 /\ x' = [i \in {1} |-> y][1] /\ UNCHANGED <<y, z>>
C == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
Next == A \/ C
====
