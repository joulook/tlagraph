---- MODULE Peterson ----
\* Peterson's mutual exclusion for two processes, in the shape PlusCal gives: the program counters and the
\* flags are functions of the process. Each process enters the critical section once.
VARIABLES pc, flag, turn

Other(p) == IF p = 0 THEN 1 ELSE 0

Init == pc = [p \in {0, 1} |-> "set"] /\ flag = [p \in {0, 1} |-> FALSE] /\ turn = 0

SetFlag(p) == /\ pc[p] = "set"
              /\ flag' = [flag EXCEPT ![p] = TRUE]
              /\ pc' = [pc EXCEPT ![p] = "give"]
              /\ UNCHANGED turn

GiveTurn(p) == /\ pc[p] = "give"
               /\ turn' = Other(p)
               /\ pc' = [pc EXCEPT ![p] = "wait"]
               /\ UNCHANGED flag

Enter(p) == /\ pc[p] = "wait"
            /\ (~flag[Other(p)] \/ turn = p)
            /\ pc' = [pc EXCEPT ![p] = "cs"]
            /\ UNCHANGED <<flag, turn>>

Leave(p) == /\ pc[p] = "cs"
            /\ flag' = [flag EXCEPT ![p] = FALSE]
            /\ pc' = [pc EXCEPT ![p] = "done"]
            /\ UNCHANGED turn

Next == \E p \in {0, 1} : SetFlag(p) \/ GiveTurn(p) \/ Enter(p) \/ Leave(p)

Mutex == ~(pc[0] = "cs" /\ pc[1] = "cs")
====
