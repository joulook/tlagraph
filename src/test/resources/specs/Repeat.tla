---- MODULE Repeat ----
\* One action fires twice: its two firings are two tokens, named by what they write.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
T == x < 2 /\ x' = x + 1 /\ UNCHANGED y
U == x = 1 /\ y' = 1 /\ UNCHANGED x
Next == T \/ U
====
