"""Moderator ingestion & validation tool for writer-submitted BookVerse works."""

from __future__ import annotations

import argparse
import hashlib
import html
import json
import re
import urllib.parse
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .validator import ALLOWED_FORMATS, ALLOWED_LANGUAGES, MAX_BOOK_FILE_BYTES, validate_catalogue_data

MAX_ARCHIVE_ENTRIES = 10_000
MAX_ARCHIVE_UNCOMPRESSED_BYTES = 500 * 1024 * 1024
MAX_ARCHIVE_COMPRESSION_RATIO = 100
ALLOWED_CATEGORIES = ("Poetry", "Novels", "Stories", "Comics")
LICENSE_LABELS = {
    "CC BY 4.0": "Creative Commons Attribution 4.0 International (CC BY 4.0)",
    "CC BY-SA 4.0": "Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)",
    "CC0 1.0": "Creative Commons Zero 1.0 Public Domain Dedication (CC0 1.0)",
    "BOOKVERSE_NON_EXCLUSIVE": "BookVerse Non-Exclusive Reading License (All Rights Reserved by Author)",
}
DRIVE_PREFIX_RE = re.compile(r"^[a-zA-Z]:")
SLUG_RE = re.compile(r"[^a-z0-9]+")


class WriterIngestError(ValueError):
    """Raised when a writer submission fails legal, metadata, or archive validation."""


def _validate_https_url(url: str, field_name: str) -> str:
    cleaned = url.strip()
    parsed = urllib.parse.urlparse(cleaned)
    if parsed.scheme.lower() != "https" or not parsed.netloc:
        raise WriterIngestError(f"{field_name} must be a valid HTTPS URL (got {url!r})")
    return cleaned


def _validate_archive_path(name: str) -> None:
    normalized = name.replace("\\", "/")
    if (
        normalized.startswith("/")
        or DRIVE_PREFIX_RE.match(normalized)
        or any(part in ("..", ".") for part in normalized.split("/"))
    ):
        raise WriterIngestError(f"Unsafe archive entry path: {name!r}")


def _has_supported_comic_image_magic(ext: str, header: bytes) -> bool:
    if ext in (".jpg", ".jpeg"):
        return header.startswith(b"\xff\xd8\xff")
    if ext == ".png":
        return header.startswith(b"\x89PNG\r\n\x1a\n")
    if ext == ".webp":
        return len(header) >= 12 and header[:4] == b"RIFF" and header[8:12] == b"WEBP"
    return False


def validate_submission_file(file_path: Path, fmt: str) -> tuple[str, int]:
    """Validate an approved submission binary (.epub/.pdf/.cbz) and return (sha256_hex, size_bytes)."""
    if fmt not in ALLOWED_FORMATS:
        raise WriterIngestError(f"Unsupported format {fmt!r}")
    if not file_path.exists() or not file_path.is_file():
        raise WriterIngestError(f"Submission file does not exist: {file_path}")

    size_bytes = file_path.stat().st_size
    if size_bytes <= 0:
        raise WriterIngestError("Submission file is empty.")
    if size_bytes > MAX_BOOK_FILE_BYTES:
        raise WriterIngestError(f"Submission file exceeds 100 MiB cap ({size_bytes} bytes).")

    raw = file_path.read_bytes()
    if fmt == "pdf":
        if not raw.startswith(b"%PDF-"):
            raise WriterIngestError("PDF submission does not start with %PDF- signature.")
    else:
        try:
            with zipfile.ZipFile(file_path, "r") as zf:
                infos = zf.infolist()
                if not infos:
                    raise WriterIngestError("Archive is empty.")
                if len(infos) > MAX_ARCHIVE_ENTRIES:
                    raise WriterIngestError("Archive exceeds maximum entry limit.")

                seen: set[str] = set()
                total_uncompressed = 0
                comic_images = 0

                for idx, info in enumerate(infos):
                    if info.flag_bits & 0x1:
                        raise WriterIngestError("Encrypted archive entries are not allowed.")
                    if info.compress_type not in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED):
                        raise WriterIngestError(f"Unsupported compression method in {info.filename!r}.")
                    unix_mode = (info.external_attr >> 16) & 0o170000
                    if unix_mode == 0o120000:
                        raise WriterIngestError(f"Symbolic link entry not allowed: {info.filename!r}")
                    _validate_archive_path(info.filename)
                    if info.filename in seen:
                        raise WriterIngestError(f"Duplicate archive entry: {info.filename!r}")
                    seen.add(info.filename)

                    if info.file_size > MAX_ARCHIVE_UNCOMPRESSED_BYTES:
                        raise WriterIngestError("Archive entry exceeds expansion limit.")
                    total_uncompressed += info.file_size
                    if total_uncompressed > MAX_ARCHIVE_UNCOMPRESSED_BYTES:
                        raise WriterIngestError("Archive exceeds total uncompressed expansion limit.")
                    if info.file_size > 0 and (
                        info.compress_size == 0 or info.file_size > info.compress_size * MAX_ARCHIVE_COMPRESSION_RATIO
                    ):
                        raise WriterIngestError("Archive compression ratio exceeds safety limit.")

                    if fmt == "epub" and idx == 0:
                        if (
                            info.filename != "mimetype"
                            or info.compress_type != zipfile.ZIP_STORED
                            or zf.read(info) != b"application/epub+zip"
                        ):
                            raise WriterIngestError("EPUB must start with stored mimetype 'application/epub+zip'.")

                    if fmt == "cbz":
                        lower = info.filename.lower()
                        for ext in (".jpg", ".jpeg", ".png", ".webp"):
                            if lower.endswith(ext):
                                header = zf.read(info)[:16]
                                if not _has_supported_comic_image_magic(ext, header):
                                    raise WriterIngestError(f"Invalid image magic bytes in CBZ entry {info.filename!r}.")
                                comic_images += 1
                                break

                if fmt == "epub" and "mimetype" not in seen:
                    raise WriterIngestError("EPUB missing mimetype entry.")
                if fmt == "cbz" and comic_images == 0:
                    raise WriterIngestError("CBZ archive contains no valid comic images.")
        except zipfile.BadZipFile as err:
            raise WriterIngestError(f"Malformed {fmt.upper()} archive: {err}") from err

    sha256_hex = hashlib.sha256(raw).hexdigest()
    return sha256_hex, size_bytes


def build_epub_from_text(
    title: str,
    author_name: str,
    language: str,
    description: str,
    inline_text: str,
    out_path: Path,
    book_id: str = "bookverse-writer-submission",
) -> Path:
    """Package sanitized plain-text writer submission into a valid flat XHTML EPUB."""
    clean_text = inline_text.strip()
    if not clean_text:
        raise WriterIngestError("inlineText cannot be blank when generating EPUB.")
    direction = "rtl" if language == "ur" else "ltr"

    paragraphs = [
        f"<p>{html.escape(block.strip()).replace(chr(10), '<br/>')}</p>"
        for block in re.split(r"\n\s*\n", clean_text)
        if block.strip()
    ]
    body_html = "\n    ".join(paragraphs)

    container_xml = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">\n'
        "  <rootfiles>\n"
        '    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>\n'
        "  </rootfiles>\n"
        "</container>\n"
    )
    content_opf = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<package xmlns="http://www.idpf.org/2007/opf" unique-identifier="bookid" version="2.0">\n'
        '  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">\n'
        f'    <dc:identifier id="bookid">{html.escape(book_id)}</dc:identifier>\n'
        f"    <dc:title>{html.escape(title)}</dc:title>\n"
        f"    <dc:creator>{html.escape(author_name)}</dc:creator>\n"
        f"    <dc:language>{html.escape(language)}</dc:language>\n"
        f"    <dc:description>{html.escape(description)}</dc:description>\n"
        "  </metadata>\n"
        "  <manifest>\n"
        '    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>\n'
        '    <item id="chap1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>\n'
        "  </manifest>\n"
        '  <spine toc="ncx">\n'
        '    <itemref idref="chap1"/>\n'
        "  </spine>\n"
        "</package>\n"
    )
    toc_ncx = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">\n'
        f'  <head><meta name="dtb:uid" content="{html.escape(book_id)}"/></head>\n'
        f"  <docTitle><text>{html.escape(title)}</text></docTitle>\n"
        "  <navMap>\n"
        '    <navPoint id="navPoint-1" playOrder="1">\n'
        f"      <navLabel><text>{html.escape(title)}</text></navLabel>\n"
        '      <content src="chapter1.xhtml"/>\n'
        "    </navPoint>\n"
        "  </navMap>\n"
        "</ncx>\n"
    )
    chapter_xhtml = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.1//EN" "http://www.w3.org/TR/xhtml11/DTD/xhtml11.dtd">\n'
        f'<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="{html.escape(language)}" dir="{direction}">\n'
        "<head>\n"
        f"  <title>{html.escape(title)}</title>\n"
        "</head>\n"
        f'<body dir="{direction}">\n'
        f"  <h1>{html.escape(title)}</h1>\n"
        f"  <p><em>{html.escape(author_name)}</em></p>\n"
        f"  {body_html}\n"
        "</body>\n"
        "</html>\n"
    )

    out_path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out_path, "w") as zf:
        mime_info = zipfile.ZipInfo("mimetype")
        mime_info.compress_type = zipfile.ZIP_STORED
        zf.writestr(mime_info, b"application/epub+zip")
        zf.writestr("META-INF/container.xml", container_xml.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)
        zf.writestr("OEBPS/content.opf", content_opf.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)
        zf.writestr("OEBPS/toc.ncx", toc_ncx.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)
        zf.writestr("OEBPS/chapter1.xhtml", chapter_xhtml.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)
    return out_path


def _generate_book_id(title: str, sha256_hex: str) -> str:
    slug = SLUG_RE.sub("-", title.lower()).strip("-")[:32] or "submission"
    return f"writer-{slug}-{sha256_hex[:8]}"


def _resolve_license(choice: str) -> str:
    cleaned = choice.strip()
    if cleaned in LICENSE_LABELS:
        return LICENSE_LABELS[cleaned]
    if cleaned in LICENSE_LABELS.values():
        return cleaned
    raise WriterIngestError(
        f"Unsupported licenseChoice {choice!r}; must be one of {list(LICENSE_LABELS.keys())}"
    )


def ingest_submission(
    submission: dict[str, Any],
    curated_dir: Path,
    input_file: Path | None = None,
    generated_epub_path: Path | None = None,
    schema_path: Path | None = None,
    added_at_iso: str | None = None,
) -> dict[str, Any]:
    """Validate an approved writer submission, generate its curated Book entry, and write curated JSON."""
    if submission.get("agreementAccepted") is not True:
        raise WriterIngestError("Writer agreement must be accepted (agreementAccepted=true) before ingestion.")

    title = str(submission.get("title") or "").strip()
    author_name = str(submission.get("authorName") or "").strip()
    language = str(submission.get("language") or "").strip().lower()
    category = str(submission.get("category") or "").strip()
    description = str(submission.get("description") or "").strip()
    license_choice = str(submission.get("licenseChoice") or "").strip()
    file_url = _validate_https_url(str(submission.get("fileUrl") or ""), "fileUrl")

    raw_cover = submission.get("coverUrl")
    cover_url: str | None = None
    if isinstance(raw_cover, str) and raw_cover.strip():
        cover_url = _validate_https_url(raw_cover, "coverUrl")

    if not title:
        raise WriterIngestError("title must be non-blank.")
    if not author_name:
        raise WriterIngestError("authorName must be non-blank.")
    if language not in ALLOWED_LANGUAGES:
        raise WriterIngestError(f"language must be one of {sorted(ALLOWED_LANGUAGES)} (got {language!r})")
    if category not in ALLOWED_CATEGORIES:
        raise WriterIngestError(f"category must be one of {ALLOWED_CATEGORIES} (got {category!r})")
    if not description:
        raise WriterIngestError("description must be non-blank.")

    license_text = _resolve_license(license_choice)
    inline_text = str(submission.get("inlineText") or "").strip()

    if input_file is not None:
        fmt = str(submission.get("format") or input_file.suffix.lstrip(".")).strip().lower()
        target_file = input_file
    elif inline_text:
        fmt = "epub"
        if generated_epub_path is None:
            raise WriterIngestError("generated_epub_path is required when ingesting inlineText.")
        target_file = build_epub_from_text(
            title=title,
            author_name=author_name,
            language=language,
            description=description,
            inline_text=inline_text,
            out_path=generated_epub_path,
        )
    else:
        raise WriterIngestError("Either input_file or non-blank inlineText must be provided.")

    sha256_hex, size_bytes = validate_submission_file(target_file, fmt)
    book_id = str(submission.get("id") or "").strip() or _generate_book_id(title, sha256_hex)
    timestamp = added_at_iso or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    entry: dict[str, Any] = {
        "id": book_id,
        "title": title,
        "authors": [author_name],
        "language": language,
        "category": category,
        "description": description,
        "coverUrl": cover_url,
        "format": fmt,
        "fileUrl": file_url,
        "fileSizeBytes": size_bytes,
        "checksum": sha256_hex,
        "source": f"BookVerse Writer Submission ({author_name})",
        "license": license_text,
        "attribution": f"Written and submitted by {author_name}; licensed to BookVerse under {license_text}",
        "permissionStatus": f"Verified writer submission ({license_choice}; manual moderator approval on {timestamp})",
        "addedAtIso": timestamp,
        "downloadCount": 0,
    }

    target_name = "urdu.json" if language == "ur" else "english.json"
    curated_path = curated_dir / target_name
    if curated_path.exists():
        curated_payload = json.loads(curated_path.read_text(encoding="utf-8"))
    else:
        curated_payload = {
            "version": 1,
            "description": f"Curated verified {language.upper()} books and writer submissions for BookVerse.",
            "books": [],
        }

    books = [b for b in (curated_payload.get("books") or []) if b.get("id") != book_id]
    books.append(entry)
    curated_payload["books"] = books

    candidate_catalogue = {
        "version": 1,
        "generatedAt": timestamp,
        "books": books,
    }
    errors = validate_catalogue_data(candidate_catalogue, schema_path=schema_path)
    if errors:
        raise WriterIngestError(f"Generated curated entry failed validation: {errors[:3]}")

    curated_path.parent.mkdir(parents=True, exist_ok=True)
    curated_path.write_text(json.dumps(curated_payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return entry


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate & ingest an approved writer submission into curated JSON")
    parser.add_argument("--submission", type=Path, required=True, help="Path to submission metadata JSON")
    parser.add_argument("--input-file", type=Path, default=None, help="Path to attached .epub/.pdf/.cbz file")
    parser.add_argument(
        "--generated-epub",
        type=Path,
        default=None,
        help="Output path for EPUB generated from inlineText submission",
    )
    parser.add_argument(
        "--curated-dir",
        type=Path,
        default=Path(__file__).resolve().parent / "curated",
        help="Directory holding curated/*.json",
    )
    parser.add_argument(
        "--schema",
        type=Path,
        default=Path(__file__).resolve().parent / "schema" / "catalogue.schema.json",
        help="Path to catalogue.schema.json",
    )
    args = parser.parse_args(argv)

    submission = json.loads(args.submission.read_text(encoding="utf-8"))
    entry = ingest_submission(
        submission=submission,
        curated_dir=args.curated_dir,
        input_file=args.input_file,
        generated_epub_path=args.generated_epub,
        schema_path=args.schema,
    )
    print(json.dumps(entry, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
