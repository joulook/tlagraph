---- MODULE RefToString ----
\* ToString prints a value as TLC represents it: equal sets, different strings.
EXTENDS Naturals, TLC
VARIABLES x, s, y
Init == x = 0 /\ s = 1..2 /\ y = ""
P == x' = 1 /\ s' = {1, 2} /\ UNCHANGED y
Q == y' = ToString(s) /\ UNCHANGED <<x, s>>
Next == P \/ Q
====
