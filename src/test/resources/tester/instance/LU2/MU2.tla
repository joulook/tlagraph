---- MODULE MU2 ----
EXTENDS Naturals
VARIABLES a, c
Act == c = 0 /\ c' = a + 1 /\ UNCHANGED a
====
