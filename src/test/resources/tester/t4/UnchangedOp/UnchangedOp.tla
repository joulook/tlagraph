---- MODULE UnchangedOp ----
\* UNCHANGED of an operator defined as a tuple of variables.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, z
vars == <<x, y>>
Init == x = 0 /\ y = 0 /\ z = 0
A == z < 2 /\ z' = z + 1 /\ UNCHANGED vars
B == x = z /\ x' = x + 1 /\ UNCHANGED <<y, z>>
C == y < 1 /\ y' = y + 1 /\ UNCHANGED <<x, z>>
Next == A \/ B \/ C
====
