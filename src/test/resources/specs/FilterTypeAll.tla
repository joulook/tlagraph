---- MODULE FilterTypeAll ----
\* The protocol of FilterType with the guard of Close written as a universal quantifier: every message of type
\* "b" has a number of at most 1. The antecedent m.t = "b" is a filter, so the steps are those of FilterType and
\* of FilterTypeSplit.
EXTENDS Naturals
VARIABLES S, closed

Init == S = {} /\ closed = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED closed

Close == /\ closed = 0
         /\ \A m \in S : m.t = "b" => m.n <= 1
         /\ closed' = 1
         /\ UNCHANGED S

Next == Send("a", 1) \/ Send("b", 1) \/ Send("b", 2) \/ Close

====
