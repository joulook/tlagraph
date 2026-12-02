---- MODULE FilterMixedAll ----
\* The protocol of FilterMixed with the conditions of A and B written as guarded universal quantifiers: A asks
\* whether no message of type "b" has a number of at least 0, B whether no message of type "a" with number 1
\* has. The antecedent of the second quantifier is a filter on two fields. The numbers of graphs are those of
\* FilterMixed and of FilterMixedSplit.
EXTENDS Naturals, FiniteSets
VARIABLES S, a, b, c, d

Init == S = {} /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<a, b, c, d>>

A == a = 0 /\ a' = (IF \A m \in S : m.t = "b" => m.n < 0 THEN 2 ELSE 1) /\ UNCHANGED <<S, b, c, d>>
B == b = 0 /\ b' = (IF \A m \in S : m.t = "a" /\ m.n = 1 => m.n < 0 THEN 2 ELSE 1) /\ UNCHANGED <<S, a, c, d>>
C == c = 0 /\ c' = Cardinality(S) + 1 /\ UNCHANGED <<S, a, b, d>>
Drop == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 9]} /\ UNCHANGED <<a, b, c>>

Next == Send("a", 1) \/ Send("a", 2) \/ Send("b", 1) \/ A \/ B \/ C \/ Drop
====
