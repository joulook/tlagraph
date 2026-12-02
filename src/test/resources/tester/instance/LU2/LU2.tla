---- MODULE LU2 ----
\* Instantiates MU2 with a <- b: the declaration a is also the name of a variable of this module.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES a, b, c, d1, d2
I == INSTANCE MU2 WITH a <- b, c <- c
Init == a = 0 /\ b = 0 /\ c = 0 /\ d1 = 0 /\ d2 = 0
A == d1 = 0 /\ d1' = 1 /\ I!Act /\ UNCHANGED <<a, d2>>
B == d2 = 0 /\ d2' = 1 /\ b' = 2 /\ UNCHANGED <<a, c, d1>>
Next == A \/ B
Inv == c # 3
====
