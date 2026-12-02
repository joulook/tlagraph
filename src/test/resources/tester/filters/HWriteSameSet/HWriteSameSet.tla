---- MODULE HWriteSameSet ----
\* Steps that read the set through a filter and add or remove an element of the same set in the same step, with the
\* existential in the value written and in the element added. Tests filtered reads together with finer writes of the
\* same set.
EXTENDS Naturals
VARIABLES S, p
Init == S = {} /\ p = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED p
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ S' = S \cup {[t |-> "c", n |-> p]}
P2 == p = 1 /\ S' = S \cup {[t |-> "d", n |-> (IF \E m \in S : m.t = "a" THEN 1 ELSE 2)]} /\ p' = 3
P3 == p = 2 /\ S' = S \ {CHOOSE m \in S \cup {[t |-> "z", n |-> 0]} : TRUE} /\ p' = 4
Next == Send([t |-> "b", n |-> 1]) \/ Send([t |-> "a", n |-> 1]) \/ P \/ P2 \/ P3
====
