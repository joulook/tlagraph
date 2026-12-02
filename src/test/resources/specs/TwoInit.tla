---- MODULE TwoInit ----
\* Two initial states. From the one with x = 5 the action P is never enabled.
VARIABLES x, y
Init == x \in {0, 5} /\ y = 0
P == x = 0 /\ x' = 1 /\ UNCHANGED y
Q == y = 0 /\ y' = 1 /\ UNCHANGED x
Next == P \/ Q
====
