---- MODULE HRepresentations ----
\* One record is added in three representations that TLC takes as one value: a record, a function built with :> and
\* @@, and a function constructor; P tests for a record of type "b". Tests that the three give one element cell and
\* that the filter admits it whatever its representation.
EXTENDS Naturals, TLC
VARIABLES S, p, d
R1 == [t |-> "b", n |-> 1]
R2 == ("t" :> "b" @@ "n" :> 1)
R3 == [x \in {"t", "n"} |-> IF x = "t" THEN "b" ELSE 1]
Init == S = {} /\ p = 0 /\ d = 0
Send(e) == d = 0 /\ e \notin S /\ S' = S \cup {e} /\ UNCHANGED <<p, d>>
Del == d = 0 /\ d' = 1 /\ S' = S \ {R3} /\ UNCHANGED p
SendA == [t |-> "a", n |-> 1] \notin S /\ S' = S \cup {[t |-> "a", n |-> 1]} /\ UNCHANGED <<p, d>>
P == p = 0 /\ p' = (IF \E m \in S : m.t = "b" THEN 1 ELSE 2) /\ UNCHANGED <<S, d>>
Next == Send(R2) \/ Send(R3) \/ Del \/ SendA \/ P
====
