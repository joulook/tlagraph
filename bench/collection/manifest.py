#!/usr/bin/env python3
"""Writes benchmarks/suite/MANIFEST.tsv: one row per configuration of the suite, with its funnel status.

  manifest.py --view VIEW --census OUT [--examples-census OUT2 --examples-collection C] > MANIFEST.tsv

VIEW is a census view of the suite (view.py). OUT is a directory of census results of that view, one JSON record
per configuration in OUT/results/<entry>__<configuration>.json, with the funnel stages run ("stages", whose "scan"
stage has "class" "admitted" when the gate admits the configuration) and, for a dropped configuration, "drop" =
[stage, reason]. OUT2 holds results of the same form for the tlaplus/Examples collection at the commit the suite
pins, and C is that collection. Rows:
  - every configuration paired with a module: its census outcome;
  - every root module without a configuration, and every configuration not paired with a module: their status;
  - with --examples-census, every configuration of the tlaplus/Examples manifests: its census outcome.
Columns: source, module, configuration, origin (upstream or ours), characteristics (textual, see
bench/census/characteristics.py), status, reason. Status is one of
  admitted            TLAgraph's gate admits the configuration (the baseline queue measures it);
  refused             the gate refuses it; reason = the first rejecting construct;
  TLC rejects         the pinned TLC does not run the configuration; reason = its first error;
  too large           TLC does not finish the configuration within the census cap (with its symmetry set removed,
                      for a configuration that declares one);
  no safety check     the configuration checks no invariant and no deadlock;
  needs configuration no finite configuration upstream; reason = what is missing (ours to be written);
  unpaired            a configuration that names no module of its directory;
  pending             not yet through the funnel;
  configuration ours, not yet run
                      a configuration of ours not yet through the funnel.
"""

import argparse
import glob
import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "census"))
import characteristics as C  # noqa: E402

KEYS = ("K1g", "K1r", "K1c", "K2", "K3", "K6", "K7d", "K7p", "K8i", "K8l", "K8p")


def status(res):
    """Returns (status, reason) of one census result record."""
    st = res.get("stages", {})
    scan = st.get("scan", {})
    if scan.get("class") == "admitted":
        return "admitted", ""
    drop = res.get("drop") or ["?", ""]
    stage, reason = drop[0], (drop[1] if len(drop) > 1 else "")
    reason = str(reason).replace("\t", " ").replace("\n", " ")[:160]
    if stage == "scan":
        return "refused", reason
    if stage in ("tlc", "symmetry") and ("not finish" in reason or "timeout" in reason.lower()):
        return "too large", reason
    if stage == "safety":
        return "no safety check", reason
    return "TLC rejects", "%s: %s" % (stage, reason)


def tags(tla, cfg):
    """Returns the characteristic keys of a module with a configuration file (or none)."""
    text = open(cfg, errors="replace").read() if cfg and os.path.exists(cfg) else ""
    ch = C.characteristics(C.Spec(C.closure(tla), text))
    return " ".join(k for k in KEYS if k in ch)


def main():
    """Prints the manifest."""
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--view", required=True)
    ap.add_argument("--census", required=True)
    ap.add_argument("--examples-census")
    ap.add_argument("--examples-collection")
    args = ap.parse_args()
    print("\t".join(["source", "module", "configuration", "origin", "characteristics", "status", "reason"]))
    with open(os.path.join(args.view, "view.json")) as f:
        view = json.load(f)
    for e in view:
        edir = os.path.join(args.view, "specifications", e["entry"])
        sub = "" if e["dir"] == "." else e["dir"] + "/"
        for m, cfgs in e["models"].items():
            for c in cfgs:
                mid = "%s__%s" % (e["entry"], c)
                rp = os.path.join(args.census, "results", mid + ".json")
                ours = c + ".cfg" in e["ours"]
                st, why = status(json.load(open(rp))) if os.path.exists(rp) else \
                    ("configuration ours, not yet run", "") if ours else ("pending", "")
                print("\t".join([e["source"], sub + m + ".tla", sub + c + ".cfg", "ours" if ours else "upstream",
                                 tags(os.path.join(edir, m + ".tla"), os.path.join(edir, c + ".cfg")), st, why]))
        for r in e["rootsWithoutCfg"]:
            print("\t".join([e["source"], sub + r, "", "", tags(os.path.join(edir, r), None), "needs configuration",
                             "no TLC configuration upstream"]))
        if e.get("noModel"):
            print("\t".join([e["source"], sub, "", "", "", "needs configuration",
                             "no model: proof or library modules only"]))
        for c in e["unpairedCfg"]:
            print("\t".join([e["source"], "", sub + c, "upstream", "", "unpaired", "names no module of its directory"]))
    if args.examples_census:
        inv = json.load(open(os.path.join(args.examples_census, "inventory.json")))
        for en in inv["entries"]:
            for m in en["modules"]:
                for md in m["models"]:
                    mid = os.path.splitext(md["path"][len("specifications/"):])[0].replace("/", "__")
                    rp = os.path.join(args.examples_census, "results", mid + ".json")
                    st, why = ("pending", "") if not os.path.exists(rp) else status(json.load(open(rp)))
                    tla = os.path.join(args.examples_collection, m["path"])
                    cfg = os.path.join(args.examples_collection, md["path"])
                    print("\t".join(["tlaplus-examples", m["path"][len("specifications/"):],
                                     md["path"][len("specifications/"):], "upstream", tags(tla, cfg), st, why]))


if __name__ == "__main__":
    main()
