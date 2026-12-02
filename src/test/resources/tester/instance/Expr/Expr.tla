---- MODULE Expr ----
\* Instantiates MR with the declaration w replaced by the expression x + y.
\* Tests the state count and the invariant verdict against TLC in every cell mode, and the footprints.
EXTENDS Naturals
VARIABLES x, y, w, f, g, S, T, k0, k1, k2, k3, k4
R == INSTANCE MR WITH x <- x, y <- y, f <- f, S <- S, w <- x + y
Init == x = 0 /\ y = 1 /\ w = 2 /\ f = <<0, 0, 0>> /\ g = <<1, 1, 1>> /\ S = {1} /\ T = {2} /\ k0 = 0 /\ k1 = 0 /\ k2 = 0 /\ k3 = 0 /\ k4 = 0
U0 == k0 = 0 /\ k0' = 1 /\ R!Rd /\ UNCHANGED <<x, y, w, g, S, T, k1, k2, k3, k4>>
U1 == k1 = 0 /\ k1' = 1 /\ R!Rs /\ UNCHANGED <<y, w, f, g, S, T, k0, k2, k3, k4>>
U2 == k2 = 0 /\ k2' = 1 /\ R!Rx /\ UNCHANGED <<x, w, f, g, S, T, k0, k1, k3, k4>>
U3 == k3 = 0 /\ k3' = 1 /\ x' = x + 1 /\ x < 2 /\ UNCHANGED <<y, w, f, g, S, T, k0, k1, k2, k4>>
U4 == k4 = 0 /\ k4' = 1 /\ y' = 5 /\ UNCHANGED <<x, w, f, g, S, T, k0, k1, k2, k3>>
Next == U0 \/ U1 \/ U2 \/ U3 \/ U4
Inv == f[3] # 6
====
