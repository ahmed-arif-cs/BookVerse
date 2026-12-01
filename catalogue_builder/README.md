# BookVerse Catalogue Builder (`catalogue_builder/`)

Builds BookVerse's single unified `catalogue.json` (plus `catalogue.json.gz`) from legally verified open sources without requiring any paid backend or storing large eBook/comic binaries inside the Git repository.

## Sources
See [`docs/SOURCES.md`](../docs/SOURCES.md) for verified terms, attribution requirements, rate limits, and source exclusions.

- **Gutendex / Project Gutenberg (`en`, `epub`)**: Target top ~3,000 popular U.S. Public Domain books with `copyright == false` and HTTPS EPUB URLs.
- **Internet Archive (`en`, `cbz`/`pdf`)**: Conservatively filtered comics requiring a verified per-item `licenseurl` (PDM 1.0, CC0 1.0, CC BY, CC BY-SA) via `/metadata/<identifier>`, rejecting lending collections (`inlibrary`, `printdisabled`) and DRM formats (`LCP Encrypted EPUB`, `Daisy`). Every rejected item is logged with its reason.
- **Curated Urdu (`curated/urdu.json`, `ur`)**: Verified local JSON schema (currently empty until verified Urdu URLs/written permissions are added).
- **Takedown Exclusion (`blocklist.json`)**: Any ID listed in `blockedIds` is excluded from every build and rejected by the validator.

## Checksum Policy (`checksum`)
By default, `build.py` sets `"checksum": "unavailable"` for remote items rather than downloading ~3,000 EPUB/comic binaries on every weekly CI run (avoiding excessive bandwidth against Project Gutenberg and Internet Archive mirrors). Pass `--compute-checksums` to stream-download and hash items with SHA-256.

On Android, `BookFileValidator` enforces exact SHA-256 verification whenever a 64-character hex digest is present, and when `"checksum": "unavailable"`, still enforces HTTPS-only URLs, `<= 100 MiB` size caps, magic headers / EPUB `mimetype` checks, path traversal rejection, and ZIP-bomb safety limits.

## Running Locally
```bash
# Run unit tests (offline; mocks HTTP)
python3 -m unittest discover -s catalogue_builder/tests -v

# Manual smoke build against live APIs (small sample)
python3 -m catalogue_builder.build --output dist/catalogue.json --gutendex-target 32 --ia-comics-target 5

# Validate an existing catalogue
python3 -m catalogue_builder.validator dist/catalogue.json
```
