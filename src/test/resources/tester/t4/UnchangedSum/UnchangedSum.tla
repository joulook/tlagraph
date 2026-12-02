---- MODULE UnchangedSum ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, z
Init == x = 0 /\ y = 1 /\ z = 0
A == y > z /\ y' = z /\ z' = y /\ UNCHANGED (y + z) /\ UNCHANGED x
B == x < 2 /\ x' = x + 1 /\ UNCHANGED <<y, z>>
C == z = 0 /\ y = 1 /\ z' = 2 /\ UNCHANGED <<x, y>>
Next == A \/ B \/ C
====
