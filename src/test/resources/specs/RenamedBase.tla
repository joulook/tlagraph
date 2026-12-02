---- MODULE RenamedBase ----
\* Helper module for RenamedInstance: actions over two sets and two functions that use single points and
\* elements, EXCEPT, unions and an existential.
EXTENDS Naturals
VARIABLES a, b, f, g, k
Mv(e) == k < 3 /\ a' = b \cup {e} /\ UNCHANGED <<b, f, g>> /\ k' = k + 1
Cp == k < 3 /\ f' = g /\ UNCHANGED <<a, b, g>> /\ k' = k + 1
Ex == k < 3 /\ f' = [g EXCEPT ![1] = 2] /\ UNCHANGED <<a, b, g>> /\ k' = k + 1
Pt == k < 3 /\ g[2] = 0 /\ 1 \in b /\ f' = [f EXCEPT ![2] = 1] /\ UNCHANGED <<a, b, g>> /\ k' = k + 1
Wt == k < 3 /\ \E e \in b : e > 1 /\ a' = a \cup {e + 1} /\ UNCHANGED <<b, f, g>> /\ k' = k + 1
====
