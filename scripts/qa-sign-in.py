#!/usr/bin/env python3
"""Sign in to Partner Central on TEST as a QA persona, writing a Playwright storageState file.

Usage: qa-sign-in.py <persona> <server-url> <partner-central-url> <state-file>

The QA sign-in secret is read from the QA_SIGN_IN_SECRET environment variable, never from
the arguments or a file. The Tenant is resolved from the server's active tenants by its
Partner Central URL. The command prints one confirmation line naming the persona and host,
and never prints the secret or the token. Python 3 standard library only.
"""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

COOKIE_NAME = "__npc_access_token"
TIMEOUT_SECONDS = 30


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


def resolve_tenant(server_url: str, partner_central_url: str) -> int:
    answer = request_json(f"{server_url}/v1/tenants?active=true")
    target = partner_central_url.rstrip("/")
    tenants = [
        tenant
        for tenant in answer.get("tenants", [])
        if tenant.get("active", True) and (tenant.get("partnerCentralUrl") or "").rstrip("/") == target
    ]
    if len(tenants) != 1:
        raise SignInError(f"expected one active tenant for {target}, found {len(tenants)}")
    return int(tenants[0]["id"])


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
            "usage: qa-sign-in.py <persona> <server-url> <partner-central-url> <state-file>",
            file=sys.stderr,
        )
        return 1
    persona, server_url, partner_central_url, state_file = argv[1:5]

    secret = os.environ.get("QA_SIGN_IN_SECRET", "")
    if not secret:
        print("QA_SIGN_IN_SECRET is not set", file=sys.stderr)
        return 1

    partner = urllib.parse.urlparse(partner_central_url)
    host = partner.hostname
    if not host:
        print(f"invalid Partner Central URL: {partner_central_url}", file=sys.stderr)
        return 1

    server = server_url.rstrip("/")
    try:
        tenant_id = resolve_tenant(server, partner_central_url)
        answer = request_json(
            f"{server}/v1/qa/sign-in",
            method="POST",
            headers={"X-Tenant-ID": str(tenant_id), "X-QA-Secret": secret},
            body={"persona": persona},
        )
    except SignInError as error:
        print(f"sign-in failed: {error}", file=sys.stderr)
        return 1

    token = answer.get("accessToken")
    if not token:
        print("sign-in failed: no access token in the answer", file=sys.stderr)
        return 1

    cookie = {
        "name": COOKIE_NAME,
        "value": token,
        "domain": host,
        "path": "/",
        "expires": -1,
        "httpOnly": True,
        "secure": partner.scheme == "https",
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
