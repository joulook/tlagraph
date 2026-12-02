---- MODULE Commit2 ----
\* Two-phase commit: resource managers prepare or abort on their own; the transaction manager commits when all
\* are prepared, or aborts; the managers follow its decision. Messages are never removed.
CONSTANT RM
VARIABLES rm, tm, prepared, msgs

Init == /\ rm = [r \in RM |-> "working"]
        /\ tm = "init"
        /\ prepared = {}
        /\ msgs = {}

Prepare(r) == /\ rm[r] = "working"
              /\ rm' = [rm EXCEPT ![r] = "prepared"]
              /\ msgs' = msgs \cup {[type |-> "prepared", from |-> r]}
              /\ UNCHANGED <<tm, prepared>>

GiveUp(r) == /\ rm[r] = "working"
             /\ rm' = [rm EXCEPT ![r] = "aborted"]
             /\ UNCHANGED <<tm, prepared, msgs>>

Note(r) == /\ tm = "init"
           /\ [type |-> "prepared", from |-> r] \in msgs
           /\ prepared' = prepared \cup {r}
           /\ UNCHANGED <<rm, tm, msgs>>

Commit == /\ tm = "init"
          /\ prepared = RM
          /\ tm' = "committed"
          /\ msgs' = msgs \cup {[type |-> "commit"]}
          /\ UNCHANGED <<rm, prepared>>

Abort == /\ tm = "init"
         /\ tm' = "aborted"
         /\ msgs' = msgs \cup {[type |-> "abort"]}
         /\ UNCHANGED <<rm, prepared>>

Committed(r) == /\ [type |-> "commit"] \in msgs
                /\ rm' = [rm EXCEPT ![r] = "committed"]
                /\ UNCHANGED <<tm, prepared, msgs>>

Aborted(r) == /\ [type |-> "abort"] \in msgs
              /\ rm' = [rm EXCEPT ![r] = "aborted"]
              /\ UNCHANGED <<tm, prepared, msgs>>

Next == \/ Commit \/ Abort
        \/ \E r \in RM : Prepare(r) \/ GiveUp(r) \/ Note(r) \/ Committed(r) \/ Aborted(r)

Consistent == \A a, b \in RM : ~(rm[a] = "aborted" /\ rm[b] = "committed")
====
