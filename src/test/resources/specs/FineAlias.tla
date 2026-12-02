---- MODULE FineAlias ----
\* The function is used through a LET, whose value TLC keeps: after one point is read through it, the whole
\* function is compared through it. The comparison must be a read of the whole function.
EXTENDS Naturals
VARIABLES f, a, b
Init == f = [i \in {1, 2} |-> 0] /\ a = 0 /\ b = 0
Look == a = 0 /\ (LET g == f IN g[1] = 0 /\ g = [i \in {1, 2} |-> 0]) /\ a' = 1 /\ UNCHANGED <<f, b>>
Set2 == b = 0 /\ b' = 1 /\ f' = [f EXCEPT ![2] = 1] /\ UNCHANGED a
Next == Look \/ Set2
====
