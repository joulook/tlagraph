---- MODULE LU2 ----
EXTENDS Naturals
VARIABLES a, b, c, d1, d2
I == INSTANCE MU2 WITH a <- b, c <- c
Init == a = 0 /\ b = 0 /\ c = 0 /\ d1 = 0 /\ d2 = 0
A == d1 = 0 /\ d1' = 1 /\ I!Act /\ UNCHANGED <<a, d2>>
B == d2 = 0 /\ d2' = 1 /\ b' = 2 /\ UNCHANGED <<a, c, d1>>
Next == A \/ B
Inv == c # 3
====
