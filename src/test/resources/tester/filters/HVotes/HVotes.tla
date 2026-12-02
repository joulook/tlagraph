---- MODULE HVotes ----
\* Voters send votes into one set of messages, a collector decides once all have voted, learners read the decision
\* from the set. Tests a protocol in which every reader of the set filters by the type of message: the votes become
\* independent of the learners.
EXTENDS Naturals
CONSTANT N
VARIABLES msgs, voted, decided, learned
V == 1..N
Init == msgs = {} /\ voted = [i \in V |-> FALSE] /\ decided = "none" /\ learned = [i \in V |-> "none"]
Vote(i, b) == /\ ~ voted[i]
              /\ voted' = [voted EXCEPT ![i] = TRUE]
              /\ msgs' = msgs \cup {[type |-> "vote", src |-> i, yes |-> b]}
              /\ UNCHANGED <<decided, learned>>
Decide == /\ decided = "none"
          /\ \A i \in V : voted[i]
          /\ decided' = IF \E m \in msgs : m.type = "vote" /\ m.yes = FALSE THEN "abort" ELSE "commit"
          /\ msgs' = msgs \cup {[type |-> "decide", src |-> 0, yes |-> decided' = "commit"]}
          /\ UNCHANGED <<voted, learned>>
Learn(i) == /\ learned[i] = "none"
            /\ learned' = [learned EXCEPT ![i] = IF \E m \in msgs : m.type = "decide" /\ m.yes = TRUE THEN "commit"
                                                 ELSE IF \E m \in msgs : m.type = "decide" /\ m.yes = FALSE THEN "abort"
                                                 ELSE "unknown"]
            /\ UNCHANGED <<msgs, voted, decided>>
Next == (\E i \in V, b \in BOOLEAN : Vote(i, b)) \/ Decide \/ (\E i \in V : Learn(i))
Agree == \A i, j \in V : learned[i] \in {"commit", "abort"} /\ learned[j] \in {"commit", "abort"} => learned[i] = learned[j]
====
