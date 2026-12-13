#!/usr/bin/env python3
"""Which measures pick the specimens Brian Fisher picked (image auto-pick study, 2026-12-13).

Reads candidates.tsv (candidates.sql) and scores.tsv (score_images.py). One row per specimen: metadata (type,
photographer) and image measures averaged over its head, profile and dorsal views. For every species and caste with
a curator pick and at least two candidates, ranks the candidates by a rule and counts how often the rule's first
choice is the pick (top 1) and how often the pick is in its first three (top 3). Rules compared:

  base       full set, non-type, photographer pick rate, code (the 40% / 80% rule of 13 Dec)
  quality    full set, non-type, then a learned quality score
  learned    a logistic model on all measures, trained and tested by 5-fold cross-validation over species

Photographer pick rates and the learned model are computed only from the training folds, so the reported rates are
honest estimates for species the model has not seen.

  python3 analyze.py candidates.tsv scores.tsv
"""
import csv
import math
import random
import sys
from collections import defaultdict

import numpy as np

SHOTS = ("h", "p", "d")
MEASURES = ("lap_var", "tenengrad", "contrast", "bg_frac", "bytes", "width")


def read_tsv(path):
    with open(path, newline="", encoding="utf-8", errors="replace") as f:
        return list(csv.DictReader(f, delimiter="\t"))


def num(x):
    try:
        return float(x)
    except (TypeError, ValueError):
        return None


def specimens(cands, scores):
    by_code = defaultdict(dict)
    scored = {r["code"] for r in scores}   # a run cut short (the 13 Dec reboot) leaves specimens unmeasured: skip them
    cands = [c for c in cands if c["code"] in scored]
    for r in scores:
        if r.get("exists") == "1" and not r.get("error"):
            by_code[r["code"]][r["shot"]] = r
    out = []
    for c in cands:
        shots = by_code.get(c["code"], {})
        row = {"code": c["code"], "group": (c["taxon_name"], c["caste"]), "is_type": c["is_type"] == "1",
               "artist": c["artist"], "picked": c["picked"] == "1", "nviews": len(shots)}
        for m in MEASURES:
            vals = [num(s[m]) for s in shots.values() if num(s[m]) is not None]
            row[m] = sum(vals) / len(vals) if vals else None
        # sharpness of the weakest view: one blurred view spoils a specimen for Compare images
        laps = [num(s["lap_var"]) for s in shots.values() if num(s["lap_var"]) is not None]
        row["lap_min"] = min(laps) if laps else None
        out.append(row)
    return out


def groups_with_choice(rows):
    g = defaultdict(list)
    for r in rows:
        g[r["group"]].append(r)
    return {k: v for k, v in g.items() if len(v) > 1 and sum(x["picked"] for x in v) == 1}


def artist_rates(groups):
    seen, picked = defaultdict(int), defaultdict(int)
    for rows in groups.values():
        for r in rows:
            seen[r["artist"]] += 1
            picked[r["artist"]] += r["picked"]
    return {a: (picked[a] + 1) / (seen[a] + 5) for a in seen}  # smoothed: few images, little weight


def features(r, rates):
    def lg(x):
        return math.log1p(x) if x is not None else 0.0
    return [r["nviews"] == 3, not r["is_type"], rates.get(r["artist"], 0.2), lg(r["lap_var"]), lg(r["lap_min"]),
            lg(r["tenengrad"]), (r["contrast"] or 0) / 100, r["bg_frac"] if r["bg_frac"] is not None else 0.5,
            lg(r["bytes"]), (r["width"] or 0) / 2000]


FEATURE_NAMES = ["full_set", "non_type", "photographer_rate", "log_sharpness", "log_sharpness_weakest_view",
                 "log_tenengrad", "contrast", "background_share", "log_file_size", "width"]


def fit_pairwise(groups, rates, epochs=300, lr=0.1, l2=0.01):
    """Logistic regression on (picked minus other) feature differences within each group."""
    X = []
    for rows in groups.values():
        p = next(r for r in rows if r["picked"])
        fp = np.array(features(p, rates), dtype=float)
        for r in rows:
            if not r["picked"]:
                X.append(fp - np.array(features(r, rates), dtype=float))
    X = np.array(X)
    mu, sd = 0, X.std(axis=0) + 1e-9
    Xs = X / sd
    w = np.zeros(X.shape[1])
    for _ in range(epochs):
        z = Xs @ w
        g = -(Xs * (1 / (1 + np.exp(z)))[:, None]).mean(axis=0) + l2 * w
        w -= lr * g
    return w / sd


def evaluate(groups, rank_key):
    top1 = top3 = 0
    for rows in groups.values():
        order = sorted(rows, key=rank_key)
        pos = next(i for i, r in enumerate(order) if r["picked"])
        top1 += pos == 0
        top3 += pos < 3
    n = len(groups)
    return n, top1, top3


def main(argv):
    cands, scores = read_tsv(argv[1]), read_tsv(argv[2])
    rows = specimens(cands, scores)
    groups = groups_with_choice(rows)
    keys = sorted(groups)
    random.Random(13).shuffle(keys)
    folds = [keys[i::5] for i in range(5)]
    totals = {name: [0, 0, 0] for name in ("base", "quality", "learned")}
    weights = []
    for i in range(5):
        test = {k: groups[k] for k in folds[i]}
        train = {k: groups[k] for j in range(5) if j != i for k in folds[j]}
        rates = artist_rates(train)
        w = fit_pairwise(train, rates)
        weights.append(w)
        rules = {
            "base": lambda r: (-(r["nviews"] == 3), r["is_type"], -rates.get(r["artist"], 0.2), r["code"]),
            "quality": lambda r: (-(r["nviews"] == 3), r["is_type"],
                                  -float(np.dot(w[3:], features(r, rates)[3:])), r["code"]),
            "learned": lambda r: (-float(np.dot(w, features(r, rates))), r["code"]),
        }
        for name, key in rules.items():
            n, t1, t3 = evaluate(test, key)
            totals[name][0] += n
            totals[name][1] += t1
            totals[name][2] += t3
    print(f"species and castes with a pick and a choice: {len(groups)}")
    for name, (n, t1, t3) in totals.items():
        print(f"{name:8s} top 1: {t1}/{n} ({100 * t1 / n:.0f}%)   top 3: {t3}/{n} ({100 * t3 / n:.0f}%)")
    w = np.mean(weights, axis=0)
    print("learned weights (per unit of each measure; sign: + favours being picked):")
    for name, v in sorted(zip(FEATURE_NAMES, w), key=lambda x: -abs(x[1])):
        print(f"  {name:28s} {v:+.3f}")


if __name__ == "__main__":
    main(sys.argv)
