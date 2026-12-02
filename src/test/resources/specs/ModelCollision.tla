---- MODULE ModelCollision ----
\* A model value named TRUE is not the boolean.
EXTENDS TLCExt
VARIABLE x
MV == TLCModelValue("TRUE")
Init == x = MV
Next == x' = TRUE
Safe == x = MV
====
