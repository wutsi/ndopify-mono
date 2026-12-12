# Confirm the customer's e-mail before a mandate is dispatched — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A mandate created from any public form is saved but never offered to an agent until its customer confirms the submitted e-mail address through a one-time link; the request expires after 72 hours, and an already-confirmed address or a signed-in customer skips the step.

**Architecture:** `ndopify-server` gains a `PENDING_CONFIRMATION` mandate state, a hashed one-time token on `T_MANDATE`, a global confirmed-address table, a public `GET`/`POST /v1/mandates/confirmation` pair, a French confirmation e-mail, and a job that cancels unconfirmed mandates past 72 hours. `ndopify-partner-central` adds the public confirmation page and changes the two wizards' outcome screens; `ndopify-web` changes the listing interest done state. The approved prototype is the visual baseline: the UI tasks port it, they do not redesign it.

**Tech Stack:** Kotlin 2 / Spring Boot 3 (server + Thymeleaf BFFs), JPA/Hibernate multi-tenancy, Flyway/MySQL, `kotlin.test` + `mockito-kotlin`, MJML mail templates, `TestRestTemplate` endpoint tests.

**Spec:** the story `https://github.com/wutsi/ndopify-mono/issues/678`, with the approved prototype (see *Prototype* in the story). The story body holds the acceptance criteria AC1–AC8 this plan implements; cite them by label in tests and commits.

## Global Constraints

- **Data compatibility:** the migration is a new forward file and expand-only; every added `T_MANDATE` column is nullable (DATA-1, DATA-3).
- **Contract compatibility:** `MandateStatus.PENDING_CONFIRMATION`, the new `CreateMandateResponse` fields and the new DTOs are additive; an older web app that ignores them still works (API-3).
- **Error codes:** add exactly `MANDATE_CONFIRMATION_NOT_FOUND`, `MANDATE_CONFIRMATION_EXPIRED`, `MANDATE_ALREADY_CONFIRMED`; their meanings and check order are documented in the service KDoc (API-4).
- **Idempotency:** confirming twice, or two concurrent confirms, dispatches at most once; the confirmation takes a row lock and re-checks the state under it (API-6, OPS-7).
- **Secrecy:** the raw token is never logged, never stored in plaintext (only its SHA-256 hex), and never returned by the `GET`; the address is never logged (SEC-4, PRIV-2, PRIV-13).
- **Tenancy:** `GET`/`POST /v1/mandates/confirmation` run in the tenant context from `X-Tenant-ID`; a token of another tenant is not found (TEN-2).
- **The window** is one value: `ndopify.mandate.confirmation.ttl-hours: 72`; the pages and the e-mail receive it from server responses, never hard-code it (DRY-1).
- **Public routes** are enumerated, not default: add both confirmation routes to `PublicEndpoints.TENANT` (AUTH-1).
- **No JavaScript:** the confirmation page and both outcomes work with JavaScript disabled; scripts only enhance (WEB-1).
- **Accessibility:** the confirmation action and states meet the design system's AA floor, including the focus move to the state (A11Y-4).
- **Style:** French user-visible text, English code/comments; KDoc says why, not what (DOC-3); tests are `kotlin.test`, no JUnit assertions.

## Review Focus

1. **The raw token leaking:** a log line, an event `toString`, or a plaintext column would expose the credential that confirms an address (SEC-4, PRIV-2). Check the event, the mailet and the mapper.
2. **A concurrent or repeated confirm double-dispatching the mandate:** the lock plus the state re-check under it must make the second call a 409 with no new assignment (API-6).
3. **A token from another tenant or an expired one being honoured:** the lookup is tenant-filtered (`@TenantId`) and the expiry is re-checked in the service, not only by the job (TEN-2).
4. **The new status leaking into an agent surface:** `PENDING_CONFIRMATION` must not appear in `MandateViews.STEPS`, an agent search or a `when(status)` fall-through that maps it to an assigned state.
5. **A false promise on the outcome screens:** the waiting screen must never say the request was sent to agents, and the sent-directly screen must never mention a confirmation e-mail (DS-4).
6. **The no-JavaScript confirmation path:** the form really POSTs and the success is a redirect, not a script-only state (WEB-1, WEB-2).
7. **The `partnerCentralUrl`-less tenant:** the e-mail cannot build a link; the request must not hang silently — the mailet logs a warning naming the tenant id and the mandate still expires (OPS-18).

---

## File Structure

**`ndopify-dto`** — enum/status, response fields, confirmation DTOs, error codes.
**`ndopify-server`** — migration `V42_0`, `T_EMAIL_CONFIRMATION`, the confirmation service/token, the gating in `MandateService`, the endpoint, the mailet/template, the expiry job.
**`ndopify-partner-central`** — the confirmation client, controller, page, the two wizards' outcome, the `SecurityConfiguration` public route.
**`ndopify-web`** — the listing controller's outcome and the done-state template.

---

### Task 1: DTO contract

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateStatus.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/CreateMandateResponse.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateConfirmationState.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/ConfirmMandateRequest.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateConfirmation.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/GetMandateConfirmationResponse.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`

**Interfaces:**
- Consumes: nothing.
- Produces (later tasks rely on these exact names/types):
  - `MandateStatus.PENDING_CONFIRMATION`
  - `data class CreateMandateResponse(val mandateId: Long = -1, val confirmationRequired: Boolean = false, val confirmationTtlHours: Int = 0)`
  - `enum class MandateConfirmationState { UNKNOWN, READY, EXPIRED, ALREADY_CONFIRMED }`
  - `data class ConfirmMandateRequest(val token: String = "")`
  - `data class MandateConfirmation(val mandateId: Long = -1, val state: MandateConfirmationState = MandateConfirmationState.UNKNOWN, val mandateType: MandateType = MandateType.UNKNOWN, val listingType: ListingType = ListingType.UNKNOWN, val cityName: String? = null, val neighborhoodName: String? = null, val price: Money = Money(), val maskedEmail: String = "", val ttlHours: Int = 0)`
  - `data class GetMandateConfirmationResponse(val confirmation: MandateConfirmation = MandateConfirmation())`
  - `ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND`, `ErrorCode.MANDATE_CONFIRMATION_EXPIRED`, `ErrorCode.MANDATE_ALREADY_CONFIRMED`

- [ ] **Step 1: Add `PENDING_CONFIRMATION` to `MandateStatus`** between `UNKNOWN` and `PENDING_ASSIGNMENT`. The repo stores enum names, so ordering is safe (module `AGENTS.md`, *Custom JPA Utilities*).

- [ ] **Step 2: Add the two additive fields to `CreateMandateResponse`** exactly as in the Interfaces block (both default, so an older reader ignores them — API-3).

- [ ] **Step 3: Add the four new types** (`MandateConfirmationState`, `ConfirmMandateRequest`, `MandateConfirmation`, `GetMandateConfirmationResponse`) in package `com.wutsi.ndopify.mandate.dto`, with imports `com.wutsi.ndopify.listing.dto.ListingType`, `com.wutsi.ndopify.mandate.dto.MandateType`, `com.wutsi.ndopify.refdata.dto.Money`.

- [ ] **Step 4: Add the three error codes** to `ErrorCode` next to the other mandate codes, each `"$PREFIX:mandate:<kebab>"`: `mandate:confirmation-not-found`, `mandate:confirmation-expired`, `mandate:already-confirmed`.

- [ ] **Step 5: Compile the DTO module**

Run: `mvn -Pfast -pl modules/ndopify-dto -am test-compile`
Expected: BUILD SUCCESS (no tests in this module).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt
git commit -m "feat(dto): add the mandate confirmation contract (#678)"
```

---

### Task 2: Server persistence — migration, entity, confirmed-address store, token

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V42_0__mandate-email-confirmation.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server/domain/EmailConfirmationEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server/dao/EmailConfirmationRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateConfirmationService.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql` (add `DELETE FROM T_EMAIL_CONFIRMATION;`)

**Interfaces:**
- Consumes: `MandateStatus.PENDING_CONFIRMATION`, `MandateConfirmation`, `MandateConfirmationState` (Task 1).
- Produces:
  - `MandateEntity.confirmationTokenHash: String?`, `confirmationSentAt: Date?`, `confirmationExpiresAt: Date?`, `confirmationConfirmedAt: Date?`
  - `MandateRepository.findByConfirmationTokenHash(hash: String): MandateEntity?`
  - `MandateRepository.findByConfirmationTokenHashForUpdate(hash: String): MandateEntity?`
  - `MandateRepository.findByStatusAndConfirmationExpiresAtBefore(status: MandateStatus, at: Date): List<MandateEntity>`
  - `MandateConfirmationService.isAddressConfirmed(email: String): Boolean`, `newToken(): ConfirmationToken`, `expiresAt(now: Date): Date`, `lookup(token: String): MandateConfirmation`, `confirm(token: String): MandateEntity`, `expired(): List<Long>`, `expire(id: Long)`
  - `data class ConfirmationToken(val raw: String, val hash: String)`

- [ ] **Step 1: Write the migration** `V42_0__mandate-email-confirmation.sql` with exactly:
  - `ALTER TABLE T_MANDATE ADD COLUMN confirmation_token_hash CHAR(64) DEFAULT NULL, ADD COLUMN confirmation_sent_at DATETIME DEFAULT NULL, ADD COLUMN confirmation_expires_at DATETIME DEFAULT NULL, ADD COLUMN confirmation_confirmed_at DATETIME DEFAULT NULL;`
  - `CREATE UNIQUE INDEX UK_MANDATE_confirmation_token_hash ON T_MANDATE(confirmation_token_hash);` (MySQL allows many NULLs).
  - `CREATE INDEX I_MANDATE_confirmation_expires_at ON T_MANDATE(status, confirmation_expires_at);`
  - `CREATE TABLE T_EMAIL_CONFIRMATION(email_hash CHAR(64) NOT NULL, confirmed_at DATETIME NOT NULL, PRIMARY KEY(email_hash)) ENGINE = InnoDB;` — global (no `tenant_id`), hash only, mirroring `V21_0__email-address.sql`.
  - Comment each block in English: the token is hashed, the address is global, the index serves the expiry job.

- [ ] **Step 2: Add the four nullable fields** to `MandateEntity` (before `@Version`), each with a KDoc line saying why it exists: the hashed token, when the e-mail was sent, when it expires, when it was confirmed. `copy()` must carry them (data class).

- [ ] **Step 3: Add the three repository methods.** `findByConfirmationTokenHash` and the `@Lock(LockModeType.PESSIMISTIC_WRITE)` `findByConfirmationTokenHashForUpdate` both filtered by the entity's `@TenantId`; `findByStatusAndConfirmationExpiresAtBefore` a derived query.

- [ ] **Step 4: Write the failing token test** `MandateConfirmationServiceTest` (plain unit, mocked collaborators), cases:
  - `newToken` returns a raw token of 43 URL-safe characters (32 random bytes) and its SHA-256 hex hash, and two calls differ.
  - `isAddressConfirmed` hashes the trimmed lowercase e-mail before asking the repository.
  - `lookup` returns `READY` for a valid unconfirmed mandate, `ALREADY_CONFIRMED` when `confirmationConfirmedAt` is set, `EXPIRED` when `confirmationExpiresAt` is in the past or the status is no longer `PENDING_CONFIRMATION`, and throws 404 `MANDATE_CONFIRMATION_NOT_FOUND` for an unknown token.
  - `confirm` on an already-confirmed token throws 409 `MANDATE_ALREADY_CONFIRMED` without saving; on an expired token 409 `MANDATE_CONFIRMATION_EXPIRED`.
  - `expire(id)` on a `PENDING_CONFIRMATION` mandate saves it `CANCELLED` with `cancellationCode = EXPIRED`; on any other status it changes nothing.

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — class does not exist yet.

- [ ] **Step 5: Implement `MandateConfirmationService`** so the test passes. Constructor: `MandateRepository`, `EmailConfirmationRepository`, `CustomerService`, `LocationService`, `Clock`, `ApplicationEventPublisher`, `@Value("\${ndopify.mandate.confirmation.ttl-hours}") private val ttlHours: Long`. Details the implementer can decide, pinned values:
  - `newToken()` = `SecureRandom` 32 bytes, `Base64.getUrlEncoder().withoutPadding().encodeToString`, hash = `MessageDigest.getInstance("SHA-256")` hex 64 chars.
  - `expiresAt(now)` = `Date(now.time + ttlHours * 3_600_000)`.
  - `lookup` uses `customerService.findById(mandate.customerId).party.email`, masks it (`ra•••@gmail.com` style: keep ≤2 leading chars), resolves `cityName`/`neighborhoodName` through `LocationService`, and returns `MandateConfirmation(state, mandateType, listingType, cityName, neighborhoodName, price = Money(mandate.price, mandate.currencyCode, mandate.pricePeriodicityType), maskedEmail, ttlHours)`.
  - The service KDoc lists the error codes in order: 404 not-found → 409 expired → 409 already-confirmed (API-4).

- [ ] **Step 6: Run the test again**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V42_0__mandate-email-confirmation.sql modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateConfirmationService.kt modules/ndopify-server/src/test/kotlin modules/ndopify-server/src/test/resources/db/test/clean.sql
git commit -m "feat(server): persist and resolve a mandate's e-mail confirmation (#678)"
```

---

### Task 3: Server gating, the confirmation event, the mailet and the template

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` (`create` only)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateConfirmationRequestedEvent.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateConfirmationEventListener.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/mandate/confirmation.mjml`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt` (or create it)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailetTest.kt`

**Interfaces:**
- Consumes: `MandateConfirmationService` (Task 2), `CreateMandateResponse` (Task 1).
- Produces:
  - `data class MandateConfirmationRequestedEvent(val mandateId: Long, val tenantId: Long, val token: String)`
  - `MandateConfirmationMailet.send(mandateId: Long, token: String)`
  - `MandateService.create` returns the mandate with `status = PENDING_CONFIRMATION` when confirmation is required.

- [ ] **Step 1: Write the failing gating tests** in `MandateServiceTest` (plain unit, mocked):
  - `create` for a new address (`owner == null`) saves `PENDING_CONFIRMATION`, sets a non-null `confirmationTokenHash` and `confirmationExpiresAt`, publishes `MandateConfirmationRequestedEvent`, and never `MandateCreatedEvent`.
  - `create` when `partyService.findByEmailOrNull` returns the caller's party (`owner.id == callerPartyId`) saves `PENDING_ASSIGNMENT` and publishes `MandateCreatedEvent` (AC7).
  - `create` when `MandateConfirmationService.isAddressConfirmed` is true saves `PENDING_ASSIGNMENT` and publishes `MandateCreatedEvent` (AC7).

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL (the old `create` always publishes `MandateCreatedEvent`).

- [ ] **Step 2: Change `MandateService.create`**:
  - After `owner` and `customer` are resolved, compute `callerPartyId = callerService.findPartyIdOrNull()` and `confirmed = (owner != null && callerPartyId != null && owner.id == callerPartyId) || confirmationService.isAddressConfirmed(request.email)`.
  - `val token = if (confirmed) null else confirmationService.newToken()`.
  - Save the mandate with `status = if (confirmed) PENDING_ASSIGNMENT else PENDING_CONFIRMATION`, and the token hash/`confirmationSentAt = now`/`confirmationExpiresAt = confirmationService.expiresAt(now)` when not confirmed.
  - Publish `MandateConfirmationRequestedEvent(mandate.id!!, TenantContext.get()!!, token!!.raw)` when confirmation is required, else `MandateCreatedEvent` (after commit), as today.
  - Keep the existing-search early return unchanged: it creates nothing, and its own confirmation (if any) already exists.
  - Add `MandateConfirmationService` to the constructor.

- [ ] **Step 3: Run the gating tests again** — expect PASS.

- [ ] **Step 4: Write the failing mailet test** `MandateConfirmationMailetTest`:
  - `send(mandateId, "raw-token")` sends one `Email` to the customer's party e-mail whose body contains `/{partnerCentralUrl}/confirm-mandate?token=raw-token` and the French copy, and whose subject is French.
  - When the tenant's `partnerCentralUrl` is null, `send` sends nothing and logs no address/token (capture the appender; assert the raw token and the address are absent).

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the mailet does not exist.

- [ ] **Step 5: Implement the event, listener and mailet**:
  - `MandateConfirmationRequestedEvent` KDoc: the raw token is a credential; the event is in-process only and is never logged.
  - `MandateConfirmationEventListener.onRequested` is `@Async @TransactionalEventListener(AFTER_COMMIT)`, sets `TenantContext` and `DefaultKVLogger`, logs ids/counts only, catches and logs failures (never rethrows), removes the thread locals.
  - `MandateConfirmationMailet` builds `Email(recipient = Receipient(party.email, party.fullName()), subject = "Confirmez votre adresse e-mail — ${tenant.name}", body = resolve("/mail/mandate/confirmation.mjml", context))` where `confirm_url = "${tenant.partnerCentralUrl.removeSuffix("/")}/confirm-mandate?token=$token"`, `ttl_hours = ttlHours`, plus `tenant_logo_url` and `recipient_name`. Log a warning (tenant id and mandate id only) when `partnerCentralUrl` is blank and return without sending.

- [ ] **Step 6: Write `confirmation.mjml`** from the approved e-mail mock `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/mail/mandate-confirm.html`: tenant logo, greeting, "Votre demande est enregistrée. Confirmez votre adresse e-mail pour l'envoyer aux agents.", a single button to `{{confirm_url}}`, "Sans confirmation sous {{ttl_hours}} heures, votre demande expire.", the sign-off. Use `{{> mail/fragments/styles.mjml}}` like `mail/security/otp.mjml`.

- [ ] **Step 7: Run the server tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest,MandateConfirmationMailetTest,MandateConfirmationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server modules/ndopify-server/src/main/resources/mail/mandate/confirmation.mjml modules/ndopify-server/src/test/kotlin
git commit -m "feat(server): gate a new mandate on its customer's e-mail confirmation (#678)"
```

---

### Task 4: Server endpoints, public routes, expiry job and config

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/mandate/MandateConfirmationEndpointsTest.sql` (plus `.clean.sql` if the suite expects one)

**Interfaces:**
- Consumes: `MandateConfirmationService`, `ConfirmMandateRequest`, `GetMandateConfirmationResponse` (Tasks 1–2).
- Produces: `GET /v1/mandates/confirmation?token=…` → `GetMandateConfirmationResponse`; `POST /v1/mandates/confirmation` with `ConfirmMandateRequest` → 204 / 404 / 409.

- [ ] **Step 1: Write the failing endpoint test** `MandateConfirmationEndpointsTest` (`AuthorizationAwareEndpointIntegrationTest`, MySQL):
  - `POST /v1/mandates` with a fresh e-mail returns `confirmationRequired = true`, `confirmationTtlHours = 72`, and the mandate saved by the repository is `PENDING_CONFIRMATION` with no assignment.
  - The GreenMail message for that e-mail contains `/confirm-mandate?token=`; extract the token.
  - `GET /v1/mandates/confirmation?token=<token>` returns `confirmation.state == READY` and `maskedEmail` (not the plaintext).
  - `POST /v1/mandates/confirmation` with the token returns 204; the repository shows `PENDING_ASSIGNMENT`, `confirmationConfirmedAt` set, and a PENDING assignment exists (a reload, per *Testing Patterns*).
  - A second `POST` returns 409 `MANDATE_ALREADY_CONFIRMED` and creates no second assignment.
  - An expired token: after extracting the token, set the mandate's `confirmationExpiresAt` to a past date with the repository (`dao.save(mandate.copy(confirmationExpiresAt = Date(0)))`), then `POST` → 409 `MANDATE_CONFIRMATION_EXPIRED`.
  - An unknown token `GET` and `POST` → 404 `MANDATE_CONFIRMATION_NOT_FOUND`.
  - The same token under `X-Tenant-ID: 2` → 404 (TEN-2).
  - A create whose `Authorization` token's party owns the e-mail (use the base class's user `11`/party fixture) returns `confirmationRequired = false` and has an assignment (AC7).

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the endpoint does not exist.

- [ ] **Step 2: Implement `MandateConfirmationEndpoints`** with the `@RestController @RequestMapping("/v1/mandates")`, `@GetMapping("/confirmation")` and `@PostMapping("/confirmation") @ResponseStatus(NO_CONTENT)` exactly as the Interfaces block. The `GET` requires `@RequestParam token`; the service throws the codes.

- [ ] **Step 3: Add both routes to `PublicEndpoints.TENANT`** with `matcher.matcher(HttpMethod.GET, "/v1/mandates/confirmation")` and `matcher.matcher(HttpMethod.POST, "/v1/mandates/confirmation")`, next to `POST /v1/mandates`.

- [ ] **Step 4: Add the expiry job.** In `MandateJobs`, inject `MandateConfirmationService` and add `@Scheduled(cron = "\${ndopify.mandate.confirmation.expire.cron}") fun expireConfirmations() = forEachTenant("expire-confirmation") { confirmationService.expired().count { id -> expireOne(id) } }`. `expireOne(id)` calls `confirmationService.expire(id)` in its own transaction and catches/logs each item's failure so one skips that item, never the run. `expired()` returns the ids of `PENDING_CONFIRMATION` mandates whose `confirmationExpiresAt` is past. Add `ndopify.mandate.confirmation.ttl-hours: 72` and `expire.cron: "0 */15 * * * ?"` under `mandate:` in `application.yml` with an English comment each.

- [ ] **Step 5: Run the endpoint test**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (it runs against a real, Flyway-migrated MySQL; the `db` lock applies).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpoints.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt modules/ndopify-server/src/main/resources/application.yml modules/ndopify-server/src/test/kotlin modules/ndopify-server/src/test/resources/db/test
git commit -m "feat(server): expose the mandate confirmation and expire it after 72h (#678)"
```

---

### Task 5: Partner Central — the two wizards' outcome (port the approved prototype)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/SubmittedMandate.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/find-property.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer-property.html`
- Test: `FindPropertyControllerTest`, `OfferPropertyControllerTest`, `FindPropertyTemplateTest`, `OfferPropertyTemplateTest` (add cases)

**Interfaces:**
- Consumes: `CreateMandateResponse(confirmationRequired, confirmationTtlHours)` (Task 1).
- Produces: `SubmittedMandate.confirmationRequired: Boolean`, `SubmittedMandate.confirmationTtlHours: Int`; the two templates render the waiting or the sent-directly variant from them.

- [ ] **Step 1: Write the failing controller/template tests**:
  - `FindPropertyControllerTest.submit` asserts the controller reads `confirmationRequired`/`confirmationTtlHours` from the client response and stores them on `SubmittedMandate`.
  - `FindPropertyTemplateTest` renders the confirmation with `confirmationRequired = true`: the page contains "Confirmez votre adresse e-mail", the masked address, "72" and the waiting copy; it never contains "Un agent vous est attribué" or "Il vous contacte sous 24 heures".
  - The same with `confirmationRequired = false`: the page contains "Vous n'avez rien à confirmer" and "envoyée aux agents", and no "Confirmez votre adresse".
  - The same two cases for `OfferPropertyControllerTest` / `OfferPropertyTemplateTest`.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyControllerTest,OfferPropertyControllerTest,FindPropertyTemplateTest,OfferPropertyTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL (the controllers ignore the response).

- [ ] **Step 2: Store the outcome.** In both `submit` methods, capture the `CreateMandateResponse` from `mandateClient.create(...)` and set `SubmittedMandate(..., confirmationRequired = response.confirmationRequired, confirmationTtlHours = response.confirmationTtlHours)`. Add the two fields to `SubmittedMandate` (defaults `false` / `0`). In the `show`/confirmation model, add `confirmationRequired` and `confirmationTtlHours`.

- [ ] **Step 3: Port the approved prototype into the templates.** Replace the confirmation section of `find-property.html` and `offer-property.html` with the approved prototype's two variants:
  - `th:if="${confirmationRequired}"`: the waiting section (title "Demande enregistrée" / "Bien enregistré", "Confirmez votre adresse e-mail pour l'envoyer aux agents", the steps list from `docs/prototype/partner-central/find-property.html` and `offer-property.html`, "Sans confirmation sous <span th:text="${confirmationTtlHours}">72</span> heures, votre demande expire").
  - `th:unless="${confirmationRequired}"`: the sent-directly section from the same prototypes ("Demande envoyée" / "Bien proposé", "Vous n'avez rien à confirmer : votre demande a été envoyée aux agents").
  - Keep the existing masked email, WhatsApp and contact-period bindings. Never hard-code 72 in the templates (use `confirmationTtlHours`).

- [ ] **Step 4: Run the tests** — expect PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty modules/ndopify-partner-central/src/main/resources/templates/find-property.html modules/ndopify-partner-central/src/main/resources/templates/offer-property.html modules/ndopify-partner-central/src/test/kotlin
git commit -m "feat(npc): show the wizards' e-mail-confirmation outcome (#678)"
```

---

### Task 6: Partner Central — the public confirmation page

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt`
- Test: `ConfirmMandateControllerTest`, `ConfirmMandateTemplateTest`, `NdMandateClientTest`

**Interfaces:**
- Consumes: `GET /v1/mandates/confirmation`, `POST /v1/mandates/confirmation` (Task 4), `MandateConfirmation`, `MandateConfirmationState` (Task 1).
- Produces: `NdMandateClient.confirmation(token: String): MandateConfirmation`, `NdMandateClient.confirm(token: String)`; routes `GET /confirm-mandate` and `POST /confirm-mandate`.

- [ ] **Step 1: Write the failing client test** in `NdMandateClientTest` (`MockRestServiceServer`): `confirmation("t")` GETs `/v1/mandates/confirmation?token=t` and parses `GetMandateConfirmationResponse`; `confirm("t")` POSTs `/v1/mandates/confirmation` with `{"token":"t"}` and expects 204.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdMandateClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 2: Add the two client methods** to `NdMandateClient` with the exact URLs and bodies.

- [ ] **Step 3: Write the failing controller tests** in `ConfirmMandateControllerTest` (`MockMvc` standalone, mocked `NdMandateClient`):
  - `GET /confirm-mandate` without a token renders `state = invalid`.
  - `GET /confirm-mandate?token=t` with a READY `MandateConfirmation` renders `state = ready` and the recap model.
  - With `ALREADY_CONFIRMED` renders `already-confirmed`; with `EXPIRED` renders `expired`.
  - A 404 from the client renders `invalid`; a 5xx/`RestClientException` renders `unavailable`.
  - `POST /confirm-mandate` with a token calls `confirm`, then redirects to `/confirm-mandate?done=1`.
  - A 409 on `POST` redirects to the GET for the token (which renders the server's state); a 404 renders `invalid`.
  - `GET /confirm-mandate?done=1` renders `success` without calling the client.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ConfirmMandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 4: Implement the controller** at `/confirm-mandate`:
  - `@GetMapping` with optional `token` and `done`: `done != null` → `success`; blank token → `invalid`; else `client.confirmation(token)` → state from `confirmation.state`; a `HttpClientErrorException.NotFound` → `invalid`, any other `RestClientException` → `unavailable`.
  - `@PostMapping` with `@RequestParam(name = "token", required = false) token: String?`: blank → `invalid`; else `client.confirm(token)` then `redirect:/confirm-mandate?done=1`; a 409 → `redirect:/confirm-mandate?token=<token>` (the GET renders `expired`/`already-confirmed`); a 404 → `invalid`; other failures → `unavailable`.
  - The controller's `companion object` holds the six view-state strings `ready`, `success`, `expired`, `already-confirmed`, `invalid`, `unavailable`; map `MandateConfirmationState.READY → ready`, `EXPIRED → expired`, `ALREADY_CONFIRMED → already-confirmed`.
  - Map the server codes with the existing `ErrorResponse` `setBodyConvertFunction` pattern.

- [ ] **Step 5: Write the failing template test** `ConfirmMandateTemplateTest` (real Thymeleaf engine): for each of `ready`, `success`, `expired`, `already-confirmed`, `invalid`, `unavailable`, the rendered HTML contains its French title ("Votre demande est enregistrée", "Adresse e-mail confirmée", "Ce lien a expiré", "Cette adresse e-mail est déjà confirmée", "Ce lien n'est pas valide", "Confirmation indisponible") and the branch's expected link; the `ready` state has a real `<form method="post" action="/confirm-mandate">` with the token.

- [ ] **Step 6: Port `confirm-mandate.html`** from the approved prototype `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/confirm-mandate.html`: one `<section>` per state, `th:if="${state == '…'}"`, the `ready` recap bound to the `MandateConfirmation` DTO (labels and prices through the existing `MandateLabels`/`TenantFormatter`), the confirm form posting the token, and the "Refaire ma demande" link to `/find-property` or `/offer-property` chosen from `mandateType`. No `?state=` switcher (prototype-only), no script needed.

- [ ] **Step 7: Permit the route** in `SecurityConfiguration`: `.requestMatchers("/confirm-mandate", "/confirm-mandate/**").permitAll()`.

- [ ] **Step 8: Run the tests** — expect PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html modules/ndopify-partner-central/src/test/kotlin
git commit -m "feat(npc): add the public mandate confirmation page (#678)"
```

---

### Task 7: ndopify-web — the listing interest outcome (port the approved prototype)

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClient.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt`
- Modify: `modules/ndopify-web/src/main/resources/templates/listing.html`
- Test: `NdMandateClientTest`, `ListingControllerTest`, `ListingTemplateTest` (add cases)

**Interfaces:**
- Consumes: `CreateMandateResponse(confirmationRequired)` (Task 1).
- Produces: `NdMandateClient.create(request): CreateMandateResponse`; `ListingController` redirects `?interest=done#visit` (waiting) or `?interest=sent#visit` (sent directly).

- [ ] **Step 1: Write the failing client test**: `NdMandateClientTest.create` parses `{"mandateId":12,"confirmationRequired":true}` into `CreateMandateResponse(12, true, 0)`; the old body `{"mandateId":12}` still parses (`confirmationRequired = false`).

- [ ] **Step 2: Change `NdMandateClient.create`** to return `CreateMandateResponse` (defaulting like the npc client) instead of `Long`.

- [ ] **Step 3: Write the failing controller/template tests**:
  - `ListingControllerTest.interest` with a `confirmationRequired = true` response redirects to `{listing.url}?interest=done#visit`; with `false` to `{listing.url}?interest=sent#visit`; the honeypot and the 409 `MANDATE_RATE_LIMITED` still redirect to `?interest=done#visit`.
  - `ListingTemplateTest` with `done = true` renders "Un e-mail de confirmation vient d'être envoyé" and no "Un agent vous contacte sous 24 h"; with `sent = true` renders "Vous n'avez rien à confirmer" and "transmise aux agents".

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='NdMandateClientTest,ListingControllerTest,ListingTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 4: Implement the outcome.** `ListingController.interest` keeps the `CreateMandateResponse` from `mandateClient.create` and calls `confirmation(listing, sent = !response.confirmationRequired)`. `confirmation(listing, sent)` builds `?interest=done` or `?interest=sent`. `index`/`page` set `done = interest == "done"` and `sent = interest == "sent"`.

- [ ] **Step 5: Port the done blocks** into `listing.html` from the approved prototype `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/mvp/annonce.html`: the waiting block (`data-listing-interest-done`, `th:if="${done}"`) with "Un e-mail de confirmation vient d'être envoyé à l'adresse saisie…", and the sent block (`data-listing-interest-sent`, `th:if="${sent}"`) with "Vous n'avez rien à confirmer…". Update the privacy line to "Après confirmation de votre e-mail, un agent vous contacte sous 24 h. Seul l'agent voit vos coordonnées."

- [ ] **Step 6: Run the tests** — expect PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web modules/ndopify-web/src/main/resources/templates/listing.html modules/ndopify-web/src/test/kotlin
git commit -m "feat(web): show the listing interest e-mail-confirmation outcome (#678)"
```

---

### Task 8: Full verification and the agent-facing status audit

**Files:** none new; a review sweep.

- [ ] **Step 1: Run the full reactor verification**

Run: `mvn verify -Dheadless=true`
Expected: BUILD SUCCESS — ktlint, all tests, the JaCoCo gate (root `AGENTS.md`).

- [ ] **Step 2: Audit the new status.** `grep -rn "PENDING_CONFIRMATION" modules/ndopify-partner-central/src/main modules/ndopify-web/src/main modules/ndopify-server/src/main` and confirm no agent list, no `MandateViews.STEPS`, and no `when (status)` fall-through maps it to an assigned state. Fix any that do (Review Focus 4).

- [ ] **Step 3: Audit the token.** `grep -rn "token" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate` and confirm the raw token appears only in the event, the mailet and the URL builder — never in a log, a DTO returned by the GET, or a KDoc example (Review Focus 1).

- [ ] **Step 4: Commit** any fix from the audit.

```bash
git add -p
git commit -m "chore(server): keep the confirmation status off agent surfaces (#678)"
```

---

## QA

The profile configures no `qa` block (`qa.ui`/`qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run these on TEST after the deployment, in a fresh browser and a fresh e-mail inbox; AC4/AC6/AC8 need a real inbox and the clock.

```yaml
- ac: AC1
  type: manual
  title: Trouver un bien waits for the customer's e-mail confirmation
  expect:
    - After submitting the wizard with a new e-mail, the confirmation page shows "Demande enregistrée" and "Confirmez votre adresse e-mail pour l'envoyer aux agents".
    - It names the masked address and says an e-mail was sent, and it does not say an agent is assigned or will call within 24 h.
    - No agent receives an offer for this request before the address is confirmed.
  note: no runner on — the project profile configures no qa.ui/qa.api; needs the public wizard and an agent's incoming offers.

- ac: AC2
  type: manual
  title: Proposer un bien waits for the customer's e-mail confirmation
  expect:
    - After submitting the wizard with a new e-mail, the page shows "Bien enregistré" and "Confirmez votre adresse e-mail pour le proposer aux agents".
    - It names the masked address, says an e-mail was sent, and claims no agent assignment yet.
    - No agent receives an offer for this listing before confirmation.
  note: no runner on — same as AC1, on the owner wizard.

- ac: AC3
  type: manual
  title: Contacter l'agent waits for the customer's e-mail confirmation
  expect:
    - After submitting the listing's form with a new e-mail, the page shows "Un e-mail de confirmation vient d'être envoyé à l'adresse saisie" and "votre demande part alors aux agents".
    - No agent receives an offer for this listing interest before confirmation.
  note: no runner on — needs the public listing page and an agent's incoming offers.

- ac: AC4
  type: manual
  title: The e-mail link confirms the address and the request reaches an agent
  expect:
    - The e-mail is in French, names the tenant, and carries one link to a confirmation page that shows the request and a "Confirmer mon adresse e-mail" button.
    - Clicking it shows "Adresse e-mail confirmée" and "Votre demande a été envoyée aux agents".
    - An agent in the request's city then receives the offer (or sees it on its home page).
  note: email — the link is in the customer's inbox; no runner on.

- ac: AC5
  type: manual
  title: Agents never receive an unconfirmed mandate
  expect:
    - For a request left unconfirmed, the agent's home and offers list show no new mandate from that customer within 72 hours.
    - After the address is confirmed, the same request appears as an offer to the expected agent.
  note: timing — needs an agent account and the 72-hour window; no runner on.

- ac: AC6
  type: manual
  title: An unconfirmed mandate expires after 72 hours
  expect:
    - A request created and left unconfirmed for more than 72 hours is never offered to an agent.
    - Its confirmation link shows "Ce lien a expiré" and "Votre demande n'a pas été envoyée aux agents".
  note: timing — 72 hours must elapse; no runner on.

- ac: AC7
  type: manual
  title: A confirmed address or a signed-in customer is not asked again
  expect:
    - Submitting a new request with an address that already confirmed a previous request shows "Vous n'avez rien à confirmer" and "envoyée aux agents", and no confirmation e-mail is sent.
    - A customer signed in to the public portal who submits with their own address gets the same direct-sent screen and the agent is offered the request immediately.
  note: email — needs a previously confirmed address and a signed-in customer; no runner on.

- ac: AC8
  type: manual
  title: An invalid, expired or reused link dispatches nothing
  expect:
    - Reopening a used link shows "Cette adresse e-mail est déjà confirmée" and "Votre demande a bien été transmise aux agents", with no second offer to an agent.
    - A malformed link shows "Ce lien n'est pas valide" and "Votre demande n'a pas été envoyée aux agents".
    - A confirmation failure shows "Confirmation indisponible" and offers a retry.
  note: no runner on — needs a used link, a hand-edited link and a forced API failure.
```
