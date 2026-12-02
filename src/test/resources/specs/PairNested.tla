---- MODULE PairNested ----
\* One set of messages with a type t and a number n; R is two nested filtered existentials over the same set, the
\* inner one also comparing with the outer element. The same system with one set for every message and no filter
\* is PairNestedSplit; with sets read through filters this specification has the execution graphs of that one.
EXTENDS Naturals
VARIABLES S, r

Init == S = {} /\ r = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<r>>

R == r = 0 /\ \E m \in S : m.t = "a" /\ \E k \in S : k.t = "b" /\ k.n = m.n /\ r' = m.n /\ UNCHANGED <<S>>

Next == Send("a", 1) \/ Send("a", 2) \/ Send("b", 1) \/ Send("b", 2) \/ R
====
