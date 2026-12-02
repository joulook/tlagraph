---- MODULE Inner ----
\* Helper module instantiated by I01: declares v and defines ENABLED expressions over it.
EXTENDS Naturals
VARIABLE v
E == ENABLED (UNCHANGED v /\ v' = 0)
E2 == ENABLED (v' = v /\ v' = 0)
E3 == ENABLED (UNCHANGED v /\ v'[2] = 0)
====
