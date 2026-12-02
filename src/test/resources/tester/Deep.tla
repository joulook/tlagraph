---- MODULE Deep ----
\* A counter that runs N steps in one thread.
\* Tests that a single run of length N (10000 in its configuration) is explored without exhausting the stack.
EXTENDS Naturals
CONSTANT N
VARIABLE x
Init == x = 0
Next == x < N /\ x' = x + 1
====
