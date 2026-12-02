---- MODULE Counters ----
EXTENDS Naturals
VARIABLES x, y

Init == x = 0 /\ y = 0
IncX == x < 2 /\ x' = x + 1 /\ UNCHANGED y
IncY == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == IncX \/ IncY

Bounded == x + y <= 4
====
