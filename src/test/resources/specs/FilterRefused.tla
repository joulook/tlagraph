---- MODULE FilterRefused ----
\* Existentials over a set variable whose condition is not a filter of the form m.f = constant, or that are not
\* evaluated on the current state: each must read the whole set. P1 compares with a variable, P2 with an
\* operator parameter, P3 is a disjunction, P4 stands inside ENABLED, P5 is primed. The senders add a message
\* of each type; every order of a sender and a guard must be explored.
EXTENDS Naturals
VARIABLES S, tag, p1, p2, p3, p4, p5

Init == S = {} /\ tag = "b" /\ p1 = 0 /\ p2 = 0 /\ p3 = 0 /\ p4 = 0 /\ p5 = 0

Has(k) == \E m \in S : m.t = k

Send(t) == /\ [t |-> t, n |-> 1] \notin S
           /\ S' = S \cup {[t |-> t, n |-> 1]}
           /\ UNCHANGED <<tag, p1, p2, p3, p4, p5>>

P1 == p1 = 0 /\ p1' = (IF \E m \in S : m.t = tag THEN 1 ELSE 2) /\ UNCHANGED <<S, tag, p2, p3, p4, p5>>
P2 == p2 = 0 /\ p2' = (IF Has("a") THEN 1 ELSE 2) /\ UNCHANGED <<S, tag, p1, p3, p4, p5>>
P3 == p3 = 0 /\ p3' = (IF \E m \in S : m.t = "b" \/ m.n = 9 THEN 1 ELSE 2) /\ UNCHANGED <<S, tag, p1, p2, p4, p5>>
P4 == p4 = 0 /\ p4' = (IF ENABLED (p5' = 7 /\ \E m \in S : m.t = "a") THEN 1 ELSE 2)
      /\ UNCHANGED <<S, tag, p1, p2, p3, p5>>
P5 == /\ p5 = 0
      /\ [t |-> "c", n |-> 1] \notin S
      /\ S' = S \cup {[t |-> "c", n |-> 1]}
      /\ p5' = (IF (\E m \in S : m.t = "c")' THEN 1 ELSE 2)
      /\ UNCHANGED <<tag, p1, p2, p3, p4>>

Next == Send("a") \/ Send("b") \/ P1 \/ P2 \/ P3 \/ P4 \/ P5
====
