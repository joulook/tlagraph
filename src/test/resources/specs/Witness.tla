---- MODULE Witness ----
\* Two messages are sent, each once, and each is received once. A receipt is found with its message as the
\* witness of the existential: it depends on the presence of that message, not on the other one. The two
\* chains "send i, receive i" are independent: one complete graph. If the existential read the whole set, a
\* receipt would depend on both sends.
VARIABLES msgs, got
Init == msgs = {} /\ got = {}
Send(i) == i \notin msgs /\ msgs' = msgs \cup {i} /\ UNCHANGED got
Recv == \E m \in msgs : m \notin got /\ got' = got \cup {m} /\ UNCHANGED msgs
Next == (\E i \in {1, 2} : Send(i)) \/ Recv
====
