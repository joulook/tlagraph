---- MODULE M ----
\* Helper module: declares x, y, w, f and S; its actions swap, frame, use EXCEPT, change S and use an existential.
\* Not used by ExprCross; present so that the modules of this family are the same in every directory.
EXTENDS Naturals
VARIABLES x, y, w, f, S
Sw == x' = y /\ y' = x /\ UNCHANGED <<w, f, S>>
Fr == x' = x /\ y < 2 /\ y' = y + 1 /\ UNCHANGED <<w, f, S>>
Ex == f' = [f EXCEPT ![1] = w] /\ UNCHANGED <<x, y, w, S>>
At == f' = [f EXCEPT ![2] = @ + x] /\ UNCHANGED <<x, y, w, S>>
Un == S' = S \cup {x} /\ UNCHANGED <<x, y, w, f>>
Di == S' = S \ {y} /\ UNCHANGED <<x, y, w, f>>
Wi == \E e \in S : y' = e /\ UNCHANGED <<x, w, f, S>>
Uc == UNCHANGED <<x, f>> /\ y' = f[2] /\ UNCHANGED <<w, S>>
Ip == x \in S /\ x \in 1..3 /\ f[x] = 0 /\ f' = [f EXCEPT ![x] = 1] /\ UNCHANGED <<x, y, w, S>>
Cy == x' = y /\ y' = w /\ w' = x /\ UNCHANGED <<f, S>>
====
