---- MODULE S13 ----
\* Mutual exclusion with a lock variable: each of two processes enters once (when the lock is free) and
\* leaves once.
VARIABLES pc1, pc2, l
Init == pc1 = 0 /\ pc2 = 0 /\ l = 0
E1 == pc1 = 0 /\ l = 0 /\ l' = 1 /\ pc1' = 1 /\ UNCHANGED pc2
X1 == pc1 = 1 /\ l' = 0 /\ pc1' = 2 /\ UNCHANGED pc2
E2 == pc2 = 0 /\ l = 0 /\ l' = 1 /\ pc2' = 1 /\ UNCHANGED pc1
X2 == pc2 = 1 /\ l' = 0 /\ pc2' = 2 /\ UNCHANGED pc1
Next == E1 \/ X1 \/ E2 \/ X2
====
