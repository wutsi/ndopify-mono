# Password hashing, password lockout, generic sign-in errors and OTP send limit — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ndopify-server hashes passwords (and one-time codes) with BCrypt while a legacy MD5 hash still verifies once
and is re-hashed at that sign-in, locks a password account after the same number of wrong secrets as an OTP account,
answers one generic error for an unknown e-mail, a non-member and a wrong secret (never naming the address), and
refuses to e-mail more than a policy's worth of codes to one address; Partner Central's login and the e-signature
sign page say when a code request was refused.

**Architecture:** One hasher (`PasswordEncryptor`) dispatches on the stored value: a `$2…` BCrypt hash, or the legacy
salted MD5, and only a `PASSWORD` sign-in re-hashes. The `PASSWORD` row gets the OTP lock machine already in place
(`AuthFactorService.recordFailedAttempt`, `locked_until`). `AbstractAuthenticator` answers `AUTH_INVALID_CREDENTIALS`
for a missing membership and moves the application checks after the credential, so the generic error reveals nothing
while the pages keep their "no partner account" hint. The OTP row counts its sends (three new columns) under a write
lock and a refusal is a new `429 AUTH_RATE_LIMITED` code carrying `retryAt`; the approved prototype's sentence renders
from `error.data` in each page's existing error slot.

**Tech Stack:** Kotlin, Spring Boot 4 / Spring Security 7 (`BCryptPasswordEncoder`, already on the classpath through
`spring-boot-starter-security`), JPA + Flyway (MySQL), Thymeleaf, JUnit 5 / `kotlin.test`, mockito-kotlin,
`TestRestTemplate` + GreenMail against MySQL, `MockMvc` for the two web apps.

**Spec:** GitHub issue #359 — https://github.com/wutsi/ndopify-mono/issues/359 — enriched body (*Context*,
*Acceptance criteria*, *Decisions and assumptions*, *Risks*, *Out of scope*). Prototype approved 2026-11-28.

## Global Constraints

- `UI: yes`, and the approved prototype is the baseline: `modules/ndopify-partner-central/src/main/html/login.html`
  and `modules/ndopify-esignature/src/main/html/sign.html` (with their scripts and the `v2/` mirror) show the
  rate-limited state. Both served pages already have the slot it renders in (`#email-error` on Partner Central's
  e-mail step, the intro step's `role="alert"` paragraph on the sign page) and the sign page already has the e-mail
  field: **no production template markup changes** — Tasks 7 and 8 port the copy and the state into the controllers.
  Do not design again.
- Exact French copy, on both pages, in the existing slot, icon and `--color-error-fg` already there:
  « Trop de demandes de code. Réessayez dans N minutes. » (`N` = `retryAt` minus now, in minutes, rounded **up**,
  never under 1; « 1 minute » singular) and, when the error carries no readable `retryAt`,
  « Trop de demandes de code. Réessayez plus tard. » It is **not** the lock's « Trop de tentatives. Réessayez dans N
  minutes. », which does not change.
- `Shared code: ndopify-dto` — one `ErrorCode` constant (`AUTH_RATE_LIMITED`), released as `0.0.118` before
  `ndopify-server`, `ndopify-partner-central` and `ndopify-esignature` deploy. No `ndopify-web-core` change, no
  request/response field.
- Hashing: BCrypt via `BCryptPasswordEncoder(10)`; `PasswordEncryptor.encrypt` ignores its `salt` parameter and
  returns a `$2a$…` hash; `matches` accepts a BCrypt value or, once, a legacy 32-hex MD5 value (with the row's salt).
  New rows store `salt = NULL`. No migration for the hash (`T_AUTH_FACTOR.data` is `TEXT`).
- Sign-in order: user → membership → credentials → expiry → application → application access → token.
  `POST /v1/auth` answers 409 `AUTH_INVALID_CREDENTIALS` for an unknown e-mail, a non-member (whatever the secret) and
  a wrong secret; `AUTH_ACCESS_DENIED` stays for an unknown application and for a member without access to the
  application, **after** a valid credential. No error message and no log line carries the address.
- `POST /v1/otp` keeps 404 `USER_NOT_FOUND` for an unknown e-mail and a non-member, without the address in the
  message. The account lock (409 `AUTH_ACCOUNT_LOCKED`, `data.lockedUntil`) is checked before the send limit.
- OTP send limit: per e-mail only, on the user's `OTP` row, at most `ndopify.security.otp.rate-limit.max-per-hour: 5`
  sends in the window opened by the window's first send, and one per `min-interval: 1m`; the row is read `FOR UPDATE`.
  A refusal is 429 `AUTH_RATE_LIMITED` with `data.retryAt` (ISO-8601 instant), writes nothing and sends no e-mail.
  **No per-IP limit**: no reliable client IP source behind Heroku's router (`platform/util/http/ClientIp.kt`).
- Password lockout policy: `ndopify.security.password.max-failed-attempts: 5`, `lock-duration: 1h`, defaults equal to
  OTP's; the count lives on the `PASSWORD` row and is global to the user's tenants.
- One new Flyway script, `V26_0__auth-factor-otp-rate-limit.sql`; never edit an existing one.
- Test conventions: `kotlin.test` assertions, mockito-kotlin, one endpoint test class per operation with its SQL
  fixture under `db/test/security/`, `MockMvc` + `argumentCaptor` for the web apps. `mvn verify` green in every
  touched module (`ndopify-server` needs local MySQL; the web apps need network for `npm ci` on a clean build).

## Review Focus

1. **A non-member is generic for any secret, an application-less member only after a valid one** — the membership
   check runs before the credentials (`AUTH_INVALID_CREDENTIALS`), the application access after them
   (`AUTH_ACCESS_DENIED`), and neither error names the address — Task 5.
2. **A locked password account refuses the right password and leaves the row alone** (no token, no reset, no
   `lastLoggedInAt`) — Task 4.
3. **A legacy MD5 row verifies once, then is BCrypt with no salt, and a second sign-in still works**; an in-flight
   MD5 one-time code still verifies — Tasks 2–3.
4. **A refused OTP send changes nothing and sends nothing** — the stored `data`, `expires_at`, `failed_attempts` and
   the mailbox are untouched; the lock wins over the limit; an unknown e-mail is 404 before any counter — Task 6.
5. **No address reaches an error body or a log** — `/v1/otp`'s 404, `/v1/auth`'s 409s and Partner Central's login
   log line — Tasks 5 and 7.

---

### Task 1: The `AUTH_RATE_LIMITED` error code (`ndopify-dto`)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`
- Modify: root `pom.xml` (`<ndopify-dto.version>`)

**Interfaces:**
- Produces: `ErrorCode.AUTH_RATE_LIMITED = "urn:wutsi:ndopify:error:auth:rate-limited"`, in the `AUTH_*` group in
  alphabetical order.

- [ ] **Step 1: Add the constant** between `AUTH_MISSING_SECRET` and `AUTH_TYPE_NOT_SUPPORTED`, with a KDoc line: too
  many one-time codes were requested for one address; `data.retryAt` says when the next request is allowed.

```kotlin
/** Too many one-time codes were requested for this address: `data.retryAt` says when the next request is allowed. */
val AUTH_RATE_LIMITED = "$PREFIX:auth:rate-limited"
```

- [ ] **Step 2: Pin the DTO's current snapshot in the root POM**
  `<ndopify-dto.version>0.0.118-SNAPSHOT</ndopify-dto.version>` (`modules/ndopify-dto/pom.xml` is already
  `0.0.118-SNAPSHOT`). This line is only for local builds: the released version replaces it in Step 5.

- [ ] **Step 3: Build the DTO locally**

Run: `cd modules/ndopify-dto && mvn install`
Expected: BUILD SUCCESS (ktlint clean; the DTO has no tests).

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt pom.xml
git commit -m "feat(dto): add the auth rate-limited error code" -m "Refs #359"
```

- [ ] **Step 5: Release before the rest deploys.** Merge the DTO change to `main`, wait for
  `ndopify-dto-main.yml` to release `0.0.118` (tag `ndopify-dto-0.0.118`), then set
  `<ndopify-dto.version>0.0.118</ndopify-dto.version>` and commit
  `fix(dependencies): use ndopify-dto 0.0.118`. The other modules cannot build in CI against a `-SNAPSHOT`; their
  branches may keep the snapshot until that commit lands.

---

### Task 2: BCrypt hashing with a legacy MD5 path (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PasswordEncryptor.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/PasswordEncryptorTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @Service
  class PasswordEncryptor {
      fun encrypt(clear: String, salt: String?): String            // BCrypt, salt ignored
      fun matches(clear: String, hashed: String, salt: String?): Boolean
      fun isLegacy(hashed: String): Boolean                         // !hashed.startsWith("$2")
  }
  ```
- `OtpService.create` stores `data = passwordEncryptor.encrypt(code, null)` and `salt = null` (the random UUID goes).

- [ ] **Step 1: Replace the unit tests** in `PasswordEncryptorTest` with cases that pin the new contract:
  `new hash is bcrypt` (`assertTrue(encryptor.encrypt("secret", null).startsWith("$2"))`),
  `new hash differs every time` (`assertNotEquals(encrypt(clear, null), encrypt(clear, null))`),
  `new hash verifies` (`assertTrue(matches("secret", encrypt("secret", null), null))` and with any salt),
  `new hash rejects another clear`, `legacy hash verifies once`
  (`assertTrue(matches("secret", DigestUtils.md5Hex("secret-legacy"), "legacy"))`),
  `legacy hash needs its salt` (a wrong salt does not match), `isLegacy` true for MD5 and false for a BCrypt value.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=PasswordEncryptorTest`
Expected: FAIL (MD5 hex is not a BCrypt value; `isLegacy` unresolved).

- [ ] **Step 3: Implement the hasher**

Keep the class name and `@Service`; a `BCryptPasswordEncoder(STRENGTH)` companion constant, `encrypt` ignores its
`salt` (KDoc: BCrypt embeds its own salt), `matches` uses `encoder.matches` for a value that `isLegacy` declines and
the existing `DigestUtils.md5Hex("$clear-$salt")` / `DigestUtils.md5Hex(clear)` otherwise. KDoc on the class: the MD5
branch exists only for rows written before #359, and only a `PASSWORD` sign-in re-hashes them.

- [ ] **Step 4: Store OTP codes without a salt**

In `OtpService.create`: drop the `UUID` salt, encrypt with `null`, pass `salt = null` to the upsert. In
`CreateOtpEndpointTest`, `existing user without OTP` asserts `assertNull(otp.salt)` and
`assertTrue(passwordEncryptor.matches(CODE, otp.data, otp.salt))`; `email sent with the code that was stored` already
uses `matches` — keep it.

- [ ] **Step 5: Run the hasher and the OTP endpoint tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='PasswordEncryptorTest,CreateOtpEndpointTest,AuthenticateOtpEndpointTest'`
Expected: PASS (`CreateOtpEndpointTest` autowires the real hasher, so only its two assertions were coupled to MD5;
`AuthenticateOtpEndpointTest` mocks it and is untouched).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PasswordEncryptor.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/PasswordEncryptorTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt
git commit -m "feat(server): hash passwords and one-time codes with bcrypt"
```

---

### Task 3: Re-hash a legacy password at sign-in (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/PasswordAuthenticator.kt`
- Test: Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateLegacyPasswordEndpointTest.kt`
- Test fixture: Create `modules/ndopify-server/src/test/resources/db/test/security/AuthenticateLegacyPasswordEndpoint.sql`

**Interfaces:**
- Consumes: `PasswordEncryptor.encrypt/matches/isLegacy` from Task 2 and `AuthFactorService.findByUserAndAuthTypeForUpdateOrNull`
  from `origin/main`; the `T_AUTH_FACTOR` row for `PASSWORD`.
- Produces:
  ```kotlin
  // AuthFactorService — saves in the caller's transaction; BCrypt stores its own salt, so the column is cleared
  fun rehash(authFactor: AuthFactorEntity, data: String): AuthFactorEntity
  ```
  `PasswordAuthenticator.checkCredentials` returns the saved BCrypt row (or the untouched one), so that
  `AbstractAuthenticator.onAuthenticated`'s `saveLastLoggedIn` cannot restore the old hash.

- [ ] **Step 1: Write the failing endpoint test** with a fixture holding a real MD5 row. Compute the value first:
  `printf 'secret-legacy-salt' | md5` and use its hex in the fixture. The fixture needs the tenant 1 (as
  `AuthenticatePasswordEndpoint.sql` does), the user, its membership, a `T_USER_APPLICATION` for application 1
  (`public-portal`), and the row: `(1, 1, 'PASSWORD', '<md5 hex>', 'legacy-salt', NOW(), NOW(), NULL, NULL)`.

```kotlin
@Sql(value = ["/db/test/clean.sql", "/db/test/security/AuthenticateLegacyPasswordEndpoint.sql"])
class AuthenticateLegacyPasswordEndpointTest : TenantAwareEndpointIntegrationTest() {
    @Autowired private lateinit var authFactorService: AuthFactorService

    @Test
    fun `a legacy md5 password verifies once and is re-hashed`() {
        val before = authFactorService.findById(1L)!!
        assertFalse(before.data.startsWith("\$2"))           // the fixture really is MD5

        val response = login("secret")
        assertEquals(HttpStatus.OK, response.statusCode)

        val after = authFactorService.findById(1L)!!
        assertTrue(after.data.startsWith("\$2"))
        assertNull(after.salt)
        assertNotNull(after.lastLoggedInAt)
    }

    @Test
    fun `the re-hashed password still signs in`() {
        assertEquals(HttpStatus.OK, login("secret").statusCode)
        assertEquals(HttpStatus.OK, login("secret").statusCode)
    }
}
```
(`login` posts `AuthenticateRequest(email, "secret", ApplicationCode.PUBLIC_PORTAL, AuthType.PASSWORD)` and returns
`ResponseEntity<AuthenticateResponse>`.)

- [ ] **Step 2: Run it to see it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AuthenticateLegacyPasswordEndpointTest`
Expected: FAIL — `after.data` still the MD5 value (`startsWith("$2")` false).

- [ ] **Step 3: Implement the re-hash** in `PasswordAuthenticator`: override `checkCredentials` — read the row with
  `authFactorService.findByUserAndAuthTypeForUpdateOrNull(user, AuthType.PASSWORD)` (`?: invalidCredentials(null)`),
  `passwordEncryptor.matches(...)` → `invalidCredentials(authFactor)` on a mismatch, and on a match, when
  `passwordEncryptor.isLegacy(authFactor.data)`, return
  `authFactorService.rehash(authFactor, passwordEncryptor.encrypt(secret, null))`; else return the row. Add
  `rehash` to `AuthFactorService` (one `dao.save` of a copy with the new `data`, `salt = null`,
  `modifiedAt = Date(clock.millis())`). KDoc: the row is read under a write lock, and the returned row carries the new
  hash so that `AbstractAuthenticator.onAuthenticated`'s `saveLastLoggedIn` writes it with the login time.

- [ ] **Step 4: Run the test again**

Run: `cd modules/ndopify-server && mvn test -Dtest=AuthenticateLegacyPasswordEndpointTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/PasswordAuthenticator.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateLegacyPasswordEndpointTest.kt \
        modules/ndopify-server/src/test/resources/db/test/security/AuthenticateLegacyPasswordEndpoint.sql
git commit -m "feat(server): re-hash a legacy password at sign-in"
```

---

### Task 4: Password lockout (`ndopify-server`)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PasswordProperties.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/PasswordAuthenticator.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.security.password`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordEndpointTest.kt`
- Test: Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordLockConfigEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @ConfigurationProperties("ndopify.security.password")
  data class PasswordProperties(
      val maxFailedAttempts: Int = 5,
      val lockDuration: Duration = Duration.ofHours(1),
  )

  // AuthFactorService
  fun resetFailedAttempts(authFactor: AuthFactorEntity): AuthFactorEntity  // no write when already 0/null
  ```
- `PasswordAuthenticator` gains `@EnableConfigurationProperties(PasswordProperties::class)` and the properties
  constructor parameter; `checkCredentials` refuses a locked row (409 `AUTH_ACCOUNT_LOCKED`, `data.lockedUntil`),
  counts a wrong secret through the existing `invalidCredentials` override shape of `OtpAuthenticator`, and resets
  the count on success (`resetFailedAttempts`, returned so `saveLastLoggedIn` keeps it).

- [ ] **Step 1: Write the failing service test** in `AuthFactorServiceTest`: `reset clears the count and the lock`
  (a row with `failedAttempts = 3`, `lockedUntil` set → saved with 0/null), `reset skips an untouched row` (verify no
  `dao.save` for a row with 0/null), `reset keeps last logged in and the hash`.

- [ ] **Step 2: Write the failing endpoint tests**

In `AuthenticatePasswordEndpointTest` (its fixture gains a user 5, `locked-password@gmail.com`, and a user 6,
`expired-lock-password@gmail.com`, each with its membership of tenant 1, a `T_USER_APPLICATION` for application 1
(`public-portal`), and a `PASSWORD` row — user 5's with `failed_attempts = 5` and
`locked_until = '2099-01-01 00:00:00'`, user 6's the same with `locked_until = '2020-01-01 00:00:00'`):
- replace `five wrong passwords never lock the account` with `five wrong passwords lock the account`: four
  `AUTH_INVALID_CREDENTIALS` with `remainingAttempts` 4, 3, 2, 1, then `AUTH_ACCOUNT_LOCKED` with `lockedUntil`, and
  `authFactorService.findById(1L)!!.failedAttempts == 5` (the `PASSWORD` row, not an OTP one);
- `the right password is refused while locked`: user 5, `AUTH_ACCOUNT_LOCKED`, `lastLoggedInAt` null, no token;
- `an expired lock starts the count over`: user 6, a wrong secret → `remainingAttempts = 4`;
- `the right password after an expired lock clears the row`: user 6 → 200 and `failedAttempts == 0`,
  `lockedUntil == null`.

In `AuthenticatePasswordLockConfigEndpointTest` (`@TestPropertySource(properties =
["ndopify.security.password.max-failed-attempts=2"])`, the same SQL fixture as `AuthenticatePasswordEndpointTest`,
mocking `PasswordEncryptor.matches` false): `the second wrong password locks the account` — first
`AUTH_INVALID_CREDENTIALS` with `remainingAttempts = 1`, second `AUTH_ACCOUNT_LOCKED` with `lockedUntil`. The OTP
policy is untouched: `AuthenticateOtpLockConfigEndpointTest` still locks at 2 with its own
`ndopify.security.otp.max-failed-attempts=2` and passes unchanged.

- [ ] **Step 3: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AuthFactorServiceTest,AuthenticatePasswordEndpointTest,AuthenticatePasswordLockConfigEndpointTest'`
Expected: FAIL (no lock after 5, no `resetFailedAttempts`, no `PasswordProperties`).

- [ ] **Step 4: Implement the properties, the reset and the authenticator**

`PasswordProperties` with the KDoc that this is policy, not an invariant. `AuthFactorService.resetFailedAttempts`
copying `failedAttempts = 0, lockedUntil = null, modifiedAt = Date(clock.millis())`. `PasswordAuthenticator` as
described in *Interfaces*, with `lockedError` built from `lockedUntil` exactly as `OtpAuthenticator` does; the wrong
secret answers `AUTH_INVALID_CREDENTIALS` with `data.remainingAttempts`. Add to `application.yml`:

```yaml
        password:
            max-failed-attempts: 5         # Wrong passwords after which the account is locked
            lock-duration: 1h              # How long the account stays locked
```

- [ ] **Step 5: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='AuthFactorServiceTest,AuthenticatePasswordEndpointTest,AuthenticatePasswordLockConfigEndpointTest,AuthenticateOtpEndpointTest'`
Expected: PASS (the OTP suite is untouched by the new policy).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PasswordProperties.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/PasswordAuthenticator.kt \
        modules/ndopify-server/src/main/resources/application.yml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordEndpointTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordLockConfigEndpointTest.kt \
        modules/ndopify-server/src/test/resources/db/test/security/AuthenticatePasswordEndpoint.sql
git commit -m "feat(server): lock a password account after too many wrong secrets"
```

---

### Task 5: One generic sign-in error (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/AbstractAuthenticator.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/UserService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateOtpEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt`

**Interfaces:**
- Produces: `AbstractAuthenticator.authenticate` in the order user → membership → credentials → expiry →
  application → application access → `onAuthenticated` → token; `findMembership` throws
  `ConflictException(Error(ErrorCode.AUTH_INVALID_CREDENTIALS))` with no message.

- [ ] **Step 1: Update the endpoint tests** to the new contract:
  - `AuthenticatePasswordEndpointTest.user of another tenant` → 409 `AUTH_INVALID_CREDENTIALS`, and
    `assertNull(response.body?.error?.message)` plus `assertFalse(response.body.toString().contains("other-tenant"))`;
    `lastLoggedInAt` stays null.
  - `AuthenticateOtpEndpointTest.user of another tenant` → 409 `AUTH_INVALID_CREDENTIALS`; the code is still not
    consumed (row 7: `lastLoggedInAt` null, `expiresAt` in the future).
  - `AuthenticateOtpEndpointTest.no access to the application` and `member without access cannot sign in to
    e-signature` stay `AUTH_ACCESS_DENIED` (they present the right code) — keep them as the proof that the hint
    survives, and add `a wrong code on an application-less member is generic`: user 4 with `"654321"` → 409
    `AUTH_INVALID_CREDENTIALS`, and its `failed_attempts` moved to 1.
  - `CreateOtpEndpointTest.user who is not a member of the tenant is not found` → 404 `USER_NOT_FOUND` with
    `assertNull(response.body?.error?.message)`.
  - `AuthenticatePasswordEndpointTest.no access to app` stays `AUTH_ACCESS_DENIED` (the mocked encryptor matches).

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AuthenticatePasswordEndpointTest,AuthenticateOtpEndpointTest,CreateOtpEndpointTest'`
Expected: FAIL on the non-member cases (`AUTH_ACCESS_DENIED`, a message naming the address).

- [ ] **Step 3: Implement the order and the messages**

`AbstractAuthenticator.authenticate`: keep `validateRequest` and `membershipService.currentTenantId()` first; then
`findUser`, `findMembership`, `checkCredentials`, `hasExpired`, `findApplication`, `checkApplicationAccess`,
`onAuthenticated`, token. `findMembership` throws the generic code with no message (KDoc: a non-member must be
indistinguishable from a wrong secret, and the secret hasn't been checked yet). Add a KDoc to `authenticate` on why
the application checks sit after the credential: only the mailbox holder learns that the address is a member without
access, which is what the pages' "join" hint needs. Drop the message from `OtpService`'s `USER_NOT_FOUND` (non-member)
and from `UserService.findByEmail` (unknown address).

- [ ] **Step 4: Run the security suite**

Run: `cd modules/ndopify-server && mvn test -Dtest='com.wutsi.ndopify.security.server.**.*Test'`
Expected: PASS (adjust `AuthenticateOtpEndpointTest`'s fixtures/assertions only as listed; `application that does not
accept OTP`, `unknown application` and `no tenant` are unchanged).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/authenticator/AbstractAuthenticator.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/UserService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticatePasswordEndpointTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/AuthenticateOtpEndpointTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpEndpointTest.kt
git commit -m "feat(server): answer one generic error for an unknown, absent or wrong sign-in"
```

---

### Task 6: OTP send limit (`ndopify-server`)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/exception/TooManyRequestsException.kt`
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V26_0__auth-factor-otp-rate-limit.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/AuthFactorEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpProperties.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.security.otp.rate-limit`)
- Modify: `modules/ndopify-server/src/test/resources/application-qa.yml` (`min-interval: 0s`)
- Test: Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpRateLimitEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @ConfigurationProperties("ndopify.security.otp")
  data class OtpProperties(
      val maxFailedAttempts: Int = 5,
      val lockDuration: Duration = Duration.ofHours(1),
      val rateLimit: RateLimit = RateLimit(),
  ) {
      data class RateLimit(val minInterval: Duration = Duration.ofMinutes(1), val maxPerHour: Int = 5)
  }

  @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
  class TooManyRequestsException(error: Error, ex: Throwable? = null) : WutsiException(error, ex)

  // AuthFactorService — replaces findByUserAndAuthTypeOrNullOrCreate (its only caller is OtpService.create)
  fun saveOtp(
      user: UserEntity,
      authFactor: AuthFactorEntity?,   // the row read FOR UPDATE, null when the user has none
      data: String,
      expiresAt: Date,
      now: Date,
      rateLimit: OtpProperties.RateLimit,
  ): AuthFactorEntity
  ```
- `AuthFactorEntity` gains `lastSentAt: Date?`, `sentCount: Int = 0`, `sentWindowStartedAt: Date?`.

- [ ] **Step 1: Write the failing unit tests** in `AuthFactorServiceTest`, with a mocked `Clock` (or a `now`
  parameter): `the first send opens the window` (count 1, `sentWindowStartedAt == now`, `lastSentAt == now`),
  `a send before the minimum interval is refused` (`assertFailsWith<TooManyRequestsException>`, code
  `AUTH_RATE_LIMITED`, `data.retryAt` = `lastSentAt + minInterval`), `max sends in the window are refused`
  (count 5 at 30 minutes, `retryAt` = `sentWindowStartedAt + 1h`), `a window that expired restarts the count`
  (window started 61 minutes ago → count 1, new `sentWindowStartedAt`), `a refusal writes nothing` (verify never
  `save`). Delete nothing else: `findByUserAndAuthTypeOrNullOrCreate` has no test of its own, but remove the method
  in Step 5 so no dead code stays.

- [ ] **Step 2: Write the failing endpoint test** `CreateOtpRateLimitEndpointTest`
  (`@TestPropertySource(properties = ["ndopify.security.otp.rate-limit.min-interval=0s",
  "ndopify.security.otp.rate-limit.max-per-hour=1"])`, the `CreateOtpEndpoint.sql` fixture, `OtpGenerator` mocked;
  look the row up with `authFactorRepository.findByUserAndAuthType(user, AuthType.OTP)` — `authFactorIdOf` is private
  to `CreateOtpEndpointTest`):

```kotlin
@Test
fun `a second code in the window is refused without sending one`() {
    assertEquals(HttpStatus.OK, post("ray.sponsible@gmail.com").statusCode)
    assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1))
    val before = authFactorRepository.findById(authFactorIdOf("ray.sponsible@gmail.com")).get()

    val response = post("ray.sponsible@gmail.com")

    assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.statusCode)
    assertEquals(ErrorCode.AUTH_RATE_LIMITED, response.body?.error?.code)
    assertNotNull(response.body?.error?.data?.get("retryAt"))
    val after = authFactorRepository.findById(before.id!!).get()
    assertEquals(before.data, after.data)
    assertEquals(before.expiresAt, after.expiresAt)
    assertEquals(before.failedAttempts, after.failedAttempts)
    assertEquals(1, smtp.receivedMessages.size)          // only the first code was e-mailed
}
```
and `an unknown email is not limited but is not found` (404 `USER_NOT_FOUND`, no factor row written),
`a locked account answers the lock before the limit` (a locked row → 409 `AUTH_ACCOUNT_LOCKED`),
`the right code still signs in after a refused send` (request a code, refuse a second, then authenticate with the
first code → 200).

- [ ] **Step 3: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AuthFactorServiceTest,CreateOtpRateLimitEndpointTest'`
Expected: FAIL (`TooManyRequestsException` and `saveOtp` unresolved; the second send is 200).

- [ ] **Step 4: Add the schema**

```sql
ALTER TABLE T_AUTH_FACTOR
    ADD COLUMN last_sent_at DATETIME DEFAULT NULL,
    ADD COLUMN sent_count INT NOT NULL DEFAULT 0,
    ADD COLUMN sent_window_started_at DATETIME DEFAULT NULL;
```
and the three fields on `AuthFactorEntity` (KDoc: the OTP send counters, read and written under the row lock).

- [ ] **Step 5: Implement the limit**

`TooManyRequestsException` (429). `OtpProperties.RateLimit` and the yml:

```yaml
        otp:
            max-failed-attempts: 5         # Wrong codes after which the account is locked
            lock-duration: 1h              # How long the account stays locked
            rate-limit:
                min-interval: 1m           # A second code can't be sent before this delay
                max-per-hour: 5            # Codes one address can receive in the window the first one opened
```
`saveOtp`: the window is `authFactor.sentWindowStartedAt` when younger than one hour, else a new window at `now`; the
refusal `retryAt` is `lastSentAt + minInterval` (interval) or `windowStartedAt + 1h` (count), thrown **before** any
write; otherwise save one copy with `data`, `salt = null`, `modifiedAt = now`, `expiresAt`, `lastSentAt = now`,
`sentCount`, `sentWindowStartedAt` (and insert a new row with `user`, `AuthType.OTP`, `createdAt = now` when
`authFactor` is null). KDoc: nothing is written when refused, and the caller reads the row `FOR UPDATE`. Remove
`findByUserAndAuthTypeOrNullOrCreate` — `OtpService.create` was its only caller.

`OtpService.create`: read the row with `authFactorService.findByUserAndAuthTypeForUpdateOrNull(user, AuthType.OTP)`,
keep the lock check first, then compute the code and call `saveOtp(...)`. `application-qa.yml` gets
`ndopify.security.otp.rate-limit.min-interval: 0s` under `ndopify.security` (the suite must not be throttled between
tests).

- [ ] **Step 6: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='AuthFactorServiceTest,CreateOtpRateLimitEndpointTest,CreateOtpEndpointTest,AuthenticateOtpEndpointTest,AuthenticateOtpLockConfigEndpointTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/exception/TooManyRequestsException.kt \
        modules/ndopify-server/src/main/resources/db/migration/common/V26_0__auth-factor-otp-rate-limit.sql \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain/AuthFactorEntity.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpProperties.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/OtpService.kt \
        modules/ndopify-server/src/main/resources/application.yml \
        modules/ndopify-server/src/test/resources/application-qa.yml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/CreateOtpRateLimitEndpointTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthFactorServiceTest.kt
git commit -m "feat(server): rate-limit the one-time codes sent to one address"
```

---

### Task 7: Partner Central says when a code request is refused (`ndopify-partner-central`)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/login/OtpLockMessage.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/login/LoginController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/OtpLockMessageTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginControllerTest.kt`

**Interfaces:**
- Produces: `OtpLockMessage.throttled(data: Map<String, Any>?, now: Long): String` — the prototype's copy from
  `data.retryAt`, minutes rounded up, never under 1, and the no-data fallback; `LoginController.submit` maps
  `ErrorCode.AUTH_RATE_LIMITED` to it.

- [ ] **Step 1: Write the failing tests.** In `OtpLockMessageTest`: `throttled` with `retryAt` 42 minutes ahead →
  `"Trop de demandes de code. Réessayez dans 42 minutes."`; 30 seconds ahead → `"… dans 1 minute."`; no data →
  `"Trop de demandes de code. Réessayez plus tard."`; non-JSON `retryAt` → the fallback. In `LoginControllerTest`:
  `submitRateLimited` and `resendRateLimited` (mock `NdOtpClient.create` to throw
  `HttpClientErrorException(HttpStatus.TOO_MANY_REQUESTS)` whose body converts to `ErrorResponse(Error(code =
  AUTH_RATE_LIMITED, data = mapOf("retryAt" to now+42min)))`), asserting the view is `login`, `step = email`, the
  sentence, the address kept in `model["email"]`, and `PendingLogin` removed from the session.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OtpLockMessageTest,LoginControllerTest'`
Expected: FAIL (`throttled` unresolved; a 429 falls to "Cette adresse email n'est pas valide!").

- [ ] **Step 3: Implement the copy and the mapping**, and stop logging the response body. `OtpLockMessage.throttled`
  mirrors `locked` (parse `retryAt`, `ceil`, `max(1, …)`, singular/plural) with the prototype's sentences. In
  `LoginController.submit`:

```kotlin
model.addAttribute(
    "error",
    when (error?.code) {
        ErrorCode.AUTH_ACCOUNT_LOCKED -> OtpLockMessage.locked(error.data, clock.millis())
        ErrorCode.AUTH_RATE_LIMITED -> OtpLockMessage.throttled(error.data, clock.millis())
        else -> "Cette adresse email n'est pas valide!"
    },
)
```
The two `LOGGER.error("Server error: ${ex.statusCode} ${ex.responseBodyAsString}", ex)` lines (`submit` and `verify`)
become `LOGGER.error("Server error: ${ex.statusCode} ${errorOf(ex)?.code}")` with a KDoc/comment: ndopify-server's
message can name the address, so only the status and the code are logged.

- [ ] **Step 4: Run the module's tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OtpLockMessageTest,LoginControllerTest,LoginTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/login/OtpLockMessage.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/login/LoginController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/OtpLockMessageTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginControllerTest.kt
git commit -m "feat(npc): say when too many codes were requested"
```

---

### Task 8: The sign page says when a code request is refused (`ndopify-esignature`)

**Files:**
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/OtpLockMessage.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignController.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignControllerTest.kt`
- Test: Create `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/OtpLockMessageTest.kt`

**Interfaces:**
- Consumes: `ErrorCode.AUTH_RATE_LIMITED` and the prototype's copy (Task 7's wording, the page's own copy).
- Produces: `OtpLockMessage.throttled(data, now)` and `SignController.otp`'s `AUTH_RATE_LIMITED` branch, shown on the
  intro step with the address kept.

- [ ] **Step 1: Write the failing tests.** `OtpLockMessageTest`: the same three cases as Task 7 (42 minutes,
  30 seconds, no data). `SignControllerTest`: `a refused code request says when to retry` — `otpClient.create` throws
  a 429 whose body is `ErrorResponse(Error(AUTH_RATE_LIMITED, data = mapOf("retryAt" to …+42min)))`; assert
  `SignView.STEP_INTRO`, `"ray@gmail.com"` still in `model["email"]`, the sentence in `model["error"]`, and
  `PendingSignature` removed; `a refused request without retryAt uses the fallback`.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='OtpLockMessageTest,SignControllerTest'`
Expected: FAIL (`throttled` unresolved; the 429 shows "Le code n'a pas pu être envoyé…").

- [ ] **Step 3: Implement** `OtpLockMessage.throttled` (as the partner-central copy, its own file) and add
  `ErrorCode.AUTH_RATE_LIMITED -> OtpLockMessage.throttled(error.data, clock.millis())` to the `when` in
  `SignController.otp`, above the `else -> OTP_FAILED` branch, with a comment naming the 429 and `retryAt`.

- [ ] **Step 4: Run the module's tests**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='OtpLockMessageTest,SignControllerTest,SignTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/OtpLockMessage.kt \
        modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignController.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/OtpLockMessageTest.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignControllerTest.kt
git commit -m "feat(esignature): say when too many codes were requested"
```

---

### Task 9: Documentation and the full verification

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (*Domains* → `security`, the config keys)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (*Pages* → Sign-in)
- Modify: `modules/ndopify-esignature/CLAUDE.md` (*Pages* → the sign page)

**Interfaces:**
- Consumes: everything above; nothing produced.

- [ ] **Step 1: Update the server's instructions**: in the `security` bullet, replace the MD5/OTP-only facts with:
  BCrypt hashing and the legacy MD5 path re-hashed at a `PASSWORD` sign-in (the `salt` column is legacy-only); the
  password lockout (`ndopify.security.password.max-failed-attempts` / `lock-duration`, same rule as OTP, on the
  `PASSWORD` row, `remainingAttempts` / `lockedUntil`); the sign-in order and the generic `AUTH_INVALID_CREDENTIALS`
  for an unknown e-mail, a non-member and a wrong secret, `AUTH_ACCESS_DENIED` only for a member without the
  application's access after a valid credential; no address in any error or log; the OTP send limit
  (`ndopify.security.otp.rate-limit.min-interval` / `max-per-hour`, 429 `AUTH_RATE_LIMITED` with `retryAt`, no per-IP
  source). Keep it to what a reader needs that the code doesn't say.

- [ ] **Step 2: Update both web apps' instructions**: Partner Central's sign-in paragraph gains the refused-send
  sentence (`429 AUTH_RATE_LIMITED`, `error.data.retryAt`, distinct from the lock) and that the login log carries the
  status and the code only; the e-signature sign paragraph the same for `/otp` on the intro step.

- [ ] **Step 3: Verify every touched module**

```bash
cd modules/ndopify-dto && mvn install
cd ../../modules/ndopify-server && mvn verify     # needs local MySQL
cd ../ndopify-partner-central && mvn verify
cd ../ndopify-esignature && mvn verify
```
Expected: BUILD SUCCESS in each (ktlint, tests, JaCoCo; the web apps build their asset bundle). If a threshold fails
on new code, add the missing test — do not lower the threshold.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md modules/ndopify-esignature/CLAUDE.md
git commit -m "docs: record bcrypt, the password lockout and the OTP send limit"
```

---

## Self-Review

- **Spec coverage:** hashing + legacy re-hash (Tasks 2–3), password lockout (4), generic error and no address in any
  message (5, 7), OTP send limit and the no-per-IP finding (6), both pages' copy (7–8), docs (9), DTO release (1).
  Every acceptance criterion of #359 maps to a task; the "new or changed password" one is carried by Task 2's hasher
  contract because no password setter exists in this repository (see the story's *Decisions*).
- **Interfaces:** `PasswordEncryptor.isLegacy` (2) is used by 3; `AuthFactorService.resetFailedAttempts` (4) by the
  same task's authenticator; `OtpProperties.RateLimit` and `saveOtp` (6) are named identically in `OtpService`;
  `AUTH_RATE_LIMITED` (1) is the code Tasks 6–8 compare against.
- **Review Focus tests:** 1 → Task 5 (`user of another tenant`, `a wrong code on an application-less member`); 2 →
  Task 4 (`the right password is refused while locked`); 3 → Task 3 and Task 2 (legacy hasher); 4 → Task 6
  (`a second code in the window is refused…`, `a locked account answers the lock before the limit`); 5 → Tasks 5 and 7.
- **Proportion:** the tasks carry signatures and assertions, not bodies; the only code blocks are the new error code,
  the test cases, the migration and the yml.
