---- MODULE HInstanceM ----
\* Helper module instantiated by HInstance: an action that records in o whether its set Q has a record of
\* type "b".
VARIABLES Q, o
Act == o = 0 /\ o' = (IF \E m \in Q : m.t = "b" THEN 1 ELSE 2)
====
