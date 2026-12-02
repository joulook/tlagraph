---- MODULE FilterTypeSet ----
\* The protocol of FilterType with the guard of Close written as a set constructor: the set of the messages of
\* type "b" with a number greater than 1 is empty. The constructor reads the set through the filter m.t = "b",
\* so the steps are those of FilterType and of FilterTypeSplit.
EXTENDS Naturals
VARIABLES S, closed

Init == S = {} /\ closed = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED closed

Close == /\ closed = 0
         /\ {m \in S : m.t = "b" /\ m.n > 1} = {}
         /\ closed' = 1
         /\ UNCHANGED S

Next == Send("a", 1) \/ Send("b", 1) \/ Send("b", 2) \/ Close

====
