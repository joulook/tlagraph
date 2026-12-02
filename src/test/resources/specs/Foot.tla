---- MODULE Foot ----
\* One action per construct, to pin down the read and write maps recorded for it: assignments, frames,
\* primed variables, a choice, a function update, a conditional, a self-assignment and ENABLED.
EXTENDS Naturals
VARIABLES a, b, c, d, f, pc
vars == <<a, b, c, d, f, pc>>
Init == a = 0 /\ b = 0 /\ c = 0 /\ d = 0 /\ f = [i \in {1, 2} |-> 0] /\ pc = 0

\* writes a with its own value plus one: read and write of a; everything else framed through an operator
Incr == pc = 0 /\ a' = a + 1 /\ pc' = 1 /\ UNCHANGED <<b, c, d, f>>
\* a blind write of b
Blind == b' = 7 /\ UNCHANGED <<a, c, d, f, pc>>
\* reads the successor value of a framed variable: a read of a
Primed == pc = 0 /\ UNCHANGED a /\ c' = a' + 10 /\ pc' = 2 /\ UNCHANGED <<b, d, f>>
\* reads the successor value of a written variable: no read of b
Chain == pc = 0 /\ b' = 3 /\ c' = b' + 1 /\ pc' = 3 /\ UNCHANGED <<a, d, f>>
\* a choice inside one action instance: one token for every value written
Pick == pc = 0 /\ (\E v \in {1, 2} : d' = v) /\ pc' = 4 /\ UNCHANGED <<a, b, c, f>>
\* one component of a function: with variables as cells, a read and a write of f
Upd == pc = 0 /\ f' = [f EXCEPT ![1] = 5] /\ pc' = 5 /\ UNCHANGED <<a, b, c, d>>
\* a conditional: only the branch taken is read
Cond == pc = 0 /\ c' = (IF a = 0 THEN 20 ELSE d) /\ pc' = 6 /\ UNCHANGED <<a, b, d, f>>
\* a variable assigned its own value: a frame, like UNCHANGED a
Self == pc = 0 /\ a' = a /\ pc' = 7 /\ UNCHANGED <<b, c, d, f>>
\* ENABLED reads what the action inside it reads
En == pc = 0 /\ ENABLED (d = 0 /\ d' = 1) /\ pc' = 8 /\ UNCHANGED <<a, b, c, d, f>>

Next == Incr \/ Blind \/ Primed \/ Chain \/ Pick \/ Upd \/ Cond \/ Self \/ En
====
