---- MODULE HLazyChain ----
\* S is assigned a union of two sets of records, then a set constructor over itself, then grows; actions count a
\* filtered constructor and test guarded universal quantifiers in both positions. Tests filtered reads over lazily
\* evaluated sets held by S.
EXTENDS Naturals, FiniteSets
VARIABLES S, p, q, r, x, k
Init == S = {} /\ p = 0 /\ q = 0 /\ r = 0 /\ x = 0 /\ k = 0
Whole == k = 0 /\ k' = 1 /\ S' = [t : {"a", "b"}, n : {1}] \cup [t : {"b", "c"}, n : {2}] /\ UNCHANGED <<p, q, r, x>>
Keep == k = 1 /\ k' = 2 /\ S' = {m \in S : m.t = "b" \/ m.n > x} /\ UNCHANGED <<p, q, r, x>>
Add == k = 2 /\ k' = 3 /\ S' = S \cup {[t |-> "a", n |-> 3]} /\ UNCHANGED <<p, q, r, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<S, p, q, r, k>>
P == p = 0 /\ p' = Cardinality({m \in S : m.t = "b" /\ m.n > x}) + 1 /\ UNCHANGED <<S, q, r, x, k>>
Q == q = 0 /\ (\A m \in S : m.t = "c" => m.n > x) /\ q' = 1 /\ UNCHANGED <<S, p, r, x, k>>
R == r = 0 /\ r' = (IF \A m \in S : m.t = "a" => m.n > x THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, x, k>>
Next == Whole \/ Keep \/ Add \/ X \/ P \/ Q \/ R
====
