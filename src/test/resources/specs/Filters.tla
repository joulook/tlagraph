---- MODULE Filters ----
\* Forms in which a filter of the shape m.f = c is, and is not, to be found. The actions only make the
\* specification complete; the test looks at what the text of each definition gives.
EXTENDS Naturals
CONSTANT C
VARIABLES S, x, tag

Ex1 == \E m \in S : m.t = "a" /\ m.n > x
Ex3 == \E m \in S : /\ m.t = "a"
                    /\ m.n = 1
                    /\ m.ok = TRUE
                    /\ m.n > x
ExNested == \E m \in S : (m.t = "a" /\ m.n = 2) /\ x = 0
ExNone == \E m \in S : m.n > x /\ m.t = "a"
ExOr == \E m \in S : m.t = "a" \/ x = 0
ExVar == \E m \in S : m.t = tag
ExConst == \E m \in S : m.n = C
ExParam(k) == \E m \in S : m.t = k
ExFlipped == \E m \in S : "a" = m.t
ExOther == \E m \in S : \E q \in S : m.t = "a" /\ q.n = 1
ExIndex == \E m \in S : m["t"] = "a"
ExNot == ~ \E m \in S : m.t = "b" /\ m.n = x
All1 == \A m \in S : m.t = "a" => m.n > x
All2 == \A m \in S : (m.t = "a" /\ m.n = 1) => x = 0
AllAnd == \A m \in S : m.t = "a" /\ m.n > x
AllPart == \A m \in S : (m.t = "a" /\ m.n > x) => x = 0
Set1 == {m \in S : m.t = "a" /\ m.n > x} = {}
SetNone == {m \in S : m.n > x} = {}
Let1 == LET T == {m \in S : m.t = "b"} IN \E q \in T : q.n = 1
Quoted1 == \E m \in S : m.t = "a\" and u = \"b"
Quoted2 == \E m \in S : m.t = "a" /\ m.u = "b"
Tuple == \E <<a, b>> \in S : a = 1
Two == \E m, q \in S : m.t = "a"

Init == S = {} /\ x = 0 /\ tag = "a"
Next == x = 0 /\ x' = 1 /\ UNCHANGED <<S, tag>>
====
