---- MODULE FilterOracle ----
\* Filters (Q...) and elements (E...) for a comparison of the filter's membership function with TLC's own
\* evaluation of the filter on each element. The specification itself does nothing.
EXTENDS Naturals, TLC
CONSTANT mv
VARIABLES S, done

Init == S = {} /\ done = FALSE
Next == ~done /\ done' = TRUE /\ UNCHANGED S

QType == \E m \in S : m.t = "a"
QTypeNum == \E m \in S : m.t = "a" /\ m.n = 1
QNumType == \E m \in S : m.n = 1 /\ m.t = "a"
QBool == \E m \in S : m.ok = TRUE
QThree == \E m \in S : m.t = "b" /\ m.ok = FALSE /\ m.n = 0
QQuote == \E m \in S : m.t = "x\"y"

E01 == [t |-> "a", n |-> 1]
E02 == [t |-> "a", n |-> 2]
E03 == [t |-> "b", n |-> 1]
E04 == [t |-> "b", n |-> 0, ok |-> FALSE]
E05 == [t |-> "b", n |-> 0, ok |-> TRUE]
E06 == [t |-> "a"]
E07 == [n |-> 1]
E08 == [ok |-> TRUE]
E09 == [ok |-> FALSE, t |-> "a", n |-> 1]
E10 == [t |-> 1, n |-> "a"]
E11 == [t |-> "a", n |-> TRUE]
E12 == [t |-> mv, n |-> 1]
E13 == [t |-> "a", n |-> mv]
E14 == [t |-> {"a"}, n |-> 1]
E15 == [t |-> <<"a">>, n |-> 1]
E16 == [t |-> [t |-> "a"], n |-> 1]
E17 == [t |-> "x\"y"]
E18 == [t |-> "x"]
E19 == [k \in {"t", "n"} |-> IF k = "t" THEN "a" ELSE 1]
E20 == [k \in {"t", "n"} |-> IF k = "t" THEN "b" ELSE 1]
E21 == ("t" :> "a") @@ ("n" :> 1)
E22 == ("t" :> "b") @@ ("n" :> 2)
E23 == 7
E24 == "a"
E25 == <<"a", 1>>
E26 == {"a"}
E27 == mv
E28 == [k \in {1, 2} |-> "a"]
E29 == TRUE
E30 == [t |-> "a", n |-> 1, extra |-> {x \in 1..3 : x > 1}]
====
