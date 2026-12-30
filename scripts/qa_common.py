#!/usr/bin/env python3
"""Shared helpers for the QA data commands (`qa-setup.py` and `qa-cleanup.py`).

The commands act on TEST as the QA personas through the product's own endpoints and sign in through
`scripts/qa-sign-in.py` (run as a subprocess, so the secret handling stays in one place). Only
`QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` are read from the environment; no token, secret or e-mail ever
reaches an output or an error message. Python 3 standard library only.
"""

from __future__ import annotations

import base64
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

TIMEOUT_SECONDS = 15
POLL_INTERVAL_SECONDS = 0.5
POLL_TIMEOUT_SECONDS = 60
PAGE_LIMIT = 100
MAX_PAGES = 100
SIGN_IN_TIMEOUT_SECONDS = 90

LABEL_PATTERN = re.compile(r"^Vérification QA #(\d+) \(fictif\)$")
RESERVED_CITIES = {9520001: "busy-agent", 9520002: "new-agent"}
CANCELLATION_CODE = "OTHER"
CANCELLATION_REASON = "Nettoyage d'une vérification QA"

SCRIPT_DIR = Path(__file__).resolve().parent
SIGN_IN_SCRIPT = SCRIPT_DIR / "qa-sign-in.py"


class QaError(Exception):
    """A refusal or missing prerequisite that is not an API answer."""


class ApiError(Exception):
    """A non-2xx answer, carrying the HTTP status and its `ErrorResponse.error.code` when present."""

    def __init__(self, status: int, code: str | None = None, detail: str = ""):
        self.status = status
        self.code = code
        if status:
            text = f"HTTP {status}"
            if code:
                text += f" {code}"
            elif detail:
                text += f" {detail}"
        else:
            text = detail or "request failed"
        super().__init__(text)


def label(story: int) -> str:
    return f"Vérification QA #{story} (fictif)"


def label_story(comments: str | None) -> int | None:
    if not isinstance(comments, str):
        return None
    match = LABEL_PATTERN.match(comments)
    return int(match.group(1)) if match else None


def required_env(name: str) -> str:
    value = os.environ.get(name, "")
    if not value:
        raise QaError(f"{name} is not set")
    return value


def api(
    base_url: str,
    method: str,
    path: str,
    token: str | None = None,
    body: dict | None = None,
    timeout: int = TIMEOUT_SECONDS,
) -> dict | list | None:
    headers = {"Accept": "application/json"}
    data = None
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(base_url.rstrip("/") + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            raw = response.read()
    except urllib.error.HTTPError as error:
        code = None
        try:
            payload = json.loads(error.read().decode("utf-8"))
            code = payload.get("error", {}).get("code")
        except Exception:
            code = None
        raise ApiError(error.code, code) from None
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        raise ApiError(0, detail=f"request failed: {error}") from None
    if not raw:
        return None
    return json.loads(raw.decode("utf-8"))


def download(url: str, timeout: int = TIMEOUT_SECONDS) -> bytes:
    request = urllib.request.Request(url, method="GET")
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            return response.read()
    except urllib.error.HTTPError as error:
        raise ApiError(error.code, detail="download failed") from None
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        raise ApiError(0, detail=f"download failed: {error}") from None


def resolve_tenant(server_url: str, partner_central_url: str) -> dict:
    answer = api(server_url, "GET", "/v1/tenants?active=true") or {}
    target = partner_central_url.rstrip("/")
    matches = [
        tenant
        for tenant in answer.get("tenants", [])
        if tenant.get("active", True) and (tenant.get("partnerCentralUrl") or "").rstrip("/") == target
    ]
    if len(matches) != 1:
        raise QaError(f"expected one active tenant for {target}, found {len(matches)}")
    tenant = matches[0]
    if not tenant.get("eSignaturePortalUrl"):
        raise QaError(f"tenant {tenant.get('id')} has no eSignaturePortalUrl")
    return tenant


def sign_in(persona: str, server_url: str, portal_url: str) -> str:
    with tempfile.TemporaryDirectory(prefix="qa-sign-in-") as directory:
        state_file = Path(directory) / "state.json"
        try:
            result = subprocess.run(
                [sys.executable, str(SIGN_IN_SCRIPT), persona, server_url, portal_url, str(state_file)],
                capture_output=True,
                text=True,
                timeout=SIGN_IN_TIMEOUT_SECONDS,
            )
        except subprocess.TimeoutExpired:
            raise QaError(f"sign-in as {persona} timed out") from None
        if result.returncode != 0:
            lines = (result.stderr or result.stdout).strip().splitlines()
            detail = lines[-1] if lines else f"exit code {result.returncode}"
            raise QaError(f"sign-in as {persona} failed: {detail}")
        try:
            state = json.loads(state_file.read_text(encoding="utf-8"))
        except (OSError, ValueError) as error:
            raise QaError(f"sign-in as {persona} wrote no readable state: {error}") from None
        cookies = state.get("cookies") or []
        if not cookies or not cookies[0].get("value"):
            raise QaError(f"sign-in as {persona} wrote no cookie")
        return cookies[0]["value"]


def claims(token: str) -> dict:
    parts = token.split(".")
    if len(parts) != 3:
        raise QaError("the access token is not a JWT")
    payload = parts[1] + "=" * (-len(parts[1]) % 4)
    try:
        return json.loads(base64.urlsafe_b64decode(payload.encode("ascii")).decode("utf-8"))
    except (ValueError, UnicodeDecodeError):
        raise QaError("the access token's claims cannot be read") from None


def busy_agent(server_url: str, token: str) -> dict:
    answer = api(server_url, "GET", "/v1/agents/me", token=token) or {}
    agent = answer.get("agent")
    if not agent or agent.get("id") is None:
        raise QaError("the caller has no agent account in this tenant")
    return agent


def list_assignments(server_url: str, token: str, agent_id: int) -> list[dict]:
    assignments: list[dict] = []
    for page in range(MAX_PAGES):
        query = urllib.parse.urlencode(
            {"agent-id": agent_id, "limit": PAGE_LIMIT, "offset": page * PAGE_LIMIT}
        )
        answer = api(server_url, "GET", f"/v1/assignments?{query}", token=token) or {}
        items = answer.get("assignments", [])
        assignments.extend(items)
        if len(items) < PAGE_LIMIT:
            return assignments
    raise QaError(f"too many assignments for agent {agent_id}")


def get_mandate_or_none(server_url: str, token: str, mandate_id: int) -> dict | None:
    try:
        answer = api(server_url, "GET", f"/v1/mandates/{mandate_id}", token=token) or {}
    except ApiError as error:
        if error.status == 403:
            return None
        raise
    return answer.get("mandate")


def end_mandate(
    server_url: str,
    token: str,
    busy_agent_id: int,
    mandate: dict,
    assignments: list[dict],
) -> str | None:
    mandate_id = int(mandate["id"])
    if mandate.get("status") in ("CLOSED", "CANCELLED"):
        return None
    if mandate.get("agentId") != busy_agent_id:
        pending = next(
            (
                item
                for item in assignments
                if int(item.get("mandateId", -1)) == mandate_id and item.get("status") == "PENDING"
            ),
            None,
        )
        if pending is None:
            raise QaError(f"mandate {mandate_id} is not busy-agent's and has no pending assignment to accept")
        api(server_url, "POST", f"/v1/assignments/{pending['id']}/accept", token=token)
    api(
        server_url,
        "POST",
        f"/v1/mandates/{mandate_id}/cancel",
        token=token,
        body={"cancellationCode": CANCELLATION_CODE, "cancellationReason": CANCELLATION_REASON},
    )
    confirmed = (api(server_url, "GET", f"/v1/mandates/{mandate_id}", token=token) or {}).get("mandate") or {}
    if confirmed.get("status") != "CANCELLED":
        raise QaError(f"mandate {mandate_id} is {confirmed.get('status')} after its cancellation")
    return str(mandate_id)


def end_open_qa_mandates(
    server_url: str,
    token: str,
    busy_agent_id: int,
    story_id: int | None,
) -> list[int]:
    assignments = list_assignments(server_url, token, busy_agent_id)
    mandate_ids = sorted({int(item["mandateId"]) for item in assignments if "mandateId" in item})
    ended: list[int] = []
    for mandate_id in mandate_ids:
        mandate = get_mandate_or_none(server_url, token, mandate_id)
        if mandate is None:
            continue
        story = label_story(mandate.get("comments"))
        if story is None or (story_id is not None and story != story_id):
            continue
        result = end_mandate(server_url, token, busy_agent_id, mandate, assignments)
        if result is not None:
            ended.append(int(result))
    return sorted(ended)


def check_reserved_cities(server_url: str, token: str, email_domain: str) -> None:
    for city_id, persona in RESERVED_CITIES.items():
        query = urllib.parse.urlencode({"city-id": city_id, "kyc-status": "VERIFIED", "limit": PAGE_LIMIT})
        answer = api(server_url, "GET", f"/v1/agents?{query}", token=token) or {}
        agents = answer.get("agents", [])
        expected_email = f"{persona}@{email_domain}".lower()
        found = ", ".join(str(agent.get("id")) for agent in agents) or "none"
        only_persona = len(agents) == 1 and (
            (agents[0].get("party", {}).get("email") or "").lower() == expected_email
        )
        if not only_persona:
            raise QaError(
                f"reserved city {city_id} must hold only the verified QA persona {persona}; found agent(s): {found}"
            )
