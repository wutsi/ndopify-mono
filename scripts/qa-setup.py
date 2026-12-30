#!/usr/bin/env python3
"""Set up the starting states of a story's check on TEST.

Usage: qa-setup.py <story-id> <server-url> <partner-central-url>

The QA sign-in secret, the QA e-mail domain and, for story 936, the TEST Mailpit credentials are read from the
environment (QA_SIGN_IN_SECRET, QA_EMAIL_DOMAIN, MAILPIT_SERVER_URL, MAILPIT_USER, MAILPIT_PASSWORD), never from the
arguments. The command acts through the product as the QA personas only: every story gets the signed rental Listing
mandate of scripts/qa-templates/signed-mandate.json; story 953 also gets a contract awaiting contract-party's
signature; story 936 gets two rental Listing mandates Under offer with their accepted Offer and a Lease agreement
(one awaiting signature, one cancelled), publishing each Listing, accepting each search mandate's Match and signing
and approving each Offer as the product allows. On success it prints the discovered ids and the e-signature links
(invented data only), and never the secret, the Mailpit credentials or a token.
"""

from __future__ import annotations

import json
import sys
from datetime import date, timedelta
from pathlib import Path

import qa_common
from qa_common import ApiError, QaError

TEMPLATES = Path(__file__).resolve().parent / "qa-templates"
FIXTURES = Path(__file__).resolve().parent / "qa-fixtures"

STORY_UNSIGNED_CONTRACT = 953
STORY_UNDER_OFFER = 936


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


def load_template(name: str, story: int, email_domain: str, **dates: str) -> dict:
    path = TEMPLATES / name
    try:
        raw = path.read_text(encoding="utf-8")
    except OSError as error:
        raise QaError(f"cannot read {path.name}: {error}") from None
    body = raw.replace("{{story}}", str(story)).replace("{{qaEmailDomain}}", email_domain)
    for key, value in dates.items():
        body = body.replace("{{" + key + "}}", value)
    try:
        return json.loads(body)
    except ValueError as error:
        raise QaError(f"{path.name} is not valid JSON after its substitutions: {error}") from None


def create_under_offer_state(
    server_url: str,
    story: int,
    email_domain: str,
    busy_token: str,
    busy_id: int,
    contract_party_token: str,
    buyer_token: str,
    state: str,
    available_from: str,
    lease_start_date: str,
) -> None:
    listing_mandate_id, _ = qa_common.submit_and_sign_mandate(
        server_url,
        load_template("signed-mandate.json", story, email_domain),
        contract_party_token,
        busy_token,
        busy_id,
    )
    listing_id = qa_common.create_and_publish_listing(
        server_url,
        busy_token,
        listing_mandate_id,
        load_template("listing.json", story, email_domain, availableFrom=available_from),
        FIXTURES,
    )
    search_mandate_id, _ = qa_common.submit_and_sign_mandate(
        server_url,
        load_template("search-mandate.json", story, email_domain),
        buyer_token,
        busy_token,
        busy_id,
    )
    match_id = qa_common.accept_match(server_url, busy_token, buyer_token, search_mandate_id, listing_id)
    offer_id = qa_common.create_and_accept_offer(
        server_url,
        busy_token,
        buyer_token,
        contract_party_token,
        search_mandate_id,
        listing_mandate_id,
        match_id,
        load_template("offer.json", story, email_domain),
        email_domain,
    )
    lease_id, owner_party_id, renter_party_id = qa_common.create_lease_agreement(
        server_url,
        busy_token,
        listing_mandate_id,
        load_template("lease-agreement.json", story, email_domain, leaseStartDate=lease_start_date),
    )
    if state == "awaiting":
        qa_common.sign_contract_as(server_url, contract_party_token, lease_id, owner_party_id)
    else:
        qa_common.cancel_lease_agreement(server_url, busy_token, lease_id)
    print(f"{state}-mandate: {listing_mandate_id}")
    print(f"{state}-offer: {offer_id}")
    print(f"{state}-lease: {lease_id}")
    print(f"{state}-owner-link: /sign/{owner_party_id}")
    print(f"{state}-renter-link: /sign/{renter_party_id}")


def main(argv: list[str]) -> int:
    step = "arguments"
    try:
        story, server_url, partner_central_url = parse_args(argv)
        step = "environment"
        qa_common.required_env("QA_SIGN_IN_SECRET")
        email_domain = qa_common.required_env("QA_EMAIL_DOMAIN").strip()
        if not email_domain:
            raise QaError("QA_EMAIL_DOMAIN is not set")
        if story == STORY_UNDER_OFFER:
            for name in ("MAILPIT_SERVER_URL", "MAILPIT_USER", "MAILPIT_PASSWORD"):
                qa_common.required_env(name)

        step = "sign in as busy-agent"
        busy_token = qa_common.sign_in("busy-agent", server_url, partner_central_url)
        step = "read busy-agent"
        busy = qa_common.busy_agent(server_url, busy_token)
        busy_id = int(busy["id"])

        step = "resolve the tenant"
        tenant = qa_common.resolve_tenant(server_url, partner_central_url)
        step = "sign in as contract-party"
        contract_party_token = qa_common.sign_in(
            "contract-party", server_url, tenant["eSignaturePortalUrl"]
        )
        contract_party_party_id = qa_common.claims(contract_party_token).get("partyId")
        if contract_party_party_id is None:
            raise QaError("the contract-party session names no party")

        step = "end the earlier QA leftovers"
        leftover_offers, leftover_mandates = qa_common.end_open_qa_mandates(
            server_url, busy_token, busy_id, None
        )
        for offer_id in leftover_offers:
            print(f"ended leftover offer: {offer_id}")
        for mandate_id in leftover_mandates:
            print(f"ended leftover mandate: {mandate_id}")

        step = "check the reserved cities"
        qa_common.check_reserved_cities(server_url, busy_token, email_domain)
        step = "check the persona addresses"
        qa_common.check_persona_addresses(
            server_url, partner_central_url, tenant["eSignaturePortalUrl"], email_domain
        )

        step = "create the signed mandate"
        mandate_id, contract_id = qa_common.submit_and_sign_mandate(
            server_url,
            load_template("signed-mandate.json", story, email_domain),
            contract_party_token,
            busy_token,
            busy_id,
        )
        print(f"mandate: {mandate_id}")
        print(f"contract: {contract_id}")
        print(f"label: {qa_common.label(story)}")

        if story == STORY_UNSIGNED_CONTRACT:
            step = "create the unsigned mandate"
            unsigned_mandate, unsigned_contract, unsigned_party = qa_common.request_unsigned_contract(
                server_url,
                load_template("signed-mandate.json", story, email_domain),
                contract_party_token,
                busy_token,
                busy_id,
            )
            print(f"unsigned-mandate: {unsigned_mandate}")
            print(f"unsigned-contract: {unsigned_contract}")
            print(f"unsigned-link: /sign/{unsigned_party}")
        elif story == STORY_UNDER_OFFER:
            step = "sign in as buyer"
            buyer_token = qa_common.sign_in("buyer", server_url, tenant["eSignaturePortalUrl"])
            today = date.today()
            available_from = (today + timedelta(days=7)).isoformat()
            lease_start_date = (today + timedelta(days=30)).isoformat()
            step = "create the awaiting under-offer state"
            create_under_offer_state(
                server_url,
                story,
                email_domain,
                busy_token,
                busy_id,
                contract_party_token,
                buyer_token,
                "awaiting",
                available_from,
                lease_start_date,
            )
            step = "create the cancelled under-offer state"
            create_under_offer_state(
                server_url,
                story,
                email_domain,
                busy_token,
                busy_id,
                contract_party_token,
                buyer_token,
                "cancelled",
                available_from,
                lease_start_date,
            )
        return 0
    except (ApiError, QaError) as error:
        print(f"qa-setup: {step}: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
