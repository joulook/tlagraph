---- MODULE WEInstance ----
\* An existential conjunct inside an instantiated module whose set parameter is replaced by S, and one inside an
\* operator applied to S. Tests that both read the whole set.
EXTENDS Naturals
VARIABLES S, p, q
I == INSTANCE WEInstanceM WITH Q <- S, o <- p
Has(Q2) == \E m \in Q2 : m.t = "b" /\ q' = m.n
Init == S = {} /\ p = 0 /\ q = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q>>
Next == \/ Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2])
        \/ (I!Take /\ UNCHANGED <<S, q>>)
        \/ (q = 0 /\ Has(S) /\ UNCHANGED <<S, p>>)
====
