---- MODULE FilterWhole ----
\* A set of messages of two types. Three senders add one message each; Close may fire once, when no message of
\* type "b" with number 2 is in the set. The whole guard of Close is a filter (m.t = "b" /\ m.n = 2), so Close
\* depends on that one message only: it is independent of the other two senders. Two complete executions:
\* Close before the message "b", 2 is sent, or that message sent first and Close never.
EXTENDS Naturals
VARIABLES S, closed

Init == S = {} /\ closed = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED closed

Close == /\ closed = 0
         /\ ~ \E m \in S : m.t = "b" /\ m.n = 2
         /\ closed' = 1
         /\ UNCHANGED S

Next == Send("a", 1) \/ Send("b", 1) \/ Send("b", 2) \/ Close

====
