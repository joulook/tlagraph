---- MODULE WitnessCollision ----
\* Two existentials with the same bound identifier over the same set, in two disjuncts that write the
\* same value. They are different choices: a step found under one must not be taken for a step found
\* under the other, because the two read different variables.
EXTENDS Naturals
VARIABLES S,x,y,p
Init == S={1} /\ x=0 /\ y=0 /\ p=0
P == p=0 /\ ((\E m \in S : x=0 /\ p'=1) \/ (\E m \in S : y=0 /\ p'=1)) /\ UNCHANGED <<S,x,y>>
Q == x'=1 /\ UNCHANGED <<S,y,p>>
Next == P \/ Q
====
