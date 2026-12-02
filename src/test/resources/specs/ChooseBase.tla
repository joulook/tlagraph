---- MODULE ChooseBase ----
\* Helper module: an action that picks an element of a set. WitnessSubstitution instantiates it with the
\* set replaced by an expression.
VARIABLES S,p
Pick == \E m \in S : p'=m
====
