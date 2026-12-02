---- MODULE Counters ----
\* Two counters that are incremented independently, each up to 2.
\* The two actions never touch the same variable, so every interleaving is the same execution:
\* the specification has 9 states, 6 maximal interleavings and one execution graph.
EXTENDS Naturals
VARIABLES x, y

Init == x = 0 /\ y = 0
IncX == x < 2 /\ x' = x + 1 /\ UNCHANGED y
IncY == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == IncX \/ IncY

Bounded == x + y <= 4
====
