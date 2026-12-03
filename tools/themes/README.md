# Thematic segmentation («مصحف التفسير الموضوعي الملون»)

`app/src/main/assets/quran/themes.json` lists, per surah, contiguous verse segments with an Arabic theme title:

```json
[{"surah": 45, "segments": [{"from": 1, "to": 6, "titleAr": "..."}, ...]}, ...]
```

## Source and licence

[QSAC — Quran Semantic Annotation Corpus](https://github.com/dev-ahmadbilal/quran-semantic-annotation-corpus)
(Ahmad Bilal, 2026). Its `LICENSE` file states CC BY 4.0 for `data/qsac-dataset.csv` and `data/qsac-ontology.json`
(MIT for its scripts). Only `surah`, `ayah` and `tags` are used. The corpus also contains the Saheeh International
English translation, which is not covered by that licence and is not used. QSAC's tags were made with
LLM-assisted labelling, so the segmentation is a starting point for scholarly review, not an authoritative tafsir.

QUL (qul.tarteel.ai, the first-choice source) could not be checked: the build environment's network does not allow
that host. No printed thematic edition (segment boundaries or titles) was used.

## Build

```bash
git clone --depth 1 https://github.com/dev-ahmadbilal/quran-semantic-annotation-corpus /tmp/qsac
python3 tools/themes/build_themes.py /tmp/qsac/data/qsac-dataset.csv --report
python3 tools/themes/validate_themes.py
```

1. Each verse becomes a vector of its tags plus their ontology category and domain, weighted by tag order and
   rarity (IDF). Story tags (prophets, Pharaoh, …) weigh more so a story stays together.
2. Boundary strength before each verse = 1 − cosine similarity of the three verses before and the three after.
3. Dynamic programming picks the cuts per surah (segments 3–30 verses, about 7 on average).
4. Titles come from the segment's dominant tags through `tags_ar.tsv` (original Arabic phrases). A told story
   names it: «قصة يوسف عليه السلام — …».
5. `overrides.tsv` holds manual corrections made after spot-checking passages against the verses' meaning.
