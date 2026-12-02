---- MODULE HLiterals ----
\* Filters on Boolean fields, on a string with an escaped quote and one with an escaped backslash, on the largest
\* number TLC takes, and a test with -1, which is an operator application and no literal. Tests that every literal
\* kind is compared as TLC compares it and that -1 reads the whole set.
EXTENDS Integers
VARIABLES S, p, q, r, u
Init == S = {} /\ p = 0 /\ q = 0 /\ r = 0 /\ u = 0
Send(e) == e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, q, r, u>>
P == p = 0 /\ p' = (IF \E m \in S : m.f = TRUE /\ m.t = "a\"b" THEN 1 ELSE 2) /\ UNCHANGED <<S, q, r, u>>
Q == q = 0 /\ q' = (IF \E m \in S : m.n = 2147483647 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, r, u>>
R == r = 0 /\ r' = (IF \E m \in S : m.n = -1 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, u>>
U == u = 0 /\ u' = (IF \E m \in S : m.t = "a\\b" /\ m.f = FALSE /\ m.n = 0 THEN 1 ELSE 2) /\ UNCHANGED <<S, p, q, r>>
Next == \/ Send([t |-> "a\"b", n |-> 0, f |-> TRUE])
        \/ Send([t |-> "a\\b", n |-> 0, f |-> FALSE])
        \/ Send([t |-> "a", n |-> -1, f |-> FALSE])
        \/ Send([t |-> "a", n |-> 2147483647, f |-> TRUE])
        \/ P \/ Q \/ R \/ U
====
