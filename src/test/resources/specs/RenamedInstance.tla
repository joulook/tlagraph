---- MODULE RenamedInstance ----
EXTENDS Naturals
VARIABLES a, b, f, g, k
I == INSTANCE RenamedBase WITH a <- b, b <- a, f <- g, g <- f
Init == a = {1} /\ b = {2} /\ f = <<0, 0>> /\ g = <<5, 0>> /\ k = 0
Next == \/ \E e \in 1..2 : I!Mv(e)
        \/ I!Ex \/ I!Pt \/ I!Wt
        \/ (k < 3 /\ a' = a \cup {2} /\ UNCHANGED <<b, f, g>> /\ k' = k + 1)
        \/ (k < 3 /\ f' = [f EXCEPT ![1] = 7] /\ UNCHANGED <<a, b, g>> /\ k' = k + 1)
Inv == ~(3 \in b /\ g[1] = 0)
====
