---- MODULE CaseGuard ----
\* An action written as CASE whose arms read y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == CASE y = 0 -> x' = 1 /\ UNCHANGED y
       [] y = 1 -> x' = 2 /\ UNCHANGED y
       [] OTHER -> FALSE
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
