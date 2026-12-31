# Lumina

An offline EPUB reader for **Android 8.0+**. Turn pages with a swipe, even across chapters, or scroll continuously. Lumina needs no account and requests no internet permission.

**[Download the latest APK](https://github.com/ygantig2-max/Lumina/releases/latest)** · [Release notes](https://github.com/ygantig2-max/Lumina/releases) · [MIT license](LICENSE)

## Start reading

Install the signed APK from the latest release, then open Lumina and import an `.epub` file or scan your device for books.

- **Page layout** — Choose Page Curl or Vertical Scroll. Wide screens support two-page spreads in landscape.
- **Reading comfort** — Pick from four themes, adjust warmth and brightness, or import your own fonts.
- **Notes** — Search a book, open footnotes in place, and export highlights and notes to Markdown.
- **Library** — Organize books by shelf or series, track reading streaks, and see estimated time left.

## Back up your library

Export a local JSON backup to preserve reading progress, bookmarks, highlights, reading sessions, and shelves. Keep a separate copy of your EPUB files.

## Build from source

Lumina uses Kotlin, Jetpack Compose, Room, and DataStore. The reader parses EPUB chapters with Jsoup and paginates text with Compose.

With JDK 17, Android SDK Platform 36, and Gradle 8.14.3 installed, run the following from the repository root.

```bash
gradle assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/`.

For releases, GitHub Actions builds an unsigned APK in parallel with unit tests and lint. The artifact is available after validation passes. Sign it locally and keep the keystore and passwords off GitHub.
