# Operator investigation CLI

**PRD:** PRD-002 · **Status:** ready
**UI:** no
**Created:** 2026-12-07
**Sources:** `PRODUCT.md` · grooming conversation of 2026-12-07 (no issue filed) · `privacy-principles.md`

## 1. Problem & why now

Support and engineering answer tenant questions — why a mandate stopped, whether an offer expired, which listings got
no visit — by opening the production database. That is slow, outside the API's tenant and role rules, unaudited, and
easily pasted into a chat. The admin console is not built.

This PRD gives staff a read-only CLI authenticated by a revocable key. Without it, database access stays the unscoped,
unaudited workaround. Agent access is a later increment, not this PRD.

## 2. Users & jobs

`PRODUCT.md` defines no operator persona; this PRD introduces one, and the product document's owner should record it.

| Persona | Job | Must be able to |
|---|---|---|
| **Operator** — support or engineering staff with the admin role | Answer a tenant question from real data without writing | Get and search every business entity; follow ids; see statuses, dates, amounts and places; verify a key's tenant, scope and expiry; revoke a key |

## 3. Outcomes

**Goals** — an operator answers a data question without database access; every read is authenticated, tenant-scoped,
read-only and audited.

**Success metrics** — names only, no targets: invocations by entity and environment; active, expired and revoked
keys; denied calls by reason; investigations that replaced a database query (self-reported).

**Non-goals** — any write; agent access; the admin console; cross-tenant queries; relation joins; identity or
document contents; a public API.

> **Agent access (2026-12-07):** the operator's own coding agent may drive the read-only CLI (data flow (a), story
> #618); the product's AI assistant remains a non-goal.

**Anti-goals** — a key that can write or read identity evidence; a key shared across people, tenants or environments;
a read with no trace; a secret in shell history.

## 4. Solution overview

A CLI on the operator's machine, mirroring the API's reads per entity and printing JSON. It authenticates with a
revocable key bound to one existing admin and one tenant; the key is exchanged once per run for a short-lived
read-only admin session, so existing access and tenancy checks still apply. The key is read-only: it reaches no write,
and identity documents and signature evidence stay unreachable. A key is minted after a one-time human sign-in,
expires by default and is revoked immediately. v1 is operator-only.

Rejected: a static config key (unrevocable, unaudited); a long-lived token as the key (unrevocable); a password per
run (the CLI would need interactive credentials); a generated API client (heavy, poor operator experience).

## 5. Scope & constraints

**In scope**

1. A command family per business entity — agents, parties, customers, users, mandates, assignments, listings,
   matches, visits, offers, contracts — with the reads the API actually offers (users: get; parties: search).
2. The API's search filters, paginated by explicit limit and offset.
3. A key bound to one admin, one tenant and one environment; 90-day default expiry; rotation; immediate revocation;
   a `whoami` that proves the key's user, tenant, scope and expiry.
4. Read-only, enforced by the server; production refuses a key that is not read-only.
5. JSON on standard output, stable names, no prompt, no pager; a human pretty-print mode.
6. An access log per call — key, user, tenant, entity, filters, result count, outcome, never the body — kept 12
   months.

**Out of scope** — writes; agent access for the product's AI assistant (the operator's own coding agent is covered by
the note in §3); KYC, identifications, payment methods, document contents,
downloads and signature evidence; cross-tenant search; relations; the admin console; a web UI; an MCP server;
self-service key management; an audit viewer.

**Constraints** — the CLI is a new module of this repository, alongside the existing ones, not a script inside
ndopify-server nor a separate product; it reads only through ndopify-server, never a database; one tenant per key; the
operator holds the admin role; English internal CLI, French user surfaces untouched; no new field on API records;
synthetic test data only.

## 6. Experience

UI: no. The "screens" are command surfaces; there is no prototype.

### Flows

- **Mint a key:** the operator signs in once as an admin, creates a key for a tenant, copies it once, stores it in the
  environment; it is never shown again. `whoami` then shows the key's user, tenant, scope and expiry, so it can be
  checked before use. Rotating means minting a new key and revoking the old one.
- **Investigate:** search with filters, read the JSON, follow ids with `get`, repeat.
- **Fail clearly:** expired or revoked key, tenant mismatch, production key not read-only — each stops the call with a
  plain message and a non-zero exit code.

### Surfaces

| Surface | Purpose | Data shown | Roles | States |
|---|---|---|---|---|
| `search <entity>` | Find records by the API's filters | Full records, as JSON | Operator | rows, empty, denied, expired key |
| `get <entity> <id>` | Read one record | The record as the API returns it | Operator | found, not found, denied, expired key |
| `whoami` | Check the credential in use | User, tenant, scope, expiry | Operator | valid, expired, revoked |
| `key` (mint, revoke, list) | Manage the credential, after a human sign-in | Label, tenant, scope, expiry, state — never the secret again | Operator | created, revoked, expired |

### Content & language

English commands and messages, an internal staff tool; JSON names as the API's. No colour when output is not a
terminal. A denied call names the rule that refused it (tenant, environment or key state) and never echoes the key.
Errors are one line to standard error.

## 7. Roles, data & permissions

- **Operator (read-only):** every business entity in the key's tenant, as an admin reads it today; no writes; identity
  documents and signature evidence unreachable.
- **Key identity:** a key is a credential of an existing admin user, never a separate service account; it inherits
  that user's membership, role and tenant, and demoting or removing the user invalidates the key.
- **Data subjects:** no new field is collected; the operator reads it as the designated admin role, and there is no
  third-party recipient.
- **Tenant:** a key names one tenant; another is refused; no read crosses tenants.
- **Retention:** every call is logged without content for 12 months; keys expire after 90 days; a revoked key fails
  on the next call.
- **Sample data:** none — the tool reads real records; tests use synthetic data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| A key leaks | A tenant's records are readable | Expiry, revocation, server-side read-only, per-person and per-tenant keys, secret only in the environment |
| An operator reads personal data | Names and contacts are exposed to staff | The admin role already allows that read; every call is logged without content; identity documents and signature evidence are excluded |
| Pagination becomes an export | Bulk extraction | Caps and audit; the tool is for investigations |

Assumptions: the platform keeps an admin role with read access across a tenant (it does today); an expiring, revocable
key is an acceptable long-lived credential.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | Read-only, enforced by the server | Investigations need no writes; defense in depth | Write access; restricting only the CLI |
| 2 | A key is a credential of one existing admin in one tenant — no service account — minted after a one-time human sign-in | Reads never ask for a password or code; minting is the one human step; tenancy stays in the token | Static config key; long-lived token; password per run; a shared service account |
| 3 | One read-only scope for operators; agent access is deferred | v1 is operator-only; no de-identified output to design or protect yet; the product's AI assistant is deferred; the operator's own coding agent is covered by the §3 note (story #618) | Two scopes now; a de-identified agent scope |
| 4 | 90-day expiry and immediate revocation | Credential hygiene | No expiry |
| 5 | Per-entity reads only | The API answers; the shell composes | Join command; query language |
| 6 | No Heroku coupling; base URL and key from the environment | Portable and testable | Running inside the dyno |
| 7 | A permanent tool, distinct from the admin console | Different purpose and audience | A stopgap folded into the console |
| 8 | English CLI, French user surfaces untouched | Internal staff tool | A French CLI |
| 9 | Access log kept 12 months, never the content | PRIV-8 and PRIV-3 | No log |
| 10 | Identity, evidence and file contents excluded | PRIV-4 and PRIV-7 | Read-only exposure |
| 11 | A `whoami` command runs with the key and names its user, tenant, scope and expiry | The operator checks a credential before use | Proving a key only by reading tenant data |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | `PRODUCT.md` does not define the operator persona | Product | No |
| 2 | The story and epic are not filed | Product | No |
| 3 | Key minting and revocation need a home until the admin console exists | Product / engineering | No — the plan decides |

## 10. Glossary

| Term | Meaning |
|---|---|
| **Operator** | Staff with the admin role who investigates a tenant's data read-only |
| **API key** | A revocable secret bound to one operator, tenant and environment, exchanged for a short read-only session |
| **Scope** | What a key may do: read-only in v1 |
| **Investigation** | A read-only series of searches and reads answering a question about a tenant's data |

## 11. Handoff to design

- **Story:** #609 · PRD-002
- **Module(s):** a new CLI module in this repository, under `modules/` like the others (its name, packaging and
  dependencies are the plan's); `ndopify-server` for key exchange, read-only enforcement and the access log;
  `ndopify-dto` if the key contracts are shared
- **Prototype directory:** N/A — UI: no
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** the command surfaces and flows in §6; no visual design
- **Sample data:** synthetic only
- **Design constraints:** no visual surface, so `DESIGN.md` does not apply; output follows the API's records
