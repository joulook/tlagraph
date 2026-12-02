---- MODULE SeqGrow ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES s, x
Init == s = <<0, 0>> /\ x = 0
A == Len(s) < 3 /\ s' = Append(s, 1) /\ UNCHANGED x
B == x = 0 /\ s[1] = 0 /\ x' = 1 /\ UNCHANGED s
C == s[2] = 0 /\ s' = [s EXCEPT ![2] = 1] /\ UNCHANGED x
Next == A \/ B \/ C
====
