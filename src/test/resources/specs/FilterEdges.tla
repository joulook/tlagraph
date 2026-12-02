---- MODULE FilterEdges ----
\* Existentials whose condition starts with a filter by the type "b", in positions that touch its edges.
\* G1: the plain guard. G2: the body uses the set again, so the whole set is read as well. G3: the existential
\* is the value of a LET used twice. G4: a second existential over the same set inside the first. G5: the set
\* is used again after the existential. The other actions change the set: Send adds a message of type "a" or
\* "b"; Odd adds a message whose type is a model value, on which the filter is neither true nor an error for
\* the tool; Drop removes a message of type "b" that may be absent; Miss tests the absence of a message of type
\* "b" that is never sent.
EXTENDS Naturals, FiniteSets
CONSTANT mv
VARIABLES S, g1, g2, g3, g4, g5, d, q

Init == S = {} /\ g1 = 0 /\ g2 = 0 /\ g3 = 0 /\ g4 = 0 /\ g5 = 0 /\ d = 0 /\ q = 0

Send(t) == /\ [t |-> t, n |-> 1] \notin S
           /\ S' = S \cup {[t |-> t, n |-> 1]}
           /\ UNCHANGED <<g1, g2, g3, g4, g5, d, q>>

Odd == /\ [t |-> mv, n |-> 1] \notin S
       /\ S' = S \cup {[t |-> mv, n |-> 1]}
       /\ UNCHANGED <<g1, g2, g3, g4, g5, d, q>>

Drop == d = 0 /\ d' = 1 /\ S' = S \ {[t |-> "b", n |-> 1]} /\ UNCHANGED <<g1, g2, g3, g4, g5, q>>

Miss == q = 0 /\ [t |-> "b", n |-> 5] \notin S /\ q' = 1 /\ UNCHANGED <<S, g1, g2, g3, g4, g5, d>>

G1 == g1 = 0 /\ g1' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, g2, g3, g4, g5, d, q>>
G2 == g2 = 0 /\ g2' = (IF \E m \in S : m.t = "b" /\ Cardinality(S) > 1 THEN 1 ELSE 2)
      /\ UNCHANGED <<S, g1, g3, g4, g5, d, q>>
G3 == g3 = 0 /\ (LET any == \E m \in S : m.t = "b" IN g3' = (IF any /\ any THEN 1 ELSE 2))
      /\ UNCHANGED <<S, g1, g2, g4, g5, d, q>>
G4 == g4 = 0 /\ g4' = (IF \E m \in S : m.t = "b" /\ \E k \in S : k.t = "a" /\ k.n = m.n THEN 1 ELSE 2)
      /\ UNCHANGED <<S, g1, g2, g3, g5, d, q>>
G5 == g5 = 0 /\ g5' = (IF (\E m \in S : m.t = "b") /\ S # {} THEN 1 ELSE 2)
      /\ UNCHANGED <<S, g1, g2, g3, g4, d, q>>

Next == Send("a") \/ Send("b") \/ Odd \/ Drop \/ Miss \/ G1 \/ G2 \/ G3 \/ G4 \/ G5
====
