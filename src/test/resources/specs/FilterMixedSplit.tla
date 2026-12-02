---- MODULE FilterMixedSplit ----
\* The protocol of FilterMixed with three sets in place of one: Sa1 for the messages of type "a" with number 1,
\* Sa2 for those of type "a" with number 2, and Sb for those of type "b". A reads Sb as a whole, B reads Sa1 as
\* a whole, C reads all three, and Drop removes its message from Sb. No filter is involved. The numbers of
\* graphs of this specification are what FilterMixed must give when its set is read through its filters.
EXTENDS Naturals, FiniteSets
VARIABLES Sa1, Sa2, Sb, a, b, c, d

Init == Sa1 = {} /\ Sa2 = {} /\ Sb = {} /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0

SendA1 == /\ [t |-> "a", n |-> 1] \notin Sa1
          /\ Sa1' = Sa1 \cup {[t |-> "a", n |-> 1]}
          /\ UNCHANGED <<Sa2, Sb, a, b, c, d>>

SendA2 == /\ [t |-> "a", n |-> 2] \notin Sa2
          /\ Sa2' = Sa2 \cup {[t |-> "a", n |-> 2]}
          /\ UNCHANGED <<Sa1, Sb, a, b, c, d>>

SendB1 == /\ [t |-> "b", n |-> 1] \notin Sb
          /\ Sb' = Sb \cup {[t |-> "b", n |-> 1]}
          /\ UNCHANGED <<Sa1, Sa2, a, b, c, d>>

A == a = 0 /\ a' = (IF Sb # {} THEN 1 ELSE 2) /\ UNCHANGED <<Sa1, Sa2, Sb, b, c, d>>
B == b = 0 /\ b' = (IF Sa1 # {} THEN 1 ELSE 2) /\ UNCHANGED <<Sa1, Sa2, Sb, a, c, d>>
C == c = 0 /\ c' = Cardinality(Sa1) + Cardinality(Sa2) + Cardinality(Sb) + 1 /\ UNCHANGED <<Sa1, Sa2, Sb, a, b, d>>
Drop == d = 0 /\ d' = 1 /\ Sb' = Sb \ {[t |-> "b", n |-> 9]} /\ UNCHANGED <<Sa1, Sa2, a, b, c>>

Next == SendA1 \/ SendA2 \/ SendB1 \/ A \/ B \/ C \/ Drop
====
