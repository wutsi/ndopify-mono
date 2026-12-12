# A stranger's wrong sign-in codes no longer lock the user out — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The one-time-code wrong-attempt count belongs to the code it protects, not the account: a new code requested while locked is issued and clears the count and the lock, so a member who requests a code and types it correctly signs in whatever a stranger tried on earlier codes.

**Architecture:** `ndopify-server`'s OTP sign-in keeps its per-code cap and lock (`failed_attempts`, `locked_until`, `ndopify.security.otp.max-failed-attempts` / `lock-duration`), but a successful `POST /v1/otp` resets those two fields, and `OtpService.create` no longer refuses a locked account. No DTO, error code, schema or UI change: the existing `AUTH_ACCOUNT_LOCKED` / `AUTH_INVALID_CREDENTIALS` responses and the two login pages that read them are unchanged.

**Tech Stack:** Kotlin 2 / Spring Boot 3, JPA/Hibernate multi-tenancy, Flyway/MySQL, `kotlin.test` + `mockito-kotlin`, `TestRestTemplate` endpoint tests.

**Spec:** the story https://github.com/wutsi/ndopify-mono/issues/674, whose body holds AC1–AC5 and the decisions this plan implements.

## Global Constraints

- **No contract change:** no DTO, error code or response field changes; `AUTH_ACCOUNT_LOCKED` keeps its meaning — the *current* code is locked — with `error.data.lockedUntil` (API-3, API-4).
- **No schema change:** the existing `T_AUTH_FACTOR.failed_attempts` / `locked_until` columns are reused; no Flyway script (DATA-1, DATA-2).
- **Only the OTP factor changes:** the reset writes only the `OTP` row; a `PASSWORD` row's count and lock stay untouched.
- **Reset on a successful send only:** a send refused by the send limit writes nothing, so the count and the lock stay; the refusal path stays a no-op (`AuthFactorService.saveOtp`'s contract).
- **The send limit is unchanged:** `ndopify.security.otp.rate-limit.min-interval` / `max-per-hour` still gate every send, so the reset buys at most the configured sends' worth of guesses (DRY-1, OPS-19).
- **The cap is unchanged:** `max-failed-attempts` and `lock-duration` keep their values from `OtpProperties`; nothing is hard-coded (DRY-1).
- **The row is global:** `T_AUTH_FACTOR` has no `tenant_id`; the endpoints take their tenant from `X-Tenant-ID` as today, and no manual tenant predicate is added (TEN-2, TEN-7).
- **Privacy:** no address, code or token in a log, an error message or an event; this change adds no log line (SEC-4, PRIV-13).
- **Docs:** the KDoc and yml comments that say the count is per account are rewritten in the same change; `AGENTS.md` is not touched (DOC-3, DOC-7).
- **Tests:** `kotlin.test` assertions, `mockito-kotlin` mocks, tests mirror the main package; the behaviour change starts with a failing test (TDD-2, TDD-4, TDD-7).

## Review Focus

1. **The reset clearing the send counters** (`sent_count`, `sent_window_started_at`, `last_sent_at`): that would defeat the send limit. `saveOtp`'s copy must clear only `failed_attempts` and `locked_until` (OPS-19).
2. **A `PASSWORD` row's count or lock cleared by the OTP path:** `saveOtp` must save the `OTP` row it was handed, never a sibling factor.
3. **A send refused by the rate limit resetting the count:** the refusal must return before `dao.save`, leaving the row untouched (the existing `a refusal writes nothing` test).
4. **The lock check staying in `OtpAuthenticator`** (the current code still refuses the right code while locked) while the one in `OtpService.create` is removed — exactly one of the two goes.
5. **The lock semantics the pages read:** `AUTH_ACCOUNT_LOCKED` from `POST /v1/auth` still carries `lockedUntil`, and `AUTH_INVALID_CREDENTIALS` still carries `remainingAttempts`; Partner Central's `LoginController` and the e-signature `SignInSteps` are untouched.
6. **Concurrency:** two parallel sends must not both pass the send limit — `OtpService.create` reads the row `FOR UPDATE`; the reset must ride on that same locked instance.
7. **A locked row recovering to a full allowance:** both `failed_attempts` and `locked_until` are cleared, not just one (a stale `locked_until` keeps the account locked).
8. **The `kotlin.test` / `mockito-kotlin` conventions** and the existing fixture semantics (`@Sql` runs per test method, so a new fixture row is not shared across tests).

---

## File Structure

**`ndopify-server`** — all changes live in the `security` domain:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt` — `saveOtp` resets the count and the lock; its KDoc and `recordFailedAttempt`'s say the count is the current code's.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt` — `create` no longer refuses a locked account; its KDoc says so.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpProperties.kt` — KDoc only: the policy is per code.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/AuthFactorEntity.kt` — KDoc only: `isLocked` names the current code.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/OtpAuthenticator.kt` — KDoc only.
- `modules/ndopify-server/src/main/resources/application.yml` — the two `ndopify.security.otp` comments (comments only, values unchanged).
- Tests: `AuthFactorServiceTest.kt`, `AuthenticateOtpEndpointTest.kt`, `CreateOtpEndpointTest.kt`, `CreateOtpRateLimitEndpointTest.kt`, plus `src/test/resources/db/test/security/AuthenticateOtpEndpoint.sql` (one fixture row).

No `ndopify-dto`, migration, `ndopify-web-core`, Partner Central or e-signature file changes.

---

### Task 1: A successful send resets the OTP wrong-code count and the lock

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpProperties.kt` (KDoc)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/AuthFactorEntity.kt` (KDoc)
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (two comments)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `AuthFactorService.saveOtp(user, authFactor, data, expiresAt, now, rateLimit)` keeps its signature and now returns the saved row with `failedAttempts = 0` and `lockedUntil = null`.

- [ ] **Step 1: Write the failing unit test `a send resets the wrong-code count and the lock`** in `AuthFactorServiceTest`:

```kotlin
@Test
fun `a send resets the wrong-code count and the lock`() {
    val sent = factor.copy(
        failedAttempts = 3,
        lockedUntil = Date(now.toEpochMilli() + 60_000),
        lastSentAt = Date(now.toEpochMilli() - 120_000),
        sentCount = 2,
        sentWindowStartedAt = Date(now.toEpochMilli() - 120_000),
    )

    val saved = service.saveOtp(user, sent, "new-hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)

    assertEquals(0, saved.failedAttempts)
    assertNull(saved.lockedUntil)
    assertEquals("new-hash", saved.data)
    assertEquals(3, saved.sentCount)
    assertEquals(nowDate, saved.lastSentAt)
    assertEquals(sent.sentWindowStartedAt, saved.sentWindowStartedAt)
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthFactorServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL on `expected:<0> but was:<3>` and `expected:<null> but was:...`.

- [ ] **Step 3: Reset the two fields in `AuthFactorService.saveOtp`**

In the `copy(...)` that builds `row`, add `failedAttempts = 0` and `lockedUntil = null` next to `lastSentAt`. Do not touch `sentCount`, `sentWindowStartedAt` or `lastSentAt`.

Rewrite the method KDoc: the method stores a new code and counts the send, refuses a send the limit forbids (`429 AUTH_RATE_LIMITED`, `data.retryAt`), and **resets the wrong-code count and the lock because the count belongs to the code it protects**; a refusal writes nothing.

- [ ] **Step 4: Update the KDocs and yml comments that still say the count is per account**

- `OtpProperties`: "how many wrong one-time codes lock the current code, for how long" and the field comments "Wrong codes on one code after which it is locked" / "How long that code stays locked".
- `AuthFactorEntity.isLocked`: "Whether the current code's wrong-code streak locked the account"; note a new code clears it.
- `AuthFactorService.recordFailedAttempt`: "Counts one wrong code on the current code …; a new code clears it (`saveOtp`)".
- `application.yml`, under `ndopify.security.otp`: `max-failed-attempts: 5  # Wrong codes on one code after which it is locked` and `lock-duration: 1h  # How long that code stays locked`. Change the comments only.

- [ ] **Step 5: Replace the endpoint test `a new code keeps the count`** in `CreateOtpEndpointTest` with:

```kotlin
@Test
fun `a new code resets the count`() {
    val response = rest.postForEntity(
        "/v1/otp",
        CreateOtpRequest(email = "counted-otp@gmail.com", ttl = 300),
        Void::class.java,
    )

    assertEquals(HttpStatus.OK, response.statusCode)

    val authFactor = authFactorRepository.findById(23L).get()
    assertEquals(0, authFactor.failedAttempts)
    assertNull(authFactor.lockedUntil)
    assertNotEquals("old-otp-hash", authFactor.data)
}
```

- [ ] **Step 6: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthFactorServiceTest,CreateOtpEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpProperties.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/AuthFactorEntity.kt modules/ndopify-server/src/main/resources/application.yml modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt
git commit -m "fix(server): reset the OTP wrong-code count when a new code is sent (#674)"
```

---

### Task 2: A locked account may request a new code

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpRateLimitEndpointTest.kt`

**Interfaces:**
- Consumes: Task 1's reset in `saveOtp`.
- Produces: `OtpService.create(request)` keeps its signature and no longer throws `409 AUTH_ACCOUNT_LOCKED`; an unknown e-mail (404), a spent send limit (429) and every existing path are unchanged.

- [ ] **Step 1: Replace `a locked account gets no code`** in `CreateOtpEndpointTest` with:

```kotlin
@Test
fun `a locked account gets a new code and recovers`() {
    val response = rest.postForEntity(
        "/v1/otp",
        CreateOtpRequest(email = "locked-otp@gmail.com", ttl = 300),
        Void::class.java,
    )

    assertEquals(HttpStatus.OK, response.statusCode)

    val otp = authFactorRepository.findById(9L).get()
    assertEquals(0, otp.failedAttempts)
    assertNull(otp.lockedUntil)
    assertNotEquals("old-hash", otp.data)
    assertEquals("locked-otp@gmail.com", recipient(receivedMessage()).address)
}
```

- [ ] **Step 2: Replace `a locked account answers the lock before the limit`** in `CreateOtpRateLimitEndpointTest` with:

```kotlin
@Test
fun `a locked account gets a code, then the send limit applies`() {
    assertEquals(HttpStatus.OK, post("locked-otp@gmail.com").statusCode)
    assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1))

    val second = post("locked-otp@gmail.com")

    assertEquals(HttpStatus.TOO_MANY_REQUESTS, second.statusCode)
    assertEquals(ErrorCode.AUTH_RATE_LIMITED, second.body?.error?.code)
}
```

- [ ] **Step 3: Run them to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateOtpEndpointTest,CreateOtpRateLimitEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: the two new tests FAIL with `409 AUTH_ACCOUNT_LOCKED` where `200` is expected.

- [ ] **Step 4: Remove the locked-account refusal from `OtpService.create`**

Delete the `existing?.takeIf { it.isLocked(clock) }?.let { throw ConflictException(...) }` block, and the now-unused `import com.wutsi.ndopify.error.server.exception.ConflictException` (ktlint does not report unused imports — grep the file after the edit).

Rewrite the KDoc: a locked account **does** get a code — the send resets the lock and the count so a member can always recover from a stranger's guesses; an address over the send limit is still refused (`429 AUTH_RATE_LIMITED`, `data.retryAt`), leaving the stored code usable.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateOtpEndpointTest,CreateOtpRateLimitEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpRateLimitEndpointTest.kt
git commit -m "fix(server): let a locked OTP account request a new code (#674)"
```

---

### Task 3: Pin the stranger-recovery flow end to end

**Files:**
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateOtpEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/security/AuthenticateOtpEndpoint.sql` (one user/OTP row)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/OtpAuthenticator.kt` (KDoc)

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces: the endpoint-level behaviour AC1–AC3 name, pinned at `POST /v1/otp` + `POST /v1/auth`.

- [ ] **Step 1: Add a counted OTP fixture row** to `AuthenticateOtpEndpoint.sql`, after the user 9/10 block:

```sql
-- 11: two wrong codes already counted, not locked
INSERT INTO T_USER (id, email, deleted, created_at, deleted_at) VALUES
  (11, 'counted-otp@gmail.com', false, NOW(), NULL);

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id) VALUES
  (11, 1, 11);

INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at, last_logged_in_at, failed_attempts, locked_until) VALUES
  (11, 11, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL, 2, NULL);

INSERT INTO T_USER_APPLICATION (id, membership_id, application_id) VALUES
  (111, 11, 3);
```

- [ ] **Step 2: Write the failing tests** in `AuthenticateOtpEndpointTest`:

```kotlin
@Test
fun `a code requested after a lock signs in`() {
    doReturn(CODE).whenever(otpGenerator).generate()
    doReturn("hashed-code").whenever(passwordEncryptor).encrypt(any(), anyOrNull())

    assertEquals(HttpStatus.OK, createOtp("locked-otp@gmail.com").statusCode)

    val response = login("locked-otp@gmail.com", CODE)

    assertEquals(HttpStatus.OK, response.statusCode)
    assertEquals(9L, accessTokenService.decode(response.body!!.accessToken).getUserId())
    val authFactor = authFactorRepository.findById(9L).get()
    assertNull(authFactor.lockedUntil)
    assertEquals(0, authFactor.failedAttempts)
}

@Test
fun `a new code starts the count over`() {
    doReturn(CODE).whenever(otpGenerator).generate()
    doReturn("hashed-code").whenever(passwordEncryptor).encrypt(any(), anyOrNull())

    assertEquals(HttpStatus.OK, createOtp("counted-otp@gmail.com").statusCode)

    val response = loginError("counted-otp@gmail.com", "654321")

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
    assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    assertEquals(4, response.body?.error?.data?.get("remainingAttempts"))
}
```

- [ ] **Step 3: Run the class** (these are the regression pins for AC2/AC3 on top of Tasks 1–2; on the pre-change code the first answers `409 AUTH_ACCOUNT_LOCKED` and the second `remainingAttempts = 3`)

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthenticateOtpEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (with Tasks 1–2 applied).

- [ ] **Step 4: Update `OtpAuthenticator.checkCredentials`'s KDoc** so it names the current code: "Rejects every code while the **current code** is locked (a right one included: it isn't consumed); a new code clears the lock (`AuthFactorService.saveOtp`)." Behaviour is unchanged. Leave the existing `wrong codes count down, the fifth locks`, `the right code is refused while locked`, `an expired lock lets the right code through`, `used code cannot be reused` and `new code requested after a login can be used` tests untouched: they pin AC1 and AC5, and they must stay green.

- [ ] **Step 5: Run the security suite**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AuthFactorServiceTest,OtpAuthenticatorTest,CreateOtpEndpointTest,CreateOtpRateLimitEndpointTest,AuthenticateOtpEndpointTest,AuthenticateOtpLockConfigEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS. `AuthenticateOtpLockConfigEndpointTest`'s `the second wrong code locks the account` still passes: the cap is unchanged for one code.

- [ ] **Step 6: Run the module's full verification**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: BUILD SUCCESS (ktlint, the whole suite, the JaCoCo gate). The endpoint tests need a local MySQL (`root`, no password) and the SMTP server on `localhost:1025`.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateOtpEndpointTest.kt modules/ndopify-server/src/test/resources/db/test/security/AuthenticateOtpEndpoint.sql modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/OtpAuthenticator.kt
git commit -m "test(server): pin the OTP recovery flow after a stranger's guesses (#674)"
```

---

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run these on TEST after the deployment, against the TEST API, with a test member whose inbox you can read (Partner Central or e-signature).

```yaml
- ac: AC1
  type: manual
  title: Wrong codes still count and lock the current code
  expect:
    - After requesting a code and submitting four wrong codes, each POST /v1/auth answers 409 with error.code auth:invalid-credentials and error.data.remainingAttempts 4, 3, 2, 1.
    - The fifth wrong code answers 409 with error.code auth:account-locked and a non-empty error.data.lockedUntil.
    - The correct code submitted at that point answers 409 auth:account-locked (the current code is locked).
  note: no runner on — the profile configures no qa.api; needs a test member and a way to read the real code from its inbox.

- ac: AC2
  type: manual
  title: A new code requested while locked is sent and signs the member in
  expect:
    - With the account locked, POST /v1/otp answers 200 and the code e-mail arrives.
    - POST /v1/auth with the new code answers 200 with a non-empty accessToken.
  note: no runner on — the profile configures no qa.api; needs the test member's inbox and a locked state reached with five wrong codes.

- ac: AC3
  type: manual
  title: A new code starts the count over
  expect:
    - After two wrong codes and a new POST /v1/otp (200), the next wrong code answers 409 auth:invalid-credentials with error.data.remainingAttempts 4.
  note: no runner on — the profile configures no qa.api; needs the test member's inbox to request and read the codes.

- ac: AC4
  type: manual
  title: The send limit still bounds the recovery
  expect:
    - Once the address has received its hourly maximum of codes, POST /v1/otp answers 429 with error.code auth:rate-limited and a non-empty error.data.retryAt, and no new e-mail arrives.
    - The last code received still answers 200 on POST /v1/auth.
  note: timing — the min-interval is one minute and the window is an hour; needs repeated requests from a test address and its inbox.

- ac: AC5
  type: manual
  title: A used code is refused; a new one signs in
  expect:
    - After a successful POST /v1/auth with the code, the same code answers 409 with error.code auth:credentials-already-used.
    - A newly requested code answers 200 on POST /v1/auth.
  note: no runner on — the profile configures no qa.api; needs the test member's inbox.
```
