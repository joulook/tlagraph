---- MODULE BadAssume ----
EXTENDS Naturals
VARIABLES x
ASSUME 1 + 1 = 3
Init == x = 0
P == x = 0 /\ x' = 1
Next == P
====
