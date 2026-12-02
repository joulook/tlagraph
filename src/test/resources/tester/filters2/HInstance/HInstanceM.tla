---- MODULE HInstanceM ----
\* Helper module instantiated by HInstance: a guarded universal quantifier as an action and as an expression,
\* and the cardinality of a filtered set constructor, all over its set parameter Q.
EXTENDS Naturals, FiniteSets
VARIABLES Q, o
All == o = 0 /\ (\A m \in Q : m.t = "b" => m.n = 1) /\ o' = 1
AllExpr == \A m \in Q : m.t = "b" => m.n = 1
Count == Cardinality({m \in Q : m.t = "b"}) + 3
====
