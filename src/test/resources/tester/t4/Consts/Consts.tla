---- MODULE Consts ----
\* Constants from the configuration: a number and two model values.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS N, P, Q
VARIABLES x, y, z
Init == x = P /\ y = 0 /\ z = 0
A == x = P /\ x' = Q /\ UNCHANGED <<y, z>>
B == y < N /\ y' = y + 1 /\ UNCHANGED <<x, z>>
C == x = Q /\ z = 0 /\ y > 0 /\ z' = y /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C
====
