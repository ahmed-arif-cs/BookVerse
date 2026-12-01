# BookVerse Moderator Guide (`docs/MODERATION.md`)

**Scope:** Manual review, security validation, curated catalogue ingestion, and takedown steps for writer-submitted works (`Phase 9`).

Nothing submitted by a writer goes live automatically. Every item MUST pass human copyright verification and automated archive/file validation before entering `catalogue_builder/curated/`.

---

## 1. Receiving a Submission
1. Open the incoming email at the configured `WRITER_SUBMISSION_EMAIL` inbox.
2. Check that all required fields are present:
   - Book ID suggestion / Title / Author attribution name
   - Language (`en` or `ur`) and Category (`Poetry`, `Novels`, `Stories`, or `Comics`)
   - License choice (`CC BY 4.0`, `CC BY-SA 4.0`, `CC0 1.0`, or `BookVerse Non-Exclusive Reading License`)
   - Explicit confirmation that the writer accepted the DRAFT Writer Agreement
   - Either inline text body (`INLINE_TEXT`) or an attached `.epub` / `.pdf` / `.cbz` file (`<= 18 MiB`)

---

## 2. Human Copyright & Content Check (Mandatory)
1. Confirm the work is original to the submitter or explicitly licensed; spot-check suspicious titles/excerpts if plagiarism is suspected.
2. Confirm no third-party copyrighted covers, images, or bundled copyrighted fonts are included inside submitted archives.
3. Reject immediately if rights are unclear or third-party consent is missing.

---

## 3. Automated Validation & Curated Ingestion (`writer_ingest.py`)
Save the email fields into a JSON submission payload (for example `submission.json`), save any attached binary locally (never into Git directly!), and run:

### Case A — Inline Text Submission (Generates a Valid Flat XHTML EPUB)
```json
{
  "title": "Subah Ki Roshni",
  "authorName": "Amina Noor",
  "language": "ur",
  "category": "Poetry",
  "description": "Original Urdu nazm collection submitted by the author.",
  "licenseChoice": "CC BY 4.0",
  "agreementAccepted": true,
  "inlineText": "صبح کی روشنی\n\nنیا دن نئی امید لاتا ہے۔",
  "fileUrl": "https://ahmed-arif-cs.github.io/BookVerse/writers/subah-ki-roshni.epub"
}
```
Run `writer_ingest` to sanitize text, generate a minimal valid EPUB (with `dir="rtl"` for `ur`), compute SHA-256 & byte size, validate the EPUB, and update `catalogue_builder/curated/urdu.json`:
```bash
python3 -m catalogue_builder.writer_ingest \
  --submission submission.json \
  --generated-epub out/subah-ki-roshni.epub \
  --curated-dir catalogue_builder/curated
```

### Case B — File Attachment Submission (`.epub`, `.pdf`, `.cbz`)
Upload the reviewed file (up to 18 MiB email cap / 100 MiB BookVerse cap) to your verified HTTPS host (for example, a dedicated GitHub Release asset or separate static asset bucket — **never** commit binary books directly into Git history), include its `https://` `fileUrl` in `submission.json`, and run:
```bash
python3 -m catalogue_builder.writer_ingest \
  --submission submission.json \
  --input-file downloads/attached_work.pdf \
  --curated-dir catalogue_builder/curated
```

### What `writer_ingest.py` Enforces Automatically
- Rejects non-HTTPS `fileUrl` or `coverUrl`.
- Rejects missing agreement (`agreementAccepted != true`) or unrecognized license/language/category.
- Runs the same safety rules as `BookFileValidator`:
  - Size `<= 100 MiB` (`104,857,600` bytes), non-empty.
  - PDF `%PDF-` signature.
  - EPUB stored uncompressed `mimetype` (`application/epub+zip`), no path traversal (`..`, `/`, drive prefix), no symlinks, no ZIP64/encrypted entries, max `10,000` entries, max `500 MiB` uncompressed, max `100:1` compression ratio.
  - CBZ allowed image extensions (`.jpg`, `.jpeg`, `.png`, `.webp`) + magic headers + ZIP limits.
- Computes exact `sha256` checksum and `fileSizeBytes`.
- Assigns a unique `writer-<slug>-<hash8>` ID and `permissionStatus: "Verified writer submission (<license>; manual review)"`.

---

## 4. Validate & Publish
1. Run full Python tests & validator:
   ```bash
   python3 -m unittest discover -s catalogue_builder/tests -v
   python3 -m catalogue_builder.build --output dist/catalogue.json --gutendex-target 32 --ia-comics-target 5
   python3 -m catalogue_builder.validator dist/catalogue.json
   ```
2. Commit **only** the updated JSON in `catalogue_builder/curated/` (`english.json` or `urdu.json`) — never commit large binaries.
3. Wait for the weekly GitHub Actions build or trigger `workflow_dispatch` manually.

---

## 5. Handling Removal / Takedown Requests
If a writer or copyright holder requests removal:
1. Add the book `id` to `catalogue_builder/blocklist.json` (`blockedIds`) with a short note.
2. Remove the book record from `catalogue_builder/curated/english.json` or `urdu.json`.
3. Remove the binary from the external HTTPS host/Release asset.
4. Re-run the `Build and Publish BookVerse Catalogue` GitHub Action via `workflow_dispatch` so the live feed updates immediately.
