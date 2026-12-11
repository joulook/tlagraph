#!/usr/bin/env python3
"""Builds a census view (the layout of tlaplus/Examples) of fetched sources, without writing the sources.

  view.py SRC VIEW [--ours DIR]

SRC holds one directory per source with its PROVENANCE.json, such as benchmarks/suite (suite.py); files of
manifest-only sources obtained into benchmarks/untracked are copied over their source directories first. For every directory D of a source that holds .tla files, the
view gets an entry VIEW/specifications/<source>__<D> holding copies of D's .tla and .cfg files, plus copies of the
modules they EXTEND or INSTANCE that live elsewhere in the same source (found by module name, only when unique), and
a generated manifest.json. Configurations in a source's ours/ directory are marked "configuration ours". With --ours, configurations and
wrapper modules written by us (DIR/<entry>/*.cfg|*.tla)
are copied in as well and marked "configuration ours" in the manifest.

Configurations in a directory without modules (e.g. models/, configs/) belong to the nearest ancestor directory that
has modules; they are copied in under their own name (prefixed with their subdirectory on a name clash).

Pairing a configuration X.cfg with a module: X.tla if present; else the longest module name that is a prefix of X;
else the only module defining the operator its SPECIFICATION (or INIT) names; else the only module of the entry that
no other module extends or instantiates, if there is exactly one; else the configuration is unpaired. Modules with no configuration are listed as root candidates when they declare variables (or are MC
wrappers) and no other module of the entry extends or instantiates them, proof modules not counted. An entry with no
model, root or unpaired configuration is marked noModel (proof or library modules only).

Writes VIEW/specifications/*/manifest.json and VIEW/view.json: per entry its paired models (marked upstream or ours),
unpaired configurations and root candidates without a configuration.
"""

import argparse
import glob
import json
import os
import re
import shutil


def strip(text):
    """Returns the text without (* *) and \\* comments."""
    text = re.sub(r"\(\*.*?\*\)", " ", text, flags=re.S)
    return re.sub(r"\\\*[^\n]*", " ", text)


def imports(path):
    """Returns the module names a module extends or instantiates."""
    with open(path, errors="replace") as f:
        t = strip(f.read())
    names = set()
    for m in re.finditer(r"\bEXTENDS\b([^\n]*)", t):
        names |= set(re.findall(r"[A-Za-z_]\w*", m.group(1)))
    return names | set(re.findall(r"\bINSTANCE\s+([A-Za-z_]\w*)", t))


def main():
    """Builds the view."""
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("src")
    ap.add_argument("view")
    ap.add_argument("--ours")
    args = ap.parse_args()
    report = []
    for src in sorted(glob.glob(os.path.join(args.src, "*", "PROVENANCE.json"))):
        sdir = os.path.dirname(src)
        sname = os.path.basename(sdir)
        alltla = [p for p in glob.glob(os.path.join(sdir, "**", "*.tla"), recursive=True) if os.path.isfile(p)]
        byname = {}
        for p in alltla:
            byname.setdefault(os.path.splitext(os.path.basename(p))[0], []).append(p)
        tladirs = {os.path.dirname(p) for p in alltla}
        adopt = {}
        for c in glob.glob(os.path.join(sdir, "**", "*.cfg"), recursive=True):
            d = os.path.dirname(c)
            if d in tladirs or not os.path.isfile(c):
                continue
            while d != sdir and d not in tladirs:
                d = os.path.dirname(d)
            if d in tladirs:
                adopt.setdefault(d, []).append(c)
        for d in sorted(tladirs):
            rel = os.path.relpath(d, sdir)
            entry = sname if rel == "." else sname + "__" + re.sub(r"[^A-Za-z0-9_.-]", "_", rel.replace("/", "_"))
            edir = os.path.join(args.view, "specifications", entry)
            shutil.rmtree(edir, ignore_errors=True)
            os.makedirs(edir)
            own = sorted(p for p in glob.glob(os.path.join(d, "*.tla")) + glob.glob(os.path.join(d, "*.cfg"))
                         if os.path.isfile(p))
            for p in own:
                shutil.copy2(p, edir)
            adopted = []
            for p in sorted(adopt.get(d, [])):
                name = os.path.basename(p)
                if os.path.exists(os.path.join(edir, name)):
                    name = re.sub(r"[^A-Za-z0-9_.-]", "_", os.path.relpath(os.path.dirname(p), d)) + "_" + name
                shutil.copy2(p, os.path.join(edir, name))
                adopted.append(os.path.relpath(p, sdir))
            # modules from elsewhere in the same source, transitively, when the name is unique there
            borrowed, todo = [], [p for p in own if p.endswith(".tla")]
            present = {os.path.splitext(os.path.basename(p))[0] for p in own if p.endswith(".tla")}
            while todo:
                for n in imports(todo.pop()):
                    if n not in present and len(byname.get(n, [])) == 1:
                        present.add(n)
                        shutil.copy2(byname[n][0], edir)
                        borrowed.append(os.path.relpath(byname[n][0], sdir))
                        todo.append(byname[n][0])
            # files under a source's ours/ directory are written by us
            ours = [os.path.basename(p) for p in own if p.endswith(".cfg")] if rel.split("/")[0] == "ours" else []
            if args.ours and os.path.isdir(os.path.join(args.ours, entry)):
                for p in sorted(glob.glob(os.path.join(args.ours, entry, "*"))):
                    if p.endswith((".tla", ".cfg")):
                        shutil.copy2(p, edir)
                        ours.append(os.path.basename(p))
            mods = sorted(os.path.splitext(os.path.basename(p))[0] for p in glob.glob(os.path.join(edir, "*.tla")))
            cfgs = sorted(os.path.splitext(os.path.basename(p))[0] for p in glob.glob(os.path.join(edir, "*.cfg")))
            pairs, unpaired = {}, []
            for c in cfgs:
                m = c if c in mods else max((x for x in mods if c.startswith(x)), key=len, default=None)
                if m is None:
                    unpaired.append(c + ".cfg")
                else:
                    pairs.setdefault(m, []).append(c)
            imported, texts = set(), {}
            for m in mods:
                with open(os.path.join(edir, m + ".tla"), errors="replace") as f:
                    texts[m] = strip(f.read())
                if not re.search(r"\b(THEOREM|LEMMA|PROOF)\b", texts[m]):  # proof modules do not make a root
                    imported |= imports(os.path.join(edir, m + ".tla"))
            still = []
            for c in unpaired:
                with open(os.path.join(edir, c), errors="replace") as f:
                    m = re.search(r"(?m)^\s*(?:SPECIFICATION|INIT)\s+([A-Za-z_]\w*)", strip(f.read()))
                owners = [x for x in mods if m and re.search(r"(?m)^\s*%s\s*==" % m.group(1), texts[x])]
                if len(owners) == 1:
                    pairs.setdefault(owners[0], []).append(c[:-4])
                else:
                    still.append(c)
            unpaired = still
            top = [m for m in mods if m not in imported]
            if unpaired and len(top) == 1:
                pairs.setdefault(top[0], []).extend(c[:-4] for c in unpaired)
                unpaired = []
            roots = [m + ".tla" for m in mods if m not in pairs and m not in imported
                     and (re.search(r"(?m)^\s*VARIABLES?\b", texts[m]) or m.startswith("MC"))]
            base = "specifications/%s/" % entry
            man = {"sources": [], "authors": [], "tags": [], "modules": [
                {"path": base + m + ".tla",
                 "features": ["pluscal"] if "--algorithm" in open(os.path.join(edir, m + ".tla"), errors="replace").read() else [],
                 "models": [{"path": base + c + ".cfg", "mode": "exhaustive search", "result": "unknown",
                             "origin": "ours" if c + ".cfg" in ours else "upstream"} for c in pairs[m]]}
                for m in sorted(pairs)]}
            with open(os.path.join(edir, "manifest.json"), "w") as f:
                json.dump(man, f, indent=1)
            report.append({"entry": entry, "source": sname, "dir": rel, "modules": len(mods), "borrowed": borrowed,
                           "models": {m: pairs[m] for m in sorted(pairs)}, "ours": ours,
                           "unpairedCfg": unpaired, "rootsWithoutCfg": roots, "adoptedCfg": adopted,
                           "noModel": not pairs and not roots and not unpaired})
    with open(os.path.join(args.view, "view.json"), "w") as f:
        json.dump(report, f, indent=1)
    for r in report:
        print("%-55s mods=%-3d models=%-3d ours=%-2d unpaired=%-2d roots-without-cfg=%s" % (
            r["entry"][:55], r["modules"], sum(len(v) for v in r["models"].values()), len(r["ours"]),
            len(r["unpairedCfg"]), ",".join(r["rootsWithoutCfg"])[:120]))


if __name__ == "__main__":
    main()
