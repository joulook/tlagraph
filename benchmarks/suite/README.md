# TLA+ benchmark suite

Published TLA+ specifications of distributed protocols, storage and transaction systems, and classic concurrent
algorithms, collected to evaluate TLAgraph against other model checkers. Upstream specifications are unmodified files
at pinned commits; configurations written by us are kept apart in `ours/` directories.

## Layout

- `<source>/`: one directory per upstream source.
  - The upstream `.tla` and `.cfg` files, at their upstream paths below the source's root prefix.
  - The upstream licence and notice files.
  - `PROVENANCE.json`. It records the upstream repository, the pinned commit, the root prefix, the licence (SPDX)
    with its evidence, and how our copy was made. Per file it lists the upstream path, bytes, git blob and sha256.
- `<source>/ours/`: configurations and wrapper modules written by us. They are kept apart from the upstream files,
  each with a comment stating the bounds chosen and why.
- `MANIFEST.tsv`: one row per configuration, with these columns:
  - source, module and configuration;
  - whether the configuration is upstream or ours;
  - the textual characteristics of the specification (see `bench/census/characteristics.py`);
  - the funnel status and its reason.

## Licences

A source is committed only under a clear redistributable licence (MIT, Apache-2.0, BSD, CC-BY, UPL-1.0), and its licence
file or header travels with it. Three tlaplus/Examples directories carry their own licence:
- `byihive`: Apache-2.0;
- `SDP_Verification`: MIT;
- `KeyValueStore`: BSD-2-Clause, for `ClientCentric.tla`.

`GermanProtocol` derives from Murphi sources, so its upstream README asks users to review the upstream licence as well.

Two sources state their licence only in file headers, and their provenance records this:
- `raft-ongaro`: CC-BY-4.0, with attribution to Diego Ongaro in `raft.tla`;
- `kafka-gustafson`: the Apache License 2.0 header in every module.

The other sources keep only their `PROVENANCE.json` in the repository:

| source | licence |
|---|---|
| `mongodb` | SSPL-1.0 |
| `cockroachdb` | CockroachDB Software License |
| `canonical-raft` | CC BY-NC-SA 4.0 |
| `omnipaxos` | none stated |
| `caspaxos` | none stated |
| `scylladb` | ScyllaDB Software License Agreement (source-available) |

To fetch them into the ignored directory `benchmarks/untracked/<source>/`, run:

    python3 bench/collection/suite.py obtain --id <source>

It downloads every file at the pinned commit and checks it against the recorded hashes.

## Manifest and funnel

Each configuration passes through a funnel:
1. The pinned TLC must parse it and run it.
2. It must be finite, or a bounded configuration of ours must exist.
3. TLAgraph's gate must admit it.

`MANIFEST.tsv` records, for every configuration, how far it has come through the funnel. Every root module without
a configuration also gets a row. The status values are:

| status | meaning |
|---|---|
| `admitted` | the gate admits the configuration |
| `refused` | the gate refuses it; the reason column names the first rejecting construct |
| `TLC rejects` | the pinned TLC does not run it; the reason column gives its first error |
| `too large` | TLC does not finish it within the funnel's time limit |
| `no safety check` | it checks no invariant and no deadlock |
| `needs configuration` | there is no finite configuration upstream; one of ours is still to be written |
| `pending` | it has not yet been through the funnel |
| `configuration ours, not yet run` | as `pending`, for a configuration of ours |

The funnel is in progress, so the statuses are a snapshot of 2026-12-11.

## Tools

- `bench/collection/resolve.py`: pins a source's commit and lists its files from repository metadata.
- `bench/collection/suite.py`: builds a source directory and its provenance, and obtains manifest-only sources.
- `bench/collection/view.py`: arranges the suite in the layout of tlaplus/Examples.
- `bench/collection/manifest.py`: writes `MANIFEST.tsv`.
- `bench/census/characteristics.py`: the textual characteristics.

## Not included

| work | reason |
|---|---|
| Cornus (PVLDB 16(2), 2022) | specification printed in the paper; the artifact repository has no TLA+ file |
| NOPaxos (OSDI 2016) | specification in a technical-report appendix; not released as files |
| TAPIR / Inconsistent Replication (SOSP 2015, TOCS 2018) | specification in a technical report; not released as files |
| "Token Coherence" (arXiv 2603.15183) | the printed specification is not released; the later repository version is included as `agent-coherence` |
| arXiv 2606.17182 | TLA+ sources claimed; none released |
| AgentRFC (arXiv 2603.23801) | no artifact released |
| AgentThread (arXiv 2606.28690) | no artifact released |

## External references: test suites of TLA+ tools

Tool test suites are not part of this suite. A specification from one of them enters `MANIFEST.tsv` only when an
evaluation needs it, with its upstream path and commit.

| repository | commit | directory | `.tla` files |
|---|---|---|---:|
| https://github.com/tlaplus/tlaplus | `40a7882d69f4` | `tlatools/org.lamport.tlatools/test-model` | 685 |
| https://github.com/apalache-mc/apalache | `78b8e72c982b` | `test/tla` | 304 |
| https://github.com/tlaplus/tlapm | `e4d66f48707f` | (whole repository) | 502 |
| https://github.com/soasme/manyan | `b850a88885fb` | (whole repository) | 1,847 |
| this repository | | `src/test/resources/specs` | 107 |
