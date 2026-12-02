---- MODULE MR ----
\* Helper module: declares x, y, f, S and w and defines actions that read w without assigning it.
\* Instantiated by ExprCross.
EXTENDS Naturals
VARIABLES x, y, f, S, w
Rd == f' = [f EXCEPT ![3] = w] /\ UNCHANGED <<x, y, S>>
Rs == \E e \in S : x' = e + w /\ UNCHANGED <<y, f, S>>
Rx == x' = x /\ y' = w /\ UNCHANGED <<f, S>>
====
