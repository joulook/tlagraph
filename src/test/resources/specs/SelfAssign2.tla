---- MODULE SelfAssign2 ----
\* x' = x after x' has a value is a comparison; x' = x before is a frame that a later x' = 1 must agree with.
EXTENDS Naturals
VARIABLES x, y, z
Init == x = 0 /\ y = 0 /\ z = 0
A == y = 0 /\ y' = 1 /\ x' = x /\ UNCHANGED z
B == x = 0 /\ x' = 1 /\ UNCHANGED <<y, z>>
C == z = 0 /\ z' = 1 /\ x' = 1 /\ x' = x /\ UNCHANGED y
D == z = 1 /\ z' = 2 /\ x' = x /\ x' = 1 /\ UNCHANGED y
E == y = 1 /\ x' = x /\ y' = x' + 2 /\ UNCHANGED z
Next == A \/ B \/ C \/ D \/ E
====
