---- MODULE EnabledFrameMiss ----
EXTENDS Naturals
VARIABLES x,y,z
Init == x=0 /\ y=0 /\ z=0
P == y=0 /\ y'=1 /\ z'=(IF ENABLED (UNCHANGED x /\ x'=0) THEN 0 ELSE 1) /\ UNCHANGED x
Q == x'=1 /\ UNCHANGED <<y,z>>
Next == P \/ Q
Inv == z=0
====
