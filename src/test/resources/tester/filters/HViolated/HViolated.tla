---- MODULE HViolated ----
\* Records of types "a" and "b" are sent into S; P records in p whether S has a record of type "b", and Q whether it
\* has one of type "a" with number 2. The invariant fails in a state where P ran before the record of type "b" was
\* sent and all three records are in S. Tests that the invariant verdict is TLC's with filters.
EXTENDS Naturals
VARIABLES S, p, q
Init == S = {} /\ p = 0 /\ q = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, q>>
Q == q = 0 /\ q' = (IF \E m \in S : m.t = "a" /\ m.n = 2 THEN 1 ELSE 2) /\ UNCHANGED <<S, p>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "a", n |-> 2]) \/ Send([t |-> "b", n |-> 1]) \/ P \/ Q
Inv == ~(p = 2 /\ [t |-> "a", n |-> 1] \in S /\ [t |-> "a", n |-> 2] \in S /\ [t |-> "b", n |-> 1] \in S)
====
