---- MODULE M3 ----
\* Helper module: instantiates M with x and y crossed and defines actions through that instance.
\* Not used by ExprCross; present so that the modules of this family are the same in every directory.
EXTENDS Naturals
VARIABLES x, y, w, f, S
K == INSTANCE M WITH x <- y, y <- x, w <- w, f <- f, S <- S
Sw3 == K!Sw
Ex3 == K!Ex
Ip3 == K!Ip
====
