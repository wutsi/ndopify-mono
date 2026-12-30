# A TEST check gets the data its story's QA needs: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#971](https://github.com/wutsi/ndopify-mono/issues/971) (`UI: no`)
**Base:** 4efdfc7114a8c4a7d322b537c283868cf5cd76ac
**Builds on:** none

**Goal:** On TEST, a story's check gets every starting state its manual QA names. The set-up drives the real product as
the QA personas: every story still gets the signed rental Listing mandate of #954; story 953 also gets a contract
awaiting `contract-party`'s signature; story 936 gets two rental Listing mandates Under offer with their accepted
Offer and a Lease agreement — one awaiting signature (Owner signed, Renter pending), one cancelled — with the ids and
e-signature links its QA needs, instead of the sandbox fixtures. The clean-up falls through each accepted Offer and
cancels every labelled mandate, leaving TEST clean. A second TEST-only Customer QA persona `buyer` holds the search
side (the matcher rules out a customer's own property); TEST runs the Listing verify/publish jobs every minute and
allows more new searches per day; the offer link the set-up needs is read from the TEST Mailpit inbox. No production
behaviour changes outside TEST.

**Architecture:** The QA scripts (`scripts/qa_common.py`, `scripts/qa-setup.py`, `scripts/qa-cleanup.py`) keep driving
the product's existing endpoints as the QA personas and reading `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` from the
environment; story 936 additionally reads `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` to fetch the
buyer's offer e-mail and its `/offers/{linkId}` link. Invented values live in `scripts/qa-templates/*.json`; five
invented apartment photos live in `scripts/qa-fixtures/`. Two small product changes are TEST-scoped: the QA sign-in
fixed list gains `buyer` (`QaSignInService.PERSONAS`), and `MandateService`'s daily new-search cap becomes the
configuration key `ndopify.mandate.max-new-searches-per-day` (default 3, TEST raises it). `application-test.yml` sets
the Listing verify and publish crons to every minute and raises the cap; `.agents/project-profile.yaml` adds the
`buyer` persona and a raised `environment.test.before` timeout. A new TEST-only Flyway seed creates `buyer`. The
endpoint test in `ndopify-server` runs the commands against the real test server, mocking the vision/text models and
a local Mailpit HTTP stub, and driving `ListingJobs` while the script waits.

**Tech Stack:** Python 3 standard library only (`urllib.request`, `json`, `hashlib`, `subprocess`, `tempfile`,
`pathlib`, `re`, `base64`, `sys`, `os`, `time`, `datetime`, `http`); Kotlin, Spring Boot, Thymeleaf not touched;
`kotlin.test`, `TestRestTemplate`, `JdbcTemplate`, `@MockitoBean`, `@DynamicPropertySource`, `@TestPropertySource`,
`com.sun.net.httpserver.HttpServer`; SnakeYAML; Maven with ktlint and JaCoCo; Flyway TEST migration.

**Spec:** the enriched body of story #971 (AC1–AC10, decisions 1–7, dependencies, risks, assumptions and out of
scope) on the issue. No prototype: `UI: no`. The PRD-010 rules it builds on were read on the `bir` branch
(`.bir/prd/010-test-environment-verification/README.md`), the Mailpit delivery of PRD-011
(`.bir/prd/011-mailpit-email-delivery/README.md`), the plans of #952, #953, #954 and #955, and the merged code on
`main`.

## File Structure

Paths under `.../` shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`.

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/db/migration/test/V67_0__qa-buyer.sql` | New TEST-only seed (`V67_0` is the next free version in `db/migration/test/` when implemented — highest existing `V66_0`; profile `conflicts.ordered`): the `buyer` QA persona with `${qaEmailDomain}` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt` | Add `"buyer" to ApplicationCode.E_SIGNATURE` to `PERSONAS`; KDoc names both Customers |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` | `maxNewSearchesPerDay` from `ndopify.mandate.max-new-searches-per-day`; compare against it; KDoc |
| `modules/ndopify-server/src/main/resources/application.yml` | Add `ndopify.mandate.max-new-searches-per-day: 3` (default, unchanged) |
| `modules/ndopify-server/src/main/resources/application-test.yml` | `ndopify.listing.verify.cron` and `ndopify.listing.publish.cron` every minute, `ndopify.mandate.max-new-searches-per-day: 200` |
| `.agents/project-profile.yaml` | `environment.test.personas.buyer` (command sign-in to the E-signature portal); `environment.test.before[0].timeout: 1800`; comments |
| `scripts/qa_common.py` | `PERSONA_KEYS`, `check_persona_addresses`, multipart upload, `wait_until`, the reusable product-flow helpers (listing, match, offer + Mailpit link, lease agreement), extended `end_open_qa_mandates` (fall-through then cancel) |
| `scripts/qa-setup.py` | Story-specific starting states (953 unsigned contract; 936 two Under-offer mandates), the address guard, the new printed keys; the signed Mandate flow extracted into helpers |
| `scripts/qa-cleanup.py` | Calls the extended `end_open_qa_mandates`; prints ended offers and mandates |
| `scripts/qa-templates/search-mandate.json` | New: the rental SEARCH mandate of `buyer` |
| `scripts/qa-templates/listing.json` | New: the Listing checklist sections' invented values |
| `scripts/qa-templates/offer.json` | New: the Offer's invented rental terms |
| `scripts/qa-templates/lease-agreement.json` | New: the Lease agreement's invented fields |
| `scripts/qa-fixtures/listing-photo-1.jpg` … `listing-photo-5.jpg` | New: five invented apartment photos (no people, no text, no watermark) the vision model accepts as `PHOTO` |
| `modules/ndopify-server/README.md` | QA persona sign-in section (five personas incl. `buyer`, the TEST seed) and QA data section (per-story states, printed keys, clean-up fall-through, Mailpit, TEST crons/cap, fixtures) |
| `AGENTS.md` | *Verification on TEST* rule names the three Mailpit variables too; within the 15,000 B budget; no other rule changes |
| `CONTRIBUTING.md` | *Agent runtime* item 6 names `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` |
| `.../db/test/security/QaSetUpScriptEndpoint.sql` | Add the `buyer` persona (user 45, party 145, customer 42, membership 45, e-signature access 4305, confirmed address) |
| `.../db/test/security/QaSignInEndpoint.sql` | Add the `buyer` persona (user 1004, party 1104, membership 1204, e-signature access 1304) |
| `.../security/server/service/QaBuyerSeedTest.kt` | New: AC4 — the `buyer` seed, e-signature only, confirmed address, idempotent |
| `.../security/server/endpoint/QaSignInEndpointTest.kt` | Extend: AC4 — `buyer` signs in as its E-signature Customer |
| `.../mandate/server/service/MandateServiceTest.kt` | Update the constructor call; add AC8 — the cap follows the configured value |
| `.../security/server/endpoint/QaSetUpScriptEndpointTest.kt` | Extend: helpers (Mailpit stub, model mocks, `ListingJobs` driver), AC1–AC3, AC5–AC7, AC9 |
| `.../security/server/service/QaTestEnvironmentConfigTest.kt` | Update AC1 (buyer persona, `before` timeout); add AC8 — only TEST shortens the Listing crons and raises the new-search cap |
| `.../security/server/service/QaTestDataInstructionsTest.kt` | Extend: AC10 — README, AGENTS.md (budget) and CONTRIBUTING.md |

No new table, column, route, DTO or production endpoint: `clean.sql` already empties every table the fixture touches.
No module other than `ndopify-server` (its main code: the two TEST-scoped changes above; its tests) and the root
files changes; no web app, sandbox, mail, cli, web-core or dto change.

## Global Constraints

- **API-1, API-3, API-4, API-8.** No shared contract or schema change: the scripts send the existing request DTOs
  (`CreateMandateRequest`, `CreateListingRequest`, `UpdateListingRequest`, `CreateOfferRequest`, `SendOfferRequest`,
  `SignOfferRequest`, `FallThroughOfferRequest`, `CreateLeaseAgreementRequest`, `SignContractRequest`,
  `CancelMandateRequest`) and read the existing responses (`GetMandateResponse`, `GetListingResponse`, `GetOfferResponse`,
  `GetContractResponse`, `GetLeaseAgreementResponse`, `SearchMatchResponse`, `GetAgentResponse`, `GetUserResponse`,
  `SearchTenantResponse`, `ErrorResponse`). No error code, enum or DTO is added; an error answer is reported by its
  code, not its internals. `ndopify.mandate.max-new-searches-per-day` is a server setting, no API field.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-6, TRUST-3, TRUST-5, SEC-1, SEC-4, SEC-5.** Every write goes through the
  product as a QA persona with that persona's own token: `contract-party` submits the listing mandates, signs its
  contract, approves the Offer and signs the Lease agreement as Owner; `buyer` submits the search mandate, signs its
  contract, accepts the Match, signs the Offer as buyer and signs the Lease agreement as Renter; `busy-agent` accepts
  Assignments, requests contracts, creates the Listing, uploads photos, sends it for verification and publication,
  proposes the Match, creates and sends the Offer, creates/sends/cancels the Lease agreement, falls the deal through
  and cancels the mandates — no admin, no operator key, no database write, no signing bypass. A `buyer` token comes
  from the fixed QA persona list only; the sign-in still refuses any value not in it. `QA_SIGN_IN_SECRET`,
  `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` come from the environment only, never
  argv, the repository, the profile or an output; the secret and the Mailpit credentials reach no standard output,
  error, temp file name or report. Every HTTP call carries an explicit timeout.
- **TEN-1, TEN-2, TEN-4, TEN-6.** The tenant comes from the persona token (`TenantContextFilter`), never a
  hand-written predicate nor an `X-Tenant-ID` header beside a token; `GET /v1/tenants?active=true` resolves the tenant
  from the Partner Central URL as today.
- **PRIV-1, PRIV-2, PRIV-13, PRIV-19.** Every persona name, address and number is invented and visibly fictitious
  (`Awa Acheteur (fictif)`, `buyer@<QA_EMAIL_DOMAIN>`, `+237699000005`), the photo fixtures show an invented
  apartment with no person, plate, address, phone or watermark; no real person, phone, address or identity document
  appears. Logs, errors and outputs name ids, keys and statuses — never an e-mail address (the address guard names the
  persona key only), a token, the secret or a Mailpit credential. Test data is synthetic.
- **OPS-1, OPS-2, OPS-19, OPS-21.** Every network call has a connect/read timeout; every wait is bounded and polls an
  interval (`LISTING_POLL_TIMEOUT_SECONDS = 600`, `POLL_TIMEOUT_SECONDS = 60`), never an unbounded loop. A missing
  Mailpit variable stops story 936's set-up before it creates anything. The TEST-only cron override runs the product's
  existing `ListingJobs`; no new job or flag.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing test comes first for each behaviour and refusal; every criterion has
  an `AC<n>` test at its level: the scripts through the command line against the real test server (AC1–AC3, AC5–AC7,
  AC9), the seed and sign-in by endpoint seed tests (AC4), the configuration by a YAML-reading test (AC8), the
  documentation by a file-reading test (AC10). Assertions use `kotlin.test`.
- **DRY-1, DRY-3, SOC-1, KISS-1, KISS-5, DEEP-5, DEEP-7.** One place for the label format and parser, the reserved
  cities, the persona keys, the guards, the signed-mandate flow, the Mandate-discovery and ending (shared by the
  set-up and the clean-up), the e-signature link read and the Mailpit client; sign-in stays in `scripts/qa-sign-in.py`
  as today (rejected alternative, DEEP-7: a second sign-in in `qa_common.py` would duplicate the secret handling,
  tenant matching and refusal codes). Invented values stay in the JSON templates, never in the Python. The test
  crosses the seam by running the commands as a user does; the unit tests read the files.
- **DOC-2, DOC-3, DOC-4, DOC-7.** Code comments and messages are English; the labels and invented data are French and
  visibly fictitious; KDoc/messages/README say why. `AGENTS.md` stays within 15,000 B (`.github/scripts/check-agent-docs.sh`),
  `GLOSSARY.md` is untouched (no new term: `QA persona`, `QA domain`, `Buyer`, `Renter`, `Lease agreement`, `Under
  offer`, `Offer`, `Match`, `Listing` are already there).
- **DAT-1, DAT-4, DAT-5 (TEST seed only).** The new migration lives in `db/migration/test/` (never `common/`),
  is never a modification of an existing migration, every insert is a no-op when its row exists (idempotent, keyed on
  its natural key as `V66_0`), and uses the `${qaEmailDomain}` placeholder.
- **Exact labels, cities and templates.** Label `Vérification QA #<story> (fictif)` in every mandate's `comments`,
  matched with `^Vérification QA #(\d+) \(fictif\)$`. Reserved cities #952: `Ville Test Occupée` 9520001,
  neighbourhoods 9520011 and 9520012, `busy-agent` (`busy-agent@<QA_EMAIL_DOMAIN>`) the only verified Agent;
  `Ville Test Nouvelle` 9520002, neighbourhood 9520021, `new-agent` (`new-agent@<QA_EMAIL_DOMAIN>`). The new persona:
  key `buyer`, `Awa Acheteur (fictif)`, `buyer@<QA_EMAIL_DOMAIN>`, `+237699000005`, `PENDING_VERIFICATION`, Customer
  with E-signature access only and confirmed address. The templates are listed in Task 4.
- **Do not change:** `scripts/qa-sign-in.py`; `scripts/qa-templates/signed-mandate.json`; any existing migration; the
  product endpoints, DTOs, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `MEMORY.md`, PRD-010,
  PRD-011, the plans and checklists of the other stories (their QA entries are `revise 936` and `revise 953`); the web
  apps, sandbox, `ndopify-mail`, `ndopify-cli`, `ndopify-web-core`; the sandbox personas.

## Review Focus

- **The whole flow is the product's own, as the QA personas.** The set-up never writes the database, never uses an
  admin or an operator token, never calls an `@OpsEndpoint`, and never skips a product rule: the Listing is created
  by `busy-agent` on its APPROVED listing mandate, its checklist saved section by section, five photos uploaded as
  `multipartFile` to `POST /v1/listings/{id}/images/upload`, sent by `POST /v1/listings/{id}/verify` and published by
  `POST /v1/listings/{id}/publish`, and the TEST-only verify/publish crons move it `UNDER_VERIFICATION` → `VERIFIED`
  → `PUBLISHED`; the search mandate goes through `POST /v1/mandates` as `buyer`, Dispatch, accept, request-approval,
  signature; the Match through the matcher's own run on approval, the agent's propose and the customer's accept; the
  Offer through `POST /v1/offers`, `send`, the buyer's `sign` on its link, the automatic transmit, the owner's
  `approve`; the Lease agreement through `POST /v1/mandates/{id}/lease-agreement`, `send`, the owner's `sign` (or
  `cancel`). The owner and the buyer are two different Customers (`contract-party` and `buyer`), so the matcher's
  `OWN_PROPERTY` rule accepts the pair.
- **The 24 h cap.** `MandateService` reads `ndopify.mandate.max-new-searches-per-day` (default 3 in `application.yml`,
  unchanged in PROD and the `qa` test profile; TEST sets 200). The refusal still comes at the configured limit; a test
  pins both the default refusal and a raised limit. No other product behaviour changes; the only other main-code
  change is `"buyer"` in `QaSignInService.PERSONAS` (TEST-only bean, off elsewhere).
- **The offer link is read, never exposed.** The buyer's offer e-mail is found in the TEST Mailpit inbox through
  `GET /api/v1/search` (basic auth with `MAILPIT_USER`/`MAILPIT_PASSWORD`, URL `MAILPIT_SERVER_URL`) by the recipient
  `buyer@<QA_EMAIL_DOMAIN>` and the subject prefix `Offre n° <number> :`, then `GET /api/v1/message/{ID}` yields the
  HTML and the `/offers/{linkId}` link. The link and the mail are never printed nor logged; a wrong or missing
  match answers a `QaError` naming the offer number and the step. No API field exposes `linkId`.
- **The guards run before any write.** The reserved-city guard is unchanged; the address guard signs in as each of the
  six QA personas, reads `GET /v1/users/{userId}` (the API's own-user read) and requires `user.email` to end with
  `@<QA_EMAIL_DOMAIN>` (case-insensitive), naming the persona key alone on a refusal. Missing Mailpit variables for
  story 936 stop the set-up before it creates anything. Every refusal exits non-zero and names what the user can act
  on, never an e-mail, token or credential.
- **The clean-up leaves TEST as it found it, and only its own story's.** It discovers the mandates through
  `busy-agent`'s Assignments as today; for each labelled open mandate whose `dealOfferId` names an accepted Offer
  (`OWNER_APPROVED` with no `closedAt`) it calls `POST /v1/offers/{id}/fall-through` once (reason `OTHER`, comment
  `Nettoyage d'une vérification QA`, the offer's current `version`), which returns both mandates to `APPROVED` and
  cancels the unsigned Lease agreements; then cancels each labelled mandate (accepting a PENDING Assignment when
  needed). A second run answers `nothing to end`; another story's or a non-QA record is never touched; a mandate left
  midway (PENDING_ASSIGNMENT, PENDING_APPROVAL) is still ended.
- **Invented data has one home.** `scripts/qa-templates/search-mandate.json`, `listing.json`, `offer.json` and
  `lease-agreement.json` hold the invented values (with `{{story}}`, `{{qaEmailDomain}}`, `{{availableFrom}}` and
  `{{leaseStartDate}}` placeholders); the script only adds the ids it discovered (`mandateId`, `matchId`) and computes
  the two dates. The photo fixtures live in `scripts/qa-fixtures/`; the endpoint test uploads them as a user does.
  `QaSetUpScriptEndpointTest` runs the commands against the real test server, so a contract, endpoint or template
  change that breaks the flow fails in that pull request.
- **The tests' environment mirrors TEST's.** `QaSetUpScriptEndpointTest` sets
  `ndopify.listing.publish.require-owner-verification=false` (TEST's setting) so the ownership verdict on a mandate
  with no documents is published, mocks `ListingImageInfoExtractor` (valid `PHOTO`) and `ListingContentGenerator`,
  points the Mailpit sender at a local `HttpServer` stub (enable `ndopify.mail.mailpit.enabled=true`,
  `qa-domain=qa.invalid`, `url`, `user`, `password`) that answers `/api/v1/send`, `/api/v1/search` and
  `/api/v1/message/{id}` with basic auth, and drives `ListingJobs.verify()`/`publish()` while the command waits (the
  `qa` profile turns the crons off). The command's env adds `MAILPIT_SERVER_URL`, `MAILPIT_USER` and
  `MAILPIT_PASSWORD`; a test asserts none of the secret, the Mailpit credentials or a JWT (`eyJ`) appears in either
  stream.
- **The output contract of the commands.** `qa-setup.py` keeps `mandate:`, `contract:`, `label:` for every story;
  story 953 adds `unsigned-mandate:`, `unsigned-contract:`, `unsigned-link: /sign/<contractPartyId>`; story 936 adds
  for each of the two states (`awaiting`, `cancelled`) `awaiting-mandate:`, `awaiting-offer:`, `awaiting-lease:`,
  `awaiting-owner-link: /sign/<contractPartyId>`, `awaiting-renter-link: /sign/<contractPartyId>`, and the same with
  `cancelled-`. `qa-cleanup.py` keeps `ended mandate: <id>`, adds `ended offer: <id>` for a fall-through, and prints
  `nothing to end` on an empty run. The plan tests parse these keys.
- **`AGENTS.md` stays within its 15,000-byte budget and nothing else moves.** Only the *Verification on TEST* bullet
  changes (the three Mailpit variables join the exported list, the "last two" clause becomes "them"); the file stays
  ≤ 15,000 B (`.github/scripts/check-agent-docs.sh`); `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`,
  `MEMORY.md` and the PRDs are untouched; the README edit is targeted under the badge block.

---

### Task 1: The `buyer` TEST-only QA persona (AC4)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/test/V67_0__qa-buyer.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaBuyerSeedTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/security/QaSignInEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpointTest.kt`

**Interfaces:**
- `QaSignInService.PERSONAS` gains `"buyer" to ApplicationCode.E_SIGNATURE,` — the fixed list becomes
  `busy-agent`, `new-agent`, `rejected-agent`, `contract-party`, `buyer`. Its KDoc says "an E-signature token for its
  Customer (`contract-party`, `buyer`)". No other branch changes: an unknown value or an e-mail is still 400 without
  echo, a missing account/membership/access still 409, the log names only a fixed key.
- The seed `V67_0__qa-buyer.sql` mirrors `V66_0__qa-contract-party.sql` (idempotent native SQL, placeholder
  `${qaEmailDomain}`, never a `common/` migration):

  ```sql
  -- PRD-010 §7 / #971: the `buyer` QA persona: the second Customer, the Buyer and Renter of the checks' deals. TEST
  -- only (loaded by application-test.yml, never LOCAL or PROD). Its address already counts as confirmed, so the
  -- search mandate it submits is dispatched without an e-mail. Every insert is a no-op when the row exists.
  -- Invented data only: no identity document, KYC case, payment method or Agent row; E-signature access without role.

  INSERT INTO T_USER (email)
  SELECT 'buyer@${qaEmailDomain}'
  WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'buyer@${qaEmailDomain}');

  INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
  SELECT 1, 'Awa', 'Acheteur (fictif)', 'buyer@${qaEmailDomain}', 'PENDING_VERIFICATION'
  WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'buyer@${qaEmailDomain}');

  INSERT INTO T_CUSTOMER (tenant_id, party_id, whatsapp_number)
  SELECT 1, p.id, '+237699000005'
  FROM T_PARTY p
  WHERE p.tenant_id = 1 AND p.email = 'buyer@${qaEmailDomain}'
    AND NOT EXISTS (SELECT 1 FROM T_CUSTOMER c WHERE c.party_id = p.id);

  INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
  SELECT 1, u.id, p.id
  FROM T_USER u
  JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
  WHERE u.email = 'buyer@${qaEmailDomain}'
    AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

  INSERT INTO T_USER_APPLICATION (membership_id, application_id)
  SELECT m.id, a.id
  FROM T_MEMBERSHIP m
  JOIN T_USER u ON u.id = m.user_id
  JOIN T_APPLICATION a ON a.code = 'e-signature'
  WHERE u.email = 'buyer@${qaEmailDomain}' AND m.tenant_id = 1
    AND NOT EXISTS (
        SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
    );

  INSERT INTO T_CONFIRMED_EMAIL (email_hash, confirmed_at)
  SELECT SHA2(LOWER(TRIM('buyer@${qaEmailDomain}')), 256), NOW()
  WHERE NOT EXISTS (
    SELECT 1 FROM T_CONFIRMED_EMAIL WHERE email_hash = SHA2(LOWER(TRIM('buyer@${qaEmailDomain}')), 256)
  );
  ```

**Steps:**

- [ ] **Step 1: Write the seed and sign-in tests first.**
  - `QaBuyerSeedTest` mirrors `QaContractPartySeedTest` (`@Sql("/db/test/clean.sql")`, reads the one
    `V[0-9._]+__qa-buyer\.sql` in `db/migration/test/` with `${qaEmailDomain}` replaced by `qa.example`):
    `AC4 - the TEST seed creates the buyer QA persona with E-signature access and its confirmed address` asserts the
    user `buyer@qa.example`, party `1|Awa|Acheteur (fictif)|PENDING_VERIFICATION`, customer `1|+237699000005`,
    membership `1|false|buyer@qa.example|<partyId>`, applications `[e-signature]`, zero roles, zero agent/KYC/image/
    identification/payment-method/auth-factor rows and the confirmed hash `EmailAddress.hash("buyer@qa.example")`;
    `AC4 - re-applying the seed keeps one account and one customer per persona` runs it twice.
  - `QaSignInEndpoint.sql` adds user 1004 `buyer@qa.invalid`, party 1104 `Awa Acheteur (fictif)` (tenant 1,
    `PENDING_VERIFICATION`), membership 1204, `T_USER_APPLICATION` 1304 to application 4 (e-signature), and
    `T_CUSTOMER`? (the sign-in test does not read a customer; the fixture's `T_USER_APPLICATION` 4 needs no extra
    row — application 4 exists in the seeded `T_APPLICATION` as `QaContractPartyEndpoint.sql` shows).
  - `QaSignInEndpointTest` adds `AC4 - the buyer QA persona signs in as its E-signature Customer in the tenant`:
    `POST /v1/qa/sign-in` with the secret and `{"persona":"buyer"}` answers 200 with an `accessToken` decoding to
    user 1004, party 1104, tenant 1, `ApplicationCode.E_SIGNATURE`, no roles, not partner-central, and
    `verify(log).success("buyer", 1004)`; and the fixture's unknown-value refusal already covers a non-fixed key.
- [ ] **Step 2: Run the tests and see them fail** (`buyer` unknown to `PERSONAS`, migration absent):
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaBuyerSeedTest,QaSignInEndpointTest'`.
- [ ] **Step 3: Add the migration and the persona.** Create `V67_0__qa-buyer.sql` as above (next free version in
  `db/migration/test/` when implemented); add `"buyer" to ApplicationCode.E_SIGNATURE,` to
  `QaSignInService.PERSONAS` and update its KDoc.
- [ ] **Step 4: Run the tests green** with the same command.

---

### Task 2: The configurable new-search cap and the TEST-only configuration (AC8)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Modify: `modules/ndopify-server/src/main/resources/application-test.yml`
- Modify: `.agents/project-profile.yaml`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt`

**Interfaces:**
- `MandateService` constructor gains, after `coBrokerageRate`,
  `@param:Value("\${ndopify.mandate.max-new-searches-per-day}") private val maxNewSearchesPerDay: Long`; the cap check
  becomes `if (recent >= maxNewSearchesPerDay) throw ConflictException(... MANDATE_RATE_LIMITED)`. The companion
  `MAX_NEW_SEARCHES_PER_DAY` const is replaced by the setting (KDoc of `create` names
  `ndopify.mandate.max-new-searches-per-day`, default 3). `MandateServiceTest.service(coBrokerageRate: Int = 50,
  maxNewSearchesPerDay: Long = 3)` passes it.
- `application.yml`, under `ndopify.mandate:` (beside the `assignment:` block, 4-space column):

  ```yaml
      mandate:
          max-new-searches-per-day: 3    # New SEARCH mandates a customer may create in 24 h, from any public form
  ```

- `application-test.yml`, under its existing `ndopify:` block (4-space column):

  ```yaml
      listing:
          verify:
              cron: "* * * * * ?"        # Every minute on TEST: a QA check's Listing is verified without a 15-minute wait
          publish:
              cron: "* * * * * ?"        # Every minute on TEST: a QA check's Listing is published without a 15-minute wait
      mandate:
          max-new-searches-per-day: 200  # The QA data set-up creates SEARCH mandates per run: room for every check and re-run
  ```

- `.agents/project-profile.yaml`:
  - `environment.test.before[0]` gains `timeout: 1800` (the story-936 set-up waits on the TEST Listing crons and the
    models; update the comment to say it creates the story's starting states);
  - `environment.test.personas` gains:

    ```yaml
      buyer:
        description: The second Customer QA persona, the buyer and renter of the checks' deals (E-signature portal)
        auth:
          type: command
          run: python3 scripts/qa-sign-in.py buyer ${NDOPIFY_SERVER_URL} https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com {state}
    ```

**Steps:**

- [ ] **Step 1: Write the tests first.**
  - `MandateServiceTest`: update `service(...)` with `maxNewSearchesPerDay: Long = 3`; add
    `AC8 - the new-search cap follows the configured value`: with `service(maxNewSearchesPerDay = 5)`, a count of 4
    creates the mandate; with 5 it is refused with `MANDATE_RATE_LIMITED` and nothing saved. The existing
    `a fourth new search within 24 hours is refused` and `a fourth new search from the wizard is refused` pin the
    default 3.
  - `QaTestEnvironmentConfigTest`: its AC1 `setUp` assertions change from `assertNull(setUp["timeout"])` to
    `assertEquals(1800, setUp["timeout"])`, and the persona set becomes
    `setOf("busy-agent", "new-agent", "rejected-agent", "contract-party", "buyer", "visitor")` with
    `signIn(personas, "buyer", E_SIGNATURE)` (no `fresh`). New test
    `AC8 - only TEST shortens the Listing crons and raises the new-search cap`: load `application.yml`,
    `application-test.yml`, `application-prod.yml` and `src/test/resources/application-qa.yml` with SnakeYAML; assert
    base `ndopify.listing.verify.cron` and `publish.cron` `0 */15 * * * ?` and `ndopify.mandate.max-new-searches-per-day`
    `3`; TEST both crons `* * * * * ?` and the cap `200`; prod overrides neither; the `qa` test profile keeps both
    listing crons `"-"` and overrides no cap.
- [ ] **Step 2: Run them red**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest,QaTestEnvironmentConfigTest'`.
- [ ] **Step 3: Implement** the `MandateService` setting and comparison, the two YAML files and the profile edits
  above.
- [ ] **Step 4: Run them green** with the same command.

---

### Task 3: QA scripts — shared helpers, the address guard and the extended clean-up (AC5, AC6, AC7)

**Files:**
- Modify: `scripts/qa_common.py`
- Modify: `scripts/qa-cleanup.py`

**Interfaces:**
- `scripts/qa_common.py` adds (Python 3 standard library only, every HTTP call through `api()`/`upload()` with the
  existing 15 s timeout):
  - `PERSONA_KEYS = ("busy-agent", "new-agent", "rejected-agent", "contract-party", "buyer")`.
  - `upload(base_url, path, token, field, filename, content_type, data) -> dict | None`: a `multipart/form-data` POST
    (the boundary, `Content-Disposition: form-data; name="<field>"; filename="<filename>"`, `Content-Type` header),
    raising `ApiError` as `api()` does.
  - `wait_until(step, fetch, ready, timeout, interval=POLL_INTERVAL_SECONDS)`: polls `fetch()` until `ready(value)`
    returns a non-`None` result, else raises `QaError(f"{step} ... within {timeout} s")`.
  - `check_persona_addresses(server_url, partner_central_url, esignature_portal_url, email_domain)`: for each key of
    `PERSONA_KEYS` signs in with the persona's portal (Partner Central for the three Agents, E-signature for
    `contract-party` and `buyer`), reads `userId` from `claims(token)`, calls `GET /v1/users/{userId}` with that token
    and requires `user.email.lower().endswith("@" + email_domain.lower())`; a mismatch raises
    `QaError(f"QA persona {persona} address is not at the QA domain")` — the persona key only, never the address.
  - The signed-mandate flow extracted from `qa-setup.py` so both the base state and the story states reuse it:
    `submit_and_sign_mandate(server_url, template_body, submitter_token, busy_token, busy_id) -> (mandate_id,
    contract_id)` (POST `/v1/mandates`, wait the PENDING Assignment for `busy-agent`, accept, request-approval,
    download the contract content and SHA-256, find the `MANDATOR` contract party of the submitter's party, sign) and
    `request_unsigned_contract(server_url, template_body, submitter_token, busy_token, busy_id) -> (mandate_id,
    contract_id, party_id)` (same until request-approval, no signature; returns the `MANDATOR` contract party id of
    `GET /v1/contracts/{id}`).
  - Listing: `create_and_publish_listing(server_url, busy_token, mandate_id, listing_template, fixture_dir) -> listing_id`:
    `POST /v1/listings {"mandateId": id}`, then for each section of `listing_template` (`LOCATION`, `GPS`, `PROPERTY`,
    `AMENITIES`, `TERMS`) re-read `GET /v1/listings/{id}` for the current `version` and `POST /v1/listings/{id}` with
    `{"version": v, "section": s, **fields}`; upload `listing-photo-1.jpg` … `-5.jpg` to
    `POST /v1/listings/{id}/images/upload` (`field="multipartFile"`, `image/jpeg`); `POST /v1/listings/{id}/verify`,
    wait `GET /v1/listings/{id}` until `status == "VERIFIED"` (`LISTING_POLL_TIMEOUT_SECONDS = 600`);
    `POST /v1/listings/{id}/publish`, wait until `status == "PUBLISHED"`.
  - Match: `accept_match(server_url, busy_token, buyer_token, search_mandate_id, listing_id) -> match_id`: poll
    `GET /v1/matches?mandate-id={id}&status=ACTIVE&status=PROPOSED` (as the agent) for a match with
    `listingId == listing_id`; if `ACTIVE`, `POST /v1/matches/{matchId}/propose`; wait `PROPOSED`; then
    `POST /v1/matches/{matchId}/accept` with `buyer_token`; wait `ACCEPTED` (`POLL_TIMEOUT_SECONDS = 60`).
  - Mailpit: `mailpit_offer_link(offer_number, mandate_id, recipient_email, email_domain) -> str`: reads
    `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` with `required_env` (missing → `QaError` naming the
    variable), basic-auth `GET {url}/api/v1/search?limit=50` (or `query=` if the stub supports it), picks the message
    whose `To[].Email` is `recipient_email` and whose `Subject` starts with `Offre n° {offer_number} :`, fetches
    `GET {url}/api/v1/message/{ID}`, matches `offers/([0-9a-fA-F-]+)` in `HTML` (or `Text`) and returns the link id;
    none → `QaError(f"no offer e-mail for offer {offer_number} of mandate {mandate_id}")`. This helper is only called
    for a story that needs an Offer (936), so other stories never need the Mailpit variables.
  - Offer: `create_and_accept_offer(server_url, busy_token, buyer_token, owner_token, search_mandate_id, listing_mandate_id,
    match_id, template, offer_number…) -> offer_id`: `POST /v1/offers` with `template` plus `mandateId` and `matchId`;
    read `GET /v1/offers/{offerId}` (agent) for `version` and `number`; `POST /v1/offers/{offerId}/send`
    `{"version": version}`; read the link id with `mailpit_offer_link`; as `buyer`, `GET /v1/offers/links/{linkId}` for
    `contentHash` and `POST /v1/offers/links/{linkId}/sign` with `{"contentHash": h, "ipAddress": "127.0.0.1",
    "userAgent": "qa-setup"}`; wait `GET /v1/offers/{offerId}` (agent) until `status == "WITH_OWNER"`; as
    `contract-party`, `GET /v1/offers/links/{linkId}` for its `contentHash` and `POST /v1/offers/links/{linkId}/approve`
    with the same body; wait both mandates `UNDER_OFFER`.
  - Lease agreement: `create_lease_agreement(server_url, busy_token, listing_mandate_id, template) -> (lease_id,
    owner_party_id, renter_party_id)`: `POST /v1/mandates/{id}/lease-agreement` with `template`, then
    `POST /v1/lease-agreements/{leaseId}/send`, then `GET /v1/contracts/{leaseId}` for the contract parties' ids and
    roles; `sign_contract_as(server_url, token, contract_id, party_id)` = download `contentUrl` bytes, SHA-256, `POST
    /v1/contracts/{contractId}/sign` with `{"partyId": party_id, "contentHash": hash}`; and
    `cancel_lease_agreement(server_url, busy_token, lease_id)` = `POST /v1/lease-agreements/{leaseId}/cancel`.
  - `end_open_qa_mandates(server_url, token, busy_agent_id, story_id)`: for each open labelled mandate (as today), first
    if the mandate's `dealOfferId` is set and its `status == "UNDER_OFFER"`: read `GET /v1/offers/{offerId}` as
    `busy-agent`; if `status == "OWNER_APPROVED"` and `closedAt` is null, `POST /v1/offers/{offerId}/fall-through` with
    `{"version": offer.version, "reason": "OTHER", "comment": "Nettoyage d'une vérification QA"}` and collect the ended
    offer id; re-read the mandate, then `end_mandate(...)` (accept a PENDING Assignment when needed, cancel) as today.
    Returns the ended offers and mandates (sorted), skipping closed/cancelled ones and dealing with a 409
    `OFFER_NOT_OWNER_APPROVED` by re-reading (another mandate of the same deal already fell through).
  - Constants: `LISTING_POLL_TIMEOUT_SECONDS = 600`, `POLL_INTERVAL_SECONDS = 0.5`, `POLL_TIMEOUT_SECONDS = 60`.

**Steps:**

- [ ] **Step 1: Write the script changes and the endpoint tests that pin them** — the tests live in Task 5
  (`QaSetUpScriptEndpointTest`): first add the failing tests there for the address guard (AC5: a run with a wrong
  `QA_EMAIL_DOMAIN` fails naming the persona key and creates nothing), the extended clean-up (AC6: an Under-offer
  mandate of the story is fallen through then cancelled, its unsigned Lease agreement cancelled, and an Under-offer
  leftover of another story is ended by the next set-up — AC7), and the Mailpit variable check (936 without the
  Mailpit variables stops before creating anything, naming the variable). Run them red:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest'`.
- [ ] **Step 2: Implement** the `qa_common.py` helpers and extend `qa-cleanup.py` to print `ended offer: <id>` for
  each ended offer then `ended mandate: <id>`, or `nothing to end` when both lists are empty; its usage/docstring
  names the fall-through. Keep the existing error shape (`qa-cleanup: <step>: <message>` on stderr, exit 1) and never
  print a token, secret, e-mail address or Mailpit credential.
- [ ] **Step 3: Check the Python compiles**: `python3 -m py_compile scripts/qa_common.py scripts/qa-cleanup.py scripts/qa-setup.py` (once Task 4 is in).

---

### Task 4: QA scripts — story-specific states, templates and photo fixtures (AC1, AC2, AC3)

**Files:**
- Create: `scripts/qa-templates/search-mandate.json`, `scripts/qa-templates/listing.json`,
  `scripts/qa-templates/offer.json`, `scripts/qa-templates/lease-agreement.json`
- Create: `scripts/qa-fixtures/listing-photo-1.jpg` … `listing-photo-5.jpg`
- Modify: `scripts/qa-setup.py`

**Interfaces:**
- The templates (placeholders `{{story}}`, `{{qaEmailDomain}}`, and the computed dates `{{availableFrom}}` =
  today + 7 days, `{{leaseStartDate}}` = today + 30 days, ISO `YYYY-MM-DD`):

  ```json
  // scripts/qa-templates/search-mandate.json
  {
    "propertyCategory": "RESIDENTIAL",
    "mandateType": "SEARCH",
    "listingType": "RENTAL",
    "cityId": 9520001,
    "neighbourhoodIds": [9520011],
    "propertyType": "APARTMENT",
    "furnitureType": "UNFURNISHED",
    "rooms": "2",
    "area": 70,
    "price": {"amount": 150000, "currency": "XAF", "periodicity": "MONTHLY"},
    "securityDeposit": 2,
    "advanceRent": 3,
    "leaseTerm": 12,
    "movingPeriod": "WITHIN_1_MONTH",
    "firstName": "Awa",
    "lastName": "Acheteur (fictif)",
    "email": "buyer@{{qaEmailDomain}}",
    "whatsappNumber": "+237699000005",
    "preferredContactPeriod": "MORNING",
    "comments": "Vérification QA #{{story}} (fictif)"
  }
  ```

  ```json
  // scripts/qa-templates/listing.json
  {
    "LOCATION": {
      "neighborhoodId": 9520011,
      "landmark": "Carrefour (fictif)",
      "accessDirections": "Rue en face du carrefour (fictif)"
    },
    "GPS": {"latitude": 3.8667, "longitude": 11.5167},
    "PROPERTY": {
      "propertyCategory": "RESIDENTIAL",
      "propertyType": "APARTMENT",
      "furnitureType": "UNFURNISHED",
      "rooms": 2,
      "bathrooms": 1,
      "livingRooms": 1,
      "kitchens": 1,
      "parkings": 1,
      "area": 70
    },
    "AMENITIES": {
      "waterTank": true,
      "electricityMeter": true,
      "roadPaved": true,
      "securityGuard": true
    },
    "TERMS": {
      "price": 150000,
      "securityDeposit": 2,
      "advanceRent": 3,
      "leaseTerm": 12,
      "noticePeriod": 1,
      "availableFrom": "{{availableFrom}}"
    }
  }
  ```

  ```json
  // scripts/qa-templates/offer.json
  {
    "price": 150000,
    "advanceRent": 3,
    "securityDeposit": 2,
    "leaseTerm": 12,
    "comment": "Vérification QA #{{story}} (fictif)"
  }
  ```

  ```json
  // scripts/qa-templates/lease-agreement.json
  {
    "leaseStartDate": "{{leaseStartDate}}",
    "ownerIdType": "NATIONAL_ID",
    "ownerIdNumber": "FICTIF-000201",
    "renterIdType": "NATIONAL_ID",
    "renterIdNumber": "FICTIF-000202",
    "permittedUse": "Habitation principale (fictif)",
    "restrictions": "Aucune (fictif)",
    "taxesBearer": "RENTER",
    "upkeepBearer": "RENTER",
    "structureBearer": "OWNER",
    "alterationsBearer": "RENTER",
    "utilitiesBearer": "RENTER",
    "specialConditions": "Vérification QA #{{story}} (fictif)",
    "autoRenewal": false
  }
  ```

  The search terms mirror the Listing (same city, neighbourhood, RENTAL price 150 000 MONTHLY, APARTMENT, rooms 2,
  lease term 12) so the `Matcher` scores the pair above `ndopify.match.min-score` (0.5); the script asserts a Match is
  stored rather than a score. The photo fixtures are five invented JPEG photos of an apartment's rooms (a living
  room, a bedroom, a kitchen, a bathroom, the façade), small enough for the repository, with no person, plate,
  address, phone number or watermark so the vision verifier calls all five `valid: true` with at least one `PHOTO`.

- `scripts/qa-setup.py` keeps its usage (`qa-setup.py <story-id> <server-url> <partner-central-url>`), reads the same
  two environment variables plus, only for story 936, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD`.
  The order of steps: arguments → environment (both variables; and the Mailpit three when `story == 936`) → sign in as
  `busy-agent` → sign in as `contract-party` (E-signature) → resolve the tenant → end earlier QA leftovers →
  check the reserved cities → check the persona addresses (`check_persona_addresses`; this signs in as the other
  personas: `new-agent`, `rejected-agent`, `buyer`) → create the story's states → print. The signed Mandate of
  `signed-mandate.json` is created for every story, then:
  - **story 953:** a second rental Listing mandate (`signed-mandate.json`, same label) submitted and left at
    request-approval; print `unsigned-mandate: <id>`, `unsigned-contract: <id>`,
    `unsigned-link: /sign/<contractPartyId>`.
  - **story 936:** for each of the two states, with `search-mandate.json`, `listing.json`, `offer.json`,
    `lease-agreement.json`: create a signed rental Listing mandate → publish its Listing → create and sign the search
    mandate as `buyer` → accept the Match → sign and approve the Offer → create and send the Lease agreement; then
    for `awaiting` sign the Owner side with `contract-party` (leaving `PENDING_SIGNATURE` with Owner signed and Renter
    pending), for `cancelled` call `POST /v1/lease-agreements/{id}/cancel` as `busy-agent` (status `CANCELLED`); print
    for each state `<state>-mandate:`, `<state>-offer:`, `<state>-lease:`, `<state>-owner-link: /sign/<contractPartyId>`,
    `<state>-renter-link: /sign/<contractPartyId>`.
  - **any other story:** the signed Mandate only.
  - Refusals: a missing Mailpit variable for 936 raises before anything is created; a wrong persona address or reserved
    city stops before creation; every error line is `qa-setup: <step>: <message>` on stderr, exit 1, and never carries
    a token, a secret, an e-mail address or a Mailpit credential. The print lines keep `mandate:`, `contract:`,
    `label:` for every story.
- The photo upload helper's multipart form uses `Content-Disposition: form-data; name="multipartFile"; filename="<name>"`
  and the file bytes; a non-2xx answer is reported as `ApiError` by status and error code.

**Steps:**

- [ ] **Step 1: Write the endpoint tests first** (Task 5): the AC2 test (setup 953 prints the unsigned keys, the
  mandate is `PENDING_APPROVAL` and its contract `PENDING_SIGNATURE` unsigned with `contract-party` as `MANDATOR`),
  the AC3 tests (setup 936 prints the awaiting and cancelled keys; each mandate is `UNDER_OFFER`; the `awaiting` lease
  agreement is `PENDING_SIGNATURE` with the Owner party signed and the Renter party unsigned; the `cancelled` lease
  agreement is `CANCELLED`; the Listing is `PUBLISHED`; the search mandate is `APPROVED`; the Offer is `OWNER_APPROVED`;
  the AC9 template test checks every template value reached the records), and the AC1 test (setup 954 still prints the
  three keys and creates the signed Mandate). Run them red.
- [ ] **Step 2: Add the four templates and the five photo fixtures; implement the `qa-setup.py` story states**, using
  the Task 3 helpers. Keep `load_template(name, story, email_domain, **dates)` in one place.
- [ ] **Step 3: Check the JSON parses and the scripts compile**:
  `python3 -c "import json,glob; [json.load(open(f)) for f in glob.glob('scripts/qa-templates/*.json')]"` and
  `python3 -m py_compile scripts/qa_common.py scripts/qa-setup.py scripts/qa-cleanup.py scripts/qa-sign-in.py`.

---

### Task 5: Endpoint and configuration tests (AC1–AC9)

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/security/QaSetUpScriptEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt`

**Interfaces:**
- `QaSetUpScriptEndpoint.sql` gains, beside the four personas: user 45 `buyer@qa.invalid`, party 145 (tenant 1, `Awa`,
  `Acheteur (fictif)`, `PENDING_VERIFICATION`), customer 42 (tenant 1, party 145, `+237699000005`), membership 45,
  `T_USER_APPLICATION` 4305 → application 4 (e-signature), and the confirmed email hash of `buyer@qa.invalid`.
- `QaSetUpScriptEndpointTest` annotations: `@TestPropertySource(properties =
  ["ndopify.listing.publish.require-owner-verification=false"])`; the companion starts one `HttpServer` Mailpit stub
  on `127.0.0.1:0` (static, before the context) and a `@DynamicPropertySource` registers
  `ndopify.mail.mailpit.enabled=true`, `ndopify.mail.mailpit.url=http://127.0.0.1:<port>`,
  `ndopify.mail.mailpit.user=mailpit-user`, `ndopify.mail.mailpit.password=mailpit-secret`,
  `ndopify.mail.mailpit.qa-domain=qa.invalid` (plus the existing storage directory); the stub requires
  `Authorization: Basic base64(mailpit-user:mailpit-secret)`, stores the `POST /api/v1/send` body (`ID`, `To`,
  `Subject`, `HTML`) in memory, answers `{"ID": "<id>"}` there, and serves `GET /api/v1/search` (its `messages` list:
  `{"ID", "Subject", "To": [{"Email": ...}]}`) and `GET /api/v1/message/{id}` (`{"ID", "Subject", "HTML"}`).
- `@Autowired private lateinit var jobs: ListingJobs`; `@MockitoBean private lateinit var imageExtractor:
  ListingImageInfoExtractor` returns `ListingImageInfo(title = "Pièce (fictif)", description = "Photo (fictif)",
  valid = true, quality = 4, kind = "PHOTO")` for any image; `@MockitoBean private lateinit var contentGenerator:
  ListingContentGenerator` returns `ListingContentInfo(title = "Appartement à louer, 2 chambres, Ville Test Occupée
  (Quartier Test Occupé 1)", summary = "…", description = "…", heroImageId = null)`; and the test drives the jobs
  while the command waits: start the command in a thread (or start the process, then poll the DB), and in the test
  thread loop call `jobs.verify()` when a `T_LISTING` row is `UNDER_VERIFICATION` and `jobs.publish()` when a row is
  `VERIFIED` or `PUBLISHING`, until the process ends or the timeout elapses.
- The run environment for a 936 command adds `MAILPIT_SERVER_URL=http://127.0.0.1:<port>`, `MAILPIT_USER=mailpit-user`
  and `MAILPIT_PASSWORD=mailpit-secret`; `assertNoSecretOrToken` also asserts neither Mailpit credential, no e-mail
  address of the personas (`@qa.invalid`) and no JWT appears in stdout or stderr.
- Tests (names carry their `AC<n>` label; existing #954-label tests renamed to this story's labels):
  - `AC1 - the set-up still creates and signs the signed Mandate for a story with no extra state` (was #954's AC1;
    run for story 954: exits 0, prints `mandate`/`contract`/`label`, the mandate is APPROVED and the contract SIGNED).
  - `AC2 - story 953 gets a second Mandate whose contract awaits contract-party's signature` (run for 953: prints the
    three unsigned keys; `T_MANDATE` of `unsigned-mandate` is `PENDING_APPROVAL`, its contract `PENDING_SIGNATURE`
    with the `MANDATOR` contract party unsigned and the printed link `/sign/<that party id>`).
  - `AC3 - story 936 gets two rental Listing mandates Under offer, one awaiting its Lease agreement's signatures and
    one cancelled` (run for 936: exits 0; the eight printed keys; for each state the mandate is `UNDER_OFFER`, its
    Listing `PUBLISHED`, the search mandate `APPROVED`, the Match `ACCEPTED`, the Offer `OWNER_APPROVED`; the awaiting
    Lease `PENDING_SIGNATURE` with the `OWNER` party signed and the `RENTER` party unsigned, the cancelled Lease
    `CANCELLED`; both links are `/sign/<contract party id>` of the right roles; the lease contracts' parties are
    `contract-party` (`OWNER`) and `buyer` (`RENTER`)).
  - `AC5 - another verified Agent in a reserved city stops the set-up before it creates anything` (the two existing
    tests plus the missing-persona test, renamed from #954 AC3).
  - `AC5 - a QA persona whose address is not at the QA domain stops the set-up before it creates anything` (run with
    `QA_EMAIL_DOMAIN=autre.invalid`: exits non-zero naming `buyer`, no persona address printed, no mandate created).
  - `AC6 - the clean-up ends story 936's data: the accepted Offers fall through, then the mandates are cancelled`
    (after a 936 set-up: clean-up exits 0 printing ended offers and mandates; both mandates `CANCELLED`, the search
    mandates too, offers `FALL_THROUGH` with `closedAt`, the awaiting lease contract `CANCELLED`, the cancelled one
    still `CANCELLED`; a second clean-up prints `nothing to end`).
  - `AC6 - the clean-up ends the story's open QA-labelled Mandates and leaves the others` and
    `AC6 - the clean-up ends a Mandate left midway through a set-up, whatever the check's result` (the existing #954
    AC4 tests, renamed).
  - `AC7 - the set-up ends earlier leftovers of another story, including an Under-offer one` (seed an Under-offer
    labelled leftover with an accepted Offer and an unsigned Lease agreement, plus a non-labelled one; run the set-up:
    exits 0 printing `ended leftover offer: <id>` and `ended leftover mandate: <id>`, the leftover `CANCELLED`, its
    offer fallen through, the non-labelled one `APPROVED`, and the new set-up's records created; the personas' states
    unchanged — `new-agent` still owns nothing, `rejected-agent` rejected, `busy-agent` verified).
  - `AC7 - the set-up first ends every open QA-labelled leftover of any story` (the existing #954 AC2 test, renamed).
  - `AC9 - every template value reaches the created records, so a contract change that breaks it fails here` (the
    existing #954 AC5 test renamed for the signed mandate, plus assertions reading the new templates: the listing's
    checklist fields in `T_LISTING`, the uploaded images in `T_LISTING_IMAGE`, the search mandate's fields and
    `buyer`'s customer email from `search-mandate.json`, the Offer terms from `offer.json`, and the Lease agreement's
    fields in `T_LEASE_AGREEMENT` from `lease-agreement.json`).

**Steps:**

- [ ] **Step 1: Extend the SQL fixture and the test class** (stub, mocks, `ListingJobs` driver, env, renamed tests and
  the new AC tests above).
- [ ] **Step 2: Run the whole security/QA suite green**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest,QaSignInEndpointTest,QaBuyerSeedTest,QaTestEnvironmentConfigTest,QaTestDataInstructionsTest,MandateServiceTest,CreateMandateEndpointTest'`.
- [ ] **Step 3: Run the module's full verify before the push** (`mvn verify`, ktlint + JaCoCo coverage gate).

---

### Task 6: Documentation and the checking machine's environment (AC10)

**Files:**
- Modify: `modules/ndopify-server/README.md`
- Modify: `AGENTS.md`
- Modify: `CONTRIBUTING.md`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestDataInstructionsTest.kt`

**Interfaces:**
- `modules/ndopify-server/README.md` (targeted edits under the badge block):
  - *QA persona sign-in on TEST*: five personas — the three Agents and the two Customers `contract-party` and `buyer`
    created by the TEST migrations `V65_0__qa-personas.sql`, `V66_0__qa-contract-party.sql` and `V67_0__qa-buyer.sql`
    (their addresses `<persona key>@<QA_EMAIL_DOMAIN>`, invented French names); `buyer` is `Awa Acheteur (fictif)`,
    E-signature only, confirmed address; the sign-in accepts the six fixed keys.
  - *QA data on TEST*: the per-story starting states and the keys the set-up prints (signed Mandate; 953's unsigned
    contract and link; 936's `awaiting-*` and `cancelled-*` ids and links), the flow the set-up drives (Listing
    checklist, five photo fixtures under `scripts/qa-fixtures/`, `verify`/`publish`, search mandate as `buyer`, Match,
    Offer with its link read from the TEST Mailpit inbox, Lease agreement), the clean-up's fall-through then cancel,
    the TEST-only Listing verify/publish crons and `ndopify.mandate.max-new-searches-per-day`, the five environment
    variables.
- `AGENTS.md` *Verification on TEST*: the checking machine exports `NDOPIFY_SERVER_URL`, `QA_SIGN_IN_SECRET`,
  `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD`, and the scripts read them from the
  environment only. Current file is 14,758 B (budget 15,000 B): keep the edits to this bullet and run
  `bash .github/scripts/check-agent-docs.sh` (must print `ok AGENTS.md` ≤ 15,000 B); no other rule changes.
- `CONTRIBUTING.md` *Agent runtime* item 6: add the three Mailpit variables:
  - `MAILPIT_SERVER_URL`: the TEST Mailpit base URL (the hosted inbox QA-domain TEST e-mail lands in);
  - `MAILPIT_USER`, `MAILPIT_PASSWORD`: its basic-auth credentials (the `ndopify-server-test` config vars);
  and state they are read from the environment only, never written in a command line, output or evidence.
- `QaTestDataInstructionsTest` adds `AC10 - the server README, AGENTS.md and CONTRIBUTING.md document the QA personas,
  the starting states and the check environment`: README names `buyer`, `awaiting-mandate`, `cancelled-lease`,
  `ended offer`, `Mailpit`, `max-new-searches-per-day`, `scripts/qa-fixtures/`; `AGENTS.md` *Verification on TEST*
  names `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD`, stays ≤ 15,000 B; `CONTRIBUTING.md` names the three
  variables; `GLOSSARY.md` equals `git show origin/main:GLOSSARY.md` is not checked by tests — just assert the three
  phrases in the files.

**Steps:**

- [ ] **Step 1: Write the AC10 test, run it red**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestDataInstructionsTest'`.
- [ ] **Step 2: Edit the README, AGENTS.md and CONTRIBUTING.md** as above; run
  `bash .github/scripts/check-agent-docs.sh` and confirm `AGENTS.md` is within 15,000 B.
- [ ] **Step 3: Run the test green.**

---

## QA

The story is checked on TEST (the `tester` runs the QA scripts against the deployed TEST backend: the TEST-only
crons, seed, Mailpit and models), not the sandbox mock — no `**Environment:** sandbox` line.

```yaml
- ac: AC1
  type: manual
  title: "The set-up still creates and signs the signed rental Listing mandate for a story with no extra state"
  as: busy-agent
  start: "server: scripts/qa-setup.py 954 <TEST server URL> <TEST Partner Central URL>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN set, run python3 scripts/qa-setup.py 954 <TEST server URL> <TEST Partner Central URL>."
    - "Read the Mandate id, the Contract id and the label printed by the command."
    - "Sign in to Partner Central on TEST as busy-agent with scripts/qa-sign-in.py and open /mandates/<mandate id>."
    - "Run python3 scripts/qa-cleanup.py 954 <TEST server URL> <TEST Partner Central URL>."
  expect:
    - "The set-up exits 0 and prints mandate, contract and label Vérification QA #954 (fictif); neither the secret nor a token appears in its output."
    - "Partner Central shows the Mandate approved in Ville Test Occupée, with its signed Contract."
    - "The clean-up exits 0, ends that Mandate, and prints no secret or token."
  note: "The TEST server URL is given privately; never write QA_SIGN_IN_SECRET or QA_EMAIL_DOMAIN in a report."
- ac: AC2
  type: manual
  title: "The set-up for story 953 prints a contract awaiting contract-party's signature and its e-signature link"
  as: contract-party
  start: "esignature: /sign/<printed unsigned-link id>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN set, run python3 scripts/qa-setup.py 953 <TEST server URL> <TEST Partner Central URL>."
    - "Read the unsigned-mandate, unsigned-contract and unsigned-link lines printed by the command."
    - "With scripts/qa-sign-in.py contract-party <TEST server URL> <TEST E-signature portal URL> <state file>, open the E-signature portal on TEST with <state file> at the printed unsigned-link."
    - "Send GET /v1/contracts/<unsigned-contract> as contract-party."
    - "Run python3 scripts/qa-cleanup.py 953 <TEST server URL> <TEST Partner Central URL>."
  expect:
    - "The set-up exits 0 and prints unsigned-mandate, unsigned-contract and unsigned-link /sign/<id>; no secret or token appears in its output."
    - "GET /v1/contracts/<unsigned-contract> answers status PENDING_SIGNATURE with its MANDATOR contract party unsigned, and the Mandate reads PENDING_APPROVAL."
    - "The portal opens at the printed link without an e-mail or code step and shows the sign step, not \"Adresse non reconnue\"."
    - "The clean-up ends the story's mandates and their contracts."
  note: "The TEST server URL is given privately; never write the secret in a report."
- ac: AC3
  type: manual
  title: "The set-up for story 936 creates two Under-offer mandates with accepted Offers and Lease agreements (awaiting, cancelled) and prints their ids and links"
  as: busy-agent
  start: "server: scripts/qa-setup.py 936 <TEST server URL> <TEST Partner Central URL>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET, QA_EMAIL_DOMAIN, MAILPIT_SERVER_URL, MAILPIT_USER and MAILPIT_PASSWORD set, run python3 scripts/qa-setup.py 936 <TEST server URL> <TEST Partner Central URL>."
    - "Read the awaiting-mandate, awaiting-offer, awaiting-lease, awaiting-owner-link, awaiting-renter-link, cancelled-mandate, cancelled-offer, cancelled-lease, cancelled-owner-link and cancelled-renter-link lines."
    - "Sign in to Partner Central on TEST as busy-agent with scripts/qa-sign-in.py, open /mandates/<awaiting-mandate> and its Lease agreement page /mandates/<awaiting-mandate>/lease-agreement/<awaiting-lease>, then /mandates/<cancelled-mandate> and /mandates/<cancelled-mandate>/lease-agreement/<cancelled-lease>."
    - "Sign in to the E-signature portal on TEST as buyer with scripts/qa-sign-in.py and open the cancelled-renter-link; then as contract-party open the cancelled-owner-link."
    - "Run python3 scripts/qa-cleanup.py 936 <TEST server URL> <TEST Partner Central URL>."
  expect:
    - "The set-up exits 0 and prints the ten keys with ids and /sign/<id> links; no secret, token, e-mail address or Mailpit credential appears in its output."
    - "Both mandates read Sous offre in Ville Test Occupée; their Listings are published and each has an accepted Offer."
    - "The awaiting Lease agreement reads En attente de signature with the Owner signé and the Renter non signé; the cancelled one reads Annulé (Contrat de bail annulé)."
    - "Both printed cancelled links show the E-signature portal's unavailable state (Contrat indisponible, Contrat annulé, Plus rien à signer.) and no contract text."
    - "The clean-up exits 0, prints the ended offer and mandate ids, and a second run prints nothing to end."
  note: "The flow waits on the TEST Listing verify/publish jobs (every minute) and the vision/text models, within the raised before timeout; never write the credentials or the QA domain in a report. A rejected photo fixture fails the set-up naming the step; run the set-up again."
- ac: AC4
  type: manual
  title: "The buyer QA persona exists on TEST only and signs in to the E-signature portal without an e-mail code"
  as: buyer
  start: "esignature: /"
  steps:
    - "With QA_SIGN_IN_SECRET set to the TEST QA sign-in secret, run python3 scripts/qa-sign-in.py buyer <TEST server URL> <TEST E-signature portal URL> <state file>."
    - "Open the E-signature portal on TEST using <state file> as the browser storage state."
    - "Send POST /v1/qa/sign-in with X-Tenant-ID 1, the X-QA-Secret header and body {\"persona\":\"buyer\"}; decode the returned accessToken."
    - "Send GET /v1/users/<buyer userId> with that token."
  expect:
    - "The sign-in command exits 0, prints no token or secret, and writes <state file> with the __nes_access_token cookie for the TEST E-signature portal host."
    - "The portal opens signed in without the e-mail or code step; no sign-in e-mail code is sent."
    - "POST /v1/qa/sign-in answers 200 with an accessToken whose application is e-signature and whose party is the buyer Customer's; the token lasts 1 hour and a refresh is refused."
    - "GET /v1/users/<buyer userId> answers Awa Acheteur (fictif) at the QA domain; the account has E-signature access only."
  note: "The account is created by the TEST migration db/migration/test/V67_0__qa-buyer.sql, never LOCAL or PROD; never write the secret, token or domain in a report."
- ac: AC5
  type: covered
  title: "The reserved-city and QA-domain address guards stop the set-up before it creates anything"
  note: "QaSetUpScriptEndpointTest pins the other verified Agent in either reserved city, the missing QA persona as its only verified Agent, and a persona address outside QA_EMAIL_DOMAIN (a run with another domain exits non-zero naming the persona key, never the address, and creates no Mandate); the guard reads GET /v1/agents and GET /v1/users/{id}, which the TEST deployment serves unchanged."
- ac: AC6
  type: manual
  title: "The clean-up ends a story's data: accepted Offers fall through, then its labelled mandates and their contracts are cancelled"
  as: busy-agent
  start: "server: scripts/qa-cleanup.py 936 <TEST server URL> <TEST Partner Central URL>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET, QA_EMAIL_DOMAIN, MAILPIT_SERVER_URL, MAILPIT_USER and MAILPIT_PASSWORD set, run python3 scripts/qa-setup.py 936 <TEST server URL> <TEST Partner Central URL> and read its awaiting-mandate, awaiting-offer and awaiting-lease ids."
    - "Run python3 scripts/qa-cleanup.py 936 <TEST server URL> <TEST Partner Central URL> and read the ended offer and mandate ids it prints."
    - "Send GET /v1/mandates/<awaiting-mandate> and GET /v1/offers/<awaiting-offer> as busy-agent."
    - "Run the same clean-up command again for story 936."
  expect:
    - "The clean-up exits 0, prints the ended offer id and the ended mandate ids; no secret, token, e-mail address or credential appears in its output."
    - "The awaiting and cancelled mandates read CANCELLED; the accepted Offer reads OWNER_APPROVED with closedAt set; the awaiting Lease agreement reads CANCELLED; other stories' and non-QA records are unchanged."
    - "The second clean-up exits 0 and prints nothing to end."
  note: "The set-up leaves the Offer, the mandates and the Lease agreements as this script ends them; pinned by QaSetUpScriptEndpointTest."
- ac: AC7
  type: covered
  title: "The set-up ends earlier QA-labelled leftovers of any story, including Under-offer ones, and keeps the persona states"
  note: "QaSetUpScriptEndpointTest seeds open QA-labelled Mandates of two stories, an Under-offer one with an accepted Offer and an unsigned Lease agreement, and a non-labelled Mandate, then runs the set-up and asserts the leftovers are fallen through and cancelled while the non-labelled one is untouched and the personas' states unchanged; the TEST deployment serves the same endpoints."
- ac: AC8
  type: covered
  title: "Only TEST shortens the Listing verify/publish crons and raises the daily new-search cap; the profile's set-up timeout is raised; nothing else changes"
  note: "QaTestEnvironmentConfigTest reads application.yml, application-test.yml, application-prod.yml, application-qa.yml and .agents/project-profile.yaml; MandateServiceTest pins the cap at its configured value (default 3 refused, raised value allowed); a YAML change is deployed as written, no test on TEST adds anything."
- ac: AC9
  type: covered
  title: "A product contract or template change that breaks the set-up, the clean-up or the QA sign-in fails an automated test"
  note: "QaSetUpScriptEndpointTest runs the set-up and clean-up commands against the real test server and asserts every template value reached the created records (signed mandate, search mandate, Listing checklist and images, Offer, Lease agreement); QaSignInEndpointTest and QaBuyerSeedTest pin the sign-in and seed; the coverage gate runs them in every pull request."
- ac: AC10
  type: covered
  title: "The server README, AGENTS.md and CONTRIBUTING.md document the personas, the starting states and the check environment"
  note: "QaTestDataInstructionsTest reads the README, AGENTS.md and CONTRIBUTING.md and asserts the personas, the printed keys, Mailpit, the TEST overrides and the three environment variables; .github/scripts/check-agent-docs.sh enforces the 15,000-byte budget in CI; no runtime behaviour is deployed."
```
