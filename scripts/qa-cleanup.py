#!/usr/bin/env python3
"""End what a story's check on TEST created: every open QA-labelled Mandate of that story.

Usage: qa-cleanup.py <story-id> <server-url> <partner-central-url>

The QA sign-in secret is read from QA_SIGN_IN_SECRET, never from the arguments. The command acts through the
product as both QA Agents (`busy-agent` and `second-agent`): it declares each accepted Offer *Sans suite* first as its
Buyer's Agent (cancelling its unsigned Lease agreements), then accepts a PENDING Assignment when needed and cancels
each Mandate labelled for the story with its own Agent's token (which cancels its Contract), leaving other stories'
and non-QA Mandates untouched. It is re-runnable, prints each ended Offer and Mandate id or `nothing to end`, and
never prints the secret or a token.
"""

from __future__ import annotations

import sys

import qa_common
from qa_common import ApiError, QaError


def parse_args(argv: list[str]) -> tuple[int, str, str]:
    if len(argv) != 4:
        raise QaError("usage: qa-cleanup.py <story-id> <server-url> <partner-central-url>")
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


def main(argv: list[str]) -> int:
    step = "arguments"
    try:
        story, server_url, partner_central_url = parse_args(argv)
        step = "environment"
        qa_common.required_env("QA_SIGN_IN_SECRET")

        step = "sign in as the QA agents"
        agents = qa_common.sign_in_agents(server_url, partner_central_url)

        step = f"end the QA-labelled mandates of story {story}"
        offers, mandates = qa_common.end_open_qa_mandates(server_url, agents, story)
        if not offers and not mandates:
            print("nothing to end")
        for offer_id in offers:
            print(f"ended offer: {offer_id}")
        for mandate_id in mandates:
            print(f"ended mandate: {mandate_id}")
        return 0
    except (ApiError, QaError) as error:
        print(f"qa-cleanup: {step}: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
