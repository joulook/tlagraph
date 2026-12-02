---- MODULE ExprCross ----
\* Instantiates MR with crossed names and w replaced by an operator applied to a set.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3
Cardinality2(Z) == IF Z = {} THEN 0 ELSE 1
R == INSTANCE MR WITH x <- y, y <- x, f <- g, S <- T, w <- Cardinality2(S)
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0
U0 == k0 = 0 /\ k0' = 1 /\ R!Rd /\ UNCHANGED <<x, y, w, f, S, T, k1, k2, k3>>
U1 == k1 = 0 /\ k1' = 1 /\ R!Rs /\ UNCHANGED <<x, w, f, g, S, T, k0, k2, k3>>
U2 == k2 = 0 /\ k2' = 1 /\ R!Rx /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k3>>
U3 == k3 = 0 /\ k3' = 1 /\ S' = S \ {1} /\ UNCHANGED <<x, y, w, f, g, T, k0, k1, k2>>
Next == U0 \/ U1 \/ U2 \/ U3
Inv == g[3] # 0
====
