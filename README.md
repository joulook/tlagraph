# tlagraph

A model checker for core TLA+ that enumerates execution graphs instead of states. It takes a specification and
a configuration as TLC takes them, with no annotations, and evaluates actions with TLC's own evaluator.

Status: research prototype. Two engines exist and agree with a reference enumeration on the models tested;
neither is the reduced search the project is after (see "What is missing").

## What is here

| Package | Content |
|---|---|
| `tlagraph.core` | Token systems: `Token`, `Step` (read map, write map, successor), the contract `TokenSystem` |
| `tlagraph.explore` | `AppendExplorer`: the append-only exploration, every consistent graph once, no table of visited graphs. `ReferenceExplorer`: all runs, for tests. `RunGraph`: the graph of a run. `FootprintCheck`: the contract tried on the reachable states |
| `tlagraph.rules` | Rule systems over integer cells and the 21 models of the suite |
| `tlagraph.tlc`, `tlc2.tool.impl.RecordingTool` | The token system of a TLA+ specification: TLC's evaluator with a state class that records what an action reads, writes and frames |
| `tlagraph.lock` | The lock engine: every token (or action instance) a thread of locked sections; the program explored by JMC's TruSt, with an enumeration of the program's graphs that uses no exploration |
| `tlagraph.trust` | A TruSt exploration of tlagraph's own (Algorithm 1 of the TruSt paper, sequential consistency, threads as pure functions), with lock acquisitions treated as in GenMC; it runs the program of locked sections in both forms |

The append-only exploration is a transcription of the functions `nodes`, `acceptB`, `stepTops` of
`Mazurkiewicz/Tla/Enum.lean`, whose theorem `enumC_spec` says that it lists every consistent graph exactly once.
The numbers of the suite are those of `Mazurkiewicz/Tla/Suite.lean`.

## Build

Java 17 and Maven. Two dependencies are local builds, pinned by commit:

- TLC: `tla2tools.jar` built from tlaplus commit `40a7882`, as `org.lamport:tla2tools:2026.11.28-40a7882`;
- JMC: the core jar built from JMC commit `c0806023`, as `org.mpi_sws.jmc:jmc-core:0.1.2-c0806023`.

`scripts/install-deps.sh` installs both into the local Maven repository. Then `mvn test`.

## Use

    mvn -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
    java -cp target/classes:$(cat target/cp.txt) tlagraph.Main Spec.tla [Spec.cfg] --bound N \
        [--reference] [--footprints N] [--steps] [--runs] [--cells fine [--witnesses]]

`--bound` is the greatest length of a run; a longer run stops the exploration. The result is printed as
`key=value` lines after a line `tlagraph:`. Exit status: 0 nothing found, 12 an invariant is violated, 11 a
deadlock, 10 a false assumption, 2 the bound was exceeded, 3 the specification uses something refused, 30 a check
asked for with `--reference` or `--footprints` failed. One process handles one specification (TLC keeps global
tables).

    java -cp target/classes:$(cat target/cp.txt) tlagraph.lock.LockMain (--suite NAME | Spec.tla) --bound N \
        [--global] [--lock-sets-from-states] [--fine-cells [--witnesses]]

runs the lock engine and compares its projections with the reference enumeration.

## How a TLA+ action becomes an event

- A cell is a state variable.
- With `--cells fine` a variable that is a function with a domain that stays the same has one cell for every
  point, and a variable that is a set has one cell for the presence of every element. `f[e]` and `r.fld` read
  one point, `DOMAIN f` reads nothing, `e \in S` reads one element, `f' = [f EXCEPT ![k] = v]` writes the points
  it names, `S' = S \cup T` and `S' = S \ T` the elements of `T`. Every other use reads the whole variable (for
  a set: its elements and, as a family, the absence of all others), every other assignment writes it whole. A
  finer write is used only if the two values of the variable differ exactly as it says. Only the variable
  written directly counts: not a definition, a LET or a parameter that stands for it, and nothing inside an
  instantiated module (there a declared variable stands for what the instantiation gives it). Two-phase commit
  with two resource managers: 98 complete graphs with variables as cells, 17 with finer cells, 56 states
  either way.
- With `--witnesses` (and finer cells), an existential over a set variable in an action, `\E x \in S : ...`,
  reads the presence of its witness only, and the witness is part of the token. This changes what a token is
  (two witnesses with the same effect are two tokens), so the number of graphs can go up as well as down, and
  a count with it is not comparable with one without.
- TLC splits the next-state relation into action instances. A token is an action instance together with the
  values it writes (and, with `--witnesses`, its witnesses).
- The read map of a step is every variable TLC looks up on the current state (or on a copy of it kept by a lazy
  value) from the start of the evaluation of the action instance until the successor is produced and completely
  evaluated. Lookups made by TLC's treatment of `UNCHANGED x`, and of `x' = x`, are frames, not reads; inside
  `ENABLED` they are reads (TLC keeps the successor of an `ENABLED` in a state whose lookups cannot be
  recorded). The write map is every variable assigned and not framed. A step that changes nothing is no event.
- The footprints are checked, with `--footprints N`, on reachable states only; that the evaluator's lookups are
  all the reads is tested against TLC's own state counts, not proved.
- Values and states are identified by a canonical text (`tlagraph.tlc.Canon`), not by TLC's printed form.

Refused: state and action constraints, symmetry, VIEW, temporal properties, properties on steps or initial
states, postconditions, TLC's action composition, and operators that are not functions of the variables
(`TLCGet`, `TLCSet`, `RandomElement`, `ToString`, the module `Randomization`, Java overrides outside the standard modules).
The scan for these operators is a safeguard, not a proof.

## The lock engine

For every token a thread; for every cell a shared location and a lock. A thread repeats: take the locks of its
lock set in the order of the cell names; read the cells; if the token has a step at the values read, write its
write map and release; otherwise release and stop with `assume(false)` ("release before block"). JMC's TruSt,
unmodified, explores this program; every execution is projected to its successful sections, which is a run of
the specification. A projection need not be a maximal run: a token that was refused does not try again, so some
executions end early; every maximal run is the projection of some execution.

What is checked, per model, by `LockMain`: every projection is a consistent graph; every complete graph is a
projection; and JMC runs exactly the graphs of the program of sections, each once, where these graphs are
enumerated without JMC (`SerialSchedules`). This holds on the models tested (the suite except the two-phase
commit models, and a few specifications); it is a measurement, not a proof about JMC.

- Two ways to build the program. For a specification: one thread per action instance, the lock set is the
  variables that occur in the text of the action (frames apart), and TLC evaluates the action in the section; no
  state is visited beforehand; an action instance with more than one successor at a state is refused. For a model
  of the suite, and with `--lock-sets-from-states`: one thread per token that takes a step at some reachable
  state, the lock set is the union of its footprints over the reachable states. These are the smallest lock sets
  under the policy "an exclusive lock for every cell a section reads or writes", not a lower bound for every
  sound encoding.
- JMC names a location by a hash; the program gives every cell and lock a number chosen so that these hashes
  differ (otherwise two cells could become one location).
- A thread releases its locks **before** it blocks. With `assume` inside the locked section, the thread blocks
  holding its locks and the threads waiting for them wait for ever; JMC at the pinned commit does not end such
  an execution (`src/test/java/tlagraph/lock/HoldAndBlock.java` shows it).

### The exploration inside tlagraph

    java -cp target/classes:$(cat target/cp.txt) tlagraph.lock.LockMain (--suite NAME | Spec.tla) --bound N \
        --native [--hold] [--global] [--plain]

`--native` explores the program of sections with `tlagraph.trust` instead of JMC. Without `--hold` the program is
"release before block" (the one JMC runs); with `--hold` it is "hold and block": a thread whose section has no
step stops while it holds its locks, as in "lock; reads; assume(guard); writes; unlock". `--plain` turns off the
three treatments of lock acquisitions (then the exploration is the paper's algorithm on locks that give up, and
the executions in which a thread gave up on a lock released later are left out).

The treatments, as in GenMC: an acquisition is not attempted while the lock is held, and is attempted for real
when nothing else can run (this is what makes "hold and block" complete); an acquisition reads "held" only from
the newest write; a lock read that a revisit makes read "held" is removed and its thread waits. With the last one
the revisiting write is marked so that no later revisit removes it; this mark is not GenMC's and has no proof.
What is checked, on the suite and on random systems: the graphs reported are exactly those of the program
(enumerated without exploration), each once.

`--await` is an experiment: a section that has no step leaves no events. Every result is a maximal run of the
specification, and on the suite the results are exactly the complete graphs up to the order of sections that
share a lock; but a graph can be reported twice, and on two known random systems one is missing. Not to be used
as evidence for a count.

## What is missing

- A reduced search: the append-only exploration visits every consistent graph, which is exponential for
  independent tokens (2^N for N independent writers, one complete graph).
- Finer cells for records inside functions, sequences that grow, and quantifiers over a set (they read the
  whole set). The lock engine takes finer cells with `--fine-cells`, with the cells and the lock sets from the
  reachable states only.
- Choices inside an action as data nondeterminism (the lock engine refuses an action instance with more than
  one successor at a state).
- A proof for the treatments of lock acquisitions in `tlagraph.trust`, and a complete form of the await
  experiment.
- The exploration of `tlagraph.trust` copies a graph at every step: memory grows with the square of the length
  of a run.

Licence: Apache License 2.0, see `LICENSE`.
