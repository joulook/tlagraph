---- MODULE UnchangedWritten ----
\* An action assigns x and then asserts UNCHANGED x, which reads the current x.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
A == y < 2 /\ x' = 1 /\ UNCHANGED x /\ y' = y + 1
B == x = 0 /\ x' = 1 /\ UNCHANGED y
Next == A \/ B
====
