---- MODULE M4 ----
\* Helper module: extends M and adds an action that assigns w from y.
\* Not used by ExprCross; present so that the modules of this family are the same in every directory.
EXTENDS M
Ad == x' = x /\ w' = y /\ UNCHANGED <<y, f, S>>
====
