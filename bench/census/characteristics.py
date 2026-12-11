#!/usr/bin/env python3
"""Characteristic census: which textual characteristics each specification has, with one witness line each.

  characteristics.py --census OUT [--extra DIR ...] > table.md

Reads, for every configuration of a census output directory (its inventory and results; the census's admission is
recorded beside each row), the text of the root module and of every module of the entry's directory it extends or
instantiates (transitively); with --extra, also every .tla file under each DIR (with the .cfg of the same name if
present). Comments are blanked (line numbers kept). Nothing is evaluated: these are textual patterns, coarse by
design, each stated here so that a reader can check a count against its witness line.

  K1  a set-, bag- or sequence-valued variable updated and read element by element:
      K1g grow-only message set: v' = v \\cup ... or [v EXCEPT ![i] = @ \\cup ...] (a function of sets), never a
          difference, and an element test (e \\in v, e \\in v[i], \\E e \\in v);
      K1r set with removal: v' = v \\ ... or [v EXCEPT ![i] = @ \\ ...] (set difference: a backslash followed by
          blank space or a brace) together with an element test or an addition;
      K1c bag or sequence used as a channel (also a bag kept as a function to counts: m \\in DOMAIN v, a count
          update [v EXCEPT ![m] = @ + 1], and a domain extension v @@ (m :> 1) or DOMAIN v \\cup {m}): Append/Tail/Head/SubSeq on v (also inside EXCEPT on a function of
          sequences, @), or bag operators (+) (-) BagAdd/BagRemove on v.
  K2  an aggregate guard over such a variable or over a function's range: \\A x \\in v :, Cardinality(v ...),
      ... \\subseteq v, v \\subseteq ..., v = <capitalised name> (set equality with a constant set), \\E Q \\in Quorum,
      or \\A p \\in S : f[p] (= | # | \\in) ... for a function variable f.
  K3  an action waiting for a message another process produces: \\E m \\in v : over a K1 variable v, a record or
      tuple literal tested for membership in v ([..] \\in v, <<..>> \\in v), or a non-empty test of a channel
      (v # <<>>, Len(v) > 0, v[..] # <<>>).
  K6  converging updates: a variable updated with Min/Max (or a user-defined min/max), or a variable whose name
      says distance or level (dist, depth, level, round) assigned a smaller or larger value, or @ - 1 decrements.
  K7  symmetry: K7d a SYMMETRY in the configuration or Permutations( in the text; K7p identical processes: the
      next-state relation quantifies a process identity, \\E p \\in S : A(p), over a constant set.
  K8  representation features of the adapter: K8i an unnamed INSTANCE in the root module (TLC keeps such a
      next-state relation as one action); K8l LET-bound EXCEPT (LET g == [f EXCEPT ...]); K8p PlusCal (an
      algorithm block or a translation, or a variable pc).

Updates written through an operator defined with parameters (v' = Op(args), e.g. Raft's
messages' = WithMessage(m, messages)) are also read once with Op's body substituted: one level, no recursion; the
witness then names the call line and the operator.

Output: one Markdown row per specification with Y and the witness (file:line) per characteristic, then the totals
of each characteristic and of the most frequent combinations.
"""

import argparse
import collections
import glob
import json
import os
import re

STD = {"Naturals", "Integers", "Reals", "Sequences", "FiniteSets", "Bags", "TLC", "TLCExt", "TLAPS", "Randomization",
       "RealTime", "Json", "IOUtils", "Functions", "SequencesExt", "FiniteSetsExt", "Apalache", "Variants", "Folds",
       "BagsExt", "Graphs", "Relation", "Toolbox", "Bitwise", "DyadicRationals", "Combinatorics", "CSV", "SVG",
       "UndirectedGraphs", "VectorClocks", "Statistics", "_TLCTrace", "TransitiveClosure"}


def blank_comments(text):
    """Returns the text with comments replaced by spaces, newlines kept, so that line numbers stay valid."""
    out, i, depth = [], 0, 0
    while i < len(text):
        if text.startswith("(*", i):
            depth += 1
            out.append("  ")
            i += 2
        elif depth and text.startswith("*)", i):
            depth -= 1
            out.append("  ")
            i += 2
        elif depth:
            out.append("\n" if text[i] == "\n" else " ")
            i += 1
        elif text.startswith("\\*", i):
            j = text.find("\n", i)
            j = len(text) if j < 0 else j
            out.append(" " * (j - i))
            i = j
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


def closure(path):
    """Returns the files of the module at path and of the modules of its directory it extends or instantiates."""
    seen, todo, d = [], [path], os.path.dirname(path)
    while todo:
        p = todo.pop()
        if p in seen or not os.path.isfile(p):
            continue
        seen.append(p)
        with open(p, errors="replace") as f:
            t = blank_comments(f.read())
        names = set()
        for m in re.finditer(r"\bEXTENDS\b([^\n]*)", t):
            names |= set(re.findall(r"[A-Za-z_][A-Za-z0-9_]*", m.group(1)))
        names |= set(re.findall(r"\bINSTANCE\s+([A-Za-z_][A-Za-z0-9_]*)", t))
        for n in names - STD:
            todo.append(os.path.join(d, n + ".tla"))
    return seen


def line_of(text, pos):
    """Returns the 1-based line number of a position."""
    return text.count("\n", 0, pos) + 1


class Spec:
    """The text of one specification (its module files, comments blanked) and the search over it."""

    def __init__(self, files, cfg_text):
        """Reads the files and the configuration text."""
        self.files = []
        for p in files:
            with open(p, errors="replace") as f:
                self.files.append((p, blank_comments(f.read())))
        self.cfg = blank_comments(cfg_text or "")
        self.vars = set()
        for _, t in self.files:
            # A declaration is a comma-separated list of identifiers; blanked comments are only blank space.
            for m in re.finditer(r"\bVARIABLES?\b\s*((?:[A-Za-z_]\w*\s*,\s*)*[A-Za-z_]\w*)", t):
                self.vars |= set(re.findall(r"[A-Za-z_]\w*", m.group(1)))
        self.synth = self.expand_once()

    def definitions(self):
        """Returns {name: (parameters, body)} of the operators defined with parameters in the files."""
        head = re.compile(r"(?m)^[ \t]*(?:LOCAL\s+)?([A-Za-z_]\w*)\s*(\(([^()]*)\))?\s*==")
        defs = {}
        for _, t in self.files:
            heads = list(head.finditer(t))
            for i, m in enumerate(heads):
                if m.group(2) is None:
                    continue
                end = heads[i + 1].start() if i + 1 < len(heads) else len(t)
                stop = re.search(r"(?m)^={4,}", t[m.end():end])
                body = t[m.end():m.end() + stop.start()] if stop else t[m.end():end]
                params = [x.strip() for x in m.group(3).split(",") if x.strip()]
                defs.setdefault(m.group(1), (params, body))
        return defs

    def expand_once(self):
        """Returns [(witness, text)]: each update v' = Op(args) of a variable v through an operator defined with
        parameters, rewritten as v' = <Op's body with the arguments substituted>; one level, no recursion."""
        defs, out = self.definitions(), []
        call = re.compile(r"\b([A-Za-z_]\w*)'\s*=\s*([A-Za-z_]\w*)\(")
        for p, t in self.files:
            for m in call.finditer(t):
                v, op = m.group(1), m.group(2)
                if v not in self.vars or op not in defs:
                    continue
                args, depth, cur, i = [], 1, "", m.end()
                while i < len(t) and depth:
                    c = t[i]
                    depth += (c in "([{") - (c in ")]}")
                    if depth == 1 and c == ",":
                        args.append(cur.strip()); cur = ""
                    elif depth:
                        cur += c
                    i += 1
                args.append(cur.strip())
                params, body = defs[op]
                if len(args) != len(params):
                    continue
                sub = {a: (b if re.fullmatch(r"[A-Za-z_]\w*", b) else "(" + b + ")") for a, b in zip(params, args)}
                if sub:
                    body = re.sub(r"\b(%s)\b" % "|".join(map(re.escape, sub)), lambda x: sub[x.group(1)], body)
                out.append(("%s:%d (via %s)" % (os.path.basename(p), line_of(t, m.start()), op),
                            "%s' = %s" % (v, body)))
        return out

    def find(self, pattern, flags=0):
        """Returns 'file:line' of the first match of a regular expression in the specification, then in the
        one-level expansions of updates through operators (witness 'file:line (via Op)'), or None."""
        rx = re.compile(pattern, flags)
        for p, t in self.files:
            m = rx.search(t)
            if m:
                return "%s:%d" % (os.path.basename(p), line_of(t, m.start()))
        for w, t in self.synth:
            if rx.search(t):
                return w
        return None


def characteristics(spec):
    """Returns {characteristic: witness} for the characteristics the specification has."""
    out = {}
    k1 = {}
    for v in sorted(spec.vars):
        V = re.escape(v)
        # Set difference is a backslash followed by blank space or a brace; \cup, \in etc. are not.
        grow = spec.find(r"\b%s'\s*=\s*%s\s*(\\cup|\\union)" % (V, V)) or \
            spec.find(r"\b%s'\s*=\s*\{?[^\n]*\}\s*(\\cup|\\union)\s*%s\b" % (V, V)) or \
            spec.find(r"\[\s*%s\s+EXCEPT\s*![^=]*=\s*@\s*(\\cup|\\union)" % V)
        remove = spec.find(r"\b%s'\s*=\s*%s\s*\\(?=[ \t{\n])" % (V, V)) or \
            spec.find(r"\[\s*%s\s+EXCEPT\s*![^=]*=\s*@\s*\\(?=[ \t{])" % V)
        chan = spec.find(r"\b%s'\s*=\s*(Append|Tail|SubSeq)\(\s*%s\b" % (V, V)) or \
            spec.find(r"\b%s'\s*=\s*\[\s*%s\s+EXCEPT\s*!\[[^\]]*\]\s*=\s*(Append|Tail|SubSeq)\(\s*@" % (V, V)) or \
            spec.find(r"\bHead\(\s*%s\b" % V) or spec.find(r"\b%s'\s*=\s*%s\s*\((\+|-)\)" % (V, V)) or \
            spec.find(r"\b(BagAdd|BagRemove)\(\s*%s\b" % V)
        member = spec.find(r"(\\in|\\notin)\s+(DOMAIN\s+)?%s\b(?!')" % V)  # also v[i], a function of sets
        # A bag kept as a function from messages to counts: DOMAIN v membership, a count update, and an extension of
        # the domain by a new message (v @@ (m :> 1) or DOMAIN v \cup {m}); a counter never extends its domain.
        if not chan and spec.find(r"\\in\s+DOMAIN\s+%s\b" % V) and \
                spec.find(r"\[\s*%s\s+EXCEPT\s*!\[([^\]]*)\]\s*=\s*(@|%s\[\1\])\s*[+-]\s*1\b" % (V, V)):
            chan = spec.find(r"\b%s\s*@@\s*\(" % V) or spec.find(r"DOMAIN\s+%s\s*(\\cup|\\union)" % V)
        if chan:
            k1[v] = "c"
            out.setdefault("K1c", chan)
        elif remove and (member or grow):
            k1[v] = "r"
            out.setdefault("K1r", remove)
        elif grow and member:
            k1[v] = "g"
            out.setdefault("K1g", grow)
    if any(k in out for k in ("K1g", "K1r", "K1c")):
        out["K1"] = out.get("K1g") or out.get("K1r") or out.get("K1c")
    agg = None
    for v in sorted(k1):
        V = re.escape(v)
        agg = agg or spec.find(r"\\A\s+[A-Za-z_][A-Za-z0-9_]*\s+\\in\s+%s\s*:" % V) or \
            spec.find(r"Cardinality\(\s*%s\b" % V) or spec.find(r"\\subseteq\s+%s\b" % V) or \
            spec.find(r"\b%s\s+\\subseteq\b" % V) or spec.find(r"(?<![\w'])%s\s*=\s*[A-Z][A-Za-z0-9_]*\b(?!\s*[(\[])" % V)
    agg = agg or spec.find(r"\\E\s+[A-Za-z_][A-Za-z0-9_]*\s+\\in\s+Quorums?\b")
    for v in sorted(spec.vars):
        V = re.escape(v)
        agg = agg or spec.find(r"\\A\s+(\w+)\s+\\in\s+[\w.]+\s*:\s*%s\[\1\]\s*(=|#|\\in|/=)" % V)
    if agg:
        out["K2"] = agg
    rec = None
    for v in sorted(k1):
        V = re.escape(v)
        I = r"(?:\[[^\]]*\])*"  # v, v[i], v[i][j]: a function of message sets or channels
        rec = rec or spec.find(r"\\E\s+[A-Za-z_][A-Za-z0-9_]*\s+\\in\s+(?:DOMAIN\s+)?%s%s\s*:" % (V, I)) or \
            spec.find(r"(\]|>>)\s*\\in\s+%s%s(?!')" % (V, I)) or \
            spec.find(r"\b%s%s\s*(#|/=)\s*<<\s*>>" % (V, I)) or \
            spec.find(r"Len\(\s*%s%s\s*\)\s*>\s*0" % (V, I)) or spec.find(r"\bHead\(\s*%s%s\s*\)" % (V, I))
    if rec:
        out["K3"] = rec
    conv = spec.find(r"'\s*=\s*[^\n]*\b(Min|Max|min|max)\s*\(") or \
        spec.find(r"\b(dist|distance|depth|level|lvl)\w*'\s*=") or spec.find(r"=\s*@\s*-\s*1\b")
    if conv:
        out["K6"] = conv
    sym = None
    m = re.search(r"\bSYMMETRY\b", spec.cfg)
    if m:
        sym = "cfg:%d" % line_of(spec.cfg, m.start())
    sym = sym or spec.find(r"\bPermutations\(")
    if sym:
        out["K7d"] = sym
    proc = spec.find(r"\\E\s+(\w+)\s+\\in\s+[A-Za-z_][\w.]*(\s*\\\s*\{[^}]*\})?\s*:\s*\(?\s*[A-Za-z_]\w*\(\s*\1\s*[,)]")
    if proc:
        out["K7p"] = proc
    if "K7d" in out or "K7p" in out:
        out["K7"] = out.get("K7d") or out.get("K7p")
    root = spec.files[0]
    m = re.search(r"(?m)^\s*INSTANCE\s+\w+", root[1])
    if m:
        out["K8i"] = "%s:%d" % (os.path.basename(root[0]), line_of(root[1], m.start()))
    let = spec.find(r"\bLET\s+\w+\s*==\s*\[\s*\w+\s+EXCEPT\b")
    if let:
        out["K8l"] = let
    pc = spec.find(r"--(fair\s+)?algorithm\b") or spec.find(r"BEGIN TRANSLATION") or \
        (("pc" in spec.vars) and spec.find(r"\bpc\b"))
    if pc:
        out["K8p"] = pc
    return out


COLUMNS = ["K1", "K1g", "K1r", "K1c", "K2", "K3", "K6", "K7", "K7d", "K7p", "K8i", "K8l", "K8p"]


def main():
    """Reads the census and the extra directories, prints the table and the totals."""
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--census", required=True)
    ap.add_argument("--extra", nargs="*", default=[])
    args = ap.parse_args()
    with open(os.path.join(args.census, "inventory.json")) as f:
        inv = json.load(f)
    root = inv["collection"]
    rows = []
    for e in inv["entries"]:
        for m in e["modules"]:
            for md in m["models"]:
                mid = os.path.splitext(md["path"][len("specifications/"):])[0].replace("/", "__")
                rp = os.path.join(args.census, "results", mid + ".json")
                status = "-"
                if os.path.exists(rp):
                    with open(rp) as f:
                        r = json.load(f)
                    status = "admitted" if r.get("stages", {}).get("scan", {}).get("class") == "admitted" else \
                        "dropped at %s" % r.get("drop", ["?"])[0]
                with open(os.path.join(root, md["path"]), errors="replace") as f:
                    cfg = f.read()
                files = closure(os.path.join(root, m["path"]))
                rows.append((e["entry"], mid, status, characteristics(Spec(files, cfg))))
    for d in args.extra:
        for p in sorted(glob.glob(os.path.join(d, "**", "*.tla"), recursive=True)):
            cfgp = os.path.splitext(p)[0] + ".cfg"
            cfg = open(cfgp, errors="replace").read() if os.path.exists(cfgp) else ""
            rows.append((os.path.basename(d.rstrip("/")), os.path.relpath(p, d), "extra", characteristics(
                Spec(closure(p), cfg))))
    print("| entry | specification | census | " + " | ".join(COLUMNS) + " |")
    print("|---|---|---|" + "---|" * len(COLUMNS))
    for entry, mid, status, ch in rows:
        print("| %s | %s | %s | %s |" % (entry, mid, status, " | ".join(
            ("Y " + ch[c]) if c in ch else "" for c in COLUMNS)))
    for scope, sel in (("all", lambda s: True), ("admitted", lambda s: s == "admitted")):
        sub = [r for r in rows if sel(r[2])]
        print("\n%s: %d specifications" % (scope, len(sub)))
        print("| characteristic | specifications |\n|---|---:|")
        for c in COLUMNS:
            print("| %s | %d |" % (c, sum(1 for r in sub if c in r[3])))
        combos = collections.Counter(
            "+".join(k for k in ("K1", "K2", "K3", "K6", "K7", "K8i", "K8l", "K8p") if k in r[3]) or "(none)"
            for r in sub)
        print("\n| combination (K1 K2 K3 K6 K7 K8i K8l K8p) | specifications |\n|---|---:|")
        for k, v in combos.most_common(15):
            print("| %s | %d |" % (k, v))


if __name__ == "__main__":
    main()
