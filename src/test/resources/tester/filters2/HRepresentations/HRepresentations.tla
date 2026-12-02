---- MODULE HRepresentations ----
\* Equal values reached in several forms: sequences, records, sets of records and sets of sets built by different
\* expressions, then forgotten so that equal states have different histories. Tests that equal states have equal
\* steps.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES f, r, S, Q, p, q, u, x, h
Fs == <<<<1, 2>>, [i \in 1..2 |-> i], 1 :> 1 @@ 2 :> 2, Append(<<1>>, 2), SubSeq(<<1, 2, 3>>, 1, 2), Tail(<<0, 1, 2>>)>>
Rs == <<[t |-> "b", n |-> 1], "t" :> "b" @@ "n" :> 1, [y \in {"t", "n"} |-> IF y = "t" THEN "b" ELSE 1],
        [[t |-> "a", n |-> 1] EXCEPT !.t = "b"], [t |-> "b", n |-> 0] @@ [n |-> 1], [t |-> "b", n |-> 1]>>
Ss == <<[t : {"b"}, n : {1, 2}], {[t |-> "b", n |-> 1]} \cup {[t |-> "b", n |-> 2]},
        {m \in [t : {"a", "b"}, n : {1, 2}] : m.t = "b"}, UNION {{[t |-> "b", n |-> 1]}, {[t |-> "b", n |-> 2]}},
        [t : {"b"}, n : 1..2] \ {}, [t : {"b"}, n : {1, 2, 3}] \ [t : {"b"}, n : {3}]>>
Qs == <<SUBSET {1, 2}, {{}, {1}, {2}, {1, 2}}, {{}, {1}} \cup {{2}, 1..2}, SUBSET (1..2), {s \in SUBSET {1, 2, 3} : 3 \notin s},
        UNION {{{}}, {{1}, {2}}, {{1, 2}}}>>
Init == f = <<0, 0>> /\ r = [t |-> "z", n |-> 0] /\ S = {} /\ Q = {} /\ p = 0 /\ q = 0 /\ u = 0 /\ x = 0 /\ h = 0
Build(i) == h = 0 /\ f = <<0, 0>> /\ h' = i /\ f' = Fs[i] /\ r' = Rs[i] /\ S' = Ss[i] /\ Q' = Qs[i] /\ UNCHANGED <<p, q, u, x>>
Forget == h # 0 /\ h' = 0 /\ UNCHANGED <<f, r, S, Q, p, q, u, x>>
X == x = 0 /\ x' = 1 /\ UNCHANGED <<f, r, S, Q, p, q, u, h>>
P == h = 0 /\ f # <<0, 0>> /\ p = 0 /\ p' = (IF [t |-> "b", n |-> 2] \in {m \in S : m.t = "b" /\ m.n > x} THEN 1 ELSE 2) /\ UNCHANGED <<f, r, S, Q, q, u, x, h>>
R == h = 0 /\ f # <<0, 0>> /\ q = 0 /\ q' = Cardinality({i \in DOMAIN f : f[i] > x}) + (IF r.t = "b" THEN 10 ELSE 20) /\ UNCHANGED <<f, r, S, Q, p, u, x, h>>
U == h = 0 /\ f # <<0, 0>> /\ u = 0 /\ u' = Cardinality({s \in Q : 1 \in s /\ Cardinality(s) > x}) + 1 /\ UNCHANGED <<f, r, S, Q, p, q, x, h>>
Next == (\E i \in 1..6 : Build(i)) \/ Forget \/ X \/ P \/ R \/ U
====
