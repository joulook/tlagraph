---- MODULE M4 ----
\* Helper module: extends M and adds an action that assigns w from y.
\* Instantiated by Extends.
EXTENDS M
Ad == x' = x /\ w' = y /\ UNCHANGED <<y, f, S>>
====
