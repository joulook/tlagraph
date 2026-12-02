---- MODULE SetPredNat ----
\* A writes {v \in Nat : v = y}, a set that cannot be enumerated.
\* Tests that such a value is refused as part of a state, as TLC refuses it.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y

Init == x = {5} /\ y = 0
A == x' = ({v \in Nat : v = y}) /\ UNCHANGED y
B == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == A \/ B
====
