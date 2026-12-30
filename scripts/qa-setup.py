#!/usr/bin/env python3
"""Set up the starting state of a story's check on TEST: one signed Mandate labelled for that story.

Usage: qa-setup.py <story-id> <server-url> <partner-central-url>

The QA sign-in secret and the QA e-mail domain are read from QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN, never
from the arguments. The command acts through the product as the QA personas only: contract-party submits the
invented rental Listing mandate of scripts/qa-templates/signed-mandate.json, Dispatch offers it to
busy-agent, busy-agent accepts the Assignment and requests its contract, and contract-party signs it. On
success it prints the mandate id, the contract id and the label, and never the secret or a token.
"""

from __future__ import annotations

import hashlib
import json
import sys
import time
from pathlib import Path

import qa_common
from qa_common import ApiError, QaError

TEMPLATE = Path(__file__).resolve().parent / "qa-templates" / "signed-mandate.json"


def parse_args(argv: list[str]) -> tuple[int, str, str]:
    if len(argv) != 4:
        raise QaError("usage: qa-setup.py <story-id> <server-url> <partner-central-url>")
    try:
        story = int(argv[1])
    except ValueError:
        story = 0
    if story <= 0:
        raise QaError(f"invalid story id: {argv[1]}")
    server_url = argv[2].strip().rstrip("/")
    partner_central_url = argv[3].strip()
    if not server_url or not partner_central_url:
        raise QaError("server URL and Partner Central URL are required")
    return story, server_url, partner_central_url


def load_template(story: int, email_domain: str) -> dict:
    try:
        raw = TEMPLATE.read_text(encoding="utf-8")
    except OSError as error:
        raise QaError(f"cannot read {TEMPLATE.name}: {error}") from None
    body = raw.replace("{{story}}", str(story)).replace("{{qaEmailDomain}}", email_domain)
    try:
        return json.loads(body)
    except ValueError as error:
        raise QaError(f"{TEMPLATE.name} is not valid JSON after its substitutions: {error}") from None


def wait_for_assignment(server_url: str, token: str, busy_agent_id: int, mandate_id: int) -> dict:
    deadline = time.monotonic() + qa_common.POLL_TIMEOUT_SECONDS
    while True:
        answer = (
            qa_common.api(
                server_url,
                "GET",
                f"/v1/assignments?agent-id={busy_agent_id}&mandate-id={mandate_id}&status=PENDING",
                token=token,
            )
            or {}
        )
        assignments = answer.get("assignments", [])
        if assignments:
            return assignments[0]
        if time.monotonic() >= deadline:
            raise QaError(
                f"no assignment was offered for mandate {mandate_id} within "
                f"{qa_common.POLL_TIMEOUT_SECONDS} s"
            )
        time.sleep(qa_common.POLL_INTERVAL_SECONDS)


def main(argv: list[str]) -> int:
    step = "arguments"
    try:
        story, server_url, partner_central_url = parse_args(argv)
        step = "environment"
        qa_common.required_env("QA_SIGN_IN_SECRET")
        email_domain = qa_common.required_env("QA_EMAIL_DOMAIN").strip()
        if not email_domain:
            raise QaError("QA_EMAIL_DOMAIN is not set")

        step = "sign in as busy-agent"
        busy_token = qa_common.sign_in("busy-agent", server_url, partner_central_url)
        step = "read busy-agent"
        busy = qa_common.busy_agent(server_url, busy_token)
        busy_id = int(busy["id"])

        step = "end the earlier QA leftovers"
        for leftover_id in qa_common.end_open_qa_mandates(server_url, busy_token, busy_id, None):
            print(f"ended leftover mandate: {leftover_id}")

        step = "check the reserved cities"
        qa_common.check_reserved_cities(server_url, busy_token, email_domain)

        step = "resolve the tenant"
        tenant = qa_common.resolve_tenant(server_url, partner_central_url)
        step = "sign in as contract-party"
        contract_party_token = qa_common.sign_in(
            "contract-party", server_url, tenant["eSignaturePortalUrl"]
        )
        contract_party_party_id = qa_common.claims(contract_party_token).get("partyId")
        if contract_party_party_id is None:
            raise QaError("the contract-party session names no party")

        step = "create the mandate"
        mandate_body = load_template(story, email_domain)
        created = qa_common.api(
            server_url, "POST", "/v1/mandates", token=contract_party_token, body=mandate_body
        ) or {}
        mandate_id = int(created.get("mandateId", -1))
        if mandate_id <= 0:
            raise QaError("the server returned no mandate id")
        if created.get("confirmationRequired") is True:
            raise QaError(
                f"mandate {mandate_id} waits for e-mail confirmation; "
                "the contract-party address must already be confirmed"
            )

        step = f"wait for the assignment of mandate {mandate_id}"
        assignment = wait_for_assignment(server_url, busy_token, busy_id, mandate_id)
        step = f"accept assignment {assignment['id']}"
        qa_common.api(server_url, "POST", f"/v1/assignments/{assignment['id']}/accept", token=busy_token)

        step = f"request the contract of mandate {mandate_id}"
        qa_common.api(server_url, "POST", f"/v1/mandates/{mandate_id}/request-approval", token=busy_token)
        mandate = (
            qa_common.api(server_url, "GET", f"/v1/mandates/{mandate_id}", token=busy_token) or {}
        ).get("mandate") or {}
        contract_id = mandate.get("contractId")
        if not contract_id:
            raise QaError(f"mandate {mandate_id} has no contract after its approval request")

        step = f"read the contract {contract_id}"
        contract = (
            qa_common.api(server_url, "GET", f"/v1/contracts/{contract_id}", token=contract_party_token)
            or {}
        ).get("contract") or {}
        signer = next(
            (
                party
                for party in contract.get("parties", [])
                if party.get("role") == "MANDATOR"
                and party.get("partyId") == contract_party_party_id
            ),
            None,
        )
        if signer is None:
            raise QaError(f"contract {contract_id} names no MANDATOR contract party for contract-party")
        content_url = contract.get("contentUrl")
        if not content_url:
            raise QaError(f"contract {contract_id} has no content URL")

        step = f"sign the contract {contract_id}"
        content_hash = hashlib.sha256(qa_common.download(content_url)).hexdigest()
        qa_common.api(
            server_url,
            "POST",
            f"/v1/contracts/{contract_id}/sign",
            token=contract_party_token,
            body={"partyId": signer["id"], "contentHash": content_hash},
        )

        step = "confirm the mandate and its contract"
        mandate = (
            qa_common.api(server_url, "GET", f"/v1/mandates/{mandate_id}", token=busy_token) or {}
        ).get("mandate") or {}
        if mandate.get("status") != "APPROVED":
            raise QaError(f"mandate {mandate_id} is {mandate.get('status')} after the signature")
        contract = (
            qa_common.api(server_url, "GET", f"/v1/contracts/{contract_id}", token=contract_party_token)
            or {}
        ).get("contract") or {}
        if contract.get("status") != "SIGNED":
            raise QaError(f"contract {contract_id} is {contract.get('status')} after the signature")

        print(f"mandate: {mandate_id}")
        print(f"contract: {contract_id}")
        print(f"label: {qa_common.label(story)}")
        return 0
    except (ApiError, QaError) as error:
        print(f"qa-setup: {step}: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
