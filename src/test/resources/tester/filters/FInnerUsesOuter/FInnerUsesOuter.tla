---- MODULE FInnerUsesOuter ----
\* Senders add records of types "a" and "b" to the set S; P records in p the value of an existential whose body holds
\* a second existential that tests the outer bound identifier. Tests that, with --filters, S is read through the
\* filter of the outer existential, and as a whole set by the inner one where it is evaluated. The definitions P does
\* not use are shared by every specification of this family.
EXTENDS Naturals, FiniteSets
CONSTANT C
VARIABLES S, p, d, tag, tagn, q2
Tc == {[t |-> "b"], [t |-> "a"]}
Has(k) == \E m \in S : m.t = k
Ex(k) == \E m \in S : m.t = "b" /\ m.n = k
Ex2(Q) == \E m \in Q : m.t = "b"
Ap(F(_), v) == F(v)
Init == S = {} /\ p = 0 /\ d = 0 /\ tag = "a" /\ tagn = 1 /\ q2 = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, d, tag, tagn, q2>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<p, tag, tagn, q2>>
Flip == tag = "a" /\ tag' = "b" /\ tagn' = 2 /\ UNCHANGED <<S, p, d, q2>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" /\ (\E k \in S : m.t = "b" /\ k.n = 2) THEN 1 ELSE 2) /\ UNCHANGED <<S, d, tag, tagn, q2>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2]) \/ Del \/ Flip \/ P
====
