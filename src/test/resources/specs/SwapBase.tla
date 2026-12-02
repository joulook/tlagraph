---- MODULE SwapBase ----
\* Helper module: an action that exchanges two variables. SwapInstance instantiates it with the two
\* variables renamed to each other.
VARIABLES x,y
Swap == x'=y /\ y'=x
====
