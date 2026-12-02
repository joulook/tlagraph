---- MODULE PMixed ----
\* Clients send requests, a server answers a request when an existential conjunct finds it and a guarded universal
\* quantifier finds no cancellation for it, a tally counts the answers with a set constructor. Tests the three
\* constructs together against PMixedSplit.
EXTENDS Naturals, FiniteSets
VARIABLES msgs, served, cancelled, tally
C == {1, 2}
Init == msgs = {} /\ served = {} /\ cancelled = FALSE /\ tally = 0
Req(i) == [type |-> "req", id |-> i] \notin msgs /\ msgs' = msgs \cup {[type |-> "req", id |-> i]}
          /\ UNCHANGED <<served, cancelled, tally>>
Serve(i) == i \notin served /\ (\E m \in msgs : m.type = "req" /\ m.id = i)
            /\ (\A m \in msgs : m.type = "cancel" => m.id # i)
            /\ served' = served \cup {i} /\ msgs' = msgs \cup {[type |-> "rep", id |-> i]}
            /\ UNCHANGED <<cancelled, tally>>
Cancel(i) == ~ cancelled /\ cancelled' = TRUE /\ msgs' = msgs \cup {[type |-> "cancel", id |-> i]}
             /\ UNCHANGED <<served, tally>>
Tally == tally = 0 /\ tally' = Cardinality({m \in msgs : m.type = "rep"}) + 1 /\ UNCHANGED <<msgs, served, cancelled>>
Next == \E i \in C : Req(i) \/ Serve(i) \/ Cancel(i) \/ Tally
====
