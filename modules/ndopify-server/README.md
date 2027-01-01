# ndopify-server

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-server-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-server-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-server-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-server-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-server-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-server-jacoco.svg)

REST API backend for Ndopify — a multi-tenant rental platform: mobile-money agents and their KYC verification,
customers' property-search and property-listing mandates and their dispatch to agents, the listings those mandates
produce, the matching of listings to searches, customer visits, contracts and their e-signature, party /
identification records, payment methods, and mobile-money payment integrations across Africa.

Built with Kotlin + Spring Boot. Depends on [ndopify-dto](../ndopify-dto) for shared request/response contracts, and
on [ndopify-mail](../ndopify-mail) for its e-mails.

## Domains

Code is organized by business domain under `com.wutsi.ndopify.<domain>.server`, each following the same layering
(`endpoint` → `service` → `dao` → `domain`, plus `mapper` for entity/DTO conversion):

| Domain       | Responsibility                                                                                    |
|--------------|-----------------------------------------------------------------------------------------------------|
| **refdata**  | Shared reference data: `Tenant`, `Location` (imported from GeoNames), `Application`, `Role`. Global, not tenant-scoped. |
| **security** | `User` (a global identity, e-mail unique), its `Membership` of each tenant (party, roles per `Application`), credentials (`AuthFactor`), JWT issuance (`AccessTokenService`), pluggable authentication (`PasswordAuthenticator`, `OtpAuthenticator`) selected by `AuthenticatorProvider`, and read-only API keys exchanged for a token (`ApiKeyExchangeService`). One-time codes are issued by `OtpService` and e-mailed by `OtpMailet`. Users are global; memberships are tenant-scoped. |
| **party**    | Parties, identifications (with uploaded images), KYC cases/verifications, and payment methods. KYC cases are verified offline (`KycJobs`) via pluggable `KycCaseVerifier` strategies (`KycCaseVerifierIdentification`, `KycCaseVerifierSelfie`, `KycCaseVerifierMoMo`) selected by `KycCaseVerifierProvider`. Identity-document data is extracted by an LLM via Spring AI (`KycInfoExtractorIdentification`). Tenant-scoped. |
| **agent**    | Mobile-money agents. Sends a welcome e-mail (`WelcomeMailet`) when a tenant has a `partnerCentralUrl`, and links an agent to its Telegram chat (`AgentTelegramService`). Tenant-scoped, except the Telegram links. |
| **customer** | The people behind the mandates — tenants searching for a property and owners offering one — linked to a party (`CustomerService.findOrCreate`). Tenant-scoped. |
| **mandate**  | A customer's SEARCH or LISTING mandate and its lifecycle (pending confirmation, from a public form → pending assignment, or manual assignment without an agent for too long → assigned → pending approval → approved → under offer → closed / cancelled). `MandateDispatcher` offers each new mandate, exclusively and for a limited time, to its best-scoring agent (`Assignment`); `MandateJobs` expires and re-dispatches assignments, and cancels the mandates never confirmed. `MandateDocumentJobs` has an LLM read the mandate's documents. Access: an admin or the mandate's agent; the agent it's offered to may read it. Tenant-scoped. |
| **contract** | Contracts to be signed by their parties, numbered per tenant (`ContractNumberGenerator`). A request for signature gives the signers an `e-signature` membership and e-mails them a link to [ndopify-esignature](../ndopify-esignature); the last required signature makes the contract `SIGNED`. `ContractJobs` expires them, renews those with auto-renewal, sends the renewal reminders and generates the signed PDFs that are missing. Access: an admin or one of the contract's parties; only the party itself can sign. Tenant-scoped. |
| **listing**  | The property a LISTING mandate offers, checked on site by its agent: a checklist of sections and photos, asynchronous verification triggered on request (`ListingEventListener`), then LLM-generated content, hero image and public URL (`ListingPublisherService`, with `ListingJobs` catching up). Public search for PUBLISHED listings, public get for PUBLISHED, SOLD and RENTED ones; changes for an admin or the listing's agent. Tenant-scoped. |
| **match**    | The listings of an agent's inventory, or else of the other agents' (co-brokerage), that match its APPROVED SEARCH mandates (`Matcher`, `MatchService`): scored, notified to the agent (`MatchJobs.notifyAgents`), proposed to the customer, then accepted or rejected by the customer, and expired if unanswered (`MatchJobs.expire`). Tenant-scoped. |
| **visit**    | A customer's ON_SITE or VIDEO visit of a matched listing: requested on a slot, scheduled with a 4-digit code by the agent, checked in / out, marked no-show or cancelled, then rated. `VisitJobs` expires, reminds, marks no-shows and cancels the visits of ended mandates. Tenant-scoped. |
| **offer**    | The purchase or rental offer an agent drafts from an ACCEPTED match: sent to the buyer to sign, transmitted to the owner to approve or refuse, then closed or fallen through. `OfferJobs` expires them, retries their e-mails and generates the missing final PDFs. Tenant-scoped. |
| **onboarding** | The Telegram conversation in which a KYC-verified agent creates a LISTING mandate and its listing, adds photos or the position, and lists its open mandates. No REST endpoint. `OnboardingJobs` purges the abandoned drafts. Tenant-scoped. |
| **stats**    | Read models over the other domains: agent, listing and mandate statistics (`/v1/agents/{id}/stats`, `/v1/listings/stats`, `/v1/mandates/stats`). |
| **error**    | Shared exception types (`WutsiException` subclasses) and a global `ControllerErrorHandler`. |

Tenant-scoped entities are filtered by Hibernate's `@TenantId`. E-mails are sent asynchronously, after the commit
of the transaction that triggered them (`<domain>/server/event/` + `<domain>/server/mail/`), and scheduled jobs live
in `<domain>/server/job/`.

A non-domain **`platform`** package holds infrastructure shared across domains:

- `platform.momo` — mobile-money gateway integration (`MoMoGateway`, `MoMoGatewayProvider`); only the MTN
  implementation (`momo.mtn`) is wired up today.
- `platform.storage` — file storage abstraction (`StorageService`, `StorageServiceProvider`) with `local` (disk +
  servlet) and `s3` implementations, selected via `ndopify.storage.default-type`.
- `platform.mail` — the e-mails' image sizes (`MailImages`) and the address verification. Sending (`MailService`,
  `MailBodyResolver`) and the templates are in [ndopify-mail](../ndopify-mail).
- `platform.tenant` — the current tenant (`TenantContext`, `TenantIdentifierResolver`) that feeds Hibernate's
  multi-tenancy; `security`'s `TenantContextFilter` sets it on each request.
- `platform.logger` — structured key-value request logging (`KVLogger`, `KVLoggerFilter`).
- `platform.ai` — the Spring AI `ChatClient`s (`ChatClients.VISION` for images, `TEXT` for text) and their cached
  health indicators.
- `platform.endpoint` — `@OpsEndpoint`, for operational endpoints (ex: dispatching a mandate by hand), only mapped
  when `ndopify.endpoints.ops` is `true` (off in prod), and admin-only (an `admin-console` token with the `admin`
  role).
- `platform.telegram` — the Telegram bot: client, polling and webhook transports, command and callback dispatch.
- `platform.image`, `platform.pdf`, `platform.qrcode` — image variants, resizing and watermarked previews, PDF
  rendering, QR codes.

The Spring `@Configuration` classes wiring them are in `config/platform/`.

See the root [ARCHITECTURE.md](../../ARCHITECTURE.md) for the architecture, [AGENTS.md](../../AGENTS.md) for the
rules, and this module's [AGENTS.md](AGENTS.md#multi-tenancy) for the tenancy model in detail.

## API Documentation

The REST API is documented with SpringDoc OpenAPI — refer to Swagger rather than to this README for endpoints,
parameters and payloads. With the server running locally:

- **Swagger UI**: <http://localhost:8080/api.html>. The API is split into groups — *Agent API*, *Contract API*,
  *Customer API*, *Listings API*, *Mandates API*, *Match API*, *Party API*, *RefData API*, *Security API*,
  *Visit API* — picked from the "Select a definition" list at the top right.
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs/<group>`, with `<group>` one of `agent`, `contract`,
  `customer`, `listings`, `mandates`, `match`, `party`, `refdata`, `security`, `visit` (e.g. to import into
  Postman or generate a client).

Groups are configured under `springdoc.group-configs` in `src/main/resources/application.yml`: an endpoint only
appears in Swagger UI if its path matches one of a group's `paths-to-match`, so add new paths there. `/v1/offers`,
`/v1/otp`, `/v1/api-keys` and `/v1/mandate-documents` aren't in a configured group yet and therefore don't appear in
Swagger UI (they are in `http://localhost:8080/v3/api-docs`).

`OpenApiRoutesTest` pins every route in `src/test/resources/openapi/routes.txt`: after a route change, run it with
`-Dopenapi.routes.write=true` to rewrite the file.

## Environment Setup

Required for local development:

- JDK 25, Maven 3.9+
- MySQL 8+, with the `root` user having **no password** (matches the default `application.yml` datasource),
  and an existing `ndopify` database (see [CONTRIBUTING.md](../../CONTRIBUTING.md#prerequisites))
- `TELEGRAM_TOKEN` (a dev bot's token) and `TELEGRAM_BOT_USERNAME` (its public username): no default, the server
  doesn't start without them
- The LOCAL and TEST databases seed the operator admin `admin@ndopify.com` with the bootstrap password `admin`; it is
  test-only, and the operator rotates the TEST password once their key exists (PRD-002).

No RabbitMQ or messaging broker is wired up today. E-mails (agent welcome, OTP codes, KYC status, mandate
confirmations and assignments, contracts to sign, signed and renewed, listings published or sent back, match alerts and
proposals, visit and offer lifecycles, Telegram links) go to the SMTP server configured under `spring.mail` —
`localhost:1025` by default, e.g. [Mailpit](https://mailpit.axllent.org/). On TEST, e-mail addressed to the QA domain
goes to the hosted Mailpit's HTTP send API instead while every other recipient stays on SMTP (see *E-mail delivery on
TEST (Mailpit)*).
The LLM calls use `DEEPSEEK_API_KEY`: the vision client (`spring.ai.openai`, OpenAI-compatible: KYC documents,
listing pictures) and the text client (`spring.ai.deepseek`) both currently point at DeepSeek (`deepseek-flash`).
It is optional locally — the app boots without it and the AI features fail when called — and the `test` and `prod`
profiles require it.
MTN Mobile Money credentials (`ndopify.mobile-money.mtn.*`) default to dummy sandbox placeholders and don't need to
be set for local dev unless exercising real MTN calls. Local file storage defaults to `~/ndopify`
(`ndopify.storage.local.directory`); S3 is only used when `ndopify.storage.default-type` is set to `s3`.

The deployed profiles (`test`, `prod`) also read `DB_URL`, `DB_USER`, `DB_PASSWORD`, `SMTP_HOST`, `SMTP_PORT`,
`SMTP_USER`, `SMTP_PASSWORD`, `JWT_SECRET`, `SERVER_URL`, `TELEGRAM_WEBHOOK_SECRET`, `IMAGE_KIT_ENDPOINT_URL`,
`MTN_COLLECTION_SUBSCRIPTION_KEY` and the AWS credentials (`AWS_ACCESS_KEY`, `AWS_SECRET_KEY`); `test` adds
`QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` (see *QA persona sign-in on TEST*) and
`MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` (no default: missing one prevents startup; see *E-mail
delivery on TEST (Mailpit)*); `prod` adds `MTN_COLLECTION_USER_ID` and `MTN_COLLECTION_API_KEY`.

## Running the Server

```bash
mvn spring-boot:run          # starts on port 8080, Swagger UI at /api.html
```

First-time local setup requires importing the locations (see `LocationEndpoints`):

```bash
curl "http://localhost:8080/v1/locations/import?country=<ISO-country-code>"
```

## E-mail delivery on TEST (Mailpit)

TEST only: `ndopify.mail.mailpit.enabled` is off by default (`false`) and only TEST sets it `true`; every other
environment, local development, PROD, the sandbox and the test suite keep SMTP as their only transport. On TEST, an
e-mail whose recipient's domain part is the QA domain (`QA_EMAIL_DOMAIN`, the QA personas' domain, matched
case-insensitively) is posted to `POST <MAILPIT_SERVER_URL>/api/v1/send` with basic authentication of `MAILPIT_USER`
and `MAILPIT_PASSWORD`, and never over SMTP; every other recipient goes over SMTP as today, with TEST's `spring.mail`
settings, `SMTP_*` secrets and SMTP health check unchanged.

The hosted Mailpit stores QA-domain messages in an inbox that holds QA-domain mail only and relays nothing, readable
through `GET /api/v1/search`, `GET /api/v1/message/{id}` or its inbox page. The TEST deployment sets `QA_EMAIL_DOMAIN`
and the three `MAILPIT_*` values on `ndopify-server-test` from GitHub secrets — never in the repository, logs, issues
or evidence — and `application-test.yml` maps them with no default, so the server fails the startup when the routing
is on and a value is missing.

Every QA-domain message keeps its sender address and display name, recipient, subject, `Content-Language`, HTML body
and attachments; a QA-domain visit e-mail loses its iCalendar part because Mailpit's HTTP send API has no calendar
field (SMTP copies keep it). A Mailpit outage or rejection is logged without credentials and never fails the action:
one attempt, no retry, no SMTP fallback.

## QA persona sign-in on TEST

TEST only, off by default (`ndopify.qa.sign-in.enabled: false`); the TEST deployment sets `QA_SIGN_IN_ENABLED=true`
and the two secrets `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN`. The server refuses to start when the feature is enabled
without either. The TEST migrations `db/migration/test/V65_0__qa-personas.sql`,
`db/migration/test/V66_0__qa-contract-party.sql`, `db/migration/test/V67_0__qa-buyer.sql` and
`db/migration/test/V68_0__qa-second-agent.sql` create the six fixed QA personas — the four Agents `busy-agent`
(verified, one of the two verified Agents of *Ville Test Occupée*), `second-agent` (Claire Partagée (fictif),
verified, the second verified Agent of *Ville Test Occupée*), `new-agent` (verified and owning nothing, alone in *Ville
Test Nouvelle*) and `rejected-agent` (KYC rejected, in *Ville Test Occupée*) with Partner Central access only, plus the
two Customers `contract-party` (Marc Locataire (fictif)) and `buyer` (Awa Acheteur (fictif), the Buyer and Renter of
the checks' deals) with E-signature access only, no role and their addresses already in the confirmed-address store —
with addresses `<persona key>@<QA_EMAIL_DOMAIN>` and invented French names. The TEST profile lists the six account
personas and `visitor`, who needs no account; LOCAL and PROD create no QA persona.

`POST /v1/qa/sign-in` takes the `X-QA-Secret` header, the `X-Tenant-ID` header and the body `{"persona": "<key>"}`, and
answers `{"accessToken": "..."}`: a one-hour, non-renewable token for the persona's application — Partner Central for
its Agent, E-signature for its Customer (`contract-party` or `buyer`) — in the Tenant (never an admin-console one), with
no e-mail code sent or read. It accepts the six fixed persona keys and refuses any other value. A missing or wrong
secret answers 401 `AUTH_UNAUTHORIZED`, an unknown persona or an e-mail address answers 400
`HTTP_INVALID_PARAMETER`, and a missing account, membership or access to the persona's application answers 409
`AUTH_ACCESS_DENIED`. Each attempt logs one `KVLogger` line with the fixed persona key, the outcome and reason, the
account when known and the Tenant — never the token or the secret.

To sign in from a command, with `QA_SIGN_IN_SECRET` in the environment:

```bash
python3 scripts/qa-sign-in.py busy-agent <TEST server URL> <TEST Partner Central URL> <state file>
python3 scripts/qa-sign-in.py second-agent <TEST server URL> <TEST Partner Central URL> <state file>
python3 scripts/qa-sign-in.py contract-party <TEST server URL> <TEST E-signature portal URL> <state file>
python3 scripts/qa-sign-in.py buyer <TEST server URL> <TEST E-signature portal URL> <state file>
```

The third argument is the persona's portal URL (Partner Central's or the E-signature portal's). It resolves the Tenant
from `/v1/tenants?active=true` by matching that URL against `partnerCentralUrl` or `eSignaturePortalUrl`, reads the
cookie name from the returned token's `application` claim (`__npc_access_token` or `__nes_access_token`), refuses a
portal that is not the persona's application's portal before writing anything, and writes a Playwright storageState
holding that cookie for the portal's host (`{state}` in bir's command auth); it prints neither the token nor the
secret. The TEST URLs and the secret are never committed.

## QA warm-up on TEST

The four TEST apps run on Heroku Eco dynos that sleep after 30 minutes without HTTP traffic; the first request after
the sleep gets Heroku's HTTP 503 while the dyno boots (15–17 s). Before a story's checks the profile's
`environment.test.before` runs `scripts/qa-warmup.py <server-url> <partner-central-url> <esignature-url> <web-url>`,
which polls each app's `GET /actuator/health` until it answers HTTP 200 — tolerating a booting app's 503 with bounded
backoff — and exits 0 only when all four answered HTTP 200; when one does not answer within its timeout (300 s) it
exits non-zero naming the app and its last HTTP status or error. Python 3 standard library only; the public health
endpoint is the only request it makes.

## QA data on TEST

A story's check on TEST creates its own invented data through the product as the QA personas — never by a migration or
a database write, and never data it finds — and ends it afterwards. Two commands do it, with `QA_SIGN_IN_SECRET` in the
environment, `QA_EMAIL_DOMAIN` for the set-up and, for story 936, the three Mailpit variables `MAILPIT_SERVER_URL`,
`MAILPIT_USER` and `MAILPIT_PASSWORD`; they read those five from the environment only:

```bash
python3 scripts/qa-setup.py <story-id> <TEST server URL> <TEST Partner Central URL>
python3 scripts/qa-cleanup.py <story-id> <TEST server URL> <TEST Partner Central URL>
```

The set-up signs in as both QA Agents (`busy-agent` and `second-agent`) and `contract-party`, resolves the Tenant, then
ends every open Mandate whose `comments` carries the QA label `Vérification QA #<story> (fictif)` from any earlier check
across both Agents: its accepted Offer is declared *Sans suite* first by its Buyer's Agent (the search mandate's Agent,
cancelling its unsigned Lease agreements), then each Mandate and its Contract are cancelled by its own Agent. It checks
that both reserved cities still hold only their QA personas as verified Agents (`busy-agent` and `second-agent` in
*Ville Test Occupée*, `new-agent` alone in *Ville Test Nouvelle*); any other verified Agent, or a missing one, stops it
before it creates anything, naming the city, the expected persona keys and the Agent ids. It then checks that every QA
persona's account address ends with `QA_EMAIL_DOMAIN` (a refusal names every offending persona key, never an address).
Every story gets the signed rental Listing mandate of `scripts/qa-templates/signed-mandate.json` (placeholders
`{{story}}` and `{{qaEmailDomain}}`) through `POST /v1/mandates`: Dispatch offers it to one of the QA Agents; when it
offers it to the other QA Agent first, that Agent declines the Assignment and the intended Agent (`busy-agent`) accepts
the next Assignment with its own token and requests its contract, and `contract-party` signs it with the SHA-256 of the
content it downloaded. It prints the Mandate id, the Contract id and the label.

A story's starting states are keyed by its id:

- **953:** a second rental Listing mandate, submitted the same way and left at request-approval, with its Contract
  `PENDING_SIGNATURE` and unsigned; the set-up prints `unsigned-mandate`, `unsigned-contract` and
  `unsigned-link: /sign/<contractPartyId>`.
- **936:** two rental Listing mandates Under offer in *Ville Test Occupée*, each created as the product requires: the
  Listing's checklist saved section by section from `scripts/qa-templates/listing.json` (placeholders `{{story}}`,
  `{{qaEmailDomain}}` and `{{availableFrom}}`), five photo fixtures `scripts/qa-fixtures/listing-photo-1.jpg` …
  `listing-photo-5.jpg` uploaded to `POST /v1/listings/{id}/images/upload`, then `verify` and `publish`, which
  trigger the server's verification and publication asynchronously; the Listing verify and publish crons run every
  15 minutes, inherited from `application.yml`, catching up a Listing left pending; a SEARCH mandate of `buyer` from
  `scripts/qa-templates/search-mandate.json`
  signed through its contract, its Match proposed then accepted by `buyer`, an Offer from `scripts/qa-templates/offer.json`
  signed by `buyer` and approved by `contract-party` (the buyer's Offer link is read from the TEST Mailpit inbox, never
  printed or logged, through `GET /api/v1/search` and `GET /api/v1/message/{id}`), and a Lease agreement from
  `scripts/qa-templates/lease-agreement.json` (placeholder `{{story}}` and `{{leaseStartDate}}`) sent to its parties.
  For the `awaiting` state `contract-party` signs as Owner and the Renter waits (`PENDING_SIGNATURE`); for the
  `cancelled` state the listing Agent cancels it. The set-up prints for each state `awaiting-mandate`, `awaiting-offer`,
  `awaiting-lease`, `awaiting-owner-link` and `awaiting-renter-link`, and the same with `cancelled-`
  (`cancelled-mandate`, `cancelled-offer`, `cancelled-lease`, `cancelled-owner-link` and `cancelled-renter-link`).
- **any other story:** the signed Mandate alone.

`application-test.yml` also raises `ndopify.mandate.max-new-searches-per-day` to 200 so a story's check and its
re-runs fit the 24 h search cap (base and PROD keep 3). The clean-up ends the open Mandates labelled for its story
whichever QA Agent holds them, accepting a PENDING Assignment as that Agent first when needed: each accepted Offer falls
through first as its Buyer's Agent (cancelling its unsigned Lease agreements), then each Mandate is cancelled by its
own Agent with its Contract. It prints `ended offer: <id>`, `ended mandate: <id>` or `nothing to end`, and is
re-runnable. Neither command prints the secret, a Mailpit credential, an e-mail address or a token.
`QaSetUpScriptEndpointTest` runs the commands against the test server with a local Mailpit stub and the vision and text
models mocked, so a change to a contract, an endpoint or a template that breaks the flow fails that pull request,
naming the failing step.

## Build & Test

```bash
# Build this module
mvn package

# Run all tests (requires a local MySQL instance — endpoint tests use TestRestTemplate against a
# real, Flyway-migrated database)
mvn test

# Run a single test class / method
mvn test -Dtest=ClassName
mvn test -Dtest=ClassName#methodName
```

Each test JVM creates its own `ndopify_t_<worktree-hash>_<pid>` MySQL schema and localhost SMTP port and drops the
schema on exit unless `NDOPIFY_TEST_DB_KEEP=1`. See
[CONTRIBUTING.md](../../CONTRIBUTING.md#build-test-and-code-quality) for the stale-schema sweep.

## Code Quality

```bash
mvn validate                          # ktlint check (runs automatically on build)
mvn antrun:run@ktlint-format          # auto-format
mvn verify                            # JaCoCo coverage gate (build-breaking)
```

This module overrides the parent POM's line coverage threshold — see `jacoco.threshold.line` in this module's
`pom.xml`, and the parent `pom.xml` for its default and for `jacoco.threshold.class`, which applies as is. The values
change over time so are not duplicated here.

## Testing Patterns

- **Assertions**: use `kotlin.test` (`assertEquals`, `assertTrue`, `assertFailsWith`, etc.), never
  `org.junit.jupiter.api.Assertions.*`.
- **Base classes** (`src/test/kotlin/com/wutsi/ndopify/`): `BaseEndpointIntegrationTest` (`TestRestTemplate` +
  `X-Device-ID` header), `TenantAwareEndpointIntegrationTest` (adds `X-Tenant-ID: 1`) and
  `AuthorizationAwareEndpointIntegrationTest` (adds an `Authorization: Bearer` JWT; `anonymousUser`, `userId` and
  `roles` change the caller).
- **Asynchronous e-mails**: a test must wait for its mail (`smtp.waitForIncomingEmail`).
- **Mocking beans** in `@SpringBootTest` integration tests: use `@MockitoBean`
  (`org.springframework.test.context.bean.override.mockito.MockitoBean`), not the removed `@MockBean`.
- **SQL fixtures** live under `src/test/resources/db/test/<domain>/`, named after the test class
  (`FooEndpointTest.kt` → `FooEndpoint.sql`).

## Database Migrations

Flyway-managed, versioned as `V{version}__{description}.sql`: the schema in `src/main/resources/db/migration/common/`,
plus environment-specific seed data in `db/migration/local/` (default profile) or `db/migration/test/` (`test`
profile), and the shared LOCAL/TEST seed in `db/migration/seed/` (`application-prod.yml` loads `common/` and
`local/`, never `seed/`).
Never modify an existing migration — always add a new one.
