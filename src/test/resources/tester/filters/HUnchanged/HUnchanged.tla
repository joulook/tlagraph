---- MODULE HUnchanged ----
\* Actions that add an element while keeping UNCHANGED a definition with a filtered existential, and one that tests
\* the primed definition. Tests filtered existentials under UNCHANGED and under a prime.
EXTENDS Naturals
VARIABLES S, p, q, r
HasB == \E m \in S : m.t = "b"
Init == S = {} /\ p = 0 /\ q = 0 /\ r = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q, r>>
P == p = 0 /\ p' = 1 /\ [t |-> "c", n |-> 1] \notin S /\ S' = S \cup {[t |-> "c", n |-> 1]}
     /\ UNCHANGED HasB /\ UNCHANGED <<q, r>>
Q == q = 0 /\ q' = 1 /\ [t |-> "b", n |-> 2] \notin S /\ S' = S \cup {[t |-> "b", n |-> 2]}
     /\ UNCHANGED HasB /\ UNCHANGED <<p, r>>
R == r = 0 /\ S' = S \cup {[t |-> "b", n |-> 3]} /\ r' = (IF HasB' THEN 1 ELSE 2) /\ UNCHANGED <<p, q>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ P \/ Q \/ R
====
