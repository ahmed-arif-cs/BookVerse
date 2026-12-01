# Changelog

## 1.0.0+1 (Release Candidate / Pre-Launch Audit — 2026-12-01)

### Highlights
- **Native Kotlin + Jetpack Compose (Material 3) Architecture:** Clean Mint + Glass UI (`Plus Jakarta Sans` + bundled `Noto Nastaliq Urdu` under SIL OFL 1.1), edge-to-edge layout, adaptive `NavigationBar` / `NavigationRail`, mandatory Navigation Drawer, and WCAG 2.1 AA contrast compliance.
- **Full Bilingual English & Urdu Support:** Instant in-app language switcher (`Follow device`, `English`, `Urdu`) with mirrored RTL layouts and RTL page turning for Urdu books and comics.
- **Catalogue Builder & Offline-First Sync:** Python pipeline (`catalogue_builder/`) + GitHub Actions workflow ingesting copyright-checked Gutendex / Project Gutenberg EPUBs, license-verified Internet Archive comics (`PDM 1.0`, `CC0 1.0`, `CC BY`, `CC BY-SA`), and curated English/Urdu feeds into one gzipped HTTPS `catalogue.json` cached in Room SQLite with ETag `304` support.
- **Safe Downloads & Archive Validation:** HTTPS-only download manager with Range resume, 100 MiB size cap, SHA-256 verification, PDF header check, EPUB `mimetype` check, XXE-hardened XML parsing, script/remote-tag stripping, and ZIP-bomb / path-traversal / symlink / encrypted / ZIP64 rejection.
- **Offline Readers (EPUB, PDF, CBZ):** Flat distracting-free reader themes (Light, Sepia, Dark), adjustable typography & brightness, `PdfRenderer` page cache, and lazy CBZ/image-folder comic reader with natural sorting, 3-page LRU cache, pinch/double-tap zoom, paged/vertical modes, bookmarks, reading history, and reading lists.
- **Writer Mode & Copyright Takedown:** Zero-cost offline Room drafts + zero-permission SAF picker + client validation (18 MiB attachment limit) + `FileProvider`/`mailto:` email handoff, `writer_ingest.py` moderation CLI, `blocklist.json` takedowns, and in-app Copyright Report dialog.
- **Security & Release Hardening (Phase 10):** R8 minification & resource shrinking (`proguard-rules.pro`), `android:allowBackup="false"`, Mint launch splash window background, zero-cleartext HTTPS policy, Play Store & Data Safety drafts (`docs/PLAY_STORE.md`), and manual QA checklist (`docs/MANUAL_TEST.md`).

### Pre-Release Blockers Still Required Before Play Upload
- Place final official `BookVerse_Mint_Emblem.png` in `assets/branding/`, regenerate launcher/splash assets, and remove `LOGO PLACEHOLDER` UI marker.
- Replace placeholder emails (`COPYRIGHT_REPORT_EMAIL`, `WRITER_SUBMISSION_EMAIL`) and verify `CATALOGUE_BASE_URL` on GitHub Pages.
- Wire generated upload keystore / `key.properties` into release signing locally (not signed with `debugConfig`) and enroll in Play App Signing.
- Complete legal/human review of `[DRAFT]` Writer Agreement & Play Store / Privacy / Data Safety disclosures, native Urdu phrasing review, manual device QA (`docs/MANUAL_TEST.md`), and local git commit/push + `v1.0.0` tag.
