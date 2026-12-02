---- MODULE LazySet ----
EXTENDS Naturals
\* A set made by a predicate over a state variable, and a function applied without being enumerated.
VARIABLES s, y, b, c, z
Init == s = {} /\ y = 0 /\ b = 0 /\ c = 0 /\ z = 0
A == y = 0 /\ y' = 1 /\ UNCHANGED <<s, b, c, z>>
B == b = 0 /\ b' = 1 /\ s' = {i \in {0, 1, 2} : i > y} /\ UNCHANGED <<y, c, z>>
C == c = 0 /\ c' = 1 /\ z' = [n \in {1, 2, 3} |-> n + y][2] /\ UNCHANGED <<y, b, s>>
Next == A \/ B \/ C
====
