# ndopify-mono

Maven monorepo for Ndopify — a multi-tenant platform for renting and selling property: agents and their KYC
verification, mandates (customers searching for a property or offering one, for rent or for sale) dispatched to agents,
the listings those mandates produce, the matching of listings to searches (an agent's own inventory first, then the
other agents' published listings: co-brokerage), customer visits, offers and contracts signed online, and mobile-money
integrations across Africa.

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/_main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/_main.yml)
[![pr](https://github.com/wutsi/ndopify-mono/actions/workflows/_pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/_pr.yml)

## Project Status

Early-stage. Nine modules exist today — there is no SDK, admin console or tracking-server module (yet).

## Modules

| Module                                                     | Description                                                                                                                                                                                                                                                                                                                                                                        |
|------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| [ndopify-dto](modules/ndopify-dto)                         | Shared request/response DTOs and contracts — no business logic                                                                                                                                                                                                                                                                                                                     |
| [ndopify-mail](modules/ndopify-mail)                       | Library of the e-mail templates, their renderer and the SMTP sender, shared by the server and the sandbox                                                                                                                                                                                                                                                                          |
| [ndopify-server](modules/ndopify-server)                   | REST API backend (Spring Boot): agents and KYC, mandates and dispatch, contracts and e-signature, listings, matching, visits, offers, the Telegram bot and mobile money                                                                                                                                                                                                                                      |
| [ndopify-partner-central](modules/ndopify-partner-central) | Agent-facing web app (Spring Boot + Thymeleaf, French): sign-up, e-mail OTP sign-in, KYC, mandate offers and follow-up, listings, matched properties (co-brokerage ones open the other agent's listing read-only), their visits (confirm, check in/out, no-show), the other agents' visits of their own listings, offers up to the closing, *Ma performance*, the Telegram connection, plus the public *Trouver un bien* and *Proposer un bien* wizards |
| [ndopify-esignature](modules/ndopify-esignature)           | Signer-facing contract and offer pages (Spring Boot + Thymeleaf, French): e-mail OTP sign-in, read and sign a contract, sign, approve or refuse an offer, plus the public verify pages of the signatures' QR codes                                                                                                                                                                                                             |
| [ndopify-web](modules/ndopify-web)                         | Public marketing site (Spring Boot + Thymeleaf, French): tenant pages, a published listing's public page, the match-proposal page and its answer, the customer's visit page, the mandate's e-mail confirmation page, plus links to Partner Central's public wizards                                                                                                                                                                                   |
| [ndopify-web-core](modules/ndopify-web-core)               | Library of the infrastructure shared by the three web apps: tenant resolution and formatting, access-token cookie and JWT decoding, REST interceptors and the tenant client                                                                                                                                                                                                        |
| [ndopify-cli](modules/ndopify-cli)                         | Operator investigation CLI (Kotlin, no Spring): configuration check, `whoami`, operator keys (`key`), read-only `search` and `get` of a tenant's records; installed with one command, packaged as an executable jar                                                                                                                                                                                      |
| [ndopify-sandbox](modules/ndopify-sandbox)                 | Local, never-deployed mock of the server for demos and acceptance checks: the web apps run against it unchanged, with sandbox personas and a local inbox                                                                                                                                                                                                                           |

### Module Dependency

```
ndopify-dto, ndopify-mail  →  ndopify-server
ndopify-dto, ndopify-mail  →  ndopify-sandbox   (never a dependency of another module)
ndopify-dto  →  ndopify-web-core
ndopify-dto, ndopify-web-core  →  ndopify-partner-central  ──(REST, runtime)──▶  ndopify-server
ndopify-dto, ndopify-web-core  →  ndopify-esignature       ──(REST, runtime)──▶  ndopify-server
ndopify-dto, ndopify-web-core  →  ndopify-web              ──(REST, runtime)──▶  ndopify-server
```

`ndopify-partner-central`, `ndopify-esignature` and `ndopify-web` depend on `ndopify-dto` and `ndopify-web-core` at
build time and call `ndopify-server` over HTTP at runtime (`ndopify.server.api.base-url`); none has a database of its
own, nor depends on another web app.

## Technologies

- **Language**: Kotlin, JDK 25
- **Framework**: Spring Boot (Web, Data JPA, Security, Cache, Validation, Actuator), Thymeleaf (partner central,
  e-signature, web)
- **AI**: Spring AI, with two `ChatClient`s: a vision client (OpenAI-compatible, for the KYC documents and listing
  pictures) and a text client (DeepSeek, for text-only prompts). Both currently point at DeepSeek's API
  (`deepseek-flash`) and read `DEEPSEEK_API_KEY`
- **Database**: MySQL, with Flyway for versioned schema migrations
- **API docs**: SpringDoc OpenAPI / Swagger UI
- **Build**: Maven
- **Code quality**: ktlint (formatting), JaCoCo (coverage gate)

## Architecture Overview

`ndopify-server` is organized by business domain under `com.wutsi.ndopify.<domain>.server`, each following the same
layering (`endpoint` → `service` → `dao` → `domain`, plus `mapper` for entity/DTO conversion):

- **refdata** — shared reference data: `Tenant`, `Location` (imported from GeoNames), `Application`, `Role`.
- **security** — global `User` accounts with a `Membership` of each tenant (party, roles per application), JWT
  issuance, operator API keys, and pluggable authentication (`PasswordAuthenticator`, `OtpAuthenticator` for e-mailed
  one-time codes).
- **party** — parties, identifications (with uploaded images), KYC cases/verifications, and payment methods. KYC
  cases are verified through pluggable `KycCaseVerifier` strategies (identification, selfie, mobile money); data is
  extracted from the identity-document and selfie images by a vision LLM (`KycInfoExtractor`).
- **agent** — mobile-money agents: create, update, get and search, plus a welcome e-mail on registration.
- **customer** — the people behind the mandates: buyers (or renters) looking for a property, owners offering one.
- **mandate** — a customer's mandate: a `SEARCH` (a buyer's or renter's request) or a `LISTING` (an owner's property), for
  rent or for sale.
  Offered by `MandateDispatcher` to the best-scoring agent of its city, then followed by that agent up to its
  contract's signature and its closing. Its e-mails (offer, assignment, approval) have a template per mandate type.
- **contract** — contracts to be signed by their parties on ndopify-esignature: a mandate's contract is generated
  from its type's template (search or listing mandate, for rent or for sale), and the last required signature makes it
  `SIGNED`, with a signed PDF whose QR codes open the signatures' verify page.
- **listing** — the property a `LISTING` mandate offers, checked on site by its agent: checklist and photos,
  asynchronous verification, LLM-generated title/summary/description and hero image, then a public page; closed when
  its mandate closes.
- **match** — the listings that match an agent's `APPROVED` `SEARCH` mandates: its own inventory, or, when that has
  no viable match, the other agents' published listings of the same city and type (co-brokerage: the two agents are
  put in touch by e-mail). Scored, notified to the agent, proposed to the customer, then accepted or rejected by the
  customer and expired if unanswered.
- **visit** — a customer's on-site or video visit of a matched listing: requested, scheduled with a code, checked in
  and out, no-show or cancelled, then rated; reminded and expired by scheduled jobs. A visit still requested or
  confirmed is cancelled when its search or listing mandate closes. On a co-brokerage listing, the listing's agent
  follows the other agent's confirmed visits read-only (and is e-mailed about them), without the customer's details.
- **offer** — a buyer's offer on a published listing, made by the buyer's agent: signed by the buyer, transmitted to the
  owner, then approved or refused. An accepted offer puts both mandates under offer, until the closing or a
  fall-through.
- **onboarding** — the Telegram conversations of a linked agent: onboarding a listing mandate held outside Ndopify,
  then capturing its draft listing's photos and GPS position.
- **stats** — read-only figures of an agent, a listing and a mandate.
- **error** — shared exception types and a global error handler.

A non-domain **`platform`** package holds shared infrastructure: the mobile-money gateway integration
(`platform.momo`: MTN's API; Orange numbers are recognised, with no API call), file storage (`platform.storage`, local or S3), the e-mails' image sizes and address
verification (`platform.mail`; the templates and the sender are in `ndopify-mail`), request logging
(`platform.logger`), tenant resolution (`platform.tenant`), the Spring AI clients (`platform.ai`),
the Telegram bot (`platform.telegram`), images, PDFs and QR codes (`platform.image`, `platform.pdf`, `platform.qrcode`)
and operational endpoints, off in prod (`platform.endpoint`).

Tenancy is request/token-scoped via the `X-Tenant-ID` header and a `tenantId` JWT claim, and enforced by Hibernate's
`@TenantId` on the tenant-scoped entities (party, agent, customer, mandate, assignment, contract, listing, match,
visit, offer, onboarding draft, membership, API key and their children) — every query against them is filtered automatically. Reference data (`refdata`) and users /
credentials are global.

See [AGENTS.md](AGENTS.md) for detailed build/test commands and architecture notes for AI-assisted development.

## Getting Started

Requirements: JDK 25, Maven 3.9+, MySQL 8+ (local `root` user with no password). For OTP sign-in e-mails, a local
SMTP catcher such as [Mailpit](https://mailpit.axllent.org/) on `localhost:1025`. For the LLM calls, an optional
`DEEPSEEK_API_KEY` (both clients currently use DeepSeek); the app boots without it and the AI features fail when
called. `TELEGRAM_TOKEN` and `TELEGRAM_BOT_USERNAME` are **required**: the server doesn't start without them (see
[CONTRIBUTING.md](CONTRIBUTING.md#environment-variables)).

```bash
# Build the whole monorepo
mvn install -Dheadless=true

# Run the server (starts on port 8080, Swagger UI at /api.html)
cd modules/ndopify-server
mvn spring-boot:run
```

First-time local setup requires importing reference data:

```bash
curl "http://localhost:8080/v1/locations/import?country=<ISO-country-code>"
```

Run the partner central (starts on port 8081, expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-partner-central
mvn spring-boot:run
```

Run the e-signature portal (starts on port 8083, also expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-esignature
mvn spring-boot:run
```

Run the public website (starts on port 8082, also expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-web
mvn spring-boot:run
```

Each web app resolves its tenant from the URL you browse to: the tenant's `partnerCentralUrl` /
`publicPortalUrl` / `eSignaturePortalUrl` must match it (e.g. `http://localhost:8081` / `http://localhost:8082` /
`http://localhost:8083`), as the local seed data does.

Full local setup — database, Mailpit, the agent runtime and API keys — is in [CONTRIBUTING.md](CONTRIBUTING.md).

## How we build

Every change is a story on the project board, taken from its PRD to Done by nine agents. You talk to `bir`,
which dispatches `product`, `designer`, `analyst`, `developer`, `reviewer`, `deployer`, `tester` and `investigator`; the
`bir-*` skills run the same steps from a plain session. Their definitions are the
[bir](https://github.com/wutsi/bir) kit, installed per machine, and their models in [`opencode.jsonc`](opencode.jsonc) and the profile.

The `designer` builds prototypes with three design skills — journey, visual language, critique — installed in the AI
environment and not vendored here; [CONTRIBUTING.md](CONTRIBUTING.md#agent-runtime) has the install.

See [docs/agentic-workflow.md](docs/agentic-workflow.md) for the board and the agents' models, and
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md) for the review loop.

## License

This project is licensed under the MIT License - see the [LICENSE.md](LICENSE.md) file for details.
