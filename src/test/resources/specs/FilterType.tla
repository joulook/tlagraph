---- MODULE FilterType ----
\* A set of messages of two types. Three senders add one message each; Close may fire once, when no message of
\* type "b" has a number greater than 1. Only the first conjunct of the guard is a filter (m.t = "b"), so Close
\* depends on the messages of type "b" and is independent of the sender of the message of type "a". Three
\* complete executions: Close before or after the message "b", 1, in both cases before the message "b", 2; or
\* the message "b", 2 sent first and Close never. FilterTypeSplit is the same protocol with one set per type.
EXTENDS Naturals
VARIABLES S, closed

Init == S = {} /\ closed = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED closed

Close == /\ closed = 0
         /\ ~ \E m \in S : m.t = "b" /\ m.n > 1
         /\ closed' = 1
         /\ UNCHANGED S

Next == Send("a", 1) \/ Send("b", 1) \/ Send("b", 2) \/ Close

====
