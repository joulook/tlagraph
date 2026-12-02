---- MODULE HEmpty ----
\* The set stays empty; P adds 1 or 2 to p depending on a filtered existential, X counts on its own. Tests a filtered
\* read of a set that never has an element.
EXTENDS Naturals
VARIABLES S, p, x
Init == S = {} /\ p = 0 /\ x = 0
P == p < 2 /\ p' = p + (IF \E m \in S : m.t = "b" THEN 2 ELSE 1) /\ UNCHANGED <<S, x>>
X == x < 2 /\ x' = x + 1 /\ UNCHANGED <<S, p>>
Next == P \/ X
====
