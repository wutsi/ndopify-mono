# Limit each visitor by their real IP — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The server's per-IP e-mail-verification budget counts each request under the visitor's real address — the web app's authenticated forward when there is one, otherwise the address Heroku's router observed — and the throttle's map of remembered addresses is bounded.

**Architecture:** `ndopify-web-core` gains one REST interceptor that sends the incoming request's `remoteAddr` and a shared secret to `ndopify-server`; the three web apps add it to their `RestConfiguration`. `ndopify-server`'s `ClientIp` becomes a bean that trusts that header only when the secret matches (constant-time), and otherwise uses `remoteAddr`, which `server.forward-headers-strategy: native` resolves from the router-appended `X-Forwarded-For`. `EmailVerificationThrottle` keeps its per-IP window in a bounded least-recently-used map. No page, route, response field or budget value changes.

**Tech Stack:** Kotlin 2 / Spring Boot 3, `RestClient` + `ClientHttpRequestInterceptor`, `MessageDigest`, `LinkedHashMap`, `kotlin.test` + `mockito-kotlin`, `TestRestTemplate` against MySQL.

**Spec:** the story https://github.com/wutsi/ndopify-mono/issues/677, whose body holds AC1–AC5.

## Global Constraints

- **The address is a bucket key only** (SEC-1, AUTH-2): `ClientIp` never authorizes anything; the throttle is a budget guard that fails open.
- **A direct caller cannot choose its address** (SEC-1): the forwarded headers are honored only with the configured secret; otherwise the address is `remoteAddr`.
- **The secret is external** (TRUST-5, OPS-19): a dummy in `application.yml`; `application-test.yml` / `application-prod.yml` read `${FORWARDED_CLIENT_IP_SECRET}` with no default, so a deployed app fails fast without it.
- **Never log the secret** (SEC-4): no new log line, error or page carries `X-Forwarded-Client-IP-Secret`.
- **One definition per header and interceptor** (DRY-1, DRY-4, SOC-3): header names in `ndopify-dto`'s `HttpHeader`, the interceptor in `ndopify-web-core`, used by all three web apps.
- **The wire change is additive** (API-3): older readers ignore the new headers; the web apps and the server deploy in any order, and a missing forward falls back to `remoteAddr`.
- **Reuse the repository's mechanisms** (BIND-1, KISS-1, YAGNI-1): the Telegram webhook's shared-secret comparison, Spring's `forward-headers-strategy: native`, and `MessageDigest.isEqual`; no new dependency.
- **TDD** (TDD-1, TDD-2): each behaviour starts with a failing test asserting the public behaviour; tests use `kotlin.test` and `mockito-kotlin`.
- **Docs in the same change** (DOC-3, DOC-7): the changed KDocs and the two module `AGENTS.md` lines are updated; no feature narration is added.
- **Deployment:** set one `FORWARDED_CLIENT_IP_SECRET` (at least 32 random bytes, identical) on `ndopify-server`, `ndopify-partner-central`, `ndopify-web` and `ndopify-esignature` in TEST and PROD before the deployment; without it the deployed apps do not start.

## Review Focus

1. **A forged header trusted without the secret.** `ClientIp.trusted` must compare the secret with `MessageDigest.isEqual` before returning the forwarded address; a wrong or blank secret must fall through to `remoteAddr` (AC2/AC3).
2. **A web app forwarding the router's address instead of the visitor's.** `ndopify-web` has no `forward-headers-strategy: native` today; adding it, and reading `remoteAddr` (never the raw `X-Forwarded-For`) in the interceptor, is what makes the forward the visitor (AC1).
3. **The server not resolving the router's address.** Without `server.forward-headers-strategy: native`, `remoteAddr` is the router's address and direct callers share one bucket; the endpoint test would still pass, so the config change must not be dropped (AC2).
4. **The throttle map still unbounded.** The cap must evict the least-recently-used entry when the map grows past `max-ips`, and an evicted address must start a fresh window (AC4).
5. **A secret or a personal address in a log or an error.** The new code adds no log line; the secret never reaches one, and the address is a bucket key only (SEC-4, PRIV-13).
6. **The header names or the secret mismatch between server and web apps.** Both read the same `HttpHeader` constants and the same property, pinned by the interceptor and resolver tests.

---

## File Structure

**`ndopify-dto`**
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/common/dto/HttpHeader.kt` — add the two header names.

**`ndopify-web-core`**
- `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptor.kt` — new interceptor.
- `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptorTest.kt` — new test.
- `modules/ndopify-web-core/AGENTS.md` — list the new interceptor.

**`ndopify-server`**
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/util/http/ClientIp.kt` — object → bean; trusted secret else `remoteAddr`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt` — inject `ClientIp`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottle.kt` — bounded map.
- `modules/ndopify-server/src/main/resources/application.yml` — `forward-headers-strategy: native`, the secret dummy, `max-ips`.
- `modules/ndopify-server/src/main/resources/application-test.yml` / `application-prod.yml` — the secret env.
- `modules/ndopify-server/AGENTS.md` — replace the "no per-IP limit worth trusting" line.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/util/http/ClientIpTest.kt` — new test.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/TrustedClientIpEndpointTest.kt` — new endpoint test.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottleTest.kt` — bounded test + constructor update.

**`ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`**
- each `config/RestConfiguration.kt` — add the interceptor customizer;
- each `application.yml` — the secret dummy (`ndopify-esignature` too), and for `ndopify-web` the `forward-headers-strategy: native`;
- each `application-test.yml` / `application-prod.yml` — the secret env.

---

### Task 1: The header names and the shared web-app interceptor

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/common/dto/HttpHeader.kt`
- Create: `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptor.kt`
- Modify: `modules/ndopify-web-core/AGENTS.md`
- Test: `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptorTest.kt`

**Interfaces:**
- Consumes: `HttpHeader.FORWARDED_CLIENT_IP`, `HttpHeader.FORWARDED_CLIENT_IP_SECRET`; `RequestContextHolder`.
- Produces: `class ForwardedClientIpClientHttpRequestInterceptor(secret: String, currentRequest: () -> HttpServletRequest? = …) : ClientHttpRequestInterceptor`.

- [ ] **Step 1: Add the two header names** to `HttpHeader.kt`:
```kotlin
const val FORWARDED_CLIENT_IP = "X-Forwarded-Client-IP"
const val FORWARDED_CLIENT_IP_SECRET = "X-Forwarded-Client-IP-Secret"
```

- [ ] **Step 2: Write the failing test** `ForwardedClientIpClientHttpRequestInterceptorTest`, following `AuthorizationClientHttpRequestInterceptorTest`'s `MockRestServiceServer` shape:
```kotlin
class ForwardedClientIpClientHttpRequestInterceptorTest {
    @AfterEach
    fun tearDown() {
        RequestContextHolder.resetRequestAttributes()
    }

    @Test
    fun `adds the visitor address and the shared secret`() {
        val (server, rest) = client("s3cret") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "203.0.113.7"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP_SECRET, "s3cret"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `keeps the headers set by the caller`() {
        val (server, rest) = client("s3cret") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "198.51.100.9"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates")
            .header(HttpHeader.FORWARDED_CLIENT_IP, "198.51.100.9")
            .retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `adds nothing when the secret is blank`() {
        val (server, rest) = client("") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(headerDoesNotExist(HttpHeader.FORWARDED_CLIENT_IP))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `adds nothing outside a web request`() {
        val (server, rest) = client("s3cret") { null }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(headerDoesNotExist(HttpHeader.FORWARDED_CLIENT_IP))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `reads the current request from RequestContextHolder by default`() {
        RequestContextHolder.setRequestAttributes(ServletRequestAttributes(incoming("203.0.113.7")))
        val builder = RestClient.builder().requestInterceptor(ForwardedClientIpClientHttpRequestInterceptor("s3cret"))
        val server = MockRestServiceServer.bindTo(builder).build()
        val rest = builder.baseUrl("http://localhost:8080").build()
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "203.0.113.7"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    private fun incoming(remoteAddr: String) = MockHttpServletRequest().apply { this.remoteAddr = remoteAddr }

    private fun client(secret: String, request: () -> HttpServletRequest?): Pair<MockRestServiceServer, RestClient> {
        val builder = RestClient.builder()
            .requestInterceptor(ForwardedClientIpClientHttpRequestInterceptor(secret, request))
        val server = MockRestServiceServer.bindTo(builder).build()
        return server to builder.baseUrl("http://localhost:8080").build()
    }
}
```

- [ ] **Step 3: Run the test — expect a compilation failure** (the interceptor does not exist):
`mvn -Pfast -pl modules/ndopify-web-core -am test -Dtest='ForwardedClientIpClientHttpRequestInterceptorTest' -Dsurefire.failIfNoSpecifiedTests=false`

- [ ] **Step 4: Implement the interceptor**, copying `AuthorizationClientHttpRequestInterceptor`'s default-`currentRequest` shape:
```kotlin
class ForwardedClientIpClientHttpRequestInterceptor(
    private val secret: String,
    private val currentRequest: () -> HttpServletRequest? = {
        (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
    },
) : ClientHttpRequestInterceptor {
    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution,
    ): ClientHttpResponse {
        if (secret.isNotBlank() && request.headers.getFirst(HttpHeader.FORWARDED_CLIENT_IP) == null) {
            currentRequest()?.remoteAddr?.takeIf { it.isNotBlank() }?.let { ip ->
                request.headers.set(HttpHeader.FORWARDED_CLIENT_IP, ip)
                request.headers.set(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
            }
        }
        return execution.execute(request, body)
    }
}
```
KDoc: the address is the incoming request's `remoteAddr`, already resolved by `server.forward-headers-strategy: native`; the secret lets ndopify-server trust it; it is a per-IP budget key, never authorization.

- [ ] **Step 5: Run the test — expect PASS** (same command, 5 tests).

- [ ] **Step 6: Add the interceptor to `modules/ndopify-web-core/AGENTS.md`**, under the `client/` list: "`client/ForwardedClientIpClientHttpRequestInterceptor` — added by each app's `RestConfiguration`; forwards the visitor's `remoteAddr` and the shared secret so ndopify-server's per-IP budgets are per visitor."

- [ ] **Step 7: Commit**
```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/common/dto/HttpHeader.kt \
  modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptor.kt \
  modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/client/ForwardedClientIpClientHttpRequestInterceptorTest.kt \
  modules/ndopify-web-core/AGENTS.md
git commit -m "feat(dto,web-core): forward the visitor's address to the server (#677)" -m "Refs #677"
```

---

### Task 2: The server's trusted client-IP resolver and the public endpoint

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/util/http/ClientIp.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Modify: `modules/ndopify-server/src/main/resources/application-test.yml`
- Modify: `modules/ndopify-server/src/main/resources/application-prod.yml`
- Modify: `modules/ndopify-server/AGENTS.md`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/util/http/ClientIpTest.kt` (new)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/TrustedClientIpEndpointTest.kt` (new)

**Interfaces:**
- Consumes: `HttpHeader.FORWARDED_CLIENT_IP`, `HttpHeader.FORWARDED_CLIENT_IP_SECRET`.
- Produces: `@Component class ClientIp(secret: String) { fun of(request: HttpServletRequest): String? }`; `MandateEndpoints` gains a `clientIp: ClientIp` constructor parameter.

- [ ] **Step 1: Write the failing resolver test** `ClientIpTest` (plain unit test with `MockHttpServletRequest`):
```kotlin
class ClientIpTest {
    private fun request(remoteAddr: String = "10.0.0.1") = MockHttpServletRequest().apply { this.remoteAddr = remoteAddr }

    private fun forwarded(request: MockHttpServletRequest, ip: String, secret: String) = request.apply {
        addHeader(HttpHeader.FORWARDED_CLIENT_IP, ip)
        addHeader(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
    }

    @Test fun `a trusted forward is the visitor address`() {
        assertEquals("203.0.113.7", ClientIp("s3cret").of(forwarded(request(), "203.0.113.7", "s3cret")))
    }

    @Test fun `a wrong secret falls back to the remote address`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(forwarded(request(), "203.0.113.7", "other")))
    }

    @Test fun `a blank secret never trusts the forward`() {
        assertEquals("10.0.0.1", ClientIp("").of(forwarded(request(), "203.0.113.7", "")))
    }

    @Test fun `a missing forward is the remote address`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(request()))
    }

    @Test fun `a blank forwarded address is ignored`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(forwarded(request(), " ", "s3cret")))
    }
}
```

- [ ] **Step 2: Run it — expect a compilation failure** (the constructor argument does not exist):
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ClientIpTest' -Dsurefire.failIfNoSpecifiedTests=false`

- [ ] **Step 3: Implement `ClientIp`** as a `@Component`; the trusted path compares the secret before returning the address:
```kotlin
@Component
class ClientIp(
    @param:Value("\${ndopify.forwarded-client-ip.secret}") private val secret: String,
) {
    fun of(request: HttpServletRequest): String? =
        trusted(request) ?: request.remoteAddr?.takeIf { it.isNotBlank() }

    private fun trusted(request: HttpServletRequest): String? {
        val forwarded = request.getHeader(HttpHeader.FORWARDED_CLIENT_IP)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val sent = request.getHeader(HttpHeader.FORWARDED_CLIENT_IP_SECRET) ?: return null
        if (secret.isBlank() || !MessageDigest.isEqual(sent.toByteArray(), secret.toByteArray())) return null
        return forwarded
    }
}
```
KDoc: the caller's address, the throttle's per-IP bucket key only, never authorization; a web app's header is trusted only with the shared secret; otherwise `remoteAddr`, which `server.forward-headers-strategy: native` resolves from the router-appended `X-Forwarded-For`.

- [ ] **Step 4: Run the resolver test — expect PASS** (5 tests).

- [ ] **Step 5: Wire the endpoint.** Add `private val clientIp: ClientIp` to `MandateEndpoints`' constructor and change the create call to `service.create(request, clientIp.of(http))`. No other endpoint changes.

- [ ] **Step 6: Write the failing endpoint test** `TrustedClientIpEndpointTest` (a new class so its throttle starts fresh), with a trimmed valid LISTING request and one method that walks the buckets:
```kotlin
@TestPropertySource(
    properties = [
        "ndopify.mail.verification.provider=ses",
        "ndopify.mail.verification.throttle.per-ip-per-hour=1",
        "ndopify.mail.verification.throttle.daily-cap=1000",
        "ndopify.forwarded-client-ip.secret=test-secret",
    ],
)
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/CreateMandateEndpoint.sql"])
class TrustedClientIpEndpointTest : TenantAwareEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var verifier: EmailVerifier

    private val request = CreateMandateRequest(
        propertyCategory = PropertyCategory.RESIDENTIAL,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighbourhoodIds = listOf(111L),
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = "2",
        area = 75,
        price = Money(amount = 150000, "XAF", PeriodicityType.MONTHLY),
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        availableFrom = LocalDate.of(2026, 11, 3),
        firstName = "Visitor",
        lastName = "Test",
        email = "visitor@example.com",
        whatsappNumber = "+237671234567",
    )

    private fun post(email: String, ip: String?, secret: String?) {
        val headers = HttpHeaders()
        if (ip != null) headers.set(HttpHeader.FORWARDED_CLIENT_IP, ip)
        if (secret != null) headers.set(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
        val response = rest.exchange(
            "/v1/mandates",
            HttpMethod.POST,
            HttpEntity(request.copy(email = email), headers),
            CreateMandateResponse::class.java,
        )
        assertEquals(HttpStatus.OK, response.statusCode)
    }

    @Test
    fun `the trusted visitor address is the per-IP bucket`() {
        doReturn(EmailVerification(1.0, VerificationReason.NONE)).whenever(verifier).verify(any())

        post("a@example.com", "203.0.113.7", "test-secret") // first visitor, first call: verified
        post("b@example.com", "203.0.113.7", "test-secret") // same bucket is spent: skipped
        post("c@example.com", "198.51.100.9", "test-secret") // second visitor: its own bucket, verified
        post("d@example.com", "192.0.2.1", "wrong") // untrusted: remoteAddr bucket, first call, verified
        post("e@example.com", "192.0.2.2", "wrong") // same remoteAddr bucket is spent: skipped

        verify(verifier, times(1)).verify("a@example.com")
        verify(verifier, never()).verify("b@example.com")
        verify(verifier, times(1)).verify("c@example.com")
        verify(verifier, times(1)).verify("d@example.com")
        verify(verifier, never()).verify("e@example.com")
    }
}
```

- [ ] **Step 7: Run it — expect PASS** (the resolver's own red-first test is `ClientIpTest`; this class pins the endpoint wiring and the throttle's two buckets):
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TrustedClientIpEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS after steps 3 and 5.

- [ ] **Step 8: Configuration.**
  - `application.yml`: under `server:`, add `forward-headers-strategy: native` with the same two-line comment the web apps use; under `ndopify:`, add `forwarded-client-ip: { secret: local-dev-forwarded-client-ip-secret }`.
  - `application-test.yml` and `application-prod.yml`: under `ndopify:`, add `forwarded-client-ip: { secret: ${FORWARDED_CLIENT_IP_SECRET} }` (no default).

- [ ] **Step 9: Replace the `ndopify-server/AGENTS.md` platform line** ("There is no per-IP limit worth trusting: behind Heroku's router the client address is a client-supplied `X-Forwarded-For`.") with this shorter line, keeping `X-Forwarded-Client-IP` in backticks:
```
- Per-IP buckets count the real visitor: a web app's authenticated `X-Forwarded-Client-IP`, else the router's address.
```
Run `python3 .github/tools/check_agents.py` and expect it to pass (the file stays under 16,000 B).

- [ ] **Step 10: Run the module's touched tests and the format check**
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ClientIpTest,TrustedClientIpEndpointTest,CreateMandateEmailEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (the endpoint tests need local MySQL and SMTP on localhost:1025).

- [ ] **Step 11: Commit**
```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/util/http/ClientIp.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/resources/application-test.yml \
  modules/ndopify-server/src/main/resources/application-prod.yml \
  modules/ndopify-server/AGENTS.md \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/util/http/ClientIpTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/TrustedClientIpEndpointTest.kt
git commit -m "feat(server): count each visitor by their real IP (#677)" -m "Refs #677"
```

---

### Task 3: Bound the throttle's remembered addresses

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottle.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottleTest.kt`

**Interfaces:**
- Produces: the constructor gains `@param:Value("\${ndopify.mail.verification.throttle.max-ips}") private val maxIps: Int` (last parameter).
- Consumes: nothing new.

- [ ] **Step 1: Update the existing throttle tests' constructor calls** to pass a `maxIps` (e.g. `EmailVerificationThrottle(clock, 20, 1000, 1000)`) and add the failing bounded test:
```kotlin
@Test
fun `the remembered addresses stay bounded`() {
    val throttle = EmailVerificationThrottle(clock, perIpPerHour = 1, dailyCap = 1000, maxIps = 2)

    assertTrue(throttle.tryAcquire("A"))
    assertTrue(throttle.tryAcquire("B"))
    assertFalse(throttle.tryAcquire("A")) // A's window is full and still remembered
    assertTrue(throttle.tryAcquire("C")) // evicts the least-recently-used address
    assertTrue(throttle.tryAcquire("B")) // B was evicted, so its window is fresh
}
```

- [ ] **Step 2: Run the tests — expect a compilation failure / the bounded test to fail**:
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EmailVerificationThrottleTest' -Dsurefire.failIfNoSpecifiedTests=false`

- [ ] **Step 3: Implement the bound.** Replace the `mutableMapOf` with an access-ordered `LinkedHashMap`, add the constructor parameter, and evict the eldest after inserting:
```kotlin
private val windows = LinkedHashMap<String, ArrayDeque<Instant>>(16, 0.75f, true)
...
        if (ip != null) {
            val window = windows.getOrPut(ip) { ArrayDeque() }
            val since = now.minus(Duration.ofHours(1))
            while (window.isNotEmpty() && window.first().isBefore(since)) {
                window.removeFirst()
            }
            if (window.size >= perIpPerHour) return false
            window.addLast(now)
            while (windows.size > maxIps) {
                val eldest = windows.keys.iterator()
                if (!eldest.hasNext()) break
                eldest.next()
                eldest.remove()
            }
        }
```
Update the class KDoc: the per-IP window is over the last hour, the daily counter is global, and at most `max-ips` addresses are remembered (the least-recently-used is forgotten first). The address is the one `ClientIp` resolves; a direct caller cannot choose it. Add `max-ips: 1000` under `ndopify.mail.verification.throttle` in `application.yml`.

- [ ] **Step 4: Run the tests — expect PASS** (all existing tests plus the bounded one).

- [ ] **Step 5: Run the touched tests and the format check**
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EmailVerificationThrottleTest,EmailVerificationServiceTest,TrustedClientIpEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 6: Commit**
```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottle.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/verification/EmailVerificationThrottleTest.kt
git commit -m "feat(server): bound the e-mail verification throttle's remembered addresses (#677)" -m "Refs #677"
```

---

### Task 4: Wire the interceptor into the three web apps

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/RestConfiguration.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/RestConfiguration.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/RestConfiguration.kt`
- Modify each of the three apps' `application.yml`, `application-test.yml`, `application-prod.yml`

**Interfaces:**
- Consumes: `ForwardedClientIpClientHttpRequestInterceptor` (Task 1).
- Produces: every `RestClient.Builder` of each app sends `X-Forwarded-Client-IP` and its secret while a request is bound.

- [ ] **Step 1: Add the secret parameter and the customizer** to each app's `RestConfiguration`, in the same shape:
```kotlin
@param:Value("\${ndopify.forwarded-client-ip.secret}") private val forwardedClientIpSecret: String,

@Bean
fun forwardedClientIpRestClientCustomizer(): RestClientCustomizer =
    RestClientCustomizer { builder ->
        builder.requestInterceptor(ForwardedClientIpClientHttpRequestInterceptor(forwardedClientIpSecret))
    }
```
Import `com.wutsi.ndopify.web.core.client.ForwardedClientIpClientHttpRequestInterceptor`.

- [ ] **Step 2: Configuration.** In each app's `application.yml`, add under `ndopify:`:
```yaml
    forwarded-client-ip:
        secret: local-dev-forwarded-client-ip-secret
```
In each app's `application-test.yml` and `application-prod.yml`, add under `ndopify:`:
```yaml
    forwarded-client-ip:
        secret: ${FORWARDED_CLIENT_IP_SECRET}
```
In `modules/ndopify-web/src/main/resources/application.yml`, also add to its `server:` block the same comment and `forward-headers-strategy: native` that `ndopify-partner-central` already has.

- [ ] **Step 3: Verify each app compiles and its suite passes** (the full ktlint/coverage gate is Task 5):
```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test
mvn -Pfast -pl modules/ndopify-web -am test
mvn -Pfast -pl modules/ndopify-esignature -am test
```
Expected: PASS. (The interceptor's behaviour is pinned by Task 1; this step proves each app's configuration resolves and the wiring compiles and boots.)

- [ ] **Step 4: Commit**
```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/RestConfiguration.kt \
  modules/ndopify-partner-central/src/main/resources/application.yml \
  modules/ndopify-partner-central/src/main/resources/application-test.yml \
  modules/ndopify-partner-central/src/main/resources/application-prod.yml \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/RestConfiguration.kt \
  modules/ndopify-web/src/main/resources/application.yml \
  modules/ndopify-web/src/main/resources/application-test.yml \
  modules/ndopify-web/src/main/resources/application-prod.yml \
  modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/RestConfiguration.kt \
  modules/ndopify-esignature/src/main/resources/application.yml \
  modules/ndopify-esignature/src/main/resources/application-test.yml \
  modules/ndopify-esignature/src/main/resources/application-prod.yml
git commit -m "feat(npc,web,esignature): forward the visitor's address to the server (#677)" -m "Refs #677"
```

---

### Task 5: Full verification

- [ ] **Step 1: Run the whole reactor verification**
`mvn verify -Dheadless=true`
Expected: BUILD SUCCESS (ktlint, all tests, the coverage gate; the server endpoint tests need local MySQL on `root` with no password and SMTP on `localhost:1025`).

- [ ] **Step 2: Audit the header and secret paths.**
```bash
grep -rn "FORWARDED_CLIENT_IP\|forwarded-client-ip" modules/ndopify-dto/src modules/ndopify-web-core/src modules/ndopify-server/src modules/ndopify-partner-central/src modules/ndopify-web/src modules/ndopify-esignature/src
```
Expect the constants only in `HttpHeader`, the interceptor, `ClientIp`, the `RestConfiguration`s and the YAMLs; no log line prints the secret or the address.

- [ ] **Step 3: Audit the old claim.** `grep -rn "no per-IP limit worth trusting\|spoofed.*X-Forwarded-For" modules` prints nothing (the server `AGENTS.md` line and both KDocs were rewritten).

---

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run them on TEST after the deployment, with the `FORWARDED_CLIENT_IP_SECRET` set on all four apps. AC1/AC2 need two real client addresses and the verification log or cache; AC3/AC4 need a terminal and the process's configuration; AC5 is a walk of the public forms.

```yaml
- ac: AC1
  type: manual
  title: Each visitor gets their own verification budget through a web app
  expect:
    - One visitor's public-form submissions through Partner Central do not stop a second visitor, from a different address, from being verified within the same hour.
    - The second visitor's first submission in the hour reaches the verifier (a valid address is accepted and cached), rather than being skipped as "budget spent".
  note: no runner on — the project profile configures no qa.ui/qa.api; needs two real client addresses and the SES verification log/cache.

- ac: AC2
  type: manual
  title: A direct caller cannot choose the address it is counted under
  expect:
    - Twenty direct POSTs to TEST's /v1/mandates in one hour, each with a different fabricated X-Forwarded-For, leave the 21st unverified: the budget was spent under the address Heroku's router observed.
    - A fresh hour with no forged header spends that same address's budget again.
  note: no runner on — needs 20+ direct requests and the verification log; the resolver and endpoint tests pin the same behaviour.

- ac: AC3
  type: manual
  title: A forwarded address is honored only with the shared secret
  expect:
    - A POST carrying X-Forwarded-Client-IP plus the configured secret is counted under that address.
    - The same POST with a wrong or missing secret is counted under the router-observed address instead.
  note: no runner on — the header path is internal; ClientIpTest and TrustedClientIpEndpointTest pin both branches.

- ac: AC4
  type: manual
  title: The throttle's memory stays bounded
  expect:
    - Under sustained traffic from many distinct addresses, the server stays healthy (its health check keeps answering 200) and never remembers more addresses than the configured maximum.
  note: process memory is not observable from TEST; EmailVerificationThrottleTest pins the maximum and the eviction order.

- ac: AC5
  type: manual
  title: No user-visible change
  expect:
    - The public wizards, the listing-interest form, sign-in and every page render and behave exactly as before the deployment.
    - No page, form field, route or response field was added, removed or reworded.
  note: no runner on — the change is server-side; walk the public forms once on TEST.
```
