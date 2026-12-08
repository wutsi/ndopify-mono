# Search and read every business entity — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let an operator search and read every business entity the API exposes — with the API's filters, an explicit page, JSON on standard output and an indented pretty form — while a key session cannot reach identity documents, document content or signature evidence and every read leaves one content-free access-log line.

**Architecture:** `ndopify-cli` gains an entity/filter registry, `search`/`get` commands, two `ApiClient` GETs and the dispatch that exchanges the key once per run. `ndopify-server` gains two servlet filters after #611's read-only guard: one refuses the excluded read paths for the `read-only` scope (`API_KEY_READ_EXCLUDED`), the next caches the response of a key-session GET, writes one `api_key_action=read` KV line (entity, filters, result count, outcome, ids) and copies the body back. The contract read keeps its record for a key session but drops the two document URLs and each party's signing IP / user agent. The shared `ndopify-dto` gets the one new error code and is released before the server builds against it.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven, Spring Boot 4 (`OncePerRequestFilter`, `ContentCachingResponseWrapper`, `PathPatternRequestMatcher`, Jackson), Hibernate multi-tenancy, Flyway (unchanged), `kotlin.test`; the CLI is plain Kotlin/JVM with the JDK `HttpClient` and Jackson, no Spring context.

**Spec:** [Story #612](https://github.com/wutsi/ndopify-mono/issues/612) · [PRD-002](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md) · [the key slice plan](611-server-cli-mint-a-revocable-read-only-key-and-verify-it.md) · [the CLI slice plan](610-cli-install-the-operator-cli-and-check-its-configuration.md)

## Global Constraints

- **The session is the key's.** Every read runs as the `admin-console` admin session exchanged from the key (#611): `scope = read-only`, the user's current roles, the key's tenant. The existing per-domain access services keep deciding what a record returns; this slice adds only the excluded-read rule and the audit line. Never a hand-written tenant predicate — the tenant comes from the verified token and Hibernate's `@TenantId` (AUTH-2, AUTH-3, TEN-1, TEN-2, TEN-4).
- **Excluded reads are refused, fail-closed.** A key session's GET — `GET` or `HEAD` — on `/v1/kyc/**`, `/v1/identifications/**`, `/v1/payment-methods/**`, `/v1/mandates/{id}/documents`, `/v1/mandates/{id}/documents/**` or `/v1/mandate-documents/**` answers 403 `API_KEY_READ_EXCLUDED` before the endpoint runs, and its denial is logged. A normal `admin-console` token without the scope is unaffected (AUTH-1, AUTH-2, PRIV-4, PRIV-6).
- **A contract read keeps the record, not its evidence.** For a key session, `contentUrl`, `signedContentUrl`, and each `ContractParty`'s `ipAddress` and `userAgent` are null; every other field is unchanged. An offer's `documents` (type, title, extracted figures) stay: they are the offer's business data and the DTO carries no page, path or URL. KYC status, names and contact fields the admin already reads stay (PRIV-2, PRIV-4, PRIV-8).
- **One access line per read, without content.** `api_key_action=read`, `api_key_id`, `user_id`, `tenant_id`, `entity`, `filter_<name>` for each request query parameter, `result_count`, `api_key_outcome` (`success`/`denied`) and `api_key_reason` = the denial's error code. A search logs the number of rows returned, a get logs 1 on a record and 0 on a denial. Never the response body, a record field, the access token or the key; a denial's line is written before the error response. A key session's `/v1/api-keys/**` read (`whoami`) keeps #611's own line and is not logged twice. Retention is the log drain's 12 months; there is no access table and no query API (SEC-4, OPS-14, OPS-18, PRIV-3, PRIV-8, PRIV-13).
- **CLI grammar:** `search <entity> --limit <n> [--offset <n>] [--<filter> <value>]… [--pretty]` and `get <entity> <id> [--pretty]`. `--limit` is mandatory and must be 1..100 (the server's `OffsetLimitPageRequest.MAX_LIMIT`); `--offset` defaults to 0 and must be ≥ 0. A filter flag is the API's kebab-case query name; a list filter repeats; a scalar filter repeats only as an error. An unknown entity, a read the entity does not offer, an unknown filter or a malformed page stops before any call with exactly one `ndopify: …` line on standard error, empty standard output and exit 1 (SEC-1, SEC-5, API-1, API-7, KISS-1).
- **Output:** the default prints the API's response body verbatim — compact JSON, the API's names and values; `--pretty` indents the same JSON (two spaces, `JsonNode.toPrettyString()`) and changes no value. No per-entity renderer, no colour, no pager, no prompt. Both commands read `NDOPIFY_API_KEY`; the key and the access token never reach standard output, standard error, a URL or a log line (API-1, API-3, SEC-4, TRUST-5).
- **HTTP:** every CLI call keeps #611's explicit connect (10 s) and request (30 s) timeouts; a non-2xx is the existing `ApiCallException`, an unreachable server the existing `UnreachableException` (OPS-1).
- **Shared contract:** `API_KEY_READ_EXCLUDED` lives in `ndopify-dto` and is released before `ndopify-server` builds against it; bump `ndopify-dto.version` after the release, never a `-SNAPSHOT` in a pushed `pom.xml` (API-3, API-4, API-5, DRY-4).
- **Tests:** `kotlin.test` assertions; synthetic fixtures only; endpoint tests against MySQL through `TestRestTemplate`; the filter and parser tests are plain unit tests; no network outside localhost (TDD-1, TDD-2, TDD-3, PRIV-19).
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `DRY-1`, `DRY-4`, `KISS-1`, `KISS-5`, `TDD-1`, `TDD-2`, `TDD-3`, `YAGNI-1`, `DOC-2`, `DOC-3`, `DOC-7`, `BIND-1`, `API-1`, `API-2`, `API-3`, `API-4`, `API-5`, `API-7`, `API-8`, `AUTH-1`, `AUTH-2`, `AUTH-3`, `AUTH-4`, `AUTH-7`, `TEN-1`, `TEN-2`, `TEN-4`, `TEN-6`, `SEC-1`, `SEC-4`, `SEC-5`, `TRUST-3`, `TRUST-5`, `OPS-1`, `OPS-14`, `OPS-18`, `OPS-19`, `PRIV-2`, `PRIV-3`, `PRIV-8`, `PRIV-13`, `PRIV-19`.
- **Verification:** `mvn -q -s settings.xml --non-recursive install` at the root; `cd modules/ndopify-dto && mvn -s ../../settings.xml package`; `cd modules/ndopify-server && mvn -s ../../settings.xml verify` (local MySQL 8, `root` with no password); `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`; `python3 .github/tools/check_agents.py`; `wc -c CLAUDE.md modules/ndopify-cli/CLAUDE.md modules/ndopify-server/CLAUDE.md`. `ndopify-server/CLAUDE.md` is 15,985 B of its 16,000 B budget: do not add to it; the read rules live in KDoc, tests and this plan. The CLI `CLAUDE.md` stays within 16,000 B, the root within 12,000 B.

## Review Focus

- **The exclusion failing open.** A typo in a path pattern, or a pattern that misses an endpoint's base path (`/v1/mandates/{id}/documents` without `/**`), leaves identity or document reads reachable. Task 3 tests the base path and a subpath of every excluded endpoint, and Task 6 proves the wired refusal end to end.
- **Evidence and document content escaping through an entity read.** A contract read carries its document URLs and the signer's IP / user agent today, and an offer carries extracted document figures. Task 5 redacts the contract's four fields for the scope and pins them; an offer's figures are recorded as offer data, not document content.
- **The audit line carrying content, or not existing.** A line built from `parameterMap` must never include the body, a record or the token; a denial must leave its line before the exception; a response wrapper must be copied back or the CLI receives an empty body. Tasks 2, 4 and 6 pin the line, the denial and the copied body.
- **The result count.** It must be the rows the search returned — the root response's array length — not the root object, a nested array, or the `total`; a get is 1 and a denial 0. Task 4 pins a search, a get, an empty search and a denial.
- **A filter silently dropped.** Spring binds query parameters and ignores an unknown one, so a CLI filter the server does not know would look successful and filter nothing. Task 7's registry refuses an unknown filter before the call; Task 8 sends exactly the registry's names.
- **The page widening.** A missing `--limit`, a 0, a non-integer or the server's 100-row cap bypassed would turn an investigation into an export. Tasks 7 and 9 refuse a bad page before any request; the server already caps at 100.
- **Filter ordering.** A filter added before `JwtAuthenticationFilter` sees no principal and either fails open or refuses every request; the three key-session filters must run in the order read-only guard → excluded reads → read audit. Task 6 pins the order in `SecurityConfiguration`.
- **A crash or a denied read with no outcome.** The audit filter must still record a failure and copy the body when the chain throws; Task 4 covers the exception path and the non-2xx path.
- **Tenant isolation.** A record id from tenant 2 must be 404, never a 403 that confirms it, and a search must return only the key's tenant. Task 6 runs a second-tenant fixture.
- **The CLI changing the API's values.** `--pretty` must not reorder, rename, round or re-format a value; the default must be the API's own body. Tasks 9 and 10 pin both and the non-JSON failure.
- **The DTO release order.** A server commit against an unreleased error code is red in CI; Task 1 releases `ndopify-dto` before Tasks 2–6 use the code.

---

## File Structure

**Create — ndopify-cli**
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Entity.kt` — the entity/filter registry and `MAX_LIMIT`.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Reads.kt` — `ReadParser` (flags → a `ReadRequest`) and `ReadViews` (compact/pretty rendering).
- Tests: `EntityTest.kt`, `ReadsTest.kt` under `src/test/kotlin/com/wutsi/ndopify/cli/`.

**Modify — ndopify-cli**
- `.../cli/ApiClient.kt` — `search(...)` and `get(...)`.
- `.../cli/Main.kt` — the `search`/`get` dispatch and their error mapping.
- `.../test/.../ApiClientTest.kt`, `MainTest.kt` — the new cases.
- `modules/ndopify-cli/README.md`, `modules/ndopify-cli/CLAUDE.md` — the commands, the entity table and the read rules.

**Create — ndopify-server**
- `.../security/server/servlet/ReadPath.kt` — the entity named by a read URI.
- `.../security/server/servlet/ExcludedReadFilter.kt` — the scope's excluded read paths.
- `.../security/server/servlet/ReadAccessLogFilter.kt` — the one read line, with its body cache.
- Tests: `.../security/server/servlet/ReadPathTest.kt`, `ExcludedReadFilterTest.kt`,
  `ReadAccessLogFilterTest.kt`; `.../security/server/endpoint/OperatorReadEndpointTest.kt`.

**Modify — ndopify-server**
- `.../security/server/service/ApiKeyLog.kt` — `READ`, `REASON_READ_EXCLUDED`, `read(...)`.
- `.../security/server/service/CallerService.kt` — `isReadOnly(principal)`.
- `.../contract/server/mapper/ContractMapper.kt` — the `redactEvidence` flag.
- `.../contract/server/endpoint/ContractEndpoints.kt` — pass the session's flag.
- `.../config/SecurityConfiguration.kt` — wire the two filters after #611's guard.
- Tests: `.../security/server/service/ApiKeyLogTest.kt`, `.../contract/server/endpoint/GetContractEndpointTest.kt`.

**Modify — ndopify-dto**
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` — `API_KEY_READ_EXCLUDED`.

---

### Task 1: The read-exclusion error code (ndopify-dto)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`
- Modify after the release: `pom.xml` (`<ndopify-dto.version>`)

**Interfaces:**
- Consumes: nothing.
- Produces: `ErrorCode.API_KEY_READ_EXCLUDED = "$PREFIX:api-key:read-excluded"`, used by Task 3's filter and Task 6's tests.

- [ ] **Step 1: Add the code**

In `ErrorCode`, immediately after `API_KEY_READ_ONLY`, add the one line above. Its meaning: a read outside the operator
key's scope (identity documents, payment methods, mandate documents). HTTP 403. It is additive (`API-3`).

- [ ] **Step 2: Compile the module**

Run: `cd modules/ndopify-dto && mvn -s ../../settings.xml package`
Expected: `BUILD SUCCESS` (the DTO has no tests).

- [ ] **Step 3: Commit — the dto commit touches only this module**

```bash
git add modules/ndopify-dto
git commit -m "feat(dto): add the excluded-read error code" -m "Refs #612"
```

- [ ] **Step 4: Release it before any task that uses it**

Follow the developer workflow §4: cherry-pick this commit on a throwaway worktree of `origin/main`, push it, wait for
`ndopify-dto-main.yml` to release and tag `ndopify-dto-<version>`, then, on the story branch, merge `main`, set
`<ndopify-dto.version>` in the root `pom.xml` to the released version and commit `fix dependencies: ndopify-dto
<version>`. Never leave a `-SNAPSHOT` in the pushed `pom.xml`. #611's release leaves the root at its released version;
this one is the next number (expected `0.0.137` unless another release lands first).

- [ ] **Step 5: Verify the property**

Run: `grep -n '<ndopify-dto.version>' pom.xml`
Expected: the released version just tagged, no `-SNAPSHOT`.

---

### Task 2: The read vocabulary (ndopify-server)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ReadPath.kt`
- Modify: `.../security/server/service/ApiKeyLog.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ReadPathTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyLogTest.kt`

**Interfaces:**
- Consumes: #611's `ApiKeyLog` (`KVLogger`, `success`, `denied`, `record`).
- Produces:
  - `object ReadPath { fun entity(uri: String): String }` — the first segment after `/v1/` (`/v1/mandates/5` →
    `mandates`), or `unknown` when the URI has none.
  - `ApiKeyLog.READ = "read"`, `ApiKeyLog.REASON_READ_EXCLUDED = "read_excluded"`.
  - `ApiKeyLog.read(entity: String, filters: Map<String, List<String>>, resultCount: Int, apiKeyId: Long? = null, userId: Long? = null, reason: String? = null)`.
  - The line's keys: `api_key_action`, `api_key_id`, `api_key_outcome`, `api_key_reason`, `entity`,
    `filter_<name>` (one pair per value), `result_count`, `tenant_id`, `user_id`.

- [ ] **Step 1: Write the failing tests**

`ReadPathTest`:
```kotlin
class ReadPathTest {
    @Test fun `entity - the first segment after v1`() {
        assertEquals("mandates", ReadPath.entity("/v1/mandates/5"))
        assertEquals("contracts", ReadPath.entity("/v1/contracts/c-1"))
        assertEquals("tenants", ReadPath.entity("/v1/tenants"))
    }

    @Test fun `entity - a path without an entity is unknown`() {
        assertEquals("unknown", ReadPath.entity("/v1"))
        assertEquals("unknown", ReadPath.entity("/"))
    }
}
```

Add to `ApiKeyLogTest`:
```kotlin
@Test
fun `read - the entity, filters, count, ids and tenant, never content`() {
    TenantContext.set(1)

    log.read(
        entity = "mandates",
        filters = linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5")),
        resultCount = 2,
        apiKeyId = 1,
        userId = 11,
    )

    assertEquals(
        "api_key_action=read api_key_id=1 api_key_outcome=success entity=mandates filter_limit=5 " +
            "filter_status=APPROVED result_count=2 tenant_id=1 user_id=11",
        capture(),
    )
}

@Test
fun `read denial - the reason is the rule`() {
    TenantContext.set(1)

    log.read("kyc", emptyMap(), 0, apiKeyId = 1, userId = 11, reason = ApiKeyLog.REASON_READ_EXCLUDED)

    assertEquals(
        "api_key_action=read api_key_id=1 api_key_outcome=denied api_key_reason=read_excluded entity=kyc " +
            "result_count=0 tenant_id=1 user_id=11",
        capture(),
    )
}
```

The line is sorted by `DefaultKVLogger`, so the expected string is the exact contract; it carries no body and no
record.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadPathTest,ApiKeyLogTest`
Expected: FAIL — `ReadPath` and `read` are unresolved.

- [ ] **Step 3: Implement**

`ReadPath`:
```kotlin
object ReadPath {
    fun entity(uri: String): String =
        uri.removePrefix("/v1/").substringBefore('/').takeIf { it.isNotBlank() && it != uri } ?: "unknown"
}
```
(The `it != uri` guard rejects a URI that did not start with `/v1/`; adjust if the prefix check reads clearer.)

`ApiKeyLog`: add the two constants and:
```kotlin
fun read(
    entity: String,
    filters: Map<String, List<String>>,
    resultCount: Int,
    apiKeyId: Long? = null,
    userId: Long? = null,
    reason: String? = null,
) {
    record(READ, if (reason == null) SUCCESS else DENIED, reason, apiKeyId, userId)
    logger.add("entity", entity)
    filters.forEach { (name, values) -> logger.add("filter_$name", values) }
    logger.add("result_count", resultCount.toLong())
    logger.add("tenant_id", TenantContext.get())
}
```
Keep `record` writing `api_key_action`/`api_key_outcome`/`api_key_reason`/`api_key_id`/`user_id` and flushing once
per call. The KDoc says: query filters only, never the body; the count is the rows the read returned.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadPathTest,ApiKeyLogTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ReadPath.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyLog.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ReadPathTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/ApiKeyLogTest.kt
git commit -m "feat(server): name the entity and trace an operator read" -m "Refs #612"
```

---

### Task 3: The excluded-read filter (ndopify-server)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ExcludedReadFilter.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ExcludedReadFilterTest.kt`

**Interfaces:**
- Consumes: `ApiKeyLog.read(...)`, `ReadPath.entity(...)`, `ErrorCode.API_KEY_READ_EXCLUDED`, #611's
  `ReadOnlyScopeFilter`.
- Produces: `class ExcludedReadFilter(exceptionResolver: HandlerExceptionResolver, log: ApiKeyLog) : OncePerRequestFilter`.
  It acts only on a request whose principal's `getScope() == ApiKeyScope.READ_ONLY` and whose method is `GET` or `HEAD`;
  it refuses a matching path with 403 `API_KEY_READ_EXCLUDED` through the resolver, after writing the denied read line.

- [ ] **Step 1: Write the failing filter test**

```kotlin
class ExcludedReadFilterTest {
    private val resolver = mock<HandlerExceptionResolver>()
    private val log = mock<ApiKeyLog>()
    private val filter = ExcludedReadFilter(resolver, log)
    private val key = JwtPrincipal(JWT.create()
        .withClaim(JwtPrincipal.CLAIM_USER_ID, 11)
        .withClaim(JwtPrincipal.CLAIM_TENANT_ID, 1)
        .withClaim(JwtPrincipal.CLAIM_SCOPE, ApiKeyScope.READ_ONLY)
        .withClaim(JwtPrincipal.CLAIM_API_KEY_ID, 1)
        .sign(Algorithm.HMAC256("secret")))
    private val admin = JwtPrincipal(JWT.create()
        .withClaim(JwtPrincipal.CLAIM_USER_ID, 11)
        .withClaim(JwtPrincipal.CLAIM_TENANT_ID, 1)
        .sign(Algorithm.HMAC256("secret")))

    @Test
    fun `every excluded endpoint is refused for a key session`() {
        val paths = listOf(
            "/v1/kyc/cases", "/v1/kyc/cases/1", "/v1/kyc/cases/images/1/url",
            "/v1/identifications", "/v1/identifications/1",
            "/v1/payment-methods", "/v1/payment-methods/1",
            "/v1/mandates/1/documents", "/v1/mandates/1/documents/2",
            "/v1/mandates/1/documents/2/pages/3/preview",
            "/v1/mandate-documents",
        )
        paths.forEach { path ->
            val request = MockHttpServletRequest("GET", path)
            val response = MockHttpServletResponse()
            var chained = false
            asCaller(key) { filter.doFilter(request, response) { _, _ -> chained = true } }

            assertFalse(chained, "not refused: $path")
            val captor = argumentCaptor<Exception>()
            verify(resolver).resolveException(any(), any(), any(), captor.capture())
            assertEquals(ErrorCode.API_KEY_READ_EXCLUDED, (captor.firstValue as ForbiddenException).error.code)
            verify(log).read(ReadPath.entity(path), emptyMap(), 0, apiKeyId = 1L, userId = 11L,
                reason = ApiKeyLog.REASON_READ_EXCLUDED)
        }
    }

    @Test
    fun `an allowed read and a normal admin token pass through`() {
        asCaller(key) {
            var chained = false
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates/1"), MockHttpServletResponse()) { _, _ -> chained = true }
            assertTrue(chained)
        }
        asCaller(admin) {
            var chained = false
            filter.doFilter(MockHttpServletRequest("GET", "/v1/kyc/cases"), MockHttpServletResponse()) { _, _ -> chained = true }
            assertTrue(chained)
        }
        verify(log, never()).read(any(), any(), any(), any(), any(), any())
    }

    private fun asCaller(principal: JwtPrincipal, block: () -> Unit) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(principal, null, emptyList())
        try { block() } finally { SecurityContextHolder.clearContext() }
    }
}
```
`JWT` is `com.auth0.jwt.JWT` (`java-jwt`, already on the server classpath). The production filter must not decode a
token itself; the test builds a real `JwtPrincipal` because `JwtPrincipal` is final for its getters.

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ExcludedReadFilterTest`
Expected: FAIL — `ExcludedReadFilter` is unresolved.

- [ ] **Step 3: Implement `ExcludedReadFilter`**

```kotlin
class ExcludedReadFilter(
    private val exceptionResolver: HandlerExceptionResolver,
    private val log: ApiKeyLog,
) : OncePerRequestFilter() {
    companion object {
        private val matcher = PathPatternRequestMatcher.withDefaults()
        val EXCLUDED: List<RequestMatcher> = listOf(
            "/v1/kyc/**",
            "/v1/identifications/**",
            "/v1/payment-methods/**",
            "/v1/mandates/*/documents",
            "/v1/mandates/*/documents/**",
            "/v1/mandate-documents/**",
        ).map { matcher.matcher(it) }
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        return principal?.getScope() != ApiKeyScope.READ_ONLY ||
            request.method !in setOf(HttpMethod.GET.name(), HttpMethod.HEAD.name())
    }

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        if (EXCLUDED.none { it.matches(request) }) {
            chain.doFilter(request, response)
            return
        }
        val principal = SecurityContextHolder.getContext().authentication.principal as JwtPrincipal
        log.read(ReadPath.entity(request.requestURI), emptyMap(), 0,
            apiKeyId = principal.getApiKeyId(), userId = principal.getUserId(),
            reason = ApiKeyLog.REASON_READ_EXCLUDED)
        val ex = ForbiddenException(Error(code = ErrorCode.API_KEY_READ_EXCLUDED))
        exceptionResolver.resolveException(request, response, null, ex) ?: throw ex
    }
}
```
The KDoc: the scope comes from the verified token; the list is fail-closed by pattern and by test; a normal admin
token is not affected.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ExcludedReadFilterTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ExcludedReadFilter.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ExcludedReadFilterTest.kt
git commit -m "feat(server): refuse identity and document reads for a key session" -m "Refs #612"
```

---

### Task 4: The read access-log filter (ndopify-server)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ReadAccessLogFilter.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ReadAccessLogFilterTest.kt`

**Interfaces:**
- Consumes: `ApiKeyLog.read(...)`, `ReadPath.entity(...)`, `ObjectMapper`.
- Produces: `class ReadAccessLogFilter(log: ApiKeyLog, json: ObjectMapper) : OncePerRequestFilter`. It acts on a key
  session's `GET` only and skips `/v1/api-keys/**`. It caches the response with `ContentCachingResponseWrapper`,
  records the line, and copies the body back in `finally`.

- [ ] **Step 1: Write the failing filter test**

```kotlin
class ReadAccessLogFilterTest {
    private val log = mock<ApiKeyLog>()
    private val filter = ReadAccessLogFilter(log, jacksonObjectMapper())
    private val key = /* the key JwtPrincipal of Task 3's test */

    @Test
    fun `a search logs the entity, filters, page and row count`() {
        val request = MockHttpServletRequest("GET", "/v1/mandates")
        request.addParameter("status", "APPROVED")
        request.addParameter("limit", "5")
        request.addParameter("offset", "0")
        val response = MockHttpServletResponse()

        asCaller(key) {
            filter.doFilter(request, response) { _, res ->
                (res as HttpServletResponse).writer.write("""{"mandates":[{},{}]}""")
            }
        }

        verify(log).read("mandates", linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5"), "offset" to listOf("0")),
            2, apiKeyId = 1L, userId = 11L, reason = null)
        assertEquals("""{"mandates":[{},{}]}""", response.contentAsString)
    }

    @Test
    fun `a get logs one record`() { /* body {"mandate":{}} -> read("mandates", emptyMap(), 1, 1, 11, null) */ }

    @Test
    fun `an empty search logs zero`() { /* body {"mandates":[]} -> resultCount 0 */ }

    @Test
    fun `a denial logs its rule and zero`() {
        val response = MockHttpServletResponse()
        asCaller(key) {
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates/9"), response) { _, res ->
                (res as HttpServletResponse).status = 404
                res.writer.write("""{"error":{"code":"urn:wutsi:ndopify:error:mandate:not-found"}}""")
            }
        }

        verify(log).read("mandates", emptyMap(), 0, apiKeyId = 1L, userId = 11L,
            reason = "urn:wutsi:ndopify:error:mandate:not-found")
    }

    @Test
    fun `a throwing chain logs a failure and copies the body`() {
        val failed = assertFailsWith<IllegalStateException> {
            asCaller(key) {
                filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates"), MockHttpServletResponse()) { _, _ ->
                    throw IllegalStateException("boom")
                }
            }
        }
        assertEquals("boom", failed.message)
        verify(log).read("mandates", emptyMap(), 0, apiKeyId = 1L, userId = 11L, reason = "http_500")
    }

    @Test
    fun `a normal admin, a POST and whoami are not logged`() { /* asCaller(admin), POST /v1/mandates, GET /v1/api-keys/me */ }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadAccessLogFilterTest`
Expected: FAIL — `ReadAccessLogFilter` is unresolved.

- [ ] **Step 3: Implement `ReadAccessLogFilter`**

```kotlin
class ReadAccessLogFilter(private val log: ApiKeyLog, private val json: ObjectMapper) : OncePerRequestFilter() {
    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        return principal?.getScope() != ApiKeyScope.READ_ONLY ||
            request.method != HttpMethod.GET.name() ||
            request.requestURI.startsWith("/v1/api-keys")
    }

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val principal = SecurityContextHolder.getContext().authentication.principal as JwtPrincipal
        val wrapper = ContentCachingResponseWrapper(response)
        var failure = false
        try {
            chain.doFilter(request, wrapper)
        } catch (ex: Exception) {
            failure = true
            throw ex
        } finally {
            val status = if (failure) 500 else wrapper.status
            val body = wrapper.contentAsByteArray
            log.read(
                entity = ReadPath.entity(request.requestURI),
                filters = request.parameterMap.mapValues { (_, values) -> values.toList() },
                resultCount = count(body, status),
                apiKeyId = principal.getApiKeyId(),
                userId = principal.getUserId(),
                reason = reason(body, status),
            )
            wrapper.copyBodyToResponse()
        }
    }
}
```
`count`: 0 when the status is not 2xx; else the size of the response object's first array field (`objectMapper.readTree(body)`
→ iterate fields, first `isArray`); 1 when there is none; 0 for an empty body. `reason`: null on 2xx; else
`body.path("error").path("code").asText(null) ?: "http_$status"`. The KDoc: filters are the request's query
parameters, never the body; the cache is bounded by the API's 100-row limit; never the token.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadAccessLogFilterTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/ReadAccessLogFilter.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/ReadAccessLogFilterTest.kt
git commit -m "feat(server): trace an operator read without its content" -m "Refs #612"
```

---

### Task 5: Contract evidence redaction (ndopify-server)

**Files:**
- Modify: `.../security/server/service/CallerService.kt`
- Modify: `.../contract/server/mapper/ContractMapper.kt`
- Modify: `.../contract/server/endpoint/ContractEndpoints.kt`
- Test: `.../contract/server/endpoint/GetContractEndpointTest.kt`

**Interfaces:**
- Consumes: `JwtPrincipal.getScope()`, `ApiKeyScope.READ_ONLY`.
- Produces:
  - `CallerService.isReadOnly(principal: JwtPrincipal): Boolean` — true for a token carrying the `read-only` scope.
  - `ContractMapper.toContract(entity: ContractEntity, parties: List<ContractPartyEntity>, redactEvidence: Boolean = false): Contract`
    — with the flag, `contentUrl`, `signedContentUrl`, and each party's `ipAddress` / `userAgent` are null.
  - `ContractEndpoints.get` passes `callerService.isReadOnly(callerService.getPrincipal())`.

- [ ] **Step 1: Write the failing endpoint test**

Add to `GetContractEndpointTest` (it already has the `GetContractEndpoint.sql` fixture, an admin caller and
`tokenService`):
```kotlin
@Test
fun `a key session reads the contract without its document URLs or signature evidence`() {
    val token = tokenService.create(
        application = ApplicationCode.ADMIN_CONSOLE,
        userId = USER_ID,
        roles = arrayOf(RoleCode.ADMIN),
        tenantId = TENANT_ID,
        nonRenewable = true,
        scope = ApiKeyScope.READ_ONLY,
        apiKeyId = 1L,
    )

    val contract = as(token) { rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java) }.body!!.contract

    assertEquals("c-1", contract.id)
    assertNull(contract.contentUrl)
    assertNull(contract.signedContentUrl)
    assertTrue(contract.parties.all { it.ipAddress == null && it.userAgent == null })
    assertEquals(listOf("cp-1", "cp-2"), contract.parties.map { it.id }.sorted())
    assertNotNull(contract.parties.first { it.id == "cp-1" }.signedAt)
}
```
`@Autowired private lateinit var tokenService: AccessTokenService` is added to the class. The existing `get` test already
pins that a normal admin still receives `https://cdn.ndopify.com/contracts/c-1.pdf`, the signed URL, `10.0.0.1` and
`Mozilla/5.0`, so both sides of the flag are covered.

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=GetContractEndpointTest`
Expected: FAIL — the key session still receives the URLs and the evidence.

- [ ] **Step 3: Implement**

`CallerService`:
```kotlin
/** True for a token minted from an operator key: the `read-only` scope, never a normal admin token. */
fun isReadOnly(principal: JwtPrincipal): Boolean = principal.getScope() == ApiKeyScope.READ_ONLY
```

`ContractMapper`: add the parameter and apply it:
```kotlin
fun toContract(entity: ContractEntity, parties: List<ContractPartyEntity>, redactEvidence: Boolean = false) =
    Contract(
        /* … */
        contentUrl = entity.contentUrl.takeUnless { redactEvidence },
        signedContentUrl = entity.signedContentUrl.takeUnless { redactEvidence },
        parties = parties.map { party -> toContractParty(party, redactEvidence) },
        /* … */
    )
```
`toContractParty(entity, redactEvidence = false)` nulls `ipAddress` and `userAgent` under the flag. `toContractSummary`
is untouched (it carries no evidence).

`ContractEndpoints`: inject `CallerService`; `get` calls
`toResponse(contract, call = callerService.getPrincipal())` and `toResponse` passes
`redactEvidence = callerService.isReadOnly(call)` to the mapper. The KDoc names the rule.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=GetContractEndpointTest`
Expected: PASS, both the existing admin case and the new key-session case.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/CallerService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/endpoint/ContractEndpoints.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/GetContractEndpointTest.kt
git commit -m "feat(server): keep contract evidence out of an operator read" -m "Refs #612"
```

---

### Task 6: Wire the operator reads end to end (ndopify-server)

**Files:**
- Modify: `.../config/SecurityConfiguration.kt`
- Create: `.../security/server/endpoint/OperatorReadEndpointTest.kt`
- Fixture: reuse `src/test/resources/db/test/mandate/SearchMandateEndpoint.sql` (mandates 1–3 for tenant 1, mandate 4
  for tenant 2) and `src/test/resources/db/test/contract/GetContractEndpoint.sql` where a contract is needed.

**Interfaces:**
- Consumes: `ReadOnlyScopeFilter` (#611), `ExcludedReadFilter` (Task 3), `ReadAccessLogFilter` (Task 4), `ApiKeyLog`,
  `ObjectMapper`.
- Produces: the chain order `JwtAuthenticationFilter` → `ReadOnlyScopeFilter` → `ExcludedReadFilter` →
  `ReadAccessLogFilter`, all after authentication and before the endpoint.

- [ ] **Step 1: Write the failing endpoint tests**

```kotlin
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/SearchMandateEndpoint.sql"])
class OperatorReadEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService
    @MockitoBean private lateinit var log: ApiKeyLog

    private fun keyToken(tenantId: Long = TENANT_ID) = tokenService.create(
        application = ApplicationCode.ADMIN_CONSOLE,
        userId = USER_ID,
        roles = arrayOf(RoleCode.ADMIN),
        tenantId = tenantId,
        nonRenewable = true,
        scope = ApiKeyScope.READ_ONLY,
        apiKeyId = 1L,
    )

    @Test
    fun `a key session searches with filters and the read is logged`() {
        val response = as(keyToken()) {
            rest.getForEntity("/v1/mandates?status=APPROVED&limit=5&offset=0", SearchMandateResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(3L), response.body!!.mandates.map { it.id })
        verify(log).read("mandates",
            linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5"), "offset" to listOf("0")),
            response.body!!.mandates.size, apiKeyId = 1L, userId = USER_ID)
    }

    @Test
    fun `a key session gets a record and one row is logged`() { /* GET /v1/mandates/1 -> 200, verify read(..., 1, ...) */ }

    @Test
    fun `a key session reads nothing of another tenant`() {
        val response = as(keyToken()) { rest.getForEntity("/v1/mandates/4", ErrorResponse::class.java) }
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
        verify(log).read("mandates", emptyMap(), 0, apiKeyId = 1L, userId = USER_ID,
            reason = ErrorCode.MANDATE_NOT_FOUND)
    }

    @Test
    fun `a key session cannot reach an excluded read`() {
        val response = as(keyToken()) { rest.getForEntity("/v1/payment-methods", ErrorResponse::class.java) }
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_EXCLUDED, response.body?.error?.code)
        verify(log).read("payment-methods", emptyMap(), 0, apiKeyId = 1L, userId = USER_ID,
            reason = ApiKeyLog.REASON_READ_EXCLUDED)
    }

    @Test
    fun `a normal admin read is not the operator line`() {
        asAdmin { rest.getForEntity("/v1/mandates?limit=5&offset=0", SearchMandateResponse::class.java) }
        verify(log, never()).read(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `the key session still cannot write`() {
        val response = as(keyToken()) {
            rest.postForEntity("/v1/api-keys", CreateApiKeyRequest("x", ApiKeyScope.READ_ONLY), ErrorResponse::class.java)
        }
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=OperatorReadEndpointTest`
Expected: FAIL — the excluded read answers 200/its own rule and no read line is written (the filters are not wired).

- [ ] **Step 3: Wire the filters**

In `SecurityConfiguration`, inject `ApiKeyLog` and `ObjectMapper`. Build `val jwt = JwtAuthenticationFilter(accessTokenService)`
and `val readOnly = ReadOnlyScopeFilter(exceptionResolver)` (as #611 does), then:
```kotlin
val excluded = ExcludedReadFilter(exceptionResolver, apiKeyLog)
val readLog = ReadAccessLogFilter(apiKeyLog, objectMapper)
http.addFilterBefore(jwt, AnonymousAuthenticationFilter::class.java)
    .addFilterAfter(readOnly, JwtAuthenticationFilter::class.java)
    .addFilterAfter(excluded, ReadOnlyScopeFilter::class.java)
    .addFilterAfter(readLog, ExcludedReadFilter::class.java)
```
Each `addFilterAfter` names the previous custom filter, so Spring Security assigns a distinct order; never add two
filters after the same class.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn -q -s ../../settings.xml -Pfast test -Dtest=OperatorReadEndpointTest,ExcludedReadFilterTest,ReadAccessLogFilterTest,GetContractEndpointTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/SecurityConfiguration.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/OperatorReadEndpointTest.kt
git commit -m "feat(server): enforce and audit an operator read" -m "Refs #612"
```

---

### Task 7: The CLI's entity and filter registry (ndopify-cli)

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Entity.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/EntityTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `data class Filter(val name: String, val repeatable: Boolean)`
  - `data class Entity(val name: String, val path: String, val searchable: Boolean, val gettable: Boolean, val numericId: Boolean = true, val filters: List<Filter> = emptyList())`
  - `object Entities { const val MAX_LIMIT = 100; val ALL: List<Entity>; fun find(name: String): Entity? }`
  - The exact registry in Step 3; later tasks use `Entity.filters`, `.path`, `.numericId`, `Entities.find`.

- [ ] **Step 1: Write the failing registry test**

```kotlin
class EntityTest {
    @Test
    fun `the registry names every entity and the reads the API offers`() {
        assertEquals(
            listOf("agents", "parties", "customers", "users", "mandates", "assignments", "listings", "matches", "visits", "offers", "contracts"),
            Entities.ALL.map { it.name },
        )
        assertFalse(Entities.find("users")!!.searchable)
        assertFalse(Entities.find("parties")!!.gettable)
        assertTrue(Entities.ALL.filter { it.name !in setOf("users", "parties") }.all { it.searchable && it.gettable })
        assertEquals("/v1/mandates", Entities.find("mandates")!!.path)
        assertFalse(Entities.find("contracts")!!.numericId)
    }

    @Test
    fun `every searchable entity documents its filters, with the list ones repeatable`() {
        val mandates = Entities.find("mandates")!!
        assertEquals(listOf("id", "agent-id", "customer-id", "city-id", "neighborhood-id", "mandate-type", "listing-type", "status", "offered-to"),
            mandates.filters.map { it.name })
        assertTrue(mandates.filters.first { it.name == "status" }.repeatable)
        assertFalse(mandates.filters.first { it.name == "mandate-type" }.repeatable)
        assertTrue(Entities.find("parties")!!.filters.any { it.name == "email" })
    }

    @Test fun `an unknown name is null`() { assertNull(Entities.find("foo")) }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=EntityTest`
Expected: FAIL — `Entity` is unresolved.

- [ ] **Step 3: Implement the registry**

Copy the filters from each `Search<Entity>Request` in `ndopify-dto` — the kebab-case name is the flag and the query
parameter — excluding `limit` and `offset`; a `List` field is repeatable, a scalar is not:

- `agents`: `id`* (list), `party-id`* , `city-id`, `neighborhood-id`*, `mobile-money-number`, `kyc-status`*.
- `parties`: `id`*, `email`.
- `customers`: `id`*, `party-id`*.
- `users`: no search.
- `mandates`: `id`*, `agent-id`*, `customer-id`*, `city-id`*, `neighborhood-id`*, `mandate-type`, `listing-type`,
  `status`*, `offered-to`.
- `assignments`: `id`*, `agent-id`*, `mandate-id`*, `status`*.
- `listings`: `id`*, `mandate-id`*, `agent-id`, `property-category`, `listing-type`, `property-type`*, `status`*,
  `city-id`, `neighborhood-id`*, `furniture-type`, `min-price`, `max-price`, `available-from`, `rooms`.
- `matches`: `mandate-id`*, `listing-id`*, `status`*.
- `visits`: `mandate-id`*, `match-id`*, `listing-id`*, `agent-id`*, `customer-id`*, `status`*, `scheduled-from`,
  `scheduled-to`.
- `offers`: `mandate-id`, `listing-mandate-id`.
- `contracts`: `id`* (strings), `status`*, `party-id`*, `contract-party-id`*.

Paths are `/v1/<name>`; `contracts.numericId = false`. The KDoc says this table is the CLI's contract with the API's
query names and the single place a filter is added.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=EntityTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Entity.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/EntityTest.kt
git commit -m "feat(cli): name every entity and its filters" -m "Refs #612"
```

---

### Task 8: The CLI's read calls (ndopify-cli)

**Files:**
- Modify: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/ApiClient.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ApiClientTest.kt`

**Interfaces:**
- Consumes: #611's `ApiClient(serverUrl, transport)`, `HttpRequest`, `HttpResponse`, `ApiCallException`.
- Produces:
  - `ApiClient.search(token: String, path: String, filters: Map<String, List<String>>, limit: Int, offset: Int): String`
  - `ApiClient.get(token: String, path: String, id: String): String`
  - Both return the 2xx response body; a non-2xx throws `ApiCallException(code, status)` as #611's calls do.

- [ ] **Step 1: Write the failing client tests**

Add to `ApiClientTest`:
```kotlin
@Test
fun `search - the get, bearer, path, filter pairs and page`() {
    var sent: HttpRequest? = null
    val client = ApiClient("https://api.example.com/", FakeTransport { sent = it; HttpResponse(200, """{"mandates":[]}""") })

    val body = client.search("tok", "/v1/mandates",
        linkedMapOf("status" to listOf("APPROVED"), "id" to listOf("1", "2")), limit = 5, offset = 10)

    assertEquals("""{"mandates":[]}""", body)
    assertEquals("GET", sent!!.method)
    assertEquals("https://api.example.com/v1/mandates?status=APPROVED&id=1&id=2&limit=5&offset=10", sent!!.url)
    assertEquals("Bearer tok", sent!!.headers["Authorization"])
    assertNull(sent!!.body)
    assertFalse(sent!!.url.contains("tok"))
}

@Test
fun `get - the path segment is encoded and the body returned`() {
    /* GET https://api.example.com/v1/contracts/c-1 ; body {"contract":{}} */
}

@Test
fun `read errors are ApiCallException with the code`() {
    /* 403 {"error":{"code":"API_KEY_READ_EXCLUDED"}} -> ApiCallException("API_KEY_READ_EXCLUDED", 403) */
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiClientTest`
Expected: FAIL — `search` and `get` are unresolved.

- [ ] **Step 3: Implement the two GETs**

```kotlin
fun search(token: String, path: String, filters: Map<String, List<String>>, limit: Int, offset: Int): String =
    execute(HttpRequest(method = "GET", url = url(path) + "?" + query(filters, limit, offset),
        headers = mapOf("Authorization" to "Bearer $token", "Accept" to "application/json"))).body

fun get(token: String, path: String, id: String): String =
    execute(HttpRequest(method = "GET", url = url(path) + "/" + encodePath(id),
        headers = mapOf("Authorization" to "Bearer $token", "Accept" to "application/json"))).body
```
`query` appends `name=URLEncoder.encode(value, UTF_8)` for every value, then `limit` and `offset`, joined by `&`;
`encodePath` is `URLEncoder.encode(id, UTF_8).replace("+", "%20")`; `url` is #611's `serverUrl.trimEnd('/') + path`.
`execute` is #611's helper that maps non-2xx to `ApiCallException`; reuse it, do not duplicate the error parsing. The
KDoc: the token travels in the header, never the URL; the query names are the registry's.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=ApiClientTest`
Expected: PASS together with #611's existing cases.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/ApiClient.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ApiClientTest.kt
git commit -m "feat(cli): call the entity searches and reads" -m "Refs #612"
```

---

### Task 9: The CLI's read parser and views (ndopify-cli)

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Reads.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ReadsTest.kt`

**Interfaces:**
- Consumes: `Entities`, `Entity`, `Filter`, `CliException` (#611).
- Produces:
  - `sealed interface ReadRequest { data class Search(val entity: Entity, val filters: Map<String, List<String>>, val limit: Int, val offset: Int, val pretty: Boolean) : ReadRequest; data class Get(val entity: Entity, val id: String, val pretty: Boolean) : ReadRequest }`
  - `object ReadParser { fun parse(args: List<String>): ReadRequest }` — `args` starts with `search` or `get`; throws
    `CliException` with the exact message.
  - `object ReadViews { fun render(body: String, pretty: Boolean): String }` — no trailing newline.

- [ ] **Step 1: Write the failing parser and view tests**

```kotlin
class ReadsTest {
    @Test fun `search - filters, page and pretty`() {
        val request = assertIs<ReadRequest.Search>(ReadParser.parse(listOf(
            "search", "mandates", "--status", "APPROVED", "--id", "1", "--id", "2",
            "--limit", "5", "--offset", "10", "--pretty",
        )))
        assertEquals("mandates", request.entity.name)
        assertEquals(linkedMapOf("status" to listOf("APPROVED"), "id" to listOf("1", "2")), request.filters)
        assertEquals(5, request.limit)
        assertEquals(10, request.offset)
        assertTrue(request.pretty)
    }

    @Test fun `search - the page defaults and its errors`() {
        val request = assertIs<ReadRequest.Search>(ReadParser.parse(listOf("search", "mandates", "--limit", "20")))
        assertEquals(0, request.offset)
        assertFalse(request.pretty)
        assertEquals("missing --limit: 1..100", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "mandates")) }.message)
        listOf("0", "101", "x").forEach { value ->
            assertEquals("invalid --limit: $value", assertFailsWith<CliException> {
                ReadParser.parse(listOf("search", "mandates", "--limit", value)) }.message)
        }
        assertEquals("invalid --offset: -1", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "mandates", "--limit", "5", "--offset", "-1")) }.message)
    }

    @Test fun `search - an unknown filter, a bad repeat and a bad entity`() {
        assertEquals("unknown filter for mandates: --foo", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "mandates", "--limit", "5", "--foo", "1")) }.message)
        assertEquals("duplicate filter: --mandate-type", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "mandates", "--limit", "5", "--mandate-type", "SEARCH", "--mandate-type", "LISTING")) }.message)
        assertEquals("users cannot be searched", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "users", "--limit", "5")) }.message)
        assertEquals("unknown entity: foo", assertFailsWith<CliException> {
            ReadParser.parse(listOf("search", "foo", "--limit", "5")) }.message)
    }

    @Test fun `get - a numeric entity, an opaque contract id and the errors`() {
        assertEquals("42", assertIs<ReadRequest.Get>(ReadParser.parse(listOf("get", "mandates", "42"))).id)
        assertEquals("c-1", assertIs<ReadRequest.Get>(ReadParser.parse(listOf("get", "contracts", "c-1"))).id)
        assertEquals("invalid id: abc", assertFailsWith<CliException> {
            ReadParser.parse(listOf("get", "mandates", "abc")) }.message)
        assertEquals("missing id: the record's id", assertFailsWith<CliException> {
            ReadParser.parse(listOf("get", "mandates")) }.message)
        assertEquals("parties cannot be read by id", assertFailsWith<CliException> {
            ReadParser.parse(listOf("get", "parties", "1")) }.message)
    }

    @Test fun `views - the API body verbatim, or the same values indented`() {
        val body = """{"contract":{"id":"c-1","signedAt":1700000000000}}"""
        assertEquals(body, ReadViews.render(body, pretty = false))
        assertEquals(
            "{\n  \"contract\" : {\n    \"id\" : \"c-1\",\n    \"signedAt\" : 1700000000000\n  }\n}",
            ReadViews.render(body, pretty = true),
        )
        assertEquals("the server returned a body that is not JSON", assertFailsWith<CliException> {
            ReadViews.render("not json", pretty = true) }.message)
        assertEquals("the server returned an empty body", assertFailsWith<CliException> {
            ReadViews.render(" ", pretty = false) }.message)
    }
}
```
The pretty expectation is Jackson's `DefaultPrettyPrinter` (`JsonNode.toPrettyString()`) — 2 spaces, a space before
`:`; a value is never converted.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadsTest`
Expected: FAIL — the classes are unresolved.

- [ ] **Step 3: Implement the parser and views**

`ReadParser`: `search` — the first argument is the entity (`unknown entity: <value>`; `Entity.searchable` false →
`<name> cannot be searched`), then a hand-written flag loop (KISS-1, matching #611's key parser style): `--limit`
(mandatory, integer 1..100, `missing --limit: 1..100` / `invalid --limit: <value>`), `--offset` (default 0, ≥ 0),
`--pretty` (once), and any filter name in `entity.filters` (value required; a repeatable list accumulates, a scalar
repeat is `duplicate filter: --<name>`; unknown is `unknown filter for <entity>: --<name>`). A positional argument is
`unexpected argument: <value>`.

`get`: entity; `Entity.gettable` false → `<name> cannot be read by id`; the id is required (`missing id: the record's
id`) and, for `numericId`, a positive `Long` (`invalid id: <value>`); `--pretty` only; any other flag is
`unknown option: <flag>`.

Both throw `CliException`; a duplicate `--limit`, `--offset` or `--pretty` is `duplicate option: --<flag>`; a flag
without a value is `missing value for --<flag>`.

`ReadViews`: compact is `body.trim().ifEmpty { throw CliException("the server returned an empty body") }`; pretty
parses with the CLI's `jacksonObjectMapper()` and throws `CliException("the server returned a body that is not JSON")`
on a parse failure, else `readTree(body).toPrettyString()`. The KDoc: the default is the API's own JSON; pretty
changes the layout only.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=ReadsTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Reads.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ReadsTest.kt
git commit -m "feat(cli): parse an entity read and render its JSON" -m "Refs #612"
```

---

### Task 10: Dispatch `search` and `get` (ndopify-cli)

**Files:**
- Modify: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt`

**Interfaces:**
- Consumes: `ReadParser`, `ReadViews`, #611's `ConfigReader`, `KeyReader`, `ApiClient`, its `ApiCallException` →
  message table, `UnreachableException`, and its exchange call.
- Produces: `Main.run` dispatches `search <entity> …` and `get <entity> …` with the same configuration → key → exchange
  → call path as `whoami`, and returns 0/1.

- [ ] **Step 1: Write the failing command tests**

Add to `MainTest` a `FakeTransport` (or reuse #611's) that serves `/v1/api-keys/exchange` with a token and the entity
read:
```kotlin
@Test
fun `search - exchanges the key and prints the API JSON`() {
    val secret = "ndk_1.${"A".repeat(43)}"
    val body = """{"mandates":[{"id":1,"status":"APPROVED"}]}"""
    val (code, out, err) = run(args = arrayOf("search", "mandates", "--status", "APPROVED", "--limit", "5"),
        environment = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com", "NDOPIFY_API_KEY" to secret),
        respond = { request -> if (request.url.endsWith("/v1/api-keys/exchange")) HttpResponse(200, """{"accessToken":"tok"}""")
        else HttpResponse(200, body) })

    assertEquals(0, code)
    assertEquals(body + "\n", out)
    assertEquals("", err)
    assertFalse(out.contains(secret))
    assertFalse(err.contains(secret))
}

@Test fun `get - --pretty indents the same body`() { /* … */ }

@Test
fun `search - a refused read is one line and never the key`() {
    val secret = "ndk_1.${"A".repeat(43)}"
    val (code, out, err) = run(args = arrayOf("search", "mandates", "--limit", "5"),
        environment = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com", "NDOPIFY_API_KEY" to secret),
        respond = { request -> if (request.url.endsWith("/exchange")) HttpResponse(200, """{"accessToken":"tok"}""")
        else HttpResponse(403, """{"error":{"code":"API_KEY_READ_EXCLUDED"}}""") })

    assertEquals(1, code)
    assertEquals("", out)
    assertEquals("ndopify: the server refused the request: API_KEY_READ_EXCLUDED\n", err)
    assertFalse(err.contains(secret))
}

@Test
fun `get - not found names the entity and id`() {
    /* 404 MANDATE_NOT_FOUND -> "ndopify: not found: mandates 42" ; exit 1 ; no key */
}

@Test
fun `search - a bad page is one line and makes no call`() {
    var called = false
    val (code, out, err) = run(args = arrayOf("search", "mandates", "--limit", "0"),
        environment = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com", "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
        respond = { called = true; HttpResponse(500, "") })
    assertEquals(1, code)
    assertEquals("", out)
    assertEquals("ndopify: invalid --limit: 0\n", err)
    assertFalse(called)
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=MainTest`
Expected: FAIL — `search`/`get` are unknown options.

- [ ] **Step 3: Implement the dispatch**

In `Main.run`, before the configuration check and beside #611's `whoami`/`key` branches:
```kotlin
if (args.firstOrNull() == "search" || args.firstOrNull() == "get") {
    return runRead(args, environment, out, err)   // with whatever transport seam #611's Main takes
}
```
#611's `MainTest` drives its commands through a `FakeTransport`, so `Main` already has the seam (a `transport`
parameter or a client factory); `runRead` takes the same one, never a second HTTP path.
`runRead`: `val request = ReadParser.parse(args.toList())`; `ConfigReader.read(environment)` (invalid → the one line,
1); `KeyReader.read(environment)` (invalid → one line, 1); `val client = ApiClient(config.serverUrl, transport)`;
`val token = client.exchange(key.value, key.tenantId)`; then `when (request)` → `client.search(...)` or
`client.get(...)`; `out.println(ReadViews.render(body, request.pretty))`; return 0. Catch `CliException`,
`ApiCallException` and `UnreachableException` exactly as #611's commands do, adding only the get's 404 mapping:
`if (request is ReadRequest.Get && ex.status == 404) "not found: ${request.entity.name} ${request.id}" else` #611's
`ApiCallException` message. Never print a stack trace, never echo the key.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -q -s ../../settings.xml -Pfast test -Dtest=MainTest,ReadsTest,ApiClientTest,EntityTest`
Expected: PASS together with #610/#611's existing cases.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): dispatch the entity searches and reads" -m "Refs #612"
```

---

### Task 11: Documentation and the full verification (ndopify-cli, repository)

**Files:**
- Modify: `modules/ndopify-cli/README.md`
- Modify: `modules/ndopify-cli/CLAUDE.md`

**Interfaces:**
- Consumes: every command, flag, entity and message above.
- Produces: the operator-facing documentation and the module rule that keeps the registry and README in sync.

- [ ] **Step 1: Add the *Search and read* section to the CLI README**

After the key/`whoami` sections #611 adds, document:

````markdown
## Search and read

```bash
ndopify search mandates --status APPROVED --limit 20 --offset 0
ndopify search listings --city-id 2370201 --status PUBLISHED --limit 10
ndopify get mandates 42
ndopify get contracts c-1 --pretty
```

`--limit` is required (1..100); `--offset` defaults to 0. A filter flag is the API's kebab-case query parameter; a list
filter repeats (`--id 1 --id 2`). The default output is the API's JSON verbatim; `--pretty` indents the same values.

| Entity | `search` filters | `get` |
|---|---|---|
| agents | id, party-id, city-id, neighborhood-id, mobile-money-number, kyc-status | yes |
| parties | id, email | no |
| customers | id, party-id | yes |
| users | — | yes |
| mandates | id, agent-id, customer-id, city-id, neighborhood-id, mandate-type, listing-type, status, offered-to | yes |
| assignments | id, agent-id, mandate-id, status | yes |
| listings | id, mandate-id, agent-id, property-category, listing-type, property-type, status, city-id, neighborhood-id, furniture-type, min-price, max-price, available-from, rooms | yes |
| matches | mandate-id, listing-id, status | yes |
| visits | mandate-id, match-id, listing-id, agent-id, customer-id, status, scheduled-from, scheduled-to | yes |
| offers | mandate-id, listing-mandate-id | yes |
| contracts | id, status, party-id, contract-party-id | yes |

The read-only key reaches no KYC case, identification, payment method, mandate document, contract content or signature
evidence; those reads are refused. Every read is logged without its content.
````

Keep the CI badges and the *Install* section untouched (edit, do not rewrite the file).

- [ ] **Step 2: Add the read rules to the CLI `CLAUDE.md`**

Under *Rules*:
```markdown
- **The read commands:** `search` and `get` read `NDOPIFY_API_KEY`, exchange it once, and GET only; they never write.
  `Entity.kt` is the single registry of entity names, paths and filter names — the README table mirrors it — and an
  unknown filter is refused before the call (SEC-1). `--limit` is required and 1..100; `--offset` defaults to 0.
  The default output is the API's JSON verbatim; `--pretty` indents the same values.
```
Keep the file within 16,000 B; the *Layout* rule gains `search`/`get` in its command list only if #611's text still
enumerates commands, and is pruned to fit.

- [ ] **Step 3: Verify the whole change**

```bash
mvn -q -s settings.xml --non-recursive install
cd modules/ndopify-dto && mvn -s ../../settings.xml package
cd ../ndopify-server && mvn -s ../../settings.xml verify
cd ../ndopify-cli && mvn -s ../../settings.xml verify
cd ../.. && python3 .github/tools/check_agents.py
wc -c CLAUDE.md modules/ndopify-cli/CLAUDE.md modules/ndopify-server/CLAUDE.md
```
Expected: every build green (the server needs MySQL 8 with `root` and no password); `check_agents.py` prints no finding;
the CLI `CLAUDE.md` ≤ 16,000 B, the server `CLAUDE.md` unchanged at 15,985 B, the root `CLAUDE.md` ≤ 12,000 B. Run the
server's whole suite, not only the new tests, before the push.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-cli/README.md modules/ndopify-cli/CLAUDE.md
git commit -m "docs(cli): document the entity searches and reads" -m "Refs #612"
```

---

## Self-review

- **Spec coverage:** AC-1/2 → Tasks 7, 9, 10; AC-3/4 → Tasks 7, 9, 10; AC-5 → Tasks 8, 10; AC-6 → Tasks 9, 10; AC-7 →
  Task 10 (the exchange is #611's); AC-8 → Tasks 2, 4, 6; AC-9 → Tasks 1, 3, 6; AC-10 → Task 5; AC-11 → Task 6 (the
  tenant-2 fixture), plus every read is tenant-filtered by #611's session; AC-12 → Task 6 (the write case) over #611's
  guard; AC-13 → Task 11.
- **Type consistency:** `ReadPath.entity`, `ApiKeyLog.read`, `ExcludedReadFilter`, `ReadAccessLogFilter`,
  `CallerService.isReadOnly`, `ContractMapper.toContract(redactEvidence)`, `Entity`/`Filter`, `Entities.find`,
  `ReadRequest`, `ReadParser.parse`, `ReadViews.render`, `ApiClient.search/get` are used with the same signatures in
  every task that consumes them.
- **Review Focus:** each line has a test — exclusion paths (Task 3, 6), evidence (Task 5), audit content (Tasks 2, 4, 6),
  result count (Task 4), unknown filter (Tasks 7, 9), page bound (Tasks 9, 10), filter order (Task 6), failure path
  (Task 4), tenant isolation (Task 6), pretty fidelity (Tasks 9, 10), DTO release (Task 1).
- **Proportion:** the plan names the exact messages, paths, field names and assertions; the bodies are left to the
  implementer except where the filter order, the count rule and the redaction are the contract.
- **Open decisions recorded:** `--offset` defaults to 0; `--pretty` indents rather than re-renders; the excluded path
  set; the four redacted contract fields; filters logged as the request's query parameters; the 404 message for a get;
  the new error code released separately.

