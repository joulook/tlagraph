---- MODULE PStops ----
\* A controller sends stop messages, workers count while no stop names them (a guarded universal quantifier as a
\* conjunct), a pinger sends pings and a reporter checks them with a guarded universal quantifier in an IF. Tests
\* filtered universal quantifiers against PStopsSplit.
EXTENDS Naturals
VARIABLES msgs, c, pings, report
W == {1, 2}
Init == msgs = {} /\ c = [w \in W |-> 0] /\ pings = 0 /\ report = 0
Stop(w) == [type |-> "stop", w |-> w] \notin msgs /\ msgs' = msgs \cup {[type |-> "stop", w |-> w]}
           /\ UNCHANGED <<c, pings, report>>
Work(w) == c[w] < 2 /\ (\A m \in msgs : m.type = "stop" => m.w # w) /\ c' = [c EXCEPT ![w] = c[w] + 1]
           /\ UNCHANGED <<msgs, pings, report>>
Ping == pings < 2 /\ pings' = pings + 1 /\ msgs' = msgs \cup {[type |-> "ping", w |-> pings]}
        /\ UNCHANGED <<c, report>>
Report == report = 0 /\ report' = (IF \A m \in msgs : m.type = "ping" => m.w < 1 THEN 1 ELSE 2)
          /\ UNCHANGED <<msgs, c, pings>>
Next == (\E w \in W : Stop(w) \/ Work(w)) \/ Ping \/ Report
====
