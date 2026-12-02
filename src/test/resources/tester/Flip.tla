---- MODULE Flip ----
\* Two actions write 0..1 and {0, 1}, which are equal values.
\* Tests that equal values with different representations are one state: both steps are stutters.
EXTENDS Naturals
VARIABLE x
Init == x = 0..1
A == x' = 0..1
B == x' = {0, 1}
Next == A \/ B
====
