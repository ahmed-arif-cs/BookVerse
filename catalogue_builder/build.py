"""Main build CLI for generating and validating BookVerse's unified catalogue.json."""

from __future__ import annotations

import argparse
import gzip
import json
import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .fetchers import fetch_gutendex_books, fetch_internet_archive_comics, load_curated_books, load_curated_urdu
from .http_client import HttpClientError, PoliteHttpClient
from .license_filter import RejectionRecord
from .validator import load_blocklist_ids, validate_catalogue_file

PACKAGE_DIR = Path(__file__).resolve().parent
DEFAULT_SCHEMA = PACKAGE_DIR / "schema" / "catalogue.schema.json"
DEFAULT_BLOCKLIST = PACKAGE_DIR / "blocklist.json"
DEFAULT_CURATED_DIR = PACKAGE_DIR / "curated"
DEFAULT_URDU = DEFAULT_CURATED_DIR / "urdu.json"


def apply_blocklist(
    books: list[dict[str, Any]],
    blocked_ids: set[str],
) -> tuple[list[dict[str, Any]], list[RejectionRecord]]:
    kept: list[dict[str, Any]] = []
    excluded: list[RejectionRecord] = []
    for book in books:
        bid = str(book.get("id") or "")
        if bid in blocked_ids:
            excluded.append(RejectionRecord("blocklist", bid, "excluded by takedown blocklist.json"))
        else:
            kept.append(book)
    return kept, excluded


def compute_counts(books: list[dict[str, Any]]) -> dict[str, Any]:
    by_language: dict[str, int] = {}
    by_category: dict[str, int] = {}
    by_format: dict[str, int] = {}
    for book in books:
        lang = str(book.get("language", "unknown"))
        cat = str(book.get("category", "unknown"))
        fmt = str(book.get("format", "unknown"))
        by_language[lang] = by_language.get(lang, 0) + 1
        by_category[cat] = by_category.get(cat, 0) + 1
        by_format[fmt] = by_format.get(fmt, 0) + 1
    return {
        "total": len(books),
        "byLanguage": by_language,
        "byCategory": by_category,
        "byFormat": by_format,
    }


def build_catalogue(
    output_path: Path,
    client: PoliteHttpClient,
    gutendex_target: int = 3000,
    ia_comics_target: int = 40,
    curated_urdu_path: Path = DEFAULT_URDU,
    curated_dir: Path | None = None,
    blocklist_path: Path = DEFAULT_BLOCKLIST,
    schema_path: Path = DEFAULT_SCHEMA,
    compute_checksums: bool = False,
    fail_on_source_error: bool = False,
    write_gzip: bool = True,
    report_path: Path | None = None,
) -> dict[str, Any]:
    generated_iso = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    all_books: list[dict[str, Any]] = []
    rejections: list[RejectionRecord] = []
    source_errors: list[str] = []

    if gutendex_target > 0:
        try:
            g_books, g_rej = fetch_gutendex_books(
                client=client,
                target_count=gutendex_target,
                generated_iso=generated_iso,
            )
            all_books.extend(g_books)
            rejections.extend(g_rej)
        except Exception as err:
            msg = f"Gutendex fetch failed: {err}"
            if fail_on_source_error:
                raise RuntimeError(msg) from err
            source_errors.append(msg)

    if ia_comics_target > 0:
        try:
            ia_books, ia_rej = fetch_internet_archive_comics(
                client=client,
                target_count=ia_comics_target,
                generated_iso=generated_iso,
            )
            all_books.extend(ia_books)
            rejections.extend(ia_rej)
        except Exception as err:
            msg = f"Internet Archive comics fetch failed: {err}"
            if fail_on_source_error:
                raise RuntimeError(msg) from err
            source_errors.append(msg)

    if curated_dir is not None:
        all_books.extend(load_curated_books(curated_dir))
    elif curated_urdu_path != DEFAULT_URDU:
        all_books.extend(load_curated_urdu(curated_urdu_path))
    else:
        all_books.extend(load_curated_books(DEFAULT_CURATED_DIR))

    blocked_ids = load_blocklist_ids(blocklist_path)
    filtered_books, block_rejections = apply_blocklist(all_books, blocked_ids)
    rejections.extend(block_rejections)

    if compute_checksums:
        for book in filtered_books:
            try:
                digest, size = client.compute_sha256_and_size(book["fileUrl"])
                book["checksum"] = digest
                book["fileSizeBytes"] = size
            except HttpClientError:
                book["checksum"] = "unavailable"

    counts = compute_counts(filtered_books)
    payload = {
        "version": 1,
        "generatedAt": generated_iso,
        "counts": counts,
        "books": filtered_books,
    }

    output_path.parent.mkdir(parents=True, exist_ok=True)
    serialized = json.dumps(payload, ensure_ascii=False, indent=2)
    output_path.write_text(serialized + "\n", encoding="utf-8")

    if write_gzip:
        gz_path = Path(str(output_path) + ".gz")
        gz_path.write_bytes(gzip.compress((serialized + "\n").encode("utf-8"), compresslevel=9))

    ok, errors, _ = validate_catalogue_file(
        catalogue_path=output_path,
        schema_path=schema_path,
        blocklist_path=blocklist_path,
    )
    if not ok:
        raise RuntimeError(f"Catalogue validation failed: {errors[:5]}")

    report = {
        "generatedAt": generated_iso,
        "counts": counts,
        "rejectedCount": len(rejections),
        "rejectionsSample": [
            {"source": r.source, "id": r.item_id, "reason": r.reason} for r in rejections[:100]
        ],
        "sourceErrors": source_errors,
    }
    if report_path is not None:
        report_path.parent.mkdir(parents=True, exist_ok=True)
        report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    return report


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build BookVerse unified catalogue.json")
    parser.add_argument("--output", type=Path, default=Path("dist/catalogue.json"))
    parser.add_argument("--report", type=Path, default=Path("dist/build_report.json"))
    parser.add_argument("--gutendex-target", type=int, default=3000)
    parser.add_argument("--ia-comics-target", type=int, default=40)
    parser.add_argument("--delay-sec", type=float, default=0.5)
    parser.add_argument("--compute-checksums", action="store_true")
    parser.add_argument("--strict-sources", action="store_true")
    args = parser.parse_args(argv)

    client = PoliteHttpClient(min_interval_sec=args.delay_sec)
    report = build_catalogue(
        output_path=args.output,
        client=client,
        gutendex_target=args.gutendex_target,
        ia_comics_target=args.ia_comics_target,
        compute_checksums=args.compute_checksums,
        fail_on_source_error=args.strict_sources,
        report_path=args.report,
    )
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
