---- MODULE SynodSplit ----
\* Single-decree Paxos as Synod.tla, with one set of messages for every type of message.
EXTENDS Naturals, FiniteSets
CONSTANTS Acceptor, Ballots, Value
VARIABLES maxBal, maxVBal, maxVal, m1a, m1b, m2a, m2b

Quorum == {Q \in SUBSET Acceptor : Cardinality(Q) * 2 > Cardinality(Acceptor)}

Init == /\ maxBal = [a \in Acceptor |-> 0]
        /\ maxVBal = [a \in Acceptor |-> 0]
        /\ maxVal = [a \in Acceptor |-> "none"]
        /\ m1a = {} /\ m1b = {} /\ m2a = {} /\ m2b = {}

Phase1a(b) == /\ m1a' = m1a \cup {b}
              /\ UNCHANGED <<maxBal, maxVBal, maxVal, m1b, m2a, m2b>>

Phase1b(a) == \E b \in m1a :
                /\ b > maxBal[a]
                /\ maxBal' = [maxBal EXCEPT ![a] = b]
                /\ m1b' = m1b \cup {[acc |-> a, bal |-> b, mbal |-> maxVBal[a], mval |-> maxVal[a]]}
                /\ UNCHANGED <<maxVBal, maxVal, m1a, m2a, m2b>>

Phase2a(b, v) ==
  /\ ~ \E m \in m2a : m.bal = b
  /\ \E Q \in Quorum :
       LET Q1b == {m \in m1b : m.acc \in Q /\ m.bal = b}
           Q1bv == {m \in Q1b : m.mbal > 0}
       IN  /\ \A a \in Q : \E m \in Q1b : m.acc = a
           /\ \/ Q1bv = {}
              \/ \E m \in Q1bv : m.mval = v /\ \A mm \in Q1bv : m.mbal >= mm.mbal
  /\ m2a' = m2a \cup {[bal |-> b, val |-> v]}
  /\ UNCHANGED <<maxBal, maxVBal, maxVal, m1a, m1b, m2b>>

Phase2b(a) == \E m \in m2a :
                /\ m.bal >= maxBal[a]
                /\ m.bal > maxVBal[a]
                /\ maxBal' = [maxBal EXCEPT ![a] = m.bal]
                /\ maxVBal' = [maxVBal EXCEPT ![a] = m.bal]
                /\ maxVal' = [maxVal EXCEPT ![a] = m.val]
                /\ m2b' = m2b \cup {[acc |-> a, bal |-> m.bal, val |-> m.val]}
                /\ UNCHANGED <<m1a, m1b, m2a>>

Next == \/ \E b \in Ballots : Phase1a(b) \/ \E v \in Value : Phase2a(b, v)
        \/ \E a \in Acceptor : Phase1b(a) \/ Phase2b(a)

Chosen(v) == \E b \in Ballots : \E Q \in Quorum :
               \A a \in Q : [acc |-> a, bal |-> b, val |-> v] \in m2b
Agreed == \A v, w \in Value : Chosen(v) /\ Chosen(w) => v = w
====
