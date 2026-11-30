"""Unified catalogue validator enforcing JSON Schema and BookVerse legal/security rules."""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.parse
from pathlib import Path
from typing import Any

MAX_BOOK_FILE_BYTES = 100 * 1024 * 1024
ALLOWED_LANGUAGES = {"en", "ur"}
ALLOWED_FORMATS = {"epub", "pdf", "cbz"}
SHA256_RE = re.compile(r"^[a-fA-F0-9]{64}$")

REQUIRED_NON_BLANK_STRING_FIELDS = (
    "id",
    "title",
    "category",
    "description",
    "fileUrl",
    "checksum",
    "source",
    "license",
    "attribution",
    "permissionStatus",
    "addedAtIso",
)


def validate_catalogue_data(
    payload: Any,
    schema_path: Path | None = None,
    blocked_ids: set[str] | None = None,
) -> list[str]:
    """Return a list of validation error strings (empty list means valid)."""
    errors: list[str] = []

    if schema_path is not None and schema_path.exists():
        try:
            import jsonschema  # type: ignore

            schema = json.loads(schema_path.read_text(encoding="utf-8"))
            jsonschema.validate(instance=payload, schema=schema)
        except ImportError:
            pass
        except Exception as err:
            errors.append(f"JSON Schema validation failed: {err}")

    if not isinstance(payload, dict):
        return [*errors, "Catalogue root must be a JSON object."]

    version = payload.get("version")
    if not isinstance(version, int) or isinstance(version, bool) or version < 1:
        errors.append("Top-level 'version' must be an integer >= 1.")

    generated_at = payload.get("generatedAt")
    if not isinstance(generated_at, str) or len(generated_at.strip()) < 10:
        errors.append("Top-level 'generatedAt' must be a valid ISO timestamp string.")

    books = payload.get("books")
    if not isinstance(books, list):
        return [*errors, "Top-level 'books' must be a list."]

    seen_ids: set[str] = set()
    blocked = blocked_ids or set()

    for idx, book in enumerate(books):
        if not isinstance(book, dict):
            errors.append(f"books[{idx}] must be an object.")
            continue

        book_id = book.get("id")
        label = f"books[{idx}] ({book_id!r})"

        for key in REQUIRED_NON_BLANK_STRING_FIELDS:
            val = book.get(key)
            if not isinstance(val, str) or not val.strip():
                errors.append(f"{label}: missing or blank required field '{key}'")

        if isinstance(book_id, str) and book_id.strip():
            if book_id in seen_ids:
                errors.append(f"{label}: duplicate book id '{book_id}'")
            seen_ids.add(book_id)
            if book_id in blocked:
                errors.append(f"{label}: blocklisted id '{book_id}' must not appear in catalogue")

        authors = book.get("authors")
        if not isinstance(authors, list) or not authors or not all(isinstance(a, str) and a.strip() for a in authors):
            errors.append(f"{label}: 'authors' must be a non-empty list of non-blank strings")

        lang = book.get("language")
        if lang not in ALLOWED_LANGUAGES:
            errors.append(f"{label}: invalid language {lang!r}")

        fmt = book.get("format")
        if fmt not in ALLOWED_FORMATS:
            errors.append(f"{label}: invalid format {fmt!r}")

        file_url = book.get("fileUrl")
        if isinstance(file_url, str):
            parsed = urllib.parse.urlparse(file_url.strip())
            if parsed.scheme.lower() != "https" or not parsed.netloc:
                errors.append(f"{label}: fileUrl must use HTTPS ({file_url!r})")

        cover_url = book.get("coverUrl")
        if cover_url is not None:
            if not isinstance(cover_url, str):
                errors.append(f"{label}: coverUrl must be a string or null")
            elif cover_url.strip():
                parsed_cover = urllib.parse.urlparse(cover_url.strip())
                if parsed_cover.scheme.lower() != "https" or not parsed_cover.netloc:
                    errors.append(f"{label}: coverUrl must use HTTPS when provided ({cover_url!r})")

        size = book.get("fileSizeBytes")
        if not isinstance(size, int) or isinstance(size, bool) or size < 0 or size > MAX_BOOK_FILE_BYTES:
            errors.append(f"{label}: invalid fileSizeBytes ({size!r})")

        checksum = book.get("checksum")
        if isinstance(checksum, str) and checksum != "unavailable" and not SHA256_RE.match(checksum):
            errors.append(f"{label}: checksum must be 64-char SHA-256 hex or 'unavailable' ({checksum!r})")

        download_count = book.get("downloadCount")
        if download_count is not None and (
            not isinstance(download_count, int) or isinstance(download_count, bool) or download_count < 0
        ):
            errors.append(f"{label}: downloadCount must be non-negative int or null")

    return errors


def load_blocklist_ids(blocklist_path: Path | None) -> set[str]:
    if blocklist_path is None or not blocklist_path.exists():
        return set()
    data = json.loads(blocklist_path.read_text(encoding="utf-8"))
    return {str(item).strip() for item in (data.get("blockedIds") or []) if str(item).strip()}


def validate_catalogue_file(
    catalogue_path: Path,
    schema_path: Path | None = None,
    blocklist_path: Path | None = None,
) -> tuple[bool, list[str], dict[str, Any]]:
    payload = json.loads(catalogue_path.read_text(encoding="utf-8"))
    blocked = load_blocklist_ids(blocklist_path)
    errors = validate_catalogue_data(payload, schema_path=schema_path, blocked_ids=blocked)
    summary: dict[str, Any] = {}
    if isinstance(payload, dict) and isinstance(payload.get("books"), list):
        by_lang: dict[str, int] = {}
        by_cat: dict[str, int] = {}
        by_fmt: dict[str, int] = {}
        for book in payload["books"]:
            if isinstance(book, dict):
                lang = str(book.get("language", "unknown"))
                cat = str(book.get("category", "unknown"))
                fmt = str(book.get("format", "unknown"))
                by_lang[lang] = by_lang.get(lang, 0) + 1
                by_cat[cat] = by_cat.get(cat, 0) + 1
                by_fmt[fmt] = by_fmt.get(fmt, 0) + 1
        summary = {
            "totalBooks": len(payload["books"]),
            "byLanguage": by_lang,
            "byCategory": by_cat,
            "byFormat": by_fmt,
        }
    return len(errors) == 0, errors, summary


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate BookVerse catalogue.json")
    parser.add_argument("catalogue", type=Path, help="Path to catalogue.json")
    parser.add_argument(
        "--schema",
        type=Path,
        default=Path(__file__).resolve().parent / "schema" / "catalogue.schema.json",
        help="Path to catalogue.schema.json",
    )
    parser.add_argument(
        "--blocklist",
        type=Path,
        default=Path(__file__).resolve().parent / "blocklist.json",
        help="Path to blocklist.json",
    )
    args = parser.parse_args(argv)

    ok, errors, summary = validate_catalogue_file(
        catalogue_path=args.catalogue,
        schema_path=args.schema,
        blocklist_path=args.blocklist,
    )
    print(f"Summary: {json.dumps(summary, ensure_ascii=False)}")
    if not ok:
        print(f"Validation FAILED with {len(errors)} error(s):", file=sys.stderr)
        for err in errors[:25]:
            print(f"  - {err}", file=sys.stderr)
        return 1
    print("Validation PASSED: 0 errors.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
