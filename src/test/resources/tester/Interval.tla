---- MODULE Interval ----
EXTENDS Naturals
VARIABLE x
Init == x = 0..1
Next == x' = {0, 1}
====
