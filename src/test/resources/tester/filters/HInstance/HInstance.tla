---- MODULE HInstance ----
\* An existential with a filter in an instantiated module, with its set parameter replaced by S, by T and by S \cup T.
\* Tests that a set declared in another module and replaced by an expression is read whole.
EXTENDS Naturals
VARIABLES S, T, p, q, r
I == INSTANCE HInstanceM WITH Q <- S, o <- p
J == INSTANCE HInstanceM WITH Q <- T, o <- q
K == INSTANCE HInstanceM WITH Q <- S \cup T, o <- r
Init == S = {} /\ T = {} /\ p = 0 /\ q = 0 /\ r = 0
SendS(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<T, p, q, r>>
SendT(e) == e \notin T /\ T' = T \cup {e} /\ UNCHANGED <<S, p, q, r>>
Next == \/ SendS([t |-> "a", n |-> 1]) \/ SendS([t |-> "b", n |-> 1])
        \/ SendT([t |-> "b", n |-> 1])
        \/ (I!Act /\ UNCHANGED <<S, T, q, r>>) \/ (J!Act /\ UNCHANGED <<S, T, p, r>>)
        \/ (K!Act /\ UNCHANGED <<S, T, p, q>>)
====
