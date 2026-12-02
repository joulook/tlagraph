---- MODULE FilterForalls ----
\* Universal quantifiers and constructors over a set variable at the edges of what is read through a filter.
\* U1: a guarded universal quantifier in a condition. U2: a guarded universal quantifier as a conjunct of the
\* action. U3: a universal quantifier that is a conjunction: it has no filter and reads the whole set. U4: a
\* constructor inside ENABLED and U5: a primed constructor: neither is evaluated on the current state, and both
\* read the whole set. Send adds a message of type "a" or "b"; Odd adds one whose type is a model value, which
\* the filter neither accepts nor rejects for the tool.
EXTENDS Naturals
CONSTANT mv
VARIABLES S, u1, u2, u3, u4, u5

Init == S = {} /\ u1 = 0 /\ u2 = 0 /\ u3 = 0 /\ u4 = 0 /\ u5 = 0

Send(t) == /\ [t |-> t, n |-> 1] \notin S
           /\ S' = S \cup {[t |-> t, n |-> 1]}
           /\ UNCHANGED <<u1, u2, u3, u4, u5>>

Odd == /\ [t |-> mv, n |-> 1] \notin S
       /\ S' = S \cup {[t |-> mv, n |-> 1]}
       /\ UNCHANGED <<u1, u2, u3, u4, u5>>

U1 == u1 = 0 /\ u1' = (IF \A m \in S : m.t = "b" => m.n > 5 THEN 1 ELSE 2) /\ UNCHANGED <<S, u2, u3, u4, u5>>
U2 == u2 = 0 /\ (\A m \in S : m.t = "b" => m.n > 5) /\ u2' = 1 /\ UNCHANGED <<S, u1, u3, u4, u5>>
U3 == u3 = 0 /\ u3' = (IF \A m \in S : m.t = "b" /\ m.n > 0 THEN 1 ELSE 2) /\ UNCHANGED <<S, u1, u2, u4, u5>>
U4 == u4 = 0 /\ u4' = (IF ENABLED (u5' = 9 /\ {m \in S : m.t = "b"} # {}) THEN 1 ELSE 2)
      /\ UNCHANGED <<S, u1, u2, u3, u5>>
U5 == /\ u5 = 0
      /\ [t |-> "c", n |-> 1] \notin S
      /\ S' = S \cup {[t |-> "c", n |-> 1]}
      /\ u5' = (IF {m \in S : m.t = "c"}' = {} THEN 1 ELSE 2)
      /\ UNCHANGED <<u1, u2, u3, u4>>

Next == Send("a") \/ Send("b") \/ Odd \/ U1 \/ U2 \/ U3 \/ U4 \/ U5
====
