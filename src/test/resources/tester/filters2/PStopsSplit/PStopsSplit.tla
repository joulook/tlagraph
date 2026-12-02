---- MODULE PStopsSplit ----
\* PStops with one set per type of message and no filter: with finer cells it must have the numbers of PStops with
\* filters.
EXTENDS Naturals
VARIABLES stops, pingm, c, pings, report
W == {1, 2}
Init == stops = {} /\ pingm = {} /\ c = [w \in W |-> 0] /\ pings = 0 /\ report = 0
Stop(w) == [type |-> "stop", w |-> w] \notin stops /\ stops' = stops \cup {[type |-> "stop", w |-> w]}
           /\ UNCHANGED <<pingm, c, pings, report>>
Work(w) == c[w] < 2 /\ (\A m \in stops : m.w # w) /\ c' = [c EXCEPT ![w] = c[w] + 1]
           /\ UNCHANGED <<stops, pingm, pings, report>>
Ping == pings < 2 /\ pings' = pings + 1 /\ pingm' = pingm \cup {[type |-> "ping", w |-> pings]}
        /\ UNCHANGED <<stops, c, report>>
Report == report = 0 /\ report' = (IF \A m \in pingm : m.w < 1 THEN 1 ELSE 2)
          /\ UNCHANGED <<stops, pingm, c, pings>>
Next == (\E w \in W : Stop(w) \/ Work(w)) \/ Ping \/ Report
====
