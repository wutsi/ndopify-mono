# Operator investigation CLI

**PRD:** PRD-002 · **Status:** ready
**UI:** no
**Created:** 2026-12-07
**Sources:** `PRODUCT.md` · grooming conversation of 2026-12-07 (no issue filed) · `privacy-principles.md` · 2026-11-13 code review (S-H5)

## 1. Problem & why now

Support and engineering answer tenant questions — why a mandate stopped, whether an offer expired, which listings got
no visit — by opening the production database. That is slow, outside the API's tenant and role rules, unaudited, and
easily pasted into a chat. The AI assistant cannot sign in either, and the admin console is not built.

This PRD gives staff a read-only CLI authenticated by a revocable key, and the agent a bounded, de-identified read
surface. Without it, database access stays the unscoped, unaudited workaround.

## 2. Users & jobs

`PRODUCT.md` defines no operator persona; this PRD introduces one, and the product document's owner should record it.

| Persona | Job | Must be able to |
|---|---|---|
| **Operator** — support or engineering staff with the admin role | Answer a tenant question from real data without writing | Get and search every business entity; follow ids; see statuses, dates, amounts and places; verify a key's tenant and scope; revoke a key |
| **AI agent** — the opencode assistant | Answer the same questions headlessly | Run the CLI without signing in; search every business entity; never see names, contacts, identity documents or signature evidence |

## 3. Outcomes

**Goals** — an operator answers a data question without database access; every read is authenticated, tenant-scoped,
read-only and audited; the agent investigates without personal data leaving the platform.

**Success metrics** — names only, no targets: invocations by entity, environment and scope; active, expired and
revoked keys; denied calls by reason; investigations that replaced a database query (self-reported).

**Non-goals** — any write; the admin console; cross-tenant queries; relation joins; identity or document contents; a
public API.

**Anti-goals** — a key that can write; an agent that sees identity data or contacts; a key shared across people,
tenants or environments; a read with no trace; a secret in shell history.

## 4. Solution overview

A CLI on the operator's machine, mirroring the API's reads per entity and printing JSON. It authenticates with a
revocable key bound to one existing admin and one tenant; the key is exchanged once per run for a short-lived
read-only admin session, so existing access and tenancy checks still apply. Two scopes: **full**, the records as an
admin sees them, for a human; **search**, de-identified summaries — ids, statuses, amounts, dates and places, without
names, e-mails, phone numbers or photos — for the agent. A key is minted after a one-time human sign-in, expires by
default and is revoked immediately.

Rejected: a static config key (unrevocable, unaudited); a long-lived token as the key (unrevocable); a password per
run (the agent cannot); one scope with names and contacts (the model gets the minimum); a generated API client (heavy,
poor operator experience).

## 5. Scope & constraints

**In scope**

1. A command family per business entity — agents, parties, customers, users, mandates, assignments, listings,
   matches, visits, offers, contracts — with the reads the API actually offers (users: get; parties: search).
2. The API's search filters, paginated by explicit limit and offset.
3. A key bound to one admin, one tenant and one environment; 90-day default expiry; rotation; immediate revocation;
   a `whoami` that proves the key's user, tenant, scope and expiry.
4. Two scopes, full and search; search strips names, e-mails, phone numbers and photo URLs.
5. Read-only, enforced by the server; production refuses a key that is not read-only.
6. JSON on standard output, stable names, no prompt, no pager; a human pretty-print mode.
7. An access log per call — key, user, tenant, entity, filters, result count, outcome, never the body — kept 12
   months.
8. The agent handoff: its search key in the environment and the documented commands.

**Out of scope** — writes; KYC, identifications, payment methods, document contents, downloads and signature
evidence; cross-tenant search; relations; the admin console; a web UI; an MCP server; self-service key management; an
audit viewer.

**Constraints** — the CLI is a new module of this repository, alongside the existing ones, not a script inside
ndopify-server nor a separate product; it reads only through ndopify-server, never a database; one tenant per key; the
operator holds the admin role; English internal CLI, French user surfaces untouched; no new field on API records;
synthetic test data only.

## 6. Experience

UI: no. The "screens" are command surfaces; there is no prototype.

### Flows

- **Mint a key:** the operator signs in once as an admin, creates a key for a tenant and scope, copies it once, stores
  it in the environment; it is never shown again. `whoami` then shows the key's user, tenant, scope and expiry, so it
  can be checked before it is handed to the agent. Rotating means minting a new key and revoking the old one.
- **Investigate as a human:** search with filters, read the JSON, follow ids with `get`, repeat — full scope.
- **Investigate as the agent:** the same commands with the search scope; the agent never holds the full key.
- **Fail clearly:** expired or revoked key, scope violation, tenant mismatch, production key not read-only — each
  stops the call with a plain message and a non-zero exit code.

### Surfaces

| Surface | Purpose | Data shown | Roles | States |
|---|---|---|---|---|
| `search <entity>` | Find records by the API's filters | De-identified summaries (search) or full records (full), as JSON | Operator, agent | rows, empty, denied, expired key |
| `get <entity> <id>` | Read one record | The record as the API returns it, minus what search strips | Operator, agent | found, not found, denied, expired key |
| `whoami` | Check the credential in use | User, tenant, scope, expiry | Operator, agent | valid, expired, revoked |
| `key` (mint, revoke, list) | Manage the credential, after a human sign-in | Label, tenant, scope, expiry, state — never the secret again | Operator | created, revoked, expired |

### Content & language

English commands and messages, an internal staff tool; JSON names as the API's. No colour when output is not a
terminal. A denied call names the rule that refused it (scope, tenant, environment) and never echoes the key. Errors
are one line to standard error.

## 7. Roles, data & permissions

- **Operator (full):** every business entity in the key's tenant, as an admin reads it today; no writes; identity
  documents and signature evidence unreachable.
- **Agent (search):** the same entities without names, e-mails, phone numbers or photo URLs; no user e-mail; no
  identity entity; numeric ids remain, so relations can be followed without identifying anyone.
- **Key identity:** a key is a credential of an existing admin user, never a separate service account; it inherits
  that user's membership, role and tenant, and demoting or removing the user invalidates the key.
- **Data subjects:** no new field is collected; their data reaches the model only de-identified.
- **Tenant:** a key names one tenant; another is refused; no read crosses tenants.
- **Retention:** every call is logged without content for 12 months; keys expire after 90 days; a revoked key fails
  on the next call.
- **Sample data:** none — the tool reads real records; tests use synthetic data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| A full key leaks | A tenant's records are readable | Expiry, revocation, server-side read-only, per-person and per-tenant keys, secret only in the environment |
| The agent is given the full key | Personal data reaches the model | It carries only a search key; the server enforces the scope; the log shows which scope read what |
| The model is a new recipient | A compliance gap | Search strips personal data; a provider-register entry is required before the agent scope ships |
| No provider register exists | The recipient cannot be recorded | Open item for the product/privacy owner (PRIV-12/15); the de-identified scope keeps v1 within the rules |
| De-identified ids are re-identifiable | Pseudonymity, not anonymity | Accepted: a human identifies; the model cannot act (no writes) |
| Pagination becomes an export | Bulk extraction | Caps and audit; the tool is for investigations |

Assumptions: the platform keeps an admin role with read access across a tenant (it does today); an expiring, revocable
key is an acceptable long-lived credential.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | Read-only, enforced by the server | Investigations need no writes; defense in depth | Write access; restricting only the CLI |
| 2 | A key is a credential of one existing admin in one tenant — no service account — minted after a one-time human sign-in | The agent never signs in; tenancy stays in the token; no identity to invent | Static config key; long-lived token; password per run; a shared service account |
| 3 | Two scopes: full for humans, search for the agent | The model receives the minimum | One scope; entity allow-list; human-only |
| 4 | 90-day expiry and immediate revocation | Credential hygiene | No expiry |
| 5 | Per-entity reads only | The API answers; the shell composes | Join command; query language |
| 6 | No Heroku coupling; base URL and key from the environment | Portable and testable | Running inside the dyno |
| 7 | A permanent tool, distinct from the admin console | Different purpose and audience | A stopgap folded into the console |
| 8 | English CLI, French user surfaces untouched | Internal staff tool | A French CLI |
| 9 | Access log kept 12 months, never the content | PRIV-8 and PRIV-3 | No log |
| 10 | Identity, evidence and file contents excluded | PRIV-4 and PRIV-7 | Read-only exposure |
| 11 | A `whoami` command runs with the key and names its user, tenant, scope and expiry | The operator checks a credential before handing it to the agent | Proving a key only by reading tenant data |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | `PRODUCT.md` does not define the operator persona | Product | No |
| 2 | No provider register exists; the model as a recipient cannot be recorded yet | Product / privacy | No — before the agent scope ships |
| 3 | The story and epic are not filed | Product | No |
| 4 | Key minting and revocation need a home until the admin console exists | Product / engineering | No — the plan decides |

## 10. Glossary

| Term | Meaning |
|---|---|
| **Operator** | Staff with the admin role who investigates a tenant's data read-only |
| **API key** | A revocable secret bound to one operator, tenant and environment, exchanged for a short read-only session |
| **Scope** | A key's read breadth: full (a human) or search (de-identified, for the agent) |
| **Investigation** | A read-only series of searches and reads answering a question about a tenant's data |

## 11. Handoff to design

- **Story:** not filed yet · PRD-002
- **Module(s):** a new CLI module in this repository, under `modules/` like the others (its name, packaging and
  dependencies are the plan's); `ndopify-server` for key exchange, scope enforcement and the access log;
  `ndopify-dto` if the key contracts are shared
- **Prototype directory:** N/A — UI: no
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** the command surfaces and flows in §6; no visual design
- **Sample data:** synthetic only
- **Design constraints:** no visual surface, so `DESIGN.md` does not apply; output follows the API's records
