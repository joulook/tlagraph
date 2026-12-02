---- MODULE PairLate ----
\* One set of messages with a type t and a number n; R is the test of the type follows another conjunct, so it is
\* no filter and the existential reads the whole set. The same system with one set for every message and no
\* filter is PairLateSplit; with sets read through filters this specification has the execution graphs of that
\* one.
EXTENDS Naturals
VARIABLES S, r

Init == S = {} /\ r = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<r>>

R == r = 0 /\ \E m \in S : r' = m.n /\ m.t = "b" /\ UNCHANGED <<S>>

Next == Send("a", 1) \/ Send("a", 2) \/ Send("b", 1) \/ Send("b", 2) \/ R
====
