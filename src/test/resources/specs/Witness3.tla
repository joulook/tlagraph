---- MODULE Witness3 ----
\* The action is an operator applied to an expression over the variables, and has an existential over a set
\* variable: every one of the evaluations that follow a witness must read what the argument reads.
EXTENDS Naturals
VARIABLES S, x, y
Init == S = {1, 2} /\ x = 0 /\ y = 0
Act(p) == y = 0 /\ (\E m \in S : y' = p + m) /\ UNCHANGED <<S, x>>
Inc == x = 0 /\ x' = 5 /\ UNCHANGED <<S, y>>
Less == 2 \in S /\ S' = S \ {2} /\ UNCHANGED <<x, y>>
Next == Act(x + 1) \/ Inc \/ Less
====
