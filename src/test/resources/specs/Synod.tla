---- MODULE Synod ----
\* Single-decree Paxos with a set of messages that are never removed. An acceptor answers a message it finds
\* in the set; a proposer reads the answers of a quorum.
EXTENDS Naturals, FiniteSets
CONSTANTS Acceptor, Ballots, Value
VARIABLES maxBal, maxVBal, maxVal, msgs

Quorum == {Q \in SUBSET Acceptor : Cardinality(Q) * 2 > Cardinality(Acceptor)}

Init == /\ maxBal = [a \in Acceptor |-> 0]
        /\ maxVBal = [a \in Acceptor |-> 0]
        /\ maxVal = [a \in Acceptor |-> "none"]
        /\ msgs = {}

Phase1a(b) == /\ msgs' = msgs \cup {[type |-> "1a", bal |-> b]}
              /\ UNCHANGED <<maxBal, maxVBal, maxVal>>

Phase1b(a) == \E m \in msgs :
                /\ m.type = "1a"
                /\ m.bal > maxBal[a]
                /\ maxBal' = [maxBal EXCEPT ![a] = m.bal]
                /\ msgs' = msgs \cup {[type |-> "1b", acc |-> a, bal |-> m.bal,
                                       mbal |-> maxVBal[a], mval |-> maxVal[a]]}
                /\ UNCHANGED <<maxVBal, maxVal>>

Phase2a(b, v) ==
  /\ ~ \E m \in msgs : m.type = "2a" /\ m.bal = b
  /\ \E Q \in Quorum :
       LET Q1b == {m \in msgs : m.type = "1b" /\ m.acc \in Q /\ m.bal = b}
           Q1bv == {m \in Q1b : m.mbal > 0}
       IN  /\ \A a \in Q : \E m \in Q1b : m.acc = a
           /\ \/ Q1bv = {}
              \/ \E m \in Q1bv : m.mval = v /\ \A mm \in Q1bv : m.mbal >= mm.mbal
  /\ msgs' = msgs \cup {[type |-> "2a", bal |-> b, val |-> v]}
  /\ UNCHANGED <<maxBal, maxVBal, maxVal>>

Phase2b(a) == \E m \in msgs :
                /\ m.type = "2a"
                /\ m.bal >= maxBal[a]
                /\ m.bal > maxVBal[a]
                /\ maxBal' = [maxBal EXCEPT ![a] = m.bal]
                /\ maxVBal' = [maxVBal EXCEPT ![a] = m.bal]
                /\ maxVal' = [maxVal EXCEPT ![a] = m.val]
                /\ msgs' = msgs \cup {[type |-> "2b", acc |-> a, bal |-> m.bal, val |-> m.val]}

Next == \/ \E b \in Ballots : Phase1a(b) \/ \E v \in Value : Phase2a(b, v)
        \/ \E a \in Acceptor : Phase1b(a) \/ Phase2b(a)

Chosen(v) == \E b \in Ballots : \E Q \in Quorum :
               \A a \in Q : [type |-> "2b", acc |-> a, bal |-> b, val |-> v] \in msgs
Agreed == \A v, w \in Value : Chosen(v) /\ Chosen(w) => v = w
====
