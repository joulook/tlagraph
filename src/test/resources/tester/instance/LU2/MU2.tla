---- MODULE MU2 ----
\* Helper module instantiated by LU2: declares a and c and defines one action over them.
EXTENDS Naturals
VARIABLES a, c
Act == c = 0 /\ c' = a + 1 /\ UNCHANGED a
====
