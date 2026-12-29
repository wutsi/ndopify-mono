# The tester signs in to Partner Central on TEST as a QA persona Agent: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-010
**Story:** [#952](https://github.com/wutsi/ndopify-mono/issues/952) (`UI: no`)
**Base:** b50f980fabb699c6c6618ca234b25ced8172792a
**Builds on:** none

**Stands on:** merged PR #949 (the `QA persona` term in `GLOSSARY.md`), the TEST tenant seed
`modules/ndopify-server/src/main/resources/db/migration/test/V1_2_1__refdata-tenant.sql` (tenant 1 and its
`partnerCentralUrl`), the TEST-only seed pattern `modules/ndopify-server/src/main/resources/db/migration/seed/V40_1__operator-admin.sql`,
the server's security plumbing (`PublicEndpoints`, `AccessTokenService` with `nonRenewable`, `TelegramWebhookEndpoints`'
conditional, constant-time secret), Partner Central's cookie name `__npc_access_token`
(`modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/WebCoreConfiguration.kt`), and the TEST
deployment's Heroku config in `.github/workflows/ndopify-server-main.yml`. Paths below are relative to the repository
root.

**Goal:** On TEST, bir's tester runs one command naming one of three QA personas and opens Partner Central already
signed in as that persona: `busy-agent` (a verified Agent who receives the checks' Mandates), `new-agent` (a verified
Agent who owns nothing) or `rejected-agent` (an Agent whose KYC was rejected). No e-mail code is sent or read. The
sign-in exists on TEST only, requires a secret, takes a persona's name from that fixed list, never opens the admin
console, lasts one hour, and logs each sign-in without its token or secret. The three accounts and their two reserved
cities exist on TEST only, the addresses on the owner-supplied e-mail domain.

**Architecture:** `ndopify-dto` adds the request DTO `QaSignInRequest` and the header name `HttpHeader.QA_SECRET`;
the response reuses `AuthenticateResponse`. `ndopify-server` adds a `security` endpoint `POST /v1/qa/sign-in`, public
by its own shared secret (`X-QA-Secret`, constant-time) and the tenant header, on the `PublicEndpoints.TENANT` list.
A new `QaSignInService` maps the fixed persona keys to `<persona>@<ndopify.qa.sign-in.email-domain>`, checks the
membership and the Partner Central access in the current tenant through the existing services, and issues a Partner
Central token with the one-hour `QaSignInService.SESSION_TTL` and `nonRenewable = true` (so `POST /v1/auth/refresh`
refuses it). `QaSignInProperties` (default `enabled: false`) fails the startup when the feature is enabled without
`secret` or `emailDomain`; `QaSignInLog` writes one `KVLogger` line per outcome without token, secret or untrusted
input. The TEST seed migration `db/migration/test/V{next}__qa-personas.sql` adds two reserved cities and their
neighbourhoods, the three Agents and their KYC cases, with the addresses from the Flyway placeholder
`${qaEmailDomain}`; `application-test.yml` maps it from `QA_EMAIL_DOMAIN`, and the TEST deploy workflow sets the
Heroku config vars (`QA_SIGN_IN_ENABLED=true`, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`). A repository script
`scripts/qa-sign-in.py` reads `QA_SIGN_IN_SECRET` from the environment, resolves the tenant from `/v1/tenants`, calls
the endpoint and writes a Playwright storageState holding the Partner Central cookie, so `bir-verify`'s command
persona auth can open Partner Central signed in. No web app, sandbox, DTO contract outside `security` or client changes
are needed; no prototype.

**Tech Stack:** Kotlin, Spring Boot, Spring Security, JPA/Flyway (TEST seed), `KVLogger`; Python 3 (the sign-in
script, standard library only); `kotlin.test`, `mockito-kotlin`, `TestRestTemplate` endpoint tests against MySQL,
`ApplicationContextRunner`; Maven with ktlint and JaCoCo.

**Spec:** the enriched body of story #952 (AC1–AC8, Decisions, Dependencies, risks and assumptions, Out of scope) and
PRD-010 §5.1 (Partner Central), §5.2 (the three Agents and the reserved cities), §6, §7 and §9 (decisions 2, 3, 14 and
the two owner inputs). No prototype: the PRD's `UI:` is `no` and the story changes no screen.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/QaSignInRequest.kt` | New: `persona: String` request of the QA sign-in (never an e-mail address) |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/common/dto/HttpHeader.kt` | Add `QA_SECRET = "X-QA-Secret"` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInProperties.kt` | New: `ndopify.qa.sign-in` (`enabled`, `secret`, `emailDomain`), startup validation |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInLog.kt` | New: the `KVLogger` sign-in line, never the token or secret |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt` | New: fixed persona list, account lookup, tenant/application checks, 1-hour non-renewable token |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpoints.kt` | New: `POST /v1/qa/sign-in`, conditional on `ndopify.qa.sign-in.enabled=true` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt` | Add `POST /v1/qa/sign-in` to `TENANT` |
| `modules/ndopify-server/src/main/resources/application.yml` | Set `ndopify.qa.sign-in.enabled: false` (off by default everywhere) |
| `modules/ndopify-server/src/main/resources/application-test.yml` | Flyway placeholder `qaEmailDomain` from `${QA_EMAIL_DOMAIN}`; `ndopify.qa.sign-in` (`enabled` from `QA_SIGN_IN_ENABLED:false`, `secret` from `QA_SIGN_IN_SECRET:`, `email-domain` from `QA_EMAIL_DOMAIN:`) |
| `modules/ndopify-server/src/main/resources/db/migration/test/V{next}__qa-personas.sql` | New TEST-only seed: two reserved cities and their neighbourhoods, the three QA persona Agents, their KYC cases (next free version, profile `conflicts.ordered`) |
| `scripts/qa-sign-in.py` | New: one command writing the Partner Central Playwright storageState for a named QA persona |
| `.github/workflows/ndopify-server-main.yml` | `deploy-test` sets `QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` on Heroku |
| `modules/ndopify-server/README.md` | Document the QA personas, the endpoint, the script and the three TEST settings |
| `modules/ndopify-server/src/test/resources/application-qa.yml` | Enable the sign-in with the test secret `qa-sign-in-secret-not-for-prod` and domain `qa.invalid` |
| `modules/ndopify-server/src/test/resources/db/test/security/QaSignInEndpoint.sql` | New fixture: TEST tenant with its Partner Central URL, the three personas and their Partner Central access |
| `modules/ndopify-server/src/test/resources/openapi/routes.txt` | Add `POST /v1/qa/sign-in` with `OpenApiRoutesTest -Dopenapi.routes.write=true` |
| Tests | `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaSignInPropertiesTest.kt`, `.../security/server/service/QaSignInLogTest.kt`, `.../security/server/service/QaPersonasSeedTest.kt`, `.../security/server/endpoint/QaSignInEndpointTest.kt`, `.../security/server/endpoint/QaSignInDisabledEndpointTest.kt`, `.../security/server/endpoint/QaSignInScriptEndpointTest.kt`, `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/QaSignInConfigTest.kt` |

No new table or schema column: `clean.sql` already empties every table the seed and fixtures touch. No module other than
`ndopify-dto` and `ndopify-server` changes, no web app, sandbox, mail, cli or web-core change.

## Global Constraints

- **API-3, API-4, API-5, API-8.** The shared contract change is additive: a new `QaSignInRequest` DTO and the
  `HttpHeader.QA_SECRET` constant; `AuthenticateResponse` is reused unchanged. The new route is documented in its
  endpoint's KDoc, appears in the default OpenAPI document and is added to `routes.txt`; the error order is documented in
  the service's KDoc and kept: secret (401) → persona (400) → account, membership and application access (409). Existing
  `ErrorCode` values are reused, no new code.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-7, TRUST-3, TRUST-5, SEC-1, SEC-2, SEC-4, SEC-5.** The sign-in is authenticated by
  its own secret on every call, compared in constant time (`MessageDigest.isEqual`); a missing or wrong secret is 401
  `AUTH_UNAUTHORIZED` with no detail. The secret is never in a URL, a log line, an error, the script's arguments or its
  output. The route exists only when `ndopify.qa.sign-in.enabled=true` and refuses to start when it is enabled without a
  secret or the e-mail domain. It validates the persona against the fixed list and never echoes an unknown submitted
  value in an error or log. Every new route has its refusal tests (no secret, wrong secret, unknown persona, missing
  access, another tenant).
- **OPS-19, OPS-21.** The sign-in is off by default (`ndopify.qa.sign-in.enabled: false`), only `application-test.yml`
  reads the environment to enable it, `application-prod.yml` does not enable it, and a missing secret or domain with
  the feature on fails the startup with a message naming the property. The TEST deploy workflow sets
  `QA_SIGN_IN_ENABLED=true` and the two secrets' Heroku config vars.
- **TEN-1, TEN-2, TEN-4, TEN-6.** `POST /v1/qa/sign-in` is a designated public tenant surface
  (`PublicEndpoints.TENANT`): the tenant comes from `X-Tenant-ID`, the filter sets `TenantContext`, and the membership
  is read through the tenant-filtered `MembershipService`. A persona of another tenant or an absent tenant is refused;
  the issued token carries the membership's tenant and party. No hand-written tenant predicate.
- **DATA-1, DATA-2, DATA-3, DATA-8.** The QA seed is a new forward migration under `db/migration/test/` (the next free
  version across the migration folders when implemented; profile `conflicts.ordered`), never an edit of an applied
  script. It is TEST-only: `application.yml` (LOCAL) and `application-prod.yml` (PROD) do not load that location.
  Every insert is a no-op when its row exists, so applying it twice keeps one account per persona. `T_LOCATION` rows
  use fixed ids in the reserved range above GeoNames/neighbourhood ids.
- **PRIV-1, PRIV-2, PRIV-13, PRIV-19.** The persona accounts hold no identity document, image or payment method; names,
  addresses and phone numbers are invented and visibly fictitious; the addresses use the owner-supplied domain
  (`QA_EMAIL_DOMAIN`, never committed). Logs carry the fixed persona key, outcome, reason, account id and tenant only —
  never the token, the secret, or a persona value that is not one of the three keys (an e-mail typed as a persona is
  never logged).
- **DRY-1, SOC-1, SOC-4, KISS-1, KISS-5, DEEP-5, DEEP-7.** One properties class, one fixed persona map, one token
  issue call, one log component, one seed script. The endpoint uses the existing `UserService`,
  `MembershipService`, `ApplicationService`, `UserApplicationService` and `AccessTokenService`; it adds no new
  authenticator to `AuthenticatorProvider` and no `AuthType`. Rejected alternative (DEEP-7): extending `/v1/auth` with a
  new `AuthType` would put a secret-protected QA path on the public sign-in contract and let an e-mail be addressed as
  a persona; a separate endpoint keyed by persona keeps the OTP path intact. Tests cross the seam by HTTP through the
  endpoint and script (`DEEP-5`); the log and properties tests are unit tests of their own surface.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing test first for each new behaviour; every criterion has an `AC<n>` test at
  its level: endpoint tests against MySQL, a script test against the running test server, a seed test executing the
  migration SQL with its placeholder, and unit tests for the properties and the log line. Assertions use `kotlin.test`,
  mocks `mockito-kotlin`.
- **DOC-2, DOC-3, DOC-4.** KDoc states the rules and their order, not the code; English in code, comments and docs,
  French in the persona names; the README carries the environment and the tester's command. No edit of `AGENTS.md`,
  `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `MEMORY.md` or the PRD.
- **Exact persona set and seed facts:** keys `busy-agent`, `new-agent`, `rejected-agent`; TEST tenant 1; reserved
  locations: `Ville Test Occupée` id `9520001` with neighbourhoods `Quartier Test Occupé 1` id `9520011` and
  `Quartier Test Occupé 2` id `9520012` (country `CM`, type `CITY` / `NEIGHBORHOOD`), `Ville Test Nouvelle` id
  `9520002` with `Quartier Test Nouveau` id `9520021`; `busy-agent` in `9520001` with both neighbourhoods,
  `rejected-agent` in `9520001` with `9520011`, `new-agent` in `9520002` with `9520021`; names `Brigitte Occupée
  (fictif)`, `Nadine Nouvelle (fictif)`, `Rémi Refusé (fictif)`; invented numbers `+237699000003`, `+237699000001`,
  `+237699000002` (the sandbox's fictitious range); `agent_type = INDEPENDANT`; `busy-agent`
  `experience_level = INTERMEDIATE`, the other two `NOVICE`; KYC case ids `qa-kyc-busy-agent`, `qa-kyc-new-agent`,
  `qa-kyc-rejected-agent`; `rejected-agent`'s case `status = REJECTED`, `error_code = IDENTIFICATION_REJECTED`, its
  party `kyc_status = REJECTED`; the two verified parties and cases `VERIFIED` with `joined_at` set on the Agent and
  `NULL` for `rejected-agent`.
- **Do not change:** `/v1/auth`, `/v1/otp`, the authenticators, `supported_auth_types`, the web apps' login or cookie
  code, the sandbox and its personas, `ndopify-web-core`, `ndopify-mail`, `ndopify-cli`, any existing migration, the
  visit fee, the glossary or the PRD.

## Review Focus

- **The feature cannot be reached outside TEST by accident.** `application.yml` has `enabled: false`;
  `application-prod.yml` has no `ndopify.qa.sign-in` block; `application-test.yml` reads `QA_SIGN_IN_ENABLED` with a
  `false` default and both `secret` and `email-domain` from the environment; the workflow sets `QA_SIGN_IN_ENABLED=true`
  only in its `deploy-test` job. With `enabled=false` the endpoint bean is absent and `POST /v1/qa/sign-in` is a 404
  `HTTP_NOT_FOUND`, not a 401 or a 500. Enabled without `secret` or `emailDomain`, `QaSignInProperties` fails the startup
  and the message names `ndopify.qa.sign-in.secret` or `ndopify.qa.sign-in.email-domain`; a missing `QA_EMAIL_DOMAIN`
  also fails the Flyway placeholder binding, naming the variable.
- **The secret is never disclosed.** Compare with `MessageDigest.isEqual` on UTF-8 bytes; treat a missing header as
  wrong; never reveal whether the secret or the persona is the problem in the same response; no secret in a URL, a log
  key, an error message, the script's argv, stdout or stderr. In the script, read `QA_SIGN_IN_SECRET` from the
  environment only and never pass it as a command-line value.
- **The persona list is fixed and the input is never an address.** `QaSignInService.PERSONAS` is the only list:
  `busy-agent`, `new-agent`, `rejected-agent`, all mapped to `ApplicationCode.PARTNER_CENTRAL`. The account is looked up
  as `"$persona@${properties.emailDomain}"`, never from a submitted e-mail; a submitted e-mail (`busy-agent@…`,
  `nobody@example.com`) is an unknown persona (400) and is not echoed in the error or the log. No OTP is created, no
  `ConfirmedEmailService` write is made, no e-mail is sent.
- **The token is Partner Central only and lasts one hour.** `AccessTokenService.create` receives the fixed
  `application = ApplicationCode.PARTNER_CENTRAL`, the membership's `tenantId` and `partyId`, the persona's roles on
  that partner-central `T_USER_APPLICATION` only (the seed grants none; never admin-console), `ttlSeconds =
  QaSignInService.SESSION_TTL.seconds.toInt()` (3600) and `nonRenewable = true`. `POST /v1/auth/refresh` answers 409
  `AUTH_CREDENTIALS_EXPIRED` for it, so Partner Central's renewal filter cannot slide the hour; an admin-console
  operation (`POST /v1/api-keys`, `@OpsEndpoint` routes) answers 403 `AUTH_ACCESS_DENIED`.
- **Tenancy follows the filter.** `POST /v1/qa/sign-in` is in `PublicEndpoints.TENANT`; `TenantContextFilter` resolves
  the tenant from `X-Tenant-ID` and sets `TenantContext` before the endpoint. `MembershipService.findByUserOrNull` is
  tenant-filtered, so a persona of tenant 1 requested with tenant 2 is refused (409 `AUTH_ACCESS_DENIED`); the token's
  tenant is the membership's tenant. No `TenantContext` is set or left by the service itself beyond the filter's own.
- **The seed is TEST-only, idempotent and leaves no identity document.** The migration lives only under
  `db/migration/test/`; every row is inserted with `WHERE NOT EXISTS` keyed on its natural key (email, tenant+email,
  tenant+user, membership+application, party for the agent, agent+neighbourhood, case id) so a second execution
  changes nothing. It inserts no `T_KYC_IMAGE`, `T_IDENTIFICATION`, `T_PAYMENT_METHOD` or `T_AUTH_FACTOR`; the two
  reserved cities carry their neighbourhoods and the Agents their `T_AGENT_NEIGHBORHOOD` rows; only `busy-agent` and
  `new-agent` are `VERIFIED`, in different cities, so each is the only verified Agent of its city. The addresses come
  from the Flyway placeholder `${qaEmailDomain}` (case-insensitive map, present in `application-test.yml`); the
  runtime `QaSignInProperties.emailDomain` reads the same `QA_EMAIL_DOMAIN`.
- **The script is one safe command.** `scripts/qa-sign-in.py <persona> <server-url> <partner-central-url> <state-file>`
  reads `QA_SIGN_IN_SECRET` from the environment, finds the tenant by matching `partnerCentralUrl` from
  `GET <server-url>/v1/tenants?active=true` (fails on none or several), calls `POST /v1/qa/sign-in` with
  `X-Tenant-ID`, `X-QA-Secret` and `{"persona":"<persona>"}`, then writes the storageState with the cookie
  `__npc_access_token` for the Partner Central URL's host (`path: /`, `httpOnly: true`, `secure` on https,
  `sameSite: Lax`, `expires: -1`, file mode `0600`). It exits non-zero on a missing secret, an unresolved tenant or a
  refused sign-in, keeps the server's error code in its message, and never prints the token or the secret. No secret or
  TEST URL is committed; the profile's `auth.run` will pass the persona, the two URLs and `{state}` (story #955).
- **The log line is safe and complete.** `QaSignInLog.success(persona, userId)` writes `qa_sign_in_outcome=success`,
  `qa_sign_in_persona=<fixed key>`, `user_id`, `tenant_id`; `denied(reason, persona)` writes
  `qa_sign_in_outcome=denied`, `qa_sign_in_reason=<invalid_secret|unknown_persona|access_denied>`, the persona only when
  it is one of the three fixed keys, and `tenant_id`. It is flushed before a denial is thrown (the `ApiKeyLog` pattern).
  It never receives the token, the secret or an arbitrary string.
- **OpenAPI and docs stay true.** `routes.txt` gains `POST /v1/qa/sign-in` through `OpenApiRoutesTest` (the qa profile
  enables the endpoint, so the route is in the default OpenAPI document); the sandbox parity test still passes because
  the sandbox serves no such route. `modules/ndopify-server/README.md` lists `QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET`
  and `QA_EMAIL_DOMAIN` among the deployed profile's settings and documents the personas and the script.

---

### Task 1: The QA sign-in contract (`ndopify-dto`)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/QaSignInRequest.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/common/dto/HttpHeader.kt`

**Interfaces:**
- Produces `QaSignInRequest(val persona: String = "")`, the body of `POST /v1/qa/sign-in`: the fixed persona key, never an
  e-mail address.
- Produces `HttpHeader.QA_SECRET = "X-QA-Secret"`, the header carrying the QA sign-in secret.
- Consumes nothing; the response is the existing `AuthenticateResponse(accessToken)`.

**Steps:**
- [ ] **Step 1:** Create `QaSignInRequest.kt` with this declaration and its KDoc (the fixed keys, never an address, no
  validation annotation so the endpoint checks the secret before the persona):

```kotlin
package com.wutsi.ndopify.security.dto

/**
 * Request of the TEST-only QA persona sign-in (`POST /v1/qa/sign-in`): the persona's fixed key (`busy-agent`,
 * `new-agent` or `rejected-agent`), never an e-mail address.
 */
data class QaSignInRequest(
    val persona: String = "",
)
```

- [ ] **Step 2:** Add `const val QA_SECRET = "X-QA-Secret"` to `HttpHeader` beside the other custom headers.
- [ ] **Step 3:** Run `python3 ~/.bir/kit/scripts/verify.py compile dto` from the repository root. Expected: it
  compiles (no test exists in `ndopify-dto`).

---

### Task 2: The TEST personas and their reserved cities (`ndopify-server`, TEST seed)

**Files:**
- Create: the next free migration `modules/ndopify-server/src/main/resources/db/migration/test/V{next}__qa-personas.sql` (take the version above the highest in any `db/migration/` folder when implemented; profile `conflicts.ordered`; it is TEST-only because it is under `db/migration/test/`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaPersonasSeedTest.kt`

**Interfaces:**
- Produces in the TEST database, idempotently: the two reserved cities and their neighbourhoods (`T_LOCATION`, ids in
  the *Global Constraints*); the three `T_USER` rows (`<key>@${qaEmailDomain}`), their `T_PARTY` rows, `T_MEMBERSHIP`
  rows (tenant 1), `T_USER_APPLICATION` rows for `T_APPLICATION.code = 'partner-central'` (no role, no admin-console
  access), `T_AGENT` rows in their city, `T_AGENT_NEIGHBORHOOD` rows and `T_KYC_CASE` rows (`qa-kyc-<key>`). None of
  the identities/images/payment-method/auth-factor tables is written.
- The file uses the Flyway placeholder `${qaEmailDomain}` in the three addresses; Flyway replaces it from
  `spring.flyway.placeholders.qaEmailDomain`. Re-running the script after a row exists inserts nothing (the
  `V40_1__operator-admin.sql` pattern: `INSERT … SELECT … WHERE NOT EXISTS`).

**Steps:**
- [ ] **Step 1:** Write the failing seed test `QaPersonasSeedTest` (extend `TenantAwareEndpointIntegrationTest`, with
  `@Sql("/db/test/clean.sql")` and a small tenant row inserted from the test as the TEST migration does): read the
  migration file from the classpath, replace `${qaEmailDomain}` with `qa.example`, execute it through `ScriptUtils` over
  a `ByteArrayResource` on the test `DataSource`. Write the tests named below:
  - `` `AC7 - the TEST seed creates the three QA persona Agents with their KYC states and partner-central access` ``:
    three users/parties/agents/memberships with the addresses `busy-agent@qa.example`, `new-agent@qa.example`,
    `rejected-agent@qa.example`; party and case statuses `VERIFIED`, `VERIFIED`, `REJECTED` (rejected's case error code
    `IDENTIFICATION_REJECTED`); only the partner-central `T_USER_APPLICATION` rows, no `T_USER_APPLICATION_ROLE`, no
    `T_KYC_IMAGE`, `T_IDENTIFICATION`, `T_PAYMENT_METHOD` or `T_AUTH_FACTOR` row for them; `joined_at` set for the two
    verified agents and null for `rejected-agent`.
  - `` `AC8 - busy-agent and new-agent are each the only verified Agent of a reserved city` ``: the five `T_LOCATION`
    rows with their names/types/parents; `busy-agent` in `9520001` with `9520011` and `9520012`, `rejected-agent` in
    `9520001` with `9520011`, `new-agent` in `9520002` with `9520021`; the query for verified Agents (`T_PARTY.kyc_status
    = 'VERIFIED'`) in `9520001` returns `busy-agent` only and in `9520002` returns `new-agent` only.
  - `` `AC7 - re-applying the seed keeps one account and one agent per persona` ``: execute the script a second time;
    the counts of users, parties, memberships, user-applications, agents, neighbourhood links, KYC cases and locations
    are unchanged.
- [ ] **Step 2:** Write the migration to make those tests pass: the five `T_LOCATION` rows (with `ascii_name`
  `Ville-Test-Occupee`, `Quartier-Test-Occupe-1`, `Quartier-Test-Occupe-2`, `Ville-Test-Nouvelle`,
  `Quartier-Test-Nouveau`, `country = 'CM'`, `population`/coordinates left null), then for each persona the user,
  party, membership, partner-central application access, agent, neighbourhood links and KYC case with the facts pinned
  in *Global Constraints*. Join `T_APPLICATION` by `code = 'partner-central'`, never by a hard-coded id; key every
  `WHERE NOT EXISTS` on the natural key named in *Review Focus*. A plain `CREATE` is not written: no schema change.
- [ ] **Step 3:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaPersonasSeedTest' -Dsurefire.failIfNoSpecifiedTests=false` (local MySQL, root, no password). Expected: green.

---

### Task 3: Configuration, startup validation and the audit line (`ndopify-server`, security)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInProperties.kt`, `.../security/server/service/QaSignInLog.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`, `.../application-test.yml`, `modules/ndopify-server/src/test/resources/application-qa.yml`
- Tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaSignInPropertiesTest.kt`, `.../security/server/service/QaSignInLogTest.kt`, `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/QaSignInConfigTest.kt`

**Interfaces:**
- Produces `QaSignInProperties(enabled: Boolean = false, secret: String = "", emailDomain: String = "")` bound to
  `ndopify.qa.sign-in`; its `init` requires a non-blank `secret` and `emailDomain` when `enabled` is true, with
  messages naming the two keys. It is registered by `QaSignInService`'s `@EnableConfigurationProperties` (Task 4), so
  an enabled feature binds and validates at startup:

```kotlin
package com.wutsi.ndopify.security.server.service

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("ndopify.qa.sign-in")
data class QaSignInProperties(
    val enabled: Boolean = false,
    val secret: String = "",
    val emailDomain: String = "",
) {
    init {
        if (enabled) {
            require(secret.isNotBlank()) {
                "ndopify.qa.sign-in.secret must be set when ndopify.qa.sign-in.enabled is true"
            }
            require(emailDomain.isNotBlank()) {
                "ndopify.qa.sign-in.email-domain must be set when ndopify.qa.sign-in.enabled is true"
            }
        }
    }
}
```

- Produces `QaSignInLog.success(persona: String, userId: Long)` and
  `QaSignInLog.denied(reason: String, persona: String? = null)`, the constants `SUCCESS`, `DENIED`,
  `REASON_INVALID_SECRET`, `REASON_UNKNOWN_PERSONA`, `REASON_ACCESS_DENIED`. The line keys are `qa_sign_in_outcome`,
  `qa_sign_in_reason`, `qa_sign_in_persona`, `user_id`, `tenant_id`; it calls `logger.log()` before returning and
  before a denial throws.
- Produces the settings: `application.yml` `ndopify.qa.sign-in.enabled: false`; `application-test.yml`
  `spring.flyway.placeholders.qaEmailDomain: ${QA_EMAIL_DOMAIN}` and
  `ndopify.qa.sign-in.enabled: ${QA_SIGN_IN_ENABLED:false}`, `secret: ${QA_SIGN_IN_SECRET:}`,
  `email-domain: ${QA_EMAIL_DOMAIN:}`; `application-qa.yml` (test) `enabled: true`,
  `secret: qa-sign-in-secret-not-for-prod`, `email-domain: qa.invalid`.

**Steps:**
- [ ] **Step 1:** Write the failing tests:
  - `QaSignInPropertiesTest`: the defaults are disabled with blank secret and domain; enabled with a blank secret fails
    with a message naming `ndopify.qa.sign-in.secret`; enabled with a blank domain fails naming
    `ndopify.qa.sign-in.email-domain`; enabled with both is valid. Use an `ApplicationContextRunner` over a nested
    `@Configuration @EnableConfigurationProperties(QaSignInProperties::class)` with
    `ndopify.qa.sign-in.enabled=true` and no secret, asserting the context fails with that message (startup fails).
  - `QaSignInLogTest` (the `ApiKeyLogTest` pattern: `DefaultKVLogger(slf4j, LoggerEncoder())`, mock `org.slf4j.Logger`,
    `TenantContext.set(1)`): `` `AC6 - success names the persona, account and tenant, never the token or secret` ``
    asserts the line `qa_sign_in_outcome=success qa_sign_in_persona=busy-agent tenant_id=1 user_id=7` and that a token
    and the secret passed nowhere near the class do not appear; `` `AC6 - denial names the reason and a fixed persona
    only, never an unknown input` `` asserts `denied(REASON_UNKNOWN_PERSONA)` has no persona key and
    `denied(REASON_INVALID_SECRET, "busy-agent")` has the fixed key, and no secret.
  - `QaSignInConfigTest` (the `OperatorAdminSeedConfigurationTest` pattern with `YamlPropertySourceLoader`):
    `` `AC5 - the base and production configs keep the QA sign-in off and only TEST reads the environment` ``: base
    `application.yml` has `ndopify.qa.sign-in.enabled` `false`; `application-prod.yml` has no `ndopify.qa.sign-in`
    block; `application-test.yml` has the three `ndopify.qa.sign-in` values from `QA_SIGN_IN_ENABLED` /
    `QA_SIGN_IN_SECRET` / `QA_EMAIL_DOMAIN` (with `enabled` defaulting to `false`) and the Flyway placeholder
    `qaEmailDomain` from `QA_EMAIL_DOMAIN`.
- [ ] **Step 2:** Write `QaSignInProperties`, `QaSignInLog` and the three YAML edits to make the tests pass. Keep the
  `application-test.yml` addition inside the existing `spring.flyway` and `ndopify` blocks, and the `application-qa.yml`
  one inside its existing `ndopify` block.
- [ ] **Step 3:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSignInPropertiesTest,QaSignInLogTest,QaSignInConfigTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: green.

---

### Task 4: The sign-in service, endpoint and route pin (`ndopify-server`, security)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt`, `.../security/server/endpoint/QaSignInEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt`, `modules/ndopify-server/src/test/resources/openapi/routes.txt`
- Tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpointTest.kt`, `.../security/server/endpoint/QaSignInDisabledEndpointTest.kt`
- Fixtures: `modules/ndopify-server/src/test/resources/db/test/security/QaSignInEndpoint.sql`

**Interfaces:**
- Produces `POST /v1/qa/sign-in`, in `PublicEndpoints.TENANT`, only while `ndopify.qa.sign-in.enabled=true`
  (`@ConditionalOnProperty` on both the endpoint and the service). Headers: `X-Tenant-ID` (from the tenant filter),
  `X-QA-Secret` (optional at the annotation, so a missing secret is 401, not 400); body `QaSignInRequest`; 200
  `AuthenticateResponse(accessToken)`.
- Produces `QaSignInService.signIn(secret: String?, persona: String): String`, its `PERSONAS` map
  (`busy-agent`, `new-agent`, `rejected-agent` → `ApplicationCode.PARTNER_CENTRAL`) and `SESSION_TTL =
  Duration.ofHours(1)`. Its KDoc states the order: secret (401 `AUTH_UNAUTHORIZED`), fixed persona (400
  `HTTP_INVALID_PARAMETER`, no value echoed), user + tenant membership + partner-central application access (409
  `AUTH_ACCESS_DENIED`). It calls `tokenService.create(application = PERSONAS[persona]!!, userId = user.id ?: -1,
  roles = userApplication.roles.map { it.code }.toTypedArray(), tenantId = membership.tenantId,
  partyId = membership.party?.id, ttlSeconds = SESSION_TTL.seconds.toInt(), nonRenewable = true)`. It writes nothing
  to the database and sends no e-mail.
- The endpoint's signature:

```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.QaSignInRequest
import com.wutsi.ndopify.security.server.service.QaSignInService
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/v1/qa")
@ConditionalOnProperty(name = ["ndopify.qa.sign-in.enabled"], havingValue = "true")
class QaSignInEndpoints(private val service: QaSignInService) {
    @PostMapping("/sign-in")
    fun signIn(
        @RequestHeader(value = HttpHeader.QA_SECRET, required = false) secret: String?,
        @RequestBody request: QaSignInRequest,
    ): AuthenticateResponse = AuthenticateResponse(service.signIn(secret, request.persona))
}
```

**Steps:**
- [ ] **Step 1:** Write the fixture `QaSignInEndpoint.sql`: tenant 1 active with `partner_central_url =
  'https://ndopify-partner-central-test.example'`, tenant 2 (so the other-tenant test can select it), the three
  personas of Task 2 at `@qa.invalid` with their parties, memberships (tenant 1), partner-central `T_USER_APPLICATION`
  rows and Agents/KYC cases (the subset the endpoint reads), and an extra party-less user with no partner-central access
  if needed for the access-denial case. `clean.sql` already clears these tables; the fixture starts from it.
- [ ] **Step 2:** Write the failing endpoint tests and the disabled test:
  - `QaSignInEndpointTest` (extend `TenantAwareEndpointIntegrationTest`, `@Sql` the clean + fixture; `@MockitoBean
  QaSignInLog` to capture the log calls; the endpoint is enabled by `application-qa.yml`):
    - `` `AC2 - each fixed QA persona signs in as its own partner-central Agent in the tenant` ``: for each of the
      three keys, `POST /v1/qa/sign-in` with `X-QA-Secret` the test secret answers 200; `AccessTokenService.decode`
      gives that persona's user, party, tenant 1 and `ApplicationCode.PARTNER_CENTRAL`; the secret never appears in
      the response.
    - `` `AC2 - a missing or wrong secret is refused with 401 AUTH_UNAUTHORIZED and no token` ``: no header, empty
      header and a wrong value each answer 401 with `ErrorCode.AUTH_UNAUTHORIZED`, no `accessToken`, and the log records
      `REASON_INVALID_SECRET`.
    - `` `AC2 - an unknown persona or an e-mail address is refused with 400 HTTP_INVALID_PARAMETER` ``: `guest`,
      `busy-agent@qa.invalid` and a blank persona answer 400 with `ErrorCode.HTTP_INVALID_PARAMETER`, no token, and the
      submitted value is absent from the response and the log.
    - `` `AC2 - a fixed persona without partner-central access or in another tenant is refused with 409` ``: remove the
      persona's `T_USER_APPLICATION` (via a `@Sql` statement or update) and call with the valid secret → 409
      `AUTH_ACCESS_DENIED`; with `overrideTenantId = 2` and the tenant-2 row → 409 `AUTH_ACCESS_DENIED`; no token.
    - `` `AC3 - a QA persona token is partner-central only and opens no admin-console operation` ``: decode asserts the
      application and that no role is `admin`; calling `POST /v1/api-keys` with the token as `Authorization: Bearer`
      answers 403 `AUTH_ACCESS_DENIED`.
    - `` `AC4 - the token lives 3600 seconds and cannot be renewed` ``: `JWT.decode` asserts
      `expiresAt - issuedAt == 3600 s`; `POST /v1/auth/refresh` with the token answers 409
      `AUTH_CREDENTIALS_EXPIRED`.
    - `` `AC1 - signing in sends no e-mail code` ``: after a successful sign-in, the GreenMail inbox has no message
      (`smtp.receivedMessages` empty) and no `T_AUTH_FACTOR` row was added for the persona.
    - `` `AC6 - a sign-in and a refusal both log through QaSignInLog` ``: verify the mocked log's `success(persona,
      userId)` on a success and `denied(reason, persona)` on the refusals.
  - `QaSignInDisabledEndpointTest` (`@TestPropertySource(properties = ["ndopify.qa.sign-in.enabled=false"])`, the same
    fixture): `` `AC5 - the sign-in route is absent when the feature is disabled` ``: `POST /v1/qa/sign-in` with the
    tenant header and any secret answers 404 `HTTP_NOT_FOUND` and no token.
- [ ] **Step 3:** Add `matcher.matcher(HttpMethod.POST, "/v1/qa/sign-in")` to `PublicEndpoints.TENANT`; write
  `QaSignInService` and `QaSignInEndpoints` with the declarations above. The endpoint and the service are both
  `@ConditionalOnProperty(name = ["ndopify.qa.sign-in.enabled"], havingValue = "true")`; the service carries
  `@EnableConfigurationProperties(QaSignInProperties::class)`. On each outcome call `QaSignInLog` before throwing or
  returning.
- [ ] **Step 4:** Refresh the pinned routes:
  `mvn -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false`, then check `git diff modules/ndopify-server/src/test/resources/openapi/routes.txt` adds
  exactly `POST /v1/qa/sign-in`.
- [ ] **Step 5:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSignInEndpointTest,QaSignInDisabledEndpointTest,OpenApiRoutesTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: green.

---

### Task 5: The one command and its documentation (`scripts/`, `ndopify-server` README)

**Files:**
- Create: `scripts/qa-sign-in.py`
- Modify: `modules/ndopify-server/README.md`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInScriptEndpointTest.kt`

**Interfaces:**
- Produces the command `python3 scripts/qa-sign-in.py <persona> <server-url> <partner-central-url> <state-file>`;
  the secret comes from the environment variable `QA_SIGN_IN_SECRET`, never argv, stdout or stderr. It calls
  `GET <server-url>/v1/tenants?active=true`, matches the active tenant whose `partnerCentralUrl` equals
  `<partner-central-url>` (trailing slash ignored; none or several → exit 1), calls `POST <server-url>/v1/qa/sign-in`
  with `X-Tenant-ID`, `X-QA-Secret` and `{"persona":"<persona>"}`, and writes the Playwright storageState to
  `<state-file>` (mode `0600`, parent created if missing):

```json
{
  "cookies": [
    {
      "name": "__npc_access_token",
      "value": "<the returned accessToken>",
      "domain": "<host of partner-central-url>",
      "path": "/",
      "expires": -1,
      "httpOnly": true,
      "secure": true,
      "sameSite": "Lax"
    }
  ],
  "origins": []
}
```

  `secure` is taken from the URL's scheme; it prints one confirmation line naming the persona and host, never the token
  or secret. A missing secret, an unresolved tenant, a refused sign-in or a malformed answer exits non-zero with a
  message naming the error code (never the token or secret) and leaves no state file.
- The README gains the three TEST settings in the deployed profile's list and a short section on the QA persona
  sign-in: the three keys, the endpoint and secret header, the script invocation (with `{state}` for the profile's
  command auth), the owner-supplied `QA_EMAIL_DOMAIN` and `QA_SIGN_IN_SECRET` and the TEST URLs never committed.

**Steps:**
- [ ] **Step 1:** Write the failing script test `QaSignInScriptEndpointTest` (extend `TenantAwareEndpointIntegrationTest`,
  `@Sql` clean + `QaSignInEndpoint.sql`, `@Value("\${local.server.port}")` for the server URL, `@TempDir` for state):
  - `` `AC1 - the sign-in command writes a Partner Central cookie state for the named persona` ``: run
    `python3 ../../scripts/qa-sign-in.py busy-agent http://localhost:<port> https://ndopify-partner-central-test.example <state>`
    from the module directory with `QA_SIGN_IN_SECRET` set in the child environment to the qa test secret; assert exit
    0; parse `<state>`: one cookie named `__npc_access_token`, domain
    `ndopify-partner-central-test.example`, path `/`, `httpOnly` true, `secure` true, `sameSite` `Lax`, `expires` -1;
    decode its value with `AccessTokenService`: the busy persona's Partner Central token; stdout and stderr contain
    neither the token nor the secret.
  - `` `AC1 - the command fails cleanly without the secret or for an unknown persona` ``: with `QA_SIGN_IN_SECRET`
    removed, exit non-zero and no state file; with a valid secret and persona `nobody`, exit non-zero, stderr names
    `http:invalid-parameter`, no state file, no token printed.
  - `` `AC1 - the command reads no e-mail code` ``: after the successful command, the GreenMail inbox is empty.
- [ ] **Step 2:** Write `scripts/qa-sign-in.py` (Python 3 standard library: `urllib.request`, `json`, `os`, `sys`,
  `pathlib`, `urllib.parse`) to make the test pass, with the usage and behavior above. Use `os.open(..., 0o600)` for the
  state file; never log the secret or token.
- [ ] **Step 3:** Update `modules/ndopify-server/README.md` as described. Add no agent-instructions file.
- [ ] **Step 4:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSignInScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false` (python3 must be on `PATH`). Expected: green.

---

### Task 6: TEST deployment settings and verification

**Files:**
- Modify: `.github/workflows/ndopify-server-main.yml` (`deploy-test` job only)

**Steps:**
- [ ] **Step 1:** In `deploy-test`'s *Prepare Heroku Files* step, add `QA_SIGN_IN_ENABLED: "true"`,
  `QA_SIGN_IN_SECRET: ${{secrets.QA_SIGN_IN_SECRET}}` and `QA_EMAIL_DOMAIN: ${{secrets.QA_EMAIL_DOMAIN}}` to the step's
  `env`, and `heroku config:set --app "$HEROKU_APP" QA_SIGN_IN_ENABLED="$QA_SIGN_IN_ENABLED" QA_SIGN_IN_SECRET="$QA_SIGN_IN_SECRET" QA_EMAIL_DOMAIN="$QA_EMAIL_DOMAIN"`
  beside the other config lines. Do not touch `ndopify-server-pr.yml` or the other modules' workflows.
- [ ] **Step 2:** Check no unrelated file changed: `git status --porcelain` lists only the files of this plan.
- [ ] **Step 3:** Run from the repository root
  `python3 ~/.bir/kit/scripts/verify.py format dto server` (if formatting is needed) then
  `python3 ~/.bir/kit/scripts/verify.py compile dto` and `python3 ~/.bir/kit/scripts/verify.py compile server`.
  Expected: both compile.
- [ ] **Step 4:** Run `python3 ~/.bir/kit/scripts/verify.py full server` (local MySQL as the repository's
  instructions say, SMTP on localhost:1025 not needed by the new tests: GreenMail starts its own). Expected: ktlint,
  every test (the new `Qa*` tests and `OpenApiRoutesTest` included) and the JaCoCo coverage gate pass.

## QA

```yaml
- ac: AC1
  type: manual
  title: "One command opens Partner Central on TEST signed in as the named QA persona, without an e-mail code"
  as: "busy-agent"
  start: "partner-central: /"
  steps:
    - "With QA_SIGN_IN_SECRET set to the TEST QA sign-in secret, run scripts/qa-sign-in.py busy-agent <TEST server URL> <TEST Partner Central URL> <state file>."
    - "Open Partner Central on TEST using <state file> as the browser storage state."
    - "Repeat for new-agent and rejected-agent and open Partner Central with each state file."
  expect:
    - "Each command exits 0, prints no token or secret, and writes <state file> with the __npc_access_token cookie for the TEST Partner Central host."
    - "Partner Central opens signed in as Brigitte Occupée (fictif), Nadine Nouvelle (fictif) and Rémi Refusé (fictif), respectively."
    - "No sign-in e-mail code arrives; no mailbox is read."
  note: "Needs the TEST server URL given privately and, until story #955 wires environment.test, the product owner's hand check; the three personas exist only on TEST."
- ac: AC2
  type: manual
  title: "The sign-in requires the secret and accepts only the fixed QA persona list"
  as: "busy-agent"
  start: "server: POST /v1/qa/sign-in"
  steps:
    - "Send POST /v1/qa/sign-in with X-Tenant-ID 1 and body {\"persona\":\"busy-agent\"} and no X-QA-Secret header."
    - "Send the same request with a wrong X-QA-Secret value."
    - "Send the request with the TEST secret and body {\"persona\":\"nobody@example.com\"}."
    - "Send the request with the TEST secret and body {\"persona\":\"busy-agent\"}."
  expect:
    - "The first two answer 401 with error code urn:wutsi:ndopify:error:auth:unauthorized and no accessToken."
    - "The third answers 400 with error code urn:wutsi:ndopify:error:http:invalid-parameter and no accessToken."
    - "The fourth answers 200 with an accessToken."
  note: "Never write the secret value in a request body, command line or report; read it from QA_SIGN_IN_SECRET."
- ac: AC3
  type: covered
  title: "A QA persona session is Partner Central only, never the admin console"
  note: "QaSignInEndpointTest decodes each persona's token (application partner-central, the persona's party, no admin-console role) and proves POST /v1/api-keys answers 403; the TEST deployment changes no code path."
- ac: AC4
  type: covered
  title: "A QA persona session lasts 1 hour and cannot be renewed"
  note: "QaSignInEndpointTest asserts a 3600-second lifetime and that POST /v1/auth/refresh answers 409 AUTH_CREDENTIALS_EXPIRED; the non-renewable flag is in the token itself."
- ac: AC5
  type: covered
  title: "The sign-in exists on TEST only, off by default, and the server refuses to start when enabled without a secret"
  note: "QaSignInDisabledEndpointTest answers 404 with ndopify.qa.sign-in.enabled=false; QaSignInPropertiesTest makes the context fail when enabled without secret or e-mail domain; QaSignInConfigTest reads the base, TEST and PROD YAMLs."
- ac: AC6
  type: covered
  title: "Each sign-in is logged without its token or secret"
  note: "QaSignInLogTest pins the line's keys and that no token, secret or arbitrary persona value appears; QaSignInEndpointTest verifies every outcome logs through QaSignInLog."
- ac: AC7
  type: manual
  title: "The three QA persona Agents exist on TEST only with their states and the product owner's domain addresses"
  as: "new-agent"
  start: "partner-central: /"
  steps:
    - "Sign in to Partner Central on TEST as new-agent, rejected-agent and busy-agent with the QA sign-in command."
    - "Read each home screen and rejected-agent's KYC page."
  expect:
    - "new-agent sees the empty home: no mandate, listing, visit or offer and no KYC banner."
    - "rejected-agent sees the KYC rejected banner with its reason and owns no mandate or listing."
    - "busy-agent is verified and owns nothing until a check creates data."
    - "The three addresses end with the owner's domain (QA_EMAIL_DOMAIN); LOCAL and production have no such accounts."
  note: "The TEST migration creates them under db/migration/test/, which LOCAL and PROD never load."
- ac: AC8
  type: manual
  title: "busy-agent and new-agent are each the only verified Agent of a city reserved for them"
  as: "busy-agent"
  start: "server: GET /v1/agents?cityId=9520001&kycStatus=VERIFIED"
  steps:
    - "With the busy-agent QA token, send GET /v1/agents?cityId=9520001&kycStatus=VERIFIED."
    - "With the new-agent QA token, send GET /v1/agents?cityId=9520002&kycStatus=VERIFIED."
  expect:
    - "The first response lists busy-agent only."
    - "The second response lists new-agent only."
    - "The reserved cities are Ville Test Occupée 9520001 and Ville Test Nouvelle 9520002; rejected-agent is in 9520001 and is not verified."
  note: "Story #954's set-up re-checks this before creating data; a real verified Agent joining a reserved city makes it answer no."
```
