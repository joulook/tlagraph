---- MODULE WH48 ----
\* An existential whose body contains an IF with a second existential in one branch.
\* Tests, with witnesses, the state count against TLC, the footprints and the independence of swapped steps.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, y, z, f, a1, a2, r1, dw, dv

Init == S = {1} /\ T = {2} /\ y = 0 /\ z = 0 /\ f = [i \in 1..3 |-> 0] /\ a1 = 0 /\ a2 = 0 /\ r1 = 0 /\ dw = 0 /\ dv = 0
W0 == dw = 0 /\ dw' = 1 /\ \E x \in S : (IF x = 1 THEN \E u \in S : y' = u ELSE y' = 9) /\ UNCHANGED <<S, T, z, f, a1, a2, r1, dv>>
Add2 == a1 = 0 /\ a1' = 1 /\ S' = S \cup {2} /\ UNCHANGED <<T, y, z, f, a2, r1, dw, dv>>
Add3 == a2 = 0 /\ a2' = 1 /\ S' = S \cup {3} /\ UNCHANGED <<T, y, z, f, a1, r1, dw, dv>>
Rem1 == r1 = 0 /\ r1' = 1 /\ S' = S \ {1} /\ UNCHANGED <<T, y, z, f, a1, a2, dw, dv>>
Next == W0 \/ Add2 \/ Add3 \/ Rem1
====
