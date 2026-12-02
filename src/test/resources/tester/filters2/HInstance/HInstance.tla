---- MODULE HInstance ----
\* A guarded universal quantifier as a conjunct and in an expression and a filtered set constructor, in an
\* instantiated module whose set parameter is replaced by S. Tests that a declared set replaced in an instantiation is
\* read whole.
EXTENDS Naturals
VARIABLES S, p, q
I == INSTANCE HInstanceM WITH Q <- S, o <- p
Init == S = {} /\ p = 0 /\ q = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q>>
Next == \/ Send([t |-> "a", n |-> 1]) \/ Send([t |-> "b", n |-> 1]) \/ Send([t |-> "b", n |-> 2])
        \/ (I!All /\ UNCHANGED <<S, q>>)
        \/ (q = 0 /\ q' = (IF I!AllExpr THEN 1 ELSE 2) /\ UNCHANGED <<S, p>>)
        \/ (q = 0 /\ q' = I!Count /\ UNCHANGED <<S, p>>)
====
