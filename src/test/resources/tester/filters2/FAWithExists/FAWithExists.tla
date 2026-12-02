---- MODULE FAWithExists ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 records
\* an existential whose body holds a guarded universal quantifier; P1 has as a conjunct a guarded universal quantifier
\* whose body holds an existential. Tests that, with --filters, S is read through the filters of the outer constructs.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = 0 /\ p' = (IF \E m \in S : m.t = "a" /\ \A k \in S : k.t = "b" => k.n # m.n THEN 1 ELSE 2) /\ UNCHANGED <<S, T, q, x, d>>
P1 == q = 0 /\ (\A m \in S : m.t = "b" => \E k \in S : k.t = "a" /\ k.n = m.n) /\ q' = 1 /\ UNCHANGED <<S, T, p, x, d>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0 \/ P1
====
