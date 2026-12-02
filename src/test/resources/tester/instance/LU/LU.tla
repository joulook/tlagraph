---- MODULE LU ----
\* Instantiates MU, whose declarations u and v are not variables of this module (u <- a + b, v <- c).
\* Tests TLC's count and verdict, and that lock sets from the text name only variables of this module.
EXTENDS Naturals
VARIABLES a, b, c, d1, d2, d3
I == INSTANCE MU WITH u <- a + b, v <- c
Init == a = 0 /\ b = 0 /\ c = 0 /\ d1 = 0 /\ d2 = 0 /\ d3 = 0
A == d1 = 0 /\ d1' = 1 /\ UNCHANGED <<a, b>> /\ I!Act /\ UNCHANGED <<d2, d3>>
B == d2 = 0 /\ d2' = 1 /\ a' = 2 /\ UNCHANGED <<b, c, d1, d3>>
C == d3 = 0 /\ d3' = 1 /\ UNCHANGED <<a, b>> /\ I!Act2 /\ UNCHANGED <<d1, d2>>
Next == A \/ B \/ C
Inv == c # 2
====
