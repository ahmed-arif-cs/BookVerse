"""Conservative license verification and record normalization for BookVerse."""

from __future__ import annotations

import re
import urllib.parse
from dataclasses import dataclass
from datetime import datetime, timezone
from typing import Any

MAX_BOOK_FILE_BYTES = 100 * 1024 * 1024

RESTRICTED_IA_COLLECTIONS = {
    "inlibrary",
    "printdisabled",
    "borrow",
    "lendinglibrary",
    "internetarchivebooks",
}

DISALLOWED_IA_FORMATS = {
    "lcp encrypted epub",
    "acs encrypted epub",
    "daisy",
    "encrypted",
}

ALLOWED_IA_LICENSE_PREFIXES: tuple[tuple[str, str], ...] = (
    ("https://creativecommons.org/publicdomain/mark/1.0", "Public Domain Mark 1.0"),
    ("https://creativecommons.org/publicdomain/zero/1.0", "CC0 1.0 Public Domain"),
    ("https://creativecommons.org/licenses/by/", "Creative Commons Attribution (CC BY)"),
    ("https://creativecommons.org/licenses/by-sa/", "Creative Commons Attribution-ShareAlike (CC BY-SA)"),
)


@dataclass(frozen=True)
class RejectionRecord:
    source: str
    item_id: str
    reason: str


def _normalize_license_url(raw: str | None) -> str:
    if not raw:
        return ""
    value = raw.strip().lower()
    if value.startswith("http://"):
        value = "https://" + value[len("http://") :]
    return value.rstrip("/")


def classify_ia_license_url(raw_url: str | None) -> str | None:
    """Return canonical license name ONLY if licenseurl matches an explicit allowlist."""
    norm = _normalize_license_url(raw_url)
    if not norm:
        return None
    if "/by-nc" in norm or "/by-nd" in norm or "nc-" in norm or "nd-" in norm:
        return None
    for prefix, label in ALLOWED_IA_LICENSE_PREFIXES:
        norm_prefix = prefix.rstrip("/")
        if norm == norm_prefix or norm.startswith(norm_prefix + "/") or norm.startswith(prefix):
            return label
    return None


def _is_https_url(url: str | None) -> bool:
    if not url or not isinstance(url, str):
        return False
    parsed = urllib.parse.urlparse(url.strip())
    return parsed.scheme.lower() == "https" and bool(parsed.netloc)


def _map_gutendex_category(subjects: list[str], bookshelves: list[str]) -> str:
    haystack = " ".join([*subjects, *bookshelves]).lower()
    if "comic" in haystack or "graphic novel" in haystack or "caricature" in haystack:
        return "Comics"
    if "poetry" in haystack or "poems" in haystack or "verse" in haystack:
        return "Poetry"
    if "short stor" in haystack or "fairy tale" in haystack or "folk tale" in haystack or "fables" in haystack:
        return "Stories"
    return "Novels"


def filter_gutendex_book(
    raw: dict[str, Any],
    generated_iso: str,
) -> tuple[dict[str, Any] | None, RejectionRecord | None]:
    """Validate and convert a raw Gutendex book payload into a unified BookVerse record."""
    gid = raw.get("id")
    item_id = f"gutenberg-{gid}" if gid is not None else "gutenberg-unknown"

    if not isinstance(gid, int) or gid <= 0:
        return None, RejectionRecord("gutendex", item_id, "missing or invalid integer id")

    if raw.get("copyright") is not False:
        return None, RejectionRecord("gutendex", item_id, f"copyright status not explicitly False ({raw.get('copyright')!r})")

    languages = raw.get("languages") or []
    if "en" not in languages:
        return None, RejectionRecord("gutendex", item_id, f"unsupported language list {languages!r}")

    title = (raw.get("title") or "").strip()
    if not title:
        return None, RejectionRecord("gutendex", item_id, "blank title")

    raw_authors = raw.get("authors") or []
    authors = [
        a.get("name", "").strip()
        for a in raw_authors
        if isinstance(a, dict) and isinstance(a.get("name"), str) and a.get("name", "").strip()
    ]
    if not authors:
        authors = ["Unknown"]

    formats = raw.get("formats") or {}
    epub_url = formats.get("application/epub+zip") or formats.get("application/epub")
    if not _is_https_url(epub_url):
        return None, RejectionRecord("gutendex", item_id, "no HTTPS EPUB format URL available")

    cover_url = formats.get("image/jpeg")
    if cover_url and not _is_https_url(cover_url):
        cover_url = None

    summaries = [s.strip() for s in (raw.get("summaries") or []) if isinstance(s, str) and s.strip()]
    subjects = [s.strip() for s in (raw.get("subjects") or []) if isinstance(s, str) and s.strip()]
    bookshelves = [s.strip() for s in (raw.get("bookshelves") or []) if isinstance(s, str) and s.strip()]
    description = summaries[0] if summaries else (
        f"Public domain edition from Project Gutenberg. Subjects: {', '.join(subjects[:3])}."
        if subjects
        else "Public domain book indexed via Gutendex from Project Gutenberg."
    )

    download_count = raw.get("download_count")
    if not isinstance(download_count, int) or download_count < 0:
        download_count = None

    author_text = ", ".join(authors)
    book = {
        "id": item_id,
        "title": title,
        "authors": authors,
        "language": "en",
        "category": _map_gutendex_category(subjects, bookshelves),
        "description": description,
        "coverUrl": cover_url,
        "format": "epub",
        "fileUrl": epub_url.strip(),
        "fileSizeBytes": 0,
        "checksum": "unavailable",
        "source": f"Project Gutenberg via Gutendex (https://www.gutenberg.org/ebooks/{gid})",
        "license": "Public Domain (United States)",
        "attribution": f"{author_text}; digitized by Project Gutenberg volunteers",
        "permissionStatus": "Verified US Public Domain (copyright=false in Gutendex metadata)",
        "addedAtIso": generated_iso,
        "downloadCount": download_count,
    }
    return book, None


def filter_internet_archive_item(
    metadata_payload: dict[str, Any],
    default_category: str = "Comics",
    generated_iso: str | None = None,
) -> tuple[dict[str, Any] | None, RejectionRecord | None]:
    """Conservatively validate a single Internet Archive `/metadata/<id>` JSON payload."""
    md = metadata_payload.get("metadata") or {}
    identifier = str(md.get("identifier") or "").strip()
    item_id = f"ia-{identifier}" if identifier else "ia-unknown"

    if not identifier or not re.match(r"^[A-Za-z0-9._-]+$", identifier):
        return None, RejectionRecord("internet_archive", item_id, "missing or invalid identifier")

    if str(md.get("access-restricted-item") or "").strip().lower() == "true":
        return None, RejectionRecord("internet_archive", item_id, "access-restricted-item is true")

    raw_collections = md.get("collection") or []
    if isinstance(raw_collections, str):
        raw_collections = [raw_collections]
    collections_lower = {str(c).strip().lower() for c in raw_collections}
    restricted_hits = sorted(collections_lower & RESTRICTED_IA_COLLECTIONS)
    if restricted_hits:
        return None, RejectionRecord(
            "internet_archive",
            item_id,
            f"belongs to restricted/lending collection(s): {', '.join(restricted_hits)}",
        )

    license_url_raw = md.get("licenseurl")
    if isinstance(license_url_raw, list):
        license_url_raw = license_url_raw[0] if license_url_raw else None
    license_label = classify_ia_license_url(license_url_raw)
    if not license_label:
        return None, RejectionRecord(
            "internet_archive",
            item_id,
            f"missing or unapproved per-item licenseurl ({license_url_raw!r}); uploader tags alone are insufficient",
        )

    title = str(md.get("title") or "").strip()
    if not title:
        return None, RejectionRecord("internet_archive", item_id, "blank title")

    raw_creator = md.get("creator")
    if isinstance(raw_creator, list):
        authors = [str(c).strip() for c in raw_creator if str(c).strip()]
    elif isinstance(raw_creator, str) and raw_creator.strip():
        authors = [raw_creator.strip()]
    else:
        authors = ["Internet Archive Contributor"]

    files = metadata_payload.get("files") or []
    chosen_file, chosen_format = _pick_ia_comic_file(files)
    if not chosen_file or not chosen_format:
        return None, RejectionRecord(
            "internet_archive",
            item_id,
            "no public non-encrypted .cbz/.pdf/.epub file <= 100 MiB found",
        )

    file_name = str(chosen_file["name"])
    encoded_name = urllib.parse.quote(file_name, safe="/")
    file_url = f"https://archive.org/download/{identifier}/{encoded_name}"

    try:
        file_size = int(chosen_file.get("size") or 0)
    except (TypeError, ValueError):
        file_size = 0
    if file_size <= 0 or file_size > MAX_BOOK_FILE_BYTES:
        return None, RejectionRecord("internet_archive", item_id, f"invalid or over-limit file size: {file_size}")

    raw_desc = md.get("description")
    if isinstance(raw_desc, list):
        raw_desc = " ".join(str(x) for x in raw_desc)
    description = re.sub(r"<[^>]+>", " ", str(raw_desc or "")).strip()
    description = re.sub(r"\s+", " ", description)
    if not description:
        description = f"{default_category} work archived on Internet Archive under {license_label}."

    added_iso = generated_iso or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    raw_added = str(md.get("addeddate") or "").strip()
    if re.match(r"^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}:\d{2}", raw_added):
        added_iso = raw_added[:10] + "T" + raw_added[11:19] + "Z"

    book = {
        "id": item_id,
        "title": title,
        "authors": authors,
        "language": "en",
        "category": default_category,
        "description": description[:1200],
        "coverUrl": None,
        "format": chosen_format,
        "fileUrl": file_url,
        "fileSizeBytes": file_size,
        "checksum": "unavailable",
        "source": f"Internet Archive (https://archive.org/details/{identifier})",
        "license": f"{license_label} ({str(license_url_raw).strip()})",
        "attribution": f"{', '.join(authors)} via Internet Archive ({identifier})",
        "permissionStatus": f"Verified per-item licenseurl: {str(license_url_raw).strip()}",
        "addedAtIso": added_iso,
        "downloadCount": None,
    }
    return book, None


def _pick_ia_comic_file(files: list[dict[str, Any]]) -> tuple[dict[str, Any] | None, str | None]:
    candidates: list[tuple[int, dict[str, Any], str]] = []
    for entry in files:
        if not isinstance(entry, dict):
            continue
        if str(entry.get("private") or "").strip().lower() == "true":
            continue
        fmt_label = str(entry.get("format") or "").strip().lower()
        if fmt_label in DISALLOWED_IA_FORMATS or "encrypted" in fmt_label:
            continue
        name = str(entry.get("name") or "").strip()
        lower = name.lower()
        try:
            size = int(entry.get("size") or 0)
        except (TypeError, ValueError):
            size = 0
        if size <= 0 or size > MAX_BOOK_FILE_BYTES:
            continue

        if lower.endswith(".cbz"):
            candidates.append((0, entry, "cbz"))
        elif lower.endswith(".pdf") and fmt_label in {"text pdf", "image container pdf", "additional text pdf", "pdf"}:
            candidates.append((1, entry, "pdf"))
        elif lower.endswith(".epub") and fmt_label == "epub":
            candidates.append((2, entry, "epub"))

    if not candidates:
        return None, None
    candidates.sort(key=lambda item: (item[0], int(item[1].get("size") or 0)))
    _, best_entry, best_format = candidates[0]
    return best_entry, best_format
