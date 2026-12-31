# Lumina

Offline Android EPUB reader written in Kotlin and Jetpack Compose.

No `INTERNET` permission, no accounts, no analytics, no WebView wrapper. Chapters are parsed directly from EPUB ZIP archives with Jsoup, laid out through a custom Compose `TextMeasurer` pagination engine, and rendered onto bitmaps for page-curl transitions or lazy vertical scrolling.

## Features

**Reading & Typography**
- Two reading modes: swipe-only **Page Curl** (with cross-chapter curling) and **Vertical Scroll**
- **2-Page Landscape Spread** (`>= 600dp` landscape) with center spine shadow and rotation-safe position locking
- Justified text with `Hyphens.Auto`, optional novel paragraph indentation, optional chapter-opening **Drop Cap**, nested `ul`/`ol`/`li` lists, and `sup`/`sub`
- Bundled serif/sans fonts (`Literata`, `EB Garamond`, `Inter`) plus local `.ttf`/`.otf` font import via Android Storage Access Framework (SAF)
- Four themes (`Light`, `Sepia`, `Dark`, `AMOLED`), adjustable night **Warmth Filter**, left-edge vertical brightness gesture, volume-key paging, haptic feedback, immersive fullscreen, and keep-screen-on

**Annotations & Media**
- Native drag-handle text selection across lines and paragraphs (aligned to justified text paths)
- Four highlight colors, personal notes, and tap-to-edit on existing highlights
- In-place **Footnote Pop-up** viewer (same-file and cross-XHTML targets)
- Full-screen **Pinch-to-Zoom** and double-tap image viewer
- Full-text in-book search, bookmarks, chapter remaining-time estimation, and a `2.5dp` bottom progress bar
- Exact reading position persistence (`chapterIndex`, `paragraphIndex`, `charOffset`) flushed on `ON_PAUSE` / `ON_STOP`

**Library, Export & Backup**
- Automatic device EPUB scanner plus manual SAF import
- EPUB 3 (`belongs-to-collection`) and Calibre (`calibre:series`) series metadata parsing
- Custom shelves, reading-status filters, and library search (title, author, series)
- Reading statistics (total time, daily streak, per-book finish estimates)
- Export book highlights and notes to **Markdown** (`.md`) via SAF
- Single-file local **JSON backup & restore** for progress, highlights, bookmarks, reading sessions, and shelves
- **10 languages** with automatic system-locale detection and instant zero-restart switching: Indonesian, English, Español, 日本語, 한국어, 中文 (简体), Français, Deutsch, Português, Bahasa Melayu

## Tech Stack

- **Language / UI**: Kotlin, Jetpack Compose, Material 3 (single `ComponentActivity`)
- **Min / Target SDK**: API 26 (Android 8.0) / API 36 (Android 16)
- **Persistence**: Room (SQLite, schema v5 with explicit migrations) + DataStore Preferences
- **EPUB / Media**: `java.util.zip.ZipFile`, Jsoup 1.19.1, Coil 2.7.0, Android built-in `org.json`
- **Build**: Gradle 8.11.1, Kotlin 2.0+, KSP, R8 minification & resource shrinking

## Project Structure

```text
app/src/main/java/com/lumina/reader/
├── data/
│   ├── local/          # Room database (v5), DAOs, entities
│   ├── preferences/    # ReaderSettings & SettingsDataStore
│   └── repository/     # BookRepository, EpubAutoScanner, MarkdownExporter, BackupManager
├── epub/               # EPUB OPF/NCX/NAV parser & XHTML block parser
└── ui/
    ├── i18n/           # LuminaStrings & 10-language dictionaries
    ├── library/        # LibraryScreen, shelves, search, backup/restore UI
    ├── reader/         # ReaderScreen, pagination engine, page-curl renderer, overlays
    ├── stats/          # ReadingStatsCalculator & ReadingStatsSheet
    └── theme/          # Palettes, typography, CustomFontManager
```

## Building from Source

Requirements: **JDK 17**, **Android SDK Platform 36**, **Gradle 8.11+**.

```bash
# Debug APK
gradle assembleDebug

# Release APK (R8 minified + resource-shrunk)
gradle assembleRelease
```

### Release Signing

`app/build.gradle.kts` reads signing credentials from a git-ignored `keystore.properties` file in the project root. Copy `keystore.properties.example` to `keystore.properties` and point it to your `.jks` keystore. Without the file, the release is unsigned. GitHub Actions runs unit tests and lint, then uploads `app-release-unsigned.apk`. Sign the downloaded artifact locally with the existing release keystore before installation or publication. Verify the signing certificate against the previous release and the SHA-256 of the uploaded APK against the local signed file. Keep the key and passwords off GitHub.

### Verifying Offline Permissions

```bash
aapt2 dump permissions app/build/outputs/apk/release/app-release-unsigned.apk
```

The manifest requests only storage permissions for reading local `.epub` files and never declares `android.permission.INTERNET`.

## License

[MIT](LICENSE)
