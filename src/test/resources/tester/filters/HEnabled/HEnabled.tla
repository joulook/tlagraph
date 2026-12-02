---- MODULE HEnabled ----
\* Actions that test ENABLED of sub-actions holding existentials over S: one beside a write, one beside UNCHANGED, one
\* primed after an addition, one over the primed set. Tests that existentials inside ENABLED are read whole.
EXTENDS Naturals
VARIABLES S, p, q, r, u, w
Snd(e) == e \notin S /\ S' = S \cup {e}
B == w' = 1 /\ \E m \in S : m.t = "b"
B2 == UNCHANGED w /\ ~ \E m \in S : m.t = "a"
B3 == Snd([t |-> "c", n |-> 1]) /\ (\E m \in S : m.t = "b")'
B4 == S' = S /\ (\E m \in S' : m.t = "b")
Init == S = {} /\ p = 0 /\ q = 0 /\ r = 0 /\ u = 0 /\ w = 0
Send(e) == Snd(e) /\ UNCHANGED <<p, q, r, u, w>>
P == p = 0 /\ p' = (IF ENABLED B THEN 1 ELSE 2) /\ UNCHANGED <<S, q, r, u, w>>
Q == q = 0 /\ q' = (IF ENABLED B2 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, r, u, w>>
R == r = 0 /\ r' = (IF ENABLED B3 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, u, w>>
U == u = 0 /\ u' = (IF ENABLED B4 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, r, w>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ P \/ Q \/ R \/ U
====
