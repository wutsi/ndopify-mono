# A customer link that expires in 30 days, cannot be renewed and never replaces a session — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The link a customer receives in a match-proposal or visit e-mail lives 30 days, never slides, and never replaces a session the visitor already has; a signed-in customer can sign out from the match and visit pages.

**Architecture:** ndopify-server issues the link token (`MatchLinkTokenService`) with a `nonRenewable` claim and a 30-day TTL, and `AuthenticationService.refresh` refuses to re-issue it (409 `AUTH_CREDENTIALS_EXPIRED`). ndopify-web drops any `?token=` when a `JwtAuthentication` is already in the security context, and serves a form-based `POST /logout` whose control the approved prototype puts in the header of the match and visit pages. No token decode in ndopify-web: the rule is "a link never replaces a live session", decided on the security context.

**Tech Stack:** Kotlin, Spring Boot, Spring Security, Thymeleaf, JWT (`java-jwt`), JUnit 5 + `kotlin.test`, `mockito-kotlin`, MockMvc, jsoup; ktlint and JaCoCo through Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/355 — the enriched story body (context, acceptance criteria, decisions, risks). The approved prototype is part of the design: `modules/ndopify-web/src/main/html/v2/proposition.html`, `.../v2/visite.html`, `.../v2/assets/css/styles.css`, `.../v2/assets/js/main.js`, `.../v2/README.md`.

## Global Constraints

- `UI: yes`: the visible change is the `Déconnexion` control on the match (`match.html`) and visit (`visit.html`) pages only, as approved on 2026-11-28. It is a `POST` form button, never a link. `match-link.html`, `visit-link.html` and the listing page do not change.
- Sign-out lands on `/`, never back on the match or visit page (which would render `expired`).
- No `ndopify-dto` change, no `ndopify-web-core` change, no Flyway migration. A web app never decodes the link token to decide anything.
- TTLs stay configuration: `ndopify.security.access-token.ttl.match-link` in `modules/ndopify-server/src/main/resources/application.yml`, no constant in code.
- UI text is French (`Déconnexion`); code, comments, KDoc and logs are English.
- Tests: `kotlin.test` assertions, `mockito-kotlin` mocks (`mock`, `doReturn(...).whenever(...)`, `verify`, `argumentCaptor`), never `org.junit.jupiter.api.Assertions.*`. Test classes mirror the main package.
- Every commit message carries `Refs #355`.
- Run `mvn verify` in the module changed; `ndopify-server` needs local MySQL. ktlint runs at `validate`; `mvn antrun:run@ktlint-format` fixes formatting.
- Legacy links already in inboxes keep their original `exp` (a JWT cannot be revoked): `AccessTokenProperties.renewal` must keep its "a token longer than `max-lifetime` keeps its original expiry" branch, and this plan does not change it.

## Review Focus

- A link opened by a visitor who is already signed in through a **malformed** or garbage token (`/match/1?token=abc`, `/visits/1?token=%3B`) must clean the URL and render with the existing session, never `expired`.
- A visitor **without** a session and a malformed token still gets `expired` (today's behaviour), never a cookie.
- A legacy 365-day link (already sent) still signs in for the rest of its life, keeps its `exp`, and is still refused by `/v1/auth/refresh` **only if** it carries the claim — it does not, so it must NOT be refused: no migration of issued tokens.
- After `POST /logout`, the browser leaves for `/` and the next request is signed out; a page opened from the back-forward cache must not show customer data (`no-cache, must-revalidate` already applies to HTML).
- The `Déconnexion` control must not appear on the public listing page or the link-failure pages, and must stay reachable at 320/390 px (drawer's last item) and 768–1023 px (links tighten, nothing overflows).

---

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenService.kt` — the claim constant, the `create` parameter, the field read into `AccessToken`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationService.kt` — refuses to renew a link token.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchLinkTokenService.kt` — issues link tokens as non-renewable.
- `modules/ndopify-server/src/main/resources/application.yml` — `match-link: 30d`.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchController.kt`, `.../ui/visit/VisitController.kt` — drop a link token when a session is live.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/logout/LogoutController.kt` (new) — `POST /logout`.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt` — permits `POST /logout`.
- `modules/ndopify-web/src/main/resources/templates/fragments/site-header.html` + its 12 callers — the signed-in control.
- `modules/ndopify-web/src/main/assets/css/styles.css` — the control's styles, ported from the approved prototype.

---

### Task 1: The link token is non-renewable

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenService.kt:25-30,47-100,108-124`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationService.kt:44-45`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchLinkTokenService.kt:53-60`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchLinkTokenServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/RefreshAuthenticationEndpointTest.kt`

**Interfaces:**
- Produces: `AccessTokenService.CLAIM_NON_RENEWABLE = "nonRenewable"`; `AccessTokenService.create(application, userId, roles, tenantId, ttlSeconds = ..., partyId = null, issuedAt = null, sessionStartedAt = null, nonRenewable: Boolean = false): String`; `AccessToken(principal, issuedAt, expiresAt, sessionStartedAt, nonRenewable: Boolean = false)`; `AccessTokenService.getAccessToken().nonRenewable`; `AuthenticationService.refresh()` throws `ConflictException(ErrorCode.AUTH_CREDENTIALS_EXPIRED)` for such a token.
- Consumes: nothing from earlier tasks.

- [ ] **Step 1: Write the failing `AccessTokenService` test**

In `AccessTokenServiceTest.kt`:

```kotlin
@Test
fun `getAccessToken - a non-renewable token reads back as one`() {
    val issuedAt = Instant.now().minus(Duration.ofDays(2)).truncatedTo(ChronoUnit.SECONDS)
    val token = service.create(
        application = ApplicationCode.PUBLIC_PORTAL,
        userId = 111L,
        roles = emptyArray(),
        tenantId = 222L,
        partyId = 333L,
        ttlSeconds = Duration.ofDays(30).seconds.toInt(),
        issuedAt = issuedAt,
        nonRenewable = true,
    )
    doReturn("Bearer $token").whenever(request).getHeader("Authorization")

    assertTrue(service.getAccessToken().nonRenewable)
}
```

Also add `assertFalse(accessToken.nonRenewable)` to the existing `getAccessToken - ...` test that builds a renewable token (the one asserting `sessionStartedAt`).

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=AccessTokenServiceTest`
Expected: compilation failure — `nonRenewable` is not a parameter nor a field.

- [ ] **Step 3: Implement the claim**

In `AccessTokenService.kt`: add `const val CLAIM_NON_RENEWABLE = "nonRenewable"` next to `CLAIM_SESSION_STARTED_AT`; add the last parameter `nonRenewable: Boolean = false` to `create(...)` and, when true, `.withClaim(CLAIM_NON_RENEWABLE, true)`; add `val nonRenewable: Boolean = false` as the last field of the `AccessToken` data class and fill it in `getAccessToken()` from `jwt.getClaim(CLAIM_NON_RENEWABLE).asBoolean() ?: false`. Extend the KDoc: the claim is what bounds a link token, read only by `AuthenticationService.refresh`.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=AccessTokenServiceTest`
Expected: PASS.

- [ ] **Step 5: Write the failing `MatchLinkTokenService` assertion**

In `MatchLinkTokenServiceTest.kt`, both `verify(accessTokenService).create(...)` blocks gain a 9th argument `eq(true)` after the two `anyOrNull()`; the stub at line 56 gains `any()` as its 9th argument. Run `mvn test -Dtest=MatchLinkTokenServiceTest`; expect failure (8 args vs 9).

- [ ] **Step 6: Implement it in `MatchLinkTokenService.create`**

Pass `nonRenewable = true` to `accessTokenService.create(...)` (after `partyId = party.id`); update its KDoc: the token is non-renewable, so `AuthenticationService.refresh` refuses it and the customer is signed out at its 30-day mark.

- [ ] **Step 7: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=MatchLinkTokenServiceTest`
Expected: PASS.

- [ ] **Step 8: Write the failing `AuthenticationService` test**

In `AuthenticationServiceTest.kt`: add a `nonRenewable: Boolean = false` parameter to the private `token(...)` helper and pass it as `nonRenewable = nonRenewable` to `AccessToken(...)`; then add:

```kotlin
@Test
fun `refresh - a link token is never renewed`() {
    doReturn(token(now.minus(Duration.ofHours(1)), now.minus(Duration.ofHours(1)), nonRenewable = true))
        .whenever(tokenService).getAccessToken()

    assertEquals(ErrorCode.AUTH_CREDENTIALS_EXPIRED, assertFailsWith<ConflictException> { service.refresh() }.error.code)
    verify(tokenService, never()).create(any(), any(), any(), any(), any(), any(), any(), any(), any())
}
```

Update the four existing `tokenService.create(...)` stubs/verifies in this class to nine arguments (one `any()` more). Run `mvn test -Dtest=AuthenticationServiceTest`; expect failure (the service still renews).

- [ ] **Step 9: Implement the refusal**

In `AuthenticationService.refresh`, right after `val token = tokenService.getAccessToken()`, throw `ConflictException(Error(code = ErrorCode.AUTH_CREDENTIALS_EXPIRED))` when `token.nonRenewable`, before the user / membership / application lookups. Add it to the method's KDoc and error-code order: a link token is refused whatever its age, before every other code.

- [ ] **Step 10: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=AuthenticationServiceTest`
Expected: PASS.

- [ ] **Step 11: Write the failing endpoint test**

In `RefreshAuthenticationEndpointTest.kt`: add `private var nonRenewable = false`, pass `nonRenewable = nonRenewable` to `tokenService.create(...)` in `createAccessToken`, then:

```kotlin
@Test
fun `a link token is never renewed`() {
    nonRenewable = true

    val response = rest.postForEntity("/v1/auth/refresh", null, ErrorResponse::class.java)

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
    assertEquals(ErrorCode.AUTH_CREDENTIALS_EXPIRED, response.body?.error?.code)
}
```

Run: `cd modules/ndopify-server && mvn test -Dtest=RefreshAuthenticationEndpointTest` (MySQL running).
Expected: the new test fails with 200.

- [ ] **Step 12: Run it again to verify it passes**

Expected: PASS, with the four existing tests still green.

- [ ] **Step 13: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchLinkTokenService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AccessTokenServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/AuthenticationServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchLinkTokenServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/RefreshAuthenticationEndpointTest.kt
git commit -m "feat(server): never renew a customer link token" -m "Refs #355"
```

---

### Task 2: The link lives 30 days

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/application.yml:274`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/ProposeMatchEndpointTest.kt:114-121`

**Interfaces:**
- Consumes: nothing; the token's TTL stays `ndopify.security.access-token.ttl.match-link`.
- Produces: the shipped value `30d`, read by `MatchLinkTokenService` through `AccessTokenProperties.ttl("match-link")`.

- [ ] **Step 1: Write the failing test**

In `ProposeMatchEndpointTest.kt`, rename `the link lives a year` to `the link lives 30 days` and assert `Duration.ofDays(30)`:

```kotlin
@Test
fun `the link lives 30 days`() {
    rest.postForEntity("/v1/matches/1/propose", null, Any::class.java)

    assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
    val body = smtp.receivedMessages.single().content.toString()
    val token = Regex("/match/1\\?token=([A-Za-z0-9._-]+)").find(body)!!.groupValues[1]
    val jwt = JWT.decode(token)
    assertEquals(Duration.ofDays(30), Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant))
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=ProposeMatchEndpointTest#the\ link\ lives\ 30\ days`
Expected: FAIL, the difference is 365 days.

- [ ] **Step 3: Change the configuration**

In `application.yml`, set `match-link: 30d` and comment it: the customer links of the proposal and visit e-mails, `MatchLinkTokenService`; non-renewable, so it is also how long the customer stays signed in.

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=ProposeMatchEndpointTest`
Expected: PASS. `AccessTokenPropertiesTest` keeps using its own 365-day values: it tests the legacy-token branch, not the shipped config.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/ProposeMatchEndpointTest.kt
git commit -m "feat(server): make a customer link live 30 days" -m "Refs #355"
```

---

### Task 3: A link never replaces a live session

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchController.kt:96-105,173`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/visit/VisitController.kt:90-99,161`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchControllerTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitControllerTest.kt`

**Interfaces:**
- Produces: in both controllers, `private fun signedIn(): Boolean` (true when `SecurityContextHolder.getContext().authentication is JwtAuthentication`), reused by the existing `signedIn(call, model, action)` wrapper. A `?token=` on a signed-in request is never stored; the response is a 302 to `PortalLink.withoutToken(request)`.
- Consumes: nothing from earlier tasks.

- [ ] **Step 1: Write the failing match test**

In `MatchControllerTest.kt`:

```kotlin
@Test
fun `a link never replaces a live session`() {
    MatchFixtures.signIn()

    val result = request("/match/12?token=aaa.bbb.ccc&utm=mail")

    assertEquals(302, result.response.status)
    assertEquals("/match/12?utm=mail", result.response.getHeader(HttpHeaders.LOCATION))
    verify(accessTokenService, never()).set(any())
}
```

(`never()` and `any()` are already imported in this test.)

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-web && mvn test -Dtest=MatchControllerTest`
Expected: FAIL — the cookie is set and the visit is redirected, but `set` is called.

- [ ] **Step 3: Implement the rule in `MatchController.index`**

At the top of the `if (!token.isNullOrBlank())` block, before the shape check:

```kotlin
if (signedIn()) {
    // A link never replaces a live session: the token is dropped, the address cleaned, the page re-rendered as is.
    return redirect(PortalLink.withoutToken(request))
}
```

Add `private fun signedIn(): Boolean = SecurityContextHolder.getContext().authentication is JwtAuthentication` and make the existing `signedIn(call, model, action)` use it. Extend the class KDoc: a `?token=` arriving while a visitor is signed in is never kept, and why (forwarded e-mail, shared browser, no signature to compare identities).

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-web && mvn test -Dtest=MatchControllerTest`
Expected: PASS, `tokenIsStoredAndStripped` and `invalidTokenShape` still green (no session in those tests).

- [ ] **Step 5: Write the failing visit test**

In `VisitControllerTest.kt`, same shape (the class already signs in with `MatchFixtures.signIn()`):

```kotlin
@Test
fun `a link never replaces a live session`() {
    MatchFixtures.signIn()

    val result = request("/visits/9?token=aaa.bbb.ccc&cancel=done")

    assertEquals(302, result.response.status)
    assertEquals("/visits/9?cancel=done", result.response.getHeader(HttpHeaders.LOCATION))
    verify(accessTokenService, never()).set(any())
}
```

- [ ] **Step 6: Run it to verify it fails, implement, run again**

`mvn test -Dtest=VisitControllerTest` → FAIL. Apply the same block in `VisitController.index` (and the one-line `signedIn()` helper it reuses), then → PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchController.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/visit/VisitController.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchControllerTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitControllerTest.kt
git commit -m "feat(web): never let a customer link replace a live session" -m "Refs #355"
```

---

### Task 4: `POST /logout` in ndopify-web

**Files:**
- Create: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/logout/LogoutController.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/logout/LogoutControllerTest.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt:41-53`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/SecurityFilterChainTest.kt`

**Interfaces:**
- Consumes: web-core's `AccessTokenService.remove()` (already used by `HttpClientErrorHandler`).
- Produces: `LogoutController.logout(request: HttpServletRequest): String` mapped `POST /logout`, redirecting `redirect:/`; `POST /logout` is `permitAll()`.

- [ ] **Step 1: Write the failing controller test**

`LogoutControllerTest.kt`, a `MockMvcBuilders.standaloneSetup(LogoutController(accessTokenService))` class (mirror `MatchControllerTest`'s setup without the controller advice):

```kotlin
@Test
fun `signs out and goes home`() {
    val result = mvc.perform(post("/logout")).andReturn()

    assertEquals(302, result.response.status)
    assertEquals("/", result.response.getHeader(HttpHeaders.LOCATION))
    verify(accessTokenService).remove()
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-web && mvn test -Dtest=LogoutControllerTest`
Expected: compilation failure — the class does not exist.

- [ ] **Step 3: Create `LogoutController`**

```kotlin
package com.wutsi.ndopify.web.ui.logout

/**
 * Signs the customer out: drops the access-token cookie and the HTTP session, then goes home. A POST, from the
 * header's form, so that another site cannot sign the visitor out with a link (the cookie is `SameSite=Lax`, sent on a
 * GET from anywhere). ndopify-server has no revocation endpoint: the token itself stays valid until its `exp`, and a
 * link token is never renewed anyway.
 */
@Controller
@RequestMapping("/logout")
class LogoutController(private val accessTokenService: AccessTokenService) {
    @PostMapping
    fun logout(request: HttpServletRequest): String {
        request.getSession(false)?.invalidate()
        accessTokenService.remove()

        return "redirect:/"
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-web && mvn test -Dtest=LogoutControllerTest`
Expected: PASS.

- [ ] **Step 5: Write the failing security test**

In `SecurityFilterChainTest.kt`, next to `health answers without a session`:

```kotlin
@Test
fun `logout is open to a post and to nothing else`() {
    assertEquals("/", mvc().perform(post("/logout")).andReturn().response.getHeader("Location"))
    assertEquals(403, mvc().perform(get("/logout")).andReturn().response.status)
}
```

- [ ] **Step 6: Run it to verify it fails**

Run: `cd modules/ndopify-web && mvn test -Dtest=SecurityFilterChainTest`
Expected: the POST is 403 (`anyRequest().denyAll()`).

- [ ] **Step 7: Permit it**

In `SecurityConfiguration.filterChain`, after the visit matchers: `.requestMatchers(HttpMethod.POST, "/logout").permitAll()`. Leave `logout { customizer -> customizer.disable() }` in place: this is our controller, not Spring's.

- [ ] **Step 8: Run it to verify it passes**

Run: `cd modules/ndopify-web && mvn test -Dtest=SecurityFilterChainTest`
Expected: PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/logout/LogoutController.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/logout/LogoutControllerTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/SecurityFilterChainTest.kt
git commit -m "feat(web): add the customer sign-out endpoint" -m "Refs #355"
```

---

### Task 5: Port the approved `Déconnexion` control

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/fragments/site-header.html:8-31`
- Modify: `modules/ndopify-web/src/main/resources/templates/match.html:34`, `.../visit.html:26` (pass `true`), and the ten other callers below (pass `false`)
- Modify: `modules/ndopify-web/src/main/assets/css/styles.css` (after the `.site-nav` rules, around line 219)
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt`

**Interfaces:**
- Consumes: `POST /logout` from Task 4.
- Produces: fragment `header(active, menuLabel, brand, signedIn)` — the fourth parameter is a `Boolean`; the `<li class="site-nav__logout">` is rendered only when it is true and the nav is rendered (`menuLabel != null`).

- [ ] **Step 1: Write the failing template tests**

In `MatchTemplateTest.kt` and `VisitTemplateTest.kt`, in a new `@Test`, render the page with the class's own helper (`render()` in `MatchTemplateTest`, `render(page())` in `VisitTemplateTest`) and assert:

```kotlin
val form = assertNotNull(doc.selectFirst("header form[action='/logout']"))
assertEquals("post", form.attr("method"))
assertEquals("Déconnexion", form.selectFirst("button")?.text())
```

In `ListingTemplateTest.kt`:

```kotlin
@Test
fun `the public listing page has no sign-out control`() {
    assertNull(render().selectFirst("header form[action='/logout']"))
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-web && mvn test -Dtest='MatchTemplateTest,VisitTemplateTest,ListingTemplateTest'`
Expected: the two page tests fail (no form); the listing one passes already.

- [ ] **Step 3: Add the fragment parameter and the control**

In `fragments/site-header.html`, change the fragment signature to `header(active, menuLabel, brand, signedIn)` and, as the last `<li>` of `#primary-nav-list`:

```html
<li class="site-nav__logout" th:if="${signedIn}">
    <form method="post" th:action="@{/logout}" data-logout>
        <button type="submit">Déconnexion</button>
    </form>
</li>
```

Update the fragment's comment: the control is the signed-in customer's, a POST form never a link, `signedIn` is passed by the match and visit pages only.

- [ ] **Step 4: Update every call site**

`true`: `templates/match.html:34`, `templates/visit.html:26`.
`false`: `templates/index.html:22`, `templates/louer.html:21`, `templates/acheter.html:23`, `templates/owner.html:20`, `templates/owner/sell.html:23`, `templates/agent.html:20`, `templates/listing.html:23`, `templates/match-link.html:20`, `templates/visit-link.html:20`, `templates/error/404.html:9`.

- [ ] **Step 5: Port the CSS from the approved prototype**

Copy the three blocks of `modules/ndopify-web/src/main/html/v2/assets/css/styles.css` named `.site-nav__logout` / `.site-nav__logout button` / `@media (min-width: 768px)` / `@media (min-width: 768px) and (max-width: 1023px)` verbatim into `modules/ndopify-web/src/main/assets/css/styles.css` after the `.site-nav` block (line ~219), keeping the comment that explains the drawer item and the 768–1023 px tightening. No new token, no new colour, no production JavaScript: the form posts `/logout` natively.

- [ ] **Step 6: Run the template tests to verify they pass**

Run: `cd modules/ndopify-web && mvn test -Dtest='MatchTemplateTest,VisitTemplateTest,ListingTemplateTest,MatchLinkTemplateTest,VisitLinkTemplateTest,Error404TemplateTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-web/src/main/resources/templates/fragments/site-header.html \
  modules/ndopify-web/src/main/resources/templates/match.html \
  modules/ndopify-web/src/main/resources/templates/visit.html \
  modules/ndopify-web/src/main/resources/templates/index.html \
  modules/ndopify-web/src/main/resources/templates/louer.html \
  modules/ndopify-web/src/main/resources/templates/acheter.html \
  modules/ndopify-web/src/main/resources/templates/owner.html \
  modules/ndopify-web/src/main/resources/templates/owner/sell.html \
  modules/ndopify-web/src/main/resources/templates/agent.html \
  modules/ndopify-web/src/main/resources/templates/listing.html \
  modules/ndopify-web/src/main/resources/templates/match-link.html \
  modules/ndopify-web/src/main/resources/templates/visit-link.html \
  modules/ndopify-web/src/main/resources/templates/error/404.html \
  modules/ndopify-web/src/main/assets/css/styles.css \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt
git commit -m "feat(web): add the sign-out control to the customer pages" -m "Refs #355"
```

---

### Task 6: Verify both modules

**Files:** none.

- [ ] **Step 1: Verify ndopify-server**

Run: `cd modules/ndopify-server && mvn verify` (MySQL running)
Expected: BUILD SUCCESS — ktlint, tests, the JaCoCo gate.

- [ ] **Step 2: Verify ndopify-web**

Run: `cd modules/ndopify-web && mvn verify` (needs network for `npm ci`)
Expected: BUILD SUCCESS.

- [ ] **Step 3: Check nothing else moved**

Run: `git diff --stat origin/<base>...HEAD` and `git status --porcelain`
Expected: only the files named by Tasks 1–5; no `ndopify-dto`, no `ndopify-web-core`, no `db/migration`, no `src/main/html` change.

- [ ] **Step 4: Commit** any ktlint fix-up only, then open the pull request (the developer agent's own procedure).

---

## Self-Review

- **Spec coverage:** AC 1 → Task 2; AC 2 → Task 1 (claim, `AuthenticationService`, endpoint test); AC 3 → Tasks 1–2 (no renewal plus 30-day expiry); AC 4 → unchanged path, kept green by Task 3's existing `tokenIsStoredAndStripped` / `invalidTokenShape` tests; AC 5 → Task 3; AC 6 → Tasks 4–5; AC 7 → the accept/reject/visit controller tests stay untouched and green; AC 8 → Global Constraints and Task 6 Step 3.
- **Type consistency:** `nonRenewable` is the field name in `AccessToken`, the `create` parameter and the claim constant `CLAIM_NON_RENEWABLE`; `signedIn()` is the helper in both controllers; the fragment's fourth parameter is `signedIn` and its call sites pass a Boolean.
- **Proportion:** five code tasks, each with its own failing test and one module's `verify`; no file rewritten wholesale.

## Review Focus → tests

Each line of *Review Focus* has its test: malformed token with a live session (Task 3), malformed token without one (existing `invalidTokenShape`), a legacy link (Task 1's `AuthenticationServiceTest` "a longer-lived token keeps its exp" stays green), sign-out (Tasks 4 and `SecurityFilterChainTest`), absence on public pages and mobile placement (Task 5's three template tests; the placement itself is the approved prototype, checked visually).
