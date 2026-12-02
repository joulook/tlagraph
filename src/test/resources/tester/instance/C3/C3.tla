---- MODULE C3 ----
\* Instantiates MD with x <- y; MD defines an operator named y, like a variable of this module.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, d1, d2
I == INSTANCE MD WITH x <- y
Init == x = 0 /\ y = 0 /\ d1 = 0 /\ d2 = 0
A == d1 = 0 /\ d1' = 1 /\ I!Act(x) /\ UNCHANGED <<x, d2>>
B == d2 = 0 /\ d2' = 1 /\ x' = 7 /\ UNCHANGED <<y, d1>>
Next == A \/ B
Inv == y # 8
====
