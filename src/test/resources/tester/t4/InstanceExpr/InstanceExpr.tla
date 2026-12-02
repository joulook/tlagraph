---- MODULE InstanceExpr ----
\* An instance of Inner with v replaced by the expression y + z.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, z
Init == x = 0 /\ y = 0 /\ z = 0
I == INSTANCE Inner WITH v <- y + z
A == x' = I!Get /\ UNCHANGED <<y, z>>
B == y < 1 /\ y' = y + 1 /\ UNCHANGED <<x, z>>
C == z < 1 /\ z' = z + 1 /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C
====
