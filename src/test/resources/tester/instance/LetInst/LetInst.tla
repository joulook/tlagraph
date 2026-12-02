---- MODULE LetInst ----
\* Instantiates M inside LET, with different renamings in different actions.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3

Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0
U0 == k0 = 0 /\ k0' = 1 /\ LET L == INSTANCE M WITH x <- y, y <- x, w <- w, f <- g, S <- T IN L!Sw /\ UNCHANGED <<w, f, g, S, T, k1, k2, k3>>
U1 == k1 = 0 /\ k1' = 1 /\ LET L == INSTANCE M WITH x <- y, y <- x, w <- w, f <- g, S <- T IN L!Ex /\ UNCHANGED <<x, y, w, f, S, T, k0, k2, k3>>
U2 == k2 = 0 /\ k2' = 1 /\ LET L == INSTANCE M WITH x <- w, y <- x, w <- y, f <- f, S <- T IN L!Wi /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k3>>
U3 == k3 = 0 /\ k3' = 1 /\ x' = x + 1 /\ x < 2 /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2>>
Next == U0 \/ U1 \/ U2 \/ U3
Inv == x # 2
====
