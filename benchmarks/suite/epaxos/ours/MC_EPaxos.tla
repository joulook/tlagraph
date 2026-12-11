------------------------------ MODULE MC_EPaxos ------------------------------
(***************************************************************************)
(* Ours (not upstream): a finite model of EgalitarianPaxos for TLC.        *)
(* Upstream has no TLC configuration and states its properties as          *)
(* temporal formulas in a THEOREM. This wrapper fixes the quorum           *)
(* operators for three replicas and restates Consistency and               *)
(* Nontriviality as state invariants (the [] of each is checked by TLC as *)
(* an invariant). Finiteness comes from the upstream MaxBallot bound and   *)
(* the finite instance space Replicas \X 1..Cardinality(Commands).         *)
(* Results of each configuration: in its header.                          *)
(***************************************************************************)
EXTENDS EgalitarianPaxos

\* Upstream defines none == CHOOSE c : c \notin Commands, an unbounded CHOOSE that
\* TLC cannot evaluate; the configurations replace it by this model value.
CONSTANT NoneValue

\* Three replicas: slow quorums have 3 \div 2 + 1 = 2 members, fast quorums
\* 3 \div 2 + (3 \div 2 + 1) \div 2 = 2 members, each containing its replica
\* (the upstream ASSUMEs).
MCQuorums(r) == {Q \in SUBSET Replicas : r \in Q /\ Cardinality(Q) = 2}

\* Consistency without []: at most one command committed per instance.
ConsistencyInv == \A i \in Instances : Cardinality(committed[i]) <= 1

\* Nontriviality without []: only proposed commands (or none) are committed.
\* committed[i] holds tuples <<command, deps, seq>> (upstream TypeOK); upstream's
\* Nontriviality compares the whole tuple with a command and is violated by the
\* first commit (TLC, depth 4), so this invariant tests the command component.
NontrivialityInv == \A i \in Instances : \A C \in committed[i] : C[1] \in proposed \/ C[1] = none
=============================================================================
