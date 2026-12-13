# agent.md — QuickPDF Hub (Android)

Guidance for AI agents and contributors working in this repository.

## What the app is

QuickPDF Hub (Play Store: **Quick PDF: Scanner & Tools**, launcher name **Quick PDF Scanner**) is an offline Android app for PDF tools: scan, merge, split, compress, reorder, delete pages, PDF↔JPG, JPG→PDF, DOCX→PDF, PDF→DOCX. All processing happens on the device. Do not add features that upload user files to a server.

- Package / `applicationId`: `com.mobiapps.quickpdfhub` — **never change it**. It is the app's permanent identity on Google Play.
- Current release: `versionName = "1.3"`, `versionCode = 5` (`app/build.gradle.kts`). Every Play upload needs a higher `versionCode`.
- Progress history and design decisions: `PROGRESS.md`. Specs and plans: `docs/superpowers/`. Store listing and screenshots: `docs/store/`.

## Stack

- Kotlin 2.2.10, AGP 9.1.1 (bundles Kotlin; **do not apply `org.jetbrains.kotlin.android`**, only `kotlin-compose` and `ksp` are applied), JDK 21 toolchain.
- minSdk 24, targetSdk 36, compileSdk 36.1.
- Jetpack Compose (Material 3, BOM), Navigation Compose, Room (`data/db`).
- PDF engine: `com.tom-roush:pdfbox-android`, plus Android's `PdfRenderer` / `PdfDocument`.
- Scanning: Google ML Kit Document Scanner (`play-services-mlkit-document-scanner`). Needs Google Play Services.
- Ads: AdMob (`play-services-ads`). Initialised in `MainActivity`, banner in `ui/components/BannerAd.kt`.
- Versions live in `gradle/libs.versions.toml`. Add dependencies there, not inline.

## Commands

Run from the repo root:

```bash
./gradlew :app:assembleDebug          # debug APK -> app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # JVM unit tests
./gradlew :app:bundleRelease          # signed release AAB -> app/build/outputs/bundle/release/
```

Install a debug build on a device or emulator with `adb install -t -r <apk>` (`-t` is needed for debug builds created by Gradle).

Before you report work as done, run `assembleDebug` and `testDebugUnitTest`. If you could not run them, say so.

## Architecture

```
app/src/main/java/com/mobiapps/quickpdfhub/
├── MainActivity.kt              single Activity, AdMob init, theme host
├── navigation/
│   ├── NavRoutes.kt             Route constants + ToolType enum (labels, subtitles, CTAs)
│   └── NavGraph.kt              all destinations and their wiring
├── data/
│   ├── PdfWorkSession.kt        in-memory state for the current operation + recent files
│   ├── MockData.kt              RecentFile model, operation labels (OP_*)
│   ├── ThemeManager.kt
│   └── db/                      Room: AppDatabase, RecentFileDao, RecentFileEntity
├── domain/                      one file per PDF operation
│   ├── WorkResult.kt            sealed Success / Error, formatBytes()
│   ├── UriExtensions.kt         displayNameOf(), openRecentFile()
│   └── CompressPdf, MergePdf, SplitPdf, DeletePages, ReorderPages,
│       PdfToJpg, JpgToPdf, DocxToPdf, PdfToDocx, ScanDocument
└── ui/
    ├── screens/                 one composable per screen; ProcessingViewModel dispatches work
    ├── components/              QuickPdfTopBar, RecentFileRow/Card, BannerAd
    └── theme/                   Color.kt (tokens), Type.kt, Theme.kt
```

Flow: Home → `ToolEntryScreen` (pick files) → optional `PageThumbnailScreen` / `CompressOptionsScreen` → `ProcessingScreen` (`ProcessingViewModel.start(toolType)` calls the matching `domain` object) → `ResultScreen`, or `ErrorScreen` on failure. Scanning is the exception: it starts from Home and returns straight to `ResultScreen`.

### Conventions for domain operations

- Expose `object X { suspend fun execute(context: Context, ...): WorkResult }` and run I/O on `Dispatchers.IO`.
- Return `WorkResult.Error(message)` for expected failures (no pages, unreadable file). Don't let them throw out of `execute`.
- Copy SAF `content://` inputs into `cacheDir` before opening them with `PdfRenderer` or PDFBox, because cloud-provider streams aren't seekable.
- Share outputs through the `FileProvider` (`file_paths.xml`, authority `${applicationId}.provider`).
- Add a `when` branch in `ProcessingViewModel.start` and an `operationLabel` entry, then add the `RecentFile.OP_*` constant if the type needs an image MIME type.

### Adding a new tool

1. Add the enum entry to `ToolType` with label, subtitle and CTA strings.
2. Add the `domain/` object.
3. Wire it in `ProcessingViewModel`, `NavGraph` and `HomeScreen` (grid or "More tools").
4. Add strings to every locale (see below).
5. Add a `RecentFile` operation label if needed.

## Localization

Supported languages (9): English (`values/`), Spanish (`values-es`), Arabic (`values-ar`, RTL), Portuguese-Brazil (`values-pt-rBR`), German (`values-de`), French (`values-fr`), Chinese Simplified (`values-zh-rCN`), Filipino (`values-fil`), Indonesian (`values-in`; Android's code for Indonesian is `in`).

- All user-visible text belongs in `res/values*/strings.xml`. Don't hard-code new English text in Kotlin.
- Every locale must have the same keys as `values/strings.xml`. Check this after any change.
- Escape apostrophes (`\'`). Keep format placeholders (`%d`, `%s`) identical in meaning across locales.
- Translations are machine-drafted and need native-speaker review before release. Say so when you add or change them.
- Store listing text in `docs/store/store-listing-1.3.md` must follow the same language set. Store limits: short description 80 characters, full description 4000.

## Release checklist

1. Bump `versionCode` (must be higher than the last uploaded build) and `versionName` in `app/build.gradle.kts`.
2. `./gradlew :app:bundleRelease`, then upload `app-release.aab` to Play Console.
3. Release notes: one `<tag>…</tag>` block per language in `docs/store/release-notes-<version>.txt`.
4. Screenshots: `docs/store/screenshots/`. Capture on an emulator with the app in each language (`adb shell cmd locale set-app-locales <pkg> --locales <tag>`), and wait until the app is in the foreground before capturing. The splash screen and other apps' windows show up in early captures.

## Security and privacy rules

- Never upload, log or transmit user PDFs, file names or content. Don't add analytics that send document data.
- Don't hard-code credentials. The keystore (`*.jks`) and signing passwords stay out of git. `*.jks`, `local.properties` and `.idea/` are git-ignored; keep it that way. Never print or commit signing passwords.
- AdMob IDs are in source and the manifest. Don't click real ad units during testing, and don't add them to automated flows. Debug builds show test ads.
- Check `git status` before committing so no keystore, `local.properties` or build output is staged.
- Don't change the package name or `applicationId`.

## Git

- Commit messages: Conventional Commits (`feat:`, `fix:`, `docs:`). Keep the subject short, and explain the why in the body when it isn't obvious.
- Don't push, merge or open PRs unless asked.

## Known gaps (fix when touching the area)

- Some Kotlin text is hard-coded English: the Result subtitles in `ResultScreen`, the "Share" chooser title, `RecentFile` names like "Scan → JPG" and "N images", and the page count text. Move these to string resources.
- The launch screen and launcher icon artwork still show the old "QuickPDF Hub" name. Replace the icon assets before release.
- `isMinifyEnabled = false` for release. Enabling R8 needs PDFBox keep rules and testing.
- Some tests are still the template examples (`ExampleUnitTest`, `ExampleInstrumentedTest`). Add real tests for new domain logic.
- `MockData.kt` despite its name holds the `RecentFile` model and operation labels. Don't put sample data there.
