---- MODULE PermsSort ----
\* A sequence built from the cardinality of a set variable.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = <<>> /\ y = {}
A == Cardinality(y) < 2 /\ \E v \in {1,2} : v \notin y /\ y' = y \cup {v} /\ UNCHANGED x
B == x' = [i \in 1..Cardinality(y) |-> i] /\ UNCHANGED y
Next == A \/ B
====
