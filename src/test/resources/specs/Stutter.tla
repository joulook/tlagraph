---- MODULE Stutter ----
\* The last state has a stuttering step: no deadlock in the sense of TLC.
VARIABLES x
Init == x = 0
P == x' = 1
Next == P
====
