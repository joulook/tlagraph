---- MODULE S1 ----
\* Two actions that disable each other: each needs x = 0 and changes x.
VARIABLE x
Init == x = 0
P == x = 0 /\ x' = 1
Q == x = 0 /\ x' = 2
Next == P \/ Q
====
