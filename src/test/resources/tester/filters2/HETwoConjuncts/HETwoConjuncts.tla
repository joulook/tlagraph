---- MODULE HETwoConjuncts ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 has two
\* existential conjuncts over S with different filters, which together admit every record sent. Tests that, with
\* --filters, S is read through both filters.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = 0 /\ q = 0 /\ (\E m \in S : m.t = "b" /\ p' = m.n) /\ (\E k \in S : k.t = "a" /\ q' = k.n) /\ UNCHANGED <<S, T, x, d>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0
====
