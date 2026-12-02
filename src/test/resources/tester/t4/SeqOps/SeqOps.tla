---- MODULE SeqOps ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES s, y
Init == s = <<>> /\ y = 0
A == Len(s) < 2 /\ s' = s \o <<y>> /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED s
C == Len(s) = 2 /\ s' = <<Head(s), 9>> /\ UNCHANGED y
Next == A \/ B \/ C
====
