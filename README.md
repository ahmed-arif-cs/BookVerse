# BookVerse

Read More. Imagine More.

BookVerse is an offline-first English + Urdu Android reading app built with Kotlin and Jetpack Compose (Material Design 3), featuring a Mint + Glass design system, local Room + FTS4 catalogue caching, safe HTTPS downloads with SHA-256 and ZIP-bomb validation, and offline EPUB, PDF, and CBZ comic readers.

## Features
- **Bilingual English + Urdu (RTL)**: Switch between Follow Device, English, and Urdu (`اردو`) in Settings. Urdu uses full right-to-left (RTL) layout mirroring, RTL page turning in EPUB/PDF/CBZ readers, and bundled `Noto Nastaliq Urdu` typography with generous line spacing. English uses bundled `Plus Jakarta Sans`.
- **Mint + Glass Theme**: Glassmorphism applied exclusively to navigation bar/rail, modal drawer, Home cards, and dialogs, with a flat distraction-free reading surface (`Light`, `Sepia`, and `Dark`).
- **Low-End Device Performance**: Manual **Reduce effects** switch in Settings plus automatic non-intrusive detection via RAM tier and `FrameMetrics` slow-frame monitoring.
- **Offline Library & Safe Validation**: Room SQLite + FTS4 search, reading progress, bookmarks, reading history, and reading lists. Downloads enforce HTTPS-only sources, 100 MiB file caps, magic headers, SHA-256 verification, and archive safety checks.

## Building & Testing
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```
