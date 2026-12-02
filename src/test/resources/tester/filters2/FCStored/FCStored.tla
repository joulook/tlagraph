---- MODULE FCStored ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 stores a
\* filtered set constructor in p; P1 computes the cardinality of p. Tests that, with --filters, S is read through the
\* filter, so the actions of P are independent of the senders of other records, and P1 reads p only.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = {[t |-> "z", n |-> 0]} /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = {[t |-> "z", n |-> 0]} /\ p' = {m \in S : m.t = "b"} /\ UNCHANGED <<S, T, q, x, d>>
P1 == q = 0 /\ p # {[t |-> "z", n |-> 0]} /\ q' = Cardinality(p) + 1 /\ UNCHANGED <<S, T, p, x, d>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0 \/ P1
====
