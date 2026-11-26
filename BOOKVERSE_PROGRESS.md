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
