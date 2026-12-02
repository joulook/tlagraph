---- MODULE HLazyWrite ----
\* Actions that write S as a set of records or a union while a filtered constructor is kept UNCHANGED, read under
\* ENABLED or over S'. Tests filtered reads next to sets that TLC would hold lazily.
EXTENDS Naturals, FiniteSets
VARIABLES S, p, q, r, x, k
Init == S = {[t |-> "b", n |-> 1]} /\ p = 0 /\ q = 0 /\ r = 0 /\ x = 0 /\ k = 0
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, q, r, k>>
A == k = 0 /\ k' = 1 /\ S' = [t : {"b"}, n : {1}] \cup [t : {"a"}, n : 1..2] /\ UNCHANGED {m \in S : m.t = "b"} /\ UNCHANGED <<p, q, r, x>>
B == k = 0 /\ k' = 2 /\ S' = [t : {"b"}, n : {1, 2}] /\ p' = Cardinality({m \in S' : m.t = "b" /\ m.n > x}) /\ UNCHANGED <<q, r, x>>
C == k = 0 /\ k' = 3 /\ S' = [t : {"a"}, n : {1}] \cup S /\ q' = (IF ENABLED (r' = 1 /\ {m \in S : m.t = "b"} # {}) THEN 1 ELSE 2) /\ UNCHANGED <<p, r, x>>
D == k # 0 /\ r = 0 /\ r' = Cardinality({m \in S : m.t = "b" /\ m.n > x}) + (IF \A m \in S : m.t = "a" => m.n > x THEN 10 ELSE 20) /\ UNCHANGED <<S, p, q, x, k>>
E == k # 0 /\ r = 0 /\ (\E m \in S : m.t = "a" /\ r' = m.n + 100) /\ UNCHANGED <<S, p, q, x, k>>
Next == X \/ A \/ B \/ C \/ D \/ E
====
