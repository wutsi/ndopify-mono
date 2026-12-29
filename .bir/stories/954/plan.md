# A check on TEST gets its own signed Mandate and cleans it up: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-010
**Story:** [#954](https://github.com/wutsi/ndopify-mono/issues/954) (`UI: no`)
**Base:** b50f980fabb699c6c6618ca234b25ced8172792a
**Builds on:** #952 ([its plan](../952/plan.md))
**Builds on:** #953 ([its plan](../953/plan.md))

**Stands on:** #952's plan (`QaSignInService`, `QaSignInEndpoints` `POST /v1/qa/sign-in`, `QaSignInProperties`,
`QaSignInLog`, `scripts/qa-sign-in.py`, the TEST seed `db/migration/test/V{next}__qa-personas.sql` with the three
Agent personas and the two reserved cities, the TEST settings `QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET` and
`QA_EMAIL_DOMAIN`, the `qa` test profile's `ndopify.qa.sign-in` settings `qa-sign-in-secret-not-for-prod` /
`qa.invalid`, and the QA persona section of `modules/ndopify-server/README.md`) and #953's plan (`contract-party` in
`QaSignInService.PERSONAS`, its TEST-only seed with the confirmed address, the portal and cookie generalisation of
`scripts/qa-sign-in.py`, and the root `AGENTS.md` *Contract signing* exception). Merged: PR #949 (`QA persona` in
`GLOSSARY.md`), the product endpoints the commands drive as the personas (`POST /v1/mandates`, `GET /v1/assignments`,
`POST /v1/assignments/{id}/accept`, `POST /v1/mandates/{id}/request-approval`, `GET /v1/mandates/{id}`,
`POST /v1/mandates/{id}/cancel`, `GET /v1/contracts/{id}`, `POST /v1/contracts/{id}/sign`, `GET /v1/agents/me`,
`GET /v1/agents`, `GET /v1/tenants`), `MandateContractGenerator`'s templates under `/mandate/contract/`,
`ContractHasher.contentHash` (SHA-256 lowercase hex of the contract content's bytes) and the local storage servlet at
`/storage` (`StorageServiceLocal`, `StorageServletLocal`). Paths below are relative to the repository root.

**Goal:** On TEST, bir's tester runs one command and gets a new signed Mandate labelled with the story it checks:
`contract-party` submits it, Dispatch assigns it to `busy-agent`, `busy-agent` accepts it and sends its contract, and
`contract-party` signs. Everything goes through the product, so every business rule applies, and all the data is
invented. The command first ends what an earlier check left, and stops when a reserved city has another verified Agent.
A second command ends what the check created, whatever its result. The invented templates live in the repository, and an
automated test fails in the pull request when a contract change breaks them.

**Architecture:** Two Python 3 standard-library commands, `scripts/qa-setup.py` and `scripts/qa-cleanup.py`, share
`scripts/qa_common.py` and are driven by one invented JSON template, `scripts/qa-templates/signed-mandate.json` (with
`{{story}}` and `{{qaEmailDomain}}` placeholders). No production code, route, DTO, table or migration changes: the
commands act as the QA personas through the product's existing endpoints. They sign in through `scripts/qa-sign-in.py`
(#952/#953, run as a subprocess so the sign-in lives in one place), reading `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN`
from the environment only. The Mandate's `comments` carries the label `Vérification QA #<story> (fictif)` that both
commands parse. Discovery of QA Mandates goes through `busy-agent`'s Assignments (`GET /v1/agents/me`,
`GET /v1/assignments`, `GET /v1/mandates/{id}`) and ending one accepts its PENDING Assignment when needed then calls
`POST /v1/mandates/{id}/cancel` (which cancels its Contract). The set-up ends open QA-labelled leftovers of any story,
checks both reserved cities hold only their QA persona as a verified Agent (`GET /v1/agents?city-id=…&kyc-status=VERIFIED`),
creates a rental Listing mandate as `contract-party` in *Ville Test Occupée*, waits for Dispatch to offer it to
`busy-agent`, accepts the Assignment, requests the contract, downloads its content, hashes it with SHA-256 and signs
as `contract-party`. The clean-up ends the open Mandates labelled for its story. An endpoint test in `ndopify-server`
runs both commands against the real test server (with a local storage pointed at the random test port), pinning the
template and the whole flow; a unit test pins the root `AGENTS.md` rule.

**Tech Stack:** Python 3 standard library only (`urllib.request`, `json`, `hashlib`, `subprocess`, `tempfile`,
`pathlib`, `re`, `base64`, `sys`, `os`); Kotlin/Spring endpoint tests with `kotlin.test`, `TestRestTemplate`,
`JdbcTemplate`, `@MockitoBean StorageServiceProvider`, `@DynamicPropertySource`; Maven with ktlint and JaCoCo.

**Spec:** the enriched body of story #954 (AC1–AC6, decisions, dependencies, risks and assumptions, out of scope),
PRD-010 §5.3 (the data rule), §5.4, §5.5, §6 (set-up and clean-up), §7 (Data) and §9 #5, #6, #14, #15 — read on the
`bir` branch: [PRD](../../prd/010-test-environment-verification/README.md). No prototype: the PRD's `UI:` is `no`.

## File Structure

| File | Change |
| --- | --- |
| `scripts/qa-templates/signed-mandate.json` | New: the invented signed-Mandate starting-state template, a `CreateMandateRequest` body with `{{story}}` and `{{qaEmailDomain}}` placeholders |
| `scripts/qa_common.py` | New: shared QA data helpers — the label format and parser, the reserved-city map, QA sign-in through `scripts/qa-sign-in.py`, tenant lookup from `/v1/tenants`, the JSON HTTP client with timeouts, `busy-agent` discovery and the ending of QA-labelled Mandates |
| `scripts/qa-setup.py` | New: the set-up command — leftovers, reserved-city guard, create, Dispatch, accept, contract, sign, output |
| `scripts/qa-cleanup.py` | New: the clean-up command — ends the story's open QA-labelled Mandates |
| `AGENTS.md` | Add the *TEST checks* rule (within 15,000 B); no other rule changes |
| `modules/ndopify-server/README.md` | Document the two commands, their arguments, environment, label and templates under #952/#953's QA persona section (targeted edit under the badge block) |
| `modules/ndopify-server/src/test/resources/db/test/security/QaSetUpScriptEndpoint.sql` | New fixture: TEST tenant URLs, the four QA personas, their accesses, the two reserved cities and their neighbourhoods, the confirmed `contract-party` address |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt` | New: AC1–AC5 through the real test server |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestDataInstructionsTest.kt` | New: AC6 |

No new table, column, route, DTO, endpoint, migration or production code: `clean.sql` already empties every table the
fixture touches. No module other than `ndopify-server`'s tests changes (besides the root `AGENTS.md` and the scripts);
no web app, sandbox, mail, cli, web-core or dto change, and `scripts/qa-sign-in.py` is not edited.

## Global Constraints

- **API-1, API-3, API-4, API-8.** No shared contract or schema changes: the template is sent as the existing
  `CreateMandateRequest` body and the commands read the existing DTOs (`CreateMandateResponse`, `SearchAssignmentResponse`,
  `GetMandateResponse`, `GetContractResponse`, `GetAgentResponse`, `SearchAgentResponse`, `SearchTenantResponse`,
  `ErrorResponse`). Error codes are never added and an error answer is reported by its code, not its internals.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-6, TRUST-3, TRUST-5, SEC-1, SEC-4, SEC-5.** Every write goes through the
  product as a QA persona with that persona's own token: `contract-party` submits and signs, `busy-agent` accepts and
  sends the contract and cancels — no admin, no operator key, no database write, no signing bypass (PRD-010 §9 #4).
  `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` come from the environment only, never argv, the repository or an output; the
  secret is passed to `scripts/qa-sign-in.py` only through the inherited environment. No token or secret appears in
  stdout, stderr, a temp file name or an error message. Every HTTP call carries an explicit timeout.
- **TEN-1, TEN-2, TEN-4, TEN-6.** The tenant comes from the persona token (`TenantContextFilter`), never a hand-written
  predicate and never an `X-Tenant-ID` header beside a token. `GET /v1/tenants?active=true` resolves the tenant whose
  `partnerCentralUrl` matches the command's third argument (trailing slash ignored), exactly one; none or several is an
  error.
- **PRIV-1, PRIV-2, PRIV-13, PRIV-19.** Every persona name, address and number is the invented QA persona's; the
  template carries no real person, phone, address or identity document. Logs and errors name ids, keys and statuses,
  never an e-mail, a token or the secret. Test data is synthetic.
- **OPS-1, OPS-2, OPS-19, OPS-21.** Every network call has a connect/read timeout; the wait for the Assignment polls with
  a bounded 60-second budget and a 0.5-second interval, never an unbounded loop. No new configuration key, flag or
  surface: the scripts use #952's TEST-only QA sign-in and read no environment value outside the two variables.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing test comes first for each new behaviour and refusal; every criterion has an
  `AC<n>` test in `QaSetUpScriptEndpointTest` or `QaTestDataInstructionsTest`, at its level: the scripts through the
  command line against the real test server, the instructions rule by a unit test. Assertions use `kotlin.test`.
- **DRY-1, DRY-3, SOC-1, KISS-1, KISS-5, DEEP-5, DEEP-7.** One place for the label format and its parser, one for the
  reserved cities, one for the QA profile and token handling, one for "find and end open QA-labelled Mandates" (shared
  by the set-up and the clean-up); sign-in stays in `scripts/qa-sign-in.py`, called as a subprocess rather than
  reimplemented (rejected alternative, DEEP-7: a second sign-in implementation in `qa_common.py` would duplicate the
  secret handling, tenant matching and refusal codes). The tests cross the seam by running the commands as a user
  does; the unit test reads the file.
- **DOC-2, DOC-3, DOC-4, DOC-7.** Code comments and script messages are English; the label and the invented data are
  French and visibly fictitious; KDoc/messages say why, not what. The commands and templates are documented in the
  server README, the TEST data rule in the root `AGENTS.md`, which stays within its 15,000-byte budget
  (`.github/scripts/check-agent-docs.sh`).
- **Exact labels, cities and template values.** Label: `Vérification QA #<story> (fictif)` in the Mandate's `comments`,
  matched with `^Vérification QA #(\d+) \(fictif\)$`. Reserved cities from #952's seed: `Ville Test Occupée` id
  `9520001` with neighbourhoods `9520011` (`Quartier Test Occupé 1`) and `9520012` (`Quartier Test Occupé 2`), expected
  verified Agent `busy-agent` (`busy-agent@<qaEmailDomain>`); `Ville Test Nouvelle` id `9520002` with neighbourhood
  `9520021` (`Quartier Test Nouveau`), expected verified Agent `new-agent` (`new-agent@<qaEmailDomain>`). Template: its
  declared city `9520001` and neighbourhood `9520011`; all values invented for the `contract-party` persona
  (`Marc`, `Locataire (fictif)`, `contract-party@{{qaEmailDomain}}`, `+237699000004`).
- **Do not change:** production server code (`modules/ndopify-server/src/main/**`, `modules/ndopify-dto/**`),
  `scripts/qa-sign-in.py`, any existing migration, the web apps, the sandbox and its personas, `ndopify-mail`,
  `ndopify-cli`, `ndopify-web-core`, `.agents/project-profile.yaml`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`,
  `ARCHITECTURE.md`, `MEMORY.md` or PRD-010.

## Review Focus

- **Everything is the product's own path as a persona.** The set-up never writes the database, never uses an admin or
  operator token, never calls an `@OpsEndpoint`, and never skips a product rule: the mandate goes through
  `POST /v1/mandates`, Dispatch offers it (`MandateCreatedEvent` → `MandateDispatcher`), the agent accepts through
  `POST /v1/assignments/{id}/accept`, sends the contract through `POST /v1/mandates/{id}/request-approval`, and
  `contract-party` signs through `POST /v1/contracts/{id}/sign` with its own `e-signature` token and the SHA-256 of the
  content it downloaded. The contract becomes `SIGNED` and the mandate `APPROVED` through `ContractSignedEvent`.
- **The label is the only thing both commands agree on, and only QA data is touched.** The template's `comments`
  carries `Vérification QA #<story> (fictif)`; `qa_common.label_story` parses the exact pattern and nothing else.
  Set-up ends every open Mandate whose label parses (any story); clean-up ends only those whose parsed story is its
  argument. A Mandate without the label is never cancelled. The label is visible on the Mandate and in the signed
  contract's *Commentaires*.
- **Discovery and ending work with the persona's rights only.** `GET /v1/agents/me` gives `busy-agent` its id;
  `GET /v1/assignments?agent-id=<id>&limit=100` (paginated by `offset`, bounded) gives every Mandate it was offered;
  `GET /v1/mandates/{id}` reads the label (403 for a Mandate it cannot read is skipped, never treated as QA). To end an
  open QA Mandate: accept its PENDING Assignment first when its `agentId` is not `busy-agent`'s (a `PENDING_ASSIGNMENT`
  mandate is the agent's only after acceptance), then `POST /v1/mandates/{id}/cancel` with
  `{"cancellationCode":"OTHER","cancellationReason":"Nettoyage d'une vérification QA"}`; the product expires a PENDING
  Assignment and cancels the Contract with the Mandate. An already `CLOSED`/`CANCELLED` Mandate is skipped. Nothing is
  deleted, no admin path is used.
- **The reserved-city guard reads and stops before creating.** After ending leftovers, the set-up queries
  `GET /v1/agents?city-id=<city>&kyc-status=VERIFIED&limit=100` for both reserved cities and requires exactly one Agent
  per city, whose party e-mail is `<expected persona>@<QA_EMAIL_DOMAIN>`: `busy-agent` in `9520001`, `new-agent` in
  `9520002`. Another verified Agent (or its absence) exits non-zero naming the city and the Agent id(s) found (never an
  e-mail), and creates no Mandate. This is the PRD-010 §8 risk guard.
- **The template is the invented data's only home.** `scripts/qa-templates/signed-mandate.json` is a JSON object of the
  `CreateMandateRequest` fields the starting state needs; the script replaces `{{story}}` and `{{qaEmailDomain}}` as
  strings, parses the JSON, and sends it. No invented value is hard-coded in the Python that creates the Mandate. A
  change to a field, enum, validation or contract/signing flow the template relies on makes `QaSetUpScriptEndpointTest`
  fail in that pull request.
- **The output never leaks a secret or a token.** Only `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` are read from the
  environment; the secret reaches `scripts/qa-sign-in.py` through the child's inherited environment, never argv,
  stdout or stderr. The temporary state file `qa-sign-in.py` writes is inside a private temporary directory and removed
  in a `finally`. The command prints only the persona key, host, ids, label and outcome. Errors name the step and the
  API error code / status.
- **The test's storage serves the content the script downloads.** The test configures local storage with
  `@DynamicPropertySource` (`ndopify.storage.local.directory` → a temp directory) and mocks
  `StorageServiceProvider` with a `StorageServiceLocal(tempDir, "/storage", port)` using `local.server.port`, so the
  contract's `contentUrl` (`http://localhost:<port>/storage/...`) is really served and the script's download and
  SHA-256 match the server's `contentHash`. The test runs commands from the module directory with
  `QA_SIGN_IN_SECRET=qa-sign-in-secret-not-for-prod` and `QA_EMAIL_DOMAIN=qa.invalid` (#952's `qa` profile settings) and
  asserts neither the secret nor a JWT ("eyJ") in the output.
- **`AGENTS.md` stays within its budget and nothing else moves.** Only the new `- **TEST checks**` bullet changes the
  root `AGENTS.md` (`check-agent-docs.sh`: `ok AGENTS.md: <size> / 15000 B`); `modules/ndopify-server/AGENTS.md`,
  `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `MEMORY.md` and the PRD are untouched. The README edit
  is targeted under its badge block.

---

### Task 1: The invented template, shared helpers and the set-up creation flow (AC1, AC5)

**Files:**
- Create: `scripts/qa-templates/signed-mandate.json`
- Create: `scripts/qa_common.py`
- Create: `scripts/qa-setup.py`
- Create: `modules/ndopify-server/src/test/resources/db/test/security/QaSetUpScriptEndpoint.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt`

**Interfaces:**
- `scripts/qa-setup.py <story-id> <server-url> <partner-central-url>` with `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN`
  in the environment. On success it prints exactly these three lines to stdout and exits 0:

  ```text
  mandate: <mandateId>
  contract: <contractId>
  label: Vérification QA #<story> (fictif)
  ```

  On any refusal or failure it prints one line to stderr naming the step and the API error code or status (never the
  secret or a token) and exits non-zero. The temporary state files are removed before exit.
- The template `scripts/qa-templates/signed-mandate.json` (the JSON is the contract with the developer; the values are
  the invented data of the first starting state):

  ```json
  {
    "propertyCategory": "RESIDENTIAL",
    "mandateType": "LISTING",
    "listingType": "RENTAL",
    "cityId": 9520001,
    "neighbourhoodIds": [9520011],
    "propertyType": "APARTMENT",
    "furnitureType": "UNFURNISHED",
    "rooms": "2",
    "parkings": "1",
    "area": 70,
    "waterTank": true,
    "electricityMeter": true,
    "roadPaved": true,
    "securityGuard": true,
    "price": {"amount": 150000, "currency": "XAF", "periodicity": "MONTHLY"},
    "securityDeposit": 2,
    "advanceRent": 3,
    "leaseTerm": 12,
    "noticePeriod": 1,
    "movingPeriod": "WITHIN_1_MONTH",
    "firstName": "Marc",
    "lastName": "Locataire (fictif)",
    "email": "contract-party@{{qaEmailDomain}}",
    "whatsappNumber": "+237699000004",
    "preferredContactPeriod": "MORNING",
    "comments": "Vérification QA #{{story}} (fictif)"
  }
  ```

  The script replaces `{{story}}` with the story number and `{{qaEmailDomain}}` with the environment value before
  `json.loads`; every key is a field of `CreateMandateRequest` (verified: `neighbourhoodIds` is the request's British
  spelling, `Money` is `{amount, currency, periodicity}`).
- `scripts/qa_common.py` exposes at least these functions and constants, used by both commands:
  - `LABEL_PATTERN = re.compile(r"^Vérification QA #(\d+) \(fictif\)$")`, `label(story: int) -> str`,
    `label_story(comments: str | None) -> int | None`.
  - `RESERVED_CITIES = {9520001: "busy-agent", 9520002: "new-agent"}`.
  - `ApiError(Exception)` carrying `status` and `code` (the `ErrorResponse`'s `error.code` when present).
  - `api(base_url, method, path, token=None, body=None, timeout=15) -> dict | list | None`: JSON over HTTP, raises
    `ApiError` on a non-2xx, accepts an empty 2xx body (accept, request-approval, cancel, sign).
  - `resolve_tenant(server_url, partner_central_url) -> dict`: `GET /v1/tenants?active=true`, matches
    `partnerCentralUrl` ignoring a trailing slash, requires exactly one and its `eSignaturePortalUrl`; returns the
    tenant JSON (`eSignaturePortalUrl` is the JSON name).
  - `sign_in(persona, server_url, portal_url) -> str`: runs `scripts/qa-sign-in.py <persona> <server-url> <portal-url>
    <state-file>` added beside `qa_common.py` via `sys.executable`, the secret inherited from the environment, in a
    private temporary directory; reads the cookie value from the state JSON and removes the directory in `finally`.
  - `claims(token) -> dict`: decodes the JWT payload (base64url, signature not checked — only to read `partyId`,
    `tenantId`, `application`, as the web apps do; the server checks every call).
  - `busy_agent(token) -> dict`: `GET /v1/agents/me` (`agent.id`, `agent.cityId`).
  - `write_json / read_json` not needed; keep only the functions the commands use (YAGNI-1).

**Steps:**
- [ ] **Step 1:** Write the fixture `QaSetUpScriptEndpoint.sql` (under
  `src/test/resources/db/test/security/`): tenant 1 `active` with `partner_central_url =
  'https://ndopify-partner-central-test.example'` and `e_signature_portal_url =
  'https://ndopify-esignature-test.example'`; the five reserved `T_LOCATION` rows of *Global Constraints*
  (`country = 'CM'`, `CITY` / `NEIGHBORHOOD`, `ascii_name` without accents); the `contract-party` QA persona (user,
  `T_PARTY` `Marc` `Locataire (fictif)` at `contract-party@qa.invalid`, `kyc_status = 'PENDING_VERIFICATION'`,
  `T_CUSTOMER` with `+237699000004`, `T_MEMBERSHIP` of tenant 1, one `T_USER_APPLICATION` for `e-signature`
  (`application_id` 4) and no role, and a `T_CONFIRMED_EMAIL` row with `SHA2(LOWER(TRIM('contract-party@qa.invalid')),
  256)`); the three Agent personas at `busy-agent@qa.invalid`, `new-agent@qa.invalid` and `rejected-agent@qa.invalid`
  (#952's seed facts: `busy-agent` and `new-agent` verified with `T_AGENT` in `9520001` / `9520002` and their
  `T_AGENT_NEIGHBORHOOD` rows, `rejected-agent` rejected in `9520001`; one `partner-central` `T_USER_APPLICATION` each,
  `application_id` 3, no role; no identity, image, payment-method, auth-factor or KYC-case row). The schema facts are
  the real tables (`T_USER`, `T_PARTY`, `T_CUSTOMER`, `T_MEMBERSHIP`, `T_USER_APPLICATION`, `T_CONFIRMED_EMAIL`,
  `T_AGENT`, `T_AGENT_NEIGHBORHOOD`, `T_LOCATION`); check each insert against `clean.sql`'s order.
- [ ] **Step 2:** Write the failing test class `QaSetUpScriptEndpointTest` in
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/` (extend
  `AuthorizationAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql",
  "/db/test/security/QaSetUpScriptEndpoint.sql"])`). Setup the storage seam and the command runner:
  - a companion `private val storageDir: Path = Files.createTempDirectory("qa-setup-storage")` with
    `@JvmStatic @DynamicPropertySource fun storage(registry: DynamicPropertyRegistry)` adding
    `ndopify.storage.local.directory` = `storageDir.toString()`;
  - `@MockitoBean private lateinit var storageProvider: StorageServiceProvider`, and in `@BeforeTest` (call
    `super.setUp()` if needed) `doReturn(StorageServiceLocal(storageDir.toString(), "/storage", port))
    .whenever(storageProvider).get()`; `@Value("\${local.server.port}") private var port: Int = 0`;
  - `private fun run(script: String, args: List<String>, env: Map<String, String> = mapOf("QA_SIGN_IN_SECRET" to
    "qa-sign-in-secret-not-for-prod", "QA_EMAIL_DOMAIN" to "qa.invalid")): RunResult` using
    `ProcessBuilder(listOf("python3", "../../scripts/$script") + args)` from the module directory (the Maven test
    working directory), capturing stdout/stderr and the exit code; `RunResult` holds `code`, `out`, `err`.
  Write:
  - `` `AC1 - the set-up command creates and signs a Mandate labelled for the story through the product` ``: run
    `qa-setup.py 954 http://localhost:$port https://ndopify-partner-central-test.example`; assert exit 0; parse
    `mandate:`, `contract:` and `label: Vérification QA #954 (fictif)` from stdout; assert `out + err` contain neither
    `qa-sign-in-secret-not-for-prod` nor `eyJ`. Through `jdbc` (or the repositories): the Mandate exists with status
    `APPROVED`, `mandate_type = 'LISTING'`, `listing_type = 'RENTAL'`, `city_id = 9520001`, `comments = 'Vérification QA
    #954 (fictif)'`, its `agent_id` is `busy-agent`'s agent and its `contract_id` is the printed contract; the
    Assignment of that Mandate to `busy-agent` is `ACCEPTED`; the Contract is `SIGNED`, has `content_hash` set, and its
    MANDATOR contract party is `contract-party`'s party and `signed = true` (the AGENT party not required to sign);
    the Contract content URL was served and the signed party's hash recomputes (`ContractHasher.signatureHash`). The
    `contract-party` Customer is the seeded one (one customer for its party).
  - `` `AC5 - every template value reaches the created Mandate, so a contract change that breaks it fails here` ``: read
    `File("../../scripts/qa-templates/signed-mandate.json")`, substitute `{{story}}` with `954` and `{{qaEmailDomain}}`
    with `qa.invalid`, parse it with Jackson or `JsonNode`/`ObjectMapper` (the test needs only the expected values) and
    run the set-up; assert the created Mandate stores every field the template sets: city (`9520001`), the
    neighbourhood (`9520011`), `property_category`, `property_type`, `furniture_type`, `rooms`, `parkings`, `area`, the
    four amenities (`water_tank`, `electricity_meter`, `road_paved`, `security_guard`), `price`/`price_periodicity_type`/
    `currency_code`, `security_deposit`, `advance_rent`, `lease_term`, `notice_period`, `moving_period`,
    `preferred_contact_period`, `comments`, and the customer party's e-mail `contract-party@qa.invalid`; assert the
    signed contract's content contains the comments label (the generated HTML is fetched from the Contract's
    `contentUrl` or its stored bytes contain it). A renamed/removed request field would be ignored by Jackson
    (`FAIL_ON_UNKNOWN_PROPERTIES: false`) and leave its value absent or unset, failing this test; a removed enum or a
    broken contract template fails the command earlier.
- [ ] **Step 3:** Create `scripts/qa-templates/signed-mandate.json` verbatim from *Interfaces*, and `scripts/qa_common.py`
  with the functions the flow needs: `api`, `resolve_tenant`, `sign_in`, `claims`, `busy_agent`, the label constants and
  helpers. Set an explicit HTTP timeout on every request (15 s). In `sign_in`, do not pass the secret in argv and do not
  print it; propagate the sign-in script's error code on failure.
- [ ] **Step 4:** Create `scripts/qa-setup.py` for the creation flow: validate the three arguments and the two required
  environment variables; sign in as `busy-agent` (portal URL = the `partner-central-url` argument); `GET /v1/agents/me`;
  resolve the tenant from `partner-central-url` and take its `eSignaturePortalUrl`; sign in as `contract-party` with
  that portal URL; read and substitute the template; `POST /v1/mandates` with the `contract-party` token (assert
  `confirmationRequired` is not `true`); poll `GET /v1/assignments?agent-id=<busyId>&mandate-id=<mandateId>&status=PENDING`
  every 0.5 s up to 60 s until one appears (a timeout exits non-zero naming the Mandate id); `POST
  /v1/assignments/{assignmentId}/accept` with the `busy-agent` token; `POST /v1/mandates/{mandateId}/request-approval`
  with the `busy-agent` token (no body); `GET /v1/mandates/{mandateId}` for its `contractId`; `GET
  /v1/contracts/{contractId}` with the `contract-party` token, find the contract party whose `partyId` is the token's
  `partyId` claim and `role = MANDATOR` (its `id` is the contract party id); download `contentUrl` (no token) and
  compute its lowercase SHA-256 hex; `POST /v1/contracts/{contractId}/sign` with `{partyId, contentHash}` as
  `contract-party`; assert `GET /v1/mandates/{mandateId}` is `APPROVED` and `GET /v1/contracts/{contractId}` is
  `SIGNED`; print the three output lines and exit 0; remove temp files in `finally`.
- [ ] **Step 5:** Run `python3 -m py_compile scripts/qa_common.py scripts/qa-setup.py` and
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (local MySQL, root, no password; the `qa` profile boots #952's QA sign-in with `qa.invalid`). Expected: green.

---

### Task 2: Leftovers and the reserved-city guard (AC2, AC3)

**Files:**
- Modify: `scripts/qa_common.py`, `scripts/qa-setup.py`
- Extend: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt`

**Interfaces:**
- `qa_common.py` adds:
  - `list_assignments(token, agent_id) -> list[dict]`: paginates `GET /v1/assignments?agent-id=<agent_id>&limit=100&offset=`
    until a page returns fewer than 100, collecting `{id, mandateId, status}`.
  - `get_mandate_or_none(token, mandate_id) -> dict | None`: `GET /v1/mandates/{id}`; `ApiError` with status 403
    returns `None` (not readable as this agent: never treated as QA data).
  - `end_mandate(token, busy_agent_id, mandate, assignments) -> str | None`: ends one open QA Mandate (see *Review
    Focus*): accept the PENDING Assignment first when `mandate.agentId` is not `busy_agent_id`'s, then
    `POST /v1/mandates/{id}/cancel` with `{"cancellationCode": "OTHER", "cancellationReason": "Nettoyage d'une
    vérification QA"}`, then `GET /v1/mandates/{id}` to confirm `CANCELLED`; returns the id as text or raises. Skips a
    `CLOSED`/`CANCELLED` Mandate.
  - `end_open_qa_mandates(token, busy_agent_id, story_id: int | None) -> list[int]`: reads `busy-agent`'s Assignments,
    loads each distinct Mandate once, keeps those whose `comments` parses with `label_story` (any story when `story_id`
    is `None`, else only that story) and is open, ends each, returns the ended ids in ascending order.
  - `check_reserved_cities(token, email_domain) -> None`: for each `(city, persona)` of `RESERVED_CITIES`, calls
    `GET /v1/agents?city-id=<city>&kyc-status=VERIFIED&limit=100` and requires exactly one Agent whose party e-mail
    equals `<persona>@<email_domain>` (case-insensitive); otherwise raises a clear error naming the city and the Agent
    id(s) found (never the e-mail).
- `qa-setup.py` runs, in this order: sign in as `busy-agent`, get its agent, **end open QA-labelled leftovers of any
  story** (printing `ended leftover mandate: <id>` per id), **check both reserved cities**, then Task 1's creation flow.

**Steps:**
- [ ] **Step 1:** Write the failing tests in `QaSetUpScriptEndpointTest` (each with a fresh `@Sql` fixture and cleanup):
  - `` `AC2 - the set-up first ends every open QA-labelled leftover of any story` ``: with `jdbc`, insert two open
    QA-labelled Mandates for `busy-agent` — one `PENDING_ASSIGNMENT` in `9520001` with a `PENDING` Assignment to
    `busy-agent` and no contract, one `APPROVED` with a `SIGNED` contract — one labelled `Vérification QA #900
    (fictif)`, the other `Vérification QA #901 (fictif)`, plus a non-labelled Mandate assigned to `busy-agent` (comments
    `Portail bleu`). Run the set-up for story 954; assert exit 0; both QA-labelled leftovers are `CANCELLED` and their
    contracts `CANCELLED`; the non-labelled Mandate is unchanged (same status, contract); the new story-954 Mandate is
    `APPROVED`; the leftover `PENDING` Assignment is no longer `PENDING` (accepted then the Mandate cancelled).
  - `` `AC3 - another verified Agent in a reserved city stops the set-up before it creates anything` ``: insert a
    second verified Agent (new party + `T_AGENT`, `kyc_status = 'VERIFIED'`, city `9520001`, neighbourhood `9520011`,
    id `77`) and run the set-up; assert exit non-zero, the combined output contains `9520001` and `77`, and the Mandate
    count is unchanged. Repeat in a second test with the extra verified Agent in `9520002` (id `78`), named after the
    same criterion; and a test where `busy-agent`'s party is set `REJECTED` (the reserved city no longer holds its QA
    persona as the only verified Agent): exit non-zero naming `9520001`, no Mandate created.
- [ ] **Step 2:** Implement the `qa_common.py` additions and the ordering in `qa-setup.py`; keep every error message
  free of e-mails, tokens and the secret. `end_mandate` must accept the PENDING Assignment when the Mandate has no agent
  yet and cancel directly when it is `busy-agent`'s; a Mandate it cannot read (403) is skipped, never cancelled.
- [ ] **Step 3:** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: green (AC1/AC5 tests too).

---

### Task 3: The clean-up command (AC4)

**Files:**
- Create: `scripts/qa-cleanup.py`
- Extend: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt`

**Interfaces:**
- `scripts/qa-cleanup.py <story-id> <server-url> <partner-central-url>` with `QA_SIGN_IN_SECRET` in the environment
  (it does not need `QA_EMAIL_DOMAIN`). It signs in as `busy-agent`, gets its agent, calls
  `end_open_qa_mandates(token, busyId, story_id)` and prints `ended mandate: <id>` per ended id in ascending order, or
  `nothing to end` when none, then exits 0. On a failure it prints the step and the API error code/status to stderr
  (never the secret or a token) and exits non-zero.

**Steps:**
- [ ] **Step 1:** Write the failing tests in `QaSetUpScriptEndpointTest`:
  - `` `AC4 - the clean-up ends the story's open QA-labelled Mandates and leaves the others` ``: run the set-up for
    story 954 and keep the printed ids; via `jdbc` insert an open QA-labelled Mandate for story 901 (`APPROVED`, no
    contract) and a non-labelled Mandate assigned to `busy-agent`; run `qa-cleanup.py 954 http://localhost:$port
    https://ndopify-partner-central-test.example`; assert exit 0, stdout lists `ended mandate: <id>` for the 954
    Mandate and no secret or `eyJ`; the 954 Mandate is `CANCELLED`, its Contract `CANCELLED`, no Assignment of it
    `PENDING`; the 901 Mandate and the non-labelled Mandate are unchanged; run the clean-up again for 954: exit 0 and
    `nothing to end`.
  - `` `AC4 - the clean-up ends a Mandate left midway through a set-up, whatever the check's result` ``: via `jdbc`
    insert a story-954 QA-labelled Mandate in `PENDING_ASSIGNMENT` with a `PENDING` Assignment to `busy-agent` and no
    contract, and another in `PENDING_APPROVAL` with a `PENDING_SIGNATURE` contract; run the clean-up for 954; assert
    exit 0, both Mandates `CANCELLED`, the second Contract `CANCELLED`, the first Assignment not `PENDING`.
- [ ] **Step 2:** Create `scripts/qa-cleanup.py` reusing `qa_common.py`; keep the same argument, environment and error
  conventions as Task 1 (valid arguments; no secret or token in output; temp state file removed in `finally`).
- [ ] **Step 3:** Run `python3 -m py_compile scripts/qa_common.py scripts/qa-setup.py scripts/qa-cleanup.py` and
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: green (AC1–AC5).

---

### Task 4: The TEST data rule, the README and their test (AC6)

**Files:**
- Modify: `AGENTS.md` (root, under *Cross-module rules*, after *Contract signing* or at the end of the bullets)
- Modify: `modules/ndopify-server/README.md` (targeted edits, badge block preserved)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestDataInstructionsTest.kt`

**Steps:**
- [ ] **Step 1:** Write the failing unit test `QaTestDataInstructionsTest` in `.../security/server/service/`, reading
  `File("../..", "AGENTS.md")` (the #953 plan's `QaContractPartyInstructionsTest` pattern) and asserting:
  - a bullet starting `- **TEST checks**` exists (from its start to the next line starting with `- **`, or the end);
  - that bullet contains `QA persona`, `invented`, `through the product`, `clean-up`, `secret` and `token`;
  - the file is at most 15,000 bytes (`readBytes().size <= 15000`).
- [ ] **Step 2:** Add this bullet to the root `AGENTS.md` (keeping the file within budget; current size 13,579 B, #953
  adds its exception sentence first):

  ```markdown
  - **TEST checks**: a story's check on TEST creates its own invented data through the product as the QA personas — never a
    migration or a database write, and never data it finds (PRD-010). Its set-up labels the data with the story and
    removes earlier leftovers; its clean-up ends it. Public evidence shows QA data only, never the secret or a token.
  ```

  Do not edit `modules/ndopify-server/AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or
  `MEMORY.md`.
- [ ] **Step 3:** In `modules/ndopify-server/README.md`, extend #952/#953's QA persona section with a *QA data on TEST*
  subsection, as a targeted edit under the badge block: the two command lines (`scripts/qa-setup.py <story-id>
  <server-url> <partner-central-url>` and `scripts/qa-cleanup.py <story-id> <server-url> <partner-central-url>`), their
  required environment variables (`QA_SIGN_IN_SECRET` for both, `QA_EMAIL_DOMAIN` for the set-up), what they do (leftover
  removal, reserved-city guard, rental Listing mandate through the product, Dispatch to `busy-agent`, contract, signature;
  clean-up ends the story's Mandates), the label `Vérification QA #<story> (fictif)`, the templates under
  `scripts/qa-templates/` with their placeholders, and that `QaSetUpScriptEndpointTest` runs them against the test server.
  Change no other section.
- [ ] **Step 4:** Run `.github/scripts/check-agent-docs.sh` from the repository root. Expected:
  `ok   AGENTS.md: <size> / 15000 B` and every other file ok. Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestDataInstructionsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: green.

---

### Task 5: Verification

**Steps:**
- [ ] **Step 1:** From the repository root run `python3 -m py_compile scripts/qa_common.py scripts/qa-setup.py
  scripts/qa-cleanup.py`; then `python3 ~/.bir/kit/scripts/verify.py format server` if needed, and
  `python3 ~/.bir/kit/scripts/verify.py compile server`. Expected: compiles.
- [ ] **Step 2:** Check `git status --porcelain` lists only the files of this plan. Run
  `python3 ~/.bir/kit/scripts/verify.py full server` (local MySQL as the repository's instructions say). Expected:
  ktlint, every test (the new `QaSetUpScriptEndpointTest` and `QaTestDataInstructionsTest` included) and the JaCoCo
  coverage gate pass. Note: `QaSetUpScriptEndpointTest` needs `python3` on `PATH`, as #952/#953's script tests do.
- [ ] **Step 3:** Confirm the tree has no `.bir/` record, no change to `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`,
  `ARCHITECTURE.md`, `MEMORY.md`, the PRD, `scripts/qa-sign-in.py`, production server code or the database migrations.

## QA

```yaml
- ac: AC1
  type: manual
  title: "One command gets a new signed Mandate on TEST, labelled with the story"
  as: busy-agent
  start: "server: scripts/qa-setup.py <story-id> <server-url> <partner-central-url>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN set, run python3 scripts/qa-setup.py 954 <TEST server URL> <TEST Partner Central URL>."
    - "Read the Mandate id and Contract id printed by the command."
    - "Signed in as busy-agent with scripts/qa-sign-in.py on TEST, send GET /v1/mandates/{id} and GET /v1/contracts/{contractId}."
    - "Open Partner Central on TEST as busy-agent at /mandates/{id}."
  expect:
    - "The command exits 0 and prints the Mandate id, the Contract id and the label Vérification QA #954 (fictif); neither the secret nor a token appears in its output."
    - "GET /v1/mandates/{id} answers status APPROVED, mandateType LISTING, listingType RENTAL, cityId 9520001, the busy-agent's agentId and comments Vérification QA #954 (fictif)."
    - "GET /v1/contracts/{contractId} answers status SIGNED with its MANDATOR contract party signed; its document shows Commentaires : Vérification QA #954 (fictif)."
    - "Partner Central shows the Mandate approved in Ville Test Occupée."
  note: "The TEST server URL and Partner Central URL are given privately; never write QA_SIGN_IN_SECRET or QA_EMAIL_DOMAIN in a report. The tenant's night window is one minute a day (06:59-07:00 tenant time): outside it Dispatch offers the Mandate at once; inside it the command exits non-zero naming the Mandate id and the next set-up or clean-up ends it once Dispatch offers it."
- ac: AC2
  type: covered
  title: "The set-up ends every earlier QA leftover before creating its own"
  note: "QaSetUpScriptEndpointTest seeds open QA-labelled Mandates of two stories and a non-labelled Mandate for busy-agent, runs the set-up against the test server and asserts the leftovers are cancelled (their contracts too and no PENDING assignment left) while the non-labelled one is untouched and the new one is approved."
- ac: AC3
  type: covered
  title: "The set-up stops before creating anything when a reserved city has another verified Agent"
  note: "QaSetUpScriptEndpointTest adds a second verified Agent in each reserved city and removes busy-agent's verified status, and asserts the command exits non-zero naming the city and the Agent id with no Mandate created; the guard only reads GET /v1/agents, which the TEST deployment serves unchanged."
- ac: AC4
  type: manual
  title: "The clean-up ends what a check created for a story, whatever its result"
  as: busy-agent
  start: "server: scripts/qa-cleanup.py <story-id> <server-url> <partner-central-url>"
  steps:
    - "After a set-up for story 954, from the repository root with QA_SIGN_IN_SECRET set, run python3 scripts/qa-cleanup.py 954 <TEST server URL> <TEST Partner Central URL>."
    - "Read the Mandate id and Contract id the set-up printed, and send GET /v1/mandates/{id} and GET /v1/contracts/{contractId} as busy-agent."
    - "Run the same clean-up command again for story 954."
  expect:
    - "The first command exits 0 and prints the ended Mandate id; neither the secret nor a token appears in its output."
    - "GET /v1/mandates/{id} answers status CANCELLED and GET /v1/contracts/{contractId} answers status CANCELLED."
    - "The second command exits 0 and prints nothing to end."
  note: "The clean-up leaves Mandates of other stories and Mandates without the QA label untouched (pinned by QaSetUpScriptEndpointTest). The TEST server URL is given privately."
- ac: AC5
  type: covered
  title: "A contract change that breaks an invented template fails an automated test"
  note: "QaSetUpScriptEndpointTest runs the set-up and clean-up commands against the real test server from scripts/qa-templates/signed-mandate.json and asserts every template value reaches the created Mandate; a breaking contract, DTO or contract-template change fails it in that pull request."
- ac: AC6
  type: covered
  title: "The agent instructions state the TEST data rule"
  note: "QaTestDataInstructionsTest reads the root AGENTS.md and asserts the TEST checks rule names the QA personas, the invented data created through the product, the clean-up and the secret and token ban, within the 15,000-byte budget enforced by check-agent-docs.sh."
```
