#!/usr/bin/env python3
"""Shared helpers for the QA data commands (`qa-setup.py` and `qa-cleanup.py`).

The commands act on TEST as the QA personas through the product's own endpoints and sign in through
`scripts/qa-sign-in.py` (run as a subprocess, so the secret handling stays in one place). Only
`QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` are read from the environment, plus `MAILPIT_SERVER_URL`, `MAILPIT_USER`
and `MAILPIT_PASSWORD` for the Offer link a story's set-up reads from the TEST Mailpit inbox; no token, secret,
Mailpit credential or e-mail address ever reaches an output or an error message. Python 3 standard library only.
"""

from __future__ import annotations

import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

TIMEOUT_SECONDS = 15
POLL_INTERVAL_SECONDS = 0.5
POLL_TIMEOUT_SECONDS = 60
LISTING_POLL_TIMEOUT_SECONDS = 600
PAGE_LIMIT = 100
MAX_PAGES = 100
SIGN_IN_TIMEOUT_SECONDS = 90
SIGNATURE_IP_ADDRESS = "127.0.0.1"
SIGNATURE_USER_AGENT = "qa-setup"
RETRY_ATTEMPTS = 3

LABEL_PATTERN = re.compile(r"^Vérification QA #(\d+) \(fictif\)$")
QA_AGENT_KEYS = ("busy-agent", "second-agent")
PERSONA_KEYS = ("busy-agent", "new-agent", "rejected-agent", "second-agent", "contract-party", "buyer")
RESERVED_CITIES = {9520001: ("busy-agent", "second-agent"), 9520002: ("new-agent",)}
CANCELLATION_CODE = "OTHER"
CANCELLATION_REASON = "Nettoyage d'une vérification QA"
FALL_THROUGH_REASON = "OTHER"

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


def is_error(error: ApiError, code: str) -> bool:
    """Matches an `ErrorResponse.error.code` (`urn:wutsi:ndopify:error:<domain>:<name>`) by its trailing code."""
    return isinstance(error.code, str) and error.code.endswith(":" + code)


def retry_on_version_conflict(call):
    """Runs `call()`, retrying a transient `409 offer:version-conflict` up to RETRY_ATTEMPTS times.

    The asynchronous offer e-mail and final-PDF listeners update the Offer's version right after a send, a
    signature or an approval, so an immediate read-then-lock on the script's side can lose that race once.
    """
    for attempt in range(RETRY_ATTEMPTS):
        try:
            return call()
        except ApiError as error:
            if (
                error.status == 409
                and is_error(error, "offer:version-conflict")
                and attempt + 1 < RETRY_ATTEMPTS
            ):
                time.sleep(POLL_INTERVAL_SECONDS)
                continue
            raise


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


def upload(
    base_url: str,
    path: str,
    token: str,
    field: str,
    filename: str,
    content_type: str,
    data: bytes,
    timeout: int = TIMEOUT_SECONDS,
) -> dict | list | None:
    """Posts one multipart/form-data file; non-2xx answers raise `ApiError` as `api()` does."""
    boundary = "----qa-setup-" + hashlib.sha256(os.urandom(16)).hexdigest()[:24]
    body = (
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="{field}"; filename="{filename}"\r\n'
        f"Content-Type: {content_type}\r\n\r\n"
    ).encode("utf-8") + data + f"\r\n--{boundary}--\r\n".encode("utf-8")
    headers = {
        "Accept": "application/json",
        "Content-Type": f"multipart/form-data; boundary={boundary}",
        "Authorization": f"Bearer {token}",
    }
    request = urllib.request.Request(base_url.rstrip("/") + path, data=body, method="POST", headers=headers)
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


def wait_until(step: str, fetch, ready, timeout: float, interval: float = POLL_INTERVAL_SECONDS):
    """Polls `fetch()` until `ready(value)` returns a result (not `None` and not `False`), bounded by `timeout`."""
    deadline = time.monotonic() + timeout
    while True:
        result = ready(fetch())
        if result is not None and result is not False:
            return result
        if time.monotonic() >= deadline:
            raise QaError(f"{step} within {timeout} s")
        time.sleep(interval)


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


def current_agent(server_url: str, token: str) -> dict:
    answer = api(server_url, "GET", "/v1/agents/me", token=token) or {}
    agent = answer.get("agent")
    if not agent or agent.get("id") is None:
        raise QaError("the caller has no agent account in this tenant")
    return agent


def sign_in_agents(server_url: str, partner_central_url: str) -> dict[str, tuple[str, int]]:
    """Signs in each QA Agent through `qa-sign-in.py`; maps its persona key to `(token, agent id)`."""
    agents: dict[str, tuple[str, int]] = {}
    for key in QA_AGENT_KEYS:
        token = sign_in(key, server_url, partner_central_url)
        agent = current_agent(server_url, token)
        agents[key] = (token, int(agent["id"]))
    return agents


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


def get_mandate(server_url: str, token: str, mandate_id: int) -> dict:
    mandate = get_mandate_or_none(server_url, token, mandate_id)
    if mandate is None:
        raise QaError(f"mandate {mandate_id} cannot be read")
    return mandate


def get_contract(server_url: str, token: str, contract_id: str) -> dict:
    answer = api(server_url, "GET", f"/v1/contracts/{contract_id}", token=token) or {}
    contract = answer.get("contract")
    if not contract:
        raise QaError(f"contract {contract_id} cannot be read")
    return contract


def get_offer(server_url: str, token: str, offer_id: int) -> dict:
    answer = api(server_url, "GET", f"/v1/offers/{offer_id}", token=token) or {}
    offer = answer.get("offer")
    if not offer:
        raise QaError(f"offer {offer_id} cannot be read")
    return offer


def get_listing(server_url: str, token: str, listing_id: int) -> dict:
    answer = api(server_url, "GET", f"/v1/listings/{listing_id}", token=token) or {}
    listing = answer.get("listing")
    if not listing:
        raise QaError(f"listing {listing_id} cannot be read")
    return listing


def pending_assignment(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    mandate_id: int,
) -> tuple[str, dict] | None:
    """The PENDING Assignment of `mandate_id` offered to a QA Agent, with the Agent's persona key."""
    for key, (token, agent_id) in agents.items():
        query = urllib.parse.urlencode({"agent-id": agent_id, "mandate-id": mandate_id, "status": "PENDING"})
        answer = api(server_url, "GET", f"/v1/assignments?{query}", token=token) or {}
        assignments = answer.get("assignments", [])
        if assignments:
            return key, assignments[0]
    return None


def take_assignment(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    mandate_id: int,
    intended: str = "busy-agent",
) -> None:
    """Has `intended` accept the Mandate's Assignment; another QA Agent declines it once when Dispatch offers it first."""
    declined: set[str] = set()

    def poll():
        pending = pending_assignment(server_url, agents, mandate_id)
        if pending is None:
            return None
        key, assignment = pending
        if key == intended:
            api(server_url, "POST", f"/v1/assignments/{assignment['id']}/accept", token=agents[key][0])
            return True
        if key in declined:
            raise QaError(f"mandate {mandate_id} was offered again to {key} after its decline")
        api(server_url, "POST", f"/v1/assignments/{assignment['id']}/decline", token=agents[key][0])
        declined.add(key)
        return None

    wait_until(
        f"no assignment was offered to {intended} for mandate {mandate_id}",
        poll,
        lambda accepted: accepted,
        POLL_TIMEOUT_SECONDS,
    )


def request_approval(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    mandate_id: int,
    agent: str = "busy-agent",
) -> str:
    token = agents[agent][0]
    api(server_url, "POST", f"/v1/mandates/{mandate_id}/request-approval", token=token)
    mandate = get_mandate(server_url, token, mandate_id)
    contract_id = mandate.get("contractId")
    if not contract_id:
        raise QaError(f"mandate {mandate_id} has no contract after its approval request")
    return str(contract_id)


def sign_contract_as(server_url: str, token: str, contract_id: str, party_id: str) -> None:
    contract = get_contract(server_url, token, contract_id)
    content_url = contract.get("contentUrl")
    if not content_url:
        raise QaError(f"contract {contract_id} has no content URL")
    content_hash = hashlib.sha256(download(content_url)).hexdigest()
    api(
        server_url,
        "POST",
        f"/v1/contracts/{contract_id}/sign",
        token=token,
        body={"partyId": party_id, "contentHash": content_hash},
    )


def submit_and_sign_mandate(
    server_url: str,
    template_body: dict,
    submitter_token: str,
    agents: dict[str, tuple[str, int]],
    intended: str = "busy-agent",
) -> tuple[int, str]:
    """Submits an invented mandate, has its intended Agent accept its Assignment and signs its contract as the submitter."""
    created = api(server_url, "POST", "/v1/mandates", token=submitter_token, body=template_body) or {}
    mandate_id = int(created.get("mandateId", -1))
    if mandate_id <= 0:
        raise QaError("the server returned no mandate id")
    if created.get("confirmationRequired") is True:
        raise QaError(
            f"mandate {mandate_id} waits for e-mail confirmation; "
            "the submitter's address must already be confirmed"
        )
    take_assignment(server_url, agents, mandate_id, intended)
    contract_id = request_approval(server_url, agents, mandate_id, intended)
    submitter_party_id = claims(submitter_token).get("partyId")
    if submitter_party_id is None:
        raise QaError(f"the submitter's session of mandate {mandate_id} names no party")
    contract = get_contract(server_url, submitter_token, contract_id)
    signer = next(
        (
            party
            for party in contract.get("parties", [])
            if party.get("role") == "MANDATOR" and party.get("partyId") == submitter_party_id
        ),
        None,
    )
    if signer is None:
        raise QaError(f"contract {contract_id} names no MANDATOR contract party for the submitter")
    sign_contract_as(server_url, submitter_token, contract_id, signer["id"])
    mandate = get_mandate(server_url, agents[intended][0], mandate_id)
    if mandate.get("status") != "APPROVED":
        raise QaError(f"mandate {mandate_id} is {mandate.get('status')} after the signature")
    contract = get_contract(server_url, submitter_token, contract_id)
    if contract.get("status") != "SIGNED":
        raise QaError(f"contract {contract_id} is {contract.get('status')} after the signature")
    return mandate_id, contract_id


def request_unsigned_contract(
    server_url: str,
    template_body: dict,
    submitter_token: str,
    agents: dict[str, tuple[str, int]],
    intended: str = "busy-agent",
) -> tuple[int, str, str]:
    """Submits an invented mandate and requests its contract, left PENDING_SIGNATURE and unsigned."""
    created = api(server_url, "POST", "/v1/mandates", token=submitter_token, body=template_body) or {}
    mandate_id = int(created.get("mandateId", -1))
    if mandate_id <= 0:
        raise QaError("the server returned no mandate id")
    if created.get("confirmationRequired") is True:
        raise QaError(
            f"mandate {mandate_id} waits for e-mail confirmation; "
            "the submitter's address must already be confirmed"
        )
    take_assignment(server_url, agents, mandate_id, intended)
    contract_id = request_approval(server_url, agents, mandate_id, intended)
    submitter_party_id = claims(submitter_token).get("partyId")
    if submitter_party_id is None:
        raise QaError(f"the submitter's session of mandate {mandate_id} names no party")
    contract = get_contract(server_url, submitter_token, contract_id)
    signer = next(
        (
            party
            for party in contract.get("parties", [])
            if party.get("role") == "MANDATOR" and party.get("partyId") == submitter_party_id
        ),
        None,
    )
    if signer is None:
        raise QaError(f"contract {contract_id} names no MANDATOR contract party for the submitter")
    return mandate_id, contract_id, str(signer["id"])


def create_and_publish_listing(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    mandate_id: int,
    listing_template: dict,
    fixture_dir: Path,
    agent: str = "busy-agent",
) -> int:
    """Creates the listing of a listing mandate, saves its checklist, uploads five photos and publishes it."""
    token = agents[agent][0]
    created = api(server_url, "POST", "/v1/listings", token=token, body={"mandateId": mandate_id}) or {}
    listing_id = int(created.get("listingId", -1))
    if listing_id <= 0:
        raise QaError(f"the server returned no listing id for mandate {mandate_id}")

    for section, fields in listing_template.items():
        listing = get_listing(server_url, token, listing_id)
        body = dict(fields)
        body["version"] = listing.get("version", 0)
        body["section"] = section
        api(server_url, "POST", f"/v1/listings/{listing_id}", token=token, body=body)

    for index in range(1, 6):
        path = Path(fixture_dir) / f"listing-photo-{index}.jpg"
        try:
            data = path.read_bytes()
        except OSError as error:
            raise QaError(f"cannot read the listing photo fixture {path.name}: {error}") from None
        upload(
            server_url,
            f"/v1/listings/{listing_id}/images/upload",
            token,
            "multipartFile",
            path.name,
            "image/jpeg",
            data,
        )

    api(server_url, "POST", f"/v1/listings/{listing_id}/verify", token=token)
    wait_until(
        f"listing {listing_id} was not verified",
        lambda: get_listing(server_url, token, listing_id),
        lambda listing: _listing_verified(listing, listing_id),
        LISTING_POLL_TIMEOUT_SECONDS,
    )
    listing = get_listing(server_url, token, listing_id)
    if listing.get("status") == "VERIFIED":
        try:
            api(server_url, "POST", f"/v1/listings/{listing_id}/publish", token=token)
        except ApiError as error:
            # The TEST publish cron (or a concurrent run) may have taken the VERIFIED listing to PUBLISHING first
            if not (error.status == 409 and is_error(error, "listing:not-verified")):
                raise
    wait_until(
        f"listing {listing_id} was not published",
        lambda: get_listing(server_url, token, listing_id),
        lambda listing: listing if listing.get("status") == "PUBLISHED" else None,
        LISTING_POLL_TIMEOUT_SECONDS,
    )
    return listing_id


def _listing_verified(listing: dict, listing_id: int) -> dict | None:
    status = listing.get("status")
    if status in ("VERIFIED", "PUBLISHING", "PUBLISHED"):
        return listing
    if status == "DRAFT":
        codes = ", ".join(str(code) for code in (listing.get("errorCodes") or [])) or "no error code"
        raise QaError(f"listing {listing_id} was sent back to DRAFT ({codes})")
    return None


def accept_match(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    buyer_token: str,
    search_mandate_id: int,
    listing_id: int,
    search_agent: str = "busy-agent",
) -> int:
    """Finds the search mandate's match on the listing, proposes it when still ACTIVE, and has buyer accept it.

    A 409 `match:not-active` from the propose means the server's immediate auto-proposal proposed it first: the next
    read sees it PROPOSED, so the loop retries the read instead of failing.
    """
    search_token = agents[search_agent][0]

    def find_match():
        query = urllib.parse.urlencode(
            [
                ("mandate-id", search_mandate_id),
                ("status", "ACTIVE"),
                ("status", "PROPOSED"),
                ("limit", PAGE_LIMIT),
            ]
        )
        answer = api(server_url, "GET", f"/v1/matches?{query}", token=search_token) or {}
        match = next(
            (
                item
                for item in answer.get("matches", [])
                if int(item.get("listingId", -1)) == int(listing_id)
            ),
            None,
        )
        if match is None:
            return None
        status = match.get("status")
        if status == "ACTIVE":
            try:
                api(server_url, "POST", f"/v1/matches/{match['id']}/propose", token=search_token)
            except ApiError as error:
                if not (error.status == 409 and is_error(error, "match:not-active")):
                    raise
            return None
        if status == "PROPOSED":
            return match
        raise QaError(f"match {match.get('id')} on listing {listing_id} is {status}")

    match = wait_until(
        f"no match was proposed for mandate {search_mandate_id} and listing {listing_id}",
        find_match,
        lambda value: value,
        POLL_TIMEOUT_SECONDS,
    )
    match_id = int(match["id"])
    api(server_url, "POST", f"/v1/matches/{match_id}/accept", token=buyer_token)
    wait_until(
        f"match {match_id} was not accepted",
        lambda: (api(server_url, "GET", f"/v1/matches/{match_id}", token=buyer_token) or {}).get("match") or {},
        lambda current: current if current.get("status") == "ACCEPTED" else None,
        POLL_TIMEOUT_SECONDS,
    )
    return match_id


def mailpit_request(path: str, timeout: int = TIMEOUT_SECONDS) -> dict:
    """Reads the TEST Mailpit HTTP API with basic auth; never echoes the url or the credentials."""
    base = required_env("MAILPIT_SERVER_URL").rstrip("/")
    user = required_env("MAILPIT_USER")
    password = required_env("MAILPIT_PASSWORD")
    authorization = "Basic " + base64.b64encode(f"{user}:{password}".encode("utf-8")).decode("ascii")
    request = urllib.request.Request(
        base + path,
        method="GET",
        headers={"Accept": "application/json", "Authorization": authorization},
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            raw = response.read()
    except urllib.error.HTTPError as error:
        detail = "mailpit request failed"
        try:
            message = " ".join(error.read(200).decode("utf-8", "replace").split())
            if message:
                detail = f"{detail}: {message}"
        except Exception:
            pass
        raise ApiError(error.code, detail=detail) from None
    except (urllib.error.URLError, TimeoutError, OSError):
        raise ApiError(0, detail="mailpit request failed") from None
    if not raw:
        return {}
    return json.loads(raw.decode("utf-8"))


def mailpit_offer_link(
    offer_number: str,
    mandate_id: int,
    recipient_email: str,
    email_domain: str,
) -> str:
    """Reads the buyer's offer e-mail from the TEST Mailpit inbox and returns the `/offers/{linkId}` link id."""
    if not recipient_email.lower().endswith("@" + email_domain.lower()):
        raise QaError(f"offer {offer_number}'s recipient is not at the QA domain")
    prefix = f"Offre n° {offer_number} :"
    query = urllib.parse.urlencode({"query": f"Offre n° {offer_number}", "limit": 50})

    def find():
        answer = mailpit_request(f"/api/v1/search?{query}") or {}
        for message in answer.get("messages", []):
            subject = message.get("Subject") or ""
            recipients = {(item.get("Email") or "").lower() for item in (message.get("To") or [])}
            if subject.startswith(prefix) and recipient_email.lower() in recipients:
                return message.get("ID")
        return None

    message_id = wait_until(
        f"no offer e-mail for offer {offer_number} of mandate {mandate_id}",
        find,
        lambda value: value,
        POLL_TIMEOUT_SECONDS,
    )
    message = mailpit_request(f"/api/v1/message/{urllib.parse.quote(str(message_id), safe='')}") or {}
    html = message.get("HTML") or message.get("Text") or ""
    match = re.search(r"offers/([0-9a-fA-F-]+)", html)
    if match is None:
        raise QaError(f"no offer link for offer {offer_number} of mandate {mandate_id}")
    return match.group(1)


def create_and_accept_offer(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    buyer_token: str,
    owner_token: str,
    search_mandate_id: int,
    listing_mandate_id: int,
    match_id: int,
    template: dict,
    email_domain: str,
    search_agent: str = "busy-agent",
    listing_agent: str = "busy-agent",
) -> int:
    """Drafts an Offer from an accepted match as the Buyer's Agent, sends it, has buyer sign its link and the owner approve it."""
    search_token = agents[search_agent][0]
    body = dict(template)
    body["mandateId"] = search_mandate_id
    body["matchId"] = match_id
    created = api(server_url, "POST", "/v1/offers", token=search_token, body=body) or {}
    offer_id = int(created.get("offerId", -1))
    if offer_id <= 0:
        raise QaError(f"the server returned no offer id for mandate {search_mandate_id}")
    offer = get_offer(server_url, search_token, offer_id)
    number = offer.get("number") or ""

    def send():
        current = get_offer(server_url, search_token, offer_id)
        return api(
            server_url,
            "POST",
            f"/v1/offers/{offer_id}/send",
            token=search_token,
            body={"version": current.get("version", 0)},
        )

    retry_on_version_conflict(send)
    link_id = mailpit_offer_link(number, search_mandate_id, f"buyer@{email_domain}", email_domain)
    buyer_offer = (api(server_url, "GET", f"/v1/offers/links/{link_id}", token=buyer_token) or {}).get("offer") or {}
    buyer_hash = buyer_offer.get("contentHash")
    if not buyer_hash:
        raise QaError(f"offer {offer_id}'s link carries no content hash")
    retry_on_version_conflict(
        lambda: api(
            server_url,
            "POST",
            f"/v1/offers/links/{link_id}/sign",
            token=buyer_token,
            body={
                "contentHash": buyer_hash,
                "ipAddress": SIGNATURE_IP_ADDRESS,
                "userAgent": SIGNATURE_USER_AGENT,
            },
        )
    )
    wait_until(
        f"offer {offer_id} did not reach the owner",
        lambda: get_offer(server_url, search_token, offer_id),
        lambda current: current if current.get("status") == "WITH_OWNER" else None,
        POLL_TIMEOUT_SECONDS,
    )
    owner_offer = (api(server_url, "GET", f"/v1/offers/links/{link_id}", token=owner_token) or {}).get("offer") or {}
    owner_hash = owner_offer.get("contentHash")
    if not owner_hash:
        raise QaError(f"offer {offer_id}'s owner link carries no content hash")
    retry_on_version_conflict(
        lambda: api(
            server_url,
            "POST",
            f"/v1/offers/links/{link_id}/approve",
            token=owner_token,
            body={
                "contentHash": owner_hash,
                "ipAddress": SIGNATURE_IP_ADDRESS,
                "userAgent": SIGNATURE_USER_AGENT,
            },
        )
    )
    for mandate_id, agent_token in (
        (search_mandate_id, search_token),
        (listing_mandate_id, agents[listing_agent][0]),
    ):
        wait_until(
            f"mandate {mandate_id} is not under offer",
            lambda mandate_id=mandate_id, agent_token=agent_token: get_mandate(
                server_url, agent_token, mandate_id
            ),
            lambda current: current if current.get("status") == "UNDER_OFFER" else None,
            POLL_TIMEOUT_SECONDS,
        )
    return offer_id


def create_lease_agreement(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    listing_mandate_id: int,
    template: dict,
    listing_agent: str = "busy-agent",
) -> tuple[str, str, str]:
    """Creates and sends a Lease agreement on a listing mandate Under offer; returns its id and party links."""
    token = agents[listing_agent][0]
    created = retry_on_version_conflict(
        lambda: api(
            server_url,
            "POST",
            f"/v1/mandates/{listing_mandate_id}/lease-agreement",
            token=token,
            body=template,
        )
    ) or {}
    lease_id = created.get("leaseAgreementId")
    if not lease_id:
        raise QaError(f"the server returned no lease agreement id for mandate {listing_mandate_id}")
    retry_on_version_conflict(
        lambda: api(server_url, "POST", f"/v1/lease-agreements/{lease_id}/send", token=token)
    )
    contract = get_contract(server_url, token, str(lease_id))
    parties = contract.get("parties", [])
    owner = next((party for party in parties if party.get("role") == "OWNER"), None)
    renter = next((party for party in parties if party.get("role") == "RENTER"), None)
    if owner is None or renter is None:
        raise QaError(f"lease agreement {lease_id} names no OWNER or RENTER contract party")
    return str(lease_id), str(owner["id"]), str(renter["id"])


def cancel_lease_agreement(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    lease_id: str,
    listing_agent: str = "busy-agent",
) -> None:
    retry_on_version_conflict(
        lambda: api(
            server_url,
            "POST",
            f"/v1/lease-agreements/{lease_id}/cancel",
            token=agents[listing_agent][0],
        )
    )


def accepted_offer_for_mandate(server_url: str, token: str, mandate: dict) -> int | None:
    """The accepted Offer (OWNER_APPROVED, not ended) of an Under-offer mandate, read from its offers thread."""
    if mandate.get("status") != "UNDER_OFFER":
        return None
    mandate_id = int(mandate["id"])
    param = "mandate-id" if mandate.get("mandateType") == "SEARCH" else "listing-mandate-id"
    query = urllib.parse.urlencode({param: mandate_id, "limit": PAGE_LIMIT})
    answer = api(server_url, "GET", f"/v1/offers?{query}", token=token) or {}
    for summary in answer.get("offers", []):
        if summary.get("status") == "OWNER_APPROVED" and summary.get("closedAt") is None:
            return int(summary["id"])
    return None


def fall_through_offer(server_url: str, token: str, offer_id: int) -> bool:
    """Declares the accepted Offer Sans suite once; false when another mandate of the deal already ended it."""
    for attempt in range(RETRY_ATTEMPTS):
        offer = get_offer(server_url, token, offer_id)
        if offer.get("status") != "OWNER_APPROVED" or offer.get("closedAt") is not None:
            return False
        try:
            api(
                server_url,
                "POST",
                f"/v1/offers/{offer_id}/fall-through",
                token=token,
                body={
                    "version": offer.get("version", 0),
                    "reason": FALL_THROUGH_REASON,
                    "comment": CANCELLATION_REASON,
                },
            )
            return True
        except ApiError as error:
            if error.status == 409 and is_error(error, "offer:not-owner-approved"):
                return False
            if (
                error.status == 409
                and is_error(error, "offer:version-conflict")
                and attempt + 1 < RETRY_ATTEMPTS
            ):
                time.sleep(POLL_INTERVAL_SECONDS)
                continue
            raise
    return False


def agent_key_for(agents: dict[str, tuple[str, int]], agent_id: int | None) -> str | None:
    return next((key for key, (_, aid) in agents.items() if aid == agent_id), None)


def offer_search_agent_key(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    offer_id: int,
    reader_token: str,
) -> str:
    """The persona key of the Offer's search mandate's Agent, the Buyer's Agent who alone may fall the Offer through."""
    offer = get_offer(server_url, reader_token, offer_id)
    search_mandate_id = int(offer.get("mandateId", -1))
    mandate = next(
        (
            found
            for token, _ in agents.values()
            if (found := get_mandate_or_none(server_url, token, search_mandate_id)) is not None
        ),
        None,
    )
    key = agent_key_for(agents, (mandate or {}).get("agentId"))
    if search_mandate_id <= 0 or mandate is None or key is None:
        raise QaError(f"offer {offer_id}'s search mandate {search_mandate_id} is not a QA agent's")
    return key


def end_mandate(
    server_url: str,
    agents: dict[str, tuple[str, int]],
    assignments_by_agent: dict[str, list[dict]],
    mandate: dict,
) -> str | None:
    mandate_id = int(mandate["id"])
    if mandate.get("status") in ("CLOSED", "CANCELLED"):
        return None
    owner_key = agent_key_for(agents, mandate.get("agentId"))
    if owner_key is None:
        pending = next(
            (
                (key, item)
                for key, assignments in assignments_by_agent.items()
                for item in assignments
                if int(item.get("mandateId", -1)) == mandate_id and item.get("status") == "PENDING"
            ),
            None,
        )
        if pending is None:
            raise QaError(
                f"mandate {mandate_id} is not a QA agent's and has no pending assignment to accept"
            )
        owner_key, assignment = pending
        api(
            server_url,
            "POST",
            f"/v1/assignments/{assignment['id']}/accept",
            token=agents[owner_key][0],
        )
    token = agents[owner_key][0]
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
    agents: dict[str, tuple[str, int]],
    story_id: int | None,
) -> tuple[list[int], list[int]]:
    """Ends each open QA-labelled mandate of the story (any story when None): its accepted Offer falls through
    as its Buyer's Agent first, then each mandate is cancelled by its own Agent. Returns the ended offers, sorted,
    and the mandates in the order they were ended."""
    assignments_by_agent = {
        key: list_assignments(server_url, token, agent_id)
        for key, (token, agent_id) in agents.items()
    }
    mandate_ids = sorted(
        {
            int(item["mandateId"])
            for assignments in assignments_by_agent.values()
            for item in assignments
            if "mandateId" in item
        }
    )
    ended_offers: set[int] = set()
    ended_mandates: list[int] = []
    for mandate_id in mandate_ids:
        mandate = None
        reader_key = None
        for key, (token, _) in agents.items():
            mandate = get_mandate_or_none(server_url, token, mandate_id)
            if mandate is not None:
                reader_key = key
                break
        if mandate is None:
            continue
        story = label_story(mandate.get("comments"))
        if story is None or (story_id is not None and story != story_id):
            continue
        if mandate.get("status") in ("CLOSED", "CANCELLED"):
            continue
        owner_key = agent_key_for(agents, mandate.get("agentId")) or reader_key
        owner_token = agents[owner_key][0]
        offer_id = accepted_offer_for_mandate(server_url, owner_token, mandate)
        if offer_id is not None:
            buyer_key = offer_search_agent_key(server_url, agents, offer_id, owner_token)
            if fall_through_offer(server_url, agents[buyer_key][0], offer_id):
                ended_offers.add(offer_id)
                mandate = get_mandate_or_none(server_url, owner_token, mandate_id)
                if mandate is None or mandate.get("status") in ("CLOSED", "CANCELLED"):
                    continue
        result = end_mandate(server_url, agents, assignments_by_agent, mandate)
        if result is not None:
            ended_mandates.append(int(result))
    return sorted(ended_offers), ended_mandates


def check_persona_addresses(
    server_url: str,
    partner_central_url: str,
    esignature_portal_url: str,
    email_domain: str,
) -> None:
    """Every QA persona's account address must end with `@<QA_EMAIL_DOMAIN>`; a refusal names the persona keys only."""
    portals = {
        "busy-agent": partner_central_url,
        "new-agent": partner_central_url,
        "rejected-agent": partner_central_url,
        "second-agent": partner_central_url,
        "contract-party": esignature_portal_url,
        "buyer": esignature_portal_url,
    }
    suffix = "@" + email_domain.lower()
    offending: list[str] = []
    for persona in PERSONA_KEYS:
        token = sign_in(persona, server_url, portals[persona])
        user_id = claims(token).get("userId")
        if user_id is None:
            raise QaError(f"the {persona} session names no user")
        answer = api(server_url, "GET", f"/v1/users/{user_id}", token=token) or {}
        email = (answer.get("user") or {}).get("email") or ""
        if not email.lower().endswith(suffix):
            offending.append(persona)
    if len(offending) == 1:
        raise QaError(f"QA persona {offending[0]} address is not at the QA domain")
    if offending:
        raise QaError(f"QA personas {', '.join(offending)} addresses are not at the QA domain")


def check_reserved_cities(server_url: str, token: str, email_domain: str) -> None:
    for city_id, personas in RESERVED_CITIES.items():
        query = urllib.parse.urlencode({"city-id": city_id, "kyc-status": "VERIFIED", "limit": PAGE_LIMIT})
        answer = api(server_url, "GET", f"/v1/agents?{query}", token=token) or {}
        agents = answer.get("agents", [])
        expected_emails = {f"{persona}@{email_domain}".lower() for persona in personas}
        found_emails = {(agent.get("party", {}).get("email") or "").lower() for agent in agents}
        found = ", ".join(str(agent_id) for agent_id in sorted(int(agent.get("id", -1)) for agent in agents)) or "none"
        if len(agents) != len(personas) or found_emails != expected_emails:
            raise QaError(
                f"reserved city {city_id} must hold only the verified QA personas {', '.join(personas)}; "
                f"found agent(s): {found}"
            )
