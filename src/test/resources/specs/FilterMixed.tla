---- MODULE FilterMixed ----
\* Several kinds of reads of one set of messages in one small protocol, each action firing once: A reads the
\* set through the filter m.t = "b", B through the filter m.t = "a" /\ m.n = 1, C reads the whole set, and Drop
\* removes a message of type "b" that is never sent. Three senders add one message each; two of the messages
\* differ in their number only, so that the second test of B's filter matters. FilterMixedSplit is the same
\* protocol with one set for each class of messages that a filter tells apart.
EXTENDS Naturals, FiniteSets
VARIABLES S, a, b, c, d

Init == S = {} /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<a, b, c, d>>

A == a = 0 /\ a' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, b, c, d>>
B == b = 0 /\ b' = (IF \E m \in S : m.t = "a" /\ m.n = 1 THEN 1 ELSE 2) /\ UNCHANGED <<S, a, c, d>>
C == c = 0 /\ c' = Cardinality(S) + 1 /\ UNCHANGED <<S, a, b, d>>
Drop == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 9]} /\ UNCHANGED <<a, b, c>>

Next == Send("a", 1) \/ Send("a", 2) \/ Send("b", 1) \/ A \/ B \/ C \/ Drop
====
