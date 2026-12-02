---- MODULE WH31 ----
\* A LET outside the existential defines a function over the membership of S.
\* Tests, with witnesses, the state count against TLC, the footprints and the independence of swapped steps.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, y, z, f, a1, a2, r1, dw, dv

Init == S = {1} /\ T = {2} /\ y = 0 /\ z = 0 /\ f = [i \in 1..3 |-> 0] /\ a1 = 0 /\ a2 = 0 /\ r1 = 0 /\ dw = 0 /\ dv = 0
W0 == dw = 0 /\ dw' = 1 /\ LET g == [i \in 1..3 |-> i \in S] IN \E x \in S : y' = (IF g[2] THEN x ELSE 0) /\ UNCHANGED <<S, T, z, f, a1, a2, r1, dv>>
Add2 == a1 = 0 /\ a1' = 1 /\ S' = S \cup {2} /\ UNCHANGED <<T, y, z, f, a2, r1, dw, dv>>
Add3 == a2 = 0 /\ a2' = 1 /\ S' = S \cup {3} /\ UNCHANGED <<T, y, z, f, a1, r1, dw, dv>>
Rem1 == r1 = 0 /\ r1' = 1 /\ S' = S \ {1} /\ UNCHANGED <<T, y, z, f, a1, a2, dw, dv>>
Next == W0 \/ Add2 \/ Add3 \/ Rem1
====
