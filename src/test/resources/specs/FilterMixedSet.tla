---- MODULE FilterMixedSet ----
\* The protocol of FilterMixed with the conditions of A and B written as set constructors: A asks whether the
\* set of the messages of type "b" is empty, B whether the set of the messages of type "a" with number 1 is. The
\* second constructor has a filter on two fields. The numbers of graphs are those of FilterMixed and of
\* FilterMixedSplit.
EXTENDS Naturals, FiniteSets
VARIABLES S, a, b, c, d

Init == S = {} /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<a, b, c, d>>

A == a = 0 /\ a' = (IF {m \in S : m.t = "b"} # {} THEN 1 ELSE 2) /\ UNCHANGED <<S, b, c, d>>
B == b = 0 /\ b' = (IF {m \in S : m.t = "a" /\ m.n = 1} # {} THEN 1 ELSE 2) /\ UNCHANGED <<S, a, c, d>>
C == c = 0 /\ c' = Cardinality(S) + 1 /\ UNCHANGED <<S, a, b, d>>
Drop == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 9]} /\ UNCHANGED <<a, b, c>>

Next == Send("a", 1) \/ Send("a", 2) \/ Send("b", 1) \/ A \/ B \/ C \/ Drop
====
