---- MODULE Witness2 ----
\* Existentials over set variables in several positions: two in a row, one inside the other, one in each of
\* two disjuncts, one whose body does not use its witness, one under an operator used twice, and one whose
\* body uses a definition made outside it.
EXTENDS Naturals
VARIABLES S, T, x, y, z, w
Init == S = {1, 2} /\ T = {1} /\ x = 0 /\ y = 0 /\ z = 0 /\ w = 0
Grow == 3 \notin T /\ T' = T \cup {3} /\ UNCHANGED <<S, x, y, z, w>>
Drop == 2 \in S /\ w = 1 /\ S' = S \ {2} /\ UNCHANGED <<T, x, y, z, w>>
Both == x = 0 /\ (\E a \in S : \E b \in T : x' = a + b) /\ UNCHANGED <<S, T, y, z, w>>
Row == y = 0 /\ (\E a \in S : a > 1) /\ (\E b \in T : y' = b) /\ UNCHANGED <<S, T, x, z, w>>
Pick(U, d) == \E c \in T : z' = c + d
Either == z = 0 /\ (Pick(T, 10) \/ Pick(T, 20) \/ (\E a \in S : z' = a + 30)) /\ UNCHANGED <<S, T, x, y, w>>
Any == w = 0 /\ (LET k == x + 1 IN \E a \in S : w' = k) /\ UNCHANGED <<S, T, x, y, z>>
Next == Grow \/ Drop \/ Both \/ Row \/ Either \/ Any
====
