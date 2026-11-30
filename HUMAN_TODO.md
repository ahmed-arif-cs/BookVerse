# Human TODO

- [ ] Copy `BookVerse_Mint_Emblem.png` into `assets/branding/` before the logo is shown in a later phase or release.
- [ ] Review all Urdu translations in `app/src/main/res/values-ur/strings.xml` with a native Urdu reader — especially technical/UI phrases such as `عارضی` (stub/placeholder), `ڈیبگ حالت` (debug state), `بصری اثرات` (visual effects), `اسٹوریج` (storage), `کیٹلاگ` vs `کتب خانہ` (catalogue/library), `اجازت نامہ اور حوالہ` (license and attribution), the untranslated `STUB` badge, and validation error messages.
- [ ] Visually test the app on a physical Android device or emulator to verify `Noto Nastaliq Urdu` font shaping/line-spacing, RTL drawer and reader page-turning gestures, Mint + Glass card contrast, and low-RAM/slow-frame `Reduce effects` prompt behavior.
- [ ] Request written permission from Urdu rights holders / institutions (Rekhta, The Urdu Library, NCPUL, Punjab e-Library) before adding them or populating verified records into `catalogue_builder/curated/urdu.json`. (Do not scrape them.)
- [ ] Enable **GitHub Pages** (`Settings -> Pages -> Source: GitHub Actions`) on `ahmed-arif-cs/BookVerse`, run the `.github/workflows/build_catalogue.yml` workflow once, and verify or update `CATALOGUE_BASE_URL` in `app/src/main/java/com/agcompanies/bookverse/features/catalogue/data/CatalogueConfig.kt`.
- [ ] Replace the placeholder `COPYRIGHT_REPORT_EMAIL` (`copyright-placeholder@bookverse.example`) in `app/src/main/java/com/agcompanies/bookverse/features/catalogue/data/CatalogueConfig.kt` with a monitored copyright/takedown email address before release.
- [ ] Review the new Phase 8 Urdu UI strings (`offline_cached_catalogue_banner` and `report_copyright_*`) in `app/src/main/res/values-ur/strings.xml` with a native Urdu reader.
- [ ] Commit and push the Phase 7/8 files (`Phase 8: Catalogue Builder & Real Content Pipeline`) from a local git clone of `ahmed-arif-cs/BookVerse` (the `.git` directory was absent in this build container).
