#!/usr/bin/env python3
"""Builds the benchmark suite (benchmarks/suite) from upstream TLA+ specification sources, with provenance.

Every source becomes benchmarks/suite/<id>/: the upstream files at their upstream paths below a root prefix, the
upstream licence files, PROVENANCE.json, and (written by hand, never by this script) ours/ for our configurations and
wrappers. A source whose licence is not clearly redistributable is "manifest-only": its PROVENANCE.json is committed,
its files are not; `obtain` fetches them into benchmarks/untracked/<id>/ (ignored by git) on demand.

  suite.py local --clone DIR --repo OWNER/REPO --commit SHA --id ID --root PREFIX [--paths P ...]
                 [--licence SPDX --licence-evidence TEXT] [--manifest-only] [--suite DIR]
      Copies the .tla and .cfg files under each path (default: the root) from a git clone checked out at the commit,
      plus manifest.json files under the paths (tlaplus/Examples metadata) and the licence files at the repository
      root and under the paths. Each file must equal the blob of the commit's tree (git ls-tree), and the clone's
      HEAD must be the commit. The clone is only read.

  suite.py fetch --plan PLAN.json --name NAME --id ID --root PREFIX [--exclude PREFIX ...]
                 [--licence SPDX --licence-evidence TEXT] [--manifest-only] [--suite DIR]
      Fetches the files of one source of a resolve.py plan from raw.githubusercontent.com at the pinned commit, with
      a generic client name; each file must match the plan's git blob hash.

  suite.py obtain --id ID [--suite DIR] [--untracked DIR]
      For a manifest-only source: fetches every file its PROVENANCE.json lists and checks the blob and sha256.

PROVENANCE.json: id, upstream URL, commit, root, licence (SPDX), licence evidence, committed (whether the files are
in the repository), origin (how our copy was made), date, total bytes, and per file its upstream path, bytes, git
blob and sha256.
"""

import argparse
import datetime
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import urllib.request

LICENCE = re.compile(r"^(LICEN[CS]E|COPYING|NOTICE)([._-].*)?$", re.I)
AGENT = "spec-fetch/1.0"
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))


def blob_sha(data):
    """Returns the git blob hash of the bytes."""
    return hashlib.sha1(b"blob %d\0" % len(data) + data).hexdigest()


def get(url):
    """Returns the bytes at a URL, retrying three times."""
    for attempt in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": AGENT}), timeout=60) as r:
                return r.read()
        except Exception:
            if attempt == 2:
                raise
            time.sleep(5)


def local_path(root, path):
    """Returns the path of an upstream file inside a source directory: below the root prefix, or the path itself
    for a file outside it (licence files at the repository root)."""
    return path[len(root):] if root and path.startswith(root) else path


def write_source(args, files, origin, commit, upstream):
    """Writes the files (upstream path -> bytes, already verified) and PROVENANCE.json of one source."""
    d = os.path.join(args.suite, args.id)
    os.makedirs(d, exist_ok=True)
    recs = []
    for path in sorted(files):
        data = files[path]
        if not args.manifest_only:
            p = os.path.join(d, local_path(args.root, path))
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "wb") as f:
                f.write(data)
        recs.append({"path": path, "bytes": len(data), "blob": blob_sha(data),
                     "sha256": hashlib.sha256(data).hexdigest()})
    prov = {"id": args.id, "upstream": "https://github.com/%s" % upstream, "commit": commit, "root": args.root,
            "licence": args.licence, "licenceEvidence": args.licence_evidence, "committed": not args.manifest_only,
            "origin": origin, "date": datetime.date.today().isoformat(),
            "bytes": sum(r["bytes"] for r in recs), "files": recs}
    with open(os.path.join(d, "PROVENANCE.json"), "w") as f:
        json.dump(prov, f, indent=1)
        f.write("\n")
    print("%s: %d files, %d bytes, %s, %s" % (args.id, len(recs), prov["bytes"], args.licence,
                                            "manifest only" if args.manifest_only else "committed"))


def cmd_local(args):
    """Copies a source from a clone at the pinned commit, verifying every file against the commit's tree."""
    git = lambda *a: subprocess.run(["git", "-C", args.clone] + list(a), capture_output=True, check=True).stdout
    head = git("rev-parse", "HEAD").decode().strip()
    if head != args.commit:
        sys.exit("%s: the clone is at %s, not %s" % (args.id, head, args.commit))
    tree = {}
    for line in git("ls-tree", "-r", "-z", args.commit).split(b"\0"):
        if line:
            meta, path = line.split(b"\t", 1)
            tree[path.decode()] = meta.split()[2].decode()
    paths = args.paths or [args.root]
    keep = {p for p in tree if any(p.startswith(q) for q in paths)
            and (p.endswith((".tla", ".cfg")) or os.path.basename(p) == "manifest.json"
                 or LICENCE.match(os.path.basename(p)))}
    keep |= {p for p in tree if "/" not in p and LICENCE.match(p)}
    files = {}
    for p in keep:
        with open(os.path.join(args.clone, p), "rb") as f:
            data = f.read()
        if blob_sha(data) != tree[p]:
            sys.exit("%s: %s differs from the blob of %s" % (args.id, p, args.commit))
        files[p] = data
    write_source(args, files, "copy of a clone at the pinned commit; every file equals the commit's git blob",
                 args.commit, args.repo)


def cmd_fetch(args):
    """Fetches one source of a resolve plan, verifying every file's git blob hash."""
    with open(args.plan) as f:
        src = next(s for s in json.load(f)["sources"] if s["name"] == args.name)
    files = {}
    for fl in src["files"]:
        if any(fl["path"].startswith(x) for x in args.exclude):
            continue
        data = get("https://raw.githubusercontent.com/%s/%s/%s" % (src["repo"], src["commit"], fl["path"]))
        if blob_sha(data) != fl["blob"]:
            sys.exit("%s: git blob mismatch for %s" % (args.id, fl["path"]))
        files[fl["path"]] = data
    write_source(args, files, "fetched from raw.githubusercontent.com at the pinned commit; every file equals "
                 "its git blob", src["commit"], src["repo"])


def cmd_obtain(args):
    """Fetches the files of a manifest-only source into the untracked directory, checking blob and sha256."""
    with open(os.path.join(args.suite, args.id, "PROVENANCE.json")) as f:
        prov = json.load(f)
    repo = prov["upstream"][len("https://github.com/"):]
    for r in prov["files"]:
        data = get("https://raw.githubusercontent.com/%s/%s/%s" % (repo, prov["commit"], r["path"]))
        if blob_sha(data) != r["blob"] or hashlib.sha256(data).hexdigest() != r["sha256"]:
            sys.exit("%s: %s does not match its provenance" % (args.id, r["path"]))
        p = os.path.join(args.untracked, args.id, local_path(prov["root"], r["path"]))
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "wb") as f:
            f.write(data)
    print("%s: %d files obtained" % (args.id, len(prov["files"])))


def main():
    """Parses the subcommand and runs it."""
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name in ("local", "fetch"):
        s = sub.add_parser(name)
        s.add_argument("--id", required=True)
        s.add_argument("--root", default="")
        s.add_argument("--licence", required=True)
        s.add_argument("--licence-evidence", default="")
        s.add_argument("--manifest-only", action="store_true")
        s.add_argument("--suite", default=os.path.join(REPO, "benchmarks", "suite"))
    sub.choices["local"].add_argument("--clone", required=True)
    sub.choices["local"].add_argument("--repo", required=True)
    sub.choices["local"].add_argument("--commit", required=True)
    sub.choices["local"].add_argument("--paths", nargs="*")
    sub.choices["fetch"].add_argument("--plan", required=True)
    sub.choices["fetch"].add_argument("--name", required=True)
    sub.choices["fetch"].add_argument("--exclude", nargs="*", default=[])
    o = sub.add_parser("obtain")
    o.add_argument("--id", required=True)
    o.add_argument("--suite", default=os.path.join(REPO, "benchmarks", "suite"))
    o.add_argument("--untracked", default=os.path.join(REPO, "benchmarks", "untracked"))
    args = ap.parse_args()
    {"local": cmd_local, "fetch": cmd_fetch, "obtain": cmd_obtain}[args.cmd](args)


if __name__ == "__main__":
    main()
