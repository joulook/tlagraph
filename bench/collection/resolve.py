#!/usr/bin/env python3
"""Resolves a list of upstream TLA+ specification sources into a pinned fetch plan, from repository metadata only.

  resolve.py SOURCES.json > PLAN.json

SOURCES.json: [{"name": ..., "repo": "owner/repo", "paths": ["dir/", ...] (prefixes; [""] = whole tree),
"ref": optional branch or commit}]. For each source, using the GitHub API through the `gh` command (no file content
is downloaded): the commit of the ref (default branch if absent) is pinned; the git tree at that commit is listed
(for a tree too large to list at once, the root and each prefix's subtree);
the plan keeps every blob under a prefix whose name ends in .tla or .cfg, plus licence files (LICENSE*, LICENCE*,
COPYING*, NOTICE*) at the repository root and README* files in the directories of kept specification files. The
repository's licence is read from the API's licence detection (SPDX id). Each plan entry lists files with their path,
size and git blob sha, and the total bytes.
"""

import argparse
import json
import os
import re
import subprocess
import sys

LICENCE = re.compile(r"^(LICEN[CS]E|COPYING|NOTICE)([._-].*)?$", re.I)


def gh(path):
    """Returns the parsed JSON of a GitHub API GET, or None on an error."""
    r = subprocess.run(["gh", "api", path], capture_output=True, text=True)
    return json.loads(r.stdout) if r.returncode == 0 else None


def resolve(src):
    """Returns the plan entry of one source."""
    repo = src["repo"]
    meta = gh("repos/%s" % repo)
    if meta is None:
        return {"name": src["name"], "repo": repo, "error": "repository not found"}
    ref = src.get("ref") or meta["default_branch"]
    commit = gh("repos/%s/commits/%s" % (repo, ref))
    sha = commit["sha"]
    tree = gh("repos/%s/git/trees/%s?recursive=1" % (repo, commit["commit"]["tree"]["sha"]))
    blobs = [t for t in tree["tree"] if t["type"] == "blob"]
    if tree.get("truncated"):
        # too large to list at once: the root's blobs, then each prefix's subtree, listed recursively
        top = gh("repos/%s/git/trees/%s" % (repo, commit["commit"]["tree"]["sha"]))
        blobs = [t for t in top["tree"] if t["type"] == "blob"]
        for pre in src["paths"]:
            sub, node = pre.strip("/"), commit["commit"]["tree"]["sha"]
            for part in sub.split("/") if sub else []:
                node = next(t["sha"] for t in gh("repos/%s/git/trees/%s" % (repo, node))["tree"]
                            if t["path"] == part and t["type"] == "tree")
            st = gh("repos/%s/git/trees/%s?recursive=1" % (repo, node))
            blobs += [dict(t, path=(sub + "/" if sub else "") + t["path"]) for t in st["tree"] if t["type"] == "blob"]
        tree = dict(tree, truncated=st.get("truncated", False))
    keep = [t for t in blobs if any(t["path"].startswith(p) for p in src["paths"])
            and t["path"].endswith((".tla", ".cfg"))]
    dirs = {os.path.dirname(t["path"]) for t in keep}
    extra = [t for t in blobs if ("/" not in t["path"] and LICENCE.match(t["path"]))
             or (os.path.dirname(t["path"]) in dirs and os.path.basename(t["path"]).upper().startswith("README"))]
    files = sorted({t["path"]: t for t in keep + extra}.values(), key=lambda t: t["path"])
    lic = gh("repos/%s/license" % repo)
    return {"name": src["name"], "repo": repo, "ref": ref, "commit": sha,
            "commit_date": commit["commit"]["committer"]["date"], "truncated": tree.get("truncated", False),
            "licence": (lic or {}).get("license", {}).get("spdx_id") or "unknown",
            "files": [{"path": t["path"], "size": t["size"], "blob": t["sha"]} for t in files],
            "bytes": sum(t["size"] for t in files)}


def main():
    """Reads the sources and prints the plan with its total."""
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("sources", help="the sources file (JSON list)")
    args = ap.parse_args()
    with open(args.sources) as f:
        sources = json.load(f)
    plan = [resolve(s) for s in sources]
    json.dump({"sources": plan, "bytes": sum(p.get("bytes", 0) for p in plan)}, sys.stdout, indent=1)
    print()


if __name__ == "__main__":
    main()
