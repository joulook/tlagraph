---- MODULE PairTakeSplit ----
\* The system of PairTake with one set for every message (Sa1 holds the message of type "a" and number 1, and so
\* on), so that an action touches the sets of the messages it depends on and no filter is needed: R ranges over
\* the two sets of type "b" and removes from the one that holds the element.
EXTENDS Naturals
VARIABLES Sa1, Sa2, Sb1, Sb2, r

Init == Sa1 = {} /\ Sa2 = {} /\ Sb1 = {} /\ Sb2 = {} /\ r = 0

Senda1 == /\ [t |-> "a", n |-> 1] \notin Sa1
          /\ Sa1' = Sa1 \cup {[t |-> "a", n |-> 1]}
          /\ UNCHANGED <<Sa2, Sb1, Sb2, r>>

Senda2 == /\ [t |-> "a", n |-> 2] \notin Sa2
          /\ Sa2' = Sa2 \cup {[t |-> "a", n |-> 2]}
          /\ UNCHANGED <<Sa1, Sb1, Sb2, r>>

Sendb1 == /\ [t |-> "b", n |-> 1] \notin Sb1
          /\ Sb1' = Sb1 \cup {[t |-> "b", n |-> 1]}
          /\ UNCHANGED <<Sa1, Sa2, Sb2, r>>

Sendb2 == /\ [t |-> "b", n |-> 2] \notin Sb2
          /\ Sb2' = Sb2 \cup {[t |-> "b", n |-> 2]}
          /\ UNCHANGED <<Sa1, Sa2, Sb1, r>>

R == r = 0 /\ \E m \in Sb1 \cup Sb2 :
        /\ \/ m \in Sb1 /\ Sb1' = Sb1 \ {m} /\ UNCHANGED Sb2
           \/ m \in Sb2 /\ Sb2' = Sb2 \ {m} /\ UNCHANGED Sb1
        /\ UNCHANGED <<Sa1, Sa2>> /\ r' = m.n

Next == Senda1 \/ Senda2 \/ Sendb1 \/ Sendb2 \/ R
====
