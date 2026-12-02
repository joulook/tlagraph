---- MODULE TupleForms ----
\* A pair built as a tuple and as a function on 1..2, as an element of a set and as an argument of a function.
\* Pairs, Maps and All give S the same one-element set: the tuple <<0, 0>>, the function that maps 1 and 2 to 0,
\* and the set of all functions from {1, 2} to {0}. KeyPair and KeyMap give F the same function, whose only
\* argument is that pair. Use and UseKeys bind a pair of identifiers to the elements of S and to the arguments
\* of F. TLC matches such a pair of identifiers against a tuple by its class in one way of evaluating a set
\* constructor and by its value in the other, so that the evaluation succeeds or fails with the form of the
\* value. Both actions must succeed, and read and write the same, however S and F were built.
EXTENDS Naturals
VARIABLES S, F, q, r, p, out

Init == S = {} /\ F = <<>> /\ q = 0 /\ r = 0 /\ p = 0 /\ out = <<{}, {}>>

Pairs == q = 0 /\ q' = 1 /\ S' = {<<0, 0>>} /\ UNCHANGED <<F, r, p, out>>
Maps == q = 0 /\ q' = 1 /\ S' = {[i \in 1..2 |-> 0]} /\ UNCHANGED <<F, r, p, out>>
All == q = 0 /\ q' = 1 /\ S' = [{1, 2} -> {0}] /\ UNCHANGED <<F, r, p, out>>

KeyPair == r = 0 /\ r' = 1 /\ F' = [i \in {<<0, 0>>} |-> 0] /\ UNCHANGED <<S, q, p, out>>
KeyMap == r = 0 /\ r' = 1 /\ F' = [i \in {[j \in 1..2 |-> 0]} |-> 0] /\ UNCHANGED <<S, q, p, out>>

Use == /\ p = 0 /\ q = 1
       /\ p' = 1
       /\ out' = [out EXCEPT ![1] = {<<a, b>> \in S : a = b}]
       /\ UNCHANGED <<S, F, q, r>>

UseKeys == /\ p = 1 /\ r = 1
           /\ p' = 2
           /\ out' = [out EXCEPT ![2] = {<<a, b>> \in DOMAIN F : a = b}]
           /\ UNCHANGED <<S, F, q, r>>

Next == Pairs \/ Maps \/ All \/ KeyPair \/ KeyMap \/ Use \/ UseKeys
====
