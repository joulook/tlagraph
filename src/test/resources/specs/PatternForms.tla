---- MODULE PatternForms ----
\* A pair of bound identifiers matched against a function on {1, 2} that the specification does not write as a
\* tuple. TLC matches such a pattern against tuples only and stops with an error at the action Use. This tool
\* stores a function on 1..n as the tuple it equals, so the pattern matches and the run goes on: three states.
\* With ExceptKinds, this is a kind of specification on which TLC stops and this tool does not.
EXTENDS Naturals
VARIABLES S, p, out

Init == S = {} /\ p = 0 /\ out = 0

Fill == p = 0 /\ p' = 1 /\ S' = {[i \in {1, 2} |-> 0]} /\ UNCHANGED out
Use == p = 1 /\ p' = 2 /\ out' = (IF \E <<a, b>> \in S : a = b THEN 1 ELSE 2) /\ UNCHANGED S

Next == Fill \/ Use
====
