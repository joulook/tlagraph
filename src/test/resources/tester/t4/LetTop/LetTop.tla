---- MODULE LetTop ----
\* A LET at the top of the next-state relation, above its disjunction.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Next == LET v == y IN \/ (x' = v /\ UNCHANGED y)
                       \/ (y < 2 /\ y' = y + 1 /\ UNCHANGED x)
====
