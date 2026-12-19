# Confirm the customer's e-mail before a mandate is dispatched — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A mandate created from any public form is saved but never offered to an agent until its customer confirms the submitted e-mail address through a one-time link; the request expires after 72 hours, a signed-in customer or an address already confirmed (by a previous mandate or a successful OTP sign-in) skips the step, and only an address never confirmed before receives a confirmation e-mail.

**Architecture:** `ndopify-server` gains a `PENDING_CONFIRMATION` mandate state, a hashed one-time token on `T_MANDATE`, a **global, hash-only confirmed-address store owned by the security module**, a public `GET`/`POST /v1/mandates/confirmation` pair, a French confirmation e-mail, an OTP sign-in hook that writes the store, and a job that cancels unconfirmed mandates past 72 hours. `ndopify-partner-central` adds the public confirmation page (a one-click navigation plus a prefetch/HEAD/headerless recap fallback) and changes the two wizards' outcome screens; `ndopify-web` changes the listing interest done state. The approved prototype is the visual baseline: the UI tasks port it, they do not redesign it.

**Tech Stack:** Kotlin 2 / Spring Boot 3 (server + Thymeleaf BFFs), JPA/Hibernate multi-tenancy, Flyway/MySQL, `kotlin.test` + `mockito-kotlin`, MJML mail templates, `TestRestTemplate` endpoint tests.

**Spec:** the story `https://github.com/wutsi/ndopify-mono/issues/678`, with the approved prototype (see *Prototype* in the story). The story body holds the acceptance criteria AC1–AC8 this plan implements; cite them by label in tests and commits.

## Global Constraints

- **Data compatibility:** the migration is a new forward file and expand-only; every added `T_MANDATE` column is nullable (DATA-1, DATA-3).
- **Contract compatibility:** `MandateStatus.PENDING_CONFIRMATION`, the new `CreateMandateResponse` fields and the new DTOs are additive; an older web app that ignores them still works (API-3).
- **Error codes:** add exactly `MANDATE_CONFIRMATION_NOT_FOUND`, `MANDATE_CONFIRMATION_EXPIRED`, `MANDATE_ALREADY_CONFIRMED`; their meanings and check order are documented in the service KDoc (API-4). They stay in the mandate module.
- **Idempotency:** confirming twice, or two concurrent confirms, dispatches at most once; the confirmation takes a row lock and re-checks the state under it (API-6, OPS-7).
- **Secrecy:** the raw token is never logged, never stored in plaintext (only its SHA-256 hex), and never returned by the `GET` lookup; the address is never logged (SEC-4, PRIV-2, PRIV-13). The confirmation page is `noindex` and is never cached.
- **Shared confirmed-address store:** a single security-owned service `confirm(email)` / `isConfirmed(email)` with one normalized hash (`trim().lowercase()`, SHA-256 hex), written by both a successful OTP sign-in (never a password) and a mandate confirmation; it is global (no tenant) and hash-only. The security module never imports the mandate module; the mandate module depends on security (TEN-2, TEN-7, DRY-1).
- **Only never-confirmed addresses get an e-mail:** `MandateService.create` publishes the confirmation e-mail only when the address is neither owned by the signed-in caller nor in the shared store. An OTP sign-in and a mandate confirmation both write the store.
- **Prefetch heuristic:** the Partner Central `GET /confirm-mandate` consumes the token only for a user-initiated navigation — method `GET` (never `HEAD`), no `Purpose`/`Sec-Purpose: prefetch|prerender`, and, when `Sec-Fetch-Mode` is present, it is `navigate` with `Sec-Fetch-User: ?1`; absent `Sec-Fetch-*` headers are not a navigation. Otherwise it renders the ready recap-and-button fallback without consuming the token. These headers are client-controlled and best-effort, never an authorization.
- **Redirect:** a successful confirmation is `303 See Other` to the token-free `/confirm-mandate?done=1`, so a reload cannot replay the token.
- **Accepted risk:** a mail gateway that prefetches the link can consume the token and dispatch the mandate, which is acceptable because the customer submitted the form with that address (no consent bypass). A scanner that mimics a navigation can consume the token too; the human who later opens it lands on the already-confirmed page, which now looks like the success page. This is documented, not a control.
- **The window** is one value: `ndopify.mandate.confirmation.ttl-hours: 72`; the pages and the e-mail receive it from server responses, never hard-code it (DRY-1).
- **Public routes** are enumerated, not default: add both confirmation routes to `PublicEndpoints.TENANT` (AUTH-1).
- **No JavaScript:** the confirmation page and both outcomes work with JavaScript disabled; scripts only enhance (WEB-1, WEB-2). The ready fallback is a real form POST, not a script-only state.
- **Accessibility:** the confirmation action, the callout and every state meet the design system's AA floor, including the focus move to the state (A11Y-4).
- **Style:** French user-visible text, English code/comments; KDoc says why, not what (DOC-3); tests are `kotlin.test`, no JUnit assertions.

## Review Focus

1. **The raw token leaking:** a log line, an event `toString`, a plaintext column, or a KDoc example would expose the credential that confirms an address (SEC-4, PRIV-2). Check the event, the mailet, the mapper and the ready form.
2. **A concurrent or repeated confirm double-dispatching the mandate:** the lock plus the state re-check under it must make the second call a 409 with no new assignment (API-6).
3. **A token from another tenant or an expired one being honoured:** the lookup is tenant-filtered (`@TenantId`) and the expiry is re-checked in the service, not only by the job (TEN-2).
4. **The new status leaking into an agent surface:** `PENDING_CONFIRMATION` must not appear in `MandateViews.STEPS`, an agent search or a `when(status)` fall-through that maps it to an assigned state.
5. **A false promise on the outcome screens:** the waiting screen must never say the request was sent to agents, and the sent-directly screen must never mention a confirmation e-mail (DS-4).
6. **The no-JavaScript confirmation path:** the ready form really POSTs to `/confirm-mandate`, a navigation GET is a 303, and the success is not a script-only state (WEB-1, WEB-2).
7. **The security→mandate dependency:** the shared confirmed-address service, the OTP hook and the security entity/repository must not import `com.wutsi.ndopify.mandate`; the mandate module is the one that depends on security (SOC-3, TEN-2). A password sign-in must never confirm an address.
8. **The prefetch heuristic being treated as a control:** a scanner that sends `Sec-Fetch-Mode: navigate` still consumes the token; the accepted risk is in the plan and the already-confirmed page is the mitigating look. A `HEAD`, a `Purpose: prefetch`/`Sec-Purpose: prerender`, or a request with no `Sec-Fetch-*` headers must not consume the token.
9. **A hash mismatch between paths:** the OTP hook and the mandate confirmation must feed the same normalized value to one hash function, or an OTP-confirmed address still receives an e-mail (DRY-1). Never log the address.
10. **The `partnerCentralUrl`-less tenant:** the e-mail cannot build a link; the request must not hang silently — the mailet logs a warning naming the tenant id and the mandate still expires (OPS-18).

---

## File Structure

**`ndopify-dto`** — enum/status, response fields (`confirmationRequired`, `confirmationTtlHours`, `maskedEmail`), confirmation DTOs, error codes.
**`ndopify-server`** — migration `V42_0`, `T_CONFIRMED_EMAIL` (security-owned), the shared `EmailAddress` normalization/mask, `ConfirmedEmailService`, the confirmation token/service, the OTP hook in `AuthenticationService`, the gating in `MandateService`, the endpoint, the mailet/template, the expiry job.
**`ndopify-partner-central`** — the confirmation client, rules, controller, page, the two wizards' outcome, the `SecurityConfiguration` public route, the `join.css` callout rules.
**`ndopify-web`** — the listing client/controller's outcome, the done-state template and the `listing.css` callout rules.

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
  - `data class CreateMandateResponse(val mandateId: Long = -1, val confirmationRequired: Boolean = false, val confirmationTtlHours: Int = 0, val maskedEmail: String = "")`
  - `enum class MandateConfirmationState { UNKNOWN, READY, EXPIRED, ALREADY_CONFIRMED }`
  - `data class ConfirmMandateRequest(val token: String = "")`
  - `data class MandateConfirmation(val mandateId: Long = -1, val state: MandateConfirmationState = MandateConfirmationState.UNKNOWN, val mandateType: MandateType = MandateType.UNKNOWN, val listingType: ListingType = ListingType.UNKNOWN, val cityName: String? = null, val neighborhoodName: String? = null, val price: Money = Money(), val maskedEmail: String = "", val ttlHours: Int = 0)`
  - `data class GetMandateConfirmationResponse(val confirmation: MandateConfirmation = MandateConfirmation())`
  - `ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND`, `ErrorCode.MANDATE_CONFIRMATION_EXPIRED`, `ErrorCode.MANDATE_ALREADY_CONFIRMED`

- [ ] **Step 1: Add `PENDING_CONFIRMATION` to `MandateStatus`** between `UNKNOWN` and `PENDING_ASSIGNMENT`. The repo stores enum names, so ordering is safe (module `AGENTS.md`, *Custom JPA Utilities*).

- [ ] **Step 2: Add the three additive fields to `CreateMandateResponse`** exactly as in the Interfaces block (`confirmationRequired`, `confirmationTtlHours`, `maskedEmail`; all default, so an older reader ignores them — API-3).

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

### Task 2: Server persistence — shared confirmed-address store, token and normalization

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V42_0__mandate-email-confirmation.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailAddress.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server/service/EmailVerificationService.kt` (use `EmailAddress`)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/ConfirmedEmailEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao/ConfirmedEmailRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ConfirmedEmailService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateConfirmationService.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql` (add `DELETE FROM T_CONFIRMED_EMAIL;`)
- Test: `platform/mail/verification/EmailAddressTest.kt`, `security/server/service/ConfirmedEmailServiceTest.kt`, `mandate/server/service/MandateConfirmationServiceTest.kt`

**Interfaces:**
- Consumes: `MandateStatus.PENDING_CONFIRMATION`, `MandateConfirmation`, `MandateConfirmationState` (Task 1).
- Produces:
  - `EmailAddress.normalize(email: String): String`, `EmailAddress.hash(email: String): String`, `EmailAddress.mask(email: String): String` (the mask is `ra•••@gmail.com`: keep ≤2 leading characters).
  - `ConfirmedEmailService.confirm(email: String)` and `ConfirmedEmailService.isConfirmed(email: String): Boolean`.
  - `MandateEntity.confirmationTokenHash: String?`, `confirmationSentAt: Date?`, `confirmationExpiresAt: Date?`, `confirmationConfirmedAt: Date?`
  - `MandateRepository.findByConfirmationTokenHash(hash: String): MandateEntity?`
  - `MandateRepository.findByConfirmationTokenHashForUpdate(hash: String): MandateEntity?`
  - `MandateRepository.findByStatusAndConfirmationExpiresAtBefore(status: MandateStatus, at: Date): List<MandateEntity>`
  - `MandateConfirmationService.ttlHours: Int` (the configured 72), `newToken(): ConfirmationToken`, `expiresAt(now: Date): Date`, `lookup(token: String): MandateConfirmation`, `confirm(token: String): MandateEntity`, `confirm(mandate: MandateEntity): MandateEntity` (the same transition, for the existing-search branch), `expired(): List<Long>`, `expire(id: Long)`
  - `data class ConfirmationToken(val raw: String, val hash: String)`

- [ ] **Step 1: Write the migration** `V42_0__mandate-email-confirmation.sql` with exactly:
  - `ALTER TABLE T_MANDATE ADD COLUMN confirmation_token_hash CHAR(64) DEFAULT NULL, ADD COLUMN confirmation_sent_at DATETIME DEFAULT NULL, ADD COLUMN confirmation_expires_at DATETIME DEFAULT NULL, ADD COLUMN confirmation_confirmed_at DATETIME DEFAULT NULL;`
  - `CREATE UNIQUE INDEX UK_MANDATE_confirmation_token_hash ON T_MANDATE(confirmation_token_hash);` (MySQL allows many NULLs).
  - `CREATE INDEX I_MANDATE_confirmation_expires_at ON T_MANDATE(status, confirmation_expires_at);`
  - `CREATE TABLE T_CONFIRMED_EMAIL(email_hash CHAR(64) NOT NULL, confirmed_at DATETIME NOT NULL, PRIMARY KEY(email_hash)) ENGINE = InnoDB;` — global (no `tenant_id`), hash only, the shared store of an address confirmed by a mandate **or an OTP sign-in**; the table mirrors `V21_0__email-address.sql`'s hash-only decision.
  - Comment each block in English: the token is hashed, the address is global, the index serves the expiry job.

- [ ] **Step 2: Add the four nullable fields** to `MandateEntity` (before `@Version`), each with a KDoc line saying why it exists: the hashed token, when the e-mail was sent, when it expires, when it was confirmed. `copy()` must carry them (data class).

- [ ] **Step 3: Add the three repository methods.** `findByConfirmationTokenHash` and the `@Lock(LockModeType.PESSIMISTIC_WRITE)` `findByConfirmationTokenHashForUpdate` both filtered by the entity's `@TenantId`; `findByStatusAndConfirmationExpiresAtBefore` a derived query.

- [ ] **Step 4: Write the failing `EmailAddressTest`** (plain unit):
  - `normalize("  Ray.Sponsible@GMAIL.com ")` is `ray.sponsible@gmail.com`.
  - `hash` of `ray.sponsible@gmail.com` is the known 64-char SHA-256 hex value (pin one literal).
  - `mask("ray.sponsible@gmail.com")` is `ra•••@gmail.com`; `mask("ab@x.cm")` is `a•••@x.cm`; the domain is kept.
  - `EmailAddress` normalizes (`trim().lowercase()`), hashes (SHA-256 hex) and masks; the hash of `ray.sponsible@gmail.com` is a pinned 64-char literal. The refactor keeps the existing `EmailVerificationServiceTest` green.

- [ ] **Step 5: Implement `EmailAddress`** in `platform/mail/verification` (normalize, SHA-256 hex with the existing `BigInteger(1, digest).toString(16).padStart(64, '0')` algorithm, mask) and refactor `EmailVerificationService` to call it; delete its private `sha256`. Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EmailAddressTest,EmailVerificationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false` — expect PASS.

- [ ] **Step 6: Write the failing `ConfirmedEmailServiceTest`** (plain unit, mocked repository and fixed `Clock`):
  - `confirm("  Ray.Sponsible@GMAIL.com ")` upserts the hash of `ray.sponsible@gmail.com` with the clock's date.
  - `confirm` twice calls the repository's single-statement upsert twice and leaves one row (mock `upsert` twice, assert no duplicate logic).
  - `isConfirmed("Ray.Sponsible@GMAIL.com")` asks the repository with the normalized hash and returns its answer.
  - The service logs no address (capture the appender; the address is absent).

- [ ] **Step 7: Implement the entity, repository and service.** `ConfirmedEmailEntity` maps `T_CONFIRMED_EMAIL` (`emailHash` `@Id`, `confirmedAt`). `ConfirmedEmailRepository : CrudRepository<ConfirmedEmailEntity, String>` exposes `existsById` and a native `@Modifying` `upsert(emailHash, confirmedAt)` using `INSERT ... ON DUPLICATE KEY UPDATE confirmed_at = confirmed_at` (the first confirmation time is kept). `ConfirmedEmailService` owns the normalization/hash and the clock; KDoc says it is global, hash-only, idempotent and shared by OTP and mandate. Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ConfirmedEmailServiceTest' -Dsurefire.failIfNoSpecifiedTests=false` — expect PASS.

- [ ] **Step 8: Write the failing `MandateConfirmationServiceTest`** (plain unit, mocked collaborators):
  - `newToken` returns a raw token of 43 URL-safe characters (32 random bytes) and its SHA-256 hex hash, and two calls differ.
  - `lookup` returns `READY` for a valid unconfirmed mandate, `ALREADY_CONFIRMED` when `confirmationConfirmedAt` is set, `EXPIRED` when `confirmationExpiresAt` is in the past or the status is no longer `PENDING_CONFIRMATION`, and throws 404 `MANDATE_CONFIRMATION_NOT_FOUND` for an unknown token. The returned `maskedEmail` is the customer party's e-mail masked with `EmailAddress.mask`, never the plaintext.
  - `confirm` on a valid token saves the mandate `PENDING_ASSIGNMENT` with `confirmationConfirmedAt`, calls `ConfirmedEmailService.confirm(customerParty.email)`, publishes `MandateCreatedEvent` (after commit), and never logs the raw token. `confirm(mandate)` performs the same transition for a loaded `PENDING_CONFIRMATION` mandate (the existing-search branch) and is a no-op on any other status.
  - `confirm` on an already-confirmed token throws 409 `MANDATE_ALREADY_CONFIRMED` without saving; on an expired token 409 `MANDATE_CONFIRMATION_EXPIRED`.
  - `expire(id)` on a `PENDING_CONFIRMATION` mandate saves it `CANCELLED` with `cancellationCode = EXPIRED`; on any other status it changes nothing.

- [ ] **Step 9: Implement `MandateConfirmationService`** so the test passes. Constructor: `MandateRepository`, `ConfirmedEmailService`, `CustomerService`, `LocationService`, `Clock`, `ApplicationEventPublisher`, `@param:Value("\${ndopify.mandate.confirmation.ttl-hours}") private val ttlHoursValue: Long`. Details:
  - expose `val ttlHours: Int get() = ttlHoursValue.toInt()` for the endpoint and the pages.
  - `newToken()` = `SecureRandom` 32 bytes, `Base64.getUrlEncoder().withoutPadding().encodeToString`; the token hash is **SHA-256 hex of the raw token** (a local `sha256(raw)` helper), never `EmailAddress.hash` — an e-mail hash and a token hash are different values; `EmailAddress.hash` is only used for addresses.
  - `expiresAt(now)` = `Date(now.time + ttlHours * 3_600_000)`.
  - `lookup` uses `customerService.findById(mandate.customerId).party.email`, masks it with `EmailAddress.mask`, resolves `cityName`/`neighborhoodName` through `LocationService`, and returns `MandateConfirmation(state, mandateType, listingType, cityName, neighborhoodName, price = Money(mandate.price, mandate.currencyCode, mandate.pricePeriodicityType), maskedEmail, ttlHours)`.
  - `confirm` takes the row lock, re-checks the state, saves `confirmationConfirmedAt` + `PENDING_ASSIGNMENT`, calls `confirmedEmailService.confirm(customer.party.email)`, and publishes `MandateCreatedEvent` from the transaction. `confirm(mandate)` re-loads the row by id under the same pessimistic lock before its state re-check, so the existing-search branch cannot race a link confirmation into two dispatches.
  - The service KDoc lists the error codes in order: 404 not-found → 409 expired → 409 already-confirmed (API-4), and states the token is a credential.

- [ ] **Step 10: Add `DELETE FROM T_CONFIRMED_EMAIL;` to `clean.sql`** (children before parents is not relevant: the table is global).

- [ ] **Step 11: Run the tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EmailAddressTest,ConfirmedEmailServiceTest,MandateConfirmationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 12: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V42_0__mandate-email-confirmation.sql modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailAddress.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server/service/EmailVerificationService.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/ConfirmedEmailEntity.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao/ConfirmedEmailRepository.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ConfirmedEmailService.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateConfirmationService.kt modules/ndopify-server/src/test/kotlin modules/ndopify-server/src/test/resources/db/test/clean.sql
git commit -m "feat(server): persist the confirmed-address store and a mandate confirmation token (#678)"
```

---

### Task 3: Server — OTP sign-in confirms, gating, the confirmation event, the mailet and the template

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateOtpEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordEndpointTest.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` (`create` only)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt` (or modify it when it exists)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateConfirmationRequestedEvent.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateConfirmationEventListener.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/mandate/confirmation.mjml`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailetTest.kt`

**Interfaces:**
- Consumes: `ConfirmedEmailService` (Task 2), `MandateConfirmationService` (Task 2), `CreateMandateResponse` (Task 1).
- Produces:
  - `data class MandateConfirmationRequestedEvent(val mandateId: Long, val tenantId: Long, val token: String)`
  - `MandateConfirmationMailet.send(mandateId: Long, token: String)`
  - `MandateService.create` returns the mandate with `status = PENDING_CONFIRMATION` when confirmation is required, else `PENDING_ASSIGNMENT`.
  - `AuthenticationService.authenticate` calls `ConfirmedEmailService.confirm(request.email)` after a successful `AuthType.OTP` authentication, and never after `AuthType.PASSWORD`.

- [ ] **Step 1: Write the failing OTP hook test** in `AuthenticationServiceTest` (plain unit): a mocked `AuthenticatorProvider` returns an `Authenticator` for `AuthType.OTP` and for `AuthType.PASSWORD`; `authenticate` with `authType = OTP` returns the token and calls `confirmedEmailService.confirm("Ray.Sponsible@GMAIL.com")` (the `ConfirmedEmailService` normalizes inside); with `authType = PASSWORD` it returns the token and never calls `confirm`. Add the `ConfirmedEmailService` mock to the constructor.

- [ ] **Step 2: Run it** — expected FAIL (the hook does not exist). Then add the hook to `AuthenticationService.authenticate`:
  ```kotlin
  val accessToken = authenticator.authenticate(request)
  if (request.authType == AuthType.OTP) confirmedEmailService.confirm(request.email)
  return accessToken
  ```
  and the constructor dependency. KDoc: a successful OTP sign-in records the address in the shared store; a password sign-in never does (this is the only source besides a mandate confirmation). Run the test — expect PASS.

- [ ] **Step 3: Write the failing endpoint assertions**:
  - In `AuthenticateOtpEndpointTest.login`, `email is case insensitive` and the e-signature `signer signs in to e-signature`, autowire `ConfirmedEmailRepository` and assert `existsById(EmailAddress.hash("ray.sponsible@gmail.com"))` / the signer's address.
  - In `AuthenticatePasswordEndpointTest`, add a test that a successful password login leaves `T_CONFIRMED_EMAIL` empty for that e-mail.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthenticateOtpEndpointTest,AuthenticatePasswordEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false` — expect FAIL on the new assertions; then pass with the Step 2 hook. (The endpoint test class needs the `clean.sql` delete added in Task 2.)

- [ ] **Step 4: Write the failing gating tests** in `MandateServiceTest` (plain unit, mocked):
  - `create` for a new address (`owner == null`, `isConfirmed` false) saves `PENDING_CONFIRMATION`, sets a non-null `confirmationTokenHash` and `confirmationExpiresAt`, publishes `MandateConfirmationRequestedEvent`, and never `MandateCreatedEvent`.
  - `create` when `partyService.findByEmailOrNull` returns the caller's party (`owner.id == callerPartyId`) saves `PENDING_ASSIGNMENT` and publishes `MandateCreatedEvent` (AC7).
  - `create` when `ConfirmedEmailService.isConfirmed` is true (the OTP or a previous mandate) saves `PENDING_ASSIGNMENT`, publishes `MandateCreatedEvent`, and publishes no confirmation event (AC7).
  - `create` that attaches to an existing `PENDING_CONFIRMATION` search (the listing interest) with a confirmed address marks that search `PENDING_ASSIGNMENT` (via `MandateConfirmationService.confirm(mandate)`), publishes `MandateCreatedEvent`, and returns it with no confirmation event (AC7: the guarantee reaches the existing-search path too).

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest' -Dsurefire.failIfNoSpecifiedTests=false` — expect FAIL.

- [ ] **Step 5: Change `MandateService.create`**:
  - After `owner` and `customer` are resolved, compute `callerPartyId = callerService.findPartyIdOrNull()` and `confirmed = (owner != null && callerPartyId != null && owner.id == callerPartyId) || confirmedEmailService.isConfirmed(request.email)` (the first clause is the signed-in owner; the second is the shared store).
  - `val token = if (confirmed) null else confirmationService.newToken()`.
  - Save the mandate with `status = if (confirmed) PENDING_ASSIGNMENT else PENDING_CONFIRMATION`, and the token hash, `confirmationSentAt = now` and `confirmationExpiresAt = confirmationService.expiresAt(now)` when not confirmed.
  - Publish `MandateConfirmationRequestedEvent(mandate.id!!, TenantContext.get()!!, token!!.raw)` when confirmation is required, else `MandateCreatedEvent` (after commit), as today.
  - Keep the existing-search branch: it creates nothing, and its interest is recorded as today. **But** when the existing mandate is `PENDING_CONFIRMATION` and `confirmed` is true (the address is now confirmed by OTP or a previous mandate, or the caller owns it), call `confirmationService.confirm(existing)` and return the updated mandate, so a submission from an already-confirmed address still dispatches directly (AC7); its confirmation event is not republished and the `ExistingSearchInterestEvent` keeps its own `accepted = speaksForCustomer` flag.
  - Add `ConfirmedEmailService` and `MandateConfirmationService` to the constructor (the latter is already used for the token/expiry). Run the gating tests — expect PASS.

- [ ] **Step 6: Write the failing mailet test** `MandateConfirmationMailetTest`:
  - `send(mandateId, "raw-token")` sends one `Email` to the customer's party e-mail whose body contains `/{partnerCentralUrl}/confirm-mandate?token=raw-token` and the French copy, and whose subject is French.
  - When the tenant's `partnerCentralUrl` is null, `send` sends nothing and logs no address/token (capture the appender; assert the raw token and the address are absent).

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationMailetTest' -Dsurefire.failIfNoSpecifiedTests=false` — expect FAIL.

- [ ] **Step 7: Implement the event, listener and mailet**:
  - `MandateConfirmationRequestedEvent` KDoc: the raw token is a credential; the event is in-process only and is never logged.
  - `MandateConfirmationEventListener.onRequested` is `@Async @TransactionalEventListener(AFTER_COMMIT)`, sets `TenantContext` and `DefaultKVLogger`, logs ids/counts only, catches and logs failures (never rethrows), removes the thread locals.
  - `MandateConfirmationMailet` builds `Email(recipient = Receipient(party.email, party.fullName()), subject = "Confirmez votre adresse e-mail — ${tenant.name}", body = resolve("/mail/mandate/confirmation.mjml", context))` where `confirm_url = "${tenant.partnerCentralUrl.removeSuffix("/")}/confirm-mandate?token=$token"`, `ttl_hours = ttlHours`, plus `tenant_logo_url` and `recipient_name`. Log a warning (tenant id and mandate id only) when `partnerCentralUrl` is blank and return without sending.

- [ ] **Step 8: Write `confirmation.mjml`** from the approved e-mail mock `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/mail/mandate-confirm.html`: tenant logo, greeting, "Votre demande est enregistrée. Confirmez votre adresse e-mail pour l'envoyer aux agents.", a single button to `{{confirm_url}}` (the CTA lands on the confirmation page), "Sans confirmation sous {{ttl_hours}} heures, votre demande expire.", the sign-off. Use `{{> mail/fragments/styles.mjml}}` like `mail/security/otp.mjml`.

- [ ] **Step 9: Run the server tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthenticationServiceTest,MandateServiceTest,MandateConfirmationMailetTest,MandateConfirmationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationService.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server modules/ndopify-server/src/main/resources/mail/mandate/confirmation.mjml modules/ndopify-server/src/test/kotlin
git commit -m "feat(server): confirm an address on OTP sign-in and gate a new mandate on it (#678)"
```

---

### Task 4: Server endpoints, public routes, expiry job and config

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt` (`create` response only)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/mandate/MandateConfirmationEndpointsTest.sql` (plus `.clean.sql` if the suite expects one)

**Interfaces:**
- Consumes: `MandateConfirmationService`, `ConfirmedEmailService`, `CreateMandateResponse`, `ConfirmMandateRequest`, `GetMandateConfirmationResponse` (Tasks 1–3).
- Produces: `POST /v1/mandates` → `CreateMandateResponse` with `confirmationRequired`, `confirmationTtlHours`, `maskedEmail`; `GET /v1/mandates/confirmation?token=…` → `GetMandateConfirmationResponse`; `POST /v1/mandates/confirmation` with `ConfirmMandateRequest` → 204 / 404 / 409.

- [ ] **Step 1: Write the failing endpoint test** `MandateConfirmationEndpointsTest` (`AuthorizationAwareEndpointIntegrationTest`, MySQL):
  - `POST /v1/mandates` with a fresh e-mail returns `confirmationRequired = true`, `confirmationTtlHours = 72`, `maskedEmail = "ra•••@gmail.com"`, and the mandate saved by the repository is `PENDING_CONFIRMATION` with no assignment.
  - The GreenMail message for that e-mail contains `/confirm-mandate?token=`; extract the token.
  - `GET /v1/mandates/confirmation?token=<token>` returns `confirmation.state == READY` and the masked e-mail (not the plaintext).
  - `POST /v1/mandates/confirmation` with the token returns 204; the repository shows `PENDING_ASSIGNMENT`, `confirmationConfirmedAt` set, a PENDING assignment exists, and `T_CONFIRMED_EMAIL` holds the address's hash.
  - A second `POST` returns 409 `MANDATE_ALREADY_CONFIRMED` and creates no second assignment.
  - An expired token: after extracting the token, set the mandate's `confirmationExpiresAt` to a past date with the repository (`dao.save(mandate.copy(confirmationExpiresAt = Date(0)))`), then `POST` → 409 `MANDATE_CONFIRMATION_EXPIRED`.
  - An unknown token `GET` and `POST` → 404 `MANDATE_CONFIRMATION_NOT_FOUND`.
  - The same token under `X-Tenant-ID: 2` → 404 (TEN-2).
  - A create whose `Authorization` token's party owns the e-mail (use the base class's user `11`/party fixture) returns `confirmationRequired = false` and has an assignment (AC7).
  - **OTP-confirmed address:** call `confirmedEmailService.confirm("otp-confirmed@example.com")` (or log in through the OTP endpoint in the fixture), then `POST /v1/mandates` with that e-mail and no token: `confirmationRequired = false`, `PENDING_ASSIGNMENT`, an assignment exists, and **no** GreenMail message contains `/confirm-mandate?token=` for that address (AC7).

- [ ] **Step 2: Run it** — expected FAIL (the endpoint does not exist).

- [ ] **Step 3: Implement `MandateConfirmationEndpoints`** with `@RestController @RequestMapping("/v1/mandates")`, `@GetMapping("/confirmation")` and `@PostMapping("/confirmation") @ResponseStatus(NO_CONTENT)` exactly as the Interfaces block. The `GET` requires `@RequestParam token`; the service throws the codes. The endpoint only maps HTTP to the service (SOC-2).

- [ ] **Step 4: Fill `CreateMandateResponse` in `MandateEndpoints.create`**: inject `MandateConfirmationService`; return `CreateMandateResponse(mandateId, confirmationRequired = mandate.status == PENDING_CONFIRMATION, confirmationTtlHours = confirmationService.ttlHours, maskedEmail = EmailAddress.mask(request.email))`.

- [ ] **Step 5: Add both routes to `PublicEndpoints.TENANT`** with `matcher.matcher(HttpMethod.GET, "/v1/mandates/confirmation")` and `matcher.matcher(HttpMethod.POST, "/v1/mandates/confirmation")`, next to `POST /v1/mandates`.

- [ ] **Step 6: Add the expiry job.** In `MandateJobs`, inject `MandateConfirmationService` and add `@Scheduled(cron = "\${ndopify.mandate.confirmation.expire.cron}") fun expireConfirmations() = forEachTenant("expire-confirmation") { confirmationService.expired().count { id -> expireOne(id) } }`. `expireOne(id)` calls `confirmationService.expire(id)` in its own transaction and catches/logs each item's failure so one skips that item, never the run. `expired()` returns the ids of `PENDING_CONFIRMATION` mandates whose `confirmationExpiresAt` is past. Add `ndopify.mandate.confirmation.ttl-hours: 72` and `expire.cron: "0 */15 * * * ?"` under `mandate:` in `application.yml` with an English comment each.

- [ ] **Step 7: Run the endpoint test**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (it runs against a real, Flyway-migrated MySQL; the `db` lock applies).

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpoints.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt modules/ndopify-server/src/main/resources/application.yml modules/ndopify-server/src/test/kotlin modules/ndopify-server/src/test/resources/db/test
git commit -m "feat(server): expose the mandate confirmation, its response fields and expiry (#678)"
```

---

### Task 5: Partner Central — the two wizards' outcome (port the approved prototype)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/SubmittedMandate.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/find-property.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer-property.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/join.css` (the next-steps callout rules)
- Test: `FindPropertyControllerTest`, `OfferPropertyControllerTest`, `FindPropertyTemplateTest`, `OfferPropertyTemplateTest` (add cases)

**Interfaces:**
- Consumes: `CreateMandateResponse(confirmationRequired, confirmationTtlHours, maskedEmail)` (Task 1).
- Produces: `SubmittedMandate.confirmationRequired: Boolean`, `SubmittedMandate.confirmationTtlHours: Int`, `SubmittedMandate.maskedEmail: String` (defaults `false` / `0` / `""`); the two templates render the waiting or the sent-directly variant from them.

- [ ] **Step 1: Write the failing controller/template tests**:
  - `FindPropertyControllerTest.submit` asserts the controller reads `confirmationRequired`, `confirmationTtlHours` and `maskedEmail` from the client response and stores them on `SubmittedMandate`.
  - `FindPropertyTemplateTest` renders the confirmation with `confirmationRequired = true`: the page contains the waiting copy ("Elle part chez les agents dès que votre adresse est confirmée"), an `alert alert--info` callout, its title "Vérifiez votre adresse e-mail", "Ouvrez l'e-mail envoyé à", the masked address, "72" and "votre demande expire"; it never contains "Un agent vous est attribué" or "Il vous contacte sous 24 heures". The callout sits before the `<ol class="next-steps">`.
  - The same with `confirmationRequired = false`: the page contains "Vous n'avez rien à confirmer" and "envoyée aux agents", and no "Vérifiez votre adresse e-mail".
  - The same two cases for `OfferPropertyControllerTest` / `OfferPropertyTemplateTest` (the waiting title is "Bien enregistré", the copy "Il est proposé aux agents dès que votre adresse est confirmée", the 72-hour line "votre bien n'est pas proposé aux agents").

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyControllerTest,OfferPropertyControllerTest,FindPropertyTemplateTest,OfferPropertyTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL (the controllers ignore the response).

- [ ] **Step 2: Store the outcome.** In both `submit` methods, capture the `CreateMandateResponse` from `mandateClient.create(...)` and set `SubmittedMandate(..., confirmationRequired = response.confirmationRequired, confirmationTtlHours = response.confirmationTtlHours, maskedEmail = response.maskedEmail)`. Add the three fields to `SubmittedMandate`. In the `show`/confirmation model, add `confirmationRequired`, `confirmationTtlHours` and use `submitted.maskedEmail` (falling back to `LoginController.maskEmail(submitted.email)` for a session written before the deploy).

- [ ] **Step 3: Port the approved prototype into the templates.** Replace the confirmation section of `find-property.html` and `offer-property.html` with the approved prototype's two variants (paths: `docs/prototype/partner-central/find-property.html`, `docs/prototype/partner-central/offer-property.html`):
  - `th:if="${confirmationRequired}"`: the waiting section (title "Demande enregistrée" / "Bien enregistré", the intro paragraph, the `alert alert--info` callout with the mail icon, "Vérifiez votre adresse e-mail", "Ouvrez l'e-mail envoyé à <strong th:text="${maskedEmail}">…</strong>. Sans confirmation sous <span th:text="${confirmationTtlHours}">72</span> heures, votre demande expire.", then the remaining numbered steps).
  - `th:unless="${confirmationRequired}"`: the sent-directly section from the same prototypes ("Demande envoyée" / "Bien proposé", "Vous n'avez rien à confirmer : votre demande a été envoyée aux agents").
  - Keep the existing masked email, WhatsApp and contact-period bindings. Never hard-code 72 in the templates (use `confirmationTtlHours`).
- [ ] **Step 4: Port the callout CSS** from the approved prototype `docs/prototype/partner-central/assets/css/rejoindre.css` into `modules/ndopify-partner-central/src/main/assets/css/join.css`: `.confirmation .alert { text-align: left; }`, `.confirmation .next-steps { margin-top: var(--space-4); }`, `.confirmation .alert strong { overflow-wrap: anywhere; }`. No new token or value.

- [ ] **Step 5: Run the tests** — expect PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty modules/ndopify-partner-central/src/main/resources/templates/find-property.html modules/ndopify-partner-central/src/main/resources/templates/offer-property.html modules/ndopify-partner-central/src/main/assets/css/join.css modules/ndopify-partner-central/src/test/kotlin
git commit -m "feat(npc): show the wizards' e-mail-confirmation outcome with the inbox callout (#678)"
```

---

### Task 6: Partner Central — the public confirmation page (one-click navigation and prefetch fallback)

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt`
- Test: `ConfirmMandateControllerTest`, `ConfirmMandateRulesTest`, `ConfirmMandateTemplateTest`, `NdMandateClientTest`

**Interfaces:**
- Consumes: `GET /v1/mandates/confirmation`, `POST /v1/mandates/confirmation` (Task 4), `MandateConfirmation`, `MandateConfirmationState` (Task 1).
- Produces: `NdMandateClient.confirmation(token: String): MandateConfirmation`, `NdMandateClient.confirm(token: String)`; routes `GET /confirm-mandate` and `POST /confirm-mandate`; `ConfirmMandateRules.isUserNavigation(method: String, purpose: String?, secPurpose: String?, secFetchMode: String?, secFetchUser: String?): Boolean`.

- [ ] **Step 1: Write the failing client test** in `NdMandateClientTest` (`MockRestServiceServer`): `confirmation("t")` GETs `/v1/mandates/confirmation?token=t` and parses `GetMandateConfirmationResponse`; `confirm("t")` POSTs `/v1/mandates/confirmation` with `{"token":"t"}` and expects 204. Implement both methods.

- [ ] **Step 2: Write the failing `ConfirmMandateRulesTest`** (plain unit) with these cases:
  - `GET`, no headers → false (absent `Sec-Fetch-*` is not a navigation).
  - `HEAD` with `Sec-Fetch-Mode: navigate` / `Sec-Fetch-User: ?1` → false (never HEAD).
  - `GET` with `Purpose: prefetch` → false; `Purpose: prefetch;prerender` → false; `Sec-Purpose: prefetch` → false; `Sec-Purpose: prerender` → false.
  - `GET` with `Sec-Fetch-Mode: navigate`, `Sec-Fetch-User: ?1`, no purpose → true.
  - `GET` with `Sec-Fetch-Mode: navigate`, no `Sec-Fetch-User` → false.
  - `GET` with `Sec-Fetch-Mode: cors`, `Sec-Fetch-User: ?1` → false.
  - `GET` with `Sec-Fetch-Mode: navigate`, `Sec-Fetch-User: ?0` → false.
  Implement the rules: trim/lowercase the purpose tokens; `Purpose`/`Sec-Purpose` split on `[;,]`; a `prefetch` or `prerender` token wins; `Sec-Fetch-Mode` must be present and `navigate`; `Sec-Fetch-User` must be exactly `?1`; the method must be `GET`. KDoc: these headers are client-controlled and best-effort, never an authorization.

- [ ] **Step 3: Write the failing controller tests** in `ConfirmMandateControllerTest` (`MockMvc` standalone, mocked `NdMandateClient`):
  - `GET /confirm-mandate` without a token renders `state = invalid`.
  - `GET /confirm-mandate?token=t` with a READY `MandateConfirmation` and no `Sec-Fetch-*` headers renders `state = ready` with the recap and the token, calls `confirmation("t")`, and **never** calls `confirm` (the token is not consumed).
  - `Purpose: prefetch` and `Sec-Purpose: prefetch;prerender` behave as the headerless case (ready, no `confirm`).
  - `HEAD /confirm-mandate?token=t` renders `ready` (body suppressed), calls `confirmation`, never `confirm`.
  - A navigation (`GET`, `Sec-Fetch-Mode: navigate`, `Sec-Fetch-User: ?1`) calls `confirm("t")`, never `confirmation`, and returns 303 with `Location: /confirm-mandate?done=1`.
  - With `ALREADY_CONFIRMED` renders `already-confirmed`; with `EXPIRED` renders `expired`.
  - A 404 from the lookup renders `invalid`; a 5xx/`RestClientException` renders `unavailable`.
  - `POST /confirm-mandate` with a token calls `confirm`, then redirects 303 to `/confirm-mandate?done=1`; a 409 `MANDATE_ALREADY_CONFIRMED` renders `already-confirmed`; a 409 `MANDATE_CONFIRMATION_EXPIRED` renders `expired`; a 404 renders `invalid`; other failures render `unavailable`.
  - `GET /confirm-mandate?done=1` renders `success` without calling the client.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ConfirmMandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 4: Implement the controller** at `/confirm-mandate`:
  - `@GetMapping` with optional `token` and `done` and `HttpServletRequest`: `done != null` → `success`; blank token → `invalid`; if `ConfirmMandateRules.isUserNavigation(request.method, request.getHeader("Purpose"), request.getHeader("Sec-Purpose"), request.getHeader("Sec-Fetch-Mode"), request.getHeader("Sec-Fetch-User"))` → `client.confirm(token)` then `RedirectView("/confirm-mandate?done=1")` with `HttpStatus.SEE_OTHER` (303); else `client.confirmation(token)` and render the lookup state, adding the returned `confirmation` to the model (for the recap and the "Refaire ma demande" target) and the query `token` for the `ready` form. When the lookup has no `mandateType` (invalid/unknown), the "Refaire ma demande" target defaults to `/find-property`.
  - `@PostMapping` with `@RequestParam(name = "token", required = false) token: String?`: blank → `invalid`; else `client.confirm(token)` then 303; a 409 renders the server's state; a 404 renders `invalid`; other failures render `unavailable`.
  - Map the server codes with the existing `ErrorResponse` `getResponseBodyAs` pattern; a 409's code chooses `already-confirmed`/`expired`.
  - The controller's `companion object` holds the six view-state strings `ready`, `success`, `expired`, `already-confirmed`, `invalid`, `unavailable`; map `MandateConfirmationState.READY → ready`, `EXPIRED → expired`, `ALREADY_CONFIRMED → already-confirmed`, `UNKNOWN → invalid`.

- [ ] **Step 5: Write the failing template test** `ConfirmMandateTemplateTest` (real Thymeleaf engine): for each of `ready`, `success`, `expired`, `already-confirmed`, `invalid`, `unavailable`, the rendered HTML contains its French title ("Votre demande est enregistrée", "Adresse e-mail confirmée", "Ce lien a expiré", "Adresse e-mail déjà confirmée", "Ce lien n'est pas valide", "Confirmation indisponible"); the `ready` state has a real `<form method="post" action="/confirm-mandate">` with the token and the masked address; the `already-confirmed` state uses the success layout (`class="confirmation` and `confirmation__mark`) with the body "Votre demande a bien été transmise aux agents de votre secteur." and *Retour à l'accueil*; the `success` state has no form.

- [ ] **Step 6: Port `confirm-mandate.html`** from the approved prototype `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/confirm-mandate.html`: one `<section>` per state, `th:if="${state == '…'}"`, the `ready` recap bound to the `MandateConfirmation` DTO (labels and prices through the existing `MandateLabels`/`TenantFormatter`), the confirm form posting the token, the already-confirmed success layout, and the "Refaire ma demande" link to `/find-property` or `/offer-property` chosen from `mandateType`. No `?state=` switcher (prototype-only), no script needed.

- [ ] **Step 7: Permit the routes** in `SecurityConfiguration`: `.requestMatchers("/confirm-mandate", "/confirm-mandate/**").permitAll()`.

- [ ] **Step 8: Run the tests** — expect PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html modules/ndopify-partner-central/src/test/kotlin
git commit -m "feat(npc): confirm a mandate link on navigation with a prefetch fallback (#678)"
```

---

### Task 7: ndopify-web — the listing interest outcome (port the approved prototype)

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClient.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt`
- Modify: `modules/ndopify-web/src/main/resources/templates/listing.html`
- Modify: `modules/ndopify-web/src/main/assets/css/listing.css` (the `.interest-done .alert` rules)
- Test: `NdMandateClientTest`, `ListingControllerTest`, `ListingTemplateTest` (add cases)

**Interfaces:**
- Consumes: `CreateMandateResponse(confirmationRequired, maskedEmail)` (Task 1).
- Produces: `NdMandateClient.create(request): CreateMandateResponse`; `ListingController` redirects `?interest=done#visit` (waiting) or `?interest=sent#visit` (sent directly), with the masked address as a flash attribute for the done render.

- [ ] **Step 1: Write the failing client test**: `NdMandateClientTest.create` parses `{"mandateId":12,"confirmationRequired":true,"maskedEmail":"ra•••@gmail.com"}` into `CreateMandateResponse(12, true, 0, "ra•••@gmail.com")`; the old body `{"mandateId":12}` still parses (`confirmationRequired = false`, `maskedEmail = ""`).

- [ ] **Step 2: Change `NdMandateClient.create`** to return `CreateMandateResponse` (defaulting like the npc client) instead of `Long`.

- [ ] **Step 3: Write the failing controller/template tests**:
  - `ListingControllerTest.interest` with a `confirmationRequired = true` response redirects to `{listing.url}?interest=done#visit`, carries the response's `maskedEmail` in the flash attributes; with `false` redirects to `{listing.url}?interest=sent#visit`; the honeypot and the 409 `MANDATE_RATE_LIMITED` still redirect to `?interest=done#visit` (without a server response).
  - `ListingTemplateTest` with `done = true` and `interestMaskedEmail = "ra•••@gmail.com"` renders the callout (`alert alert--info`, "Vérifiez votre adresse e-mail", "Ouvrez l'e-mail envoyé à", the masked address, "72" and "votre demande expire") and no "Un agent vous contacte sous 24 h"; with `sent = true` renders "Vous n'avez rien à confirmer" and "transmise aux agents".
Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='NdMandateClientTest,ListingControllerTest,ListingTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 4: Implement the outcome.** `ListingController.interest` keeps the `CreateMandateResponse` from `mandateClient.create` and calls `confirmation(listing, sent = !response.confirmationRequired, maskedEmail = response.maskedEmail)`; the honeypot/409 path calls `confirmation(listing, sent = false, maskedEmail = null)`. `confirmation(listing, sent, maskedEmail)` adds `maskedEmail` as a flash attribute (when present) and builds `?interest=done` or `?interest=sent`. `index`/`page` set `done = interest == "done"`, `sent = interest == "sent"`, and expose the flash's `interestMaskedEmail` to the template.

- [ ] **Step 5: Port the done blocks** into `listing.html` from the approved prototype `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/mvp/annonce.html`: the waiting block (`data-listing-interest-done`, `th:if="${done}"`) with "Merci, votre demande est enregistrée", "Elle part aux agents dès que vous confirmez votre adresse.", the `alert alert--info` callout ("Vérifiez votre adresse e-mail", "Ouvrez l'e-mail envoyé à <strong th:text="${interestMaskedEmail != null ? interestMaskedEmail : 'l''adresse saisie'}">l'adresse saisie</strong>. Sans confirmation sous 72 heures, votre demande expire."), and the sent block (`data-listing-interest-sent`, `th:if="${sent}"`) with "Vous n'avez rien à confirmer…". Update the form's privacy line to "Après confirmation de votre e-mail, un agent vous contacte sous 24 h. Seul l'agent voit vos coordonnées."

- [ ] **Step 6: Port the callout CSS** from the approved prototype `docs/prototype/web/mvp/assets/css/annonce.css` into `modules/ndopify-web/src/main/assets/css/listing.css`: `.interest-done .alert { max-width: 26rem; margin: var(--space-lg) auto 0; text-align: left; }` and `.alert strong { overflow-wrap: anywhere; }` (the page's `.alert` base already ships from #517).

- [ ] **Step 7: Run the tests** — expect PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web modules/ndopify-web/src/main/resources/templates/listing.html modules/ndopify-web/src/main/assets/css/listing.css modules/ndopify-web/src/test/kotlin
git commit -m "feat(web): show the listing interest e-mail-confirmation outcome with the inbox callout (#678)"
```

---

### Task 8: Full verification and the audits

**Files:** none new; a review sweep.

- [ ] **Step 1: Run the full reactor verification**

Run: `mvn verify -Dheadless=true`
Expected: BUILD SUCCESS — ktlint, all tests, the JaCoCo gate (root `AGENTS.md`).

- [ ] **Step 2: Audit the new status.** `grep -rn "PENDING_CONFIRMATION" modules/ndopify-partner-central/src/main modules/ndopify-web/src/main modules/ndopify-server/src/main` and confirm no agent list, no `MandateViews.STEPS`, and no `when (status)` fall-through maps it to an assigned state. Fix any that do (Review Focus 4).

- [ ] **Step 3: Audit the token.** `grep -rn "token" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate` and confirm the raw token appears only in the event, the mailet, the URL builder and the ready page's form — never in a log, a DTO returned by the GET lookup, or a KDoc example (Review Focus 1).

- [ ] **Step 4: Audit the module direction.** `grep -rn "com.wutsi.ndopify.mandate" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security` prints nothing; the shared confirmed-address service and the OTP hook are in security, and the mandate module imports them (Review Focus 7). `grep -rn "ConfirmedEmailService" modules/ndopify-server/src/main/kotlin` shows both the OTP hook and exactly one hash path.

- [ ] **Step 5: Audit the prefetch heuristic.** `grep -rn "Sec-Fetch\|Purpose" modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate` shows the heuristic in `ConfirmMandateRules` only; no controller treats it as an authorization, and no `confirm` call happens on the fallback path (Review Focus 8).

- [ ] **Step 6: Commit** any fix from the audits.

```bash
git add -p
git commit -m "chore(server): keep the confirmation status off agent surfaces and audit the shared store (#678)"
```

---

## QA

The profile configures no `qa` block (`qa.ui`/`qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run these on TEST after the deployment, in a fresh browser and a fresh e-mail inbox; AC4/AC6/AC8 need a real inbox, a terminal for the header variants and the clock; AC7 needs an OTP account in Partner Central and e-signature.

```yaml
- ac: AC1
  type: manual
  title: Trouver un bien waits for the customer's e-mail confirmation
  expect:
    - After submitting the wizard with a new e-mail, the confirmation page shows "Demande enregistrée" and "Elle part chez les agents dès que votre adresse est confirmée".
    - The "open your inbox" step is a tinted info callout with a mail icon and the title "Vérifiez votre adresse e-mail", above the numbered steps; it names "ra•••@gmail.com" and says "Sans confirmation sous 72 heures, votre demande expire".
    - It does not say an agent is assigned or will call within 24 h, and no agent receives an offer for this request before the address is confirmed.
  note: no runner on — the project profile configures no qa.ui/qa.api; needs the public wizard and an agent's incoming offers.
  prototype: docs/prototype/partner-central/find-property.html

- ac: AC2
  type: manual
  title: Proposer un bien waits for the customer's e-mail confirmation
  expect:
    - After submitting the wizard with a new e-mail, the page shows "Bien enregistré" and "Il est proposé aux agents dès que votre adresse est confirmée".
    - The "open your inbox" step is the same tinted callout, names "ra•••@gmail.com" and says "Sans confirmation sous 72 heures, votre bien n'est pas proposé aux agents".
    - It claims no agent assignment yet, and no agent receives an offer for this listing before confirmation.
  note: no runner on — same as AC1, on the owner wizard.
  prototype: docs/prototype/partner-central/offer-property.html

- ac: AC3
  type: manual
  title: Contacter l'agent waits for the customer's e-mail confirmation
  expect:
    - After submitting the listing's form with a new e-mail, the result shows "Merci, votre demande est enregistrée", "Elle part aux agents dès que vous confirmez votre adresse", and a tinted info callout "Vérifiez votre adresse e-mail" with "Ouvrez l'e-mail envoyé à ra•••@gmail.com" and "Sans confirmation sous 72 heures, votre demande expire".
    - No agent receives an offer for this listing interest before confirmation.
  note: no runner on — needs the public listing page and an agent's incoming offers.
  prototype: docs/prototype/web/mvp/annonce.html

- ac: AC4
  type: manual
  title: The e-mail link confirms on navigation; a prefetcher gets the recap fallback
  expect:
    - Opening the e-mail's link in a normal browser navigation lands directly on "Adresse e-mail confirmée" and "Votre demande a été envoyée aux agents de votre secteur" — no recap page and no second button.
    - Fetching the same link with a client that sends no Sec-Fetch-* headers (e.g. `curl`) shows the recap ("Votre demande est enregistrée", the masked address, "Confirmer mon adresse e-mail") and does not consume the token; opening the link in the browser afterwards still confirms.
    - A HEAD request (`curl -I`) does not consume the token either.
    - An agent in the request's city then receives the offer (or sees it on its home page), and reopening the used link shows "Adresse e-mail déjà confirmée" in the success layout with "Votre demande a bien été transmise aux agents de votre secteur."
  note: email + terminal — the link is in the customer's inbox and the header variants need curl; no runner on.
  prototype: docs/prototype/partner-central/confirm-mandate.html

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
  prototype: docs/prototype/partner-central/confirm-mandate.html

- ac: AC7
  type: manual
  title: Only an address never confirmed gets an e-mail
  expect:
    - Sign in to Partner Central with a one-time code, then submit a public form with that same address: the sent-directly screen shows "Vous n'avez rien à confirmer", no confirmation e-mail is sent, and the agent is offered the request immediately.
    - Sign in to the e-signature portal with a one-time code, then submit a public form with that same address: same result.
    - An address confirmed by a previous mandate, and a customer signed in with a valid token owning the submitted address, both get the sent-directly screen and no confirmation e-mail.
    - A password sign-in does not mark the address confirmed: a public form with a never-confirmed address still sends the confirmation e-mail.
  note: email — needs OTP accounts in both apps, a previous confirmed address and a signed-in customer; no runner on.
  prototype: docs/prototype/partner-central/find-property.html

- ac: AC8
  type: manual
  title: An invalid, expired or reused link dispatches nothing
  expect:
    - Reopening a used link shows "Adresse e-mail déjà confirmée" in the success layout with "Votre demande a bien été transmise aux agents de votre secteur.", and no second offer reaches an agent.
    - A malformed link shows "Ce lien n'est pas valide" and "Votre demande n'a pas été envoyée aux agents".
    - An expired link shows "Ce lien a expiré" and "Votre demande n'a pas été envoyée aux agents".
    - A confirmation failure shows "Confirmation indisponible" and offers a retry.
  note: no runner on — needs a used link, a hand-edited link, an expired link and a forced API failure.
  prototype: docs/prototype/partner-central/confirm-mandate.html
```
