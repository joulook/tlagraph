---- MODULE ConstSubst ----
\* A constant replaced by a definition in the configuration, as the Toolbox writes it.
EXTENDS Naturals
CONSTANT G
VARIABLE x
MyG == 2
Init == x = 0
Next == x < G /\ x' = x + 1
====
