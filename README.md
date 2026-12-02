# TLAgraph

TLAgraph is a model checker for TLA+ based on dynamic partial-order reduction (DPOR). It reads a specification
and its configuration the way TLC does, with no annotations, and explores execution graphs (partial orders of
actions) instead of interleavings: runs that differ only in the order of independent actions are explored once.

It checks invariants and deadlock. It is a research prototype.

## Example

```tla
---- MODULE Counters ----
EXTENDS Naturals
VARIABLES x, y

Init == x = 0 /\ y = 0
IncX == x < 2 /\ x' = x + 1 /\ UNCHANGED y
IncY == y < 2 /\ y' = y + 1 /\ UNCHANGED x
Next == IncX \/ IncY

Bounded == x + y <= 4
====
```

The two actions never touch the same variable. The specification has 9 states and 6 maximal interleavings, and
one execution graph:

```
$ java -cp target/classes:$(cat target/cp.txt) tlagraph.Main examples/Counters.tla --bound 10
...
states=9
completeGraphs=1
invariantViolations=0
```

On two-phase commit with two resource managers (`src/test/resources/specs/Commit2.tla`, 56 states) TLAgraph
explores 98 complete graphs with one cell per variable and 17 with `--cells fine`.

On single-decree Paxos with two acceptors and two ballots (`src/test/resources/specs/Synod.tla`, 81 states),
where all messages are in one set, it explores 664 complete graphs with one cell per variable, 520 with
`--cells fine` and 62 with `--cells fine --filters`.

## Requirements

- Java 17 and Maven.
- [TLC](https://github.com/tlaplus/tlaplus) (`tla2tools.jar`) and the core jar of
  [JMC](https://github.com/mpi-sws-rse/jmc), installed in the local Maven repository under the versions named in
  `pom.xml`: `scripts/install-deps.sh <tla2tools.jar> <tlc-version> <jmc-core.jar> <jmc-version>`.

## Build

```
mvn test
mvn -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
```

## Usage

```
java -cp target/classes:$(cat target/cp.txt) tlagraph.Main Spec.tla [Spec.cfg] --bound N [options]
```

`--bound N` is the greatest length of a run. The result is printed as `key=value` lines after the line
`tlagraph:`.

| Option | Effect |
|---|---|
| `--cells fine` | One cell per point of a function and per element of a set, instead of one per variable. `f[e]`, `r.fld`, `e \in S`, `[f EXCEPT ![k] = v]`, `S \cup T` and `S \ T` then touch only the points and elements they name. |
| `--witnesses` | With `--cells fine`: `\E x \in S : ...` over a set variable depends on its witness only. The witness becomes part of the action's identity, so graph counts with and without this option are not comparable. |
| `--filters` | With `--cells fine`: in `\E m \in S : G /\ R`, `{m \in S : G /\ R}` and `\A m \in S : G => R`, where `S` is a set variable written directly, `m` a single identifier and `G` a leading conjunction of comparisons `m.f = literal` (string, number or Boolean), the quantifier or constructor reads only the elements of `S` that it cannot show to fail `G`: an element without the field, or with a model value or a value of another kind there, counts as read. What `R` and the rest of the action read and write is recorded as usual. Not applied inside `ENABLED` or under a prime; with `--witnesses`, an existential that produces successors keeps its treatment by witness. |
| `--filters-report` | Print the filters found in the text of the specification. |
| `--reference` | Also enumerate all runs and compare the two sets of graphs. |
| `--footprints N` | Check on up to N reachable states that every action depends only on what was recorded as read. |
| `--steps`, `--runs` | Print the steps at the initial states, or one run per complete graph. |

Exit status: 0 nothing found, 12 invariant violated, 11 deadlock, 10 false assumption, 2 bound exceeded,
3 unsupported construct, 30 a requested check failed.

### Lock-based exploration

```
java -cp target/classes:$(cat target/cp.txt) tlagraph.lock.LockMain Spec.tla --bound N --native [--hold]
```

Encodes every action as a critical section (take the locks of the cells it uses, read, test the guard, write,
release) and explores the resulting program with the TruSt algorithm [1], either the implementation in
`tlagraph.trust` (`--native`) or JMC's. With `--hold`, a section whose guard fails blocks while holding its locks.

## Limitations

- Safety only: no temporal properties, no fairness.
- Not supported, and refused with an error: state and action constraints, symmetry sets, `VIEW`, action
  composition, and operators whose value is not a function of the state (`RandomElement`, `TLCGet`, ...).
- `--cells fine` does not refine accesses inside instantiated modules, quantifiers over a whole set (other than
  with `--witnesses` and `--filters`), or sequences that change length; these are treated as accesses to the
  whole variable.
- TLC's cache for operator arguments and `LET` definitions is disabled, so each use is evaluated again; deeply
  nested definitions that are used more than once can be slow.
- The values of a state are stored in one representation: a set as an explicit enumeration, a non-empty function
  on `1..n` as a tuple, any other function with an explicit domain. TLC's result can depend on the class in which
  it holds a value, so full compatibility with TLC's evaluation is not claimed. The known differences: a
  specification that TLC checks only because it holds a set lazily (for example a set of records or of functions,
  a union, a difference) and never asks for an element whose condition cannot be evaluated may stop here with
  that evaluation error. Some evaluations on which TLC stops because of the class of a value succeed here, for
  example a tuple of bound identifiers, as in `\E <<a, b>> \in S`, over a function on `1..n` that TLC does not
  hold as a tuple; a record compared with a function whose domain holds an untyped model value; `EXCEPT` on a
  tuple, a record or a function on an interval with an untyped model value as argument, or on the empty tuple
  with an argument that is no integer. Conversely, a non-empty function on `1..n` that TLC holds with an explicit
  domain can be compared there with a function of the same size whose domain holds an untyped model value, and is
  an error here: in `=`, `#`, `\in`, `\subseteq`, as an argument, inside another value, or in one set with it. An
  evaluation error ends the run with a non-zero exit status and no result.
- Soundness of the recorded dependencies rests on testing against TLC's state counts and on the
  `--footprints` check, not on a proof.

## How it works

- `tlagraph.core`, `tlagraph.explore`: steps with read and write maps, the graph of a run, and the exploration,
  which visits every execution graph once without storing visited graphs.
- `tlagraph.tlc`: runs TLC's evaluator on a state class that records what each action reads, writes and leaves
  unchanged.
- `tlagraph.lock`, `tlagraph.trust`: the lock encoding and the TruSt exploration.

## References

[1] Michalis Kokologiannakis, Iason Marmanis, Vladimir Gladstein, and Viktor Vafeiadis. "Truly stateless, optimal
dynamic partial order reduction." Proceedings of the ACM on Programming Languages 6, no. POPL (2022).

[2] Leslie Lamport. "Specifying Systems: The TLA+ Language and Tools for Hardware and Software Engineers."
Addison-Wesley, 2002.

## License

Apache License 2.0
