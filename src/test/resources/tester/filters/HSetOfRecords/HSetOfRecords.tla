---- MODULE HSetOfRecords ----
\* The set is assigned a set of records written [t : {"b"}, n : {1, 2}], or built by single additions; the body of P
\* reads x or y depending on the element it reaches first. Tests filtered reads whose body reads depend on the order
\* in which TLC visits the elements, with the set written in two ways.
EXTENDS Naturals
VARIABLES S, p, x, y, k
Init == S = {} /\ p = 0 /\ x = 0 /\ y = 0 /\ k = 0
Whole == k = 0 /\ k' = 1 /\ S' = [t : {"b"}, n : {1, 2}] /\ UNCHANGED <<p, x, y>>
Add(e) == k # 1 /\ e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, x, y, k>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, y, k>>
Y == y = 0 /\ y' = 1 /\ UNCHANGED <<S, p, x, k>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" /\ (IF m.n = 1 THEN x = 1 ELSE y = 1) THEN 1 ELSE 2)
     /\ UNCHANGED <<S, x, y, k>>
Next == Whole \/ Add([t |-> "b", n |-> 1]) \/ Add([t |-> "b", n |-> 2]) \/ X \/ Y \/ P
====
