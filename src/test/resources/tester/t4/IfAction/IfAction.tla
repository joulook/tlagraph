---- MODULE IfAction ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
A == IF y = 0 THEN x' = 1 /\ UNCHANGED y ELSE x' = 2 /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
