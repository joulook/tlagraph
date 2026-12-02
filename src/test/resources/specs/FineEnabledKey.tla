---- MODULE FineEnabledKey ----
\* As EnabledFrameMiss, with a function: the ENABLED tests a point of f' after UNCHANGED f and selects
\* which point of f the action reads. Q changes that point, so P depends on it.
EXTENDS Naturals
VARIABLES f,p,q,x
Init == f= <<0,0>> /\ p=0 /\ q=0 /\ x=0
P == p=0 /\ p'=1 /\ x'=f[IF ENABLED (UNCHANGED f /\ f'[2]=0) THEN 1 ELSE 2] /\ UNCHANGED <<f,q>>
Q == q=0 /\ q'=1 /\ f'=[f EXCEPT ![2]=1] /\ UNCHANGED <<p,x>>
Next == P \/ Q
Inv == x=0
====
