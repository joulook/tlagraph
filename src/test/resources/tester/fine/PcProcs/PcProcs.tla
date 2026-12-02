---- MODULE PcProcs ----
\* Three processes with a program counter each take a lock, increment a counter and release.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANT N
VARIABLES pc, lock, c
Init == pc = [p \in 1..N |-> "a"] /\ lock = 0 /\ c = 0
Acq(p) == pc[p] = "a" /\ lock = 0 /\ lock' = p /\ pc' = [pc EXCEPT ![p] = "b"] /\ UNCHANGED c
Inc(p) == pc[p] = "b" /\ c' = c + 1 /\ pc' = [pc EXCEPT ![p] = "c"] /\ UNCHANGED lock
Rel(p) == pc[p] = "c" /\ lock' = 0 /\ pc' = [pc EXCEPT ![p] = "d"] /\ UNCHANGED c
Next == \E p \in 1..N : Acq(p) \/ Inc(p) \/ Rel(p)
====
