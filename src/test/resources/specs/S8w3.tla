---- MODULE S8w3 ----
\* Three writers, one cell each. All are independent: six interleavings, one execution.
VARIABLES x1, x2, x3
Init == x1 = 0 /\ x2 = 0 /\ x3 = 0
W1 == x1 = 0 /\ x1' = 1 /\ UNCHANGED <<x2, x3>>
W2 == x2 = 0 /\ x2' = 1 /\ UNCHANGED <<x1, x3>>
W3 == x3 = 0 /\ x3' = 1 /\ UNCHANGED <<x1, x2>>
Next == W1 \/ W2 \/ W3
====
