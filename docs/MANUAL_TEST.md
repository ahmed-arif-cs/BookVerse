# BookVerse Manual QA Test Checklist (`docs/MANUAL_TEST.md`)

Run this checklist on a physical Android device (and ideally one low-RAM Android device) before publishing to Google Play.

- [ ] **1. Fresh Install & Launcher Icon / Splash**
  - Install release APK/AAB cleanly on a fresh device (no prior app data).
  - Verify custom launcher icon displays cleanly in circular, squircle, and rounded-square launcher masks without clipping (`BookVerse_Mint_Emblem.png` after final branding is supplied).
  - Verify cold launch shows the Mint splash background without blank white/black flash and transitions smoothly into Home.

- [ ] **2. First-Run Catalogue Sync & Offline Mode**
  - Launch with active internet -> Home and Discover populate from `catalogue.json` (`MOCK` badges are NOT shown on live items).
  - Turn on Airplane Mode -> force-close and reopen app -> cached Home/Discover banner indicates offline cached catalogue mode cleanly; previously downloaded books still open and read offline.

- [ ] **3. Download, Read, & Delete Lifecycle**
  - Open Book Details for an EPUB, a PDF, and a CBZ item. Verify `source`, `license`, `attribution`, and `permissionStatus` are clearly visible.
  - Download each book -> verify progress updates, completion, and storage count increase in Library & Settings -> Storage.
  - Open each format in the reader -> test chapters/pages, font size, font family (`System`, `Serif`, `Nastaliq`), Light/Sepia/Dark flat themes (no glassmorphism inside reader), brightness slider, and bookmarks.
  - Close and reopen the book -> confirm reading progress/page and bookmarks restore accurately.
  - Delete a downloaded book -> verify it disappears from Downloaded tab, disk space drops in Settings -> Storage, and reader files are removed.

- [ ] **4. Urdu & Full RTL Experience**
  - Switch language in Settings to **Urdu (`اردو`)** (or `Follow device` with device set to Urdu).
  - Verify drawer opens from the right edge, back arrows mirror properly (`Icons.AutoMirrored`), Urdu typography renders cleanly with `Noto Nastaliq Urdu` and generous line spacing without clipped descenders.
  - Open an Urdu book / Urdu comic -> verify right-to-left page turning works naturally.

- [ ] **5. Reduce Effects (Glassmorphism Toggle)**
  - Toggle **Reduce effects** ON in Settings -> confirm translucent/glass blur effects on Bottom Bar, Drawer, Home cards, and Dialogs turn into crisp solid Mint surfaces and persist across app restart.

- [ ] **6. Low Storage & Corrupted File Handling**
  - Attempt download on very low free storage or cancel/corrupt a partial file -> confirm BookVerse shows a friendly error message and never crashes or marks a broken file as completed.

- [ ] **7. Airplane Mode Mid-Download**
  - Start downloading a larger book -> enable Airplane Mode mid-transfer -> verify clean paused/failed status (no crash), then disable Airplane Mode and tap Retry/Resume.

- [ ] **8. Rotation & Adaptive Layouts**
  - Rotate device Portrait <-> Landscape across Home, Discover, Book Details, Library, Reader, Comic Reader, Settings, and Writer Mode -> verify state preservation, `NavigationRail` on wider widths, and no clipped buttons or overlapping text.

- [ ] **9. System Back Button & Side Drawer Behavior**
  - Open Navigation Drawer -> test closing via (a) tap outside on scrim, (b) Android hardware/gesture Back button, and (c) selecting a drawer item.
  - Navigate across Home/Discover/Library/Settings, Book Details, Reader, and Writer Mode -> verify Android Back returns to the expected screen cleanly without skipping back stack or exiting unexpectedly.

- [ ] **10. Language Switch Continuity (Including Writer Mode Picker)**
  - Switch language between English -> Urdu -> Follow device -> immediately open **Become a writer -> Submission form** and tap **Choose file (`.epub`, `.pdf`, `.cbz`)** -> confirm Android's system file picker opens with zero crash and zero storage permission prompt.

- [ ] **11. Report Copyright & Writer Mode Handoff**
  - Open **Settings -> Report copyright or takedown** -> verify cached book picker, local Room log, and email app handoff (`mailto:`).
  - Open **Become a writer** -> review *"What this submission channel cannot do"* card, save a local draft, edit it, attach a valid `.pdf`/`.epub`/`.cbz` (`<= 18 MiB`) and confirm an oversized (`> 18 MiB`) or `.exe`/fake file is blocked with an error, accept the agreement checkbox, and confirm email app launches with attached file (`FileProvider`) or metadata body.
