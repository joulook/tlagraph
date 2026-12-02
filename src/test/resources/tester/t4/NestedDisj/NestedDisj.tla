---- MODULE NestedDisj ----
\* A disjunction nested under a conjunction, with guards on different variables.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, z
Init == x = 0 /\ y = 0 /\ z = 0
A == /\ x = 0
     /\ \/ (y = 0 /\ x' = 1)
         \/ (z = 1 /\ x' = 1)
         \/ (x' = 2)
     /\ UNCHANGED <<y, z>>
B == y = 0 /\ y' = 1 /\ UNCHANGED <<x, z>>
C == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C
====
