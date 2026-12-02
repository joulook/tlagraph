---- MODULE FineInside ----
\* The variable is used again inside the index and inside the element: f[f[1]] reads two points, and
\* (CHOOSE y \in S : TRUE) \in S reads the whole set.
EXTENDS Naturals
VARIABLES f, S, a, b, c, d
Init == f = [i \in {1, 2, 3} |-> IF i = 1 THEN 2 ELSE 0] /\ S = {1} /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0
Twice == a = 0 /\ f[f[1]] = 0 /\ a' = 1 /\ UNCHANGED <<f, S, b, c, d>>
Set3 == b = 0 /\ b' = 1 /\ f' = [f EXCEPT ![3] = 9] /\ UNCHANGED <<S, a, c, d>>
Set2 == b = 1 /\ b' = 2 /\ f' = [f EXCEPT ![f[1]] = @ + 1] /\ UNCHANGED <<S, a, c, d>>
Some == c = 0 /\ ((CHOOSE y \in S : TRUE) \in S) /\ c' = 1 /\ UNCHANGED <<f, S, a, b, d>>
Add == d = 0 /\ d' = 1 /\ S' = S \cup {0} /\ UNCHANGED <<f, a, b, c>>
Next == Twice \/ Set3 \/ Set2 \/ Some \/ Add
====
