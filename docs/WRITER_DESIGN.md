# BookVerse Writer Submission Architecture & Policy (`docs/WRITER_DESIGN.md`)

**Date:** 2026-11-30  
**Status:** Design decided for Phase 9 (`ACTION_SEND` / `ACTION_SENDTO` Email Queue + Local Room Drafts + Manual Moderation).  
**Constraint:** Zero paid infrastructure (`$0/month`), offline-first privacy, strict copyright & archive safety.

---

## 1. Comparison of Zero-Cost Submission Architectures

Limits below were verified from official documentation / pricing pages on 2026-11-30 (unverified limits are explicitly marked):

| Option | Monthly Cost | Verified Official Limits (2026-11-30) | Abuse / Spam Risk | Privacy Impact on Writers | Moderator Effort |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **A. Client-Validated Local Drafts + Device Email App (`ACTION_SENDTO` / `ACTION_SEND`) -> Manual Owner Review** *(Selected)* | **$0** | **Free personal Gmail:** **25 MB** max outgoing email size including encoded attachments (~18–20 MiB raw binary limit before Base64 overhead); **~50 MB** incoming limit reported on consumer accounts. *(Exact consumer daily recipient spam-throttling threshold is not publicly fixed by Google and is marked UNVERIFIED.)* | **Low.** Requires manual send from an authentic email account via the user's mail app; Gmail spam filters protect the inbox; unreviewed binaries never touch GitHub. | **Good.** Zero third-party SaaS analytics or server storage. Drafts stay offline in local Room SQLite. Email submission reveals the writer's email address *only* to the BookVerse moderator inbox (`WRITER_SUBMISSION_EMAIL`). | **Moderate.** Moderator receives structured metadata + text/file attachment, runs `catalogue_builder.writer_ingest` + safety checks, hosts approved binary on HTTPS, and commits to `catalogue_builder/curated/`. |
| **B. Public GitHub Issues / Pull Requests Queue** | **$0** (GitHub Free) | **GitHub Free (`docs.github.com`):** Issue/PR browser attachments max **25 MB** (general files like `.pdf`/`.zip`/`.txt`) and **10 MB** (images/GIFs). Note: direct `.epub`/`.cbz` attachment support in web UI is restricted unless zipped. REST API **60 req/hr** unauthenticated, **5,000 req/hr** authenticated; recommended **≤ 1,000 open PRs**, **1 merge/min**, diff max **1 MB / 20,000 lines**. | **High.** Anyone can post unmoderated copyrighted material onto a *public* GitHub Issue before review, creating immediate DMCA exposure on the public repository. | **Poor.** Forces non-technical Urdu/English writers to create a GitHub account and leaks unmoderated drafts and identities publicly. | **High.** Manual triage plus DMCA cleanup of public Issues. |
| **C. Free-Tier External Form SaaS (e.g., Formspree Free)** | **$0** (Free plan) | **Formspree Free (`formspree.io`):** Hard cap of **50 submissions/month** total across all forms; **30-day** dashboard history; **file uploads are NOT supported on the Free plan** (requires paid Personal plan starting at $15/mo or $10/mo billed yearly). | **High.** Unauthenticated public HTTP POST endpoint can easily be spammed to exhaust the 50/month quota. | **Moderate-Poor.** Routes writer submissions and IP/metadata through a third-party SaaS processor. | **Broken for books.** Cannot carry `.epub`/`.pdf`/`.cbz` files at $0 cost. |

### Why Option A Is Chosen
1. **Zero infrastructure & no forced developer account:** Writers do not need a GitHub account, and BookVerse needs zero servers, tokens, or paid form tiers.
2. **File support at $0:** Unlike free form services (Formspree Free blocks file uploads), email supports attaching validated `.epub`, `.pdf`, or `.cbz` files up to **18 MiB** safely under Gmail's 25 MB Base64-encoded ceiling.
3. **Copyright isolation before publishing:** Submissions arrive privately at the moderator's inbox rather than appearing on a public GitHub issue tracker before verification.
4. **Client-side security gate before send:** BookVerse runs `BookFileValidator` checks (size `<= 18 MiB`, PDF header, EPUB `mimetype`, CBZ images, ZIP path traversal / symlink / ZIP64 / encrypted / ZIP-bomb checks) *locally on the device* before creating the email handoff.

---

## 2. Explicit Channel Limitations (What This Channel Cannot Do)

Because Option A uses zero paid servers and hands off submissions to the user's installed email client:
1. **No automatic server delivery confirmation or live review tracking:** Once BookVerse opens the email app, the writer must tap **Send** in that email client. Local draft statuses (`Draft` / `Sent to email app`) reflect client handoff state only—they cannot reflect whether the moderator opened, approved, or rejected the email.
2. **18 MiB attachment limit:** Due to Base64 encoding overhead (~33%) inside Gmail's **25 MB** outgoing attachment cap, in-app file attachments are strictly capped at **18 MiB** (whereas downloadable catalogue books allow up to 100 MiB).
3. **Requires a configured email app on the device:** Devices without any mail client cannot transmit via `mailto:` / `ACTION_SEND` (drafts remain saved locally in Room SQLite).
4. **No instant publishing:** Every approved submission requires manual owner review, HTTPS file hosting, and running the `catalogue_builder` pipeline before appearing in `catalogue.json`.
5. **Sender email visibility to moderator:** Sending an email reveals the writer's sender email address to the BookVerse moderation inbox (no third-party ad/tracker network sees it).

---

## 3. Moderation & Takedown Flow

1. **Client Pre-Submission Check:** Form checks required fields (`title`, `authorName`, `language`, `category`, `description`), either non-blank inline text or a validated local `.epub`/`.pdf`/`.cbz` (`<= 18 MiB`), chosen license, and mandatory agreement checkbox.
2. **Local Draft Persistence:** Drafts are stored strictly offline in Room (`writer_drafts` table) with no personal data beyond what the writer intentionally types.
3. **Manual Moderator Review (`docs/MODERATION.md`):**
   - Moderator verifies originality/rights ownership, checks license compatibility (`CC BY 4.0`, `CC BY-SA 4.0`, `CC0 1.0`, or explicit BookVerse Non-Exclusive Reading License), and checks for offensive/illegal/plagiarized content.
   - Moderator runs `python3 -m catalogue_builder.writer_ingest` which repeats archive/PDF/EPUB/CBZ safety validation, packages clean inline text into a valid flat XHTML EPUB if needed, computes exact SHA-256 and `fileSizeBytes`, and writes the entry into `catalogue_builder/curated/english.json` or `catalogue_builder/curated/urdu.json`.
4. **Publish & Takedown:**
   - Weekly/manual GitHub Actions workflow validates and publishes `catalogue.json` + `catalogue.json.gz`.
   - Removal requests from the writer or third-party copyright holders follow the Phase 8 takedown flow (`Report copyright` -> `catalogue_builder/blocklist.json` + removal from `curated/*.json`).

---

## 4. Writer Agreement Text `[DRAFT — Pending Human / Legal Review]`

> **IMPORTANT NOTICE (NOT LEGAL ADVICE):** This plain-language agreement text is a **DRAFT** prepared for prototype completeness and **MUST** be reviewed by a qualified lawyer or human reviewer before opening public submissions (`HUMAN_TODO.md`).

### English (DRAFT)
1. **Your Ownership & Rights:** You confirm that you are the original author of this work, or that you hold full written permission from the copyright owner to share it in BookVerse under the license you selected. You must not submit copied, pirated, or restricted material.
2. **Non-Exclusive License to BookVerse:** You keep your copyright. By submitting, you grant BookVerse a free, non-exclusive, worldwide permission to package (if plain text), validate, host/link over HTTPS, and display your work for free offline reading inside the BookVerse app alongside your chosen license and attribution.
3. **Removal at Any Time:** You may ask BookVerse to remove your work at any time by writing to the BookVerse copyright/submission email. Verified removal requests will exclude your work from future catalogue builds (`blocklist.json` and `curated/`).
4. **No Guarantee & Manual Review:** All submissions are reviewed manually before appearing in the app. BookVerse may decline or remove any submission that fails copyright, quality, or file-safety checks.

### اردو مسودہ (`DRAFT` — انسانی / قانونی نظرثانی باقی ہے)
1. **ملکیت اور حقوق کی ضمانت:** آپ تصدیق کرتے ہیں کہ آپ اس تحریر کے اصل مصنف ہیں، یا آپ کے پاس منتخب کردہ لائسنس کے تحت اسے BookVerse میں شائع کرنے کی تحریری اجازت موجود ہے۔ کسی اور کی کاپی رائٹ مواد بغیر اجازت جمع کرانا منع ہے۔
2. **غیر خصوصی اجازت نامہ (Non-Exclusive License):** آپ کے کاپی رائٹ حقوق آپ کے پاس محفوظ رہتے ہیں۔ تحریر جمع کر کے آپ BookVerse کو مفت اور غیر خصوصی اجازت دیتے ہیں کہ وہ آپ کی تحریر کو محفوظ شکل میں (ضرورت پڑنے پر ای پب بنا کر) HTTPS کے ذریعے ایپ میں مفت آف لائن مطالعے کے لیے آپ کے نام اور لائسنس کے ساتھ پیش کر سکے۔
3. **کسی بھی وقت ہٹانے کا حق:** آپ جب چاہیں BookVerse کے ای میل پر درخواست بھیج کر اپنی تحریر ہٹوا سکتے ہیں۔ تصدیق کے بعد آئندہ کیٹلاگ اپ ڈیٹ میں آپ کی تحریر ہٹا دی جائے گی۔
4. **دستی جانچ اور حفاظت:** ہر تحریر شائع ہونے سے پہلے دستی جانچ اور فائل سیکیورٹی چیک سے گزرتی ہے۔ حفاظتی یا قانونی معیار پر پورا نہ اترنے والی تحریر مسترد یا حذف کی جا سکتی ہے۔
