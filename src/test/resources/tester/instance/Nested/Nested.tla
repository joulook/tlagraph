---- MODULE Nested ----
\* Instantiates M3, which itself instantiates M with crossed names, with a second renaming.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3
N == INSTANCE M3 WITH x <- w, y <- x, w <- y, f <- g, S <- T
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0
U0 == k0 = 0 /\ k0' = 1 /\ N!Sw3 /\ UNCHANGED <<y, f, g, S, T, k1, k2, k3>>
U1 == k1 = 0 /\ k1' = 1 /\ N!Ex3 /\ UNCHANGED <<x, y, w, f, S, T, k0, k2, k3>>
U2 == k2 = 0 /\ k2' = 1 /\ N!Ip3 /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k3>>
U3 == k3 = 0 /\ k3' = 1 /\ y' = x /\ x' = y /\ UNCHANGED <<w, f, g, S, T, k0, k1, k2>>
Next == U0 \/ U1 \/ U2 \/ U3
Inv == w # 0
====
