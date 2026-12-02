---- MODULE HTwoInit ----
\* Three initial states for the set: empty, with a record of type "b", with a record of type "a"; elements are added
\* and removed; P tests for no record of type "b", Q for a record of type "a" and number 1. Tests filtered reads from
\* several initial states.
EXTENDS Naturals
VARIABLES S, p, q
Init == S \in {{}, {[t |-> "b", n |-> 1]}, {[t |-> "a", n |-> 1]}} /\ p = 0 /\ q = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q>>
Drop(e) == e \in S /\ S' = S \ {e} /\ UNCHANGED <<p, q>>
P == p = 0 /\ p' = (IF ~ \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, q>>
Q == q = 0 /\ q' = (IF \E m \in S : m.t = "a" /\ m.n = 1 THEN 1 ELSE 2) /\ UNCHANGED <<S, p>>
Next == Send([t |-> "b", n |-> 2]) \/ Drop([t |-> "b", n |-> 1]) \/ Drop([t |-> "a", n |-> 1]) \/ P \/ Q
====
