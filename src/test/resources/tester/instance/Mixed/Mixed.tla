---- MODULE Mixed ----
\* Actions of an instance with crossed names mixed with actions of this module on the same variables.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k6, k7
I == INSTANCE M WITH x <- y, y <- x, w <- w, f <- g, S <- T
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0 /\ k4 = 0 /\ k5 = 0 /\ k6 = 0 /\ k7 = 0
U0 == k0 = 0 /\ k0' = 1 /\ I!Sw /\ UNCHANGED <<w, f, g, S, T, k1, k2, k3, k4, k5, k6, k7>>
U1 == k1 = 0 /\ k1' = 1 /\ x' = y /\ y' = x /\ UNCHANGED <<w, f, g, S, T, k0, k2, k3, k4, k5, k6, k7>>
U2 == k2 = 0 /\ k2' = 1 /\ I!Ex /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k3, k4, k5, k6, k7>>
U3 == k3 = 0 /\ k3' = 1 /\ g' = [g EXCEPT ![1] = w] /\ UNCHANGED <<x, y, w, f, S, T, k0, k1, k2, k4, k5, k6, k7>>
U4 == k4 = 0 /\ k4' = 1 /\ I!Un /\ UNCHANGED <<x, y, w, f, g, S, k0, k1, k2, k3, k5, k6, k7>>
U5 == k5 = 0 /\ k5' = 1 /\ T' = T \cup {y} /\ UNCHANGED <<x, y, w, f, g, S, k0, k1, k2, k3, k4, k6, k7>>
U6 == k6 = 0 /\ k6' = 1 /\ I!Wi /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k7>>
U7 == k7 = 0 /\ k7' = 1 /\ \E e \in T : x' = e /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2, k3, k4, k5, k6>>
Next == U0 \/ U1 \/ U2 \/ U3 \/ U4 \/ U5 \/ U6 \/ U7
Inv == x # 2
====
