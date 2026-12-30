# The tester signs in to the E-signature portal on TEST as a QA persona Contract party: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-010
**Story:** [#953](https://github.com/wutsi/ndopify-mono/issues/953) (`UI: no`)
**Base:** f858398d272e7e693464ddede7a66268a9d87186
**Builds on:** none

**Stands on:** #952's merged work — `QaSignInRequest`, `HttpHeader.QA_SECRET`, `QaSignInProperties` (`enabled`,
`secret`, `emailDomain`), `QaSignInLog` (`success(persona, userId)`, `denied(reason, persona = null, userId = null)`,
`REASON_*`), `QaSignInService` (`PERSONAS`, `SESSION_TTL`), the
`@ConditionalOnProperty` endpoint `QaSignInEndpoints` (`POST /v1/qa/sign-in`, in `PublicEndpoints.TENANT`),
`scripts/qa-sign-in.py`, the TEST seed `db/migration/test/V65_0__qa-personas.sql` and the TEST settings
`QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN` (Flyway placeholder `${qaEmailDomain}`). Merged: PR #949
(`QA persona` in `GLOSSARY.md`), the TEST Tenant seed
`modules/ndopify-server/src/main/resources/db/migration/test/V1_2_1__refdata-tenant.sql` (tenant 1 with
`eSignaturePortalUrl = https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com`), `ContractAccessService` and
`ContractSignerService` (every signing check), `ConfirmedEmailService` and `T_CONFIRMED_EMAIL` (hash-only),
`AccessTokenProperties` (e-signature TTL 1 hour, `nonRenewable`), the E-signature portal's `__nes_access_token`
cookie and its `e-signature`-only `JwtDecoder`
(`modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/WebCoreConfiguration.kt`), and the
Agent personas' email domain and fixture conventions of #952's plan. Paths below are relative to the repository root.

**Goal:** On TEST, bir's tester runs the one QA sign-in command naming `contract-party` with the E-signature portal
URL and opens the E-signature portal already signed in as that QA persona, a fictitious Customer whose address
already counts as confirmed. The persona is a test-only account with `e-signature` access and nothing more; the token
is an `e-signature` token for its own Party, lasts one hour and cannot be renewed; every signing check applies
unchanged; and the root `AGENTS.md` states the one TEST-only exception to the rule that only the Contract party signs.

**Architecture:** `QaSignInService.PERSONAS` gains `contract-party → ApplicationCode.E_SIGNATURE`; the endpoint's
behaviour, the request DTO's declaration, the secret header and the token issue call are #952's and unchanged. The
KDoc of `QaSignInService`, `QaSignInEndpoints` and `QaSignInRequest` names the fixed keys and a Partner Central token,
so this story brings it to the four keys and each persona's application. A new TEST-only migration
`db/migration/test/V{next}__qa-contract-party.sql` seeds the Customer persona (user, party, customer, membership,
`e-signature` access, confirmed-address hash) under the Flyway placeholder `${qaEmailDomain}`.
`scripts/qa-sign-in.py` generalises the portal argument: the tenant is matched by `partnerCentralUrl` or
`eSignaturePortalUrl`, the cookie name is derived from the returned token's `application` claim
(`partner-central` → `__npc_access_token`, `e-signature` → `__nes_access_token`), and a portal that is not the
persona's application's portal is refused before any state file is written. The root `AGENTS.md` *Contract signing*
rule gains the exception sentence. No web app, sandbox, DTO contract outside the fixed map, signing service, `AuthType`
or new route changes; no prototype (`UI: no`).

**Tech Stack:** Kotlin, Spring Boot, JPA, Flyway (TEST seed), `KVLogger`; Python 3 (the sign-in script, standard
library only); `kotlin.test`, `mockito-kotlin`, `TestRestTemplate` endpoint tests against MySQL, Maven with ktlint and
JaCoCo.

**Spec:** the enriched body of story #953 (AC1–AC8, Decisions, Dependencies, risks and assumptions, Out of scope),
PRD-010 §5.1 (E-signature portal), §5.2 (`contract-party`), §5.3 (the signing exception), §6, §7 and §9 (decisions 3,
4 and 13; the two owner inputs) on the `bir` branch
([PRD](../prd/010-test-environment-verification/README.md)), and #952's plan for everything the Agent sign-in
already pins.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/db/migration/test/V{next}__qa-contract-party.sql` | New TEST-only seed: the `contract-party` QA persona (user, Customer party, customer, membership, `e-signature` access, confirmed address); the next free version when implemented (profile `conflicts.ordered`) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt` | Add `contract-party` → `ApplicationCode.E_SIGNATURE` to `PERSONAS`; KDoc names the four fixed keys, their applications and the persona's token (#952's file) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpoints.kt` | KDoc names the four fixed keys and the persona's application token instead of the three Partner Central keys (#952's file; no behaviour change) |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/QaSignInRequest.kt` | KDoc names the four fixed keys instead of three (#952's file; declaration unchanged) |
| `scripts/qa-sign-in.py` | `<portal-url>` matched against `partnerCentralUrl` or `eSignaturePortalUrl`; the cookie from the token's `application`; refuse a portal that is not the persona's (#952's file) |
| `AGENTS.md` | Extend the *Contract signing* rule with the one TEST-only exception (within 15,000 B) |
| `modules/ndopify-server/README.md` | Extend #952's QA persona section with `contract-party` and the E-signature portal command; targeted edit under the badge block |
| `modules/ndopify-server/src/test/resources/db/test/security/QaContractPartyEndpoint.sql` | New fixture, shared by both endpoint test classes |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaContractPartySeedTest.kt` | New: AC5 |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaContractPartyEndpointTest.kt` | New: AC2, AC3, AC4, AC6, AC7 |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaContractPartyScriptEndpointTest.kt` | New: AC1 |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaContractPartyInstructionsTest.kt` | New: AC8 |

No new table or schema column: `clean.sql` already empties every table the seed and fixtures touch. No new route:
`routes.txt` already lists `POST /v1/qa/sign-in` from #952. No module other than `ndopify-server` changes (besides the
root `AGENTS.md` and the KDoc of the existing `QaSignInRequest` in `ndopify-dto`); no web app, sandbox, dto
declaration, mail, cli or web-core change.

## Global Constraints

- **API-3, API-4, API-8.** The shared contract is #952's and stays additive: no new DTO, header or error code; the
  fixed persona map gains one key on the server only. The endpoint's refusals keep #952's order and codes — secret
  (401 `AUTH_UNAUTHORIZED`) → persona (400 `HTTP_INVALID_PARAMETER`, value never echoed) → account, membership and
  application access (409 `AUTH_ACCESS_DENIED`). The README documents the fourth persona and the portal argument.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-7, TRUST-3, TRUST-5, SEC-1, SEC-2, SEC-4, SEC-5.** The sign-in is #952's
  secret-guarded public surface, unchanged; every new refusal (an e-mail address as persona, a persona without
  `e-signature` access, another tenant) has its test. The secret is never in a log line, an error, the script's argv,
  stdout or stderr. The signing exception is the product owner's decision #4 of PRD-010, recorded in the story: the
  tester signs in as the `contract-party` QA persona with that account's own `e-signature` token, whose Party is the
  Contract party's; no code path adds a bypass, an admin path or a sign-for-another route, and `ContractAccessService`,
  the consent and the `contentHash` check stay untouched.
- **OPS-19, OPS-21.** #952's enablement stands unchanged: off by default (`application.yml`), only
  `application-test.yml` reads `QA_SIGN_IN_ENABLED`, `application-prod.yml` enables nothing; this story adds no flag
  and no new configuration key.
- **TEN-1, TEN-2, TEN-4, TEN-6.** `POST /v1/qa/sign-in` stays in `PublicEndpoints.TENANT`: the tenant comes from
  `X-Tenant-ID`, the membership is read through the tenant-filtered `MembershipService`; a persona of tenant 1
  requested with tenant 2 is refused (409). The seed writes tenant 1's rows and the tests prove no cross-tenant row.
- **DATA-1, DATA-2, DATA-3, DATA-8.** The seed is a new forward migration under `db/migration/test/` — the next free
  version across the migration folders when implemented (profile `conflicts.ordered`), never an edit of #952's
  migration, which TEST has applied once #952 ships. It is TEST-only (`application.yml` and `application-prod.yml`
  never load that location, pinned by `OperatorAdminSeedConfigurationTest`), every insert is a no-op when its row
  exists, and the address uses the Flyway placeholder `${qaEmailDomain}`. The confirmed-address row stores only
  `EmailAddress.hash`'s SHA-256 hex (`SHA2(LOWER(TRIM(...)), 256)` in MySQL).
- **PRIV-1, PRIV-2, PRIV-6, PRIV-9, PRIV-13, PRIV-19.** The persona carries no identity document, image, KYC case
  or payment method; its name, address and WhatsApp number are invented and visibly fictitious; the address is on the
  owner-supplied domain (`QA_EMAIL_DOMAIN`, never committed). The sign-in logs the fixed persona key, the outcome and
  reason, the account and the tenant only — never the token, the secret or an arbitrary input. The signing exception
  touches only the fictitious QA persona of TEST (PRD-010 §9 #4); no real Customer's data enters it.
- **DRY-1, SOC-1, SOC-4, KISS-1, KISS-5, DEEP-5, DEEP-7.** One fixed persona list, on the server: the persona →
  application map decides the token, the log's known-key check reads the same map, and the script reads the cookie
  from the returned token's `application` instead of keeping a second list. Rejected alternative (DEEP-7): a second
  endpoint or an `application` request field would let a caller ask for another application on a persona; the
  persona's own application stays fixed on the server.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing test first for each new behaviour; every criterion has its `AC<n>` test
  at its level: endpoint tests against MySQL, a script test against the running test server, a seed test executing
  the migration SQL with its placeholder, a unit test for the agent-instructions rule. Assertions use `kotlin.test`,
  mocks `mockito-kotlin`.
- **DOC-2, DOC-3, DOC-4, DOC-7.** KDoc states the rules and their order, not the code; English in code and docs,
  French in the persona's name; the root `AGENTS.md` stays within its 15,000 B budget and only its *Contract signing*
  bullet changes; `modules/ndopify-server/AGENTS.md` is not edited (it defers to the root rule and sits at its
  budget); `AGENTS.md`, `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `MEMORY.md` and the PRD are
  otherwise untouched.
- **Exact persona facts:** key `contract-party`; application `e-signature`, no role; email
  `contract-party@${qaEmailDomain}`; party `Marc` `Locataire (fictif)`, `kyc_status = 'PENDING_VERIFICATION'`;
  customer WhatsApp `+237699000004`; membership of tenant 1 as that party; a `T_CONFIRMED_EMAIL` row whose
  `email_hash = EmailAddress.hash("contract-party@qa.example")` when the domain is `qa.example`; no `T_AGENT`,
  `T_KYC_CASE`, `T_KYC_IMAGE`, `T_IDENTIFICATION`, `T_PAYMENT_METHOD` or `T_AUTH_FACTOR` row.
- **Do not change:** the signing checks (`ContractAccessService`, `ContractService.sign`, `OfferAccessService`),
  `/v1/auth`, `/v1/otp`, `/v1/qa/sign-in`'s request/response/headers, `QaSignInProperties`, the web apps, the sandbox
  and its personas, `ndopify-dto`'s declarations (only `QaSignInRequest`'s KDoc changes), `ndopify-web-core`,
  `ndopify-mail`, `ndopify-cli`, any existing migration, the visit fee, the glossary or the PRD.

## Review Focus

- **The signing exception stays one exception.** No production signing code changes: the token's Party is the
  persona's Customer Party (its membership), so `ContractAccessService.ensureCanSign`'s `partyId == party.partyId`
  check and the `e-signature`-only check hold as for any Customer. A test drives the contract endpoints with the
  token the QA sign-in issued — not with a hand-minted token — so the token's party, tenant and application are the
  ones production issues. The root `AGENTS.md` sentence names the one account and TEST only; nothing in
  `modules/ndopify-server/AGENTS.md` changes.
- **One fixed list, no shadow copy.** `QaSignInService.PERSONAS` is the only persona list (`busy-agent`, `new-agent`,
  `rejected-agent` → `PARTNER_CENTRAL`; `contract-party` → `E_SIGNATURE`). #952's `QaSignInLog` keeps no key list of
  its own: `QaSignInService.signIn` passes the persona only when it is in `PERSONAS`, so the known-key check names
  `contract-party` as soon as the map gains it; `QaSignInLog.denied(reason, persona, userId)` records the account when
  known (as #952 merged it). The AC7 test pins `contract-party` as a fixed key on success and denial, the account id
  each time, and an unknown value not logged. The KDoc of `QaSignInService`, `QaSignInEndpoints` and `QaSignInRequest`
  lists the four keys and their applications (DRY-1, DOC-2).
- **The token is the persona's.** The fixed application is `e-signature` for `contract-party`:
  `AccessTokenService.create` receives `application = E_SIGNATURE`, the membership's `tenantId` and `partyId`, the
  persona's roles on its `e-signature` `T_USER_APPLICATION` (none), `SESSION_TTL = 1 hour` and `nonRenewable = true`
  (#952's call unchanged). `POST /v1/auth/refresh` answers 409 `AUTH_CREDENTIALS_EXPIRED`; `POST /v1/api-keys` answers
  403 `AUTH_ACCESS_DENIED`. No OTP is created, no `ConfirmedEmailService` write is made and no e-mail is sent by the
  sign-in.
- **The seed is TEST-only, idempotent and next-versioned.** The file lives only under `db/migration/test/`, uses
  `${qaEmailDomain}`, and inserts tenant 1's rows with `WHERE NOT EXISTS` keyed on each natural key (email,
  tenant+email, party, tenant+user, membership+application, email hash). Never edit #952's `qa-personas.sql`: TEST
  has applied it once #952 ships. It inserts no identity, KYC, payment-method or auth-factor row, and no Agent row.
  `T_CONFIRMED_EMAIL.email_hash` must equal `EmailAddress.hash("contract-party@<domain>")` (normalise: trim and
  lowercase; MySQL `SHA2(LOWER(TRIM(...)), 256)` returns the same 64 lowercase hex characters).
- **The customer link is the same Party everywhere.** `T_PARTY.email` is the persona's address; the `T_CUSTOMER`
  points at that party; the `T_MEMBERSHIP`'s `party_id` is that party; `T_USER.email` is that address (the lookup
  `QaSignInService` does is `"$persona@${properties.emailDomain}"`). `T_PARTY.kyc_status` is `PENDING_VERIFICATION`
  (what `PartyService.create` gives a wizard-created Customer), not `VERIFIED`. `T_USER_APPLICATION` leaves the
  legacy `user_id` NULL and joins the `e-signature` application by `code`, never a hard-coded id.
- **The script never guesses the portal or the cookie.** It resolves the tenant by matching the third argument
  against `partnerCentralUrl` or `eSignaturePortalUrl` (trailing slash ignored; none or several → exit 1). After the
  sign-in it decodes the token's payload **without checking the signature** (only to pick the cookie name, as the web
  apps' `JwtDecoder` reads claims; the server checks the token on every call), maps `application` to the cookie
  (`partner-central` → `__npc_access_token`, `e-signature` → `__nes_access_token`) and refuses when the portal the
  URL matched is not that application's portal. It writes the state file (`0600`, parent created when missing) only
  after the checks, keeps `QA_SIGN_IN_SECRET` in the environment only, and never prints the token or the secret.
- **The E-signature portal stays unchanged.** The portal reads only `e-signature` tokens from
  `__nes_access_token`; the `/sign/{contractPartyId}` pages show the e-mail step when signed out and *Adresse non
  reconnue* when the link is not the party's — with the state file's cookie the page is never the e-mail step.
- **`AGENTS.md` stays within its budget and nothing else moves.** Only the `- **Contract signing**` bullet gains the
  exception sentence; run `.github/scripts/check-agent-docs.sh` (`ok AGENTS.md: <size> / 15000 B`).

---

### Task 1: The TEST seed of the `contract-party` QA persona (`ndopify-server`)

**Files:**
- Create: the next free migration `modules/ndopify-server/src/main/resources/db/migration/test/V{next}__qa-contract-party.sql` (take the version above the highest in any `db/migration/` folder when implemented; profile `conflicts.ordered`; TEST-only because it lives under `db/migration/test/`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaContractPartySeedTest.kt`

**Interfaces:**
- Produces in the TEST database, idempotently: `T_USER` (`contract-party@${qaEmailDomain}`), `T_PARTY` (tenant 1, `Marc`, `Locataire (fictif)`, same email, `kyc_status = 'PENDING_VERIFICATION'`), `T_CUSTOMER` (tenant 1, that party, `whatsapp_number = '+237699000004'`), `T_MEMBERSHIP` (tenant 1, that user, that party), one `T_USER_APPLICATION` for the `e-signature` application (`T_APPLICATION.code = 'e-signature'`, no role, legacy `user_id` NULL) and one `T_CONFIRMED_EMAIL` row whose `email_hash` is the SHA-256 of the normalised address. It writes no `T_AGENT`, `T_KYC_CASE`, `T_KYC_IMAGE`, `T_IDENTIFICATION`, `T_PAYMENT_METHOD` or `T_AUTH_FACTOR` row.
- Consumes `spring.flyway.placeholders.qaEmailDomain` (#952's `application-test.yml`). Re-running the script after a row exists inserts nothing (the `V40_1__operator-admin.sql` `INSERT … SELECT … WHERE NOT EXISTS` pattern).

**Steps:**
- [ ] **Step 1:** Write the failing seed test `QaContractPartySeedTest` (extend `TenantAwareEndpointIntegrationTest`, `@Sql("/db/test/clean.sql")`; insert tenant 1 in the test, `INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code) VALUES (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM')`). Find the migration without hard-coding its version — list the classpath folder `db/migration/test` and pick the one file whose name matches `V[0-9._]+__qa-contract-party\.sql` (assert exactly one), replace `${qaEmailDomain}` with `qa.example`, and execute the text through `ScriptUtils.executeSqlScript(connection, ByteArrayResource(sql))` on the `DataSource`:

```kotlin
private fun script(): String {
    val dir = File(requireNotNull(javaClass.classLoader.getResource("db/migration/test")).toURI())
    val files = dir.listFiles { file -> Regex("""V[0-9._]+__qa-contract-party\.sql""").matches(file.name) }!!
    assertEquals(1, files.size, "db/migration/test holds one qa-contract-party migration")
    return files.single().readText().replace("\${qaEmailDomain}", "qa.example")
}
```

  Write the tests named below (assert with `jdbc.queryForObject` / `jdbc.queryForList`):
  - `` `AC5 - the TEST seed creates the contract-party QA persona with E-signature access and its confirmed address` ``: one `T_USER` with `contract-party@qa.example`; `T_PARTY` tenant 1 with that email, `first_name = 'Marc'`, `last_name = 'Locataire (fictif)'`, `kyc_status = 'PENDING_VERIFICATION'`; `T_CUSTOMER` for that party with `whatsapp_number = '+237699000004'`; `T_MEMBERSHIP` tenant 1 joining that user and that party; exactly one `T_USER_APPLICATION` for it, under the application `e-signature`, and no `T_USER_APPLICATION_ROLE` row for it; no `T_AGENT`, `T_KYC_CASE`, `T_KYC_IMAGE`, `T_IDENTIFICATION`, `T_PAYMENT_METHOD` or `T_AUTH_FACTOR` row for it; `T_CONFIRMED_EMAIL` holds `EmailAddress.hash("contract-party@qa.example")`.
  - `` `AC5 - re-applying the seed keeps one account and one customer per persona` ``: execute the script a second time; the counts of users with that email, parties, customers, memberships, user-applications and `T_CONFIRMED_EMAIL` rows are unchanged (one each).
- [ ] **Step 2:** Write the migration to make those tests pass, after `#952`'s `qa-personas.sql`:

```sql
-- #953: the `contract-party` QA persona of PRD-010 §7: the Customer who signs. TEST only (this location is loaded by
-- application-test.yml only, never by LOCAL or PROD). Its address already counts as confirmed, so a Mandate it
-- submits is dispatched without an e-mail. Every insert is a no-op when the row exists, so applying the script twice
-- keeps one account. The address comes from the Flyway placeholder ${qaEmailDomain}, the QA_EMAIL_DOMAIN the QA
-- sign-in reads at runtime.
INSERT INTO T_USER (email)
SELECT 'contract-party@${qaEmailDomain}'
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'contract-party@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Marc', 'Locataire (fictif)', 'contract-party@${qaEmailDomain}', 'PENDING_VERIFICATION'
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'contract-party@${qaEmailDomain}');

INSERT INTO T_CUSTOMER (tenant_id, party_id, whatsapp_number)
SELECT 1, p.id, '+237699000004'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'contract-party@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_CUSTOMER c WHERE c.party_id = p.id);

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'contract-party@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'e-signature'
WHERE u.email = 'contract-party@${qaEmailDomain}' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id);

INSERT INTO T_CONFIRMED_EMAIL (email_hash, confirmed_at)
SELECT SHA2(LOWER(TRIM('contract-party@${qaEmailDomain}')), 256), NOW()
WHERE NOT EXISTS (
  SELECT 1 FROM T_CONFIRMED_EMAIL WHERE email_hash = SHA2(LOWER(TRIM('contract-party@${qaEmailDomain}')), 256)
);
```

- [ ] **Step 3:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaContractPartySeedTest' -Dsurefire.failIfNoSpecifiedTests=false` (local MySQL, root, no password). Expected: green.

---

### Task 2: The `contract-party` persona in the fixed list and the signing checks (`ndopify-server`, `ndopify-dto`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpoints.kt` (KDoc only)
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/QaSignInRequest.kt` (KDoc only)
- Create: `modules/ndopify-server/src/test/resources/db/test/security/QaContractPartyEndpoint.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaContractPartyEndpointTest.kt`

**Interfaces:**
- `QaSignInService.PERSONAS` (`Map<String, String>`) gains `"contract-party" to ApplicationCode.E_SIGNATURE`; its KDoc names the four fixed keys and each one's application. `signIn(secret, persona)`, `SESSION_TTL`, `QaSignInLog.success(persona, userId)`, `QaSignInLog.denied(reason, persona, userId)` and the endpoint are unchanged (#952's signatures).
- Fixture `QaContractPartyEndpoint.sql`: tenant 1 active with `partner_central_url = 'https://ndopify-partner-central-test.example'` and `e_signature_portal_url = 'https://ndopify-esignature-test.example'`, tenant 2 (other); the QA persona key `contract-party` at `contract-party@qa.invalid` (the `qa` profile's domain, #952's `application-qa.yml`) as user 41 / party 141 / customer 41 / membership 41 with one `e-signature` `T_USER_APPLICATION` (application 4, no role) and the confirmed-address row; `busy-agent` at `busy-agent@qa.invalid` as user 42 / party 142 / membership 42 with `partner-central` access only (application 3); party 100 (`ray.sponsible@gmail.com`) for another customer's contract; contracts `c-1` (`PENDING_SIGNATURE`, content hash `1111…`, deadline `2099-06-01`) with `cp-41` (party 141, `MANDATOR`, required) and `cp-11` (party 100, `GUARANTOR`, required), and `c-2` (same shape) with `cp-21` (party 100, `MANDATOR`, required); city `T_LOCATION(2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde')`. Write the id columns and enum names as the existing `contract/SignContractEndpoint.sql` and `security/AuthenticateOtpEndpoint.sql` fixtures do.

**Steps:**
- [ ] **Step 1:** Write the fixture and the failing endpoint test `QaContractPartyEndpointTest` (extend `AuthorizationAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaContractPartyEndpoint.sql"])`, `@MockitoBean private lateinit var log: QaSignInLog`). The sign-in helpers sign in anonymously (as `OperatorAdminSeedEndpointTest.signIn` does), with the `qa` profile's secret `qa-sign-in-secret-not-for-prod` (#952) in `private const val QA_SECRET` and the header `HttpHeader.QA_SECRET`; refusals use the `ErrorResponse` helper, as #952's `QaSignInEndpointTest` does (its `QaSignInRequest` body, not a map):

```kotlin
private fun signIn(persona: String, secret: String? = QA_SECRET): ResponseEntity<AuthenticateResponse> {
    anonymousUser = true
    return try {
        rest.postForEntity(
            "/v1/qa/sign-in",
            HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
            AuthenticateResponse::class.java,
        )
    } finally {
        anonymousUser = false
    }
}

private fun refusal(persona: String, secret: String? = QA_SECRET): ResponseEntity<ErrorResponse> {
    anonymousUser = true
    return try {
        rest.postForEntity(
            "/v1/qa/sign-in",
            HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
            ErrorResponse::class.java,
        )
    } finally {
        anonymousUser = false
    }
}

private fun headers(secret: String?): HttpHeaders =
    HttpHeaders().apply { if (secret != null) set(HttpHeader.QA_SECRET, secret) }

private fun qaToken(persona: String = "contract-party"): String =
    signIn(persona).body!!.accessToken
```

  Write the tests named below (each test gets a fresh fixture from `@Sql`; drive every contract call with `` `as`(qaToken()) { … } ``):
  - `` `AC2 - contract-party signs in as an e-signature token for its own party in the tenant` ``: `signIn("contract-party")` 200; `tokenService.decode(token)` gives `getApplication() == ApplicationCode.E_SIGNATURE`, `getPartyId() == 141L`, `getUserId() == 41L`, `getTenantId() == 1L`, empty roles; the token contains no secret.
  - `` `AC2 - a missing or wrong secret is refused with 401 AUTH_UNAUTHORIZED and no token` ``: `refusal("contract-party", null)` and `refusal("contract-party", "wrong")` answer 401 `ErrorCode.AUTH_UNAUTHORIZED` with no accessToken.
  - `` `AC2 - an e-mail address or unknown persona is refused with 400 and never echoed` ``: `refusal("contract-party@qa.invalid")`, `refusal("guest")` and `refusal("")` answer 400 `ErrorCode.HTTP_INVALID_PARAMETER`, no token, and the response text contains no `contract-party@`.
  - `` `AC2 - a persona without e-signature access or of another tenant is refused with 409` ``: delete membership 41's `T_USER_APPLICATION` through `jdbc.update` then `refusal("contract-party")` → 409 `AUTH_ACCESS_DENIED`, no token; and with `overrideTenantId = 2` → 409 `AUTH_ACCESS_DENIED`, no token.
  - `` `AC3 - the contract-party token is E-signature only, lives 3600 seconds and cannot be renewed` ``: decode with `tokenService.decode` (`ApplicationCode.E_SIGNATURE`, party 141, tenant 1, no role) and `JWT.decode` (assert `Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant).seconds == 3600L` and `jwt.getClaim(AccessTokenService.CLAIM_NON_RENEWABLE).asBoolean()`); `as(token) { rest.exchange("/v1/auth/refresh", HttpMethod.POST, HttpEntity<Void>(null, HttpHeaders()), ErrorResponse::class.java) }` → 409 `AUTH_CREDENTIALS_EXPIRED`; `as(token) { rest.postForEntity("/v1/api-keys", CreateApiKeyRequest(label = "x", scope = ApiKeyScope.READ_ONLY), ErrorResponse::class.java) }` → 403 `AUTH_ACCESS_DENIED`.
  - `` `AC4 - the contract-party token reads only its own contracts` ``: `GET /v1/contracts?contract-party-id=cp-41` → 200 with only `c-1`; `GET /v1/contracts/c-1` → 200; `GET /v1/contracts/c-2` → 403 `CONTRACT_ACCESS_DENIED`; `GET /v1/contracts?contract-party-id=cp-21` → 200 with no contract (another party's contract party is filtered out, not refused); `GET /v1/contracts?party-id=100` → 403 `CONTRACT_ACCESS_DENIED`.
  - `` `AC4 - the contract-party token signs only its own contract, with the content-hash check` ``: `POST /v1/contracts/c-2/sign` with `SignContractRequest(partyId = "cp-21", contentHash = …)` (another party's contract and contract party) → 403 `CONTRACT_ACCESS_DENIED`; `POST /v1/contracts/c-1/sign` with `partyId = "cp-41"` and a wrong `contentHash` → 409 `CONTRACT_CONTENT_MISMATCH` and `cp-41` still unsigned; then the same with `c-1`'s content hash → 200, `cp-41` signed on party 141 only (`cp-11` and `cp-21` unsigned), `c-1` still `PENDING_SIGNATURE` (its second signer is missing), its `signatureHash` equals `ContractHasher.signatureHash(contract, party)` (reloaded through `ContractRepository` / `ContractPartyRepository`) and no signature evidence is in the response.
  - `` `AC6 - a mandate submitted with the contract-party address is dispatched without a confirmation e-mail` ``: as an anonymous public form (`anonymousUser = true`), `POST /v1/mandates` with a rental SEARCH mandate in city `2370201` (the `CreateMandateEndpointTest` request shape, `propertyCategory = RESIDENTIAL`, `propertyType = APARTMENT`, `price = Money(150000, "XAF", PeriodicityType.MONTHLY)`, `firstName = "Marc"`, `lastName = "Locataire (fictif)"`, `email = "contract-party@qa.invalid"`, `whatsappNumber = "+237699000004"`) → 200 `CreateMandateResponse`; reload `MandateRepository` by the id: `status == MandateStatus.PENDING_ASSIGNMENT`, `confirmationTokenHash == null`; `smtp.waitForIncomingEmail(1000, 1)` is false and `smtp.receivedMessages` is empty.
  - `` `AC7 - a sign-in and a refusal both log through QaSignInLog` ``: on success `verify(log).success("contract-party", 41L)`; on `refusal("contract-party@qa.invalid")` `verify(log).denied(QaSignInLog.REASON_UNKNOWN_PERSONA)`; with the persona's `e-signature` access deleted, `verify(log).denied(QaSignInLog.REASON_ACCESS_DENIED, "contract-party", 41L)`.
- [ ] **Step 2:** In `QaSignInService`, add `"contract-party" to ApplicationCode.E_SIGNATURE` to `PERSONAS` and update its KDoc: the four fixed keys and each one's application (`busy-agent`, `new-agent`, `rejected-agent` → Partner Central; `contract-party` → E-signature) and a token for that application, not Partner Central only. Update the KDoc of `QaSignInEndpoints` (four keys, the persona's application token, 409 on its application access) and of `QaSignInRequest` (four keys); change no declaration or behaviour. `QaSignInLog` keeps no key list of its own (`QaSignInService.signIn` passes the persona only when it is in `PERSONAS`), so it is untouched; #952's `QaSignInEndpoint.sql` is left untouched too.
- [ ] **Step 3:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaContractPartyEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: green. Then run #952's `QaSignInEndpointTest` and `QaSignInLogTest`: expected green.

---

### Task 3: The one command for the E-signature portal (`scripts/`, `ndopify-server`)

**Files:**
- Modify: `scripts/qa-sign-in.py`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaContractPartyScriptEndpointTest.kt`

**Interfaces:**
- Produces the command `python3 scripts/qa-sign-in.py <persona> <server-url> <portal-url> <state-file>`: the third argument is the persona's portal URL — Partner Central's or the E-signature portal's — matched against each active tenant's `partnerCentralUrl` or `eSignaturePortalUrl` (trailing slash ignored; none or several → exit 1). Secret from `QA_SIGN_IN_SECRET` in the environment only, never argv, stdout or stderr.
- After `POST <server-url>/v1/qa/sign-in` (`X-Tenant-ID`, `X-QA-Secret`, `{"persona":"<persona>"}`), the script decodes the returned JWT's payload without checking its signature (base64url, as the web apps read claims) and reads its `application` claim: `partner-central` → cookie `__npc_access_token` for the tenant's `partnerCentralUrl`; `e-signature` → cookie `__nes_access_token` for the tenant's `eSignaturePortalUrl`. A portal URL that is not that application's portal is refused (exit 1, message naming the persona and the portal, never the token or the secret) and no state file is written.
- The storageState shape stays #952's: one cookie for the portal URL's host, `path: "/"`, `httpOnly: true`, `secure` from the portal URL's scheme, `sameSite: "Lax"`, `expires: -1`, file mode `0600`; one confirmation line naming the persona and host.

**Steps:**
- [ ] **Step 1:** Write the failing script test `QaContractPartyScriptEndpointTest` (extend `TenantAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaContractPartyEndpoint.sql"])`, `@Value("\${local.server.port}")` for the server URL, `@TempDir` for the state, running `python3 ../../scripts/qa-sign-in.py …` from the module directory with `QA_SIGN_IN_SECRET` set in the child environment to the `qa` test secret). Write:
  - `` `AC1 - the sign-in command writes an E-signature portal cookie state for the contract-party persona` ``: run `contract-party` with portal `https://ndopify-esignature-test.example`; exit 0; parse `<state>`: one cookie named `__nes_access_token`, domain `ndopify-esignature-test.example`, path `/`, `httpOnly` true, `secure` true, `sameSite` `Lax`, `expires` -1; decode its value with `AccessTokenService`: application `e-signature`, `partyId` 141, `tenantId` 1; stdout and stderr contain neither the token nor the secret; GreenMail's inbox is empty.
  - `` `AC1 - the command keeps the Agents' Partner Central state` ``: run `busy-agent` with portal `https://ndopify-partner-central-test.example`; exit 0; one cookie `__npc_access_token`, domain `ndopify-partner-central-test.example`; its token is the `partner-central` one for party 142.
  - `` `AC1 - the command refuses a portal that is not the persona's and writes no state` ``: `contract-party` with `https://ndopify-partner-central-test.example`, `busy-agent` with `https://ndopify-esignature-test.example`, and `contract-party` with `https://unknown.example` each exit non-zero, write no state file, and print neither a token nor the secret.
- [ ] **Step 2:** Generalise `scripts/qa-sign-in.py` to the interfaces above (Python 3 standard library only: `urllib.request`, `json`, `os`, `sys`, `pathlib`, `base64`). Keep #952's secret handling, tenant resolution and state-file write; add the payload decode and the portal/application match before writing anything.
- [ ] **Step 3:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaContractPartyScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false` (python3 on `PATH`). Expected: green; then #952's `QaSignInScriptEndpointTest`. Expected: green.

---

### Task 4: The agent-instructions exception (`AGENTS.md`)

**Files:**
- Modify: `AGENTS.md` (root)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaContractPartyInstructionsTest.kt`

**Steps:**
- [ ] **Step 1:** Write the failing test `QaContractPartyInstructionsTest`, a plain unit test that reads `File("../..", "AGENTS.md")` from the module directory (the `SandboxIsolationTest` pattern) and asserts the `- **Contract signing**` bullet (from its start to the next line starting with `- **`, or the end) contains `contract-party`, `QA persona` and `TEST only`:

```kotlin
package com.wutsi.ndopify.security.server.service

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class QaContractPartyInstructionsTest {
    private val agents = File("../..", "AGENTS.md").readText()

    @Test
    fun `AC8 - the agent instructions state the TEST-only contract-party signing exception`() {
        val start = agents.indexOf("- **Contract signing**")
        assertTrue(start >= 0, "AGENTS.md has no Contract signing rule")
        val end = agents.indexOf("\n- **", start + 1)
        val rule = agents.substring(start, if (end < 0) agents.length else end)

        assertTrue("contract-party" in rule, rule)
        assertTrue("QA persona" in rule, rule)
        assertTrue("TEST only" in rule, rule)
    }
}
```

- [ ] **Step 2:** Extend the root `AGENTS.md` `- **Contract signing**` bullet, within its 15,000 B budget (currently 13,579 B), adding only this sentence:

```text
  On TEST only, bir's tester signs as the `contract-party` QA persona (PRD-010 §9 #4), that account alone, with every
  signing check unchanged.
```

  Leave `modules/ndopify-server/AGENTS.md` untouched (its *Signing and answering is the party's own act* rule defers
  to the root rule and the file sits at its byte budget).
- [ ] **Step 3:** Run `.github/scripts/check-agent-docs.sh` from the repository root. Expected: `ok   AGENTS.md: <size> / 15000 B` and every other file ok. Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaContractPartyInstructionsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: green.

---

### Task 5: The README and verification

**Files:**
- Modify: `modules/ndopify-server/README.md` (targeted edits: preserve the badge block at the top)

**Steps:**
- [ ] **Step 1:** In #952's QA persona section of `modules/ndopify-server/README.md`, add `contract-party` to the persona list (the Customer who signs, `e-signature` only, address already confirmed), say that the fourth command argument is the persona's portal URL (Partner Central's or the E-signature portal's) and that the command refuses a portal that is not the persona's, and give the E-signature portal example `python3 scripts/qa-sign-in.py contract-party <server-url> <e-signature-portal-url> <state-file>`. Change no other section.
- [ ] **Step 2:** Check `git status --porcelain` lists only the files of this plan (plus the run's `AGENTS.md` change). Run `python3 ~/.bir/kit/scripts/verify.py compile server`. Expected: compiles.
- [ ] **Step 3:** Run `python3 ~/.bir/kit/scripts/verify.py full server` (local MySQL as the repository's instructions say). Expected: ktlint, every test (the new `Qa*` tests and #952's included) and the JaCoCo coverage gate pass.

## QA

```yaml
- ac: AC1
  type: manual
  title: "One command opens the E-signature portal on TEST signed in as the contract-party QA persona, without an e-mail code"
  as: contract-party
  start: "esignature: /sign/{contractPartyId}"
  steps:
    - "With QA_SIGN_IN_SECRET set to the TEST QA sign-in secret, run scripts/qa-sign-in.py contract-party <TEST server URL> <TEST E-signature portal URL> <state file>."
    - "Open the E-signature portal on TEST with <state file> as the browser storage state, at a /sign/{contractPartyId} link."
  expect:
    - "The command exits 0, prints no token or secret, and writes <state file> with the __nes_access_token cookie for the TEST E-signature portal host."
    - "The portal opens without the e-mail or code step: a link that is not this party's shows \"Adresse non reconnue\" and \"Utiliser une autre adresse\", and a link this party is a party to shows the sign step."
    - "No sign-in e-mail code arrives; no mailbox is read."
  note: "Until story #954's set-up creates a contract for the persona, no link is its own, so the page shows Adresse non reconnue — never the e-mail step. The Agents' commands keep working with the Partner Central URL."
- ac: AC2
  type: manual
  title: "The sign-in answers an e-signature token for the contract-party QA persona, with the secret and the fixed list"
  as: contract-party
  start: "server: POST /v1/qa/sign-in"
  steps:
    - "Send POST /v1/qa/sign-in with X-Tenant-ID 1 and body {\"persona\":\"contract-party\"} and no X-QA-Secret header."
    - "Send the same request with a wrong X-QA-Secret value."
    - "Send the request with the TEST secret and body {\"persona\":\"contract-party@example.com\"}."
    - "Send the request with the TEST secret and body {\"persona\":\"contract-party\"}."
  expect:
    - "The first two answer 401 with error code urn:wutsi:ndopify:error:auth:unauthorized and no accessToken."
    - "The third answers 400 with error code urn:wutsi:ndopify:error:http:invalid-parameter and no accessToken."
    - "The fourth answers 200 with an accessToken; read as a JWT its application is e-signature and its party is the contract-party QA persona's."
  note: "Never write the secret value in a request body, command line or report; read it from QA_SIGN_IN_SECRET."
- ac: AC3
  type: covered
  title: "A contract-party QA session is E-signature only, lasts 1 hour and cannot be renewed"
  note: "QaContractPartyEndpointTest decodes the token the QA sign-in issued (application e-signature, the persona's party, tenant 1, no role), asserts a 3600-second lifetime, that POST /v1/auth/refresh answers 409 AUTH_CREDENTIALS_EXPIRED and that POST /v1/api-keys answers 403 AUTH_ACCESS_DENIED; the TEST deployment changes no code path."
- ac: AC4
  type: covered
  title: "Every signing check applies unchanged to the contract-party QA token"
  note: "QaContractPartyEndpointTest drives the contract endpoints with the QA sign-in's token: the search returns only the persona's contract, another party's contract and contract party answer 403 CONTRACT_ACCESS_DENIED, a stale contentHash answers 409 CONTRACT_CONTENT_MISMATCH, and the signature is recorded on the persona's contract party only; ContractAccessService is unchanged."
- ac: AC5
  type: covered
  title: "The contract-party QA persona exists on TEST only, with E-signature access and the product owner's domain address"
  note: "QaContractPartySeedTest executes the TEST migration SQL with the placeholder: the user, Customer party Marc Locataire (fictif), customer, membership, the e-signature application only (no role, no Agent, KYC, identity, payment-method or auth-factor row) and the confirmed-address hash; a second run keeps one account; OperatorAdminSeedConfigurationTest pins that LOCAL and PROD never load db/migration/test."
- ac: AC6
  type: manual
  title: "A Mandate submitted from the contract-party QA persona's address is dispatched at once, without a confirmation e-mail"
  as: visitor
  start: "partner-central: /find-property"
  steps:
    - "Open Partner Central on TEST at /find-property and complete the rental search wizard for Ville Test Occupée, with the contact Marc, Locataire (fictif), contract-party@<QA_EMAIL_DOMAIN>, +237699000004."
    - "Read the confirmation page."
    - "Sign in to Partner Central on TEST with the QA sign-in command for busy-agent, and read the home's assignments."
  expect:
    - "The confirmation page is \"Demande envoyée\" with \"Vous n'avez rien à confirmer\" (never \"Demande enregistrée\", which asks for an e-mail confirmation)."
    - "No confirmation e-mail is asked for or sent by the product."
    - "busy-agent's home shows the new Mandate as an assignment to accept, in Ville Test Occupée, and no other Agent is offered it."
  note: "The wizard creates invented QA data in the reserved city; QA_SIGN_IN_SECRET is read from the environment. QaContractPartyEndpointTest pins the same path through POST /v1/mandates (PENDING_ASSIGNMENT, no confirmation token, no e-mail) and QaContractPartySeedTest pins the confirmed-address row of the seed."
- ac: AC7
  type: covered
  title: "Each QA sign-in attempt is logged without its token or secret"
  note: "QaContractPartyEndpointTest verifies QaSignInLog.success(\"contract-party\", 41) on a success, denied(REASON_UNKNOWN_PERSONA) for an e-mail address and denied(REASON_ACCESS_DENIED, \"contract-party\", 41) without e-signature access; QaSignInLogTest (#952) pins the line's keys and that no token, secret or arbitrary value appears; the TEST deployment changes no code path."
- ac: AC8
  type: covered
  title: "The repository's agent instructions state the one TEST-only signing exception"
  note: "QaContractPartyInstructionsTest reads the root AGENTS.md Contract signing bullet and asserts it names the contract-party QA persona and TEST only; .github/scripts/check-agent-docs.sh enforces the byte budget in CI; no runtime behaviour is deployed."
```
