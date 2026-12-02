---- MODULE Interval ----
\* The initial value 0..1 and the written value {0, 1} are equal.
\* Tests that the step is a stutter and that exactly one state is reported.
EXTENDS Naturals
VARIABLE x
Init == x = 0..1
Next == x' = {0, 1}
====
