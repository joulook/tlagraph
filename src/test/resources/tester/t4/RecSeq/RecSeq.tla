---- MODULE RecSeq ----
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES r, q
Init == r = [a |-> 0, b |-> <<>>] /\ q = <<>>
A == Len(q) < 2 /\ q' = Append(q, r.a) /\ UNCHANGED r
B == r.a < 2 /\ r' = [r EXCEPT !.a = @ + 1, !.b = Append(@, 1)] /\ UNCHANGED q
Next == A \/ B
====
