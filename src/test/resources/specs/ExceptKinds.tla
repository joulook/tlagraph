---- MODULE ExceptKinds ----
\* EXCEPT with an argument of another kind than the arguments of the function, on values that the specification
\* writes as a tuple and as a record: a string on the empty tuple, a model value on a pair and on a record. TLC
\* answers such a lookup by the form in which it holds the value: on a tuple or a record it stops with an error,
\* at the action OnEmpty here; on the same value written as a function (ExceptForms) it leaves the value
\* unchanged. This tool stores one form for a value and leaves it unchanged in every case: four states, and the
\* invariant holds. With PatternForms, this is a kind of specification on which TLC stops and this tool does not.
EXTENDS Naturals
CONSTANT mv
VARIABLES e, s, r, p

Init == e = <<>> /\ s = <<0, 0>> /\ r = [a |-> 1] /\ p = 0

OnEmpty == p = 0 /\ p' = 1 /\ e' = [e EXCEPT !["a"] = 2] /\ UNCHANGED <<s, r>>
OnPair == p = 1 /\ p' = 2 /\ s' = [s EXCEPT ![mv] = 1] /\ UNCHANGED <<e, r>>
OnRecord == p = 2 /\ p' = 3 /\ r' = [r EXCEPT ![mv] = 1] /\ UNCHANGED <<e, s>>

Next == OnEmpty \/ OnPair \/ OnRecord

Inv == e = <<>> /\ s = <<0, 0>> /\ r = [a |-> 1]
====
