---- MODULE RefJavaOverride ----
\* Flip is replaced by a Java method (the class RefJavaOverride of the tests) that is no function.
VARIABLES x, p
Flip(v) == v
Init == x = 0 /\ p = 0
Next == p = 0 /\ x' = Flip(x) /\ p' = 1
====
