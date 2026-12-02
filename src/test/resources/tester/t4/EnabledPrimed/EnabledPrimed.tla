---- MODULE EnabledPrimed ----
\* A is guarded by ENABLED of an action with a prime and a guard on y.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == x = 0 /\ ENABLED (y' = y + 1 /\ y < 1) /\ x' = 1 /\ UNCHANGED y
C == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ C
====
