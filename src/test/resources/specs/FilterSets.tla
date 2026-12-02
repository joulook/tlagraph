---- MODULE FilterSets ----
\* Set constructors over a set variable with a filter by the type "b". K1: the constructor as a guard. K2: a
\* constructor in a LET that is used twice and filtered again, as a protocol does with the answers to a
\* request. K3: the constructed set is stored in a variable. K4: its cardinality. The other actions change the
\* set: Send adds a message of type "a" or "b", and Drop removes a message of type "b" that may be absent.
EXTENDS Naturals, FiniteSets
VARIABLES S, k1, k2, k3, k4, d

Init == S = {} /\ k1 = 0 /\ k2 = 0 /\ k3 = {} /\ k4 = 0 /\ d = 0

Send(t) == /\ [t |-> t, n |-> 1] \notin S
           /\ S' = S \cup {[t |-> t, n |-> 1]}
           /\ UNCHANGED <<k1, k2, k3, k4, d>>

Drop == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<k1, k2, k3, k4>>

K1 == k1 = 0 /\ k1' = (IF {m \in S : m.t = "b" /\ m.n > 0} = {} THEN 1 ELSE 2) /\ UNCHANGED <<S, k2, k3, k4, d>>
K2 == k2 = 0 /\ (LET B == {m \in S : m.t = "b"}
                     Big == {m \in B : m.n > 0}
                 IN  k2' = (IF B = {} THEN 1 ELSE IF Big = B THEN 2 ELSE 3))
      /\ UNCHANGED <<S, k1, k3, k4, d>>
K3 == k3 = {} /\ k3' = {m \in S : m.t = "b"} \cup {[t |-> "z", n |-> 0]} /\ UNCHANGED <<S, k1, k2, k4, d>>
K4 == k4 = 0 /\ k4' = Cardinality({m \in S : m.t = "b"}) + 1 /\ UNCHANGED <<S, k1, k2, k3, d>>

Next == Send("a") \/ Send("b") \/ Drop \/ K1 \/ K2 \/ K3 \/ K4
====
