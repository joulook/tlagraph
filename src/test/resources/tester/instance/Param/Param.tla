---- MODULE Param ----
\* A parameterized instance of M used with six different argument lists.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3, k4, k5
P(a, b, F, U) == INSTANCE M WITH x <- a, y <- b, w <- w, f <- F, S <- U
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0 /\ k4 = 0 /\ k5 = 0
U0 == k0 = 0 /\ k0' = 1 /\ P(y, x, g, T)!Sw /\ UNCHANGED <<w, f, g, S, T, k1, k2, k3, k4, k5>>
U1 == k1 = 0 /\ k1' = 1 /\ P(x, y, f, S)!Fr /\ UNCHANGED <<w, f, g, S, T, k0, k2, k3, k4, k5>>
U2 == k2 = 0 /\ k2' = 1 /\ P(y, x, f, T)!Ex /\ UNCHANGED <<x, y, w, g, S, T, k0, k1, k3, k4, k5>>
U3 == k3 = 0 /\ k3' = 1 /\ P(w, x, g, S)!Un /\ UNCHANGED <<x, y, w, f, g, T, k0, k1, k2, k4, k5>>
U4 == k4 = 0 /\ k4' = 1 /\ P(x, w, g, T)!Wi /\ UNCHANGED <<x, y, f, g, S, T, k0, k1, k2, k3, k5>>
U5 == k5 = 0 /\ k5' = 1 /\ P(y, y, f, S)!Ip /\ UNCHANGED <<x, y, w, g, S, T, k0, k1, k2, k3, k4>>
Next == U0 \/ U1 \/ U2 \/ U3 \/ U4 \/ U5
Inv == ~(S = {1, 0})
====
