"""Polite HTTPS-only HTTP client for BookVerse catalogue builder."""

from __future__ import annotations

import gzip
import hashlib
import http.client
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Callable

DEFAULT_USER_AGENT = "BookVerse-CatalogueBuilder/1.0 (+https://github.com/ahmed-arif-cs/BookVerse)"
MAX_BOOK_FILE_BYTES = 100 * 1024 * 1024


class HttpClientError(RuntimeError):
    """Raised when a remote fetch fails after retries or violates HTTPS rules."""


def ensure_https_url(url: str) -> str:
    parsed = urllib.parse.urlparse(url.strip())
    if parsed.scheme.lower() != "https" or not parsed.netloc:
        raise HttpClientError(f"Only HTTPS URLs are allowed: {url!r}")
    return url.strip()


@dataclass
class PoliteHttpClient:
    user_agent: str = DEFAULT_USER_AGENT
    min_interval_sec: float = 0.5
    timeout_sec: float = 45.0
    max_retries: int = 4
    sleep_fn: Callable[[float], None] = time.sleep
    clock_fn: Callable[[], float] = time.monotonic

    def __post_init__(self) -> None:
        self._last_request_ts: float = 0.0

    def _throttle(self) -> None:
        if self.min_interval_sec <= 0:
            return
        now = self.clock_fn()
        elapsed = now - self._last_request_ts
        if self._last_request_ts > 0 and elapsed < self.min_interval_sec:
            self.sleep_fn(self.min_interval_sec - elapsed)
        self._last_request_ts = self.clock_fn()

    def get_bytes(self, url: str, accept: str = "application/json") -> bytes:
        target = ensure_https_url(url)
        last_err: Exception | None = None

        for attempt in range(1, self.max_retries + 1):
            self._throttle()
            req = urllib.request.Request(
                target,
                headers={
                    "User-Agent": self.user_agent,
                    "Accept": accept,
                    "Accept-Encoding": "gzip",
                },
                method="GET",
            )
            try:
                with urllib.request.urlopen(req, timeout=self.timeout_sec) as resp:
                    final_url = resp.geturl()
                    ensure_https_url(final_url)
                    raw = resp.read()
                    encoding = (resp.headers.get("Content-Encoding") or "").lower()
                    if "gzip" in encoding:
                        raw = gzip.decompress(raw)
                    return raw
            except urllib.error.HTTPError as err:
                last_err = err
                if err.code == 429 or 500 <= err.code < 600:
                    retry_after = err.headers.get("Retry-After") if err.headers else None
                    delay = self._retry_delay(attempt, retry_after)
                    if attempt < self.max_retries:
                        self.sleep_fn(delay)
                        continue
                raise HttpClientError(f"HTTP {err.code} fetching {target}") from err
            except (urllib.error.URLError, http.client.HTTPException, TimeoutError, OSError) as err:
                last_err = err
                if attempt < self.max_retries:
                    self.sleep_fn(self._retry_delay(attempt, None))
                    continue
                raise HttpClientError(f"Network error fetching {target}: {err}") from err

        raise HttpClientError(f"Failed fetching {target}: {last_err}")

    def get_text(self, url: str, accept: str = "application/json") -> str:
        return self.get_bytes(url, accept=accept).decode("utf-8")

    def compute_sha256_and_size(self, url: str, max_bytes: int = MAX_BOOK_FILE_BYTES) -> tuple[str, int]:
        target = ensure_https_url(url)
        last_err: Exception | None = None

        for attempt in range(1, self.max_retries + 1):
            self._throttle()
            req = urllib.request.Request(
                target,
                headers={"User-Agent": self.user_agent},
                method="GET",
            )
            try:
                with urllib.request.urlopen(req, timeout=self.timeout_sec) as resp:
                    ensure_https_url(resp.geturl())
                    digest = hashlib.sha256()
                    total = 0
                    while True:
                        chunk = resp.read(65536)
                        if not chunk:
                            break
                        total += len(chunk)
                        if total > max_bytes:
                            raise HttpClientError(f"File exceeds max limit ({max_bytes} bytes): {target}")
                        digest.update(chunk)
                    return digest.hexdigest(), total
            except urllib.error.HTTPError as err:
                last_err = err
                if err.code in (429, 500, 502, 503, 504) and attempt < self.max_retries:
                    retry_after = err.headers.get("Retry-After") if err.headers else None
                    self.sleep_fn(self._retry_delay(attempt, retry_after))
                    continue
                raise HttpClientError(f"HTTP {err.code} hashing {target}") from err
            except (urllib.error.URLError, http.client.HTTPException, TimeoutError, OSError) as err:
                last_err = err
                if attempt < self.max_retries:
                    self.sleep_fn(self._retry_delay(attempt, None))
                    continue
                raise HttpClientError(f"Network error hashing {target}: {err}") from err

        raise HttpClientError(f"Failed hashing {target}: {last_err}")

    @staticmethod
    def _retry_delay(attempt: int, retry_after: str | None) -> float:
        if retry_after:
            try:
                parsed = float(retry_after.strip())
                if parsed > 0:
                    return min(parsed, 60.0)
            except ValueError:
                pass
        return float(min(2 ** attempt, 30))
