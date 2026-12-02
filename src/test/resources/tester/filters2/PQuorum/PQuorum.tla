---- MODULE PQuorum ----
\* Acceptors send an acknowledgement or a refusal into one set of messages, a beacon sends heartbeats, a leader
\* commits on two acknowledgements counted with a set constructor and aborts on a refusal. The invariant, which TLC
\* finds violated, says that no refusal follows a commit. Tests filtered set constructors against PQuorumSplit.
EXTENDS Naturals, FiniteSets
VARIABLES msgs, sent, decision, beats
A == {1, 2, 3}
Init == msgs = {} /\ sent = [a \in A |-> FALSE] /\ decision = "none" /\ beats = 0
Ack(a) == ~ sent[a] /\ sent' = [sent EXCEPT ![a] = TRUE] /\ msgs' = msgs \cup {[type |-> "ack", src |-> a]}
          /\ UNCHANGED <<decision, beats>>
Nack(a) == ~ sent[a] /\ sent' = [sent EXCEPT ![a] = TRUE] /\ msgs' = msgs \cup {[type |-> "nack", src |-> a]}
           /\ UNCHANGED <<decision, beats>>
Beat == beats < 2 /\ beats' = beats + 1 /\ msgs' = msgs \cup {[type |-> "hb", src |-> beats]}
        /\ UNCHANGED <<sent, decision>>
Commit == decision = "none" /\ Cardinality({m \in msgs : m.type = "ack"}) >= 2 /\ decision' = "commit"
          /\ UNCHANGED <<msgs, sent, beats>>
Abort == decision = "none" /\ {m \in msgs : m.type = "nack"} # {} /\ decision' = "abort"
         /\ UNCHANGED <<msgs, sent, beats>>
Next == (\E a \in A : Ack(a) \/ Nack(a)) \/ Beat \/ Commit \/ Abort
NoLateRefusal == ~ (decision = "commit" /\ \E m \in msgs : m.type = "nack")
====
