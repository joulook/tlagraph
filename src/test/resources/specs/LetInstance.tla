---- MODULE LetInstance ----
\* A harmless operator of TLC through an instance in a LET is accepted.
EXTENDS Naturals, Sequences
VARIABLES x
Init == x = 0
Next == x = 0 /\ x' = Len(LET T == INSTANCE TLC IN T!SortSeq(<<2, 1>>, <))
====
