---- MODULE PMixedSplit ----
\* PMixed with one set per type of message and no filter: with finer cells it must have the numbers of PMixed with
\* filters.
EXTENDS Naturals, FiniteSets
VARIABLES reqs, reps, cancels, served, cancelled, tally
C == {1, 2}
Init == reqs = {} /\ reps = {} /\ cancels = {} /\ served = {} /\ cancelled = FALSE /\ tally = 0
Req(i) == [type |-> "req", id |-> i] \notin reqs /\ reqs' = reqs \cup {[type |-> "req", id |-> i]}
          /\ UNCHANGED <<reps, cancels, served, cancelled, tally>>
Serve(i) == i \notin served /\ (\E m \in reqs : m.id = i)
            /\ (\A m \in cancels : m.id # i)
            /\ served' = served \cup {i} /\ reps' = reps \cup {[type |-> "rep", id |-> i]}
            /\ UNCHANGED <<reqs, cancels, cancelled, tally>>
Cancel(i) == ~ cancelled /\ cancelled' = TRUE /\ cancels' = cancels \cup {[type |-> "cancel", id |-> i]}
             /\ UNCHANGED <<reqs, reps, served, tally>>
Tally == tally = 0 /\ tally' = Cardinality({m \in reps : TRUE}) + 1 /\ UNCHANGED <<reqs, reps, cancels, served, cancelled>>
Next == \E i \in C : Req(i) \/ Serve(i) \/ Cancel(i) \/ Tally
====
