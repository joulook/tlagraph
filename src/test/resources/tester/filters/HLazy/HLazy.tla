---- MODULE HLazy ----
\* Variables assigned a function constructor, a set constructor and a function of IF expressions, each holding a
\* filtered existential that TLC evaluates lazily. Tests that the filtered reads made when these values are computed
\* belong to the step.
EXTENDS Naturals
VARIABLES S, p, q, r
Init == S = {} /\ p = <<>> /\ q = {0} /\ r = <<>>
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q, r>>
P == p = <<>> /\ p' = [i \in {1, 2} |-> \E m \in S : m.t = "b" /\ m.n = i] /\ UNCHANGED <<S, q, r>>
Q == q = {0} /\ q' = {i \in {1, 2} : \E m \in S : m.t = "b" /\ m.n = i} /\ UNCHANGED <<S, p, r>>
R == r = <<>> /\ r' = [i \in {1, 2} |-> IF \E m \in S : m.t = "a" THEN i ELSE 0] /\ UNCHANGED <<S, p, q>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ P \/ Q \/ R
====
