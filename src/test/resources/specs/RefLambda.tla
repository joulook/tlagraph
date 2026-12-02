---- MODULE RefLambda ----
\* A refused operator inside a LAMBDA passed as an argument.
EXTENDS Naturals, TLC
VARIABLES x, f, g
Ap(Op(_), s) == Op(s)
Init == x = 0 /\ f = 0 /\ g = 0
A == f = 0 /\ f' = 1 /\ x' = Ap(LAMBDA s : RandomElement(s), 1..100) /\ UNCHANGED g
B == g = 0 /\ g' = 1 /\ UNCHANGED <<x, f>>
Next == A \/ B
====
