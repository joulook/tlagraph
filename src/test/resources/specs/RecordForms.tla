---- MODULE RecordForms ----
\* A record built as a record and as a function on a set of strings. Rec and Fn give r equal values in the two
\* forms in which TLC holds them. The actions that use r (a field, an application, EXCEPT, the domain) must
\* read and write the same whichever form the state holds.
EXTENDS Naturals
VARIABLES r, q, p, out

Init == r = [a |-> 0, b |-> 0] /\ q = 0 /\ p = 0 /\ out = <<0, {}>>

Rec == q = 0 /\ q' = 1 /\ r' = [a |-> 1, b |-> 2] /\ UNCHANGED <<p, out>>
Fn == q = 0 /\ q' = 1 /\ r' = [x \in {"a", "b"} |-> IF x = "a" THEN 1 ELSE 2] /\ UNCHANGED <<p, out>>

Field == /\ p = 0
         /\ p' = 1
         /\ out' = [out EXCEPT ![1] = r.a + r["b"]]
         /\ UNCHANGED <<r, q>>

Change == /\ p = 1
          /\ p' = 2
          /\ r' = [r EXCEPT !.a = 5, !["b"] = 6]
          /\ out' = [out EXCEPT ![2] = DOMAIN r]
          /\ UNCHANGED q

Next == Rec \/ Fn \/ Field \/ Change
====
