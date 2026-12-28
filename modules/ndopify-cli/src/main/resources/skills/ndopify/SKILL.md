---
name: ndopify
description: Answer questions about a tenant's ndopify data (mandates, offers, listings, matches, visits, contracts, parties, customers, agents, users, assignments) with the read-only ndopify CLI. Use when the operator asks what a tenant's records say and the CLI is installed.
---

# Investigate a tenant with the ndopify CLI

`ndopify` is the read-only CLI for the ndopify API. It prints JSON on standard output and has no write command for a
tenant's records.

## Configuration

The operator sets two environment variables:

- `NDOPIFY_SERVER_URL` — the API base URL.
- `NDOPIFY_API_KEY` — the key, shaped `ndk_<tenantId>.<secret>`.

The key selects one tenant. Never read, echo, log or paste its value: the CLI reads it from the environment, so no
command line needs it.

## Prove the key first

Run `ndopify whoami` before anything else. It prints the key's user, tenant, scope and expiry. Stop and tell the
operator when the key is expired, revoked, scoped to another tenant, or its user is no longer an admin.

## Search and read

- `ndopify search <entity> --limit <n> --offset <n> [filters]` finds records. Pass a small `--limit` (10–20) and the
  narrowest filters that answer the question; never list or page the whole tenant.
- `ndopify get <entity> <id>` reads one record by id.
- `--pretty` prints a human form; the default compact JSON is the one to parse.

Entities and their `search` filters (the API's kebab-case flags; a list filter repeats, e.g. `--id 1 --id 2`):

| Entity | `search` filters | `get` |
|---|---|---|
| agents | id, party-id, city-id, neighborhood-id, mobile-money-number, kyc-status | yes |
| parties | id, email | no |
| customers | id, party-id | yes |
| users | — | yes |
| mandates | id, agent-id, customer-id, city-id, neighborhood-id, mandate-type, listing-type, status, offered-to | yes |
| assignments | id, agent-id, mandate-id, status | yes |
| listings | id, mandate-id, agent-id, property-category, listing-type, property-type, status, city-id, neighborhood-id, furniture-type, min-price, max-price, available-from, rooms | yes |
| matches | mandate-id, listing-id, status | yes |
| visits | mandate-id, match-id, listing-id, agent-id, customer-id, status, scheduled-from, scheduled-to | yes |
| offers | mandate-id, listing-mandate-id | yes |
| contracts | id, status, party-id, contract-party-id | yes |

`--limit` is required (1..100); `--offset` defaults to 0.

`search matches` needs a `--mandate-id` or a `--listing-id`, and returns only `ACTIVE` matches without `--status`;
`search offers` needs exactly one of `--mandate-id` and `--listing-mandate-id`. The server refuses the others with
`HTTP_MISSING_PARAMETER`.

`ndopify --help` and `ndopify <command> --help` print the command reference; neither needs `NDOPIFY_SERVER_URL` or a
key.

## Answer

Follow ids: search, then `get` each record you cite. Answer with the records and their ids, quoting only the fields the
question needs; do not paste a whole record when one field answers it.

## Safety

- Read-only: never attempt a write; there is no write command.
- One tenant per key: never try to read another tenant.
- Never list or page the whole tenant; narrow filters and small limits are the rule, not a suggestion.
- Never read, echo, log or paste `NDOPIFY_API_KEY`. It is already in the environment.
- No identity documents, signature evidence, payment methods or document contents: they are out of scope; stop and tell
  the operator when the question needs them.
- Do not mint, list or revoke keys during an investigation. `ndopify key …` is an operator action, not part of
  answering a question; ask the operator to run it.

## Output and errors

Standard output is one compact JSON object by default. A failure writes exactly one `ndopify: …` line to standard error
and exits 1. There is no prompt, pager or colour; parse the JSON or print it.
