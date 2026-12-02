---- MODULE TwoUses ----
\* An operator argument used twice in an action.
\* Tests that the action reads only the variables of the argument, so one complete graph is found.
EXTENDS Naturals
VARIABLES x, y, q
Two(a) == a + a
Init == x = 0 /\ y = 1 /\ q = 0
A == x = 0 /\ x' = Two(y) + 1 /\ UNCHANGED <<y, q>>
Q == q = 0 /\ q' = 1 /\ UNCHANGED <<x, y>>
Next == A \/ Q
====
