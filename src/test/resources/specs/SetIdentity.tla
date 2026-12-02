---- MODULE SetIdentity ----
\* Two expressions of one value: no step, one state.
EXTENDS Naturals
VARIABLE s
Init == s = 1..2
Next == s' = {1, 2}
====
