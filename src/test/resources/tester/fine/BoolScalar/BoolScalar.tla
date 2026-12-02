---- MODULE BoolScalar ----
VARIABLES b, c
Init == b = FALSE /\ c = FALSE
A == b = FALSE /\ b' = TRUE /\ UNCHANGED c
Next == A
====
