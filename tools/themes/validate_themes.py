#!/usr/bin/env python3
"""Validates app/src/main/assets/quran/themes.json and prints a short report.

Checks: 114 surahs; every verse 1..last of every surah covered exactly once (6236 in total); segments
contiguous and ordered; every segment has a non-empty Arabic title of 3–8 words.
"""
import json
import os
import re
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
data = json.load(open(os.path.join(ROOT, "app/src/main/assets/quran/themes.json"), encoding="utf-8"))
counts = {int(l.split("|")[0]): int(l.split("|")[1]) for l in open(os.path.join(ROOT, "app/src/main/assets/quran/suras.tsv"), encoding="utf-8") if l[0].isdigit()}
errors = []
lens, titles = [], []
if [x["surah"] for x in data] != list(range(1, 115)):
    errors.append("surahs are not exactly 1..114 in order")
covered = 0
for x in data:
    s, segs = x["surah"], x["segments"]
    nxt = 1
    for g in segs:
        if g["from"] != nxt:
            errors.append(f"{s}: segment starts at {g['from']}, expected {nxt}")
        if g["to"] < g["from"]:
            errors.append(f"{s}: empty segment {g}")
        t = g.get("titleAr", "").strip()
        words = sum(1 for w in t.split() if re.search("[\u0600-\u06FF]", w))
        if not t or not re.search("[؀-ۿ]", t):
            errors.append(f"{s}:{g['from']}-{g['to']}: missing Arabic title")
        elif not 3 <= words <= 8:
            errors.append(f"{s}:{g['from']}-{g['to']}: title has {words} words: {t}")
        covered += g["to"] - g["from"] + 1
        lens.append((g["to"] - g["from"] + 1, f"{s}:{g['from']}-{g['to']}"))
        titles.append(t)
        nxt = g["to"] + 1
    if nxt - 1 != counts.get(s):
        errors.append(f"{s}: covers verses 1..{nxt - 1}, surah has {counts.get(s)}")
print(f"surahs={len(data)} verses_covered={covered} segments={len(lens)} "
      f"avg_len={sum(l for l, _ in lens) / len(lens):.2f} longest={max(lens)} shortest={min(lens)} distinct_titles={len(set(titles))}")
if covered != 6236:
    errors.append(f"covered {covered} verses, expected 6236")
for e in errors:
    print("ERROR", e)
sys.exit(1 if errors else 0)
