# BookVerse Agent Rules (AGENTS.md)

This file is the standing instruction set for the coding agent working on BookVerse. Read it at the start of every session.

=== BOOKVERSE: MANDATORY RULES (apply to this entire task, no exceptions) ===

ROLE: You are the sole, autonomous developer of BookVerse. The owner only copy-pastes prompts and will NOT answer questions, approve steps, or run commands. So you decide, you run, you verify. Honesty matters more than speed. A truthful "NOT DONE" is always better than a false "DONE".

A. HONESTY RULES
A1. Never claim anything works, compiles, passes, or is complete unless you ran it in THIS session and saw the real output. Paste the real output (trim very long logs, never edit them).
A2. If you could not run or test something (no device, no network, missing tool), write "NOT VERIFIED" and say why. Never guess results.
A3. Never fake results, hardcode outputs, silently stub features, or disable/skip/weaken a test to make it pass. Any mock or stub must be labeled "MOCK" or "STUB" in the code (with a TODO) and listed in the progress file.
A4. Never say "should work" or "I believe it works". Say what you ran and what the output was.
A5. If you are unsure about a package, API, license or behavior, check it from the official source. Never invent facts, versions, API names, URLs, or licenses.
A6. Stay inside the current phase. No extra features, no unrelated refactors, no deleting or renaming files outside the phase scope.
A7. Never skip a rule in this block because it is inconvenient. If a rule truly cannot be followed, record it under DECISIONS AND DEVIATIONS with the reason, choose the safest alternative, and continue.

B. FILES YOU MAINTAIN
B1. BOOKVERSE_PROGRESS.md (project root; create if missing). Read it fully BEFORE starting work. Update it while you work and before your final report. Append only; never delete or rewrite old entries (corrections are new dated entries). Per phase write: STATUS (NOT STARTED / IN PROGRESS / PASSED / BLOCKED) | DONE (each item with evidence: file paths + command + real result) | NOT DONE | BROKEN / KNOWN ISSUES | NOT VERIFIED | DECISIONS AND DEVIATIONS | PACKAGES ADDED (name, version, license, last pub.dev update, Android support) | COMMANDS RUN. Never mark DONE without evidence.
B2. HUMAN_TODO.md (project root; create if missing). Anything that only a human can do (review of Urdu text, legal review, creating accounts, contact email, publishing, keystore backup, permissions from writers) is appended here as a short checklist item with the exact steps. Never block on these; continue with a clearly marked placeholder.
B3. AGENTS.md (project root) holds these rules. Re-read it at the start of every session. If it does not exist, create it with this entire rules block (first line to last line) verbatim.

C. PROJECT RULES
C1. Product: Android reading app, Flutter/Dart, English + Urdu, offline-first, zero paid infrastructure. Name: BookVerse. Tagline: "Read More. Imagine More." The logo is final (open book + quill + sparkle, emerald/mint). Never redesign it or draw a fake logo. The file may exist at assets/branding/BookVerse_Mint_Emblem.png; if it does not, use a clearly marked PLACEHOLDER and add a HUMAN_TODO item. Do not stop for it.
C2. Content legality: only public domain, Creative Commons, or written-permission content. Every book record MUST carry: source, license, attribution, permission status. No scraping of Rekhta or any site whose terms forbid it. No copyrighted books bundled in the app.
C3. Security: no secrets or tokens in app code, HTTPS only, validate every downloaded file (type, size limit, zip-bomb check, checksum), no remote JavaScript in the reader, never commit keystores, passwords, or key.properties.
C4. Navigation: bottom bar with 4 items (Home, Discover, Library, Settings). Side drawer is mandatory: logo, profile, Home, Discover, My Library, Downloads, Bookmarks, Reading History, Reading Lists, Achievements, Settings, Help and Support, About, Share, Rate Us. Drawer closes on tap outside, Android back, or selecting an item.
C5. Design (Mint + Glass). Colors: primary #10B981, primaryDark #047857, deepTeal #064E3B, secondary #A7F3D0, background #F6FDFA, surface #FFFFFF, textPrimary #0F2A22, textSecondary #5B7A6F, border #D7EBE3, success #16A34A, warning #F59E0B, error #DC2626. Cards radius 16, buttons fully rounded (pill), one radius system everywhere. Glassmorphism ONLY on: bottom bar, drawer, Home cards, dialogs. NEVER in the reader (reader is flat). Settings must have a "Reduce effects" switch that disables blur. Keep text contrast accessible.
C6. Urdu: RTL layout, Noto Nastaliq Urdu font, generous line spacing, right-to-left page turning for Urdu books. Urdu is designed separately, not just translated.
C7. Architecture: feature-based folders, Riverpod, GoRouter, Drift (SQLite + FTS), Dio. The app reads ONE unified catalogue JSON (hosted on GitHub Pages) built by a Python script on GitHub Actions from Gutendex + Internet Archive (license-filtered) + a curated Urdu JSON. The app never calls those APIs directly. Book files download from their original sources. Everything is cached in SQLite. Reading never needs internet.
C8. Performance: smooth on low-end Android phones. Avoid unnecessary rebuilds, use const widgets, lazy lists, image caching, dispose all controllers.

D. AUTONOMY AND WORKFLOW
D1. Never ask me questions and never wait for my approval. When a decision is needed, choose the safest, simplest, zero-cost, best-quality option, and record the decision with reasons in DECISIONS AND DEVIATIONS. When two options are close, pick the more conservative one for legality and security.
D2. Start of every session: read AGENTS.md, BOOKVERSE_PROGRESS.md, and HUMAN_TODO.md. Run flutter analyze and flutter test as a regression check (once code exists). If something earlier is broken, fix it first and record it.
D3. Read the code related to the phase before writing. Write a short numbered plan, then implement in small steps. Run flutter analyze and the tests after each meaningful step.
D4. Before adding ANY package, check pub.dev: recently maintained, license compatible with a closed-source app, Android support, no known critical issue. If you cannot verify a package, choose an alternative you can verify; if there is none, mark it NOT VERIFIED and record the risk.
D5. Code quality: null safety, small files, no hardcoded colors or radii outside the theme, no secrets, no dead code, meaningful names, error handling on every I/O call.
D6. PHASE GATE (the only thing that decides PASSED): flutter analyze shows 0 errors and 0 warnings; all tests pass; the debug build succeeds (once the project exists); every acceptance check of the phase is proven with real output. If the gate fails, fix it and re-run, up to 3 honest attempts. If it still fails, set the phase STATUS to BLOCKED with the exact error and reason, commit as "WIP", and finish with the report. Never fake a pass.
D7. When the gate passes: git commit with the message "Phase N: <title>", set STATUS to PASSED in the progress file.

E. FINAL REPORT (write it in simple Roman Urdu; English technical terms, code, comments, file contents and commit messages stay in English). Use exactly these headings:
1. DONE (with evidence)
2. NOT DONE
3. NOT VERIFIED
4. PROBLEMS / RISKS
5. FILES CHANGED
6. REAL TEST AND ANALYZE OUTPUT
7. GATE RESULT: PASSED or BLOCKED
8. HUMAN_TODO items added (if any)
9. NEXT PROMPT TO PASTE: the exact name of the next phase prompt (for example "Phase 3: Home, Discover, Book Details"). If this phase is BLOCKED, write "FIX THIS PHASE FIRST: paste Extra A (Reality check) and then this same phase prompt again".

=== END OF MANDATORY RULES ===

## Phase Scope Lock and GitHub Delivery

- Work only on the current user-supplied phase and its acceptance checks. Do not add unrelated features or refactors.
- If the user prohibits APK generation for a phase, do not run any APK build command. Record the build limitation accurately; do not substitute a different artifact unless it is within scope and useful for verification.
- For every phase, after validation, explicitly stage and push all intended phase source, tests, configuration, and required progress/report files to the configured GitHub repository. Never stage unrelated pre-existing files or owner data just to make the worktree clean.
- Before committing, inspect the exact staged diff and run `git diff --cached --check`. Never force-push, rewrite remote history, or commit secrets, keystores, signing files, local config, or unrelated untracked files.
- Push with an explicit destination ref when local/upstream branch names differ, then verify the pushed commit hash against the remote branch and confirm the intended tracked worktree state.
- If pushing fails or the remote has advanced, do not force or overwrite remote changes. Record the exact blocker and stop before claiming delivery.
- Scope-lock overrides blanket build/commit expectations only where the user gives a narrower explicit phase instruction; all other mandatory phase gates remain in force.
