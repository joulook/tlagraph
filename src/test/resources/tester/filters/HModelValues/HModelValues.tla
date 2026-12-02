---- MODULE HModelValues ----
\* Records whose type or number field holds a model value, next to ordinary records; P and Q test for type "b", Q also
\* for a number equal to the model value. Tests that an element whose field holds a model value is in the family of a
\* filter, so that P and Q depend on its sender.
EXTENDS Naturals
CONSTANT mv
VARIABLES S, p, q
Init == S = {} /\ p = 0 /\ q = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, q>>
Q == q = 0 /\ q' = (IF \E m \in S : m.t = "b" /\ m.n = mv THEN 1 ELSE 2) /\ UNCHANGED <<S, p>>
Next == Send([t |-> mv, n |-> 1]) \/ Send([t |-> "b", n |-> mv]) \/ Send([t |-> "a", n |-> 1]) \/ P \/ Q
====
