---- MODULE PQuorumSplit ----
\* PQuorum with one set per type of message and no filter, and the same invariant: with finer cells it must have the
\* numbers of PQuorum with filters.
EXTENDS Naturals, FiniteSets
VARIABLES acks, nacks, hbs, sent, decision, beats
A == {1, 2, 3}
Init == acks = {} /\ nacks = {} /\ hbs = {} /\ sent = [a \in A |-> FALSE] /\ decision = "none" /\ beats = 0
Ack(a) == ~ sent[a] /\ sent' = [sent EXCEPT ![a] = TRUE] /\ acks' = acks \cup {[type |-> "ack", src |-> a]}
          /\ UNCHANGED <<nacks, hbs, decision, beats>>
Nack(a) == ~ sent[a] /\ sent' = [sent EXCEPT ![a] = TRUE] /\ nacks' = nacks \cup {[type |-> "nack", src |-> a]}
           /\ UNCHANGED <<acks, hbs, decision, beats>>
Beat == beats < 2 /\ beats' = beats + 1 /\ hbs' = hbs \cup {[type |-> "hb", src |-> beats]}
        /\ UNCHANGED <<acks, nacks, sent, decision>>
Commit == decision = "none" /\ Cardinality({m \in acks : TRUE}) >= 2 /\ decision' = "commit"
          /\ UNCHANGED <<acks, nacks, hbs, sent, beats>>
Abort == decision = "none" /\ {m \in nacks : TRUE} # {} /\ decision' = "abort"
         /\ UNCHANGED <<acks, nacks, hbs, sent, beats>>
Next == (\E a \in A : Ack(a) \/ Nack(a)) \/ Beat \/ Commit \/ Abort
NoLateRefusal == ~ (decision = "commit" /\ \E m \in nacks : TRUE)
====
