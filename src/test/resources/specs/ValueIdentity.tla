---- MODULE ValueIdentity ----
\* Equal values written in different ways: a tuple and a function, a record and a function, sets.
EXTENDS Naturals, TLC
VARIABLES a, b, c, done
Init == a = <<7, 8>> /\ b = [k |-> 1] /\ c = {1, 2, 3} /\ done = 0
P == done = 0 /\ done' = 1 /\ a' = [i \in {1, 2} |-> i + 6] /\ b' = ("k" :> 1) /\ c' = {x \in 0..5 : x > 0 /\ x < 4}
Next == P
====
