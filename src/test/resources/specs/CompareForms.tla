---- MODULE CompareForms ----
\* Equality between functions of different kinds: a function on one string and a pair. They are different
\* values, and TLC answers FALSE when it holds the first as a function; it reports an error when it holds it as
\* a record, because a record is compared with records only. The action compares the two in both orders, as
\* elements of a set, and inside records. Two states, and the invariant holds, as in TLC.
EXTENDS Naturals
VARIABLES f, t, p, out

Init == /\ f = [i \in {"a"} |-> 0]
        /\ t = <<0, 0>>
        /\ p = 0
        /\ out = <<TRUE, TRUE, TRUE, TRUE>>

Compare == /\ p = 0
           /\ p' = 1
           /\ out' = <<f = t, t = f, f \in {t, <<>>}, [x |-> f] = [x |-> t]>>
           /\ UNCHANGED <<f, t>>

Next == Compare

Inv == p = 1 => out = <<FALSE, FALSE, FALSE, FALSE>>
====
