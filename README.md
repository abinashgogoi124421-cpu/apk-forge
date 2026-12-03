# QuizForge

A fully offline Android app for building a question bank, drilling it as flashcards, quizzing yourself, and printing the whole thing as a question paper PDF.

Native Kotlin + XML. No webview, no account, no network permission, no third-party services. Your data lives in a local Room/SQLite database.

## What it does

| Screen | Capability |
|---|---|
| **Decks** | Create, rename, delete. Shows question counts and quiz totals. |
| **Question bank** | Add / edit / delete questions per deck. Three types: multiple choice (up to 4 options), true/false, short answer. Optional explanation. |
| **Quiz** | Randomised order, instant right/wrong feedback, explanations, running score, quit confirmation. |
| **Results** | Score, percentage, full review of every answer, retry. |
| **Flashcards** | Shuffle, tap to flip, "Again" / "Got it" tracking, end-of-session summary. |
| **PDF** | A4 question paper with configurable title, optional shuffle, optional answer-key page, page numbers. Share sheet → Drive, WhatsApp, printer. |
| **Backup** | Export every deck to JSON, restore from a JSON file. |

## Any language

- All text is stored as UTF-8 and passed through the platform text engine, so Devanagari, Bengali, Arabic, Chinese, Cyrillic, emoji — anything — is stored, displayed and rendered identically.
- PDFs use `StaticLayout`, not canvas `drawText`, so complex scripts are shaped and wrapped correctly (the Hindi sample deck proves it).
- Layouts use `start`/`end` instead of `left`/`right` and the manifest sets `supportsRtl="true"`, so right-to-left languages mirror correctly.
- Short answers accept alternatives: store `Au|gold` and either spelling is marked correct.
- The shipped interface is English. To translate it, copy `app/src/main/res/values/strings.xml` to `values-<code>/strings.xml` (e.g. `values-hi`, `values-as`) and translate the values — Android then picks it up automatically, including the per-app language picker on Android 13+.

## Build

### GitHub Actions (no local setup)

Every push to `main` builds a debug APK:

```bash
gh run list --limit 1
gh run watch
gh run download --name "apk-<version>-<run number>"
```

Tag a release to get a GitHub Release with the APK attached:

```bash
git tag v1.0.0
git push origin v1.0.0
```

### Locally

```bash
cd android
./gradlew assembleDebug      # android/app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # needs signing, see below
```

Requires JDK 17 and the Android SDK.

## Signed releases

Debug APKs are signed with a throwaway key, so a new build cannot upgrade an old install ("App not installed"). Sign properly once:

```bash
keytool -genkeypair -v -keystore release.jks -alias release \
  -keyalg RSA -keysize 2048 -validity 10000
```

Add these repository secrets (**Settings → Secrets and variables → Actions**):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `release` |
| `KEY_PASSWORD` | key password |

Keep `release.jks` backed up; losing it permanently breaks updates.

## Project layout

```
app/src/main/java/com/abinashgogoi/quizforge/
  data/      Room entities, DAOs, database, first-run samples
  ui/        Activities + list adapters
  util/      PdfExporter, JSON Backup, file Sharing
app/src/main/res/
  layout/    one XML per screen
  values/    strings, colours, Material 3 theme
  menu/, drawable/, xml/
.github/workflows/build.yml
```

Data model: `Deck → Question → Attempt → AttemptAnswer`. Deleting a deck cascades to its questions and attempts.

## Notes

- `minSdk 24` (Android 7), `targetSdk 35`.
- No minification, so stack traces stay readable.
- The database has a destructive-migration fallback; bump the schema version and add a real migration before shipping changes that must keep user data.
- Sample content is seeded only when the database is empty, so deleting it is permanent.

MIT licensed.
