---- MODULE Inner ----
EXTENDS Naturals
VARIABLE v
E == ENABLED (UNCHANGED v /\ v' = 0)
E2 == ENABLED (v' = v /\ v' = 0)
E3 == ENABLED (UNCHANGED v /\ v'[2] = 0)
====
