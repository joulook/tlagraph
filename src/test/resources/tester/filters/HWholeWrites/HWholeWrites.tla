---- MODULE HWholeWrites ----
\* The set is given by a whole assignment, then grows by a union with another set variable and loses two records of
\* which one is never in it; Q also tests for a record that is never sent. Tests that elements that are written whole,
\* added from another variable, removed or only tested have known values for the filters of P and Q.
EXTENDS Naturals
VARIABLES S, T, p, q, k
Init == S = {} /\ T = {[t |-> "b", n |-> 3]} /\ p = 0 /\ q = 0 /\ k = 0
W1 == k = 0 /\ k' = 1 /\ S' = {[t |-> "b", n |-> 1], [t |-> "a", n |-> 1]} /\ UNCHANGED <<T, p, q>>
W2 == k = 1 /\ k' = 2 /\ S' = S \cup T /\ UNCHANGED <<T, p, q>>
W3 == k = 2 /\ k' = 3 /\ S' = S \ {[t |-> "a", n |-> 1], [t |-> "a", n |-> 9]} /\ UNCHANGED <<T, p, q>>
W4 == k < 3 /\ T' = {[t |-> "a", n |-> 2]} /\ UNCHANGED <<S, p, q, k>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "a" THEN 1 ELSE 2) /\ UNCHANGED <<S, T, q, k>>
Q == q = 0 /\ [t |-> "b", n |-> 7] \notin S /\ q' = (IF \E m \in S : m.t = "b" /\ m.n = 3 THEN 1 ELSE 2)
     /\ UNCHANGED <<S, T, p, k>>
Next == W1 \/ W2 \/ W3 \/ W4 \/ P \/ Q
====
