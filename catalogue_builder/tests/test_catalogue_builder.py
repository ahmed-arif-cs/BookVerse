"""Offline unit tests for BookVerse catalogue builder filters, validator, and CLI."""

from __future__ import annotations

import gzip
import json
import tempfile
import unittest
import zipfile
from pathlib import Path

from catalogue_builder.build import apply_blocklist, build_catalogue
from catalogue_builder.fetchers import (
    fetch_gutendex_books,
    fetch_internet_archive_comics,
    load_curated_books,
    load_curated_urdu,
)
from catalogue_builder.http_client import HttpClientError, PoliteHttpClient, ensure_https_url
from catalogue_builder.license_filter import (
    MAX_BOOK_FILE_BYTES,
    classify_ia_license_url,
    filter_gutendex_book,
    filter_internet_archive_item,
)
from catalogue_builder.validator import validate_catalogue_data, validate_catalogue_file
from catalogue_builder.writer_ingest import WriterIngestError, ingest_submission

SCHEMA_PATH = Path(__file__).resolve().parents[1] / "schema" / "catalogue.schema.json"


class StubHttpClient(PoliteHttpClient):
    """In-memory stub HTTP client so unit tests never touch live networks."""

    def __init__(self, responses: dict[str, str]):
        super().__init__(min_interval_sec=0.0)
        self.responses = responses

    def get_text(self, url: str, accept: str = "application/json") -> str:
        ensure_https_url(url)
        if url not in self.responses:
            raise HttpClientError(f"Unexpected test URL: {url}")
        return self.responses[url]


def make_valid_book(**overrides: object) -> dict[str, object]:
    base: dict[str, object] = {
        "id": "gutenberg-1342",
        "title": "Pride and Prejudice",
        "authors": ["Austen, Jane"],
        "language": "en",
        "category": "Novels",
        "description": "Classic English novel.",
        "coverUrl": "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg",
        "format": "epub",
        "fileUrl": "https://www.gutenberg.org/ebooks/1342.epub3.images",
        "fileSizeBytes": 0,
        "checksum": "unavailable",
        "source": "Project Gutenberg via Gutendex (https://www.gutenberg.org/ebooks/1342)",
        "license": "Public Domain (United States)",
        "attribution": "Austen, Jane; digitized by Project Gutenberg volunteers",
        "permissionStatus": "Verified US Public Domain (copyright=false in Gutendex metadata)",
        "addedAtIso": "2026-11-29T00:00:00Z",
        "downloadCount": 12000,
    }
    base.update(overrides)
    return base


class LicenseFilterTest(unittest.TestCase):
    def test_gutendex_accepts_pd_english_epub_and_drops_non_https_cover(self) -> None:
        raw = {
            "id": 1342,
            "title": "Pride and Prejudice",
            "authors": [{"name": "Austen, Jane"}],
            "languages": ["en"],
            "copyright": False,
            "subjects": ["England -- Fiction"],
            "bookshelves": ["Best Books Ever Listings"],
            "summaries": ["A classic novel of manners."],
            "formats": {
                "application/epub+zip": "https://www.gutenberg.org/ebooks/1342.epub3.images",
                "image/jpeg": "http://insecure.example/cover.jpg",
            },
            "download_count": 75000,
        }
        book, rejection = filter_gutendex_book(raw, "2026-11-29T00:00:00Z")
        self.assertIsNone(rejection)
        assert book is not None
        self.assertEqual(book["id"], "gutenberg-1342")
        self.assertEqual(book["category"], "Novels")
        self.assertEqual(book["checksum"], "unavailable")
        self.assertIsNone(book["coverUrl"])
        self.assertIn("Public Domain", book["license"])

    def test_gutendex_rejects_copyright_true_none_http_or_non_english(self) -> None:
        base = {
            "id": 999,
            "title": "Sample",
            "authors": [{"name": "Author"}],
            "languages": ["en"],
            "copyright": False,
            "formats": {"application/epub+zip": "https://www.gutenberg.org/ebooks/999.epub3.images"},
        }
        for bad_copyright in (True, None):
            payload = dict(base, copyright=bad_copyright)
            book, rej = filter_gutendex_book(payload, "2026-11-29T00:00:00Z")
            self.assertIsNone(book)
            assert rej is not None
            self.assertIn("copyright", rej.reason)

        non_en = dict(base, languages=["fr"])
        book, rej = filter_gutendex_book(non_en, "2026-11-29T00:00:00Z")
        self.assertIsNone(book)
        assert rej is not None

        http_only = dict(base, formats={"application/epub+zip": "http://www.gutenberg.org/ebooks/999.epub"})
        book, rej = filter_gutendex_book(http_only, "2026-11-29T00:00:00Z")
        self.assertIsNone(book)
        assert rej is not None

    def test_ia_license_classifier_is_strict(self) -> None:
        self.assertIsNotNone(classify_ia_license_url("http://creativecommons.org/publicdomain/mark/1.0/"))
        self.assertIsNotNone(classify_ia_license_url("https://creativecommons.org/publicdomain/zero/1.0/"))
        self.assertIsNotNone(classify_ia_license_url("https://creativecommons.org/licenses/by/4.0/"))
        self.assertIsNotNone(classify_ia_license_url("https://creativecommons.org/licenses/by-sa/4.0/"))
        self.assertIsNone(classify_ia_license_url("https://creativecommons.org/licenses/by-nc/4.0/"))
        self.assertIsNone(classify_ia_license_url("https://creativecommons.org/licenses/by-nd/4.0/"))
        self.assertIsNone(classify_ia_license_url(""))
        self.assertIsNone(classify_ia_license_url(None))

    def test_ia_item_accepts_verified_pdm_comic_and_skips_encrypted_formats(self) -> None:
        metadata = {
            "metadata": {
                "identifier": "golden_comic_01",
                "title": "Golden Age Comic #1",
                "creator": "Classic Artist",
                "collection": ["comics", "opensource"],
                "licenseurl": "https://creativecommons.org/publicdomain/mark/1.0/",
                "addeddate": "2025-05-01 12:34:56",
            },
            "files": [
                {"name": "golden_comic_01_lcp.epub", "format": "LCP Encrypted EPUB", "size": "12345"},
                {"name": "golden_comic_01.cbz", "format": "Comic Book ZIP", "size": "2048000"},
            ],
        }
        book, rej = filter_internet_archive_item(metadata, default_category="Comics")
        self.assertIsNone(rej)
        assert book is not None
        self.assertEqual(book["id"], "ia-golden_comic_01")
        self.assertEqual(book["format"], "cbz")
        self.assertEqual(book["fileUrl"], "https://archive.org/download/golden_comic_01/golden_comic_01.cbz")
        self.assertEqual(book["fileSizeBytes"], 2048000)

    def test_ia_item_rejects_inlibrary_restricted_or_missing_licenseurl(self) -> None:
        base_files = [{"name": "comic.cbz", "format": "Comic Book ZIP", "size": "1024"}]

        inlibrary = {
            "metadata": {
                "identifier": "lending_item",
                "title": "Borrow Only",
                "collection": ["inlibrary", "comics"],
                "licenseurl": "https://creativecommons.org/publicdomain/mark/1.0/",
            },
            "files": base_files,
        }
        book, rej = filter_internet_archive_item(inlibrary)
        self.assertIsNone(book)
        assert rej is not None
        self.assertIn("restricted", rej.reason)

        restricted_flag = {
            "metadata": {
                "identifier": "restricted_item",
                "title": "Restricted",
                "access-restricted-item": "true",
                "licenseurl": "https://creativecommons.org/publicdomain/mark/1.0/",
            },
            "files": base_files,
        }
        book, rej = filter_internet_archive_item(restricted_flag)
        self.assertIsNone(book)
        assert rej is not None

        no_license = {
            "metadata": {
                "identifier": "unverified_item",
                "title": "No License Url",
                "collection": ["opensource"],
            },
            "files": base_files,
        }
        book, rej = filter_internet_archive_item(no_license)
        self.assertIsNone(book)
        assert rej is not None

        oversize = {
            "metadata": {
                "identifier": "huge_comic",
                "title": "Huge Comic",
                "licenseurl": "https://creativecommons.org/publicdomain/mark/1.0/",
            },
            "files": [{"name": "huge.cbz", "format": "Comic Book ZIP", "size": str(MAX_BOOK_FILE_BYTES + 1)}],
        }
        book, rej = filter_internet_archive_item(oversize)
        self.assertIsNone(book)
        assert rej is not None


class ValidatorAndBuilderTest(unittest.TestCase):
    def test_validator_passes_valid_catalogue_and_rejects_violations(self) -> None:
        valid_payload = {
            "version": 1,
            "generatedAt": "2026-11-29T00:00:00Z",
            "books": [make_valid_book()],
        }
        self.assertEqual([], validate_catalogue_data(valid_payload, schema_path=SCHEMA_PATH, blocked_ids=set()))

        # Missing required legal field
        missing_license = {"version": 1, "generatedAt": "2026-11-29T00:00:00Z", "books": [make_valid_book(license="  ")]}
        self.assertTrue(validate_catalogue_data(missing_license))

        # HTTP fileUrl rejected
        http_url = {
            "version": 1,
            "generatedAt": "2026-11-29T00:00:00Z",
            "books": [make_valid_book(fileUrl="http://example.org/book.epub")],
        }
        self.assertTrue(validate_catalogue_data(http_url))

        # Bad checksum rejected
        bad_checksum = {
            "version": 1,
            "generatedAt": "2026-11-29T00:00:00Z",
            "books": [make_valid_book(checksum="not-hex")],
        }
        self.assertTrue(validate_catalogue_data(bad_checksum))

        # Duplicate id & blocklist rejected
        dup_payload = {
            "version": 1,
            "generatedAt": "2026-11-29T00:00:00Z",
            "books": [make_valid_book(), make_valid_book()],
        }
        self.assertTrue(validate_catalogue_data(dup_payload, blocked_ids={"gutenberg-1342"}))

    def test_blocklist_curated_urdu_and_end_to_end_stub_build(self) -> None:
        kept, rej = apply_blocklist([make_valid_book(), make_valid_book(id="ia-takedown")], {"ia-takedown"})
        self.assertEqual(1, len(kept))
        self.assertEqual(1, len(rej))

        curated_path = Path(__file__).resolve().parents[1] / "curated" / "urdu.json"
        self.assertEqual([], load_curated_urdu(curated_path))

        gutendex_url = "https://gutendex.com/books/"
        ia_search_prefix = "https://archive.org/advancedsearch.php?"
        stub_responses = {
            gutendex_url: json.dumps(
                {
                    "next": None,
                    "results": [
                        {
                            "id": 11,
                            "title": "Alice's Adventures in Wonderland",
                            "authors": [{"name": "Carroll, Lewis"}],
                            "languages": ["en"],
                            "copyright": False,
                            "subjects": ["Fantasy fiction"],
                            "bookshelves": [],
                            "formats": {"application/epub+zip": "https://www.gutenberg.org/ebooks/11.epub3.images"},
                            "download_count": 50000,
                        },
                        {
                            "id": 12,
                            "title": "Blocked Book",
                            "authors": [{"name": "Blocked Author"}],
                            "languages": ["en"],
                            "copyright": False,
                            "formats": {"application/epub+zip": "https://www.gutenberg.org/ebooks/12.epub3.images"},
                        },
                    ],
                }
            ),
        }

        class CombinedStubClient(StubHttpClient):
            def get_text(self, url: str, accept: str = "application/json") -> str:
                if url.startswith(ia_search_prefix):
                    return json.dumps({"response": {"docs": [{"identifier": "comic_ok"}]}})
                if url == "https://archive.org/metadata/comic_ok":
                    return json.dumps(
                        {
                            "metadata": {
                                "identifier": "comic_ok",
                                "title": "PD Comic Sample",
                                "creator": "Comic Creator",
                                "collection": ["comics"],
                                "licenseurl": "https://creativecommons.org/publicdomain/mark/1.0/",
                            },
                            "files": [{"name": "comic_ok.cbz", "format": "Comic Book ZIP", "size": "4096"}],
                        }
                    )
                return super().get_text(url, accept=accept)

        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            blocklist = tmp / "blocklist.json"
            blocklist.write_text(json.dumps({"blockedIds": ["gutenberg-12"]}), encoding="utf-8")
            out_json = tmp / "catalogue.json"
            report_json = tmp / "build_report.json"

            report = build_catalogue(
                output_path=out_json,
                client=CombinedStubClient(stub_responses),
                gutendex_target=5,
                ia_comics_target=5,
                curated_urdu_path=curated_path,
                blocklist_path=blocklist,
                schema_path=SCHEMA_PATH,
                write_gzip=True,
                report_path=report_json,
            )

            self.assertEqual(2, report["counts"]["total"])
            self.assertEqual(1, report["rejectedCount"])
            self.assertTrue((tmp / "catalogue.json.gz").exists())
            decompressed = json.loads(gzip.decompress((tmp / "catalogue.json.gz").read_bytes()).decode("utf-8"))
            self.assertEqual(2, len(decompressed["books"]))

            ok, errors, summary = validate_catalogue_file(out_json, schema_path=SCHEMA_PATH, blocklist_path=blocklist)
            self.assertTrue(ok, msg=f"Validation errors: {errors}")
            self.assertEqual(2, summary["totalBooks"])

    def test_http_client_rejects_non_https(self) -> None:
        with self.assertRaises(HttpClientError):
            ensure_https_url("http://gutendex.com/books/")
        with self.assertRaises(HttpClientError):
            ensure_https_url("file:///etc/passwd")


class WriterIngestTest(unittest.TestCase):
    def test_inline_urdu_submission_generates_rtl_epub_and_flows_into_build(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            curated_dir = tmp / "curated"
            epub_out = tmp / "generated" / "subah.epub"
            submission = {
                "title": "Subah Ki Roshni",
                "authorName": "Amina Noor",
                "language": "ur",
                "category": "Poetry",
                "description": "Original Urdu nazm.",
                "licenseChoice": "CC BY 4.0",
                "agreementAccepted": True,
                "inlineText": "صبح کی روشنی\n\n<script>alert(1)</script> نیا دن۔",
                "fileUrl": "https://ahmed-arif-cs.github.io/BookVerse/writers/subah.epub",
            }
            entry = ingest_submission(
                submission=submission,
                curated_dir=curated_dir,
                generated_epub_path=epub_out,
                schema_path=SCHEMA_PATH,
                added_at_iso="2026-11-30T00:00:00Z",
            )
            self.assertEqual("ur", entry["language"])
            self.assertEqual("epub", entry["format"])
            self.assertTrue(entry["id"].startswith("writer-subah-ki-roshni-"))
            self.assertEqual(64, len(entry["checksum"]))
            self.assertIn("Creative Commons Attribution 4.0", entry["license"])
            self.assertIn("Verified writer submission", entry["permissionStatus"])
            self.assertTrue((curated_dir / "urdu.json").exists())

            with zipfile.ZipFile(epub_out, "r") as zf:
                names = zf.namelist()
                self.assertEqual("mimetype", names[0])
                chapter = zf.read("OEBPS/chapter1.xhtml").decode("utf-8")
                self.assertIn('dir="rtl"', chapter)
                self.assertNotIn("<script>", chapter)
                self.assertIn("&lt;script&gt;", chapter)

            # Verify curated entry flows cleanly into build_catalogue -> catalogue.json
            out_json = tmp / "catalogue.json"
            report = build_catalogue(
                output_path=out_json,
                client=StubHttpClient({}),
                gutendex_target=0,
                ia_comics_target=0,
                curated_dir=curated_dir,
                blocklist_path=tmp / "missing_blocklist.json",
                schema_path=SCHEMA_PATH,
            )
            self.assertEqual(1, report["counts"]["total"])
            self.assertEqual(1, report["counts"]["byLanguage"]["ur"])
            self.assertEqual(1, len(load_curated_books(curated_dir)))

    def test_pdf_ingest_and_rejects_bad_archives_http_and_missing_agreement(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            curated_dir = tmp / "curated"
            pdf_file = tmp / "story.pdf"
            pdf_file.write_bytes(b"%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n")

            en_submission = {
                "title": "Short Lantern Story",
                "authorName": "Tariq Ali",
                "language": "en",
                "category": "Stories",
                "description": "Original PDF story.",
                "licenseChoice": "CC0 1.0",
                "agreementAccepted": True,
                "fileUrl": "https://example.org/writers/story.pdf",
            }
            entry = ingest_submission(
                submission=en_submission,
                curated_dir=curated_dir,
                input_file=pdf_file,
                schema_path=SCHEMA_PATH,
            )
            self.assertEqual("pdf", entry["format"])
            self.assertTrue((curated_dir / "english.json").exists())

            # Missing agreement rejected
            with self.assertRaises(WriterIngestError):
                ingest_submission(
                    submission=dict(en_submission, agreementAccepted=False),
                    curated_dir=curated_dir,
                    input_file=pdf_file,
                    schema_path=SCHEMA_PATH,
                )

            # Non-HTTPS rejected
            with self.assertRaises(WriterIngestError):
                ingest_submission(
                    submission=dict(en_submission, fileUrl="http://example.org/story.pdf"),
                    curated_dir=curated_dir,
                    input_file=pdf_file,
                    schema_path=SCHEMA_PATH,
                )

            # Path traversal EPUB rejected
            evil_epub = tmp / "evil.epub"
            with zipfile.ZipFile(evil_epub, "w") as zf:
                mi = zipfile.ZipInfo("mimetype")
                mi.compress_type = zipfile.ZIP_STORED
                zf.writestr(mi, b"application/epub+zip")
                zf.writestr("../escape.txt", b"bad")
            with self.assertRaises(WriterIngestError):
                ingest_submission(
                    submission=dict(en_submission, format="epub"),
                    curated_dir=curated_dir,
                    input_file=evil_epub,
                    schema_path=SCHEMA_PATH,
                )


if __name__ == "__main__":
    unittest.main()
