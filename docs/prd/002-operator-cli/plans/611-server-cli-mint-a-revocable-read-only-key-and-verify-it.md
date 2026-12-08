# Mint a revocable read-only key and verify it — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let an operator mint a revocable read-only API key for one tenant after a one-time admin sign-in, list and revoke their keys, exchange a key for a short-lived non-renewable admin session that the server refuses to use for writes, and run `whoami` to see the key's user, tenant, scope and expiry — with every key call logged without content.

**Architecture:** `ndopify-server` gains an `api-key` area under `security/server`: a tenant-scoped `T_API_KEY` table (user, label, SHA-256 secret hash, scope, expiry, revocation) and a tenant-scoped `T_API_KEY_ACCESS` access log. The key string is `ndk_<tenantId>.<secret>`, so `POST /v1/api-keys/exchange` is an ordinary public tenant route (`PublicEndpoints.TENANT`): the header names the key's tenant, the lookup is Hibernate-tenant-filtered, and the key's user is re-checked (membership, `admin-console` application, `admin` role) before the exchange issues a non-renewable `admin-console` JWT carrying the `read-only` scope and the key id. A servlet filter refuses every non-GET/HEAD request for that scope. `ndopify-cli` gains a small HTTP client, a tenant resolver (numeric id or domain through the public tenant list), a hidden-password/stdin reader, and the `whoami` and `key mint|list|revoke` commands that print the API's JSON or a human form. The shared contracts live in `ndopify-dto` and are released before the server and CLI build against them.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven, Spring Boot 4 (server), Spring Data JPA/Hibernate multi-tenancy, `java-jwt` (HS256), Flyway, Jackson; the CLI is plain Kotlin/JVM with the JDK `HttpClient` and Jackson, no Spring context, no database.

**Spec:** [Story #611](https://github.com/wutsi/ndopify-mono/issues/611) · [PRD-002](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md) · [the CLI slice plan](610-cli-install-the-operator-cli-and-check-its-configuration.md)

## Global Constraints

- **Key string:** `ndk_<tenantId>.<secret>`. `<secret>` is 32 random bytes in unpadded base64url (43 characters, `[A-Za-z0-9_-]`); the tenant id is not secret. The server parses it, requires the parsed tenant id to equal `X-Tenant-ID`, hashes only the secret, and looks the key up by SHA-256 hex inside that tenant. Never store, log, print or put in an error the plaintext secret — the one exception is the `apiKey` of the create response, shown once (SEC-4, TRUST-5, PRIV-13).
- **Storage:** `T_API_KEY` is tenant-scoped (`@TenantId`): `id`, `tenant_id`, `user_id`, `label` (required, ≤ 100 characters), `secret_hash`, `scope`, `expires_at`, `revoked_at`, `created_at`, `UNIQUE(tenant_id, secret_hash)`. `T_API_KEY_ACCESS` is tenant-scoped: `id`, `tenant_id`, `api_key_id` (nullable), `user_id` (nullable — an unknown key has none), `action`, `outcome`, `reason`, `created_at`, indexed on `(tenant_id, created_at)`. Never a hand-written tenant predicate: the exchange's `X-Tenant-ID` is the credential's tenant, checked against the key string, and every lookup stays under `TenantContext` (TEN-1, TEN-2, TEN-4, DATA-3, DATA-4).
- **Expiry and scope:** `ndopify.api-key.ttl` defaults to 90 days; there is no per-key duration. `read-only` is the only scope v1 accepts; a missing or other scope is 400 `API_KEY_SCOPE_INVALID`, in every environment — production can never mint a writable key.
- **Exchange:** `POST /v1/api-keys/exchange` is a public tenant route; its body is the key string (never in a URL). It re-checks the key's state, the user's membership, the `admin-console` application and the `admin` role on every call (AUTH-5), and issues a token with `application = admin-console`, the user's current roles, `scope = read-only`, `apiKeyId`, and `nonRenewable = true`; the lifetime is the admin-console TTL (1h, `AccessTokenProperties`). The token is non-renewable (`nonRenewable`), and the read-only guard refuses the refresh POST with 403 `API_KEY_READ_ONLY`, so no refresh path can extend it or drop the scope (TRUST-3, API-1).
- **Read-only guard:** a servlet filter after JWT authentication refuses every non-`GET`/`HEAD` request whose verified principal carries the `read-only` scope, with 403 `API_KEY_READ_ONLY`, before the endpoint runs. A normal `admin-console` token (no scope) is unaffected. The excluded-read policy (KYC, identifications, payment methods, mandate documents) is #612's (AUTH-2).
- **Access log:** every exchange and `whoami` records the outcome and reason, every mint/list/revoke the action, with user and tenant when known, key id when known, and the time — never the key, the password or any record content. A daily job deletes rows older than `ndopify.api-key.access-log.retention` (365d) per active tenant (PRIV-3, PRIV-8, OPS-7, OPS-10).
- **Ownership:** `key list` and `key revoke` act on the signed-in admin's own keys; another admin's or another tenant's key is 404 `API_KEY_NOT_FOUND` (AUTH-3, AUTH-4). Revocation is idempotent (API-6).
- **CLI contract:** bare `ndopify`/`--pretty` is unchanged (configuration check). `whoami` and `key mint|list|revoke` print one compact JSON object on stdout, or the human form with `--pretty`; errors are exactly one `ndopify: …` line on stderr, no stack trace, exit 1; no pager, no colour, and the data commands never read stdin. The key commands sign in with the admin e-mail and password: a hidden terminal prompt, or one line piped on stdin; no `--password` flag; never echoed, stored or logged. `--tenant` accepts a numeric id or a domain name resolved through the public `GET /v1/tenants` (KISS-1, SEC-5, API-1).
- **Shared contract:** the key DTOs, the new error codes and the two JWT claims live in `ndopify-dto`. The dto commit touches only `modules/ndopify-dto`; release it before the server and CLI build against it (developer §4: cherry-pick to `main`, wait for `ndopify-dto-main.yml`, tag `ndopify-dto-<version>`), then bump `ndopify-dto.version` and merge `main` into the branch. Never depend on an unpublished snapshot in a pushed commit (API-2, API-5).
- **HTTP:** the CLI's every call has an explicit connect timeout (10 s) and request timeout (30 s); an unreachable server is one plain line and exit 1 (OPS-1).
- **Tests:** `kotlin.test` assertions, synthetic fixtures only, no network in the unit tests (TDD-2, TDD-3, PRIV-19).
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `DRY-1`, `KISS-1`, `KISS-5`, `TDD-1`, `TDD-2`, `TDD-3`, `YAGNI-1`, `DOC-3`, `DOC-7`, `BIND-1`, `API-1`, `API-2`, `API-3`, `API-4`, `API-5`, `API-6`, `AUTH-1`, `AUTH-2`, `AUTH-3`, `AUTH-4`, `AUTH-5`, `TRUST-3`, `TRUST-4`, `TRUST-5`, `TEN-1`, `TEN-2`, `TEN-4`, `SEC-4`, `SEC-5`, `OPS-1`, `OPS-7`, `OPS-10`, `OPS-19`, `PRIV-2`, `PRIV-3`, `PRIV-8`, `PRIV-13`.
- **Verification:** `mvn -q -s settings.xml --non-recursive install` at the root; `cd modules/ndopify-dto && mvn -s ../../settings.xml package`; `cd modules/ndopify-server && mvn -s ../../settings.xml verify` (local MySQL 8, `root` with no password); `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`; `python3 .github/tools/check_agents.py`. `modules/ndopify-server/CLAUDE.md` stays at or below 16,000 B (15,985 B today): do not add to it without an equal-size prune — the key's behaviour is documented in KDoc, tests and this plan. `modules/ndopify-cli/CLAUDE.md` stays below 16,000 B.

## Review Focus

- **The secret leaking.** The create response is the only place the plaintext may appear; a later refactor could log the request body, return the row, or print the key in an error. Task 4 pins that the stored hash is not the secret and that list/revoke never carry it; Task 8 pins that `whoami` never prints the key; Task 7 pins that no error message contains a value. Read every `println`, log call and error body with the key and the admin password in mind.
- **A renewable or writable key session.** An exchanged token that can refresh (and lose its `read-only` claim) or call a write is the whole security of the slice. Task 5 pins `nonRenewable`; Task 6 pins the guard on POST/PUT/PATCH/DELETE, the refresh POST included, and leaves GET alone; a filter that runs before authentication, or after the endpoint, proves nothing.
- **A key usable outside its tenant.** The tenant in the key string, the `X-Tenant-ID` header and `TenantContext` must agree; a key of tenant 2 with header 1 is 403 `API_KEY_TENANT_MISMATCH`, and a tenant-scoped lookup is the only lookup. Task 4 and 5 cover the mismatch and a cross-tenant revoke.
- **The admin password reaching argv, history or a log.** The CLI must never accept `--password`; the prompt writes to the console and reads no echo; a piped line is read once; the sign-in body is the only place it travels. Task 9 pins the absence of `--password` and that the sentinel never reaches stdout or stderr.
- **The DTO release order.** The server, the CLI and CI resolve `ndopify-dto` from GitHub Packages; a branch built against an unreleased contract is red, and a `fix dependencies` commit that jumps the release is wrong. Task 10 verifies the released version and the root property; never commit a `-SNAPSHOT` override.
- **A missed or content-bearing access-log row.** A denied exchange must still leave a row (its own transaction), a successful mint must not log a key that a rollback discarded, and no row may carry the secret, the password or a record. Task 3 and the endpoint tests pin the outcomes and the absence of content.
- **An access log that grows forever.** The purge must run per active tenant with `TenantContext` set and delete only rows older than the retention; a global delete would either miss rows or cross tenants. Task 3 pins the tenant loop and the cutoff.
- **The 90-day clock and the state.** `ACTIVE`/`EXPIRED`/`REVOKED` are computed from the `Clock`, not stored; an equality at the expiry instant is `EXPIRED`, and the exchange uses the same comparison. The endpoint tests use fixture dates at `2099`/`2020` (the real `Clock`); a mapper unit test may mock the `Clock` to pin the boundary.
- **The CLI's tenant resolution.** Digits are an id, never a domain; a domain is matched case-insensitively and an unknown or ambiguous value stops with one line. Task 7 pins both paths and the zero-call numeric path.

---

## File Structure

**Create — ndopify-dto**
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/ApiKey.kt` — the key resource.
- `.../security/dto/ApiKeyState.kt` — `UNKNOWN`, `ACTIVE`, `EXPIRED`, `REVOKED`.
- `.../security/dto/ApiKeyScope.kt` — the `read-only` code.
- `.../security/dto/CreateApiKeyRequest.kt`, `CreateApiKeyResponse.kt`, `SearchApiKeyResponse.kt`,
  `ExchangeApiKeyRequest.kt`, `WhoAmIResponse.kt` — the request/response contracts.

**Modify — ndopify-dto**
- `.../security/dto/JwtPrincipal.kt` — the `scope` and `apiKeyId` claims and getters.
- `.../error/dto/ErrorCode.kt` — the `API_KEY_*` codes.

**Create — ndopify-server**
- `modules/ndopify-server/src/main/resources/db/migration/common/V40_0__api-key.sql`
- `.../security/server/domain/ApiKeyEntity.kt`, `ApiKeyAction.kt`, `ApiKeyAccessOutcome.kt`,
  `ApiKeyAccessReason.kt`, `ApiKeyAccessEntity.kt`
- `.../security/server/dao/ApiKeyRepository.kt`, `ApiKeyAccessRepository.kt`
- `.../security/server/service/ApiKeySecret.kt`, `ApiKeyProperties.kt`, `ApiKeyAccessService.kt`,
  `ApiKeyAccessLogService.kt`, `ApiKeyService.kt`, `ApiKeyExchangeService.kt`
- `.../security/server/mapper/ApiKeyMapper.kt`
- `.../security/server/endpoint/ApiKeyEndpoints.kt`
- `.../security/server/servlet/ReadOnlyScopeFilter.kt`
- `.../security/server/job/ApiKeyAccessJobs.kt`

**Modify — ndopify-server**
- `.../security/server/service/AccessTokenService.kt` — `scope`/`apiKeyId` claims.
- `.../config/SecurityConfiguration.kt` — the read-only filter.
- `.../security/server/servlet/PublicEndpoints.kt` — the exchange route.
- `.../util/jpa/EnumConverters.kt` — the three access-log enums.
- `.../resources/application.yml` — the `ndopify.api-key.*` defaults.
- `src/test/resources/db/test/clean.sql` — the two new tables.
- New fixtures and tests under `src/test/...` (Task 2, 3, 4, 5, 6).

**Modify/Create — ndopify-cli**
- Modify `modules/ndopify-cli/pom.xml` — the `ndopify-dto` dependency.
- Create `.../cli/Key.kt` (key reader), `Http.kt` (transport), `ApiClient.kt`, `TenantResolver.kt`, `Password.kt`,
  `WhoAmI.kt`, `KeyCommands.kt`.
- Modify `.../cli/Main.kt` — the command dispatch.
- New tests under `src/test/kotlin/com/wutsi/ndopify/cli/`.
- Modify `README.md`, `CLAUDE.md`.

---

### Task 1: The shared key contracts and error codes (ndopify-dto)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/security/dto/ApiKey.kt`, `ApiKeyState.kt`,
  `ApiKeyScope.kt`, `CreateApiKeyRequest.kt`, `CreateApiKeyResponse.kt`, `SearchApiKeyResponse.kt`,
  `ExchangeApiKeyRequest.kt`, `WhoAmIResponse.kt`
- Modify: `.../security/dto/JwtPrincipal.kt`, `.../error/dto/ErrorCode.kt`

**Interfaces:**
- Consumes: nothing.
- Produces (used by every later task):
  - `data class ApiKey(id: Long = -1, label: String = "", tenantId: Long = -1, tenantName: String = "", scope: String = "", state: ApiKeyState = ApiKeyState.UNKNOWN, expiresAt: Date = Date(), createdAt: Date = Date(), revokedAt: Date? = null)`
  - `enum class ApiKeyState { UNKNOWN, ACTIVE, EXPIRED, REVOKED }`
  - `object ApiKeyScope { val READ_ONLY = "read-only" }`
  - `data class CreateApiKeyRequest(@get:NotBlank @get:Size(max = 100) val label: String = "", val scope: String = "")`
  - `data class CreateApiKeyResponse(val key: ApiKey = ApiKey(), val apiKey: String = "")`
  - `data class SearchApiKeyResponse(val apiKeys: List<ApiKey> = emptyList())`
  - `data class ExchangeApiKeyRequest(@get:NotBlank val apiKey: String = "")`
  - `data class WhoAmIResponse(val userId: Long = -1, val email: String = "", val tenantId: Long = -1, val tenantName: String = "", val scope: String = "", val expiresAt: Date = Date())`
  - `JwtPrincipal.CLAIM_SCOPE = "scope"`, `JwtPrincipal.CLAIM_API_KEY_ID = "apiKeyId"`, `getScope(): String?`,
    `getApiKeyId(): Long?`
  - `ErrorCode.API_KEY_INVALID`, `API_KEY_EXPIRED`, `API_KEY_REVOKED`, `API_KEY_TENANT_MISMATCH`,
    `API_KEY_USER_INVALID`, `API_KEY_USER_NOT_ADMIN`, `API_KEY_SCOPE_INVALID`, `API_KEY_NOT_FOUND`,
    `API_KEY_SESSION_REQUIRED`, `API_KEY_READ_ONLY`

- [ ] **Step 1: Add the DTO files**

Follow the module conventions: every field has a default; enums start with `UNKNOWN`; an enum is one file. Put the
key DTOs in `com.wutsi.ndopify.security.dto`. `ApiKeyScope` is an object of string codes like `ApplicationCode` and
`RoleCode`, not an enum, because the API's value is `read-only`.

- [ ] **Step 2: Add the JWT claims**

In `JwtPrincipal`, add `const val CLAIM_SCOPE = "scope"` and `const val CLAIM_API_KEY_ID = "apiKeyId"`, plus
`fun getScope(): String? = jwt.getClaim(CLAIM_SCOPE).asString()` and
`fun getApiKeyId(): Long? = jwt.getClaim(CLAIM_API_KEY_ID).asLong()`. The KDoc says a token minted from an API key
carries them, and a normal token carries neither.

- [ ] **Step 3: Add the error codes**

In `ErrorCode`, insert after the `AGENT_*` group (alphabetical by entity, `api-key` before `application`):

```kotlin
val API_KEY_INVALID = "$PREFIX:api-key:invalid"
val API_KEY_EXPIRED = "$PREFIX:api-key:expired"
val API_KEY_REVOKED = "$PREFIX:api-key:revoked"
val API_KEY_TENANT_MISMATCH = "$PREFIX:api-key:tenant-mismatch"
val API_KEY_USER_INVALID = "$PREFIX:api-key:user-invalid"
val API_KEY_USER_NOT_ADMIN = "$PREFIX:api-key:user-not-admin"
val API_KEY_SCOPE_INVALID = "$PREFIX:api-key:scope-invalid"
val API_KEY_NOT_FOUND = "$PREFIX:api-key:not-found"
val API_KEY_SESSION_REQUIRED = "$PREFIX:api-key:session-required"
val API_KEY_READ_ONLY = "$PREFIX:api-key:read-only"
```

Each has one meaning, checked in the order the plan documents below (API-4). `API_KEY_INVALID` covers a malformed or
unknown key; the CLI maps it to "not valid for this server".

- [ ] **Step 4: Compile the module**

Run: `cd modules/ndopify-dto && mvn -s ../../settings.xml package`
Expected: `BUILD SUCCESS` (the dto has no tests; the server and CLI tests cover it).

- [ ] **Step 5: Commit — the dto commit must touch only this module**

```bash
git add modules/ndopify-dto
git commit -m "feat(dto): add the operator API-key contracts" -m "Refs #611"
```

Release this commit before Tasks 2–9 build against it (developer §4): cherry-pick it on `origin/main`, push, wait for
`ndopify-dto-main.yml`, tag `ndopify-dto-<version>`, then bump `ndopify-dto.version` in the root `pom.xml` to the
released version and merge `main` into the story branch. During development, use the local snapshot the way
`modules/ndopify-dto/CLAUDE.md` prescribes; never commit it.

---

### Task 2: The API-key schema, entities and secret (ndopify-server)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V40_0__api-key.sql`
- Create: `.../security/server/domain/ApiKeyEntity.kt`, `ApiKeyAction.kt`, `ApiKeyAccessOutcome.kt`,
  `ApiKeyAccessReason.kt`, `ApiKeyAccessEntity.kt`
- Create: `.../security/server/dao/ApiKeyRepository.kt`, `ApiKeyAccessRepository.kt`
- Create: `.../security/server/service/ApiKeySecret.kt`, `ApiKeyProperties.kt`
- Modify: `.../util/jpa/EnumConverters.kt`
- Test: `.../security/server/service/ApiKeySecretTest.kt`
- Modify: `src/test/resources/db/test/clean.sql`

**Interfaces:**
- Consumes: the DTO `ApiKeyScope`.
- Produces:
  - `object ApiKeySecret { const val PREFIX = "ndk_"; data class Parsed(val tenantId: Long, val secret: String); fun generate(): String; fun hash(secret: String): String; fun format(tenantId: Long, secret: String): String; fun parse(value: String): Parsed? }`
  - `data class ApiKeyProperties(val ttl: Duration = Duration.ofDays(90), val accessLog: AccessLog = AccessLog()) { data class AccessLog(val retention: Duration = Duration.ofDays(365)) }`
  - `ApiKeyEntity`, `ApiKeyAccessEntity`, `ApiKeyAction`, `ApiKeyAccessOutcome`, `ApiKeyAccessReason`
  - `ApiKeyRepository : CrudRepository<ApiKeyEntity, Long>` with `findByUserOrderByCreatedAtDesc(user: UserEntity): List<ApiKeyEntity>` and `findBySecretHash(secretHash: String): ApiKeyEntity?`
  - `ApiKeyAccessRepository : CrudRepository<ApiKeyAccessEntity, Long>` with a `@Modifying @Query` `deleteByCreatedAtBefore(before: Date): Int`

- [ ] **Step 1: Write the failing secret tests**

```kotlin
package com.wutsi.ndopify.security.server.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiKeySecretTest {
    @Test
    fun `generate - 43 URL-safe characters, unique`() {
        val secrets = (1..100).map { ApiKeySecret.generate() }
        assertEquals(100, secrets.toSet().size)
        assertTrue(secrets.all { it.matches(Regex("[A-Za-z0-9_-]{43}")) })
    }

    @Test
    fun `hash - the lowercase SHA-256 hex of the secret`() {
        assertEquals(
            "2bb80d537b1da3e38bd30361aa855686bde0eacd7162fef6a25fe97bf527a25b",
            ApiKeySecret.hash("secret"),
        )
    }

    @Test
    fun `format and parse - round-trip with the tenant in the key`() {
        val key = ApiKeySecret.format(12, "A".repeat(43))
        assertEquals("ndk_12.${"A".repeat(43)}", key)
        assertEquals(ApiKeySecret.Parsed(12, "A".repeat(43)), ApiKeySecret.parse(key))
    }

    @Test
    fun `parse - rejects a foreign prefix, a non-numeric tenant, a short secret and a trailing part`() {
        assertNull(ApiKeySecret.parse("sk_1.${"A".repeat(43)}"))
        assertNull(ApiKeySecret.parse("ndk_x.${"A".repeat(43)}"))
        assertNull(ApiKeySecret.parse("ndk_1.${"A".repeat(42)}"))
        assertNull(ApiKeySecret.parse("ndk_1.${"A".repeat(43)}.extra"))
        assertNull(ApiKeySecret.parse(""))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiKeySecretTest`
Expected: FAIL — `ApiKeySecret` is unresolved.

- [ ] **Step 3: Create the migration**

`V40_0__api-key.sql` (the next version after `V39_0`):

```sql
CREATE TABLE T_API_KEY(
  id           BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id    BIGINT NOT NULL,
  user_id      BIGINT NOT NULL,
  label        VARCHAR(100) NOT NULL,
  secret_hash  VARCHAR(64) NOT NULL,
  scope        VARCHAR(30) NOT NULL,
  expires_at   DATETIME NOT NULL,
  revoked_at   DATETIME,
  created_at   DATETIME NOT NULL DEFAULT NOW(),
  UNIQUE(tenant_id, secret_hash),
  CONSTRAINT FK_API_KEY_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_API_KEY_user FOREIGN KEY(user_id) REFERENCES T_USER(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX IDX_API_KEY_user ON T_API_KEY(user_id);

CREATE TABLE T_API_KEY_ACCESS(
  id           BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id    BIGINT NOT NULL,
  api_key_id   BIGINT,
  user_id      BIGINT,
  action       VARCHAR(30) NOT NULL,
  outcome      VARCHAR(30) NOT NULL,
  reason       VARCHAR(30),
  created_at   DATETIME NOT NULL DEFAULT NOW(),
  CONSTRAINT FK_API_KEY_ACCESS_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_API_KEY_ACCESS_key FOREIGN KEY(api_key_id) REFERENCES T_API_KEY(id),
  CONSTRAINT FK_API_KEY_ACCESS_user FOREIGN KEY(user_id) REFERENCES T_USER(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX IDX_API_KEY_ACCESS_tenant_created ON T_API_KEY_ACCESS(tenant_id, created_at);
```

Migration rules: expand only (new tables), tenant key from the first migration, indexed by the purge (DATA-1,
DATA-3, DATA-4). `user_id` is nullable on the access log because an unknown key has no user; `api_key_id` because a
refused malformed key has no row.

- [ ] **Step 4: Create the entities, enums and repositories**

`ApiKeyEntity` is tenant-scoped (`@TenantId val tenantId: Long? = null`, left null on construction so Hibernate fills
it), with `@ManyToOne @JoinColumn(name = "user_id") val user: UserEntity`, `label`, `secretHash`, `scope: String`,
`expiresAt: Date`, `revokedAt: Date?`, `createdAt: Date`. `ApiKeyAccessEntity` is tenant-scoped, with nullable
`apiKeyId`/`userId`, the three enums and `createdAt`. The enums:

```kotlin
enum class ApiKeyAction { UNKNOWN, EXCHANGE, WHOAMI, MINT, LIST, REVOKE }
enum class ApiKeyAccessOutcome { UNKNOWN, SUCCESS, DENIED }
enum class ApiKeyAccessReason { UNKNOWN, INVALID_KEY, EXPIRED, REVOKED, TENANT_MISMATCH, USER_INVALID, USER_NOT_ADMIN, NOT_ADMIN, SCOPE_INVALID }
```

Add their converters in `EnumConverters.kt` (import the three, one `@Converter(autoApply = true)` class each):
`ApiKeyActionConverter`, `ApiKeyAccessOutcomeConverter`, `ApiKeyAccessReasonConverter` (the last default `null`, a
nullable enum). Store by name, never ordinal.

- [ ] **Step 5: Create `ApiKeySecret`**

```kotlin
object ApiKeySecret {
    const val PREFIX = "ndk_"
    private const val SECRET_BYTES = 32
    private val SECRET_PATTERN = Regex("[A-Za-z0-9_-]{43}")
    private val random = SecureRandom()

    data class Parsed(val tenantId: Long, val secret: String)

    fun generate(): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(ByteArray(SECRET_BYTES).also { random.nextBytes(it) })

    fun hash(secret: String): String = MessageDigest.getInstance("SHA-256")
        .digest(secret.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun format(tenantId: Long, secret: String): String = "$PREFIX$tenantId.$secret"

    fun parse(value: String): Parsed? {
        if (!value.startsWith(PREFIX)) return null
        val body = value.removePrefix(PREFIX)
        val dot = body.indexOf('.')
        if (dot <= 0 || body.indexOf('.', dot + 1) >= 0) return null
        val tenantId = body.substring(0, dot).toLongOrNull()?.takeIf { it > 0 } ?: return null
        val secret = body.substring(dot + 1)
        if (!SECRET_PATTERN.matches(secret)) return null
        return Parsed(tenantId, secret)
    }
}
```

The KDoc states: a fast SHA-256 is right because the secret is 256 random bits, not a password; only the hash is
stored; the tenant is not secret; never log or return the value.

- [ ] **Step 6: Create the repositories and properties**

`ApiKeyRepository.findByUserOrderByCreatedAtDesc(user)` and `findBySecretHash(secretHash)`; both tenant-filtered.
`ApiKeyAccessRepository` deletes with a `@Modifying @Query("DELETE FROM ApiKeyAccessEntity e WHERE e.createdAt < :before")`
returning `Int` (the derived delete would load rows; a bounded bulk delete is the job's intent; it skips `@Version`
deliberately, DATA-9). `ApiKeyProperties` is a `@ConfigurationProperties("ndopify.api-key")` data class with the two
defaults; enable it with `@EnableConfigurationProperties(ApiKeyProperties::class)` on `ApiKeyService` (Task 4). Add
the defaults to `application.yml`:

```yaml
        api-key:
            ttl: 90d                         # A key's life; no per-key duration in v1
            access-log:
                retention: 365d              # PRIV-8: the access log is kept 12 months
                purge:
                    cron: "0 0 3 * * ?"
```

- [ ] **Step 7: Add the new tables to the test cleanup**

In `src/test/resources/db/test/clean.sql`, before `DELETE FROM T_AUTH_FACTOR;` (children first):

```sql
DELETE FROM T_API_KEY_ACCESS;
DELETE FROM T_API_KEY;
```

- [ ] **Step 8: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiKeySecretTest`
Expected: PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V40_0__api-key.sql \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/domain \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeySecret.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyProperties.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/resources/db/test/clean.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/ApiKeySecretTest.kt
git commit -m "feat(server): add the API-key schema and secret" -m "Refs #611"
```

---

### Task 3: The access log and its purge (ndopify-server)

**Files:**
- Create: `.../security/server/service/ApiKeyAccessLogService.kt`
- Create: `.../security/server/job/ApiKeyAccessJobs.kt`
- Test: `.../security/server/service/ApiKeyAccessLogServiceTest.kt`
- Test: `.../security/server/job/ApiKeyAccessJobsTest.kt`
- Test fixture: `src/test/resources/db/test/security/ApiKeyAccessLogService.sql`

**Interfaces:**
- Consumes: `ApiKeyAccessEntity`, `ApiKeyAccessRepository`, `ApiKeyAction`, `ApiKeyAccessOutcome`,
  `ApiKeyAccessReason`, `ApiKeyProperties`, `TenantService`.
- Produces:
  - `ApiKeyAccessLogService.record(apiKeyId: Long?, userId: Long?, action: ApiKeyAction, outcome: ApiKeyAccessOutcome, reason: ApiKeyAccessReason? = null)` — joins the caller's transaction, so a success row exists iff the action commits.
  - `ApiKeyAccessLogService.recordDenied(apiKeyId: Long?, userId: Long?, action: ApiKeyAction, reason: ApiKeyAccessReason)` — `@Transactional(propagation = Propagation.REQUIRES_NEW)`, so a refused call's row survives the exception.
  - `ApiKeyAccessLogService.purgeOlderThan(retention: Duration): Int` — `@Transactional`, deletes rows before
    `Clock.instant() - retention` in the current tenant, returns the count.
  - `ApiKeyAccessJobs.purge()` — `@Scheduled(cron = "\${ndopify.api-key.access-log.purge.cron}")`, per active tenant
    with `TenantContext` set, removed afterwards; a failing tenant is logged and skipped.

- [ ] **Step 1: Write the failing purge tests**

```kotlin
package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.security.server.dao.ApiKeyAccessRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyAccessLogService.sql"])
class ApiKeyAccessLogServiceTest : TenantAwareEndpointIntegrationTest() {
    @Autowired private lateinit var service: ApiKeyAccessLogService
    @Autowired private lateinit var repository: ApiKeyAccessRepository

    @Test
    fun `purge - deletes only this tenant's rows past the retention`() {
        val deleted = service.purgeOlderThan(Duration.ofDays(365))

        assertEquals(1, deleted)
        assertEquals(listOf(2L), repository.findAll().mapNotNull { it.id }.toList())

        // tenant 2's rows are untouched by tenant 1's purge
        TenantContext.set(2)
        assertEquals(listOf(3L, 4L), repository.findAll().mapNotNull { it.id }.sorted().toList())
    }
}
```

The fixture inserts four rows: tenant 1 old (id 1, `created_at` 2020-01-01) and recent (id 2, `NOW()`), tenant 2 old
(id 3) and recent (id 4), all with a null user and key. The final `TenantContext.set(2)` proves the bulk delete is
tenant-filtered; the base's `@AfterEach` removes the context. A `user_id` nullable lets an unknown key's denial be
logged without inventing a user.

- [ ] **Step 2: Write the failing job tests**

```kotlin
package com.wutsi.ndopify.security.server.job

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.security.server.service.ApiKeyAccessLogService
import com.wutsi.ndopify.security.server.service.ApiKeyProperties
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ApiKeyAccessJobsTest {
    private val log = mock<ApiKeyAccessLogService>()
    private val tenantService = mock<TenantService>()
    private val properties = ApiKeyProperties()
    private val jobs = ApiKeyAccessJobs(log, tenantService, properties)
    private val tenants = mutableListOf<Long?>()

    @BeforeTest
    fun setUp() {
        doReturn(listOf(TenantEntity(id = 1L), TenantEntity(id = 2L))).whenever(tenantService).search(true)
        doAnswer { tenants.add(TenantContext.get()); 3 }.whenever(log)
            .purgeOlderThan(Duration.ofDays(365))
    }

    @AfterTest
    fun tearDown() = TenantContext.remove()

    @Test
    fun `purge - each active tenant, with its tenant set, and removed afterwards`() {
        jobs.purge()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
        verify(log, times(2)).purgeOlderThan(Duration.ofDays(365))
    }

    @Test
    fun `purge - a failing tenant does not stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(log).purgeOlderThan(Duration.ofDays(365))

        jobs.purge()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiKeyAccessLogServiceTest,ApiKeyAccessJobsTest`
Expected: FAIL — the service and job are unresolved.

- [ ] **Step 4: Implement the access-log service**

`record` builds `ApiKeyAccessEntity(apiKeyId = apiKeyId, userId = userId, action = action, outcome = outcome, reason = reason, createdAt = Date.from(clock.instant()))`, leaving `tenantId` null (Hibernate fills it), and saves it. `recordDenied` is `@Transactional(propagation = Propagation.REQUIRES_NEW)` and calls `record` with `DENIED`. `purgeOlderThan` calls the repository with `Date.from(clock.instant().minus(retention))`. The KDoc says: who/what/when/why, never content; who/user null for an unknown key; the retention is enforced by the job (PRIV-8, PRIV-3).

- [ ] **Step 5: Implement the job**

Follow `ContractJobs`' `forEachTenant` shape (set `TenantContext`, call, log the count, remove in `finally`; a tenant's exception is logged and skipped). The KDoc names the owner, cadence, catch-up (the next run covers it) and the failure log (OPS-10).

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiKeyAccessLogServiceTest,ApiKeyAccessJobsTest`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyAccessLogService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/job/ApiKeyAccessJobs.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyAccessLogServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/job/ApiKeyAccessJobsTest.kt \
  modules/ndopify-server/src/test/resources/db/test/security/ApiKeyAccessLogService.sql
git commit -m "feat(server): log and purge the API-key access" -m "Refs #611"
```

---

### Task 4: Mint, list and revoke keys (ndopify-server)

**Files:**
- Create: `.../security/server/mapper/ApiKeyMapper.kt`
- Create: `.../security/server/service/ApiKeyAccessService.kt`, `ApiKeyService.kt`
- Create: `.../security/server/endpoint/ApiKeyEndpoints.kt`
- Test fixture: `src/test/resources/db/test/security/ApiKeyEndpoint.sql`
- Test: `.../security/server/endpoint/CreateApiKeyEndpointTest.kt`, `SearchApiKeyEndpointTest.kt`,
  `RevokeApiKeyEndpointTest.kt`

**Interfaces:**
- Consumes: `ApiKeyRepository`, `ApiKeyAccessLogService`, `ApiKeySecret`, `ApiKeyProperties`, `UserService`,
  `MembershipService`, `TenantService`, `CallerService`, the DTOs.
- Produces:
  - `ApiKeyMapper.toApiKey(entity: ApiKeyEntity, tenantName: String): ApiKey` — computes the state from the `Clock`
    (`revokedAt != null` → `REVOKED`; `!expiresAt.after(now)` → `EXPIRED`; else `ACTIVE`).
  - `ApiKeyAccessService.ensureAdmin(principal: JwtPrincipal, action: ApiKeyAction)` — 403 `AUTH_ACCESS_DENIED`
    unless `CallerService.isAdmin`, logging a denied row with reason `NOT_ADMIN`.
  - `ApiKeyService.mint(principal: JwtPrincipal, request: CreateApiKeyRequest): CreateApiKeyResponse`,
    `list(principal: JwtPrincipal): SearchApiKeyResponse`, `revoke(principal: JwtPrincipal, id: Long): ApiKey`.
  - `ApiKeyEndpoints` (`/v1/api-keys`): `POST /` (create), `GET /` (list), `POST /{id}/revoke`; 200 on success.

- [ ] **Step 1: Create the fixture**

`ApiKeyEndpoint.sql`:

```sql
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

-- application 2 is admin-console (V1_3); the table's rows survive clean.sql
INSERT INTO T_ROLE(id, application_id, code) VALUES
    (1, 2, 'admin'),
    (2, 2, 'support');

INSERT INTO T_USER(id, email, deleted) VALUES
    (11, 'admin@example.com', false),
    (12, 'other-admin@example.com', false),
    (13, 'tenant-2@example.com', false),
    (14, 'support@example.com', false),
    (15, 'no-member@example.com', false),
    (16, 'no-key@example.com', false);

-- user 15 has no membership on purpose: its key is refused USER_INVALID
INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id) VALUES
    (11, 1, 11),
    (12, 1, 12),
    (13, 2, 13),
    (14, 1, 14),
    (16, 1, 16);

INSERT INTO T_USER_APPLICATION(id, membership_id, application_id) VALUES
    (11, 11, 2),
    (12, 12, 2),
    (13, 13, 2),
    (14, 14, 2),
    (16, 16, 2);

INSERT INTO T_USER_APPLICATION_ROLE(user_application_id, role_id) VALUES
    (11, 1), (12, 1), (13, 1), (14, 2), (16, 1);

-- secret_hash = SHA-256 of the 43-character secret used by the tests:
-- A, E (expired), R (revoked), S (support), N (no member), T (tenant 2), B and C unused placeholders
INSERT INTO T_API_KEY(id, tenant_id, user_id, label, secret_hash, scope, expires_at, revoked_at, created_at) VALUES
    (1, 1, 11, 'laptop',
     '0f007385b6f9d4b7eeb2748605afe1a984a0a3bfa3f014d09e2a784ce9e5cd1a', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (2, 1, 12, 'other',
     '412dc46cc9e3cb26f29f7c1415c556349af62904c5d15b0a2d8cfdc5cfa22b34', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (3, 2, 13, 'tenant-2-other',
     '942014af03195c97fc8a6121a03e1660b89027a538325a101eba426dacd7e587', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (4, 1, 11, 'expired',
     '59ae66da6ed3bbc4459e26cbdb0cfff96cfb74742b386dae8bdd429dfe7b1f9c', 'read-only', '2020-01-01 00:00:00', NULL, NOW()),
    (5, 1, 11, 'revoked',
     'aa8ffb1c590548b4ee05be9bf4f948bee140dab61a6c53c11503591cfbb057ff', 'read-only', '2099-01-01 00:00:00', '2026-01-01 00:00:00', NOW()),
    (6, 1, 14, 'support',
     'b0679324228c35931acdfa8a487f94873c05094138a477994a5bdba6d6c24a56', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (7, 1, 15, 'no-member',
     'bea2ecf4bb508303b9abdaceab179dec7ce1d39901320a812855aea1bf46aebf', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (8, 2, 13, 'tenant-2',
     '8a652abf7512959a7ecf7abe32a2bb4634c0b03fc93008b0365ed67933bff00c', 'read-only', '2099-01-01 00:00:00', NULL, NOW());
```

The secrets the tests send are `"A"`, `"E"`, `"R"`, `"S"`, `"N"` and `"T"` repeated 43 times (`"B"`/`"C"` are unused
placeholders); the hashes above are their lowercase SHA-256. The unique key is per tenant, so equal hashes across
tenants would also collide only within one tenant; all differ here in any case.

- [ ] **Step 2: Write the failing mint test**

```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import com.wutsi.ndopify.security.server.service.ApiKeySecret
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class CreateApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var repository: ApiKeyRepository

    @Test
    fun create() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = ApiKeyScope.READ_ONLY),
                CreateApiKeyResponse::class.java,
            )
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body!!
        assertEquals("laptop", body.key.label)
        assertEquals(1L, body.key.tenantId)
        assertEquals("Ndopify", body.key.tenantName)
        assertEquals(ApiKeyScope.READ_ONLY, body.key.scope)
        assertEquals(ApiKeyState.ACTIVE, body.key.state)
        val days = Duration.between(Instant.now(), body.key.expiresAt.toInstant()).toDays()
        assertTrue(days in 89L..90L)
        assertTrue(body.apiKey.matches(Regex("""ndk_1\.[A-Za-z0-9_-]{43}""")))

        val stored = repository.findBySecretHash(ApiKeySecret.hash(body.apiKey.substringAfter('.')))!!
        assertEquals(body.key.id, stored.id)
        assertNotEquals(body.apiKey, stored.secretHash)
        assertFalse(stored.secretHash.contains(body.apiKey.substringAfter('.')))
    }

    @Test
    fun `a scope other than read-only is refused`() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = "write"),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.API_KEY_SCOPE_INVALID, response.body?.error?.code)
    }

    @Test
    fun `a support role cannot mint`() {
        val token = createAccessToken(roles = arrayOf(RoleCode.SUPPORT))
        val response = as(token) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
    }
}
```

`roles` is a `protected open val` in the base; a token with another role is built through
`createAccessToken(roles = …)` and installed with `as(token)`, never by mutating the `val`.

- [ ] **Step 3: Write the failing list and revoke tests**

`SearchApiKeyEndpointTest`: `asAdmin` → 200; exactly keys 1, 4 and 5 (not 2, 3, 6, 7 or 8); the states `ACTIVE`,
`EXPIRED`, `REVOKED` for keys 1, 4, 5; no `apiKey`/`secret` in the body; a user with no keys (16: set `userId = 16` and
use `asAdmin`) gets `{"apiKeys":[]}`; the tenant-2 keys never appear.

`RevokeApiKeyEndpointTest`: `asAdmin` revoke key 1 → 200, `state = REVOKED`, `revokedAt` set; reload the row; a second
revoke → 200, same state; key 2 (another admin) → 404 `API_KEY_NOT_FOUND`; key 3 (another tenant) → 404; key 999 →
404; a support token → 403; the access log row has `action = REVOKE`, `outcome = SUCCESS`, `apiKeyId = 1`, `userId = 11`.

- [ ] **Step 4: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=CreateApiKeyEndpointTest,SearchApiKeyEndpointTest,RevokeApiKeyEndpointTest`
Expected: FAIL — `/v1/api-keys` is 404 or the classes are unresolved.

- [ ] **Step 5: Implement the mapper, access service and key service**

- `ApiKeyMapper` (a `@Component` with the `Clock`): the state computation above; `tenantName` from the caller.
- `ApiKeyService` is `@Transactional` on the writes. Each method starts with `accessService.ensureAdmin(principal,
  action)`. `mint`: validate `request.scope == ApiKeyScope.READ_ONLY` else log a denied `MINT` row with reason
  `SCOPE_INVALID`, throw `BadRequestException(Error(API_KEY_SCOPE_INVALID))`; otherwise `val secret =
  ApiKeySecret.generate()`, save `ApiKeyEntity(user = userService.findById(principal.getUserId()),
  label = request.label.trim(), secretHash = ApiKeySecret.hash(secret), scope = request.scope,
  expiresAt = Date.from(clock.instant().plus(properties.ttl)),
  createdAt = Date.from(clock.instant()))`, log `MINT`/`SUCCESS`, and return the key mapped with
  the current tenant's name plus `ApiKeySecret.format(tenantId, secret)`. `list`: the current user's keys ordered by
  `createdAt` descending, mapped with the current tenant name, log `LIST`/`SUCCESS`. `revoke`: find the key by id in
  the current tenant; `null` or `user.id != principal.getUserId()` → 404 `API_KEY_NOT_FOUND`; if already revoked return
  it (idempotent); else save `copy(revokedAt = now)`, log `REVOKE`/`SUCCESS`, return it.
- `ApiKeyAccessService` logs the `NOT_ADMIN` denial through `recordDenied` and throws
  `ForbiddenException(Error(AUTH_ACCESS_DENIED))`.

- [ ] **Step 6: Implement the endpoint**

```kotlin
@RestController
@RequestMapping("/v1/api-keys")
class ApiKeyEndpoints(
    private val service: ApiKeyService,
    private val callerService: CallerService,
) {
    @PostMapping
    fun create(@Valid @RequestBody request: CreateApiKeyRequest): CreateApiKeyResponse =
        service.mint(callerService.getPrincipal(), request)

    @GetMapping
    fun list(): SearchApiKeyResponse = service.list(callerService.getPrincipal())

    @PostMapping("/{id}/revoke")
    fun revoke(@PathVariable id: Long): ApiKey = service.revoke(callerService.getPrincipal(), id)
}
```

Task 5 adds `exchange`/`me` to the same class (one `@RestController` for `/v1/api-keys`), plus the
`ApiKeyExchangeService` constructor parameter.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=CreateApiKeyEndpointTest,SearchApiKeyEndpointTest,RevokeApiKeyEndpointTest`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/mapper/ApiKeyMapper.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyAccessService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/endpoint/ApiKeyEndpoints.kt \
  modules/ndopify-server/src/test/resources/db/test/security/ApiKeyEndpoint.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/CreateApiKeyEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/SearchApiKeyEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/RevokeApiKeyEndpointTest.kt
git commit -m "feat(server): mint, list and revoke operator keys" -m "Refs #611"
```

---

### Task 5: Exchange a key and answer `whoami` (ndopify-server)

**Files:**
- Create: `.../security/server/service/ApiKeyExchangeService.kt`
- Modify: `.../security/server/endpoint/ApiKeyEndpoints.kt`
- Modify: `.../security/server/servlet/PublicEndpoints.kt`
- Modify: `.../security/server/service/AccessTokenService.kt`
- Test fixture: add the exchange keys to `ApiKeyEndpoint.sql` (a live key with a known secret, an expired one, a
  revoked one, a support user's key and a user with no membership)
- Test: `.../security/server/endpoint/ExchangeApiKeyEndpointTest.kt`, `WhoAmIEndpointTest.kt`

**Interfaces:**
- Consumes: `ApiKeyRepository`, `ApiKeySecret`, `UserService`, `MembershipService`, `ApplicationService`,
  `UserApplicationService`, `AccessTokenService`, `TenantService`, `ApiKeyAccessLogService`.
- Produces:
  - `AccessTokenService.create(..., scope: String? = null, apiKeyId: Long? = null)` writes the `scope` and `apiKeyId`
    claims; existing callers are unchanged (the parameters default to null).
  - `ApiKeyExchangeService.exchange(request: ExchangeApiKeyRequest): AuthenticateResponse` and `me(): WhoAmIResponse`.
  - `POST /v1/api-keys/exchange` in `PublicEndpoints.TENANT`; `GET /v1/api-keys/me` authenticated.

- [ ] **Step 1: Add the exchange fixtures**

Add users and keys with known secrets to `ApiKeyEndpoint.sql` (or a new `ExchangeApiKeyEndpoint.sql`): a user 11 live
key whose secret is `"A".repeat(43)` and hash is
`0f007385b6f9d4b7eeb2748605afe1a984a0a3bfa3f014d09e2a784ce9e5cd1a`; an expired key (`"E".repeat(43)`); a revoked key
(`"R".repeat(43)`); a key of the support user 14 (`"S".repeat(43)`); a key of a user 15 with no membership. Compute the
other hashes with the `ApiKeySecret.hash` value in a test setup, or precompute them with `printf '<secret>' | shasum -a 256`
and paste the lowercase hex.

- [ ] **Step 2: Write the failing exchange tests**

```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.auth0.jwt.JWT
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class ExchangeApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService
    private val liveKey = "ndk_1.${"A".repeat(43)}"

    @Test
    fun exchange() {
        val response = rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = liveKey),
            AuthenticateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val principal = tokenService.decode(response.body!!.accessToken)
        assertEquals(11L, principal.getUserId())
        assertEquals(1L, principal.getTenantId())
        assertEquals(ApplicationCode.ADMIN_CONSOLE, principal.getApplication())
        assertEquals(listOf(RoleCode.ADMIN), principal.getRoles().toList())
        assertEquals("read-only", principal.getScope())
        assertEquals(1L, principal.getApiKeyId())
        assertFalse(response.body!!.accessToken.contains(liveKey))

        val jwt = JWT.decode(response.body!!.accessToken)
        assertEquals(3600L, Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant).seconds)
        assertTrue(jwt.getClaim(AccessTokenService.CLAIM_NON_RENEWABLE).asBoolean())
    }

    @Test
    fun `an expired, revoked, unknown or malformed key is refused`() {
        assertRefused("ndk_1.${"E".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_EXPIRED)
        assertRefused("ndk_1.${"R".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_REVOKED)
        assertRefused("ndk_1.${"Z".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_INVALID)
        assertRefused("not-a-key", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_INVALID)
    }

    @Test
    fun `a key of another tenant is a tenant mismatch`() {
        assertRefused("ndk_2.${"T".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_TENANT_MISMATCH)
    }

    @Test
    fun `a user no longer a member, or no longer an admin, is refused`() {
        assertRefused("ndk_1.${"N".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_USER_INVALID)
        assertRefused("ndk_1.${"S".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_USER_NOT_ADMIN)
    }

    private fun assertRefused(key: String, status: HttpStatus, code: String) {
        val response = rest.postForEntity("/v1/api-keys/exchange", ExchangeApiKeyRequest(apiKey = key), ErrorResponse::class.java)
        assertEquals(status, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertFalse(response.body.toString().contains(key.substringAfter('.')))
    }
}
```

The base installs its own admin token on every request; the exchange is public and ignores it, but the token keeps the
`TenantContextFilter` on tenant 1, which the header also names. `WhoAmIEndpointTest` uses `as(token)` to install the
exchanged token; the refresh refusal is Task 6's guard case.

`WhoAmIEndpointTest` extends `AuthorizationAwareEndpointIntegrationTest`, exchanges the live key, then `as(token)`
`GET /v1/api-keys/me` → 200 with `userId=11`, `email="admin@example.com"`, `tenantId=1`, `tenantName="Ndopify"`,
`scope="read-only"`, `expiresAt` equal to key 1's expiry; a normal admin token → 403 `API_KEY_SESSION_REQUIRED`.

Add a rotation test to `ExchangeApiKeyEndpointTest`: mint a key as admin (`CreateApiKeyRequest("rotated",
ApiKeyScope.READ_ONLY)`), revoke key 1 as admin, assert the live key's exchange is 401 `API_KEY_REVOKED` and the minted
key's exchange is 200. That is AC-13 end to end.

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ExchangeApiKeyEndpointTest,WhoAmIEndpointTest`
Expected: FAIL — the endpoint is 404 / the classes are unresolved.

- [ ] **Step 4: Add the token claims**

In `AccessTokenService.create`, add `scope: String? = null` and `apiKeyId: Long? = null` after `nonRenewable`, and:

```kotlin
if (scope != null) {
    builder.withClaim(JwtPrincipal.CLAIM_SCOPE, scope)
}
if (apiKeyId != null) {
    builder.withClaim(JwtPrincipal.CLAIM_API_KEY_ID, apiKeyId)
}
```

The KDoc says: only the exchange sets them; a token with `readOnly` is non-renewable and confined to reads.

- [ ] **Step 5: Implement the exchange and `me`**

`exchange` reads the tenant from `TenantContext` (the `TenantContextFilter` resolved the `X-Tenant-ID`), parses the
key (`ApiKeySecret.parse`; null → deny `INVALID_KEY` and 401 `API_KEY_INVALID`), checks the parsed tenant equals the
context (else deny `TENANT_MISMATCH` and 403), looks the key up by `findBySecretHash`, then checks in this order:
missing row → 401 `API_KEY_INVALID`; `revokedAt != null` → 401 `API_KEY_REVOKED`; `!expiresAt.after(now)` → 401
`API_KEY_EXPIRED`; `userService.findByIdOrNull(key.user.id)` null → 403 `API_KEY_USER_INVALID`; the membership null →
403 `API_KEY_USER_INVALID`; the `admin-console` application's user-application null or without `RoleCode.ADMIN` → 403
`API_KEY_USER_NOT_ADMIN`. Each denial logs `recordDenied` with the key id/user when known and the reason. On success
issue `tokenService.create(application = ADMIN_CONSOLE, userId, roles = userApplication.roles.map { it.code }.toTypedArray(),
tenantId = membership.tenantId, partyId = membership.party?.id, nonRenewable = true, scope = ApiKeyScope.READ_ONLY,
apiKeyId = key.id)` (no `ttlSeconds`: the admin-console TTL), log `EXCHANGE`/`SUCCESS`, return
`AuthenticateResponse(token)`.
`me` takes the principal, requires `getScope() == READ_ONLY` and a non-null `getApiKeyId()` (else 403
`API_KEY_SESSION_REQUIRED`), loads the key by id in the current tenant (null → 404 `API_KEY_NOT_FOUND`), the user
(through `UserService`, which checks membership), the tenant name, logs `WHOAMI`/`SUCCESS`, and returns
`WhoAmIResponse(user.id, user.email, tenant.id, tenant.name, key.scope, key.expiresAt)`.

- [ ] **Step 6: Wire the routes**

In `PublicEndpoints.TENANT`, add `matcher.matcher(HttpMethod.POST, "/v1/api-keys/exchange")`, with the KDoc line that
it is called before the caller has a token and takes its tenant from the credential's header. In `ApiKeyEndpoints`, add
`@PostMapping("/exchange") fun exchange(@Valid @RequestBody request: ExchangeApiKeyRequest): AuthenticateResponse` and
`@GetMapping("/me") fun me(): WhoAmIResponse`. The exchange never calls `CallerService`; `me` passes
`callerService.getPrincipal()`.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ExchangeApiKeyEndpointTest,WhoAmIEndpointTest`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyExchangeService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/endpoint/ApiKeyEndpoints.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt \
  modules/ndopify-server/src/test/resources/db/test/security/ApiKeyEndpoint.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/ExchangeApiKeyEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/WhoAmIEndpointTest.kt
git commit -m "feat(server): exchange an operator key for a read-only session" -m "Refs #611"
```

---

### Task 6: Refuse writes for a key session (ndopify-server)

**Files:**
- Create: `.../security/server/servlet/ReadOnlyScopeFilter.kt`
- Modify: `.../config/SecurityConfiguration.kt`
- Test: `.../security/server/endpoint/ReadOnlyScopeEndpointTest.kt`

**Interfaces:**
- Consumes: `JwtPrincipal.getScope()`, `ApiKeyScope.READ_ONLY`, `ErrorCode.API_KEY_READ_ONLY`.
- Produces: the filter, added after `JwtAuthenticationFilter` in the security chain.

- [ ] **Step 1: Write the failing guard test**

```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class ReadOnlyScopeEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: com.wutsi.ndopify.security.server.service.AccessTokenService

    private fun readOnlyToken() = tokenService.create(
        application = ApplicationCode.ADMIN_CONSOLE,
        userId = USER_ID,
        roles = arrayOf(RoleCode.ADMIN),
        tenantId = TENANT_ID,
        scope = ApiKeyScope.READ_ONLY,
        apiKeyId = 1L,
        nonRenewable = true,
    )

    @Test
    fun `a key session cannot write`() {
        val response = as(readOnlyToken()) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "another", scope = ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }

    @Test
    fun `a key session cannot refresh`() {
        val response = as(readOnlyToken()) {
            rest.postForEntity("/v1/auth/refresh", null, ErrorResponse::class.java)
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }

    @Test
    fun `a key session can read`() {
        val response = as(readOnlyToken()) {
            rest.getForEntity("/v1/api-keys/me", String::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
    }

    @Test
    fun `a normal admin token is not the read-only scope`() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "another", scope = ApiKeyScope.READ_ONLY),
                String::class.java,
            )
        }

        assertNotEquals(HttpStatus.FORBIDDEN, response.statusCode)
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadOnlyScopeEndpointTest`
Expected: FAIL — the write is not refused with `API_KEY_READ_ONLY`.

- [ ] **Step 3: Implement the filter**

```kotlin
class ReadOnlyScopeFilter(private val exceptionResolver: HandlerExceptionResolver) : OncePerRequestFilter() {
    private val safeMethods = setOf("GET", "HEAD")

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        if (principal?.getScope() == ApiKeyScope.READ_ONLY && request.method !in safeMethods) {
            val ex = ForbiddenException(Error(code = ErrorCode.API_KEY_READ_ONLY))
            exceptionResolver.resolveException(request, response, null, ex) ?: throw ex
            return
        }
        chain.doFilter(request, response)
    }
}
```

The KDoc: the scope comes from the verified token, never a header; only GET/HEAD pass; the excluded reads are a later
slice.

- [ ] **Step 4: Wire it in `SecurityConfiguration`**

Build the JWT filter once (`val jwt = JwtAuthenticationFilter(accessTokenService)`) and use
`.addFilterBefore(jwt, AnonymousAuthenticationFilter::class.java)` then
`.addFilterAfter(ReadOnlyScopeFilter(exceptionResolver), JwtAuthenticationFilter::class.java)`. The resolver is the
`handlerExceptionResolver` already injected; the error goes through `ControllerErrorHandler` as every other filter's
does.

- [ ] **Step 5: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadOnlyScopeEndpointTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ReadOnlyScopeFilter.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/SecurityConfiguration.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/ReadOnlyScopeEndpointTest.kt
git commit -m "feat(server): refuse writes for a read-only key session" -m "Refs #611"
```

---

### Task 7: The CLI's HTTP client, tenant resolver and key reader (ndopify-cli)

**Files:**
- Modify: `modules/ndopify-cli/pom.xml`
- Create: `.../cli/Key.kt`, `Http.kt`, `ApiClient.kt`, `TenantResolver.kt`, `Password.kt`
- Test: `.../cli/KeyTest.kt`, `TenantResolverTest.kt`, `ApiClientTest.kt`, `HttpTransportTest.kt`,
  `TerminalPasswordReaderTest.kt`

**Interfaces:**
- Consumes: the DTOs (`AuthenticateRequest`, `AuthenticateResponse`, `CreateApiKeyRequest`, `CreateApiKeyResponse`,
  `SearchApiKeyResponse`, `ExchangeApiKeyRequest`, `WhoAmIResponse`, `ApiKey`, `ApiKeyScope`, `ErrorResponse`,
  `SearchTenantResponse`, `Tenant`, `AuthType`, `ApplicationCode`), Jackson.
- Produces:
  - `data class OperatorKey(val tenantId: Long, val value: String)`; `sealed interface KeyResult { data class Valid(val key: OperatorKey); data class Invalid(val message: String) }`; `object KeyReader { fun read(environment: Map<String, String>): KeyResult }`
  - `data class HttpRequest(val method: String, val url: String, val headers: Map<String, String> = emptyMap(), val body: String? = null)`; `data class HttpResponse(val status: Int, val body: String)`; `fun interface HttpTransport { fun execute(request: HttpRequest): HttpResponse }`; `class JdkHttpTransport : HttpTransport`
  - `class ApiClient(private val serverUrl: String, private val transport: HttpTransport)`: `tenants(): List<Tenant>`, `signIn(tenantId: Long, email: String, password: String): String`, `mint(token: String, label: String): CreateApiKeyResponse`, `keys(token: String): SearchApiKeyResponse`, `revoke(token: String, id: Long): ApiKey`, `exchange(apiKey: String, tenantId: Long): String`, `whoAmI(token: String): WhoAmIResponse`
  - `class ApiCallException(val code: String?, val status: Int) : RuntimeException()`; `class UnreachableException(val serverUrl: String, cause: Throwable) : RuntimeException()`; `class CliException(message: String) : RuntimeException(message)`
  - `class TenantResolver(private val client: ApiClient) { fun resolve(value: String): Long }`
  - `fun interface PasswordReader { fun read(): String? }`; `object TerminalPasswordReader : PasswordReader`

- [ ] **Step 1: Add the dto dependency**

In `modules/ndopify-cli/pom.xml`, add:

```xml
<dependency>
    <groupId>com.wutsi.ndopify</groupId>
    <artifactId>ndopify-dto</artifactId>
    <version>${ndopify-dto.version}</version>
</dependency>
```

The released version comes from the root; during development use the local snapshot as the dto module's instructions
prescribe. The shaded jar gains the dto, `java-jwt` and the validation API; it still contains no Spring Boot class.

- [ ] **Step 2: Write the failing key-reader and resolver tests**

```kotlin
class KeyTest {
    @Test fun `read - missing and blank name the variable, never a value`() {
        assertEquals(
            "missing NDOPIFY_API_KEY: set it to the key printed by 'ndopify key mint'",
            assertIs<KeyResult.Invalid>(KeyReader.read(emptyMap())).message,
        )
        assertIs<KeyResult.Invalid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to " ")))
    }

    @Test fun `read - a valid key carries its tenant`() {
        val value = "ndk_12.${"A".repeat(43)}"
        val key = assertIs<KeyResult.Valid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to value))).key
        assertEquals(12L, key.tenantId)
        assertEquals(value, key.value)
    }

    @Test fun `read - a malformed key is one message and never echoes the value`() {
        val result = assertIs<KeyResult.Invalid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to "secret-thing")))
        assertEquals("invalid NDOPIFY_API_KEY: expected ndk_<tenant>.<secret>", result.message)
        assertFalse(result.message.contains("secret-thing"))
    }
}

class TenantResolverTest {
    private val tenants = listOf(
        Tenant(id = 1, name = "Ndopify", domainName = "localhost"),
        Tenant(id = 2, name = "Other", domainName = "ndopify.com"),
    )
    private val transport = FakeTransport { request ->
        assertEquals("GET", request.method)
        assertEquals("https://api.example.com/v1/tenants", request.url)
        HttpResponse(200, mapper.writeValueAsString(SearchTenantResponse(tenants)))
    }

    @Test fun `resolve - digits are an id and make no call`() {
        var calls = 0
        val resolver = TenantResolver(ApiClient("https://api.example.com", FakeTransport { calls++; HttpResponse(500, "") }))
        assertEquals(12L, resolver.resolve("12"))
        assertEquals(0, calls)
    }

    @Test fun `resolve - a domain is matched case-insensitively`() {
        assertEquals(2L, TenantResolver(ApiClient("https://api.example.com", transport)).resolve("NDOPIFY.COM"))
    }

    @Test fun `resolve - an unknown domain stops`() {
        val ex = assertFailsWith<CliException> { TenantResolver(ApiClient("https://api.example.com", transport)).resolve("acme.io") }
        assertEquals("unknown tenant: acme.io", ex.message)
    }
}
```

`FakeTransport` is a test helper (`class FakeTransport(val respond: (HttpRequest) -> HttpResponse) : HttpTransport`).

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=KeyTest,TenantResolverTest`
Expected: FAIL — the classes are unresolved.

- [ ] **Step 4: Implement `Key.kt`, `Http.kt`, `Password.kt`**

- `KeyReader` uses the regex `^ndk_(\d{1,19})\.([A-Za-z0-9_-]{43})$`; on a match builds `OperatorKey(tenantId,
  value)` (a tenant number that does not fit a `Long` is invalid); the messages are the ones the tests pin; the KDoc
  says the value is held only to be sent, never printed.
- `JdkHttpTransport` builds one `HttpClient` with `.connectTimeout(Duration.ofSeconds(10))`; each request sets
  `.timeout(Duration.ofSeconds(30))`, the method, headers and body; a non-2xx is still returned (the client maps it);
  `IOException`/`InterruptedException` become `UnreachableException(serverUrl, e)` (the client knows the server URL;
  pass it in, or let `ApiClient` wrap). The KDoc cites OPS-1.
- `TerminalPasswordReader`: `val console = System.console(); if (console != null) console.readPassword("admin password: ")
  ?.concatToString() else System.`in`.bufferedReader().readLine()`, trimmed; blank → null; it never writes to stdout or
  stderr. The KDoc: the prompt is the one interaction the PRD's "no prompt" does not cover.

- [ ] **Step 5: Implement `ApiClient`**

Build URLs from `serverUrl.trimEnd('/')`; set `Accept: application/json`, `Content-Type: application/json` on POSTs; a
`jacksonObjectMapper()` that ignores unknown properties and omits nulls (the server's `non_null` inclusion, so a null
`revokedAt` is absent from the CLI output as it is from the API's). `signIn` posts `AuthenticateRequest(email = email,
applicationCode = ApplicationCode.ADMIN_CONSOLE, authType = AuthType.PASSWORD, secret = password)` with
`X-Tenant-ID`; returns `AuthenticateResponse.accessToken`. `mint` posts
`CreateApiKeyRequest(label = label, scope = ApiKeyScope.READ_ONLY)` with `Authorization: Bearer <token>`. `list` GETs
`/v1/api-keys`; `revoke` POSTs `/v1/api-keys/{id}/revoke`; `exchange` POSTs `/v1/api-keys/exchange` with the
`X-Tenant-ID` from the key and the request body; `whoAmI` GETs `/v1/api-keys/me` with the Bearer. On a non-2xx, parse
`ErrorResponse`; if it parses, throw `ApiCallException(error.code, status)`, otherwise `ApiCallException(null, status)`.
Never include the request body, the key or the password in an exception message; the key is in the body, not the URL.

- [ ] **Step 6: Implement `TenantResolver`**

Digits (all characters 0-9) → `toLongOrNull()` or `CliException("invalid tenant: <value>")`; otherwise `client.tenants()`
and the first `domainName.equals(value, ignoreCase = true)`; none → `CliException("unknown tenant: <value>")`; more than
one → `CliException("ambiguous tenant: <value>")` (the database's unique domain makes this a defensive branch).

- [ ] **Step 7: Write and run the client tests**

`ApiClientTest` with `FakeTransport`:
- `signIn` — the request is `POST https://api.example.com/v1/auth`, `X-Tenant-ID: 1`, the body has
  `"applicationCode":"admin-console"`, `"authType":"PASSWORD"`, the email and the password, and the URL contains
  neither the password nor a query; the returned token is the body's.
- `mint`, `list`, `revoke`, `exchange`, `whoAmI` — the method, URL, headers (`Authorization` only on the token calls;
  `X-Tenant-ID` on sign-in and exchange) and the body/parsing.
- an error body `{"error":{"code":"API_KEY_EXPIRED"}}` with status 401 → `ApiCallException("API_KEY_EXPIRED", 401)`.
- a non-JSON 500 → `ApiCallException(null, 500)`.
- `https://api.example.com/` (trailing slash) → `https://api.example.com/v1/auth`.

`HttpTransportTest` uses `com.sun.net.httpserver.HttpServer` on port 0: a GET returns 200 and the body; a POST echoes
the request body; the client sends the headers. (No network outside localhost.)

`TerminalPasswordReaderTest`: replace `System.`in` with a `ByteArrayInputStream("pw\n")`, assert `pw`; a blank line →
null; restore `System.`in` in `finally`. (The console branch cannot be unit-tested; it is the same read.)

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=KeyTest,TenantResolverTest,ApiClientTest,HttpTransportTest,TerminalPasswordReaderTest`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-cli/pom.xml modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Key.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Http.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/ApiClient.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/TenantResolver.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Password.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/KeyTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/TenantResolverTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ApiClientTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HttpTransportTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/TerminalPasswordReaderTest.kt
git commit -m "feat(cli): add the operator API client and key reader" -m "Refs #611"
```

---

### Task 8: The `whoami` command (ndopify-cli)

**Files:**
- Create: `.../cli/WhoAmI.kt`
- Modify: `.../cli/Main.kt`
- Test: `.../cli/WhoAmITest.kt` (and add `MainTest` cases)

**Interfaces:**
- Consumes: `ConfigReader`, `KeyReader`, `ApiClient`, the `WhoAmIResponse`.
- Produces: `object WhoAmI { fun json(response: WhoAmIResponse): String; fun pretty(response: WhoAmIResponse): String }`
  and `Main.run` dispatching `whoami [--pretty]`.

- [ ] **Step 1: Write the failing view and command tests**

```kotlin
class WhoAmITest {
    private val response = WhoAmIResponse(
        userId = 11, email = "admin@example.com", tenantId = 1, tenantName = "Ndopify",
        scope = "read-only", expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z")),
    )

    @Test fun `json - the contract keys in order`() {
        assertEquals(
            """{"userId":11,"email":"admin@example.com","tenantId":1,"tenantName":"Ndopify","scope":"read-only","expiresAt":${response.expiresAt.time}}""",
            WhoAmI.json(response),
        )
    }

    @Test fun `pretty - one line per fact, no colour`() {
        assertEquals(
            "user: admin@example.com (11)\ntenant: Ndopify (1)\nscope: read-only\nkey expires: 2027-03-06T10:00:00Z",
            WhoAmI.pretty(response),
        )
    }
}
```

`MainTest` additions with a `FakeTransport` (exchange returns an `AuthenticateResponse`, `/me` returns the fixture)
and a sentinel key `ndk_1.${"A".repeat(43)}`:
- `whoami` → the JSON on stdout, empty stderr, exit 0, neither the key nor the token in either stream;
- `whoami --pretty` → the four lines;
- a missing/invalid key → one line, exit 1, the key not echoed;
- an exchange error (`API_KEY_EXPIRED`) → `ndopify: the API key has expired`, exit 1, empty stdout.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=WhoAmITest,MainTest`
Expected: FAIL — `whoami` is an unknown option.

- [ ] **Step 3: Implement the view and dispatch**

`WhoAmI.json` uses the `jacksonObjectMapper` on the response (the DTO's field order is the contract);
`WhoAmI.pretty` formats the instant with `DateTimeFormatter.ISO_INSTANT.format(response.expiresAt.toInstant())`.
`Main.run`:
1. `ConfigReader.read(environment)`; invalid → `ndopify: <message>`, 1.
2. `KeyReader.read(environment)`; invalid → the one line, 1.
3. `ApiClient(config.serverUrl, transport).exchange(key.value, key.tenantId)` → token; then `.whoAmI(token)`.
4. Print `WhoAmI.json/pretty` with `println`, return 0.
Catch `ApiCallException` and map its code to the message (the table in the plan's Global Constraints/Review Focus:
`API_KEY_EXPIRED` → "the API key has expired", `API_KEY_REVOKED` → "the API key has been revoked",
`API_KEY_INVALID` → "the API key is not valid for this server (check the environment)", `API_KEY_TENANT_MISMATCH` →
"the API key belongs to another tenant", `API_KEY_USER_INVALID` → "the key's user is no longer a member of the tenant",
`API_KEY_USER_NOT_ADMIN` → "the key's user is no longer an admin", `API_KEY_SESSION_REQUIRED` → "this command needs an
API key", others → "the server refused the request: <code>"); catch `UnreachableException` → `could not reach
<serverUrl>: <cause>`; never echo the key. Catch no `Throwable` that would print a stack trace.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=WhoAmITest,MainTest`
Expected: PASS (the #610 `MainTest` cases still pass).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/WhoAmI.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/WhoAmITest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): add the whoami command" -m "Refs #611"
```

---

### Task 9: The `key mint`, `key list` and `key revoke` commands (ndopify-cli)

**Files:**
- Create: `.../cli/KeyCommands.kt`
- Modify: `.../cli/Main.kt`
- Test: `.../cli/KeyCommandsTest.kt` (and `MainTest` cases)

**Interfaces:**
- Consumes: `ConfigReader`, `TenantResolver`, `PasswordReader`, `ApiClient`, the key DTOs.
- Produces: `object KeyCommands { fun mintJson(response: CreateApiKeyResponse): String; fun mintPretty(...); fun listJson(...); fun listPretty(...); fun revokeJson(...); fun revokePretty(...) }` and the `key` dispatch in `Main`.

- [ ] **Step 1: Write the failing command tests**

`MainTest` with a `FakeTransport` that records requests and a `PasswordReader { "p@ss" }`:
- `key mint --tenant 1 --email admin@example.com --label laptop` → a POST to `/v1/auth` with the password in the body
  and no password in the URL; a POST to `/v1/api-keys` with the Bearer; stdout is the `CreateApiKeyResponse` JSON
  (the `apiKey` present, once); stderr empty; exit 0; the password does not appear in stdout or stderr.
- `key list --tenant ndopify.com --email ...` → the tenants GET, the sign-in, the list; the domain resolves to 2; the
  JSON `{"apiKeys":[…]}`; no secret.
- `key revoke 4 --tenant 1 --email ...` → the POST `/v1/api-keys/4/revoke`; the JSON; no secret.
- `--password p@ss` → `ndopify: unknown option: --password p@ss`, exit 1 (no request made).
- a `PasswordReader { null }` → `ndopify: missing admin password: enter it at the prompt or pipe it on standard input`,
  exit 1, no request made.
- a sign-in error (`AUTH_INVALID_CREDENTIALS`) → `ndopify: invalid email or password`, exit 1.
- missing `--tenant`/`--email`/`--label`/the revoke id → one line, exit 1.
- the minted key value appears only in the mint output; a list/revoke run with the sentinel key in the environment does
  not print it (the key commands never read `NDOPIFY_API_KEY`).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=KeyCommandsTest,MainTest`
Expected: FAIL — `key` is an unknown option.

- [ ] **Step 3: Implement the flags, views and commands**

Parse `key <mint|list|revoke>` with a small hand-written flag parser (no CLI framework, KISS-1): `--tenant <value>`,
`--email <value>`, `--label <value>` (mint only), `--pretty`; a `revoke` needs a numeric positional id; duplicate or
unknown flags are one usage line and exit 1. Messages: `missing --tenant: the tenant id or domain name`,
`missing --email: the admin e-mail`, `missing --label: a name for the key`, `missing key id: the key's numeric id`,
`invalid key id: <value>`.

Each key command:
1. `ConfigReader.read` for the server URL.
2. `TenantResolver(ApiClient(...)).resolve(flags["tenant"])`.
3. `val password = passwords.read() ?: return fail("missing admin password: …")`.
4. `val token = client.signIn(tenantId, email, password)` (the password never leaves this call).
5. The operation: `client.mint(token, label)`, `client.keys(token)`, `client.revoke(token, id)`.
6. Print the JSON (the DTO serialized in its field order) or the pretty form; the mint's pretty form prints the
   `apiKey` on its own line, and nothing else prints a secret.

The views' pretty forms:
```text
# mint
key #4 laptop
tenant: Ndopify (1)
scope: read-only
state: active
expires: 2027-03-06T10:00:00Z
api key: ndk_1.XXXX
# list
#4 laptop · active · expires 2027-03-06T10:00:00Z
#5 desktop · revoked · expires 2027-06-01T10:00:00Z
# revoke
key #4 laptop
state: revoked
```
(One line per key for the list; `no keys` for an empty list.)

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=KeyCommandsTest,MainTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/KeyCommands.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/KeyCommandsTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): mint, list and revoke operator keys" -m "Refs #611"
```

---

### Task 10: Documentation, the dto release and the full verification

**Files:**
- Modify: `modules/ndopify-cli/README.md`, `modules/ndopify-cli/CLAUDE.md`
- Modify: `pom.xml` (the `ndopify-dto.version` bump after the release)

**Interfaces:**
- Consumes: everything above.
- Produces: the documented commands and the released contract.

- [ ] **Step 1: Update the CLI README**

Add a *Key commands* section: `ndopify whoami [--pretty]`, `ndopify key mint --tenant <id|domain> --email <admin-email>
--label <name> [--pretty]`, `ndopify key list …`, `ndopify key revoke <id> …`; the one-time hidden password prompt and
the piped-stdin fallback; the configuration (`NDOPIFY_SERVER_URL`, `NDOPIFY_API_KEY`); the key string's shape
`ndk_<tenantId>.<secret>`; the JSON keys of `whoami`, mint, list and revoke; the one-line errors and exit codes. State
that the key is shown once and should come from a secret manager, and that the key commands never take a password on
the command line.

- [ ] **Step 2: Update the CLI `CLAUDE.md`**

Add the rules a future change could break: the data commands never prompt or read stdin; only `key mint|list|revoke`
read the admin password (hidden prompt or one piped line), never a flag, never logged; `NDOPIFY_API_KEY` is read only
by `whoami`, never printed, and the mint's `apiKey` is the one exception; `--tenant` is an id or a domain resolved
through the public tenant list; every HTTP call sets connect and request timeouts; the JSON names/order and the
one-line error form are the contract. Keep it under 16,000 B.

- [ ] **Step 3: Release `ndopify-dto` and pin the version**

Follow the developer workflow §4: cherry-pick the dto commit on a throwaway worktree of `origin/main`, push it, wait
for `ndopify-dto-main.yml` to release and tag `ndopify-dto-<version>`, then, on the story branch, merge `main`, set
`<ndopify-dto.version>` in `pom.xml` to the released version, and commit `fix dependencies: ndopify-dto <version>`.
Never leave a `-SNAPSHOT` in the pushed `pom.xml`.

- [ ] **Step 4: Verify the full tree**

```bash
mvn -q -s settings.xml --non-recursive install
cd modules/ndopify-dto && mvn -s ../../settings.xml package
cd ../ndopify-server && mvn -s ../../settings.xml verify
cd ../ndopify-cli && mvn -s ../../settings.xml verify
cd ../.. && python3 .github/tools/check_agents.py
wc -c modules/ndopify-server/CLAUDE.md modules/ndopify-cli/CLAUDE.md CLAUDE.md
```

Expected: every build green (the server needs MySQL 8 with the `root` user and no password); `check_agents.py` prints no
finding; `modules/ndopify-server/CLAUDE.md` ≤ 16,000 B (unchanged), the CLI `CLAUDE.md` ≤ 16,000 B, the root
`CLAUDE.md` ≤ 12,000 B. Run the server's whole suite, not only the new tests, before the push.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/README.md modules/ndopify-cli/CLAUDE.md
git commit -m "docs(cli): document the key and whoami commands" -m "Refs #611"
# after the release and the merge:
git add pom.xml
git commit -m "fix dependencies: ndopify-dto <version>" -m "Refs #611"
```

---

## Self-review

- **Spec coverage:** AC-1/2 → Tasks 1, 4; AC-3/4 → Task 4; AC-5/6/7 → Tasks 5, 8; AC-8 → Task 6; AC-9 → Tasks 1, 4, 5, 7–9; AC-10 → Task 3 and the endpoint tests; AC-11/12 → Tasks 7, 9; AC-13 → Tasks 4, 5 (mint+revoke then a failed exchange); AC-14 → Task 8's `MainTest` regressions; AC-15 → Task 10.
- **Type consistency:** `ApiKeySecret.Parsed`, `ApiKey`, `ApiKeyState`, `WhoAmIResponse`, `SearchApiKeyResponse`, `CreateApiKeyResponse` are the same names in the tasks that produce and consume them; `ApiKeyAccessLogService.record/recordDenied/purgeOlderThan` are used with the same signatures in Tasks 3–6.
- **Review Focus:** each line has a test — the secret hash and the no-echo assertions (Tasks 4, 5, 7–9), the non-renewable claim (Task 5) and the refresh refusal (Task 6), the guard (Task 6), the tenant mismatch (Task 5), the `--password` refusal (Task 9), the release/version check (Task 10), the access-log reasons and the purge (Tasks 3–5), the clock/state (Tasks 2–5), the resolver (Task 7).
- **Proportion:** the plan names the interfaces, the exact error codes, the messages and the tests; the bodies are left to the implementer except where the algorithm (the key parse/hash, the guard, the exchange checks) is the contract.
- **Open decisions recorded:** own keys only, 90-day server property, access-log table + purge, `read-only` only, non-renewable session, the guard now and the excluded reads in #612, dto dependency in the CLI, API-millis JSON with ISO pretty dates, and the admin password prompt/stdin (from the product owner's answers).
