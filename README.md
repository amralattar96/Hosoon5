# الحصون الخمسة — Al-Husun Al-Khamsa

Android app (Kotlin, Jetpack Compose, Room) for memorizing the Holy Quran with the **Five Fortresses** method
from the book «الحصون الخمسة لحفظ القرآن الكريم» by Dr. Saeed Abu Al-Ala Ahmed Hamza. Arabic, RTL,
offline-first, no ads, no tracking.

## Status

Work in progress. The plan engine, database, notifications, Mushaf reader, audio, badges, progress, halaqa,
backup and sync code are implemented and covered by automated tests (see below). It has **not yet been run
on a physical device or emulator** (only under Robolectric).

## The method (as implemented in `domain/PlanEngine.kt`)

| Fortress | Daily task |
|---|---|
| 1 | Read 2 juz (or 1) in hadr, ≤30 min; listen to ≥1 hizb of a murattal khatmah |
| 2 | Weekly prep: next week's 7 pages once a day (~10 min) · Nightly prep: listen to tomorrow's page (Minshawi, 10× / 15 min) then repeat it 15 min · Pre-prep: repeat today's page 15 min |
| 3 | Far review (tubes): pages beyond the 20 near pages; tube 1 on Saturday starting at ~5 pages, +7/week up to 40 (2 juz), then Sunday's tube, … until every weekday has 40 pages |
| 4 | Near review: the (up to) 20 pages memorized right before today's page, in hadr |
| 5 | New memorization: 1 page (pace 0.5 / 1 / 2) in 15 min, then self-rating (mastered / needs review / weak) |

Memorization starts at Mushaf page 3 (pages 1–2 excluded, as in the book). The engine reproduces every worked
example in the book (pages 5, 21, 27, 61, 62, 81 — see `PlanEngineTest`). After all seven weekday tubes are full
(15 juz), the book gives no further rule; the app keeps 40 pages/day of far review by rotating through all far
pages.

## Features (v1.4.0)

- Opens directly on today's plan (no intro); defaults: Madinah Mushaf, Sheikh Al-Minshawi
- **تعديل الأوراد** (More): editable daily portion for each fortress; plan, timers and finish date follow
  and a «نقطة البداية» per wird (reading/listening by juz + hizb, preparation and near review by page, far review
  by juz of the memorized pages; new memorization = the global starting point). Stored as offsets from the
  progress-derived position (DB v7, all 0 after upgrade), with confirmation, warnings and «استعادة الموضع الحالي»
- **الجدول**: interactive table — tick/untick tasks for today and earlier days; weekly/monthly/juz plans
- **مصحف التفسير الموضوعي الملون**: Madinah pages with each thematic segment (836 segments, all 6236 verses,
  `assets/quran/themes.json`, built from QSAC CC BY 4.0 by `tools/themes/`) tinted in one of 8 pastel colours
  (adjacent segments never share one; contrast ≥ 4.5:1, night palette); legend «التفسير الموضوعي» (collapse
  remembered per student, tap to highlight), verse sheet with «بداية الموضوع» / «موضوعات السورة» /
  «ابدأ الحفظ من هنا», theme search in the top bar, settings «إظهار مفتاح الألوان» and «درجة التظليل»,
  and a «مصادر البيانات» screen
- **المصاحف والقرّاء** (Mushaf top bar): 5 editions (Madinah current & 1405H, colour tajweed, imla'i) and
  300+ reciters (everyayah.com per-ayah, mp3quran.net full surahs) with search, details, playback, downloads
- **الاختبار العشوائي**: recite-and-check (on-device speech recognition when available), complete the
  verse, choose the next verse, hide-and-recall; weak pages added automatically; history per student
- **منبّهات الحصون**: own alarm per fortress (exact, survives reboot, opens the fortress's task)
- **وضع التركيز**: locks distracting apps during a session (Accessibility Service; essentials never locked)
- **التحديثات**: in-app changelog (assets/changelog.json) with a 'new' badge
- **نقطة البداية** (Settings, More, and a dismissible home card): for students who memorized before the app —
  pick the last memorized page by page number, juz, or sura + ayah; preview the counts and finish date; pages
  3..P become «محفوظ قبل التطبيق» and feed near/far review, tests, the weak list and reports. Juz badges are
  awarded once without separate alerts. The point can be moved forward or backward (moving back warns first);
  streaks, tests and reviews are never deleted, and every change is written to an activity log
- **Green & gold design**: green #0D4834, gold #C9A24A, cream #F9F8F3, a tint per fortress, a night mode;
  Cairo font (SIL Open Font License, `res/font/cairo_*.ttf`) for the interface, KFGQPC Hafs for the Quran text;
  rounded cards, capsule chips, a floating bottom bar with a raised «الجدول» tab
- Database migrations v1→v7 keep all existing progress (tested on a real v1 database)

## Quran data

`app/src/main/assets/quran/` — KFGQPC Hafs Uthmani text with the exact 15-line page layout of the Madinah Mushaf
(604 pages) for both the current King Fahd Complex print and the 1405H print (page starts verified against
Tanzil). See `SOURCES.txt`. Audio: everyayah.com (default reciter Muhammad Siddiq Al-Minshawi, murattal).

## Build & test

Requires JDK 17+ and the Android SDK (platform 35).

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Unit tests: plan engine vs. the book, Room/repository integration (badges, weak pages, rollover, alarms and
notifications, backup, projection) and UI walkthroughs that record screenshots to `app/build/outputs/roborazzi`.

Release signing: set `HUSUN_KEYSTORE`, `HUSUN_KEYSTORE_PASSWORD`, `HUSUN_KEY_ALIAS`, `HUSUN_KEY_PASSWORD`.

## Continuous integration

`.github/workflows/android.yml` runs all tests, lint and builds the debug and release APKs on every push;
the APKs and the UI screenshots are attached to each run as downloadable artifacts.

## Releasing an update

1. Bump `versionCode`/`versionName` in `app/build.gradle.kts` and add the version's notes at the top of
   `app/src/main/assets/changelog.json`.
2. Push to `main` (or push a tag `v<versionName>`). If that version has no release yet, `.github/workflows/release.yml`
   runs the tests, builds the APK and
   publishes a GitHub Release with the notes; the app's «التحديثات» page lists it.

### Release signing

Every release APK is signed with the same key, so updates install over the previous version and keep the
student's data. The key is never committed. The release workflow reads it from two repository secrets
(Settings → Secrets and variables → Actions):

- `HUSUN_KEYSTORE_BASE64`: the PKCS12 keystore (alias `husun`), base64-encoded
- `HUSUN_KEYSTORE_PASSWORD`: its password (the same for the store and the key)

Without them the release job fails instead of signing with a throwaway key. After building, the job checks that
the APK's signing certificate SHA-256 is `4faa3ef0…bc2a352b` (full value in `release.yml`). Keep a backup of the
keystore and its password: if they are lost, no future version can be installed as an update.

## Optional sync server

`server/` — zero-dependency Node.js server for accounts, cloud backup and online halaqa leaderboards.

```bash
node server/server.js
```

```bash
node server/test.js
```

Run it behind HTTPS; the app only connects to `https://` servers.
