---- MODULE Sets2 ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES S, T, x
Init == S = {1} /\ T = {} /\ x = 0
A == 2 \notin S /\ S' = S \cup {2} /\ UNCHANGED <<T, x>>
B == T = {} /\ T' = T \cup {3} /\ UNCHANGED <<S, x>>
C == x = 0 /\ S \subseteq {1, 2} /\ x' = 1 /\ UNCHANGED <<S, T>>
D == x = 0 /\ (\E e \in S : e = 2) /\ x' = 2 /\ UNCHANGED <<S, T>>
E == 3 \notin T /\ 1 \in S /\ T' = T \cup S /\ UNCHANGED <<S, x>>
Next == A \/ B \/ C \/ D \/ E
====
