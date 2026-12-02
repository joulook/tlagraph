---- MODULE UsesTlc ----
\* Operators of the module TLC that are functions of their arguments are accepted.
EXTENDS TLC, Naturals, Sequences, FiniteSets
VARIABLES x, f
Init == x = 0 /\ f = (1 :> 0 @@ 2 :> 0)
P == x = 0 /\ Assert(Cardinality(DOMAIN f) = 2, "domain") /\ x' = Len(SortSeq(<<2, 1>>, <)) /\ f' = (1 :> x @@ 2 :> 5)
Next == P
====
