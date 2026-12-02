---- MODULE FilterActions ----
\* Existentials over a set of messages that produce the successors of an action, at the edges of what is read
\* through a filter. Take: a filter on one field, and the body removes the message taken. Ack: a filter on two
\* fields, and the body adds a message to the set. Late: the comparison of a field comes after a test of a
\* variable, so there is no filter and the whole set is read. Either: the existential is one disjunct beside a
\* successor that does not use the set. Twice: two existentials over the set in one action. Send adds a message
\* of type "a" or "b" with number 1 or 2.
EXTENDS Naturals
VARIABLES S, taken, acked, late, either, twice

Init == S = {} /\ taken = 0 /\ acked = 0 /\ late = 0 /\ either = 0 /\ twice = 0

Send(t, n) == /\ [t |-> t, n |-> n] \notin S
              /\ ~ \E m \in S : m.t = t
              /\ S' = S \cup {[t |-> t, n |-> n]}
              /\ UNCHANGED <<taken, acked, late, either, twice>>

Take == /\ taken = 0
        /\ \E m \in S : /\ m.t = "b"
                        /\ taken' = m.n
                        /\ S' = S \ {m}
        /\ UNCHANGED <<acked, late, either, twice>>

Ack == /\ acked = 0
       /\ \E m \in S : /\ m.t = "a" /\ m.n = 1
                       /\ acked' = 1
                       /\ S' = S \cup {[t |-> "c", n |-> m.n]}
       /\ UNCHANGED <<taken, late, either, twice>>

Late == /\ \E m \in S : late = 0 /\ m.t = "b" /\ late' = m.n
        /\ UNCHANGED <<S, taken, acked, either, twice>>

Either == /\ either = 0
          /\ \/ either' = 9
             \/ \E m \in S : m.t = "c" /\ either' = m.n
          /\ UNCHANGED <<S, taken, acked, late, twice>>

Twice == /\ twice = 0
         /\ \E m \in S : m.t = "a" /\ \E k \in S : k.t = "c" /\ twice' = m.n + k.n
         /\ UNCHANGED <<S, taken, acked, late, either>>

Next == \/ \E t \in {"a", "b"} : \E n \in {1, 2} : Send(t, n)
        \/ Take \/ Ack \/ Late \/ Either \/ Twice
====
