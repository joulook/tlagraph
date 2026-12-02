---- MODULE Deep ----
\* One run of 20000 steps.
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == x < 20000 /\ x' = x + 1
====
