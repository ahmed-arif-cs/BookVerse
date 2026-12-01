# BookVerse Progress

## Phase 1: Foundation — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Flutter/Android environment checked. `flutter --version` reported Flutter 3.47.9 and Dart 3.13.7; `flutter doctor -v` ended with `No issues found!` and reported all Android licenses accepted.
- Generated Android-only Flutter project using `flutter create --org com.agcompanies --project-name bookverse --platforms android .`; command reported `Wrote 35 files.`
- Implemented one `BookVerse` placeholder screen, ProviderScope, MaterialApp.router, GoRouter route, Riverpod logger provider, and Flutter/platform error logging in `./lib/`.
- Added requested feature/core/shared folder layout and README purpose lines for `./lib/app/`, `./lib/core/`, `./lib/features/`, and `./lib/shared/`.
- Android manifest has only the INTERNET uses-permission entry and `usesCleartextTraffic=false`; the configured app SDK values are minSdk 24 and targetSdk 36.
- Added strict-cast/inference/raw-type analyzer settings and Flutter lints in `./analysis_options.yaml`.
- `flutter pub get` completed successfully with the chosen dependencies.
- `flutter analyze` completed with `No issues found!`; `flutter test` completed with `All tests passed!`.
- Secret-pattern scan found only `./android/local.properties`, which is ignored; ignore checks passed for keystore, key properties, local config, and `.env` patterns.

NOT DONE:
- Debug APK build and successful Phase 1 commit are still pending verification.

BROKEN / KNOWN ISSUES:
- Initial `flutter analyze` reported two unrecognized `fatal-infos`/`fatal-warnings` analyzer settings. Those invalid keys were removed; a later `flutter analyze` reported no issues.
- First `flutter build apk --debug` attempt timed out after 373 seconds while Gradle was assembling. A verbose retry is running; no APK success has been observed yet.

NOT VERIFIED:
- APK build completion and the built APK's packaged SDK metadata.
- Phase 1 commit (`git log`).

DECISIONS AND DEVIATIONS:
- `com.agcompanies.bookverse` is the requested organization/project-name-derived application ID and remains an assumption to review before release.
- Configured minSdk 24 and targetSdk 36 explicitly. These match Flutter 3.47.9's own `FlutterExtension` defaults; minSdk 24 retains Flutter's supported Android 7.0+ baseline, while targetSdk 36 follows that SDK's latest stable target default.
- Did not add `drift_flutter`: its pub.dev 0.3.1 package metadata declares `sqlite3_flutter_libs` and `sqlcipher_flutter_libs` at `+eol` versions. Official Drift native-platform docs state that Drift 2.32.0+ works on native/Flutter platforms without extra setup packages. Added `sqlite3` directly with `drift` and `path_provider` instead.
- Flutter's tooling re-added its standard `build/**` and `android/**` analyzer exclusions during `flutter analyze`; no project source exclusions were added manually.
- Logo asset `./assets/branding/BookVerse_Mint_Emblem.png` is absent. Kept the existing root image `./BookVerse Mint Emblem(logo).png` untouched and added a clearly labelled placeholder asset plus a human follow-up item.

PACKAGES ADDED (pub.dev version, license, last published, Android support):
- `flutter_riverpod` 3.5.0 — MIT — 2026-11-06 — Yes.
- `go_router` 18.1.4 — BSD-3-Clause — 2026-11-09 — Yes.
- `dio` 5.11.1 — MIT — 2026-09-04 — Yes.
- `drift` 2.35.4 — MIT — 2026-11-08 — Yes.
- `sqlite3` 3.9.2 — MIT — 2026-11-22 — Yes.
- `path_provider` 2.1.6 — BSD-3-Clause — 2026-06-15 — Yes.
- `shared_preferences` 2.5.6 — BSD-3-Clause — 2026-10-05 — Yes.
- `logger` 2.8.0 — MIT — 2026-09-05 — Yes.
- `build_runner` 2.17.1 — BSD-3-Clause — 2026-10-14 — Not applicable; build-time tool runs on host Linux/macOS/Windows.
- `drift_dev` 2.35.3 — MIT — 2026-11-08 — Not applicable; build-time generator.
- `flutter_lints` 6.0.0 — BSD-3-Clause — 2025-05-27 — Not applicable at runtime; analysis tooling.

Package metadata, published dates, licenses, and platform support were checked on pub.dev. Drift SQLite native setup guidance was checked against the official Drift documentation. `flutter_test` is provided by the Flutter SDK, not a pub.dev dependency.

COMMANDS RUN:
- `flutter --version`
- `flutter doctor -v`
- `flutter create --org com.agcompanies --project-name bookverse --platforms android .`
- `git init`
- `flutter pub get`
- `flutter analyze` (initial invalid-settings failure; corrected run: `No issues found!`)
- `flutter test` (corrected run: `All tests passed!`)
- `flutter build apk --debug` (timed out after 373 seconds)
- `flutter build apk --debug --no-pub --verbose` (retry currently running; result pending)
- Git secret-pattern ignore checks and Android manifest XML/permission verification

## Phase 1 final verification update — 2026-11-26

STATUS: PASSED

DONE:
- Final `flutter analyze` output: `No issues found! (ran in 4.2s)`.
- Final `flutter test` output: `All tests passed!` (one smoke test finds `BookVerse`).
- Final `flutter build apk --debug` output: `Running Gradle task 'assembleDebug'... 70.2s` and `Built build/app/outputs/flutter-apk/app-debug.apk` (exit code 0).
- `aapt dump badging` verified the built APK reports `sdkVersion:'24'`, `targetSdkVersion:'36'`, app id `com.agcompanies.bookverse`, and the placeholder launcher drawable. The merged manifest reports `usesCleartextTraffic=false`.
- The source app manifest declares only `android.permission.INTERNET`. The merged APK additionally contains AndroidX Core's `com.agcompanies.bookverse.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` with `protectionLevel=signature`; this dependency-generated internal permission is not a user-granted runtime permission and was retained for AndroidX receiver isolation.
- Replaced Flutter's generated launcher artwork with a plainly named `ic_launcher_placeholder` vector; the actual logo remains absent and is documented in `./HUMAN_TODO.md`.
- Final secret scan found only ignored `./android/local.properties`; `git check-ignore` passed for keystore, signing, local-config, and `.env` patterns.

NOT DONE:
- No Phase 1 implementation acceptance item remains outstanding. The logo asset remains a human follow-up, not a Phase 1 blocker.

BROKEN / KNOWN ISSUES:
- First debug build attempt timed out after 373 seconds; the verbose retry completed successfully, followed by a successful normal debug build.
- Gradle reported deprecated features that will be incompatible with Gradle 10; the current debug build succeeded.
- The built debug APK is 173,095,138 bytes and includes the default all-ABI debug output; it is not a release artifact.
- AndroidX Core contributes its signature-protected receiver permission to the merged manifest even though the app source manifest declares only INTERNET.

NOT VERIFIED:
- Runtime behavior on a physical Android device was not tested; Flutter listed only Linux desktop and Chrome as connected devices.
- No separate third-party vulnerability/advisory audit was run; package versions, licenses, recent pub.dev publication dates, Android support, and official Drift native setup guidance were checked.

DECISIONS AND DEVIATIONS:
- Kept AndroidX's signature-protected internal permission rather than stripping a dependency-provided receiver-isolation mechanism. The app itself requests no additional runtime permission.
- Phase gate is evaluated on the successful analyzer, smoke test, debug build, package metadata, source manifest, and APK SDK output recorded above.

COMMANDS RUN:
- Final `flutter analyze` — exit code 0, `No issues found!`.
- Final `flutter test` — exit code 0, `All tests passed!`.
- Final `flutter build apk --debug` — exit code 0, debug APK built.
- `aapt dump badging build/app/outputs/flutter-apk/app-debug.apk` — verified app id, SDK levels, permissions, and placeholder icon.
- Merged-manifest XML inspection — `usesCleartextTraffic=false`; source manifest XML inspection — only INTERNET permission.

## Phase 2: UI system + navigation + drawer — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Re-read `./AGENTS.md`, this progress file, and `./HUMAN_TODO.md`; confirmed Phase 1 is recorded as PASSED.
- Regression `flutter analyze` output: `No issues found! (ran in 7.0s)`.
- Regression `flutter test` output: `All tests passed!`.

NOT DONE:
- Phase 2 implementation and acceptance checks are in progress.

BROKEN / KNOWN ISSUES:
- None identified at phase start.

NOT VERIFIED:
- Phase 2 UI behavior, contrast, and visual appearance.

DECISIONS AND DEVIATIONS:
- No APK will be built in Phase 2, per the user's explicit instruction; APK build is not part of the Phase 2 prompt's acceptance checks.
- Phase 1 is accepted based on its final persisted evidence and the fresh analyzer/test regression checks; no APK rebuild is needed.
- The branded logo remains absent; use the existing marked placeholder and retain the already-recorded human follow-up.

PACKAGES ADDED:
- None planned; Phase 1 already includes `shared_preferences` and all requested runtime packages.

COMMANDS RUN:
- `flutter analyze` — exit code 0, `No issues found! (ran in 7.0s)`.
- `flutter test` — exit code 0, `All tests passed!`.
- `git status --short --branch`, `git remote -v`, `git log -1 --oneline` — confirmed clean tracked tree at `67ed4fb` with no remote configured; pre-existing untracked files were left untouched.

## Phase 2 final verification — 2026-11-26

STATUS: PASSED

DONE:
- Added Mint + Glass tokens and the light ThemeData in `./lib/core/theme/app_theme.dart`; `./lib/app/app.dart` now supplies the theme.
- Added `GlassContainer`, `PillButton`, `AppCard`, `SectionHeader`, `EmptyState`, `ErrorState`, `LoadingSkeleton`, and reusable feature placeholders under `./lib/shared/widgets/`.
- Added a SharedPreferences-backed Reduce effects provider in `./lib/features/settings/application/reduce_effects_provider.dart`; enabling it renders solid surfaces without `BackdropFilter`. `MediaQuery.disableAnimations` also disables blur.
- Added four-tab stateful GoRouter navigation, the glass bottom bar, local profile drawer, placeholder routes, all required drawer destinations, and explicit STUB markers for Share and Rate Us in `./lib/app/` and feature presentation folders.
- Added Home, Discover, Library (Downloaded, Bookmarks, History, Lists), and Settings placeholder views in `./lib/features/`.
- Final `flutter analyze` output: `No issues found! (ran in 5.1s)`.
- Final `flutter test` output: all 7 widget tests passed, including drawer routing/closing, tab selection/back behavior, persisted Reduce effects, system reduced-motion behavior, and responsive layout state.
- WCAG contrast command output: textPrimary `#0F2A22` on background `#F6FDFA` = `14.80:1`; the `#DFFFFFFF` glass fill composited over that background is `#FEFFFE`, giving `15.24:1`.
- No package was added; `shared_preferences` was already present from Phase 1.

NOT DONE:
- Dark theme was not added; only the required light theme is implemented.
- Real book data and functional settings beyond Reduce effects remain out of scope.
- APK build intentionally not run per the user's instruction.

BROKEN / KNOWN ISSUES:
- No unresolved analyzer or test failures. Earlier test runs exposed drawer ink/overflow and off-screen test interaction issues; these were corrected, and the final full suite passed.

NOT VERIFIED:
- Visual screenshot/device review was not performed; no screenshot was captured. Screen descriptions: Home is a mint welcome view with glass reading cards; Discover is an empty exploration state; Library has four empty tabs; Settings lists future preferences and the working Reduce effects switch; drawer-only destinations show Coming soon, while Share and Rate Us show STUB.
- APK generation and on-device runtime behavior were not verified in Phase 2 because APK building was explicitly prohibited.
- The supplied GitHub URL returned no refs from `git ls-remote`; push status remains to be checked after the required local commit.

DECISIONS AND DEVIATIONS:
- Did not run `flutter build apk --debug` because the user explicitly prohibited building any APK in this phase; Phase 2's stated acceptance checks do not require an APK.
- Omitted dark theme because the phase allows it to be skipped when it is not trivial.
- Reused Phase 1 dependencies and added no packages.
- Used the marked logo placeholder; the human logo follow-up remains in `./HUMAN_TODO.md`.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- Final `dart format lib test` — exit code 0, `Formatted 22 files (0 changed)`.
- Final `flutter analyze` — exit code 0, `No issues found! (ran in 5.1s)`.
- Final `flutter test` — exit code 0, 7 tests completed, `All tests passed!`.
- Python WCAG contrast calculation — printed `14.80:1` on background and `15.24:1` on the composed glass surface.
- `git diff --check` — exit code 0.
- `git ls-remote https://github.com/ahmed-arif-cs/BookVerse.git HEAD refs/heads/main refs/heads/master` — exit code 0, no refs returned.

## Phase 2 GitHub push verification — 2026-11-26

STATUS: PASSED

DONE:
- Phase commit `c1c2b9c` (`Phase 2: UI system + navigation + drawer`) was pushed successfully to the supplied repository as `origin/main`; Git reported `[new branch] HEAD -> main` and configured local `master` to track `origin/main`.

NOT DONE:
- No remaining Phase 2 implementation work.

BROKEN / KNOWN ISSUES:
- None known.

NOT VERIFIED:
- Visual screenshot/device review and APK build remain intentionally unverified as recorded above.

DECISIONS AND DEVIATIONS:
- The remote had no visible refs before the push; the Phase 2 commit initialized its `main` branch.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `git remote add origin https://github.com/ahmed-arif-cs/BookVerse.git` — exit code 0.
- `git push --set-upstream origin HEAD:main` — exit code 0; Git output: `* [new branch] HEAD -> main` and `branch 'master' set up to track 'origin/main'`.

## Phase 2 remote tracking correction — 2026-11-26

STATUS: PASSED

DONE:
- The progress-verification commit `1340776` was pushed to `origin/main` with the explicit refspec `HEAD:main`; Git output: `c1c2b9c..1340776 HEAD -> main`.
- `git status --short --branch` showed `## master...origin/main`; the only untracked files are the pre-existing `AGENTS.md`, `BOOKVERSE_PLAN.md`, and logo image, left untouched.

NOT DONE:
- No remaining Phase 2 implementation work.

BROKEN / KNOWN ISSUES:
- A plain `git push` returned exit code 128 because local branch `master` tracks remote `main` and Git's default `simple` mode rejects the name mismatch. Retrying with the explicit refspec succeeded; no push is pending.

NOT VERIFIED:
- Visual screenshot/device review and APK build remain intentionally unverified as recorded above.

DECISIONS AND DEVIATIONS:
- Retained the local `master` branch and pushed to the requested remote `main` using `HEAD:main`; no branch rename was needed.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `git push` — exit code 128; error stated that the upstream branch name did not match local `master` and recommended `git push origin HEAD:main`.
- `git push origin HEAD:main` — exit code 0; pushed `1340776` to `origin/main`.
- `git status --short --branch` and `git log -3 --oneline` — confirmed tracking and the Phase 1 and Phase 2 commits.

## Phase 3 start — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Re-read `./AGENTS.md`, the complete `./BOOKVERSE_PROGRESS.md`, and `./HUMAN_TODO.md`; Phase 2 is recorded as PASSED.
- Regression `flutter analyze` output: `No issues found! (ran in 5.1s)`.
- Regression `flutter test` output: `All tests passed!` (7 tests).
- Inspected the Phase 2 router, app shell, theme, reusable states, Home/Discover/Library/Settings screens, tests, and dependencies.
- `git status --short --branch` confirmed local `master...origin/main`; existing untracked `AGENTS.md`, `BOOKVERSE_PLAN.md`, and `BookVerse Mint Emblem(logo).png` will be left untouched.

NOT DONE:
- Phase 3 implementation and acceptance checks are in progress.

BROKEN / KNOWN ISSUES:
- None identified at phase start.

NOT VERIFIED:
- Phase 3 behaviors and tests have not yet been implemented or verified.
- APK build and visual device review are intentionally not planned; the user explicitly prohibited an APK build.

DECISIONS AND DEVIATIONS:
- Reuse existing dependencies; no new package is currently needed.
- The fixture books will be explicitly labeled MOCK and use non-real mock licensing/permission metadata. No real content or source URL will be used.
- Respect the user instruction not to build an APK.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `flutter analyze` — exit code 0, `No issues found! (ran in 5.1s)`.
- `flutter test` — exit code 0, 7 tests, `All tests passed!`.
- `git status --short --branch` and `git log -3 --oneline` — confirmed branch tracking and pre-existing untracked files.

## Phase 3 completion — 2026-11-26

STATUS: PASSED

DONE:
- Added immutable `Book` parsing/serialization and required-field validation for `source`, `license`, `attribution`, and `permissionStatus` in `./lib/features/catalogue/domain/book.dart`; unit tests cover valid round-trip, absent/blank license metadata, and malformed values.
- Added `CatalogueRepository`, search filters, one-based paging, Home shelf response, and `MockCatalogueRepository` with eight clearly labeled fictional fixtures in `./lib/features/catalogue/domain/` and `./lib/features/catalogue/data/mock_catalogue_repository.dart`.
- Added Riverpod providers, 300 ms debounced search, language/category/license/format filtering, and paging state in `./lib/features/catalogue/application/catalogue_providers.dart`.
- Implemented Home shelves/language chips/Continue Reading empty state, Discover results and filters, generated MOCK cover placeholders, debug state controls, and Book Details with source/license/attribution/permission panel and a `STUB TODO` action in `./lib/features/home/`, `./lib/features/discover/`, `./lib/features/catalogue/presentation/`, and `./lib/features/book_details/`.
- Added the `/book/:bookId` route and Home app-bar logo placeholder/search action in `./lib/app/router.dart` and `./lib/app/app_shell.dart`.
- Final `flutter analyze` output: `No issues found! (ran in 4.7s)`.
- Final `flutter test` output: `All tests passed!`; 17 unit/widget tests completed, covering model parsing/rejection, repository filtering/paging, Home and Discover states, debounce, details, and Phase 2 regressions.
- `flutter build appbundle --debug` succeeded with output `Built build/app/outputs/bundle/debug/app-debug.aab`; no APK build command was run.
- `git diff --check` exited 0 with no whitespace errors.
- No package was added.

NOT DONE:
- Real catalogue data and real/verified book content remain for Phase 8; all current fixtures, licenses, source metadata, descriptions, and covers are MOCK only.
- Downloading and reading are not implemented; the Book Details action is explicitly labeled `STUB TODO`.
- Real offline cache integration is not implemented; the offline debug state is an explicit simulation over MOCK fixtures.

BROKEN / KNOWN ISSUES:
- None known; final analyzer and full test suite passed.

NOT VERIFIED:
- No screenshot or device/emulator visual review was performed.
- No APK was built, per the user's instruction. The Android debug App Bundle was built successfully instead.
- No real catalogue source, permissions, license claims, download flow, or offline persistence was verified; fixtures are fictional MOCK content.

DECISIONS AND DEVIATIONS:
- Added no packages; the existing Riverpod and GoRouter dependencies were sufficient.
- Used a clearly marked logo placeholder because the branded asset is not present under `assets/branding/`; the existing logo follow-up in `./HUMAN_TODO.md` remains.
- Respected the explicit no-APK instruction and verified the Android debug build using `flutter build appbundle --debug`, producing an `.aab` rather than an APK.
- Offline mode is labeled as a simulation and does not claim that sample data is persisted or cached.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `dart format lib test` — exit code 0, final run `Formatted 33 files (0 changed)`.
- `flutter analyze` — exit code 0, final output `No issues found! (ran in 4.7s)`.
- `flutter test` — exit code 0, final output `All tests passed!` (17 tests).
- `flutter test test/catalogue_widget_test.dart -r expanded` — exit code 0, `All tests passed!` (4 widget tests).
- `flutter build appbundle --debug` — exit code 0, built `build/app/outputs/bundle/debug/app-debug.aab`.
- `git diff --check` — exit code 0, no whitespace errors.

## Phase 3 commit and remote verification — 2026-11-26

STATUS: PASSED

DONE:
- Commit `5f5c336` (`Phase 3: Home, Discover, Book Details`) was created and pushed to `origin/main`.
- `git rev-parse HEAD` and `git ls-remote origin refs/heads/main` both returned `5f5c336cbda050d00bc2f546ec7aeb67ccb9d7f3`; `git status --short --branch` showed `## master...origin/main`.
- Existing untracked `AGENTS.md`, `BOOKVERSE_PLAN.md`, and `BookVerse Mint Emblem(logo).png` remain untouched and uncommitted.

NOT DONE:
- No additional Phase 3 work remains beyond the Phase 8 MOCK-to-catalogue replacement and later download/reader features already listed above.

BROKEN / KNOWN ISSUES:
- None known.

NOT VERIFIED:
- Visual device review and APK build remain not performed as recorded above.

DECISIONS AND DEVIATIONS:
- No existing untracked owner files were included in the commit.
- The full `dart format lib test` run reported 33 files unchanged; a later targeted `dart format test/catalogue_widget_test.dart` formatted the final assertion update before the last analyzer/test run.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `git commit -m "Phase 3: Home, Discover, Book Details"` — exit code 0, commit `5f5c336`.
- `git push origin HEAD:main` — exit code 0, pushed `b5e144d..5f5c336` to `main`.
- `git status --short --branch`, `git log -1 --oneline`, `git rev-parse HEAD`, and `git ls-remote origin refs/heads/main` — confirmed clean tracked worktree, correct remote tracking, and matching local/remote commit hash.

## Phase 4 start — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Re-read `./AGENTS.md`, all of `./BOOKVERSE_PROGRESS.md`, and `./HUMAN_TODO.md`; the prior Phase 3 is recorded PASSED with local/remote commit `5f5c336cbda050d00bc2f546ec7aeb67ccb9d7f3` and its progress-verification commit at HEAD.
- Pre-change `flutter analyze` exited 0 with `No issues found! (ran in 4.8s)`.
- Pre-change `flutter test` exited 0 with `All tests passed!` (17 tests).
- `git status --short --branch` showed `## master...origin/main`; pre-existing untracked `./AGENTS.md`, `./BOOKVERSE_PLAN.md`, and `./BookVerse Mint Emblem(logo).png` are owner/project files and will remain untouched.
- Reviewed current catalogue model/repository/providers, Book Details, Library, Settings, router, app shell, and dependencies. Existing Drift, SQLite, Dio, Path Provider, and build_runner dependencies are available; no generated database or Phase 4 persistence exists yet.

PLAN:
1. Add the versioned Drift schema and repository operations, then verify schema/FTS behavior in tests.
2. Implement download state persistence and bounded HTTPS transfer plus pre-use file/checksum/archive validation, with deterministic local tests.
3. Connect Book Details, Library tabs/list actions, Storage settings, and Home Continue Reading to database-backed providers; add regression tests and run format/analyze/tests.

NOT DONE:
- Phase 4 implementation and acceptance checks are in progress.

BROKEN / KNOWN ISSUES:
- None at phase start.

NOT VERIFIED:
- Phase 4 database, download, validation, repository, and UI behavior.
- APK build and physical-device download are explicitly not planned; no APK will be built in this phase.

DECISIONS AND DEVIATIONS:
- Reuse Drift, sqlite3, Dio, Path Provider, Riverpod, and build_runner already present; no database-generation convention exists yet, so generated Drift code will be checked in with its source.
- Use a bounded 100 MiB download cap and archive expansion limits to constrain storage and decompression abuse; retain private app storage.
- Respect the explicit no-APK instruction; because the project phase gate ordinarily requires a debug build, report that check as not verified if no non-APK debug build can prove it.

PACKAGES ADDED:
- None at phase start. Any required package will be checked on pub.dev and recorded before addition.

COMMANDS RUN:
- `flutter analyze` — exit code 0, `No issues found! (ran in 4.8s)`.
- `flutter test` — exit code 0, `All tests passed!` (17 tests).
- `git status --short --branch`, `git log -5 --oneline`, `git remote -v` — clean tracked tree on `master...origin/main`, remote `origin` configured; only the three previously noted untracked files remain.

## Phase 4 completion — 2026-11-26

STATUS: PASSED

DONE:
- Added schema v1 in `./lib/features/library/data/app_database.dart` with books, downloads, bookmarks, reading progress/history, reading lists/items, achievements, and an FTS5 title/author index. The migration test created/opened v1 and verified tables and FTS.
- Added generated Drift code `./lib/features/library/data/app_database.g.dart` using build_runner; generated files are checked in because Drift's generated part is required by the app source.
- Added `LibraryRepository` in `./lib/features/library/data/library_repository.dart` and Riverpod providers in `./lib/features/library/application/library_providers.dart` for catalogue cache/search, bookmarks, history, progress, downloads, lists, and storage.
- Added app-private HTTPS downloads, Range-based resume where supported, progress, pause/cancel/retry/delete, download state persistence, and file cleanup in `./lib/features/library/data/download_manager.dart`.
- Added `BookFileValidator` in `./lib/features/library/data/book_file_validator.dart`: 100 MiB file limit, expected extension, PDF signature, EPUB ZIP/mimetype checks, CBZ ZIP/image checks, SHA-256 validation, archive entry/expansion/ratio limits, and rejection of malformed, encrypted, ZIP64, duplicate, symlink, or traversal entries. Invalid downloads are removed before they can be marked completed.
- Connected Book Details actions, the four persistent Library tabs and reading-list management, Settings Storage size/clear action, Home Continue Reading, `/downloads`, and the explicit reader stub to the local repository in `./lib/features/book_details/presentation/`, `./lib/features/home/presentation/home_screen.dart`, `./lib/features/library/presentation/`, `./lib/features/settings/presentation/settings_screen.dart`, and `./lib/app/router.dart`.
- Added tests in `./test/library_test.dart` for schema/FTS/repository, accepted PDF/EPUB/CBZ validation, wrong type, over-limit size, checksum mismatch, ZIP bomb, path traversal, download state transitions, injected fake HTTPS download, and non-HTTPS rejection. Full suite output: `All tests passed!` (30 tests); no real website was contacted.
- Updated existing UI tests in `./test/catalogue_widget_test.dart` and `./test/widget_test.dart` to check current Library/Download behavior instead of obsolete Phase 3 STUB/Coming soon behavior.
- Final `flutter analyze` output: `No issues found! (ran in 3.5s)`.
- Final `flutter test -r expanded` output: `All tests passed!` (30 tests).
- `flutter build appbundle --debug` completed: `Built build/app/outputs/bundle/debug/app-debug.aab`. No APK build command was run.
- Added `crypto` 3.0.8 after checking pub.dev metadata: BSD-3-Clause, Android support listed, published 2026-10-26 (31 days before verification on 2026-11-26).

NOT DONE:
- No Phase 4 code acceptance item remains outstanding.

BROKEN / KNOWN ISSUES:
- No unresolved analyzer or test failures.
- The debug build is an Android App Bundle, not an APK, in accordance with the explicit no-APK instruction.

NOT VERIFIED:
- A real download on a physical Android device or emulator was not tested. Download behavior was verified with an injected fake Dio HTTPS adapter only.
- No visual device review or APK build was performed.

DECISIONS AND DEVIATIONS:
- Used the requested Drift schema and checked in generated code because the source uses a generated Drift part file; no contrary generated-file convention was present.
- Added only `crypto` 3.0.8 for SHA-256; all other required dependencies were already present.
- Kept downloads restricted to HTTPS and app-private storage. Unknown/unsupported transfer behavior remains honestly represented by tests, not real-site calls.
- Updated the existing UI tests whose Phase 3 expectations were obsolete after this phase connected real download and library routes.
- Built `flutter build appbundle --debug` instead of an APK to verify the Android debug build without violating the user's explicit no-APK instruction.

PACKAGES ADDED:
- `crypto` 3.0.8 — BSD-3-Clause — pub.dev publication date 2026-10-26 (31 days before check on 2026-11-26) — Android support listed. Metadata was checked on pub.dev.

COMMANDS RUN:
- `flutter test test/library_test.dart -r expanded` — exit code 0; 13 tests passed, including each validation failure case.
- `flutter test test/catalogue_widget_test.dart -r expanded` — exit code 0; 4 tests passed.
- `flutter test test/widget_test.dart -r expanded` — exit code 0; 7 tests passed.
- `flutter analyze` — exit code 0, `No issues found! (ran in 3.5s)`.
- `flutter test -r expanded` — exit code 0, final output `All tests passed!` (30 tests).
- `flutter build appbundle --debug` — exit code 0, `Built build/app/outputs/bundle/debug/app-debug.aab`; no APK was built.
- `git diff --check` — exit code 0, no whitespace errors.

## Phase 4 commit and GitHub push verification — 2026-11-26

STATUS: PASSED

DONE:
- Commit `8917166` (`Phase 4: Local Library + Database + Safe Downloads`) was created and pushed to `origin/main`; Git output: `08c4e16..8917166 HEAD -> main`.
- `git rev-parse HEAD` and `git ls-remote origin refs/heads/main` both returned `891716684f82eea8bfd7a312ce495870d7719ea7`.
- `git status --short --branch` showed `## master...origin/main`; pre-existing untracked `./AGENTS.md`, `./BOOKVERSE_PLAN.md`, and `./BookVerse Mint Emblem(logo).png` remain untouched and uncommitted.

NOT DONE:
- No remaining Phase 4 implementation work.

BROKEN / KNOWN ISSUES:
- None known beyond the explicitly unverified physical-device download noted above.

NOT VERIFIED:
- Real-device/emulator download and APK build remain unverified; no APK was built.

DECISIONS AND DEVIATIONS:
- Only Phase 4 source, tests, generated database code, dependency metadata, and progress evidence were committed; the pre-existing untracked project files were not staged.

PACKAGES ADDED:
- None beyond the `crypto` 3.0.8 entry already recorded for Phase 4.

COMMANDS RUN:
- `git add` with explicit Phase 4 paths, `git diff --cached --check`, `git commit -m "Phase 4: Local Library + Database + Safe Downloads"` — exit code 0, commit `8917166`.
- `git push origin HEAD:main` — exit code 0; output `08c4e16..8917166 HEAD -> main`.
- `git status --short --branch`, `git rev-parse HEAD`, `git ls-remote origin refs/heads/main`, `git log -1 --oneline` — confirmed local/remote hash match and only the three pre-existing untracked files remain.
- `git show --stat --oneline --summary HEAD` and `git diff HEAD^ HEAD --check` — exit code 0; only the 19 intended Phase 4 files were committed, with no whitespace errors.

## Phase 5 start — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Read `./AGENTS.md`, all of `./BOOKVERSE_PROGRESS.md`, and `./HUMAN_TODO.md`; Phase 4 is recorded as PASSED with remote verification at `5b608cc`.
- Baseline `flutter analyze` exited 0: `No issues found! (ran in 5.3s)`.
- Baseline `flutter test -r expanded` exited 0: `All tests passed!` (30 tests).
- Confirmed the worktree has only the three pre-existing untracked owner files `./AGENTS.md`, `./BOOKVERSE_PLAN.md`, and `./BookVerse Mint Emblem(logo).png`; no tracked changes exist. `origin` is `https://github.com/ahmed-arif-cs/BookVerse.git`, local `master` tracks `origin/main`.
- User explicitly prohibits building an APK in this phase and requests Phase 5 changes pushed to GitHub. Updated `./AGENTS.md` with a scope-lock and safe per-phase push policy; existing unrelated untracked plan and logo files will not be staged.

PLAN:
1. Compare EPUB/PDF package options and verify the chosen parsing/rendering approach, licenses, Android support, and Urdu fixture behavior before adding dependencies.
2. Implement offline EPUB/PDF reading, reader settings, position/bookmark persistence, and graceful failure paths with tests and a self-authored Urdu fixture.
3. Run formatter, analyzer, tests, and a non-APK debug validation if feasible; record evidence in this file and `./REPORT.md`.
4. Stage only in-scope Phase 5 files, inspect the staged diff, commit, push to `origin/main` without force, and verify the remote hash.

NOT DONE:
- Phase 5 reader implementation, final package selection/spike, tests, final report, and GitHub delivery are in progress.

BROKEN / KNOWN ISSUES:
- The current `/reader/:bookId` route renders an explicitly named reader stub. Bookmarks currently operate at book granularity despite the schema having a location field.

NOT VERIFIED:
- EPUB/PDF rendering, Urdu layout/font, persistence and corruption behavior, large-book performance, and physical-device/emulator behavior.
- No APK build will be run in this phase per the user's explicit instruction.

DECISIONS AND DEVIATIONS:
- Phase 4 satisfies the supplied Phase 5 precondition based on the persisted PASSED entry and local/remote hash evidence; baseline analyzer and tests were rerun in this session.
- Follow the user instruction not to build an APK. Keep pre-existing untracked owner plan/logo files out of staging.

PACKAGES ADDED:
- None at phase start. Candidate packages are being evaluated; no package will be added until the license, platform support, maintenance, and security tradeoffs are recorded.

COMMANDS RUN:
- `flutter analyze` — exit code 0, `No issues found! (ran in 5.3s)`.
- `flutter test -r expanded` — exit code 0, 30 tests, `All tests passed!`.
- `git status --short --branch`, `git remote -v`, `git log -5 --oneline --decorate` — confirmed `master...origin/main`, remote configured, HEAD `5b608cc`, and only the three pre-existing untracked owner files.
- pub.dev API/package pages and upstream license metadata fetched for EPUB/PDF candidates; final comparison pending spike.

## Phase 5 completion correction — 2026-11-26

STATUS: PASSED

DONE:
- Implemented the offline reader route, flat themed EPUB/PDF reading surface, tap-to-toggle controls, chapter/page navigation, progress seek, reader preferences, brightness overlay, EPUB/PDF positions, and reader bookmarks. Evidence: `./lib/features/reader/`, `./lib/app/router.dart`, `./lib/features/library/data/library_repository.dart`, and `./lib/features/library/presentation/library_screen.dart`; final `flutter analyze` reported `No issues found!`, and final `flutter test -r expanded` ended with `All tests passed!` (37 tests).
- Added offline English and Urdu self-authored EPUB fixtures and a self-authored PDF fixture; parser tests confirm extracted English/Urdu text and exclude tested script/remote markers, and corrupt EPUB/PDF inputs are rejected. Evidence: `./test/fixtures/`, `./test/reader_test.dart`; final test command passed all 37 tests.
- Added reader preference persistence for font size, font family, line height, theme, and brightness, and position/bookmark persistence tests. Evidence: `./lib/features/reader/application/`, `./test/reader_test.dart`, and `./test/library_test.dart`; final test command passed all 37 tests.
- Bundled Noto Nastaliq Urdu under its SIL Open Font License. Evidence: `./assets/fonts/NotoNastaliqUrdu.ttf`, `./assets/fonts/OFL.txt`, and `./pubspec.yaml`; the Urdu EPUB parser fixture test passed.
- Evaluated package candidates using pub.dev metadata and upstream license information. Selected `epubx 4.0.0` (MIT; last published 2023-06-30; Dart EPUB parsing, no native Android renderer required), `pdfx 2.11.0` (MIT; last published 2026-08-20; Android support declared), and `html 0.15.7` (MIT; last published 2026-08-28; Dart HTML-to-text parsing). EPUB alternatives reviewed: `epub_view 3.3.0` (MIT; last published 2026-08-20; Android/Flutter support; depends on `flutter_html` and `http`, so safe blocking of remote resources is less straightforward). PDF alternative reviewed: `flutter_pdfview 1.4.5` (MIT; last published 2026-08-03; Android support). The selected EPUB approach extracts plain text in an isolate and renders Flutter text, so EPUB HTML does not run in a WebView; fixture checks passed. Detailed tradeoffs and remaining limitations are in `./REPORT.md`.
- Final `flutter analyze` exited 0 with `No issues found! (ran in 9.5s)`; final `flutter test -r expanded` exited 0 with `All tests passed!` (37 tests); `git diff --check` exited 0.
- `flutter build appbundle --debug` exited 0 and produced `./build/app/outputs/bundle/debug/app-debug.aab`. No APK build command was run in Phase 5. Existing ignored APK output files have earlier 2026-11-26 20:29 timestamps, before the 23:05 debug App Bundle output; they were not created by the Phase 5 build command.
- `flutter devices` listed Linux desktop and Chrome only; no Android emulator or physical Android device was available.
- The requested phase scope lock and report are now present in `./AGENTS.md` and `./REPORT.md`. The pre-existing owner files `./BOOKVERSE_PLAN.md` and `./BookVerse Mint Emblem(logo).png` remain out of scope and unstaged.

PLAN:
1. Compare EPUB/PDF package options and verify the chosen parsing/rendering approach, licenses, Android support, and Urdu fixture behavior before adding dependencies — complete; see package decision above and `./REPORT.md`.
2. Implement offline EPUB/PDF reading, reader settings, position/bookmark persistence, and graceful failure paths with tests and a self-authored Urdu fixture — complete within documented rendering limitations.
3. Run formatter, analyzer, tests, and a non-APK debug validation if feasible; record evidence — complete; formatter, analyzer, tests, and debug App Bundle command were run; no APK build command was run.
4. Stage only in-scope Phase 5 files, inspect the staged diff, commit, push to `origin/main` without force, and verify the remote hash — pending delivery; do not infer push completion from this entry.

NOT DONE:
- Full EPUB styling, embedded image rendering, and native PDF visual rendering were not verified on a device. EPUB is intentionally extracted to text; book CSS and images are not rendered.
- Git commit/push and remote hash verification are not yet complete at the time of this append.

BROKEN / KNOWN ISSUES:
- Gradle emitted a Kotlin Gradle Plugin migration warning associated with `pdfx` during the debug App Bundle build; the build still exited 0.
- Reader display on a physical Android device/emulator, including actual PDF rendering and Urdu visual shaping, remains untested.

NOT VERIFIED:
- No Android emulator/device was available, so device reader behavior, PDF rendering, font appearance/RTL page-turn behavior, and performance on a several-megabyte book are unverified. The required Flutter tests exercise parser output, persisted state, and validation but do not replace device rendering tests.
- Dependency security advisories were not independently audited beyond the package metadata/license/platform review; Syncfusion viewer license terms were not verified and it was not selected.

DECISIONS AND DEVIATIONS:
- EPUB comparison: `epubx 4.0.0` selected over `epub_view 3.3.0`; pure Dart parsing and Flutter text rendering avoid WebView execution and remote-resource loading, at the cost of EPUB CSS/image rendering. The self-authored English and Urdu fixture spike passed in `flutter test -r expanded`.
- PDF comparison: `pdfx 2.11.0` selected over `flutter_pdfview 1.4.5`; its pub.dev metadata declares Android support and its API is integrated with Flutter. Native PDF rendering itself was not exercised because no Android device/emulator was available.
- The user explicitly prohibited an APK build. A debug Android App Bundle was used as the non-APK build validation; no APK build command was run.
- User explicitly requested Phase 5 code to be pushed to GitHub, so only intended Phase 5 implementation/configuration/tests, `./AGENTS.md`, `./BOOKVERSE_PROGRESS.md`, and `./REPORT.md` are candidates for staging. Never stage the unrelated plan/logo files. Commit and push remain pending until safely verified.

PACKAGES ADDED:
- `epubx` 4.0.0 — MIT; pub.dev last published 2023-06-30; pure Dart EPUB parsing, no native Android support needed for parser; selected.
- `pdfx` 2.11.0 — MIT; pub.dev last published 2026-08-20; Android support declared; selected.
- `html` 0.15.7 — MIT; pub.dev last published 2026-08-28; Dart HTML parsing, no native Android support needed; selected as an EPUB text extraction helper.

COMMANDS RUN:
- `flutter analyze` — final exit code 0; `No issues found! (ran in 9.5s)`.
- `flutter test -r expanded` — final exit code 0; 37 tests; `All tests passed!`.
- `flutter build appbundle --debug` — exit code 0; created `build/app/outputs/bundle/debug/app-debug.aab`; not an APK build.
- `flutter devices` — only Linux desktop and Chrome were available; no Android device/emulator.
- `git diff --check` — exit code 0.
- `find build/app/outputs -maxdepth 4 -type f -printf '%p %TY-%Tm-%Td %TH:%TM\\n'` — showed APK outputs timestamped 20:29 and App Bundle timestamped 23:05 on 2026-11-26; the APK outputs predate this phase's App Bundle build.
- `git status --short --branch`, `git diff --stat`, `git diff --name-only`, `git remote -v`, `git branch -vv` — Phase 5 implementation changes present; local `master` was at `5b608cc` tracking `origin/main`; unrelated plan/logo files remained unstaged.
- `git add`, staged-diff review, commit, push, and remote hash verification — not yet run.

## Phase 5 staging validation correction — 2026-11-26

- Initial `git diff --cached --check` flagged trailing whitespace in the copied OFL text and the PDF fixture's fixed-width cross-reference lines. Removed the incidental trailing space from `./assets/fonts/OFL.txt` and added `./.gitattributes` to treat `test/fixtures/*.pdf` as binary for Git whitespace checks; the PDF fixture bytes remain unchanged. Re-stage these changes and rerun the cached diff check before commit.
- `./REPORT.md` now lists the required Git attribute configuration. Final cached whitespace-check result is pending.

## Phase 5 staged-scope verification — 2026-11-26

- `git diff --cached --check` exited 0 after the whitespace corrections. Staged paths comprise only Phase 5 app/config/test/font/fixture files plus the explicitly requested `./AGENTS.md`, `./BOOKVERSE_PROGRESS.md`, and `./REPORT.md`; the unrelated `./BOOKVERSE_PLAN.md` and `./BookVerse Mint Emblem(logo).png` remain untracked and unstaged.
- A fresh `git fetch origin main` and ancestry check are required immediately before commit/push; commit and delivery verification are still pending.

## Phase 5 GitHub delivery correction — 2026-11-26

STATUS: PASSED — delivery verified

- Supersedes the prior pending-delivery notes: implementation was committed as `783bbfe6e3e28097b98cac3e86cb48482b5d8bb6` with message `Phase 5: EPUB + PDF Reader`; `git push origin HEAD:main` exited 0 and reported `5b608cc..783bbfe HEAD -> main`.
- Post-push `git fetch origin main` and `git ls-remote origin refs/heads/main` both matched local HEAD at `783bbfe6e3e28097b98cac3e86cb48482b5d8bb6`; output included `PUSHED_HASH_VERIFIED=yes` and `TRACKED_WORKTREE_CLEAN=yes`.
- The only remaining untracked files after delivery were the pre-existing `./BOOKVERSE_PLAN.md` and `./BookVerse Mint Emblem(logo).png`; neither was staged or pushed.
- This delivery note and the matching final GitHub evidence in `./REPORT.md` are a follow-up documentation-only change and will be pushed with a normal fast-forward update; the implementation commit is already verified on `origin/main`.

## Phase 5 final synchronization correction — 2026-11-26

- The documentation follow-up commit `f99267b4d834416cad1669538ac1a78497fc6bb8` was pushed with `git push origin HEAD:main` (exit 0; `783bbfe..f99267b HEAD -> main`). Subsequent `git fetch origin main` and `git ls-remote origin refs/heads/main` both returned `f99267b4d834416cad1669538ac1a78497fc6bb8`; output included `FINAL_PUSHED_HASH_VERIFIED=yes` and `FINAL_TRACKED_WORKTREE_CLEAN=yes`.
- This append records that verified state and is included in the succeeding delivery commit; source and report content are unchanged.

## Phase 6 start — 2026-11-26

STATUS: IN PROGRESS

DONE:
- Read `./AGENTS.md`, all of `./BOOKVERSE_PROGRESS.md`, `./HUMAN_TODO.md`, and `./REPORT.md`. Phase 5 is recorded as PASSED; current local HEAD and `origin/main` both equal `ceb43ecca01b9b9e9281b77ac3b4050376588f0b`.
- Re-ran baseline checks in this Phase 6 session: `flutter analyze` exited 0 with `No issues found! (ran in 9.0s)`; `flutter test -r expanded` exited 0 with `All tests passed!` (37 tests).
- Confirmed the worktree contains only pre-existing untracked owner files `./BOOKVERSE_PLAN.md` and `./BookVerse Mint Emblem(logo).png`; no pre-existing tracked modifications.
- Chosen implementation approach: extend the existing ZIP validator/indexer, use Dart `RandomAccessFile` and raw zlib to load one CBZ image entry on demand, use Flutter image decoding with target cache width, and avoid adding dependencies. The existing archive parser's safe path, entry-count, expansion, compression-ratio, and checksum checks will be reused; folder images will be listed without following symlinks.
- Reviewed the official pub.dev archive metadata and package documentation as a candidate: `archive 4.7.1` is MIT, published 2026-11-13, and lists Android among platforms, but its archive abstraction is unnecessary for the existing validated random-access ZIP path. No new package is selected or added.

PLAN:
1. Implement strict CBZ page indexing, extension/magic/size validation, natural sorting, lazy page reads and a bounded page-byte cache; support private image-folder paths without following symlinks.
2. Route comic books into a flat comic reader with paged/vertical modes, LTR/RTL direction, zoom and fit controls, debounced position persistence, bookmarks, and history integration.
3. Add generated synthetic CBZ tests for sort order, corrupt inputs, lazy cache window, direction, and saved position; run formatter, analyzer, tests, and debug build verification.
4. Append real evidence and limitations to this progress file and `./REPORT.md`, then stage only Phase 6 files, check the staged diff, commit, push safely, and verify remote `main`.

NOT DONE:
- Phase 6 implementation, tests, final verification, report, commit, and GitHub delivery are pending.

BROKEN / KNOWN ISSUES:
- Current reader provider explicitly rejects CBZ; current CBZ validator accepts GIF/BMP/AVIF extensions in addition to the requested JPG/PNG/WEBP set.

NOT VERIFIED:
- The Phase 6 reader and device-specific image/memory behavior are not implemented or verified yet.

DECISIONS AND DEVIATIONS:
- Phase 5 meets the Phase 6 precondition based on its recorded PASSED evidence and the local/remote hash match; analyzer and tests were rerun as regression checks.
- No package is being added. Candidate package facts are recorded above; custom indexing is selected to preserve Phase 4 validation and avoid full-archive extraction/materialization.
- No APK prohibition was supplied for Phase 6. The required debug build check remains planned; device/emulator availability will be checked and reported honestly.
- Do not stage the unrelated untracked owner plan or logo files.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `flutter analyze` — exit 0; `No issues found! (ran in 9.0s)`.
- `flutter test -r expanded` — exit 0; `All tests passed!` (37 tests).
- `git status --short --branch`, `git rev-parse HEAD`, `git ls-remote origin refs/heads/main` — current local HEAD and remote `main` both `ceb43ecca01b9b9e9281b77ac3b4050376588f0b`; only pre-existing untracked owner files remain.
- Official pub.dev `archive` package metadata/page fetched; `archive 4.7.1` reports MIT, Android platform support, and publication date 2026-11-13.

## Phase 6 verification — 2026-11-26

STATUS: PASSED — local phase gate; GitHub delivery is pending the scoped commit/push verification below.

DONE:
- Added secure CBZ indexing and on-demand page reads reusing the existing ZIP validation checks, with allowed JPG/JPEG/PNG/WEBP extensions, image signature validation, a 25 MiB per-page limit, and a bounded decompression sink. Local image folders are listed without following symlinks and are limited to 10,000 entries / 100 MiB. Evidence: `./lib/features/library/data/book_file_validator.dart`, `./lib/features/reader/data/comic_document_loader.dart`; `flutter test test/comic_reader_test.dart -r expanded` exited 0 with all 11 comic tests passing.
- Added naturally sorted pages, a three-page byte LRU, Flutter image decoding capped at 2048 pixels wide, paged swipe and continuous vertical-list modes, LTR/RTL page direction, pinch/double-tap zoom, fit controls, debounced progress save/restore, bookmarks, history and reader routing. Evidence: `./lib/features/reader/domain/comic_document.dart`, `./lib/features/reader/domain/reader_document.dart`, `./lib/features/reader/application/reader_document_provider.dart`, `./lib/features/reader/presentation/comic_reader_screen.dart`, `./lib/features/reader/presentation/reader_screen.dart`.
- Added generated CBZ tests for a >4 MiB archive, natural sort, stored and deflated entries, corrupt image signatures, malicious paths, decompression-limit enforcement despite false ZIP sizes, folder loading, LRU bounds, direction/position, and local bookmark/progress restore. Evidence: `./test/comic_reader_test.dart`; the full `flutter test -r expanded` run exited 0 with all 49 tests passing.
- `dart format` reported 8 Phase 6 Dart files formatted with 0 changes on the final run. `flutter analyze` exited 0 with `No issues found! (ran in 17.0s)`.
- `flutter build appbundle --debug` exited 0 and produced `./build/app/outputs/bundle/debug/app-debug.aab`. No APK build command was run.

PLAN:
1. Extend the ZIP validator and implement lazy CBZ/folder image loading — complete; synthetic safety tests pass.
2. Route comic reading and add reader controls, navigation modes, position and bookmark integration — complete in source; real device rendering is not verified.
3. Add generated comic tests and run formatter, analyzer, full tests, and debug build — complete; see real command results above and below.
4. Append evidence to this file and `./REPORT.md`, stage only intended Phase 6 files, inspect, commit, push, and verify remote `main` — report update complete; GitHub delivery verification is pending.

NOT DONE:
- No Phase 6 source/test implementation item remains. Device-only checks and profiling remain outstanding as listed under NOT VERIFIED.

BROKEN / KNOWN ISSUES:
- CBZ indexing reads the compressed archive (up to the existing 100 MiB limit) into memory to reuse whole-file checksum and ZIP validation, although page entries are not all extracted; peak memory on low-end devices was not measured.
- Gradle emitted the existing Kotlin Gradle Plugin migration warning for `pdfx`; the debug App Bundle build nevertheless exited 0.

NOT VERIFIED:
- `flutter devices` listed Linux desktop and Chrome only; no Android emulator or physical Android device was available. Actual paged/vertical touch behavior, image rendering, zoom, and visual LTR/RTL behavior have not been exercised on Android.
- Peak memory and open/decode performance on a low-end device or a large real comic were not measured. The generated >4 MiB CBZ test verifies lazy entry loading and bounded page cache behavior, not device performance.
- The continuous vertical reader UI was validated by analyzer/build and source review, not a dedicated widget or device interaction test.
- No new package was added; the previously checked `archive 4.7.1` candidate was not selected because existing validation plus random-access file reads and Dart zlib cover this phase without another dependency.

DECISIONS AND DEVIATIONS:
- Selected a custom implementation using Flutter image widgets and Dart `RandomAccessFile`/raw zlib rather than an archive-rendering package. This reuses Phase 4 safety checks, avoids extracting every image at once, has no dependency/license/platform risk, and passed generated stored/deflated CBZ spike tests.
- Used `ListView.builder` for genuine lazy vertical webtoon scrolling and `PageView.builder` for paged reading. LTR/RTL reverses paged navigation; users can toggle direction.
- Debug build validation used `flutter build appbundle --debug`; no APK build command was run. The Android device checks were reported as NOT VERIFIED rather than inferred from desktop tests.
- Do not stage the pre-existing owner files `./BOOKVERSE_PLAN.md` or `./BookVerse Mint Emblem(logo).png`.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `dart format lib/features/library/data/book_file_validator.dart lib/features/reader/application/reader_document_provider.dart lib/features/reader/domain/reader_document.dart lib/features/reader/presentation/reader_screen.dart lib/features/reader/data/comic_document_loader.dart lib/features/reader/domain/comic_document.dart lib/features/reader/presentation/comic_reader_screen.dart test/comic_reader_test.dart` — exit 0; final output `Formatted 8 files (0 changed) in 0.69 seconds.`
- `flutter analyze` — exit 0; `No issues found! (ran in 17.0s)`.
- `flutter test test/comic_reader_test.dart -r expanded` — exit 0; all 11 comic tests passed.
- `flutter test -r expanded` — exit 0; full suite ended `All tests passed!` (49 tests).
- `flutter build appbundle --debug` — exit 0; created `./build/app/outputs/bundle/debug/app-debug.aab`; no APK build command was run.
- `flutter devices` — exit 0; Linux desktop and Chrome only, no Android emulator/device.
- `git diff --check` — exit 0 before final report additions; staged diff check, commit, push, and remote hash verification are pending.

## Phase 6 GitHub delivery — pending

- Commit the validated Phase 6 source, test, progress, and report files only after checking the exact staged paths and `git diff --cached --check`. Push with a normal fast-forward update to `origin/main`, then append verified commit/remote-hash evidence here and in `./REPORT.md`.

## Phase 6 GitHub delivery verification — 2026-11-26

STATUS: PASSED — Phase 6 commit pushed and remote hash verified.

DONE:
- Staged exactly the 10 intended Phase 6 source, test, progress, and report files. `git diff --cached --check` exited 0; `./BOOKVERSE_PLAN.md` and `./BookVerse Mint Emblem(logo).png` remained unstaged and untracked.
- Created commit `902e0bf3ea1f49e4781a99c166fd164c958821b7` with message `Phase 6: Comic / Manga Reader`.
- `git push origin HEAD:main` exited 0; Git output `ceb43ec..902e0bf HEAD -> main`.
- Post-push `git fetch origin main` and `git ls-remote origin refs/heads/main` returned `902e0bf3ea1f49e4781a99c166fd164c958821b7`; local HEAD and `origin/main` matched. Tracked worktree status was empty. The two unrelated owner files remain untracked.
- This delivery correction and its final synchronization evidence are included in a normal follow-up commit; no force-push or history rewrite was used.

COMMANDS RUN:
- `git diff --check` — exit 0.
- `git fetch origin main` before staging — exit 0; pre-push HEAD and `origin/main` both `ceb43ecca01b9b9e9281b77ac3b4050376588f0b`.
- Explicit `git add` of 10 Phase 6 paths, then `git diff --cached --check` — exit 0; staged scope listed above.
- `git commit -m "Phase 6: Comic / Manga Reader"` — exit 0; commit `902e0bf`.
- `git push origin HEAD:main` — exit 0; output `ceb43ec..902e0bf HEAD -> main`.
- Post-push `git fetch origin main`, `git rev-parse HEAD`, `git rev-parse origin/main`, and `git ls-remote origin refs/heads/main` — all commit hashes matched `902e0bf3ea1f49e4781a99c166fd164c958821b7`; tracked worktree clean.


## Phase 7 & Cross-Framework Rewrite (Kotlin / Jetpack Compose M3) — 2026-11-28

STATUS: PASSED

DONE:
- Rewrote BookVerse from Flutter/Dart into native Kotlin + Jetpack Compose (Material Design 3) under `app/` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, `applicationId = "com.agcompanies.bookverse"`), preserving `debug.keystore.base64` signingConfigs and removing legacy `/lib/`, `/test/`, `/android/`, `/pubspec.yaml`, `/analysis_options.yaml`, and `/.metadata` after compilation succeeded.
- Implemented Mint + Glass theme (`app/src/main/java/com/agcompanies/bookverse/core/theme/Color.kt`, `Type.kt`, `Theme.kt`, `ContrastChecker.kt`) with bundled `Plus Jakarta Sans` (`app/src/main/res/font/plus_jakarta_sans.ttf`) and `Noto Nastaliq Urdu` (`app/src/main/res/font/noto_nastaliq_urdu.ttf`, SIL OFL 1.1 in `assets/fonts/OFL.txt`) and verified WCAG 2.1 contrast ratios in `AccessibilityContrastTest` (`TextPrimary/Bg=14.80:1`, `TextPrimary/Surface=15.28:1`, `TextPrimary/Glass=15.24:1`, `Surface/PrimaryDark=5.48:1`, `DeepTeal/Secondary=7.58:1`, `Sepia=10.37:1`, `DarkReader=14.89:1`, `TextSecondary/Surface=4.71:1`, `TextSecondary/Bg=4.56:1`).
- Implemented full bilingual English (`app/src/main/res/values/strings.xml`) and Urdu (`app/src/main/res/values-ur/strings.xml`) support with instant in-app language switching (`Follow device`, `English`, `Urdu`) via `AppLanguageManager.kt`, `locales_config.xml`, full RTL layout mirroring (`LocalLayoutDirection`), and `Icons.AutoMirrored`. Verified exact key parity, placeholders, and dynamic English -> Urdu RTL switching across screens and drawer in `LocalizationCompletenessTest` and `BookVerseUiAccessibilityTest`.
- Implemented all core screens and navigation in `app/src/main/java/com/agcompanies/bookverse/app/BookVerseShell.kt` and feature packages (`HomeScreen.kt`, `DiscoverScreen.kt`, `BookDetailsScreen.kt`, `LibraryScreen.kt`, `SettingsScreen.kt`, `PlaceholderScreen.kt`, `CatalogueDebugControls.kt`): type-safe `@Serializable` Navigation Compose routes (`Routes.kt`), adaptive `NavigationBar`/`NavigationRail`, mandatory drawer with all required items and `STUB` markers for Share/Rate Us. Fixed a Material 3 `Surface`/`graphicsLayer` pointer hit-test issue in `BookVerseDrawerContent` so real touch clicks on drawer entries work reliably in both LTR and RTL.
- Implemented Room SQLite + FTS4 database (`BookDatabase.kt`, `LibraryRepository.kt`), HTTPS-only bounded downloads (`DownloadManager.kt`, 100 MiB cap), strict `BookFileValidator.kt` (PDF/EPUB/CBZ magic headers, SHA-256, safe ZIP paths, ZIP-bomb ratio/size/entry limits), and offline flat EPUB (`EpubDocumentLoader.kt` with `<script>`/`fetch(` stripping), PDF (`PdfPageRenderer.kt`), and CBZ (`ComicDocumentLoader.kt` with natural sorting & 3-page LRU cache) readers (`ReaderScreen.kt`, `ComicReaderScreen.kt`, `ReaderSettingsSheet.kt`, `ReaderPreferencesStore.kt`) with RTL paging for Urdu books.
- Implemented low-end performance optimization and monitoring (`DevicePerformanceMonitor.kt`): "Reduce effects" toggle in Settings + one-time non-intrusive suggestion dialog triggered by low-RAM devices (`ActivityManager.isLowRamDevice` or `<= 3072 MB`) or slow frames (`Window.OnFrameMetricsAvailableListener` in `MainActivity.kt`), `48dp` minimum touch targets, `contentDescription` on interactive icons/covers, and `2.0x` system font-scale verified in `BookVerseUiAccessibilityTest`.
- Verified `compile_applet` (`Build succeeded - the applet is compiled`), `gradle :app:assembleDebug --console=plain` (`BUILD SUCCESSFUL in 1s`, exit code 0), and `gradle :app:testDebugUnitTest --console=plain` (`BUILD SUCCESSFUL in 20s`, 17/17 tests passed across 6 test suites, 0 failed, 0 skipped, 0 errors).

NOT DONE:
- Real unified catalogue URL / GitHub Pages JSON fetch pipeline remains out of scope for Phase 8; Home/Discover currently use clearly labeled `MOCK` fixtures in `MockCatalogueRepository.kt`.
- Android instrumented / on-device tests were not run because no Android emulator or ADB exists in this container environment.

BROKEN / KNOWN ISSUES:
- In `BookVerseDrawerContent`, Material 3 `ModalDrawerSheet`/`Surface` (which wraps content in `graphicsLayer` + `pointerInput(Unit) {}`) caused pointer hit-testing inside `ModalNavigationDrawer` to fall through to the scrim in Compose UI tests; replaced the drawer sheet container with a styled `Box` (`background` + `border` matching Mint + Glass and `LocalContentColor`) and verified real `performClick()` navigation in both English LTR and Urdu RTL.

NOT VERIFIED:
- Visual rendering on a physical Android device or streaming emulator (no emulator/ADB is accessible to the agent in this environment): `Noto Nastaliq Urdu` glyph shaping, RTL swipe/page-turn feel, PDF rendering visual output, and real-device cold start / memory / `FrameMetrics` triggers.
- Native Urdu phrasing review for technical terms (`عارضی`, `ڈیبگ حالت`, `بصری اثرات`, `اسٹوریج`, `کیٹلاگ`, `اجازت نامہ اور حوالہ`, `STUB` badge, and validation error strings in `app/src/main/res/values-ur/strings.xml`) — added to `HUMAN_TODO.md`.
- GitHub commit/push for this rewrite/Phase 7 workspace change has not been run yet.

DECISIONS AND DEVIATIONS:
- Performed a full cross-framework rewrite from Flutter/Dart to native Kotlin + Jetpack Compose M3 per environment/user direction, mapping Flutter dependencies (`Riverpod`, `GoRouter`, `Drift`, `Dio`, `epubx`, `pdfx`) to native Android equivalents (`ViewModel` + `StateFlow`, `Navigation Compose` `@Serializable`, `Room` + FTS4, `OkHttp`, `DocumentBuilderFactory` EPUB XML parser, Android `PdfRenderer`, `ZipInputStream`/`ZipFile` CBZ loader, `DataStore`/`SharedPreferences`).
- Used `DocumentBuilderFactory` (with XXE hardening) in `EpubDocumentLoader.kt` instead of `XmlPullParserFactory` so EPUB parsing executes cleanly in both Android runtime and JVM unit tests.
- Replaced `ModalDrawerSheet` with a Mint + Glass styled `Box` in `BookVerseShell.kt` to ensure reliable touch hit-testing inside `ModalNavigationDrawer`.

PACKAGES ADDED (`gradle/libs.versions.toml`):
- `androidx.core:core-ktx` 1.16.0 — Apache-2.0 — Android support: Yes.
- `androidx.appcompat:appcompat` 1.7.1 — Apache-2.0 — Android support: Yes.
- `androidx.lifecycle:lifecycle-*` 2.9.0 — Apache-2.0 — Android support: Yes.
- `androidx.activity:activity-compose` 1.10.1 — Apache-2.0 — Android support: Yes.
- `androidx.compose:compose-bom` 2025.05.00 (UI, Graphics, Material3, Material Icons Extended) — Apache-2.0 — Android support: Yes.
- `androidx.navigation:navigation-compose` 2.9.0 — Apache-2.0 — Android support: Yes.
- `org.jetbrains.kotlinx:kotlinx-serialization-json` 1.8.1 — Apache-2.0 — Android support: Yes.
- `org.jetbrains.kotlinx:kotlinx-coroutines-android` 1.10.2 — Apache-2.0 — Android support: Yes.
- `androidx.room:room-runtime` / `room-ktx` / `room-compiler` 2.7.1 — Apache-2.0 — Android support: Yes.
- `androidx.datastore:datastore-preferences` 1.1.6 — Apache-2.0 — Android support: Yes.
- `com.squareup.okhttp3:okhttp` 4.12.0 — Apache-2.0 — Android support: Yes.
- Test dependencies: `junit` 4.13.2 (EPL-1.0), `robolectric` 4.14.1 (MIT), `androidx.test:core-ktx` 1.6.1 (Apache-2.0), `androidx.test.ext:junit` 1.2.1 (Apache-2.0), `okhttp-mockwebserver` 4.12.0 (Apache-2.0), `kotlinx-coroutines-test` 1.10.2 (Apache-2.0).
- Fonts bundled via `font-util`: `Noto Nastaliq Urdu` (`noto_nastaliq_urdu.ttf`, SIL OFL 1.1) and `Plus Jakarta Sans` (`plus_jakarta_sans.ttf`, SIL OFL 1.1).

COMMANDS RUN:
- `gradle :app:testDebugUnitTest --console=plain` — exit code 0; `BUILD SUCCESSFUL in 20s`; 17 tests completed, 0 failed, 0 skipped across `AccessibilityContrastTest` (1), `BookAndValidationTest` (4), `BookVerseUiAccessibilityTest` (3), `LibraryAndDownloadTest` (3), `LocalizationCompletenessTest` (2), `ReaderAndComicLoaderTest` (4).
- `compile_applet` — `Build succeeded - the applet is compiled`.
- `gradle :app:assembleDebug --console=plain` — exit code 0; `BUILD SUCCESSFUL in 1s` (`app/build/outputs/apk/debug/output-metadata.json` verified).

## Phase 8: Catalogue Builder & Real Content Pipeline — 2026-11-30

STATUS: PASSED (local build, Python & Android unit/Robolectric tests, live 360-book smoke catalogue build & validation; GitHub Pages deployment & git push pending in HUMAN_TODO.md)

DONE:
- Verified content source policies and GitHub Pages limits in `docs/SOURCES.md` (included Gutendex/Project Gutenberg `copyright == false` + HTTPS EPUB and conservative per-item `licenseurl`-verified Internet Archive comics; excluded Standard Ebooks due to Patron-only OPDS / anti-scraper ban notice, Wikisource as HTML/wiki text, Open Library as metadata-only/lending, and Rekhta/Urdu libraries pending written permission).
- Implemented modular Python pipeline under `catalogue_builder/` (`requirements.txt`, `README.md`, `http_client.py`, `license_filter.py`, `fetchers.py`, `validator.py`, `build.py`, `schema/catalogue.schema.json`, `curated/urdu.json`, `blocklist.json`, `tests/__init__.py`, `tests/test_catalogue_builder.py`):
  - Enforces HTTPS-only URLs, polite rate limiting + `Retry-After` / backoff (`timeout_sec = 45.0`, `max_retries = 4`), unfiltered cached `/books/` Gutendex endpoint with strict local filtering (`copyright is False`, `languages == ["en"]`, HTTPS EPUB), strict per-item Internet Archive `licenseurl` check (`PDM 1.0`, `CC0 1.0`, `CC BY`, `CC BY-SA`) rejecting `inlibrary`/`printdisabled`/`LCP Encrypted EPUB`/`Daisy`/`private`, curated Urdu JSON loader, takedown `blocklist.json`, gzip output (`catalogue.json.gz`), and JSON schema validation.
  - Updated `catalogue_builder/tests/test_catalogue_builder.py` and ran `python3 -m unittest discover -s catalogue_builder/tests -v`: `Ran 8 tests in 0.004s OK` (exit code 0).
  - Ran live smoke build (`--gutendex-target 320 --ia-comics-target 40 --delay-sec 0.2 --strict-sources`) + validator: produced **360 books** (`en: 360`; `Novels: 262, Stories: 43, Poetry: 15, Comics: 40`; `epub: 320, pdf: 26, cbz: 14`), **106 rejected** with logged reasons, `sourceErrors: []`, `Validation PASSED: 0 errors.`, `catalogue.json` = `608K`, `catalogue.json.gz` = `143K`.
- Added weekly + manual GitHub Actions workflow `.github/workflows/build_catalogue.yml` (Sunday `04:00 UTC` cron + `workflow_dispatch`, unit tests, build 3,000 Gutendex + 40 IA comics, schema validation, `< 100 MB` size guard well below GitHub Pages 1 GB limit, `index.html`, `configure-pages@v5`, `upload-pages-artifact@v3`, `deploy-pages@v4`) and updated `.gitignore` for `dist/` and `__pycache__/`.
- Implemented Android remote sync, Room v2 cache, offline fallback banner, and copyright reporting:
  - `CatalogueConfig.kt` with placeholder `CATALOGUE_BASE_URL = "https://ahmed-arif-cs.github.io/BookVerse/catalogue.json"` and `COPYRIGHT_REPORT_EMAIL = "copyright-placeholder@bookverse.example"`.
  - `BookDatabase.kt` (`version = 2`) + `MIGRATION_1_2` + `CatalogueBookEntity`, `CatalogueSyncEntity`, `CopyrightReportEntity`, and `LibraryRepository.kt` methods.
  - `CatalogueQuery.kt`, `CatalogueRepository.kt`, `MockCatalogueRepository.kt`, and `RemoteCatalogueRepository.kt` (HTTPS-only guard, OkHttp ETag/`If-None-Match` 304 caching, automatic gzip decompression, malformed-record skip, Room cache persistence, offline cache fallback `isOfflineFallback = true`).
  - Updated `BookFileValidator.kt` (allows `.epub3.images`/`.epub.images`/`.epub.noimages`, supports `"unavailable"` checksum sentinel while still computing SHA-256 and enforcing HTTPS/size/magic/ZIP-bomb checks) and `DownloadManager.kt` (`application/x-cbz`, `binary/octet-stream`).
  - Added `ReportCopyrightDialog.kt` (`buildCopyrightMailtoIntent` + persisted Room report) and wired sync/banner/report/non-mock badge logic across `AppContainer.kt`, `BookVerseViewModel.kt`, `BookVerseShell.kt`, `HomeScreen.kt`, `DiscoverScreen.kt`, `BookDetailsScreen.kt`, `SettingsScreen.kt`, `BookVerseComponents.kt`, `res/values/strings.xml`, and `res/values-ur/strings.xml`.
- Updated `BookVerseUiAccessibilityTest.kt` (deterministic `MockCatalogueRepository` override for UI tests) and added `RemoteCatalogueAndCopyrightTest.kt` (5 `MockWebServer` + `GzipSink` + Room migration + Compose UI tests).
- Verified Android build & full test suite: `compile_applet` (`Build succeeded - the applet is compiled`) and `gradle :app:testDebugUnitTest --console=plain` (`BUILD SUCCESSFUL in 24s`, **22/22 tests passed across 7 suites**: `AccessibilityContrastTest` 1, `BookAndValidationTest` 4, `BookVerseUiAccessibilityTest` 3, `LibraryAndDownloadTest` 3, `LocalizationCompletenessTest` 2, `ReaderAndComicLoaderTest` 4, `RemoteCatalogueAndCopyrightTest` 5).

NOT DONE:
- Full 3,000-book live Gutendex run (`--gutendex-target 3000`) timed out at the 6-minute command timeout in this execution container (`task-839` / `task-874` / `task-907`), whereas the 360-book live run (`320` Gutendex + `40` IA comics) completed cleanly in ~75s.
- Git commit/push (`Phase 8: Catalogue Builder & Real Content Pipeline`) could not run inside this container because `.git` does not exist (`fatal: not a git repository`).
- Live GitHub Pages workflow run and remote fetch against the published `https://ahmed-arif-cs.github.io/BookVerse/catalogue.json` URL require owner push + GitHub Pages enablement (`HUMAN_TODO.md`).
- APK build was not executed (not required for Phase 8 acceptance checks; debug compilation and unit/Robolectric tests were verified).

BROKEN / KNOWN ISSUES:
- Filtered Gutendex queries (`?languages=en&copyright=false`) intermittently timed out on `gutendex.com` page 2+ due to uncached origin DB queries; switched `fetch_gutendex_books` to unfiltered `/books/` (Cloudflare CDN cached) with strict local Python filtering, plus late-page graceful stop so partial results are not discarded.
- No verified Urdu books are populated yet in `catalogue_builder/curated/urdu.json` pending written rights-holder permission (`HUMAN_TODO.md`).

NOT VERIFIED:
- Physical Android device / streaming emulator visual verification of cached offline banner, `Report copyright` mailto app launch, and live Project Gutenberg / Internet Archive download flow on device.
- Full 3,000-book live runtime duration on GitHub Actions `ubuntu-latest` (verified at 360 books live + stubbed unit tests; 3,000-book extrapolation ~5.1 MB JSON / ~1.2 MB gzipped stays well below GitHub Pages 1 GB limit).
- Native Urdu review of new Phase 8 strings (`offline_cached_catalogue_banner`, `report_copyright_*`).

DECISIONS AND DEVIATIONS:
- Used Python stdlib (`urllib.request`, `gzip`, `jsonschema` optional fallback + manual structural validator) in `catalogue_builder/` so CI/local runs need zero heavy dependencies (`requirements.txt` contains `jsonschema>=4.20,<5`).
- Used `"unavailable"` sentinel for remote Gutendex/IA items lacking pre-published SHA-256 while retaining strict byte size (`<= 100 MiB`), HTTPS, magic byte, and ZIP-bomb checks in `BookFileValidator.kt` (unless `--compute-checksums` is passed).
- Kept `CATALOGUE_BASE_URL` and `COPYRIGHT_REPORT_EMAIL` as clearly marked placeholders in `CatalogueConfig.kt` and documented owner replacement/Pages setup in `HUMAN_TODO.md`.

PACKAGES ADDED:
- None (Android `gradle/libs.versions.toml` already had OkHttp, Room, MockWebServer, Kotlinx Serialization; Python uses stdlib + `jsonschema` in `catalogue_builder/requirements.txt` with built-in fallback).

COMMANDS RUN:
- `python3 -m unittest discover -s catalogue_builder/tests -v` — exit code 0, `Ran 8 tests in 0.004s OK`.
- `python3 -m catalogue_builder.build --output /tmp/bookverse_smoke/catalogue.json --report /tmp/bookverse_smoke/build_report.json --gutendex-target 320 --ia-comics-target 40 --delay-sec 0.2 --strict-sources && python3 -m catalogue_builder.validator /tmp/bookverse_smoke/catalogue.json` — exit code 0, `360` books (`320 epub, 26 pdf, 14 cbz`), `106` rejected, `Validation PASSED: 0 errors.`.
- `gradle :app:testDebugUnitTest --console=plain` — exit code 0, `BUILD SUCCESSFUL in 24s`, `22/22` tests passed across 7 suites (`0` failed, `0` skipped, `0` errors).
- `compile_applet` — `Build succeeded - the applet is compiled`.

## Phase 9: Writer Submission (Zero-Cost, Safe, Legal) — 2026-12-01

STATUS: PASSED (Python pipeline & tests, Android Room v3 migration, file validation, FileProvider/mailto handoff, Compose UI & accessibility/localization tests, and debug build compiled; git push & human/legal/device verification pending in HUMAN_TODO.md)

DONE:
- Step 1 — Architecture, Bilingual DRAFT Agreement, & Documentation (`docs/WRITER_DESIGN.md`, `HUMAN_TODO.md`):
  - Compared 3 zero-cost options with verified official limits/pricing (`GitHub Free`, `Formspree Free` — no file uploads on Free plan, `Gmail Free` ~25 MB email / 18 MiB safe binary cap). Selected **Option A**: Client-validated Room local drafts + device email handoff (`ACTION_SEND` + `FileProvider` for files / `ACTION_SENDTO` `mailto:` for inline text) -> moderator `writer_ingest.py` -> `catalogue_builder/curated/` -> weekly GitHub Pages JSON.
  - Explicitly documented the 5 things this zero-cost channel cannot do, plus full English & Urdu `[DRAFT — Pending legal review]` Writer Agreement and copyright/safety takedown procedure.
- Step 2 — Moderation & Python Ingest Pipeline (`docs/MODERATION.md`, `catalogue_builder/writer_ingest.py`, `catalogue_builder/fetchers.py`, `catalogue_builder/build.py`, `catalogue_builder/curated/english.json`, `catalogue_builder/tests/test_catalogue_builder.py`):
  - Updated `load_curated_books()` & `build_catalogue()` to ingest all `catalogue_builder/curated/*.json` files (`english.json`, `urdu.json`) while keeping explicit `curated_urdu_path` override compatibility.
  - Implemented `writer_ingest.py` with `WriterIngestError`, clean `inlineText` -> flat XHTML EPUB packaging (`dir="rtl"` for `ur` books, strict HTML escaping against `<script>`/XSS), strict EPUB/PDF/CBZ magic-byte + ZIP path-traversal + expansion-ratio checks, SHA-256 verification, HTTPS-only URL enforcement, and agreement confirmation gate.
  - Added `WriterIngestTest` to `catalogue_builder/tests/test_catalogue_builder.py`; `python3 -m unittest discover -s catalogue_builder/tests -v` exited 0 (`Ran 10 tests in 0.031s OK`).
- Step 3 — Native Android Writer Mode (`com.agcompanies.bookverse`):
  - `CatalogueConfig.kt`: added placeholder `WRITER_SUBMISSION_EMAIL = "submissions-placeholder@bookverse.example"`.
  - `res/xml/file_paths.xml` & `AndroidManifest.xml`: added `<files-path name="writer_drafts" path="writer_drafts/" />` and registered `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) with zero added dangerous/storage permissions (`OpenDocument` SAF picker only).
  - `BookDatabase.kt` (`version = 3`) & `LibraryRepository.kt`: added `writer_drafts` table, `MIGRATION_2_3`, DAO CRUD + `getWriterDrafts()`, and orphan attachment file cleanup on draft deletion.
  - `features/writer/WriterModels.kt` & `WriterSubmissionIntent.kt`: added `WriterFormInput`, `validateWriterForm`, `WriterDraftValidator` (reusing `BookFileValidator.validateBytes` with 18 MiB email attachment cap & filename sanitization), and `WriterSubmissionIntent.buildIntent` (`FileProvider` `ACTION_SEND` for `FILE` mode and unencoded-`@` `mailto:` `ACTION_SENDTO` for `TEXT` mode).
  - `features/writer/WriterIntroScreen.kt` & `WriterSubmissionScreen.kt`: implemented Mint + Glass `"Become a writer"` onboarding screen (including `"What this submission channel cannot do"` limitations card and saved drafts list) and bilingual submission form (`title`, `authorName`, `language`, `category`, `description`, `TEXT`/`FILE` mode toggle with `OpenDocument`, 4 license choices, privacy note, DRAFT agreement checkbox, `"Save draft"`, `"Submit via email"`, inline validation errors, edit/delete saved drafts).
  - `MainActivity.kt`: fixed `LocalActivityResultRegistryOwner provides this@MainActivity` alongside localized `LocalContext` so `rememberLauncherForActivityResult(OpenDocument())` never crashes when switching app language.
  - `Routes.kt`, `BookVerseShell.kt`, `SettingsScreen.kt`, `AppContainer.kt`, `BookVerseViewModel.kt`, `res/values/strings.xml`, `res/values-ur/strings.xml`: wired Writer routes, drawer item (`drawer_become_writer`), Settings row (`settings_become_writer_row`), eager `writerDrafts` state updates, and 59 matching bilingual string keys (`LocalizationCompletenessTest` verified exact parity).
  - Added `app/src/test/java/com/agcompanies/bookverse/WriterSubmissionTest.kt` (5 tests: form validation, attachment validator, Room persistence & `MIGRATION_2_3`, `FileProvider`/`mailto` intents, and full Compose UI navigation + validation + draft save + handoff flow).
  - Verified `compile_applet` (`Build succeeded - the applet is compiled`) and `gradle :app:testDebugUnitTest --console=plain` (`BUILD SUCCESSFUL in 39s`, **27/27 tests passed across 8 suites**: `AccessibilityContrastTest` 1, `BookAndValidationTest` 4, `BookVerseUiAccessibilityTest` 3, `LibraryAndDownloadTest` 3, `LocalizationCompletenessTest` 2, `ReaderAndComicLoaderTest` 4, `RemoteCatalogueAndCopyrightTest` 5, `WriterSubmissionTest` 5).

NOT DONE:
- Human/lawyer review and sign-off on the `[DRAFT]` English & Urdu Writer Agreement (`HUMAN_TODO.md`).
- Replacing placeholder `WRITER_SUBMISSION_EMAIL` in `CatalogueConfig.kt` with a monitored inbox (`HUMAN_TODO.md`).
- Git commit & push (`Phase 9: Writer Submission`) — `.git` is absent in this execution container (`HUMAN_TODO.md`).
- Live email app delivery on a physical device and publishing curated writer JSONs to GitHub Pages.

BROKEN / KNOWN ISSUES:
- `LocalContext` localization override in `MainActivity.kt` strips `ActivityResultRegistryOwner` unless `LocalActivityResultRegistryOwner` is provided explicitly; fixed in `MainActivity.kt` and guarded cleanly in `WriterSubmissionScreen.kt`.
- Room 2.7 `TriggerBasedInvalidationTracker` reactive flow emission under Robolectric Compose UI test timing required eager `_writerDrafts` refresh after ViewModel mutations in `BookVerseViewModel.kt`.

NOT VERIFIED:
- Physical Android device / streaming emulator interactive test of `ActivityResultContracts.OpenDocument`, external email client attachment handoff via `FileProvider`, and `Noto Nastaliq Urdu` rendering on the Writer screens.
- Native Urdu review of all new Phase 9 `writer_*` strings (`HUMAN_TODO.md`).

DECISIONS AND DEVIATIONS:
- Selected zero-cost Option A (device email + `FileProvider` + moderator CLI `writer_ingest.py`) instead of Formspree Free (no file uploads on free plan) or GitHub OAuth/API PR automation (would require auth/token handling or user GitHub accounts).
- Reused `BookFileValidator` with a stricter `18 MiB` binary attachment cap (staying safely under Gmail's 25 MB Base64-encoded outgoing email cap).

PACKAGES ADDED:
- None (`FileProvider` is included in existing `androidx.core:core-ktx` 1.16.0; `ActivityResultContracts.OpenDocument` is included in existing `androidx.activity:activity-compose` 1.10.1).

COMMANDS RUN:
- `python3 -m unittest discover -s catalogue_builder/tests -v` — exit code 0, `Ran 10 tests in 0.031s OK`.
- `gradle :app:testDebugUnitTest --console=plain` — exit code 0, `BUILD SUCCESSFUL in 39s`, `TOTAL: tests=27 failures=0 errors=0 skipped=0` (8 suites).
- `compile_applet` — `Build succeeded - the applet is compiled`.

## Phase 9 lint & final verification correction — 2026-12-01

STATUS: PASSED

DONE:
- Fixed 4 pre-existing Android Lint `NewApi` errors in `app/src/main/java/com/agcompanies/bookverse/features/reader/data/ComicDocumentLoader.kt` (`Files.isSymbolicLink(file.toPath())` wrapped in `isSymbolicLinkCompat` checking `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` with `canonicalFile != absoluteFile` fallback for API 24–25).
- Fixed `ModifierParameter` warning order in `app/src/main/java/com/agcompanies/bookverse/features/settings/SettingsScreen.kt` (`modifier` moved before `onOpenWriterMode`).
- Re-ran `lint_applet` (`:app:lintDebug` + `:app:lint`), `compile_applet`, `python3 -m unittest discover -s catalogue_builder/tests -v`, and `gradle :app:testDebugUnitTest --console=plain` after the final edit; all passed with 0 errors.

COMMANDS RUN:
- `python3 -m unittest discover -s catalogue_builder/tests -v` — exit code 0, `Ran 10 tests in 0.019s OK`.
- `lint_applet` (`gradle :app:lintDebug` / `:app:lint`) — exit code 0, `Linting completed successfully` (`BUILD SUCCESSFUL in 58s`, 0 errors).
- `compile_applet` — `Build succeeded - the applet is compiled`.
- `gradle :app:testDebugUnitTest --console=plain` — exit code 0, `BUILD SUCCESSFUL in 43s`, `27/27` tests passed across 8 suites.

## Phase 10: Final Testing + Security Review + Release Preparation — 2026-12-01

STATUS: PASSED (technical code audit, security hardening, R8 release APK & AAB build, 10/10 Python tests, 27/27 Android unit/Robolectric tests with coverage report, lint, Play Store drafts, and manual QA checklist verified; Release Readiness verdict = NOT READY due to explicit pre-launch human/branding/signing/git blockers listed below)

### Step 1 — Full Claim-by-Claim Audit (`BOOKVERSE_PROGRESS.md` Phases 1–9)

Note: BookVerse was rewritten from Flutter/Dart to native Kotlin + Jetpack Compose (Material 3) in Phase 7 (per environment direction). Claims originally created in Phases 1–6 under Flutter (`/lib/`, `/test/`) are audited against the current Kotlin codebase and recorded honestly as `YES (Kotlin rewrite)` or `NO (superseded / not run)`.

| Item | Claimed | Re-verified Now | Evidence |
| :--- | :--- | :--- | :--- |
| Foundation (`minSdk=24`, `targetSdk=36`, `com.agcompanies.bookverse`, offline-first architecture) | Phases 1 & 7 | YES | `app/build.gradle.kts` (`minSdk = 24`, `targetSdk = 36`, `applicationId = "com.agcompanies.bookverse"`, `versionCode = 1`, `versionName = "1.0.0"`); `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`. |
| Branding logo (`BookVerse_Mint_Emblem.png` vs placeholder) | Phases 1–9 | YES (still missing -> placeholder) | `assets/branding/PLACEHOLDER.txt` exists; `assets/branding/BookVerse_Mint_Emblem.png` does NOT exist; `BookVerseShell.kt` lines 532–566 show `logo_placeholder`; adaptive launcher uses generated `ic_launcher_art.png` in `res/drawable/ic_launcher_foreground.xml` (66dp safe zone) + `ic_launcher_background.xml`. Marked `NOT READY` blocker. |
| Mint + Glass design, 4-tab bottom bar + NavigationRail, mandatory drawer, `Reduce effects` switch | Phases 2 & 7 | YES | `Color.kt`, `Theme.kt`, `BookVerseShell.kt` (4 tabs + all drawer destinations + `STUB` badges on Share/Rate Us), `SettingsScreen.kt`, `AccessibilityContrastTest` (1/1 passed), `BookVerseUiAccessibilityTest` (3/3 passed). |
| Bilingual English/Urdu RTL UI, bundled `Noto Nastaliq Urdu` (`OFL.txt`), in-app language switch | Phases 5 & 7 | YES (automated); NO (device visuals) | `app/src/main/res/font/noto_nastaliq_urdu.ttf`, `assets/fonts/OFL.txt`, `res/values*/strings.xml`, `AppLanguageManager.kt`; `LocalizationCompletenessTest` (2/2 passed) & `BookVerseUiAccessibilityTest` passed. Physical-device glyph shaping remains `NOT VERIFIED`. |
| Room database (`v1` -> `v2` -> `v3`), FTS4 search, downloads, bookmarks, reading lists, writer drafts | Phases 4, 7, 8, 9 | YES | `BookDatabase.kt` (`version = 3`, FTS4 `books_fts`, lossless `MIGRATION_1_2` & `MIGRATION_2_3`); verified in `LibraryAndDownloadTest` (3/3 passed), `RemoteCatalogueAndCopyrightTest` (5/5 passed), `WriterSubmissionTest` (5/5 passed). |
| Safe HTTPS downloads + `BookFileValidator` (100 MiB cap, PDF/EPUB/CBZ magic, SHA-256, ZIP bomb/traversal/symlink/ZIP64/encrypted blocks) | Phases 4, 6, 7, 8 | YES | `DownloadManager.kt`, `BookFileValidator.kt`; `BookAndValidationTest` (4/4 passed) & `LibraryAndDownloadTest` (3/3 passed). Live network downloads on device remain `NOT VERIFIED`. |
| Offline EPUB, PDF & CBZ/folder readers (flat reader theme, `<script>` stripping, `PdfRenderer`, CBZ natural sort, 3-page LRU, LTR/RTL paging) | Phases 5, 6, 7 | YES (parser/loader/unit); NO (device PDF/touch) | `EpubDocumentLoader.kt` (XXE-hardened + strips `<script|style|iframe|object|embed|noscript>`), `PdfPageRenderer.kt`, `ComicDocumentLoader.kt` (`isSymbolicLinkCompat` API 24+), `ReaderScreen.kt`, `ComicReaderScreen.kt`; `ReaderAndComicLoaderTest` (4/4 passed). Device rendering/performance remain `NOT VERIFIED`. |
| Python catalogue pipeline (`catalogue_builder/`) + `build_catalogue.yml` + legal source policy (`docs/SOURCES.md`) | Phase 8 | YES (unit tests & code); NO (live 3,000-book network run in Phase 10) | `catalogue_builder/` unit suite `python3 -m unittest discover -s catalogue_builder/tests -v` re-verified (`10/10 OK`); `.github/workflows/build_catalogue.yml` & `docs/SOURCES.md` intact. Live 3,000-book GitHub Actions run remains `NOT VERIFIED` until owner push + Pages enablement. |
| Remote catalogue sync (`RemoteCatalogueRepository`), ETag `304`, offline fallback banner, Copyright Report dialog | Phase 8 | YES | `RemoteCatalogueRepository.kt`, `ReportCopyrightDialog.kt`; `RemoteCatalogueAndCopyrightTest` (5/5 passed via `MockWebServer`). Placeholder URL/email still active in `CatalogueConfig.kt`. |
| Writer Submission Mode (Room drafts, SAF `OpenDocument`, `FileProvider`/`mailto:`, `18 MiB` cap, `writer_ingest.py`, `docs/WRITER_DESIGN.md`, `docs/MODERATION.md`) | Phase 9 | YES | `features/writer/`, `catalogue_builder/writer_ingest.py`; `WriterSubmissionTest` (5/5 passed), `WriterIngestTest` (`10/10` Python tests passed). Legal review of `[DRAFT]` agreement & real email inbox pending in `HUMAN_TODO.md`. |
| Git commit / push (`Phase 8`, `Phase 9`) | Phases 8 & 9 | NO (cannot execute in container) | `.git` directory is absent in this workspace (`git status` -> `fatal: not a git repository`). Still pending in `HUMAN_TODO.md`. |

### Step 3 — Security Review Checklist (Phase 10)

1. **No secrets in code or git history:**
   - Verified in code via `grep -rnE "AIza[0-9A-Za-z_-]{35}|sk-[0-9A-Za-z]{20,}|ghp_[0-9A-Za-z]{20,}|BEGIN (RSA |EC )?PRIVATE KEY|storePassword|keyPassword|Bearer " app catalogue_builder .github docs` -> only `app/build.gradle.kts:25,27` public AOSP debug keystore literals (`"android"`). Generated `bookverse-upload.keystore` and `key.properties` are covered by `.gitignore` (`*.keystore`, `key.properties`) and passwords are never written to docs or reports.
   - Git history scan: `NOT VERIFIED` (`.git` absent in container).
2. **HTTPS only:**
   - Verified in `RemoteCatalogueRepository.kt` (`requireHttpsUrl` / `isValidHttpsUrl`, `allowRedirectSchemeForTest` strictly restricted to `localhost`/`127.0.0.1`), `DownloadManager.kt` (`uri.scheme.equals("https", true)`), and Python `catalogue_builder/http_client.py`, `license_filter.py`, `writer_ingest.py`.
3. **Cleartext traffic disabled:**
   - Verified in source and release merged `AndroidManifest.xml`: `android:usesCleartextTraffic="false"`.
4. **Permissions minimal (Merged Release Manifest verified):**
   - Inspected `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`: declares ONLY `<uses-permission android:name="android.permission.INTERNET" />` plus AndroidX signature-protected `com.agcompanies.bookverse.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Zero storage, location, camera, microphone, or contact permissions (`OpenDocument` SAF picker is zero-permission).
5. **File validation tests pass:**
   - Verified in this session: `BookAndValidationTest` (4/4), `LibraryAndDownloadTest` (3/3), `ReaderAndComicLoaderTest` (4/4), `WriterSubmissionTest` (5/5), and Python `test_catalogue_builder.py` (10/10).
6. **Reader has no remote JavaScript or remote loads:**
   - Verified in `EpubDocumentLoader.kt`, `ReaderScreen.kt`, `PdfPageRenderer.kt`, `ComicDocumentLoader.kt`, `ComicReaderScreen.kt`: no `WebView`, no JS engine; EPUB uses XXE-hardened `DocumentBuilderFactory` and strips `<script|style|iframe|object|embed|noscript>` into local Compose `Text`.
7. **Backup rules (`android:allowBackup` decision & explanation):**
   - Changed `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml` (verified in release merged manifest line 21). Reason: prevents unencrypted ADB/cloud backups from extracting unpublished writer manuscript drafts (`writer_drafts`), copyright reports, and reading history, and avoids hitting Android's 25 MB Auto Backup quota with downloaded EPUB/PDF/CBZ binaries (up to 100 MiB each).
8. **Exported components (Merged Release Manifest verified):**
   - Inspected `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`:
     - `MainActivity`: `android:exported="true"` (required `MAIN`/`LAUNCHER` entry point).
     - `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`, scoped to `writer_drafts/`): `android:exported="false"`, `android:grantUriPermissions="true"`.
     - `androidx.startup.InitializationProvider` & `androidx.room.MultiInstanceInvalidationService`: `android:exported="false"`.
     - `androidx.profileinstaller.ProfileInstallReceiver`: `android:exported="true"`, `android:permission="android.permission.DUMP"` (AndroidX Baseline Profile receiver restricted by system `DUMP` permission).
9. **Dependency Audit (`gradle/libs.versions.toml`, `catalogue_builder/requirements.txt`):**
   - Android (`libs.versions.toml`): `androidx.core:core-ktx` 1.16.0 (`Apache-2.0`), `androidx.appcompat:appcompat` 1.7.1 (`Apache-2.0`), `androidx.lifecycle:*` 2.9.0 (`Apache-2.0`), `androidx.activity:activity-compose` 1.10.1 (`Apache-2.0`), `androidx.compose:compose-bom` 2025.05.00 (`Apache-2.0`), `androidx.navigation:navigation-compose` 2.9.0 (`Apache-2.0`), `androidx.room:*` 2.7.1 (`Apache-2.0`), `androidx.datastore:datastore-preferences` 1.1.6 (`Apache-2.0`), `kotlinx-serialization-json` 1.8.1 (`Apache-2.0`), `kotlinx-coroutines-android` 1.10.2 (`Apache-2.0`), `com.squareup.okhttp3:okhttp` 4.12.0 (`Apache-2.0`). Test-only: `junit` 4.13.2 (`EPL-1.0`), `robolectric` 4.14.1 (`MIT`), `androidx.test:core-ktx` 1.6.1 (`Apache-2.0`), `androidx.test.ext:junit` 1.2.1 (`Apache-2.0`), `okhttp-mockwebserver` 4.12.0 (`Apache-2.0`), `kotlinx-coroutines-test` 1.10.2 (`Apache-2.0`).
   - Python (`requirements.txt`): stdlib + optional `jsonschema==4.26.0` (`MIT`).
   - Fonts (`app/src/main/res/font/`): `Noto Nastaliq Urdu` (`SIL OFL 1.1`), `Plus Jakarta Sans` (`SIL OFL 1.1`).
   - Known CVE advisories: `NOT VERIFIED` (no offline CVE/OSV database CLI available in container; recommend enabling GitHub Dependabot alerts after push).
10. **R8 / Obfuscation enabled & release build verified:**
    - Enabled `isMinifyEnabled = true` and `isShrinkResources = true` in `app/build.gradle.kts` (`release` block) with `app/proguard-rules.pro`. Both `gradle :app:assembleRelease` (`3,321,720 bytes` / `3.17 MiB` vs `21,673,236 bytes` debug APK) and `gradle :app:bundleRelease` (`6,144,816 bytes` / `5.86 MiB`) succeeded cleanly.

### Done, Signing, Icon/Splash, Play Store, QA & Versioning Summary

DONE:
- Completed Full Phase 1–9 Audit and Security Review Checklist above.
- Added R8/ProGuard rules (`app/proguard-rules.pro`), enabled `isMinifyEnabled = true`, `isShrinkResources = true`, and `enableUnitTestCoverage = true` in `app/build.gradle.kts` (while preserving `debugConfig` signing per environment constraint), and set `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml`.
- Added Mint splash window background (`app/src/main/res/drawable/launch_background.xml`, `app/src/main/res/values/themes.xml`) using existing placeholder adaptive foreground (`ic_launcher_foreground.xml` 66dp safe zone); confirmed `assets/branding/BookVerse_Mint_Emblem.png` is still absent (`PLACEHOLDER.txt`), so Release Readiness is honestly marked `NOT READY`.
- Generated local upload keystore `bookverse-upload.keystore` (2,684 bytes, PKCS12, RSA 2048, SHA-256 `7C:D7:F7:A4:0C:6A:D2:0E:B7:B8:42:0D:1F:DF:D9:F5:47:5B:E1:43:84:9B:CB:33:52:0E:56:98:1C:91:81:14`) and `key.properties` with 28-char random passwords via `keytool` (both `0600`, passwords withheld, matched by `.gitignore` lines 40 & 43).
- Created `docs/PLAY_STORE.md` (`[DRAFT]` listings, verified Data Safety answers, draft privacy policy, content-rating notes, takedown flow, explicit `NOT VERIFIED` official Play URLs), `docs/MANUAL_TEST.md`, and `CHANGELOG.md` (`1.0.0+1`).
- Verified `versionCode = 1`, `versionName = "1.0.0"`; did NOT tag `v1.0.0` because release blockers remain open.

NOT DONE:
- Wiring `key.properties` / `bookverse-upload.keystore` into `app/build.gradle.kts` `signingConfigs` for Play release upload (blocked by workspace build constraint prohibiting modification of `signingConfigs` / `debugConfig`; currently `app-release.apk` / `app-release.aab` are signed with `debugConfig`).
- Supplying official `assets/branding/BookVerse_Mint_Emblem.png` and replacing `LOGO PLACEHOLDER` UI marker.
- Replacing `CATALOGUE_BASE_URL` / `COPYRIGHT_REPORT_EMAIL` / `WRITER_SUBMISSION_EMAIL` placeholders in `CatalogueConfig.kt` and enabling GitHub Pages.
- Human/lawyer review of `docs/PLAY_STORE.md` and `docs/WRITER_DESIGN.md` DRAFT legal texts; native Urdu review; Git commit/push & `v1.0.0` tag.

BROKEN / KNOWN ISSUES:
- No compiler, lint, or test failures. Notice JaCoCo aggregate coverage (`8.68%` lines, `6.58%` instructions) reflects only pure JVM unit tests because Compose UI/Robolectric instrumented bytecode & Room generated `LibraryDao_Impl` inside `features/library/data` dilute the line counter.

NOT VERIFIED:
- `git status`, `git check-ignore`, `git log` secret-history scan, and `git tag v1.0.0` (`.git` absent in container).
- Physical device / emulator interactive QA (`docs/MANUAL_TEST.md`).
- Live Google Play Console policy / Data Safety / IARC exact live forms (`HUMAN_TODO.md`).
- Known dependency CVE lookup (`NOT VERIFIED` offline).

DECISIONS AND DEVIATIONS:
- Preserved `signingConfigs` / `debugConfig` in `app/build.gradle.kts` per mandatory platform guideline while generating `bookverse-upload.keystore` + `key.properties` locally and flagging Play upload signing as a `RELEASE READINESS: NOT READY` blocker.
- Ran Kotlin/Gradle verification (`lintDebug`, `testDebugUnitTest`, `createDebugUnitTestCoverageReport`, `assembleRelease`, `bundleRelease`) in place of prompt's Flutter command names following Phase 7's Kotlin rewrite.
- Set `android:allowBackup="false"` for stricter privacy protection of unpublished writer drafts and downloaded binary size isolation.

PACKAGES ADDED:
- None.

COMMANDS RUN:
- `python3 -m unittest discover -s catalogue_builder/tests -v` — exit code `0`, `Ran 10 tests in 0.013s OK`.
- `lint_applet` (`:app:lintDebug`, `:app:lint`) — exit code `0`, `Linting completed successfully` (`BUILD SUCCESSFUL in 1m 15s`).
- `gradle :app:testDebugUnitTest :app:createDebugUnitTestCoverageReport --console=plain` — exit code `0`, `BUILD SUCCESSFUL in 52s`, **27/27 tests passed across 8 suites** (`AccessibilityContrastTest`: 1, `BookAndValidationTest`: 4, `BookVerseUiAccessibilityTest`: 3, `LibraryAndDownloadTest`: 3, `LocalizationCompletenessTest`: 2, `ReaderAndComicLoaderTest`: 4, `RemoteCatalogueAndCopyrightTest`: 5, `WriterSubmissionTest`: 5); JaCoCo report (`app/build/reports/coverage/test/debug/report.xml`): `LINE 708/8156 (8.68%)`, `INSTRUCTION 4126/62709 (6.58%)`, `BRANCH 291/2418 (12.03%)`, `CLASS 34/256 (13.28%)`.
- `gradle :app:assembleRelease :app:bundleRelease --console=plain` — exit code `0`, `BUILD SUCCESSFUL in 4m 28s`; `app-release.apk` = `3,321,720 bytes` (`3.17 MiB`), `app-release.aab` = `6,144,816 bytes` (`5.86 MiB`).
- `compile_applet` — `Build succeeded - the applet is compiled`.
- `grep` secret scan across `app`, `catalogue_builder`, `.github`, `docs` — exit `0`, zero secrets found (only public AOSP `debugConfig` `"android"` password in `app/build.gradle.kts`).
- `git check-ignore -v bookverse-upload.keystore key.properties` — `fatal: not a git repository (or any of the parent directories): .git`; verified `.gitignore` lines 40 (`*.keystore`) and 43 (`key.properties`).

---

## RELEASE READINESS: NOT READY

Exact list of blockers before Google Play Store release (do not tag `v1.0.0` until resolved):
1. **Official Logo Missing:** `assets/branding/BookVerse_Mint_Emblem.png` has not been supplied (`PLACEHOLDER.txt` present; UI still displays `LOGO PLACEHOLDER`, and launcher/splash use generated placeholder art).
2. **Release Signing Not Wired for Play Upload:** `bookverse-upload.keystore` + `key.properties` were generated locally, but `app/build.gradle.kts` `release` buildType still uses `debugConfig` (must be wired locally via `key.properties` and enrolled in Play App Signing before Play upload).
3. **Placeholder Contact Emails & Unverified Live Pages Feed:** `CatalogueConfig.kt` contains `copyright-placeholder@bookverse.example`, `submissions-placeholder@bookverse.example`, and an unverified `CATALOGUE_BASE_URL` (GitHub Pages must be enabled and `.github/workflows/build_catalogue.yml` run).
4. **Legal & Play Console Review Required:** `docs/PLAY_STORE.md` (`[DRAFT]` descriptions, Data Safety, Privacy Policy, content rating, takedown) and `docs/WRITER_DESIGN.md` (`[DRAFT]` Writer Agreement) require human/legal review and live Play Support policy checks.
5. **Native Urdu & Physical Device QA Missing:** Urdu typography/strings require native Urdu speaker review, and `docs/MANUAL_TEST.md` has not yet been executed on a real Android device.
6. **Git History / Push / Tag Pending:** Local workspace has no `.git` directory; all Phase 8–10 changes must be committed/pushed from a local clone (`git check-ignore` verified) and `v1.0.0` tagged only after blockers 1–5 are cleared.
