---- MODULE C4 ----
\* Instantiates MS twice: once with S <- T and once with S replaced by an expression over T.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES S, T, f, g, y, d1, d2, d3, d4, d5
I == INSTANCE MS WITH S <- T, f <- g
J == INSTANCE MS WITH S <- {1, 2} \cap T, f <- g
Init == S = {1} /\ T = {1, 2} /\ f = <<0, 0>> /\ g = <<0, 0>> /\ y = 0 /\ d1 = 0 /\ d2 = 0 /\ d3 = 0 /\ d4 = 0 /\ d5 = 0
A == d1 = 0 /\ d1' = 1 /\ I!Wit /\ UNCHANGED <<S, f, d2, d3, d4, d5>>
B == d2 = 0 /\ d2' = 1 /\ I!Rem /\ UNCHANGED <<S, f, d1, d3, d4, d5>>
C == d3 = 0 /\ d3' = 1 /\ I!Up /\ UNCHANGED <<S, f, d1, d2, d4, d5>>
D == d4 = 0 /\ d4' = 1 /\ S' = S \ {1} /\ UNCHANGED <<T, f, g, y, d1, d2, d3, d5>>
E == d5 = 0 /\ d5' = 1 /\ UNCHANGED <<T, g>> /\ J!Wit /\ UNCHANGED <<S, f, d1, d2, d3, d4>>
Next == A \/ B \/ C \/ D \/ E
Inv == ~(y = 1 /\ g[1] = 0)
====
