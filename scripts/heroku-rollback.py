#!/usr/bin/env python3
"""Roll back one component's Heroku TEST app when its latest release came from a red deployment run.

Usage: heroku-rollback.py <component> [--dry-run]

This is a `components[].rollback` command. It reads the component's Heroku app latest release, finds the GitHub
Actions deployment run for that release's commit, and creates a Heroku rollback release to the previous eligible
release when that run is red. A red run that never created a release, a failed release (the previous release is still
active), a green run, and an existing rollback release are left alone, so the command is safe to run again. Requires
HEROKU_API_KEY in the environment and an authenticated gh CLI; it never prints the key. Python 3 standard library
only.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

HEROKU_API = "https://api.heroku.com"
HEROKU_ACCEPT = "application/vnd.heroku+json; version=3"
HEROKU_SDK_ACCEPT = "application/vnd.heroku+json; version=3.sdk"
DEPLOY_DESCRIPTION = re.compile(r"^Deploy ([0-9a-fA-F]{7,40})$")
POLL_INTERVAL_SECONDS = 2
RELEASE_TIMEOUT_SECONDS = 180
REPO_ROOT = Path(__file__).resolve().parent.parent

TARGETS = {
    "server": ("ndopify-server-test", ".github/workflows/ndopify-server-main.yml"),
    "partner-central": ("ndopify-partner-central-test", ".github/workflows/ndopify-partner-central-main.yml"),
    "esignature": ("ndopify-esignature-test", ".github/workflows/ndopify-esignature-main.yml"),
    "web": ("ndopify-web-test", ".github/workflows/ndopify-web-main.yml"),
}


class RollbackError(Exception):
    """A missing prerequisite or a failed GitHub or Heroku call."""


def required_api_key() -> str:
    key = os.environ.get("HEROKU_API_KEY", "")
    if not key:
        raise RollbackError("HEROKU_API_KEY is not set")
    return key


def heroku_request(path: str, key: str, method: str = "GET", body: dict | None = None,
                   accept: str = HEROKU_ACCEPT, headers: dict[str, str] | None = None) -> dict | list:
    request_headers = {"Accept": accept, "Authorization": f"Bearer {key}"}
    if headers:
        request_headers.update(headers)
    data = None if body is None else json.dumps(body).encode("utf-8")
    if data is not None:
        request_headers["Content-Type"] = "application/json"
    request = urllib.request.Request(HEROKU_API + path, data=data, method=method, headers=request_headers)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            raw = response.read()
    except urllib.error.HTTPError as error:
        try:
            payload = json.loads(error.read().decode("utf-8"))
            detail = payload.get("message") or payload.get("id") or ""
        except Exception:
            detail = ""
        raise RollbackError(f"Heroku API HTTP {error.code}" + (f": {detail}" if detail else "")) from None
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        raise RollbackError(f"Heroku API request failed: {error}") from None
    if not raw:
        return {}
    return json.loads(raw.decode("utf-8"))


def gh_api(path: str) -> dict | list:
    result = subprocess.run(
        ["gh", "api", path],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=60,
    )
    if result.returncode:
        detail = result.stderr.strip() or f"exit {result.returncode}"
        raise RollbackError(f"gh api {path} failed: {detail}")
    try:
        return json.loads(result.stdout)
    except ValueError as error:
        raise RollbackError(f"gh api {path} returned invalid JSON: {error}") from None


def releases(app: str, key: str) -> list[dict]:
    answer = heroku_request(
        f"/apps/{app}/releases",
        key,
        headers={"Range": "version ..; order=desc, max=10"},
    )
    if not isinstance(answer, list) or not answer:
        raise RollbackError(f"no releases found for {app}")
    return answer


def resolve_commit(short_sha: str) -> str:
    answer = gh_api(f"repos/{{owner}}/{{repo}}/commits/{short_sha}")
    sha = answer.get("sha") if isinstance(answer, dict) else None
    if not isinstance(sha, str) or not sha:
        raise RollbackError(f"no commit found for {short_sha}")
    return sha


def deployment_run(workflow: str, sha: str) -> dict | None:
    answer = gh_api(f"repos/{{owner}}/{{repo}}/actions/runs?head_sha={sha}&per_page=100")
    runs = answer.get("workflow_runs", []) if isinstance(answer, dict) else []
    matching = [run for run in runs if run.get("path") == workflow]
    return max(matching, key=lambda run: run.get("id", 0)) if matching else None


def rollback_target(current: dict, history: list[dict]) -> dict | None:
    current_version = current.get("version", 0)
    candidates = [
        release
        for release in history
        if release.get("version", 0) < current_version and release.get("eligible_for_rollback")
    ]
    return max(candidates, key=lambda release: release.get("version", 0)) if candidates else None


def wait_for_release(app: str, version: int, key: str) -> dict:
    deadline = time.monotonic() + RELEASE_TIMEOUT_SECONDS
    while True:
        release = heroku_request(f"/apps/{app}/releases/{version}", key)
        if isinstance(release, dict) and release.get("status") in ("succeeded", "failed"):
            return release
        if time.monotonic() >= deadline:
            raise RollbackError(f"rollback release v{version} of {app} did not finish in time")
        time.sleep(POLL_INTERVAL_SECONDS)


def rollback_app(app: str, current: dict, history: list[dict], key: str) -> dict:
    target = rollback_target(current, history)
    if target is None:
        raise RollbackError(f"no eligible release before v{current.get('version')} of {app}")
    created = heroku_request(
        f"/apps/{app}/releases",
        key,
        method="POST",
        body={"release": target["id"]},
        accept=HEROKU_SDK_ACCEPT,
    )
    version = created.get("version") if isinstance(created, dict) else None
    if not isinstance(version, int):
        raise RollbackError(f"Heroku did not return the rollback release version for {app}")
    if created.get("status") in ("succeeded", "failed"):
        return created
    return wait_for_release(app, version, key)


def plan_app(app: str, workflow: str, key: str) -> tuple[dict | None, dict | None, list[dict], str]:
    history = releases(app, key)
    current = history[0]
    version = current.get("version")
    match = DEPLOY_DESCRIPTION.match(str(current.get("description") or ""))
    if match is None:
        return None, None, history, f"latest release v{version} is not a deployment ({current.get('description') or 'no description'})"
    if current.get("status") != "succeeded":
        return None, None, history, f"latest release v{version} is {current.get('status')}; the previous release remains active"
    short_sha = match.group(1)
    sha = resolve_commit(short_sha)
    run = deployment_run(workflow, sha)
    if run is None:
        return None, None, history, f"no {workflow} deployment run found for {short_sha}"
    url = run.get("html_url") or f"run {run.get('id')}"
    if run.get("status") != "completed":
        return None, None, history, f"deployment run {url} is {run.get('status')}, not red"
    if run.get("conclusion") == "success":
        return None, None, history, f"deployment run {url} is green"
    return current, run, history, f"deployment run {url} is {run.get('conclusion')}"


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("component", choices=sorted(TARGETS), help="the profile component to roll back")
    parser.add_argument("--dry-run", action="store_true", help="print what would be rolled back without creating a release")
    args = parser.parse_args(argv[1:])

    try:
        key = required_api_key()
    except RollbackError as error:
        print(f"heroku-rollback: {error}", file=sys.stderr)
        return 1

    app, workflow = TARGETS[args.component]
    try:
        current, run, history, reason = plan_app(app, workflow, key)
        if current is None or run is None:
            print(f"{app}: nothing to roll back — {reason}")
            return 0
        target = rollback_target(current, history)
        if target is None:
            raise RollbackError(f"no eligible release before v{current.get('version')}")
        if args.dry_run:
            print(f"{app}: would roll back v{current.get('version')} to v{target.get('version')} — {reason}")
            return 0
        result = rollback_app(app, current, history, key)
        if result.get("status") != "succeeded":
            raise RollbackError(f"rollback release v{result.get('version')} is {result.get('status')}")
        print(f"{app}: rolled back v{current.get('version')} to v{target.get('version')} (release v{result.get('version')}) — {reason}")
        return 0
    except RollbackError as error:
        print(f"{app}: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
