---- MODULE Bags ----
\* A module of the user with the name of a standard module is scanned like any other.
EXTENDS TLC
VARIABLES x, p
Init == x = 0 /\ p = 0
Next == p = 0 /\ x' = RandomElement({1, 2}) /\ p' = 1
====
