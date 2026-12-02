---- MODULE WitnessSubstitution ----
\* The set that Pick quantifies over is an expression substituted by the instantiation, not a set
\* variable. Grow changes the only element of that expression, so P depends on all of S; one order of
\* P and Grow violates Inv.
EXTENDS Naturals, FiniteSets
VARIABLES S,p
I == INSTANCE ChooseBase WITH S <- {Cardinality(S)}, p <- p
Init == S={1} /\ p=0
P == p=0 /\ I!Pick /\ UNCHANGED S
Grow == S'=S \cup {3} /\ UNCHANGED p
Next == P \/ Grow
Inv == p # 2
====
