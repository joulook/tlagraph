---- MODULE StutterEnd ----
\* After one step the only successor is a stutter.
\* Tests that a state whose only successors are stutters is not reported as a deadlock.
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == (x = 0 /\ x' = 1) \/ (x = 1 /\ UNCHANGED x)
====
