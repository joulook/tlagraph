---- MODULE E18 ----
\* P computes z from ENABLED (f' = [f EXCEPT ![1] = 0] /\ f'[2] = 0): an EXCEPT inside ENABLED.
\* Tests that the number of states equals TLC's in both cell modes and that footprints hold.
EXTENDS Naturals, FiniteSets
VARIABLES x, y, z, f, w
vars == <<x, y>>
Ap(Op(_), v) == Op(v)

Init == x = 0 /\ y = 0 /\ z = 0 /\ f = <<0, 0>> /\ w = 0
P == y = 0 /\ y' = 1 /\ z' = (IF ENABLED (f' = [f EXCEPT ![1] = 0] /\ f'[2] = 0) THEN 0 ELSE 1) /\ UNCHANGED <<x, f, w>>
Q == x = 0 /\ x' = 1 /\ f' = [f EXCEPT ![2] = 1] /\ UNCHANGED <<y, z, w>>
R == w = 0 /\ w' = 1 /\ UNCHANGED <<x, y, z, f>>
Next == P \/ Q \/ R
====
