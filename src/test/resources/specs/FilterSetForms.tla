---- MODULE FilterSetForms ----
\* A set read through a filter by a set constructor, when the form of the set changes. S holds two records of
\* type "b". Use asks whether the first is in the set of the records of type "b" that satisfy a condition, and
\* the condition reads x for the second record only. Add adds a record of type "a", which the filter rejects, by
\* a union with a set of records; TLC holds the result of such a union in a form over which it would evaluate
\* the constructor for the record asked for only, without reading x. Add and Use are independent, so Use must
\* read x before and after Add alike, and Change, which writes x, depends on Use in both orders.
EXTENDS Naturals
VARIABLES S, p, q, x, out

Init == /\ S = {[t |-> "b", n |-> 0], [t |-> "b", n |-> 1]}
        /\ p = 0 /\ q = 0 /\ x = 0 /\ out = 0

Use == /\ p = 0
       /\ p' = 1
       /\ out' = (IF [t |-> "b", n |-> 0] \in {m \in S : m.t = "b" /\ (m.n = 0 \/ x = 0)} THEN 1 ELSE 2)
       /\ UNCHANGED <<S, q, x>>

Add == q = 0 /\ q' = 1 /\ S' = S \cup [t : {"a"}, n : {0}] /\ UNCHANGED <<p, x, out>>

Change == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, q, out>>

Next == Use \/ Add \/ Change
====
