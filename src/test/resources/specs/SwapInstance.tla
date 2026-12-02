---- MODULE SwapInstance ----
EXTENDS Naturals
VARIABLES x,y,p
I == INSTANCE SwapBase WITH x <- y, y <- x
Init == x=0 /\ y=1 /\ p=0
Next == p=0 /\ I!Swap /\ p'=1
Inv == x=0
====
