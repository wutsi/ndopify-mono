#!/usr/bin/env python3
"""Sign in to Partner Central or the E-signature portal on TEST as a QA persona, writing a Playwright storageState file.

Usage: qa-sign-in.py <persona> <server-url> <portal-url> <state-file>

The QA sign-in secret is read from the QA_SIGN_IN_SECRET environment variable, never from
the arguments or a file. The Tenant is resolved from the server's active tenants by the
portal URL, matched against its Partner Central URL or its E-signature portal URL. The
cookie name comes from the returned token's `application` claim, read without checking
the signature; a portal that is not the persona's application's portal is refused before
any state file is written. The command prints one confirmation line naming the persona and
host, and never prints the secret or the token. Python 3 standard library only.
"""

from __future__ import annotations

import base64
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

TIMEOUT_SECONDS = 30

# The token's `application` claim to the cookie the portal reads and the tenant field naming its portal
PORTALS = {
    "partner-central": ("__npc_access_token", "partnerCentralUrl"),
    "e-signature": ("__nes_access_token", "eSignaturePortalUrl"),
}


class SignInError(Exception):
    pass


def request_json(url: str, method: str = "GET", headers: dict[str, str] | None = None, body: dict | None = None) -> dict:
    data = None if body is None else json.dumps(body).encode("utf-8")
    request = urllib.request.Request(url, data=data, method=method, headers=headers or {})
    if data is not None:
        request.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        code = ""
        try:
            payload = json.loads(error.read().decode("utf-8"))
            code = payload.get("error", {}).get("code", "")
        except Exception:
            code = ""
        raise SignInError(f"HTTP {error.code}: {code or 'request refused'}") from None
    except (urllib.error.URLError, TimeoutError, ValueError) as error:
        raise SignInError(f"request failed: {error}") from None


def resolve_tenant(server_url: str, portal_url: str) -> tuple[int, str]:
    answer = request_json(f"{server_url}/v1/tenants?active=true")
    target = portal_url.rstrip("/")
    matches = [
        (int(tenant["id"]), field)
        for tenant in answer.get("tenants", [])
        if tenant.get("active", True)
        for field in ("partnerCentralUrl", "eSignaturePortalUrl")
        if (tenant.get(field) or "").rstrip("/") == target
    ]
    if len(matches) != 1:
        raise SignInError(f"expected one active tenant for {target}, found {len(matches)}")
    return matches[0]


def token_application(token: str) -> str:
    parts = token.split(".")
    if len(parts) != 3:
        raise SignInError("the access token is not a JWT")
    payload = parts[1]
    payload += "=" * (-len(payload) % 4)
    try:
        claims = json.loads(base64.urlsafe_b64decode(payload.encode("ascii")).decode("utf-8"))
    except (ValueError, UnicodeDecodeError):
        raise SignInError("the access token's claims cannot be read") from None
    application = claims.get("application") if isinstance(claims, dict) else None
    if not isinstance(application, str) or not application:
        raise SignInError("the access token names no application")
    return application


def write_state(state_file: str, cookie: dict) -> None:
    state = {"cookies": [cookie], "origins": []}
    parent = os.path.dirname(os.path.abspath(state_file))
    os.makedirs(parent, exist_ok=True)
    descriptor = os.open(state_file, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    try:
        with os.fdopen(descriptor, "w", encoding="utf-8") as handle:
            json.dump(state, handle, indent=2)
            handle.write("\n")
        os.chmod(state_file, 0o600)
    except Exception:
        try:
            os.unlink(state_file)
        except OSError:
            pass
        raise


def main(argv: list[str]) -> int:
    if len(argv) != 5:
        print(
            "usage: qa-sign-in.py <persona> <server-url> <portal-url> <state-file>",
            file=sys.stderr,
        )
        return 1
    persona, server_url, portal_url, state_file = argv[1:5]

    secret = os.environ.get("QA_SIGN_IN_SECRET", "")
    if not secret:
        print("QA_SIGN_IN_SECRET is not set", file=sys.stderr)
        return 1

    portal = urllib.parse.urlparse(portal_url)
    host = portal.hostname
    if not host:
        print(f"invalid portal URL: {portal_url}", file=sys.stderr)
        return 1

    server = server_url.rstrip("/")
    try:
        tenant_id, portal_field = resolve_tenant(server, portal_url)
        answer = request_json(
            f"{server}/v1/qa/sign-in",
            method="POST",
            headers={"X-Tenant-ID": str(tenant_id), "X-QA-Secret": secret},
            body={"persona": persona},
        )
        token = answer.get("accessToken")
        if not token:
            raise SignInError("no access token in the answer")
        application = token_application(token)
        cookie_name, expected_field = PORTALS.get(application, (None, None))
        if cookie_name is None:
            raise SignInError("unexpected application in the access token")
        if portal_field != expected_field:
            raise SignInError(f"{portal_url} is not {persona}'s portal")
    except SignInError as error:
        print(f"sign-in failed: {error}", file=sys.stderr)
        return 1

    cookie = {
        "name": cookie_name,
        "value": token,
        "domain": host,
        "path": "/",
        "expires": -1,
        "httpOnly": True,
        "secure": portal.scheme == "https",
        "sameSite": "Lax",
    }
    try:
        write_state(state_file, cookie)
    except OSError as error:
        print(f"could not write the state file: {error}", file=sys.stderr)
        return 1

    print(f"Signed in as {persona} for {host}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
