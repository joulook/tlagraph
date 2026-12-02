---- MODULE ExceptForms ----
\* EXCEPT with an argument that is not in the domain of the function and is of another kind than its arguments:
\* a string on the empty function, a model value on a function on {1, 2}, on a function on two strings and on
\* the empty function. TLC leaves such a function unchanged, with a warning, when it holds the function as an
\* explicit list of arguments and values, as it does for the functions written here; on a tuple or a record the
\* same lookup is an error. This tool stores a function on 1..n as a tuple, and must still leave it unchanged.
\* Five states, and the invariant holds, as in TLC.
EXTENDS Naturals
CONSTANT mv
VARIABLES e, s, r, p

Init == /\ e = [x \in {} |-> 0]
        /\ s = [i \in {1, 2} |-> 0]
        /\ r = [x \in {"a", "b"} |-> 0]
        /\ p = 0

OnEmpty == p = 0 /\ p' = 1 /\ e' = [e EXCEPT !["a"] = 1] /\ UNCHANGED <<s, r>>
OnSequence == p = 1 /\ p' = 2 /\ s' = [s EXCEPT ![mv] = 1] /\ UNCHANGED <<e, r>>
OnStrings == p = 2 /\ p' = 3 /\ r' = [r EXCEPT ![mv] = 1, !.a = 5] /\ UNCHANGED <<e, s>>
Mixed == p = 3 /\ p' = 4 /\ s' = [s EXCEPT ![2] = 7] /\ e' = [e EXCEPT ![mv] = 1] /\ UNCHANGED r

Next == OnEmpty \/ OnSequence \/ OnStrings \/ Mixed

Inv == /\ DOMAIN e = {}
       /\ DOMAIN s = {1, 2}
       /\ DOMAIN r = {"a", "b"}
       /\ p >= 2 => s = <<0, 0>> \/ s = <<0, 7>>
       /\ p >= 3 => r.a = 5 /\ r.b = 0
       /\ p = 4 => s[2] = 7
====
