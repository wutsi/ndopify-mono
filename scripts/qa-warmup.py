#!/usr/bin/env python3
"""Warm the TEST apps up before a story's check, so a sleeping Heroku dyno has answered HTTP 200.

Usage: qa-warmup.py <url> [<url> ...]

The four TEST apps run on Heroku Eco dynos that sleep after 30 minutes without HTTP traffic; the first request
after the sleep unidles the dyno and Heroku answers HTTP 503 while it boots (15-17 s). This command polls
`GET <url>/actuator/health` of every URL until each answers HTTP 200, tolerating the 503 of a booting app. It
exits 0 once every app answered HTTP 200, and non-zero naming each app still down and its last status or error
when one does not answer within the timeout. Python 3 standard library only.
"""

from __future__ import annotations

import random
import sys
import time
import urllib.error
import urllib.request

REQUEST_TIMEOUT_SECONDS = 10
TIMEOUT_SECONDS = 300
BACKOFF_INITIAL_SECONDS = 1
BACKOFF_MAX_SECONDS = 8
MAX_ATTEMPTS = 30


def health(url: str) -> tuple[int, str]:
    """GETs `<url>/actuator/health`; returns `(200, "")` or the status or error detail."""
    request = urllib.request.Request(url.rstrip("/") + "/actuator/health", method="GET")
    try:
        with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
            response.read()
            return response.status, ""
    except urllib.error.HTTPError as error:
        return error.code, ""
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        return 0, f"request failed: {error}"


def still_down(pending: dict[str, tuple[int, str]]) -> str:
    return ", ".join(f"{url} (last: {last})" for url, (_, last) in pending.items())


def warm_up(urls: list[str]) -> None:
    """Polls every URL's health endpoint until each answers HTTP 200, within `TIMEOUT_SECONDS`."""
    deadline = time.monotonic() + TIMEOUT_SECONDS
    pending = {url.rstrip("/"): (0, "") for url in urls}
    attempt = 0
    while pending:
        attempt += 1
        for url in list(pending):
            status, detail = health(url)
            if status == 200:
                print(f"warmed up {url}: GET {url}/actuator/health answered HTTP 200")
                del pending[url]
            else:
                count, _ = pending[url]
                pending[url] = (count + 1, f"HTTP {status}" if status else detail)
        if not pending:
            return
        exceeded = {url: state for url, state in pending.items() if state[0] >= MAX_ATTEMPTS}
        if exceeded:
            raise TimeoutError(f"no HTTP 200 after {MAX_ATTEMPTS} attempts: {still_down(exceeded)}")
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError(f"no HTTP 200 within {TIMEOUT_SECONDS} s: {still_down(pending)}")
        delay = min(BACKOFF_MAX_SECONDS, BACKOFF_INITIAL_SECONDS * 2 ** (attempt - 1)) + random.uniform(0, 1)
        time.sleep(min(delay, remaining))


def main(argv: list[str]) -> int:
    urls = [url.strip() for url in argv[1:] if url.strip()]
    if not urls:
        print("usage: qa-warmup.py <url> [<url> ...]", file=sys.stderr)
        return 1
    try:
        warm_up(urls)
    except TimeoutError as error:
        print(f"qa-warmup: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
