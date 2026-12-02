---- MODULE WDedupe ----
\* Two existentials over S in two disjuncts of one action can make the same write.
\* Tests that the token of each existential has one read map, so footprints hold and swaps are runs.
EXTENDS Naturals
VARIABLES S, y, g, h, d
Init == S = {1} /\ y = 0 /\ g = 0 /\ h = 0 /\ d = 0
W == d = 0 /\ d' = 1 /\ ((\E x \in S : g = 1 /\ y' = x) \/ (\E x \in S : h = 0 /\ y' = x)) /\ UNCHANGED <<S, g, h>>
G == g = 0 /\ g' = 1 /\ UNCHANGED <<S, y, h, d>>
H == h = 0 /\ h' = 1 /\ UNCHANGED <<S, y, g, d>>
Next == W \/ G \/ H
====
