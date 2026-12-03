#!/usr/bin/env python3
"""Builds app/src/main/assets/quran/themes.json — the thematic segmentation of «مصحف التفسير الموضوعي الملون».

Source: QSAC — Quran Semantic Annotation Corpus (Ahmad Bilal, 2026), data licensed CC BY 4.0,
https://github.com/dev-ahmadbilal/quran-semantic-annotation-corpus . Only the surah/ayah numbers and the
per-verse thematic tags are used (not its Arabic text and not its English translation).

Changes made (as CC BY 4.0 requires us to indicate): consecutive verses are grouped into thematic segments
by tag similarity (below); each segment gets an original Arabic title written for this app from its dominant
tags (tags_ar.tsv); manual corrections from overrides.tsv are applied.

Usage: python3 build_themes.py <path to qsac-dataset.csv> [--report]
"""
import csv
import json
import math
import os
import sys
from collections import Counter, defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", ".."))
SURAS = os.path.join(ROOT, "app/src/main/assets/quran/suras.tsv")
OUT = os.path.join(ROOT, "app/src/main/assets/quran/themes.json")

POS_W = [1.0, 0.7, 0.5, 0.4, 0.3]
MIN_LEN, MAX_LEN, TARGET = 3, 30, 7
STORY_W = float(os.environ.get("STORY_W", "2.5"))
THETA = float(os.environ.get("THETA", "0.97"))
# Tags that describe the form of a verse rather than its subject: never used as a title on their own.
FORM_TAGS = {"Muqattaat", "Rhetorical Questions", "Quranic Oath", "Parables and Similitudes (Mathal)"}
STORY_TAGS = {"Adam", "Nuh", "Ibrahim", "Musa", "Isa", "Yusuf", "Dawud and Sulayman", "Lut", "Al-Khidr", "Dhul-Qarnayn",
              "Zakariyya and Yahya", "Other Prophets", "Maryam (Mary)", "Queen of Sheba (Bilqis)", "Pharaoh and His People",
              "Wife of Imran (Mother of Maryam)", "Battles of the Prophet", "Israa and Mi'raj"}


def load_tsv_map(path):
    m = {}
    for line in open(path, encoding="utf-8"):
        if line.startswith("#") or not line.strip():
            continue
        k, v = line.rstrip("\n").split("\t")
        m[k] = v
    return m


def verse_counts():
    counts = {}
    for line in open(SURAS, encoding="utf-8"):
        p = line.rstrip("\n").split("|")
        if p[0].isdigit():
            counts[int(p[0])] = int(p[2]) if len(p) > 2 and p[2].isdigit() else None
    return counts


def load_ontology(csv_path):
    onto = json.load(open(os.path.join(os.path.dirname(csv_path), "qsac-ontology.json"), encoding="utf-8"))
    parent = {}
    for d in onto["domains"]:
        for c in d["categories"]:
            for t in c["tags"]:
                parent[t["name"]] = (c["name"], d["name"])
    return parent


def main():
    csv_path = sys.argv[1]
    report = "--report" in sys.argv
    tag_ar = load_tsv_map(os.path.join(HERE, "tags_ar.tsv"))
    overrides = load_tsv_map(os.path.join(HERE, "overrides.tsv")) if os.path.exists(os.path.join(HERE, "overrides.tsv")) else {}
    parent = load_ontology(csv_path)

    rows = list(csv.reader(l for l in open(csv_path, encoding="utf-8") if not l.startswith("#")))[1:]
    verses = defaultdict(dict)
    for r in rows:
        verses[int(r[0])][int(r[1])] = [t.strip() for t in r[4].split("|") if t.strip()]

    # Inverse document frequency of every feature (tag, category, domain) over all verses.
    n_all = len(rows)
    df = Counter()
    for s in verses.values():
        for tags in s.values():
            feats = set(tags) | {"C:" + parent[t][0] for t in tags} | {"D:" + parent[t][1] for t in tags}
            df.update(feats)
    idf = {f: math.log(n_all / c) for f, c in df.items()}

    def vec(tags):
        v = Counter()
        for i, t in enumerate(tags):
            w = POS_W[min(i, len(POS_W) - 1)]
            if t in FORM_TAGS:
                w *= 0.3
            if t in STORY_TAGS:
                w *= STORY_W
            v[t] += w * idf[t]
            c, d = parent[t]
            v["C:" + c] += 0.35 * w * idf["C:" + c]
            v["D:" + d] += 0.12 * w * idf["D:" + d]
        return v

    def cos(a, b):
        num = sum(a[k] * b.get(k, 0) for k in a)
        da = math.sqrt(sum(x * x for x in a.values()))
        db = math.sqrt(sum(x * x for x in b.values()))
        return num / (da * db) if da and db else 0.0

    out = []
    stats_lens = []
    for s in sorted(verses):
        tags = [verses[s][a] for a in sorted(verses[s])]
        n = len(tags)
        vecs = [vec(t) for t in tags]
        # Boundary strength before verse k (0-based, k ≥ 1): dissimilarity of the 3 verses before vs the 3 after.
        b = [0.0] * (n + 1)
        for k in range(1, n):
            left, right = Counter(), Counter()
            for j, w in ((k - 1, 1.0), (k - 2, 0.7), (k - 3, 0.45)):
                if j >= 0:
                    for f, x in vecs[j].items():
                        left[f] += w * x
            for j, w in ((k, 1.0), (k + 1, 0.7), (k + 2, 0.45)):
                if j < n:
                    for f, x in vecs[j].items():
                        right[f] += w * x
            b[k] = 1.0 - cos(left, right)
            # A verse made only of the disjoint letters (e.g. «حم») opens the passage after it.
            if all(t in FORM_TAGS for t in tags[k - 1]) and set(tags[k - 1]) & {"Muqattaat"}:
                b[k] = -9.0
        # Optimal segmentation: reward cuts at strong boundaries, penalise each segment and lengths far from TARGET.
        theta = THETA
        best = [-1e18] * (n + 1)
        prev = [0] * (n + 1)
        best[0] = 0.0
        for j in range(1, n + 1):
            for i in range(max(0, j - MAX_LEN), j):
                L = j - i
                if L < MIN_LEN and not (i == 0 and j == n):
                    continue
                if best[i] <= -1e17:
                    continue
                cut = (b[i] - theta) if i > 0 else 0.0
                pen = 0.08 * ((L - TARGET) / TARGET) ** 2
                sc = best[i] + cut - pen
                if sc > best[j]:
                    best[j], prev[j] = sc, i
        cuts = []
        j = n
        while j > 0:
            cuts.append((prev[j], j))
            j = prev[j]
        cuts.reverse()

        def title_for(a, z, avoid=None):
            score, cover = Counter(), Counter()
            for k in range(a, z):
                for i, t in enumerate(tags[k]):
                    cover[t] += 1
                    w = POS_W[min(i, len(POS_W) - 1)] * math.sqrt(idf[t])
                    if t in FORM_TAGS:
                        w *= 0.05
                    score[t] += w
            L = z - a
            # A story told in this passage names it: «قصة يوسف عليه السلام — العفة وحفظ الفروج».
            stories = [t for t, _ in score.most_common() if t in STORY_TAGS and cover[t] >= max(2, 0.4 * L)]
            ranked = [t for t, _ in score.most_common() if t != avoid and t not in STORY_TAGS and t not in FORM_TAGS]
            if stories:
                story = stories[0]
                head = tag_ar[story]
                if len(stories) > 1 and len((head + " و" + tag_ar[stories[1]]).split()) <= 8 and story == "Musa" and stories[1] == "Al-Khidr":
                    return tag_ar["Al-Khidr"]
                for t in ranked:
                    if t == avoid:
                        continue
                    cand = head + " — " + tag_ar[t]
                    if len(cand.replace(" — ", " ").split()) <= 8 and t != story:
                        return cand
                return head
            if not ranked:
                ranked = [t for t, _ in score.most_common() if t != avoid] or [t for t, _ in score.most_common()]
            t1 = ranked[0]
            title = tag_ar[t1]
            if len(ranked) > 1:
                t2 = ranked[1]
                joined = title + " و" + tag_ar[t2]
                if score[t2] >= 0.75 * score[t1] and len(joined.split()) <= 8 and tag_ar[t2] not in title:
                    title = joined
            if len(title.split()) < 3:
                title = "الحديث عن " + title if len(title.split()) == 1 else "في " + title
            return title

        def main_tag(a, z):
            score = Counter()
            for k in range(a, z):
                for i, t in enumerate(tags[k]):
                    if t not in FORM_TAGS:
                        score[t] += POS_W[min(i, len(POS_W) - 1)] * math.sqrt(idf[t])
            return score.most_common(1)[0][0] if score else None

        segs = []
        for a, z in cuts:
            title = title_for(a, z)
            # Two adjacent segments with the same title: merge if the result is not too long, else retitle.
            if segs and segs[-1]["titleAr"] == title:
                if z - segs[-1]["from"] + 1 <= MAX_LEN:
                    a = segs[-1]["from"] - 1
                    segs.pop()
                    title = title_for(a, z)
                else:
                    title = title_for(a, z, avoid=main_tag(a, z))
            segs.append({"from": a + 1, "to": z, "titleAr": title})
        # Manual corrections (overrides.tsv, "surah:from-to<TAB>title"): the range becomes exactly one segment with
        # that title; neighbouring segments are trimmed to make room (and dropped if nothing is left of them).
        for key, title in overrides.items():
            ks, rng = key.split(":")
            if int(ks) != s:
                continue
            fa, ta = map(int, rng.split("-"))
            kept = []
            for g in segs:
                if g["to"] < fa or g["from"] > ta:
                    kept.append(g)
                    continue
                if g["from"] < fa:
                    kept.append({**g, "to": fa - 1})
                if g["to"] > ta:
                    kept.append({**g, "from": ta + 1})
            kept.append({"from": fa, "to": ta, "titleAr": title})
            segs = sorted(kept, key=lambda g: g["from"])
        for seg in segs:
            stats_lens.append(seg["to"] - seg["from"] + 1)
        out.append({"surah": s, "segments": [{k: v for k, v in g.items() if not k.startswith("_")} for g in segs]})

    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    if report:
        print(f"segments={len(stats_lens)} avg={sum(stats_lens) / len(stats_lens):.2f} "
              f"min={min(stats_lens)} max={max(stats_lens)}")


if __name__ == "__main__":
    main()
