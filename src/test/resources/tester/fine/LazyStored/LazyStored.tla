---- MODULE LazyStored ----
\* A stores in g a function constructor that reads points of f.
\* Tests the state count against TLC with finer cells, the footprints and the independence of swapped steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, g
Init == f = [i \in 1..2 |-> 0] /\ g = [i \in 1..2 |-> 9]
A == g[1] = 9 /\ g' = [i \in 1..2 |-> f[i]] /\ UNCHANGED f
B == f[2] = 0 /\ f' = [f EXCEPT ![2] = 5] /\ UNCHANGED g
Next == A \/ B
====
