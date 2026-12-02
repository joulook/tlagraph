---- MODULE PcSet ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANT N
VARIABLES pc, waiting
Init == pc = [p \in 1..N |-> 0] /\ waiting = {}
Enter(p) == pc[p] = 0 /\ waiting' = waiting \cup {p} /\ pc' = [pc EXCEPT ![p] = 1]
Leave(p) == pc[p] = 1 /\ p = (CHOOSE q \in waiting : TRUE) /\ waiting' = waiting \ {p} /\ pc' = [pc EXCEPT ![p] = 2]
Look(p) == pc[p] = 1 /\ p \in waiting /\ Cardinality(waiting) = N /\ pc' = [pc EXCEPT ![p] = 3] /\ UNCHANGED waiting
Next == \E p \in 1..N : Enter(p) \/ Leave(p) \/ Look(p)
====
