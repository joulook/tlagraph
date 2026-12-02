---- MODULE Seqs ----
\* A sequence of fixed length read by index, by Head and by Len.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES s, x
Init == s = <<0, 0, 0>> /\ x = 0
A == s[1] = 0 /\ s' = [s EXCEPT ![2] = 1] /\ UNCHANGED x
B == x = 0 /\ Head(s) = 0 /\ x' = 1 /\ UNCHANGED s
C == s[3] = 0 /\ s' = [s EXCEPT ![3] = Len(s)] /\ UNCHANGED x
D == x = 0 /\ s[2] = 0 /\ x' = 2 /\ UNCHANGED s
Next == A \/ B \/ C \/ D
====
