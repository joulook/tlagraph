---- MODULE SetForms ----
\* One set built in several ways. Fill1 and Fill2 give S the same two records, the first as an enumeration and
\* the second as a set of records; More1 and More2 add the same record, as a union with an enumeration and
\* with a set of records. TLC holds these equal values in different forms and evaluates a set constructor over
\* them differently: at once on every element for an enumeration, and for the other forms only on the elements
\* that are asked for. Use asks whether one record is in a constructed set whose condition reads x for the
\* other record only. What Use reads must not depend on how S was built, since the states are equal.
EXTENDS Naturals
VARIABLES S, p, q, r, x, out

Init == S = {} /\ p = 0 /\ q = 0 /\ r = 0 /\ x = 0 /\ out = 0

Fill1 == q = 0 /\ q' = 1 /\ S' = {[t |-> "b", n |-> 0], [t |-> "b", n |-> 1]} /\ UNCHANGED <<p, r, x, out>>
Fill2 == q = 0 /\ q' = 1 /\ S' = [t : {"b"}, n : {0, 1}] /\ UNCHANGED <<p, r, x, out>>
More1 == r = 0 /\ r' = 1 /\ S' = S \cup {[t |-> "a", n |-> 0]} /\ UNCHANGED <<p, q, x, out>>
More2 == r = 0 /\ r' = 1 /\ S' = S \cup [t : {"a"}, n : {0}] /\ UNCHANGED <<p, q, x, out>>

Use == /\ p = 0
       /\ p' = 1
       /\ out' = (IF [t |-> "b", n |-> 0] \in {m \in S : m.t = "b" /\ (m.n = 0 \/ x = 0)} THEN 1 ELSE 2)
       /\ UNCHANGED <<S, q, r, x>>

Change == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, q, r, out>>

Next == Fill1 \/ Fill2 \/ More1 \/ More2 \/ Use \/ Change
====
