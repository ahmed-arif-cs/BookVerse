# BookVerse — Google Play Store Readiness Package (`[DRAFT — Human & Legal Review Required]`)

> **IMPORTANT DISCLAIMER (NOT LEGAL ADVICE):** Every listing description, privacy policy, Data Safety answer, content-rating note, and copyright procedure below is a **DRAFT** prepared for pre-release review. **You are responsible for having a qualified human reviewer and/or legal counsel verify every item against current Google Play Developer Program policies before submitting to Google Play Console.**
>
> **NOT VERIFIED AGAINST LIVE GOOGLE PLAY CONSOLE / POLICY DOCS (verify on official pages before launch):**
> - Exact current Google Play Data Safety questionnaire wording & category checkboxes: https://support.google.com/googleplay/android-developer/answer/10787469
> - Current Google Play Target API level & Android App Bundle requirements: https://developer.android.com/google/play/requirements/target-api
> - Google Play Content Rating (IARC) exact questionnaire questions in Play Console: https://support.google.com/googleplay/android-developer/answer/9859655
> - Google Play Intellectual Property / DMCA & UGC compliance review requirements: https://support.google.com/googleplay/android-developer/answer/9888072

---

## 1. App Title & Descriptions (`[DRAFT]`)

- **App Name (30 chars max — verified compliant: 9 chars, no emojis, no ALL CAPS, no "Free"/"Best"/"#1" buzzwords):**
  `BookVerse`
- **Short Description (80 chars max — 76 chars):**
  `Read public-domain English and Urdu books offline in EPUB, PDF, and CBZ.`
- **Full Description (`[DRAFT]`):**
  > **BookVerse — Read More. Imagine More.**
  >
  > BookVerse is a calm, offline-first library and reader designed for English and Urdu books, comics, and poetry.
  >
  > **Key Features**
  > - **Offline-First Reading:** Download public-domain and openly licensed EPUB, PDF, and CBZ books to read anytime without an internet connection.
  > - **Bilingual English & Urdu Design:** Full Urdu right-to-left (RTL) interface with bundled Noto Nastaliq Urdu typography, comfortable line spacing, and RTL page turning for Urdu books and comics.
  > - **Clean Reading Comfort:** Adjust font size, font family (System, Serif, Nastaliq), line spacing, Light/Sepia/Dark flat reading themes, brightness, bookmarks, reading history, and custom reading lists.
  > - **Comic / Manga Support:** Paged swipe and continuous vertical scrolling with pinch-to-zoom, fit controls, and LTR/RTL reading direction.
  > - **Built for Low-End Devices:** Enable "Reduce effects" in Settings to disable blur and translucent effects for smoother performance.
  > - **Clear Attribution & Licensing:** Every book record displays its source, license, attribution, and permission status, plus an in-app Copyright / Takedown report tool.
  > - **Writer Submissions (Optional):** Authors can draft original English or Urdu works offline and send them via their device's email app for manual editorial and copyright review.

---

## 2. Google Play Data Safety Form (`[DRAFT]` — Verified Against Code)

Based on inspecting `app/src/main/java/com/agcompanies/bookverse/` and `app/src/main/AndroidManifest.xml` (no analytics SDK, no Firebase, no ad SDK, no user accounts, no telemetry):

- **Does your app collect or share any of the required user data types?**
  - **Code observation:** The app has **no analytics SDK, no advertising SDK, no crash telemetry uploader, and no backend user database**. Network requests only fetch public catalogue JSON/book files over HTTPS (`RemoteCatalogueRepository.kt`, `DownloadManager.kt`).
  - **User-initiated outbound actions (verify Data Safety rules on official support page above):**
    1. *Report Copyright (`ReportCopyrightDialog.kt`):* Opens the user's email client (`mailto:`) with user-typed report text and stores a local log row in `copyright_reports` Room table on-device.
    2. *Writer Submission (`WriterSubmissionScreen.kt`, `WriterSubmissionIntent.kt`):* Stores drafts locally in `writer_drafts` Room table; if the writer taps **Submit via email**, hands off user-entered title, author name, description, inline text, or a chosen attachment via `ACTION_SEND` / `ACTION_SENDTO` to the user's email app (`WRITER_SUBMISSION_EMAIL`). Sending exposes the sender's email address to the moderator inbox.
- **Official Play Data Safety verification needed (`NOT VERIFIED`):** Confirm on `https://support.google.com/googleplay/android-developer/answer/10787469` whether email-intent handoffs initiated explicitly by the user inside an external mail app count as "Collected" or out-of-scope user-initiated email communication, and verify disclosure wording if declared.
- **Local-only data (never leaves device automatically):** Reading progress, bookmarks, reading lists, reading history, downloaded EPUB/PDF/CBZ files, local reader/theme/language preferences (`SharedPreferences`), and unsent writer drafts (`Room`). `android:allowBackup="false"` is set in `AndroidManifest.xml` so app databases and unpublished writer drafts are not included in Android device backups.
- **Data security practices (`[DRAFT]` answers):**
  - *Is all of the user data collected by your app encrypted in transit?* **Yes** for in-app network traffic: `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`, and both `RemoteCatalogueRepository` and `DownloadManager` reject non-HTTPS URLs. (Note: external email app transport depends on the user's chosen email provider.)
  - *Do you provide a way for users to request that their data is deleted?* Local library, bookmarks, drafts, and downloaded files can be deleted directly inside the app (or by clearing app data / uninstalling). For previously emailed Writer Submissions or Copyright Reports, users can email the BookVerse contact address to request inbox deletion and catalogue removal.

---

## 3. Privacy Policy (`[DRAFT — Legal Review Required]`)

> **BookVerse Privacy Policy (DRAFT — Not Legal Advice)**
>
> **Last Updated:** `[INSERT DATE]`  
> **Contact Email:** `[REPLACE PLACEHOLDER BEFORE RELEASE — see CatalogueConfig.kt]`
>
> 1. **Overview:** BookVerse is an offline-first reading app for English and Urdu books. We do not require accounts, do not show advertisements, and do not include third-party analytics or tracking SDKs.
> 2. **Information Stored Locally on Your Device:** BookVerse stores your downloaded books, reading progress, bookmarks, reading history, reading lists, app settings (language, reader theme, "Reduce effects"), local copyright report logs, and unsent Writer Mode drafts strictly on your device using Android local storage (Room SQLite and SharedPreferences). We have disabled Android Auto Backup (`allowBackup="false"`) so your local library and unpublished drafts are not automatically uploaded to device cloud backups.
> 3. **Network Connections:** BookVerse uses HTTPS only (`usesCleartextTraffic="false"`) to fetch the public BookVerse catalogue JSON and download books from public-domain / open-license sources (such as Project Gutenberg mirrors and the Internet Archive).
> 4. **Voluntary Email Communications (Writer Submissions & Copyright Reports):** When you choose to submit a work through Writer Mode or submit a copyright/takedown report, BookVerse prepares a draft in your device's own email app. Nothing is uploaded automatically without your explicit action inside your email app. If you send that email, the BookVerse moderation team receives the email address and message/attachment you chose to send solely to review your submission or takedown request.
> 5. **Data Deletion & Takedown Requests:** You can delete downloaded books, drafts, and app data at any time on your device. To request deletion of an emailed writer submission or removal of a book from the BookVerse catalogue, email `[REPLACE WITH MONITORED EMAIL]`.

---

## 4. Content Rating Notes (`[DRAFT]`)

- **App Category:** Books & Reference.
- **Core Content:** User-downloaded public-domain literature (`Gutendex / Project Gutenberg`), openly licensed Internet Archive comics (`PDM 1.0`, `CC0 1.0`, `CC BY`, `CC BY-SA`), and manually moderated writer submissions.
- **Important Note for IARC Questionnaire (`NOT VERIFIED` exact Play Console wording):** Because BookVerse downloads books from a curated external catalogue feed rather than a closed fixed bundle, classic public-domain literature and vintage comics may contain historical/mature themes, and Writer Mode supports moderated submissions. Answer IARC violence/profanity/mature-themes and user-generated-content questions truthfully in Play Console (`https://support.google.com/googleplay/android-developer/answer/9859655`) and do not market the app in Play's Families ("Designed for Families") program unless every catalogued item is curated for children.

---

## 5. Copyright & Takedown Policy and Contact Flow (`[DRAFT]`)

- **Catalogue Gate:** Only `copyright == false` Gutendex records, explicit open-license `licenseurl` Internet Archive items, and manually verified written-permission / writer submissions are accepted (`docs/SOURCES.md`, `docs/MODERATION.md`).
- **In-App Reporting Flow:**
  1. Open **Settings -> Report copyright or takedown** (or tap **Report copyright** on any Book Details page).
  2. Enter/select Book ID, Title, Source, and reason (`ReportCopyrightDialog.kt`).
  3. BookVerse logs the report locally (`copyright_reports`) and opens the user's email app addressed to `CatalogueConfig.COPYRIGHT_REPORT_EMAIL` *(currently placeholder — must be replaced before release)*.
- **Moderator Takedown Action:** Add the work's `id` to `catalogue_builder/blocklist.json`, remove any curated entry under `catalogue_builder/curated/`, delete any self-hosted binary, and re-run `.github/workflows/build_catalogue.yml`.
