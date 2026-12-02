---- MODULE EnabledGuard ----
\* A is guarded by ENABLED B, and B depends on y, which C changes.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, z
Init == x = 0 /\ y = 0 /\ z = 0
B == y = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
A == x = 0 /\ ENABLED B /\ x' = 1 /\ UNCHANGED <<y, z>>
C == y = 0 /\ y' = 1 /\ UNCHANGED <<x, z>>
Next == A \/ B \/ C
====
