# Provision an operator admin account in LOCAL and TEST — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Seed one bootstrap `admin@ndopify.com` admin (password `admin`) in tenant 1 for the LOCAL and TEST environments, never in PROD, so the operator CLI can sign in and mint its read-only key.

**Architecture:** A new shared Flyway seed location, `db/migration/seed/`, holds one idempotent SQL migration that creates the user, its tenant-1 membership, its BCrypt password factor, its `admin-console` access and its `admin` role. `application.yml` (LOCAL) and `application-test.yml` (TEST) load that location; `application-prod.yml` keeps the `common` and `local` locations PROD already applies and excludes only the seed. An endpoint test signs in and mints a key through the real API, and a configuration test pins the three profile location sets.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven, Spring Boot 4, Flyway, MySQL 8+, JUnit 5 with `kotlin.test`, `TestRestTemplate`.

**Spec:** [Story #623](https://github.com/wutsi/ndopify-mono/issues/623) · [PRD-002 — Operator investigation CLI](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md) · [the key slice plan](611-server-cli-mint-a-revocable-read-only-key-and-verify-it.md)

## Global Constraints

- **Seed location per profile:** the three values are the contract, and a test pins them.
  - `application.yml` (LOCAL default):
    `classpath:db/migration/common,classpath:db/migration/local,classpath:db/migration/seed`
  - `application-test.yml` (TEST):
    `classpath:db/migration/common,classpath:db/migration/test,classpath:db/migration/seed`
  - `application-prod.yml` (PROD): `classpath:db/migration/common,classpath:db/migration/local` — the seed location
    excluded, the already-applied `local/` migrations kept (OPS-19).
- **The account:** `T_USER` `admin@ndopify.com`; `T_MEMBERSHIP` of tenant 1 with no party; one `T_AUTH_FACTOR`
  (`PASSWORD`) whose `data` is a BCrypt strength-10 hash of `admin`,
  `$2a$10$iXHhR6st8AI21vXU4trWae9Tdupuw6i9ni1H9UhHyXTzqiPIYW4uq` (verified: matches `admin`, not another secret, with
  Spring Security 7.0 and 7.1); one `T_USER_APPLICATION` for the `admin-console` application; one
  `T_USER_APPLICATION_ROLE` for that application's `admin` role. Roles are read from `T_APPLICATION.code` and
  `T_ROLE.code`, never hard-coded ids (DRY-1, AUTH-3).
- **One forward migration:** create `db/migration/seed/V40_1__operator-admin.sql`; never edit an applied migration
  (DATA-2). `common/` ends at `V40_0`, so `40.1` is free and sorts before a future `41.0`; keep that version and
  file name — they are the contract.
- **Idempotent inserts:** every statement is `INSERT … SELECT … WHERE NOT EXISTS`, so applying the seed to a database
  that already holds the account creates no duplicate and never overwrites the stored hash. This is what lets a
  password rotated after the operator's key exists survive a later re-application of the seed (story AC-6).
- **No startup job:** the account is versioned seed data applied once by Flyway, never a `@Component`,
  `ApplicationRunner` or `@PostConstruct`. A job would reset a rotated password on the next deploy.
- **Never in production:** the seed file lives only under `db/migration/seed/`. `application.yml` is the base of every
  profile, so PROD's explicit `common,local` value is what keeps the seed out; never drop `local` from it (PROD has
  already applied those migrations), and do not rely on the file's directory name alone.
- **Deliberate deviation — TRUST-5:** the TEST-only bootstrap password `admin` is committed because the story fixes it
  and the account grants only LOCAL/TEST. Only its BCrypt hash reaches the database; no production secret is in the
  diff; the operator rotates it in TEST once their key exists (PRD-002 §8).
- **No secret in logs:** nothing logs the password, the hash or the seed's rows (SEC-4).
- **Synthetic data only:** the account and the test fixture are synthetic; no production data is copied (PRIV-19).
- **Docs stay in budget:** the module `CLAUDE.md` is 15,985 B today and its budget is 16,000 B. The replacement below
  is byte-neutral; verify with `wc -c` and `python3 .github/tools/check_agents.py` (DOC-3, DOC-7).
- **Tests:** `kotlin.test` assertions; endpoint tests go through the HTTP API, not the services (TDD-2, TDD-3).
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `DRY-1`, `KISS-1`, `TDD-1`, `TDD-2`, `TDD-3`, `YAGNI-1`,
  `DOC-3`, `DOC-7`, `BIND-1`, `DATA-1`, `DATA-2`, `DATA-3`, `DATA-8`, `AUTH-1`, `AUTH-2`, `AUTH-3`, `AUTH-5`,
  `TEN-2`, `SEC-4`, `OPS-19`, `PRIV-19`.
- **Verification:** `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest='OperatorAdminSeedEndpointTest,OperatorAdminSeedConfigurationTest'`,
  then `mvn -q -s ../../settings.xml verify` (needs local MySQL 8 with `root` and no password), then
  `python3 .github/tools/check_agents.py` and `wc -c modules/ndopify-server/CLAUDE.md` (≤ 16,000).

## Review Focus

- **The seed reaching PROD.** `application.yml` is inherited by the PROD profile; a missing or partial
  `application-prod.yml` override, or a file mistakenly placed under `common/` or `local/`, provisions the account in
  production. Step 2's configuration test pins the exact three location sets, and PROD's set must keep `local/`.
- **A hash that does not verify `admin`.** A hand-typed BCrypt string, a different strength, or a `$2y$`/`$2b$` value
  an older encoder rejects leaves the operator unable to sign in. Step 1's test pins the right password (200) and a
  wrong one (409 `AUTH_INVALID_CREDENTIALS`), run in Step 7.
- **An incomplete account.** A missing membership, `admin-console` access or `admin` role makes the sign-in 409/403 or
  the mint 403. Step 1's token assertions pin tenant 1, `admin-console`, `["admin"]` and the mint's `ndk_1.…` key.
- **A migration-version collision or an edited migration.** `V40_1` must be a new file and must not reuse a version a
  later schema change takes; check the highest version under `common/` before creating it.
- **A startup job or a re-seed resetting a rotated password.** The seed must stay a one-time migration with
  idempotent inserts; Step 1's re-application test rotates the hash, re-applies the seed and proves the hash is
  unchanged and `admin` no longer signs in.
- **The module doc budget.** The `Database Migrations` replacement is byte-neutral; a reformat or an extra line
  breaks the 16,000 B gate. Step 8 checks the byte count.

---

## File Structure

**Create — ndopify-server**
- `modules/ndopify-server/src/main/resources/db/migration/seed/V40_1__operator-admin.sql` — the bootstrap account.
- `modules/ndopify-server/src/test/resources/db/test/security/OperatorAdminSeed.sql` — the tenant 1 and `admin` role
  the seed needs after `clean.sql`.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/OperatorAdminSeedEndpointTest.kt`
  — the API proof.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OperatorAdminSeedConfigurationTest.kt` — the
  environment-location proof.

**Modify — ndopify-server**
- `src/main/resources/application.yml`, `application-test.yml`, `application-prod.yml` — the Flyway locations.
- `CLAUDE.md` — the *Database Migrations* convention.
- `README.md` — the *Environment Setup* bootstrap-account line.

---

### Task 1: Provision and pin the bootstrap admin (ndopify-server)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/seed/V40_1__operator-admin.sql`
- Create: `modules/ndopify-server/src/test/resources/db/test/security/OperatorAdminSeed.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/OperatorAdminSeedEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OperatorAdminSeedConfigurationTest.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml:54`, `application-test.yml:19`,
  `application-prod.yml` (the `spring.flyway` block)
- Modify: `modules/ndopify-server/CLAUDE.md:205-212`, `modules/ndopify-server/README.md` (*Environment Setup*)

**Interfaces:**
- Consumes: `POST /v1/auth` (`AuthenticateRequest`, `AuthenticateResponse`, `ApplicationCode.ADMIN_CONSOLE`,
  `AuthType.PASSWORD`), `POST /v1/api-keys` (`CreateApiKeyRequest`, `CreateApiKeyResponse`, `ApiKeyScope.READ_ONLY`),
  `AccessTokenService.decode`, `UserService.findById`, `AuthorizationAwareEndpointIntegrationTest`, `JdbcTemplate`,
  `YamlPropertySourceLoader`.
- Produces: the seeded `admin@ndopify.com` account, loaded from `db/migration/seed/` in LOCAL and TEST only.

- [ ] **Step 1: Write the failing endpoint test**

Create `src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/OperatorAdminSeedEndpointTest.kt`. It signs in
anonymously as the CLI does, then mints with the returned token; the last method rotates the stored hash, applies the
seed a second time through `ScriptUtils`, and proves the hash is left alone.

```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.UserService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.springframework.test.context.jdbc.Sql
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/security/OperatorAdminSeed.sql",
        "/db/migration/seed/V40_1__operator-admin.sql",
    ],
)
class OperatorAdminSeedEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService
    @Autowired private lateinit var userService: UserService
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var dataSource: DataSource

    private fun request(secret: String) = AuthenticateRequest(
        email = "admin@ndopify.com",
        applicationCode = ApplicationCode.ADMIN_CONSOLE,
        authType = AuthType.PASSWORD,
        secret = secret,
    )

    /** Anonymous, as the CLI signs in. */
    private fun signIn(secret: String = "admin"): ResponseEntity<AuthenticateResponse> {
        anonymousUser = true
        return try {
            rest.postForEntity("/v1/auth", request(secret), AuthenticateResponse::class.java)
        } finally {
            anonymousUser = false
        }
    }

    private fun userId(): Long =
        jdbc.queryForObject("SELECT id FROM T_USER WHERE email = 'admin@ndopify.com'", Long::class.java)!!

    @Test
    fun `the seeded admin signs in`() {
        val response = signIn()

        assertEquals(HttpStatus.OK, response.statusCode)
        val principal = tokenService.decode(response.body!!.accessToken)
        assertEquals("admin@ndopify.com", userService.findById(principal.getUserId()).email)
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(ApplicationCode.ADMIN_CONSOLE, principal.getApplication())
        assertEquals(listOf(RoleCode.ADMIN), principal.getRoles().toList())
        assertNull(principal.getPartyId())
    }

    @Test
    fun `the seeded admin mints a read-only key`() {
        val token = signIn().body!!.accessToken

        val response = `as`(token) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "operator", scope = ApiKeyScope.READ_ONLY),
                CreateApiKeyResponse::class.java,
            )
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(1L, response.body!!.key.tenantId)
        assertTrue(response.body!!.apiKey.matches(Regex("""ndk_1\.[A-Za-z0-9_-]{43}""")))
    }

    @Test
    fun `another password is refused`() {
        anonymousUser = true
        val response = try {
            rest.postForEntity("/v1/auth", request("wrong"), ErrorResponse::class.java)
        } finally {
            anonymousUser = false
        }

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    }

    @Test
    fun `re-applying the seed keeps one account and the rotated password`() {
        val adminId = userId()
        jdbc.update("UPDATE T_AUTH_FACTOR SET data = 'rotated' WHERE user_id = ? AND auth_type = 'PASSWORD'", adminId)

        dataSource.connection.use { connection ->
            ScriptUtils.executeSqlScript(connection, ClassPathResource("db/migration/seed/V40_1__operator-admin.sql"))
        }

        assertEquals(
            1,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_USER WHERE email = 'admin@ndopify.com'", Int::class.java),
        )
        assertEquals(
            "rotated",
            jdbc.queryForObject(
                "SELECT data FROM T_AUTH_FACTOR WHERE user_id = ? AND auth_type = 'PASSWORD'",
                String::class.java,
                adminId,
            ),
        )
        // The seed did not restore the bootstrap password: the rotated hash stays, and `admin` no longer matches it
        anonymousUser = true
        val refused = try {
            rest.postForEntity("/v1/auth", request("admin"), ErrorResponse::class.java)
        } finally {
            anonymousUser = false
        }
        assertEquals(HttpStatus.CONFLICT, refused.statusCode)
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, refused.body?.error?.code)
    }
}
```

- [ ] **Step 2: Write the failing configuration test**

Create `src/test/kotlin/com/wutsi/ndopify/config/OperatorAdminSeedConfigurationTest.kt`, in the style of
`TestProfileConfigurationTest`: it pins the exact `spring.flyway.locations` of the three profiles, so PROD can never
inherit the seed location.

```kotlin
package com.wutsi.ndopify.config

import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.io.ClassPathResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** #623 loads the operator admin seed in LOCAL and TEST only: PROD never loads the seed location. */
class OperatorAdminSeedConfigurationTest {
    private val loader = YamlPropertySourceLoader()

    private fun locations(file: String): String =
        loader.load(file, ClassPathResource(file)).single()
            .getProperty("spring.flyway.locations")
            .toString()

    @Test
    fun `LOCAL loads common, local and the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/local,classpath:db/migration/seed",
        locations("application.yml"),
    )

    @Test
    fun `TEST loads common, test and the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/test,classpath:db/migration/seed",
        locations("application-test.yml"),
    )

    @Test
    fun `PROD loads common and local, never the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/local",
        locations("application-prod.yml"),
    )
}
```

- [ ] **Step 3: Run both tests and verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest='OperatorAdminSeedEndpointTest,OperatorAdminSeedConfigurationTest'`
Expected: FAIL — the endpoint test's `@Sql` cannot find the seed or fixture, and the configuration test's location
assertions do not match.

- [ ] **Step 4: Add the test fixture**

Create `src/test/resources/db/test/security/OperatorAdminSeed.sql` — what `clean.sql` removes and the seed needs:
tenant 1 and the `admin` role of `admin-console` (`T_APPLICATION` survives `clean.sql`):

```sql
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_ROLE(application_id, code)
SELECT id, 'admin' FROM T_APPLICATION WHERE code = 'admin-console';
```

- [ ] **Step 5: Create the seed migration**

Create `src/main/resources/db/migration/seed/V40_1__operator-admin.sql`. The hash is BCrypt(10) of `admin`, generated
with the module's `PasswordEncryptor` encoder; do not regenerate it, and never write the plaintext there.

```sql
-- #623: the operator's bootstrap admin in LOCAL and TEST only. This location is loaded by application.yml (LOCAL) and
-- application-test.yml (TEST), never by application-prod.yml. The password is the TEST-only `admin`; rotate it in
-- TEST once the operator's key exists. Every insert is a no-op when the row exists, so a rotated password survives.
INSERT INTO T_USER (email)
SELECT 'admin@ndopify.com'
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'admin@ndopify.com');

INSERT INTO T_MEMBERSHIP (tenant_id, user_id)
SELECT 1, u.id
FROM T_USER u
WHERE u.email = 'admin@ndopify.com'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_AUTH_FACTOR (user_id, auth_type, data)
SELECT u.id, 'PASSWORD', '$2a$10$iXHhR6st8AI21vXU4trWae9Tdupuw6i9ni1H9UhHyXTzqiPIYW4uq'
FROM T_USER u
WHERE u.email = 'admin@ndopify.com'
  AND NOT EXISTS (SELECT 1 FROM T_AUTH_FACTOR f WHERE f.user_id = u.id AND f.auth_type = 'PASSWORD');

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'admin-console'
WHERE u.email = 'admin@ndopify.com' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id);

INSERT INTO T_USER_APPLICATION_ROLE (user_application_id, role_id)
SELECT ua.id, r.id
FROM T_USER_APPLICATION ua
JOIN T_MEMBERSHIP m ON m.id = ua.membership_id
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.id = ua.application_id
JOIN T_ROLE r ON r.application_id = a.id AND r.code = 'admin'
WHERE u.email = 'admin@ndopify.com' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION_ROLE x WHERE x.user_application_id = ua.id AND x.role_id = r.id);
```

- [ ] **Step 6: Load the seed in LOCAL and TEST, and never in PROD**

In `application.yml`, line 54:

```yaml
        locations: "classpath:db/migration/common,classpath:db/migration/local,classpath:db/migration/seed"
```

In `application-test.yml`, line 19:

```yaml
        locations: "classpath:db/migration/common,classpath:db/migration/test,classpath:db/migration/seed"
```

In `application-prod.yml`, the `spring.flyway` block becomes:

```yaml
    flyway:
        clean-disabled: true
        locations: "classpath:db/migration/common,classpath:db/migration/local"
```

`application.yml` is inherited by PROD, so this explicit value is the exclusion: it drops only `seed/`, while keeping
`local/`, whose migrations PROD has already applied (Flyway fails the next deploy with a migration applied but not
resolved if the location disappears). Do not leave PROD without it, and never reduce it to `common` alone.

- [ ] **Step 7: Run the tests and verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest='OperatorAdminSeedEndpointTest,OperatorAdminSeedConfigurationTest'`
Expected: PASS — the sign-in returns the admin token, the mint returns `ndk_1.…`, the wrong password is 409, the
seed applied twice keeps one account, and the three location sets match.

- [ ] **Step 8: Update the module docs**

In `modules/ndopify-server/CLAUDE.md`, replace the `Database Migrations` introduction and its first two bullets
(lines 207-210) with this exact text — it is byte-neutral, so the file stays at 15,985 B:

```text
Flyway, locations per profile YAML:

- `src/main/resources/db/migration/common/` — schema, `V{version}__{description}.sql`.
- `db/migration/local/` (default profile), `db/migration/test/` (`application-test.yml`) and `db/migration/seed/`
  (LOCAL and TEST) — seed data; `application-prod.yml` loads `common/`+`local/` only.
```

(The third bullet, *The test environment's database is deployed…*, stays unchanged.) In
`modules/ndopify-server/README.md` (*Environment Setup*), after the MySQL bullet, add:

```text
- The LOCAL and TEST databases seed the operator admin `admin@ndopify.com` with the bootstrap password `admin`; it is
  test-only, and the operator rotates the TEST password once their key exists (PRD-002).
```

Then run `python3 .github/tools/check_agents.py` (no finding) and `wc -c modules/ndopify-server/CLAUDE.md` (≤ 16,000).

- [ ] **Step 9: Verify the module and commit**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml verify`
Expected: PASS — ktlint, the whole suite and the coverage gate.

```bash
git add modules/ndopify-server/src/main/resources/db/migration/seed/V40_1__operator-admin.sql \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/resources/application-test.yml \
  modules/ndopify-server/src/main/resources/application-prod.yml \
  modules/ndopify-server/src/test/resources/db/test/security/OperatorAdminSeed.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/OperatorAdminSeedEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OperatorAdminSeedConfigurationTest.kt \
  modules/ndopify-server/CLAUDE.md \
  modules/ndopify-server/README.md
git commit -m "feat(server): provision the operator admin account in LOCAL and TEST" -m "Refs #623"
```

---

## Self-review

- **Spec coverage:** AC-1 and AC-3 → the sign-in and wrong-password tests; AC-2 → the mint test; AC-4 and AC-5 → the
  configuration test (TEST loads the seed; PROD loads `common` and `local`, never the seed); AC-6 → the
  double-application test.
- **Type consistency:** the test uses the existing `AuthenticateRequest`, `AuthenticateResponse`, `CreateApiKeyRequest`,
  `CreateApiKeyResponse`, `ApiKeyScope.READ_ONLY`, `ApplicationCode.ADMIN_CONSOLE`, `AuthType.PASSWORD` and
  `RoleCode.ADMIN`; no new type is introduced.
- **Review Focus:** each line has a check — the location test, the right/wrong-password tests, the token-claim and
  mint assertions, the new version and file name, the double-application test, and the byte-count command.
- **Proportion:** one SQL file, three YAML lines, two tests and two doc edits; the plan carries the exact values and
  leaves the trivial mechanics to the implementer.
- **Open decisions recorded:** the provisioning is a Flyway seed (not a startup job), the password rotation is an
  operational step, and PROD's explicit `common`+`local` location excludes only the shared seed here.
