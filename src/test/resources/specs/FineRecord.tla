---- MODULE FineRecord ----
\* A record variable: r.fld reads one field, EXCEPT !.fld writes one field, and DOMAIN reads nothing (a
\* variable with a cell for every field has the same fields in every state).
EXTENDS Naturals
VARIABLES r, seen
Init == r = [a |-> 0, b |-> 0] /\ seen = 0
A == r.a = 0 /\ r' = [r EXCEPT !.a = 1] /\ UNCHANGED seen
B == r.b = 0 /\ r' = [r EXCEPT !.b = r.b + 2] /\ UNCHANGED seen
Fields == seen = 0 /\ DOMAIN r = {"a", "b"} /\ seen' = 1 /\ UNCHANGED r
Next == A \/ B \/ Fields
====
