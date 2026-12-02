---- MODULE FinePoints ----
\* Points of a function: three counters that step on their own, an action that uses the old value of a point,
\* an action that looks at the whole function, and an assignment of the whole function.
EXTENDS Naturals
VARIABLES f, done, all
Init == f = [i \in {1, 2, 3} |-> 0] /\ done = 0 /\ all = 0
Step(i) == f[i] = 0 /\ f' = [f EXCEPT ![i] = 1] /\ UNCHANGED <<done, all>>
Twice == f[1] = 1 /\ f' = [f EXCEPT ![1] = @ + 1] /\ UNCHANGED <<done, all>>
Whole == all = 0 /\ (\A i \in DOMAIN f : f[i] > 0) /\ all' = 1 /\ UNCHANGED <<f, done>>
Reset == done = 0 /\ f[3] = 1 /\ done' = 1 /\ f' = [i \in {1, 2, 3} |-> IF i = 3 THEN 5 ELSE f[i]] /\ UNCHANGED all
Next == (\E i \in {1, 2, 3} : Step(i)) \/ Twice \/ Whole \/ Reset
====
