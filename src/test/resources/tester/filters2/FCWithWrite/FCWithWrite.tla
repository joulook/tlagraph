---- MODULE FCWithWrite ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 counts a
\* constructor filtered on type and number and adds a record of type "c" to S in the same step. Tests that, with
\* --filters, S is read through the filter while the step also writes one of its elements.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = 0 /\ p' = Cardinality({m \in S : m.n = 2 /\ m.t = "b"}) + 1 /\ S' = S \cup {[t |-> "c", n |-> 1]} /\ UNCHANGED <<T, q, x, d>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0
====
