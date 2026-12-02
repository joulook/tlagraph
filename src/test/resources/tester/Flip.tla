---- MODULE Flip ----
EXTENDS Naturals
VARIABLE x
Init == x = 0..1
A == x' = 0..1
B == x' = {0, 1}
Next == A \/ B
====
