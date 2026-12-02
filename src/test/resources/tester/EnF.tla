---- MODULE EnF ----
\* C asks ENABLED of an action that leaves q unchanged; D writes q.
\* Tests that UNCHANGED inside ENABLED is treated as a read of q: C and D are dependent (two complete graphs).
EXTENDS Naturals
VARIABLES w, q, z
Init == w = 0 /\ q = 0 /\ z = 0
B == z' = 1 /\ UNCHANGED q /\ UNCHANGED w
C == w = 0 /\ ENABLED B /\ w' = 1 /\ UNCHANGED <<q, z>>
D == q = 0 /\ q' = 1 /\ UNCHANGED <<w, z>>
Next == C \/ D
====
