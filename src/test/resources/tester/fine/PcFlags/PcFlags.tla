---- MODULE PcFlags ----
\* Processes raise a Boolean flag each and check the flags of the others.
\* Tests finer cells on Boolean points of a function over processes.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANT N
VARIABLES pc, flag
Init == pc = [p \in 1..N |-> 0] /\ flag = [p \in 1..N |-> FALSE]
Raise(p) == pc[p] = 0 /\ flag' = [flag EXCEPT ![p] = TRUE] /\ pc' = [pc EXCEPT ![p] = 1]
Check(p) == pc[p] = 1 /\ pc' = [pc EXCEPT ![p] = IF \A q \in 1..N \ {p} : ~flag[q] THEN 2 ELSE 3] /\ UNCHANGED flag
Next == \E p \in 1..N : Raise(p) \/ Check(p)
====
