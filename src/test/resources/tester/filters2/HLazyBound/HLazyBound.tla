---- MODULE HLazyBound ----
\* S is assigned a set of records written [t : ..., n : ...], which TLC keeps lazy, so that a set constructor over it
\* is lazy too; the constructor is stored, stored in a function, counted and used in a membership test. Tests filtered
\* reads through lazily evaluated set constructors.
EXTENDS Naturals, FiniteSets
VARIABLES S, p, q, r, u, x, k
Init == S = {} /\ p = {} /\ q = <<>> /\ r = 0 /\ u = 0 /\ x = 0 /\ k = 0
Whole == k = 0 /\ k' = 1 /\ S' = [t : {"a", "b"}, n : {1, 2}] /\ UNCHANGED <<p, q, r, u, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, q, r, u, k>>
P == p = {} /\ p' = {m \in S : m.t = "b" /\ m.n > x} /\ UNCHANGED <<S, q, r, u, x, k>>
Q == q = <<>> /\ q' = [i \in {1} |-> {m \in S : m.t = "b" /\ m.n > x}] /\ UNCHANGED <<S, p, r, u, x, k>>
R == r = 0 /\ r' = Cardinality({m \in S : m.t = "b" /\ m.n > x}) + 1 /\ UNCHANGED <<S, p, q, u, x, k>>
U == u = 0 /\ u' = (IF [t |-> "b", n |-> 2] \in {m \in S : m.t = "b" /\ m.n > x} THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, r, x, k>>
Next == Whole \/ X \/ P \/ Q \/ R \/ U
====
