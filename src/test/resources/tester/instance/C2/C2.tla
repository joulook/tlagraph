---- MODULE C2 ----
\* A definition replaced in the configuration (Def <- Other) is used with a LAMBDA argument.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, d1, d2
Def == x
Other == y
Ap(Op(_), v) == Op(v)
Init == x = 0 /\ y = 0 /\ d1 = 0 /\ d2 = 0
A == d1 = 0 /\ d1' = 1 /\ x' = Def + Ap(LAMBDA v : v + y, 0) + 1 /\ UNCHANGED <<y, d2>>
B == d2 = 0 /\ d2' = 1 /\ y' = 3 /\ UNCHANGED <<x, d1>>
Next == A \/ B
Inv == x # 4
====
