"""Source fetchers for Gutendex, Internet Archive, and curated Urdu JSON."""

from __future__ import annotations

import json
import urllib.parse
from pathlib import Path
from typing import Any

from .http_client import HttpClientError, PoliteHttpClient
from .license_filter import (
    RejectionRecord,
    filter_gutendex_book,
    filter_internet_archive_item,
)


def fetch_gutendex_books(
    client: PoliteHttpClient,
    target_count: int = 3000,
    base_url: str = "https://gutendex.com",
    generated_iso: str = "2026-11-29T00:00:00Z",
    max_pages: int = 200,
) -> tuple[list[dict[str, Any]], list[RejectionRecord]]:
    """Fetch up to `target_count` English PD EPUB books ordered by Gutendex popularity."""
    books: list[dict[str, Any]] = []
    rejections: list[RejectionRecord] = []
    seen_ids: set[str] = set()

    # Do not pass query filters (mime_type/languages/copyright): unfiltered /books/?page=N is cached
    # fast on gutendex.com whereas filtered queries often hit origin timeouts; filter strictly in Python.
    next_url: str | None = f"{base_url.rstrip('/')}/books/"
    pages_fetched = 0

    while next_url and len(books) < target_count and pages_fetched < max_pages:
        try:
            payload = json.loads(client.get_text(next_url))
        except HttpClientError as err:
            if pages_fetched == 0:
                raise
            rejections.append(
                RejectionRecord("gutendex", f"page-{pages_fetched + 1}", f"stopped early after partial fetch: {err}")
            )
            break
        pages_fetched += 1
        results = payload.get("results") or []
        if not results:
            break

        for raw in results:
            if len(books) >= target_count:
                break
            book, rejection = filter_gutendex_book(raw, generated_iso=generated_iso)
            if rejection is not None:
                rejections.append(rejection)
                continue
            if book is not None and book["id"] not in seen_ids:
                seen_ids.add(book["id"])
                books.append(book)

        raw_next = payload.get("next")
        if isinstance(raw_next, str) and raw_next.startswith("http://"):
            raw_next = "https://" + raw_next[len("http://") :]
        next_url = raw_next if isinstance(raw_next, str) and raw_next.strip() else None

    return books, rejections


def fetch_internet_archive_comics(
    client: PoliteHttpClient,
    target_count: int = 40,
    search_rows: int = 100,
    generated_iso: str | None = None,
) -> tuple[list[dict[str, Any]], list[RejectionRecord]]:
    """Fetch and strictly verify per-item license metadata for Internet Archive comics."""
    query = (
        "mediatype:texts AND (collection:comics OR subject:comics) "
        "AND (licenseurl:*publicdomain* OR licenseurl:*creativecommons*)"
    )
    params = urllib.parse.urlencode(
        {
            "q": query,
            "fl[]": "identifier",
            "sort[]": "downloads desc",
            "rows": str(search_rows),
            "page": "1",
            "output": "json",
        }
    )
    search_url = f"https://archive.org/advancedsearch.php?{params}"
    search_payload = json.loads(client.get_text(search_url))
    docs = (search_payload.get("response") or {}).get("docs") or []

    books: list[dict[str, Any]] = []
    rejections: list[RejectionRecord] = []
    seen_ids: set[str] = set()

    for doc in docs:
        if len(books) >= target_count:
            break
        identifier = str((doc or {}).get("identifier") or "").strip()
        if not identifier:
            continue
        meta_url = f"https://archive.org/metadata/{urllib.parse.quote(identifier)}"
        try:
            metadata = json.loads(client.get_text(meta_url))
        except HttpClientError as err:
            rejections.append(RejectionRecord("internet_archive", f"ia-{identifier}", f"metadata fetch error: {err}"))
            continue

        book, rejection = filter_internet_archive_item(
            metadata_payload=metadata,
            default_category="Comics",
            generated_iso=generated_iso,
        )
        if rejection is not None:
            rejections.append(rejection)
            continue
        if book is not None and book["id"] not in seen_ids:
            seen_ids.add(book["id"])
            books.append(book)

    return books, rejections


def load_curated_urdu(path: Path) -> list[dict[str, Any]]:
    """Load verified curated books from a single curated JSON file."""
    if not path.exists():
        return []
    payload = json.loads(path.read_text(encoding="utf-8"))
    raw_books = payload.get("books")
    if raw_books is None:
        return []
    if not isinstance(raw_books, list):
        raise ValueError(f"Curated JSON 'books' must be a list: {path}")
    return [dict(item) for item in raw_books]


def load_curated_books(curated_dir: Path) -> list[dict[str, Any]]:
    """Load all verified curated JSON files (`english.json`, `urdu.json`, etc.) under `curated_dir`."""
    if not curated_dir.exists() or not curated_dir.is_dir():
        return []
    books: list[dict[str, Any]] = []
    for json_path in sorted(curated_dir.glob("*.json")):
        books.extend(load_curated_urdu(json_path))
    return books
