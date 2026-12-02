---- MODULE FilterTypeSplit ----
\* The protocol of FilterType with one set of messages for each type. The guard of Close reads the set of
\* type "b" as a whole and does not mention the set of type "a". Its steps, at every reachable state, are what
\* the steps of FilterType must be when its set is read through the filter m.t = "b".
EXTENDS Naturals
VARIABLES Sa, Sb, closed

Init == Sa = {} /\ Sb = {} /\ closed = 0

SendA(n) == /\ [t |-> "a", n |-> n] \notin Sa
            /\ Sa' = Sa \cup {[t |-> "a", n |-> n]}
            /\ UNCHANGED <<Sb, closed>>

SendB(n) == /\ [t |-> "b", n |-> n] \notin Sb
            /\ Sb' = Sb \cup {[t |-> "b", n |-> n]}
            /\ UNCHANGED <<Sa, closed>>

Close == /\ closed = 0
         /\ ~ \E m \in Sb : m.n > 1
         /\ closed' = 1
         /\ UNCHANGED <<Sa, Sb>>

Next == SendA(1) \/ SendB(1) \/ SendB(2) \/ Close
====
