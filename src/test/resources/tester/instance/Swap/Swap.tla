---- MODULE Swap ----
\* Instantiates M with crossed names: x <- y, y <- x, f <- g, S <- T.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k6, k7, k8
I == INSTANCE M WITH x <- y, y <- x, w <- w, f <- g, S <- T
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0 /\ k4 = 0 /\ k5 = 0 /\ k6 = 0 /\ k7 = 0 /\ k8 = 0
U0 == k0 = 0 /\ k0' = 1 /\ I!Sw /\ UNCHANGED <<w, f, g, S, T, k1, k2, k3, k4, k5, k6, k7, k8>>
U1 == k1 = 0 /\ k1' = 1 /\ I!Fr /\ UNCHANGED <<w, f, g, S, T, k0, k2, k3, k4, k5, k6, k7, k8>>
U2 == k2 = 0 /\ k2' = 1 /\ I!Ex /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k3, k4, k5, k6, k7, k8>>
U3 == k3 = 0 /\ k3' = 1 /\ I!At /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k2, k4, k5, k6, k7, k8>>
U4 == k4 = 0 /\ k4' = 1 /\ I!Un /\ UNCHANGED <<x, y, w, f, g, S, k0, k1, k2, k3, k5, k6, k7, k8>>
U5 == k5 = 0 /\ k5' = 1 /\ I!Di /\ UNCHANGED <<x, y, w, f, g, S, k0, k1, k2, k3, k4, k6, k7, k8>>
U6 == k6 = 0 /\ k6' = 1 /\ I!Wi /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k7, k8>>
U7 == k7 = 0 /\ k7' = 1 /\ I!Uc /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k6, k8>>
U8 == k8 = 0 /\ k8' = 1 /\ I!Ip /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k2, k3, k4, k5, k6, k7>>
Next == U0 \/ U1 \/ U2 \/ U3 \/ U4 \/ U5 \/ U6 \/ U7 \/ U8
Inv == ~(x = 1 /\ y = 0 /\ g[2] = 1)
====
