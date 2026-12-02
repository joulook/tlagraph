---- MODULE Npe ----
EXTENDS Naturals
CONSTANT G
MyG == 2
VARIABLE x
Init == x = 0
Next == x < G /\ x' = x + 1
====
