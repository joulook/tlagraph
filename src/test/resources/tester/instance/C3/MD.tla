---- MODULE MD ----
\* Helper module instantiated by C3: declares x and defines an operator y and an action over x.
EXTENDS Naturals
VARIABLES x
y == x + 1
Act(v) == x' = y + v
====
