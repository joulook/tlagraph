---- MODULE M3 ----
EXTENDS Naturals
VARIABLES x, y, w, f, S
K == INSTANCE M WITH x <- y, y <- x, w <- w, f <- f, S <- S
Sw3 == K!Sw
Ex3 == K!Ex
Ip3 == K!Ip
====
