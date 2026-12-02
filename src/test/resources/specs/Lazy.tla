---- MODULE Lazy ----
\* A function made from a state variable: TLC evaluates its body on a copy of the state.
VARIABLES x, y, b
Init == x = [i \in {1, 2} |-> 9] /\ y = 0 /\ b = 0
A == y = 0 /\ y' = 1 /\ UNCHANGED <<x, b>>
B == b = 0 /\ b' = 1 /\ x' = [i \in {1, 2} |-> y] /\ UNCHANGED y
Next == A \/ B
Inv == ~(x = <<0, 0>> /\ y = 1)
====
