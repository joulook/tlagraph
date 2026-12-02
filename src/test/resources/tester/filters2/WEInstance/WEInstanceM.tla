---- MODULE WEInstanceM ----
\* Helper module instantiated by WEInstance: an action whose existential conjunct over its set parameter Q
\* assigns o.
VARIABLES Q, o
Take == o = 0 /\ \E m \in Q : m.t = "b" /\ o' = m.n
====
