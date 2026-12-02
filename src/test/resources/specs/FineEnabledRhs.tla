---- MODULE FineEnabledRhs ----
\* As EnabledFrameMiss, with a function: the ENABLED tests a point of f' after UNCHANGED f and decides the
\* value P writes with EXCEPT. Q changes that point, so P and Q do not commute, and one order violates Inv.
EXTENDS Naturals
VARIABLES f,p,q
Init == f= <<0,0>> /\ p=0 /\ q=0
P == p=0 /\ p'=1 /\ f'=[f EXCEPT ![1]=(IF ENABLED (UNCHANGED f /\ f'[2]=0) THEN 1 ELSE 2)] /\ UNCHANGED q
Q == q=0 /\ q'=1 /\ f'=[f EXCEPT ![2]=1] /\ UNCHANGED p
Next == P \/ Q
Inv == f[1] # 2
====
