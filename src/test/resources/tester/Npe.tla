---- MODULE Npe ----
\* The constant G is replaced by the definition MyG in the configuration.
\* Tests that a configuration substituting a definition for a constant is accepted and explored.
EXTENDS Naturals
CONSTANT G
MyG == 2
VARIABLE x
Init == x = 0
Next == x < G /\ x' = x + 1
====
