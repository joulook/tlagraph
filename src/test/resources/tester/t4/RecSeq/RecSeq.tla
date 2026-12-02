---- MODULE RecSeq ----
\* A record with a sequence field, updated by EXCEPT with @ and Append.
\* Tests that the number of states equals TLC's, the footprints hold and the reference exploration agrees.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES r, q
Init == r = [a |-> 0, b |-> <<>>] /\ q = <<>>
A == Len(q) < 2 /\ q' = Append(q, r.a) /\ UNCHANGED r
B == r.a < 2 /\ r' = [r EXCEPT !.a = @ + 1, !.b = Append(@, 1)] /\ UNCHANGED q
Next == A \/ B
====
