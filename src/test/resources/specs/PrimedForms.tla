---- MODULE PrimedForms ----
\* An action that uses the new value of a variable while it still has a choice to make. Use gives S the set of
\* all functions from {1, 2} to {0}, chooses k among two values, and builds out from the new value of S with a
\* pair of identifiers bound to its elements. TLC produces the two successors one after the other from the same
\* partial state, so a tool that changed the form of the new value of S when it took the first successor would
\* change how the second one is evaluated. Three states, as TLC finds.
EXTENDS Naturals
VARIABLES S, p, k, out

Init == S = {} /\ p = 0 /\ k = 0 /\ out = {}

Use == /\ p = 0
       /\ p' = 1
       /\ S' = [{1, 2} -> {0}]
       /\ k' \in {1, 2}
       /\ out' = {<<a, b>> \in S' : a = b}

Next == Use
====
