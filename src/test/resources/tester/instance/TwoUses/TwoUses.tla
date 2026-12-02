---- MODULE TwoUses ----
EXTENDS Naturals
VARIABLES x, y, q
Two(a) == a + a
Init == x = 0 /\ y = 1 /\ q = 0
A == x = 0 /\ x' = Two(y) + 1 /\ UNCHANGED <<y, q>>
Q == q = 0 /\ q' = 1 /\ UNCHANGED <<x, y>>
Next == A \/ Q
====
