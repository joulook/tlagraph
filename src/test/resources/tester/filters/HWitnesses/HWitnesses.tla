---- MODULE HWitnesses ----
\* Actions whose existentials over S make successors (followed witness by witness with --witnesses) and whose bodies
\* hold existentials over the same set evaluated as predicates. Tests the witness rule and the filters together.
EXTENDS Naturals
VARIABLES S, y, z
Init == S = {} /\ y = 0 /\ z = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<y, z>>
A == y = 0 /\ \E x \in S : x.t = "a" /\ ~ (\E m \in S : m.t = "b" /\ m.n = x.n) /\ y' = x.n /\ UNCHANGED <<S, z>>
B == z = 0 /\ \E x \in S : x.t = "b" /\ z' = (IF \E m \in S : m.t = "a" /\ m.n # x.n THEN 1 ELSE 2) /\ UNCHANGED <<S, y>>
Next == Send([t |-> "a", n |-> 1]) \/ Send([t |-> "a", n |-> 2]) \/ Send([t |-> "b", n |-> 1])
        \/ Send([t |-> "c", n |-> 1]) \/ A \/ B
====
