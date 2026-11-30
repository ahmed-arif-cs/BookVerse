# Curated Urdu Catalogue (`urdu.json`)

BookVerse currently ships an **empty** `urdu.json` list (`"books": []`) because no Urdu public-domain/open-license repository with verified machine-readable redistribution terms and direct `.epub`/`.pdf` checksums was automatically verified in Step 0 (`docs/SOURCES.md`). Per project policy, BookVerse never invents book records, URLs, or license claims, and never scrapes sites like Rekhta, The Urdu Library, NCPUL, or Punjab e-Library without written permission.

## How to Add a Verified Urdu Book

Each item added to `books` in `catalogue_builder/curated/urdu.json` must carry complete legal metadata and conform to `catalogue_builder/schema/catalogue.schema.json`:

```json
{
  "id": "curated-ur-example-id",
  "title": "کتاب کا عنوان",
  "authors": ["مصنف کا نام"],
  "language": "ur",
  "category": "Poetry",
  "description": "مختصر تعارف۔",
  "coverUrl": null,
  "format": "epub",
  "fileUrl": "https://example.org/verified-path/book.epub",
  "fileSizeBytes": 123456,
  "checksum": "<64-char lowercase sha256 hex or 'unavailable'>",
  "source": "Verified institution or archive URL",
  "license": "Public Domain (or CC BY 4.0 / Written Permission)",
  "attribution": "Author, Editor, and Publisher attribution",
  "permissionStatus": "Verified public domain / Written permission dated YYYY-MM-DD",
  "addedAtIso": "2026-11-29T00:00:00Z",
  "downloadCount": 0
}
```

### Mandatory Checklist Before Adding an Entry
1. Confirm copyright expiration / CC license / signed written permission (`permissionStatus`).
2. Host or point to an **HTTPS-only** direct `.epub`, `.pdf`, or `.cbz` URL (<= 100 MiB).
3. Compute the SHA-256 hex digest (`sha256sum file.epub`) or run `catalogue_builder/build.py --compute-checksums`.
4. Run `python3 -m catalogue_builder.validator` to verify the build passes before pushing.
