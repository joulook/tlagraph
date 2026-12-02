---- MODULE SetFormsNested ----
\* The sets of SetForms inside other values: box is a record with a set in a field, and f a function with a
\* set as a value. Fill1 and Fill2 store the same set as an enumeration and as a set of records. UseBox and UseF
\* ask whether one record is in a set constructed from the stored set, with a condition that reads x for the
\* other record only. What they read must not depend on the form in which the set was stored.
EXTENDS Naturals
VARIABLES box, f, p, q, x, out

Init == /\ box = [s |-> {}, k |-> 0]
        /\ f = [i \in {1, 2} |-> {}]
        /\ p = 0 /\ q = 0 /\ x = 0 /\ out = <<0, 0>>

Fill1 == /\ q = 0
         /\ q' = 1
         /\ box' = [box EXCEPT !.s = {[t |-> "b", n |-> 0], [t |-> "b", n |-> 1]}]
         /\ f' = [f EXCEPT ![2] = {[t |-> "b", n |-> 0], [t |-> "b", n |-> 1]}]
         /\ UNCHANGED <<p, x, out>>

Fill2 == /\ q = 0
         /\ q' = 1
         /\ box' = [box EXCEPT !.s = [t : {"b"}, n : {0, 1}]]
         /\ f' = [f EXCEPT ![2] = [t : {"b"}, n : {0, 1}]]
         /\ UNCHANGED <<p, x, out>>

In(T) == [t |-> "b", n |-> 0] \in {m \in T : m.t = "b" /\ (m.n = 0 \/ x = 0)}

UseBox == p = 0 /\ p' = 1 /\ out' = [out EXCEPT ![1] = IF In(box.s) THEN 1 ELSE 2] /\ UNCHANGED <<box, f, q, x>>
UseF == p = 1 /\ p' = 2 /\ out' = [out EXCEPT ![2] = IF In(f[2]) THEN 1 ELSE 2] /\ UNCHANGED <<box, f, q, x>>

Change == x = 0 /\ x' = 1 /\ UNCHANGED <<box, f, p, q, out>>

Next == Fill1 \/ Fill2 \/ UseBox \/ UseF \/ Change
====
