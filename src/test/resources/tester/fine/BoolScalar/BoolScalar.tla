---- MODULE BoolScalar ----
\* A scalar variable changes from FALSE to TRUE.
\* Tests that the Boolean FALSE is an ordinary value and not taken for an absent cell.
VARIABLES b, c
Init == b = FALSE /\ c = FALSE
A == b = FALSE /\ b' = TRUE /\ UNCHANGED c
Next == A
====
