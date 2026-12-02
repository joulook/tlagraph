---- MODULE FunctionForms ----
\* One function built in three ways: as a tuple, as a function on an interval, and as a function on an
\* enumerated set. TLC holds the three equal values in different forms, and they stay different in a state. The
\* actions that use the function (application, length, domain, EXCEPT, Append, a quantifier over the domain)
\* must read and write the same whichever form the state holds.
EXTENDS Naturals, Sequences
VARIABLES f, q, p, x, out

Init == f = <<>> /\ q = 0 /\ p = 0 /\ x = 0 /\ out = <<0, 0, 0>>

Tuple == q = 0 /\ q' = 1 /\ f' = <<5, 6>> /\ UNCHANGED <<p, x, out>>
OnInterval == q = 0 /\ q' = 1 /\ f' = [i \in 1..2 |-> i + 4] /\ UNCHANGED <<p, x, out>>
OnSet == q = 0 /\ q' = 1 /\ f' = [i \in {1, 2} |-> i + 4] /\ UNCHANGED <<p, x, out>>

Apply == /\ p = 0 /\ q = 1
         /\ p' = 1
         /\ out' = [out EXCEPT ![1] = f[1] + Len(f)]
         /\ UNCHANGED <<f, q, x>>

Scan == /\ p = 1
        /\ p' = 2
        /\ out' = [out EXCEPT ![2] = IF \E i \in DOMAIN f : f[i] = 5 \/ x = 1 THEN 1 ELSE 2]
        /\ UNCHANGED <<f, q, x>>

Grow == /\ p = 2
        /\ p' = 3
        /\ f' = Append([f EXCEPT ![2] = 7], 8)
        /\ out' = [out EXCEPT ![3] = Len(f)]
        /\ UNCHANGED <<q, x>>

Change == x = 0 /\ x' = 1 /\ UNCHANGED <<f, q, p, out>>

Next == Tuple \/ OnInterval \/ OnSet \/ Apply \/ Scan \/ Grow \/ Change
====
