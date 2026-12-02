---- MODULE HLazyNested ----
\* Lazily evaluated values with filtered existentials nested inside a record, a set and a tuple, and inside a LET.
\* Tests that the filtered reads made when these values are computed belong to the step.
EXTENDS Naturals
VARIABLES S, p, q, r, k
Init == S = {} /\ p = [a |-> <<>>] /\ q = {} /\ r = <<>> /\ k = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q, r, k>>
P == p = [a |-> <<>>] /\ p' = [a |-> [i \in {1, 2} |-> \E m \in S : m.t = "b" /\ m.n = i]] /\ UNCHANGED <<S, q, r, k>>
Q == q = {} /\ q' = {[i \in {1} |-> \E m \in S : m.t = "b"]} /\ UNCHANGED <<S, p, r, k>>
R == r = <<>> /\ r' = <<[i \in {1, 2} |-> IF \E m \in S : m.t = "a" THEN i ELSE 0]>> /\ UNCHANGED <<S, p, q, k>>
K == k = 0 /\ k' = (LET F == [i \in {1, 2} |-> \E m \in S : m.t = "b" /\ m.n = i] IN IF F[2] THEN 1 ELSE 2)
     /\ UNCHANGED <<S, p, q, r>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ P \/ Q \/ R \/ K
====
