---- MODULE FADisjunction ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 is a
\* disjunction whose middle disjunct has a guarded universal quantifier as a conjunct, so that some successors are
\* made before the bound is looked up and some after. Tests that, with --filters, S is read through the filter, so the
\* actions of P are independent of the senders of other records.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = 0 /\ (\/ (x = 0 /\ p' = 1 /\ UNCHANGED <<S, T, q, x, d>>) \/ ((\A m \in S : m.t = "b" => m.n = 1) /\ p' = 2 /\ UNCHANGED <<S, T, q, x, d>>) \/ (x = 1 /\ p' = 3 /\ UNCHANGED <<S, T, q, x, d>>))
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0
====
