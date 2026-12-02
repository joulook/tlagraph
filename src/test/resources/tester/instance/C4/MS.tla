---- MODULE MS ----
EXTENDS Naturals
VARIABLES S, f, y
Wit == \E e \in S : y' = e /\ UNCHANGED <<S, f>>
Cardinality3(Z) == IF Z = {} THEN 0 ELSE 1
Up == f' = [f EXCEPT ![1] = Cardinality3(S)] /\ UNCHANGED <<S, y>>
Rem == S' = S \ {1} /\ UNCHANGED <<f, y>>
====
