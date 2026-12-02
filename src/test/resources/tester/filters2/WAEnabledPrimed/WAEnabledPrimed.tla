---- MODULE WAEnabledPrimed ----
\* Records of types "a" and "b" are sent to S and T, removed from S, and X sets x (shared by this family). P0 records
\* whether an action with a guarded universal quantifier is enabled; P1 adds a record and records the primed
\* quantifier. Tests that, with --filters, S is read as a whole set.
EXTENDS Naturals, FiniteSets
VARIABLES S, T, p, q, x, d
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ x = 0 /\ d = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, x, d>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, x, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<T, p, q, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, T, p, q, d>>
P0 == p = 0 /\ p' = (IF ENABLED (q' = 1 /\ \A m \in S : m.t = "b" => m.n = 1) THEN 1 ELSE 2) /\ UNCHANGED <<S, T, q, x, d>>
P1 == q = 0 /\ S' = S \cup {[t |-> "c", n |-> 1]} /\ q' = (IF (\A m \in S : m.t = "b" => m.n = 1)' THEN 1 ELSE 2) /\ UNCHANGED <<T, p, x, d>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ SendT([t |-> "a", n |-> 1]) \/ Del \/ X \/ P0 \/ P1
====
