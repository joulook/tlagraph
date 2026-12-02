---- MODULE SetFormsLazy ----
\* A specification that TLC checks without an error only because it holds a set in a form that it evaluates
\* lazily. S is a set of two records, written as a set of records. Use asks whether the first record is in a
\* constructed set whose condition divides by zero for the second record. TLC evaluates a set constructor over
\* a set of records only for the element that is asked for, so it never divides; written with S as an
\* enumeration of the same two records, the same specification stops in TLC with the division error. This tool
\* stores the values of a state as enumerations and reports the error in both cases.
EXTENDS Naturals
VARIABLES S, p, out

Init == S = [t : {"b"}, n : {0, 1}] /\ p = 0 /\ out = 0

Use == /\ p = 0
       /\ p' = 1
       /\ out' = (IF [t |-> "b", n |-> 0] \in {m \in S : m.t = "b" /\ (m.n = 0 \/ 1 \div 0 = 0)} THEN 1 ELSE 2)
       /\ UNCHANGED S

Next == Use
====
