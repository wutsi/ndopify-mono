# Filter public-form bots and cap every new search — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every public data-creating form silently rejects simple bots (a honeypot plus a minimum fill time), and the per-customer daily cap of three new searches applies on every path that creates one, with a refused visitor landing on the form's usual confirmation and nothing created.

**Architecture:** `ndopify-web-core` gains the one shared anti-bot rule (`FormGuard`: the three-second minimum and the honeypot/elapsed predicates). The Partner Central wizards (`find-property`, `offer-property`, `join`) keep the run's start in their HTTP session and check it plus the review form's honeypot at `POST .../review`; `ndopify-web` checks the listing form's hidden start timestamp and its existing honeypot. `ndopify-server` moves its existing `MANDATE_RATE_LIMITED` count out of the listing-origin branch so it counts every new `SEARCH`, and the two search paths map that 409 to the same confirmation the listing page already shows.

**Tech Stack:** Kotlin 2 / Spring Boot 3 (server + Thymeleaf BFFs), Thymeleaf, `kotlin.test` + `mockito-kotlin`, `MockMvc` (standalone) and the real Thymeleaf engine, `TestRestTemplate` against MySQL for the endpoint test.

**Spec:** the story `https://github.com/wutsi/ndopify-mono/issues/675`; its acceptance criteria AC1–AC8 are the contract. UI: no, so there is no prototype to port.

## Global Constraints

- **One shared rule (SOC-3, DRY-4):** the minimum fill time and the honeypot/elapsed predicates live in `ndopify-web-core`, the module the repository designates for shared web code; never copy them into an app.
- **One threshold (DRY-1):** `FormGuard.MIN_FILL_MILLIS = 3_000L` is the only definition. The apps reference it; none restates the number.
- **One cap (DRY-1, KISS-1):** `ndopify-server` keeps the single `MAX_NEW_SEARCHES_PER_DAY` count and `MANDATE_RATE_LIMITED` code; the web apps only translate a 409 into the confirmation, never count locally.
- **Silent refusal (SEC-5):** a suspected bot or a capped request is never answered with an error page, a distinct toast, or a message naming the check; it lands on the form's usual confirmation. The honeypot value and the elapsed time are never echoed, logged or stored (SEC-4).
- **No JavaScript (WEB-1, WEB-2):** every guard works server-side; the hidden fields are ordinary form inputs, and the pages keep working with scripts disabled.
- **Accessible hidden field (A11Y-3):** the honeypot sits in a `visually-hidden` block, its wrapper is `aria-hidden="true"`, and its input is `tabindex="-1"` and `autocomplete="off"`; a keyboard or screen-reader user cannot reach it.
- **Tenant-bounded (TEN-2):** the cap counts a customer in the current tenant; no cross-tenant count, no hand-written predicate.
- **No new contract, migration or dependency (API-3, DATA-3, YAGNI-1):** the request/response DTOs, the database and `pom.xml` do not change; no CAPTCHA or third-party service.
- **Tests (TDD-2, TDD-3):** public behaviour through the controller/service surface, `kotlin.test` assertions and `mockito-kotlin` mocks, as the module `AGENTS.md`s prescribe.
- **Style (DOC-3):** French user-visible text, English code and comments; a KDoc says why the guard is here and why a missing start fails open, not what the line does.

## Review Focus

1. **A real visitor rejected silently.** A three-second threshold that starts too late, browser autofill on the listing form, or a wizard session that lost its start must not refuse a form a person filled. The start is recorded when the run begins (wizard) or the page renders (listing), and a missing wizard start is not evidence (fail-open); the tests pin both.
2. **The cap counting the wrong thing.** A `LISTING` mandate or an interest attached to an existing search must not consume the search quota, and the count is the tenant's own customer. The tests create a listing and an attach under a spent quota.
3. **A refused submission revealing the check.** The wizard's 409, the honeypot and the too-fast path must all render the same confirmation, never the "Envoi impossible" error; the tests assert the redirect and the created-nothing.
4. **The honeypot becoming visible or focusable.** `aria-hidden`, `tabindex="-1"`, no focusable control; the template tests assert the wrapper and the input attributes.
5. **The confirmation copy lying to a real visitor.** A real submission keeps the server's window and masked address; only the no-response paths omit the window. The template tests assert the window is shown for 72 and absent for 0.

---

## File Structure

**`ndopify-web-core`** — `service/FormGuard.kt` (the shared threshold and predicates) and its unit test.

**`ndopify-server`** — `mandate/server/service/MandateService.kt` (the cap applies to every new `SEARCH`); its unit and endpoint tests.

**`ndopify-partner-central`** — `ui/common/FormGuardForm.kt` (the review form's bound honeypot); `FindPropertyController`, `OfferPropertyController`, `JoinController` (record the run's start in the session, refuse at review, map the search 409); `templates/find-property.html`, `templates/offer-property.html`, `templates/join.html` (the review honeypot and the conditional confirmation window). The `Pending<Thing>` answers are untouched: the start is a session attribute keyed per wizard.

**`ndopify-web`** — `ui/listing/ListingInterestForm.kt` (the posted start), `ui/listing/ListingController.kt` (the refusal), `templates/listing.html` (the hidden start input).

---

### Task 1: The shared anti-bot rule in web-core

**Files:**
- Create: `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/FormGuard.kt`
- Test: `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/FormGuardTest.kt`

**Interfaces:**
- Produces: `object FormGuard` with `const val MIN_FILL_MILLIS: Long = 3_000L`, `fun isHoneypotFilled(value: String?): Boolean`, `fun isTooFast(startedAt: Long, now: Long): Boolean`, `fun markStart(session: HttpSession, key: String, now: Long)`, `fun startOf(session: HttpSession, key: String): Long`. Tasks 3–6 call these exact names.

- [ ] **Step 1: Write the failing test**

```kotlin
class FormGuardTest {
    @Test fun `a filled honeypot is a suspected bot`() {
        assertTrue(FormGuard.isHoneypotFilled("spam"))
        assertFalse(FormGuard.isHoneypotFilled("  "))
        assertFalse(FormGuard.isHoneypotFilled(null))
    }

    @Test fun `a submission under the minimum fill time is too fast`() {
        val now = 1_800_000_000_000L
        assertTrue(FormGuard.isTooFast(now - 2_999, now))
        assertFalse(FormGuard.isTooFast(now - FormGuard.MIN_FILL_MILLIS, now))
    }

    @Test fun `an unknown start is not evidence`() {
        assertFalse(FormGuard.isTooFast(0, 1_800_000_000_000L))
    }

    @Test fun `the start is the first mark only`() {
        val session = MockHttpSession()
        FormGuard.markStart(session, "form", 1_000)
        FormGuard.markStart(session, "form", 2_000)
        assertEquals(1_000, FormGuard.startOf(session, "form"))
        assertEquals(0, FormGuard.startOf(MockHttpSession(), "form"))
    }
}
```

- [ ] **Step 2: Run it and watch it fail**

Run: `mvn -Pfast -pl modules/ndopify-web-core -am test -Dtest='FormGuardTest'`
Expected: compilation failure, `FormGuard` unresolved.

- [ ] **Step 3: Implement `FormGuard`**

One `object` in `com.wutsi.ndopify.web.core.service`; KDoc states that it is the public forms' shared heuristic, that `MIN_FILL_MILLIS` is the one threshold, and that `startedAt == 0` means unknown and is not evidence. The start helpers keep a wizard's first render time in its HTTP session, so the `Pending<Thing>` answers stay untouched.

```kotlin
object FormGuard {
    const val MIN_FILL_MILLIS: Long = 3_000L

    fun isHoneypotFilled(value: String?): Boolean = !value.isNullOrBlank()

    fun isTooFast(startedAt: Long, now: Long): Boolean =
        startedAt > 0 && now - startedAt < MIN_FILL_MILLIS

    fun markStart(session: HttpSession, key: String, now: Long) {
        if (session.getAttribute(key) == null) session.setAttribute(key, now)
    }

    fun startOf(session: HttpSession, key: String): Long =
        (session.getAttribute(key) as? Long) ?: 0L
}
```

- [ ] **Step 4: Run it and watch it pass**

Run: `mvn -Pfast -pl modules/ndopify-web-core -am test -Dtest='FormGuardTest'`
Expected: PASS (4 tests).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/FormGuard.kt modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/FormGuardTest.kt
git commit -m "feat(web-core): add the public forms' shared anti-bot rule" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

### Task 2: Cap every new search in the server

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/CreateMandateEndpoint.sql`

**Interfaces:**
- Consumes: today's `MAX_NEW_SEARCHES_PER_DAY` and `MANDATE_RATE_LIMITED`.
- Produces: a new `SEARCH` request (with or without `originListingId`) is capped; a `LISTING` request and an attach are not. No signature changes.

- [ ] **Step 1: Write the failing unit tests in `MandateServiceTest`**

```kotlin
@Test fun `a fourth new search from the wizard is refused`() {
    givenCustomer()
    doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

    val ex = assertFailsWith<ConflictException> {
        service.create(CreateMandateRequest(mandateType = MandateType.SEARCH, email = visitor.email))
    }

    assertEquals(ErrorCode.MANDATE_RATE_LIMITED, ex.error.code)
    verify(dao, never()).save(any())
}

@Test fun `a listing mandate is not capped`() {
    givenCustomer()
    doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

    val mandate = service.create(CreateMandateRequest(mandateType = MandateType.LISTING, email = visitor.email))

    assertEquals(1L, mandate.id)
    verify(dao, never()).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())
}
```

- [ ] **Step 2: Run them and watch them fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest'`
Expected: `a fourth new search from the wizard is refused` FAILS (no exception), because the count is still inside the origin branch.

- [ ] **Step 3: Move the count out of the origin branch**

In `MandateService.create`, delete the count/throw lines at the end of the `if (origin != null) { … }` block (the attach block keeps its early returns), and insert them after that block:

```kotlin
        // A public form can't flood an agent: any new SEARCH mandate is capped per customer, whatever created it.
        // Attaching the interest to an existing search returns above and creates nothing, so it is not counted.
        if (criteria.mandateType == MandateType.SEARCH) {
            val recent = dao.countByCustomerIdAndMandateTypeAndCreatedAtAfter(
                customerId = customer.id!!,
                mandateType = MandateType.SEARCH,
                after = Date(now.time - DAY_MILLIS),
            )
            if (recent >= MAX_NEW_SEARCHES_PER_DAY) {
                throw ConflictException(error = Error(code = ErrorCode.MANDATE_RATE_LIMITED))
            }
        }
```

Update the constant's comment ("New SEARCH mandates a customer may create in 24 h, from any public form") and the `create` KDoc sentence that says the page caps only a listing-seeded search.

- [ ] **Step 4: Run the unit tests and watch them pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateServiceTest'`
Expected: PASS, including the existing `a fourth new search within 24 hours is refused` and `attaching is not capped`.

- [ ] **Step 5: Add the endpoint test**

In `CreateMandateEndpoint.sql`, add a third customer with three recent `SEARCH` mandates (`created_at NOW()`, `status 'CLOSED'`, a distinct id each) and the party it belongs to. In `CreateMandateEndpointTest`, add:

```kotlin
@Test fun `a fourth new search is rate limited`() {
    val search = request.copy(
        mandateType = MandateType.SEARCH,
        email = "capped.visitor@gmail.com",
        whatsappNumber = "+237650000003",
    )

    val response = rest.postForEntity("/v1/mandates", search, ErrorResponse::class.java)

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
    assertEquals(ErrorCode.MANDATE_RATE_LIMITED, response.body?.error?.code)
    // The fixture's three searches are still the only ones for this customer: the fourth was not saved.
    assertEquals(3, dao.countByCustomerIdAndMandateTypeAndCreatedAtAfter(103, MandateType.SEARCH, Date(System.currentTimeMillis() - 86_400_000L)))
}
```

Use the actual customer id the fixture inserts (replace `103`) and import `java.util.Date`. Keep the existing listing `create` test green.

- [ ] **Step 6: Run the endpoint test (needs the local MySQL and SMTP)**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateMandateEndpointTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/mandate/CreateMandateEndpoint.sql
git commit -m "feat(server): cap every new search, not only a listing's" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

### Task 3: Partner Central's shared guard and the "Trouver un bien" wizard

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/common/FormGuardForm.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/find-property.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyTemplateTest.kt`

**Interfaces:**
- Produces: `data class FormGuardForm(val website: String? = null)` in `com.wutsi.ndopify.npc.ui.common` (Tasks 4 and 5 bind it too); `FindPropertyController(..., clock: Clock)` and its `START_ATTRIBUTE = "npc.find-property.started"` session key.
- Consumes: `com.wutsi.ndopify.web.core.service.FormGuard` (Task 1).

- [ ] **Step 1: Write the failing controller tests**

In `FindPropertyControllerTest`, change `setUp` to build the controller with `Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC)` and keep that `clock` in a field. Add:

```kotlin
@Test fun `a filled honeypot shows the confirmation without creating anything`() {
    session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
    val result = mvc.perform(post("/find-property/review").param("website", "spam").session(session)).andReturn()
    assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
    verify(mandateClient, never()).create(any())
    val submitted = session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE) as SubmittedMandate
    assertEquals(true, submitted.confirmationRequired)
    assertEquals(0, submitted.confirmationTtlHours)
    assertNull(pending())
}

@Test fun `a submission before the minimum fill time is suspected`() {
    session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
    session.setAttribute(FindPropertyController.START_ATTRIBUTE, clock.millis() - 1_000)
    val result = mvc.perform(post("/find-property/review").session(session)).andReturn()
    assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
    verify(mandateClient, never()).create(any())
}

@Test fun `a capped search shows the confirmation`() {
    session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
    doThrow(conflict(ErrorCode.MANDATE_RATE_LIMITED)).whenever(mandateClient).create(any())
    val result = mvc.perform(post("/find-property/review").session(session)).andReturn()
    assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
    assertNull(pending())
}
```

Add the helper next to the existing `badRequest`:

```kotlin
private fun conflict(code: String): HttpClientErrorException {
    val ex = HttpClientErrorException(HttpStatus.CONFLICT)
    ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
    return ex
}
```

- [ ] **Step 2: Run them and watch them fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyControllerTest'`
Expected: FAIL (controller constructor arity, no guard, 409 surfaces as the error step).

- [ ] **Step 3: Add the shared form**

Add `FormGuardForm` in `ui/common`:

```kotlin
/** The hidden anti-bot fields of a wizard's final review form. */
data class FormGuardForm(val website: String? = null)
```

- [ ] **Step 4: Record the start and refuse at review**

In `FindPropertyController`:
- Add `private val clock: Clock` to the constructor, and `const val START_ATTRIBUTE = "npc.find-property.started"`.
- In `show`, for the new-run branch (`requestedStep == null`), reset the start with `session.setAttribute(START_ATTRIBUTE, clock.millis())`; for any other branch call `FormGuard.markStart(session, START_ATTRIBUTE, clock.millis())`, so a step opened without the entry point still gets a start.
- Change `submit` to `fun submit(@ModelAttribute guard: FormGuardForm, session: HttpSession, model: Model): String`.
  After the `firstIncompleteStep()` check, add:
  `if (FormGuard.isHoneypotFilled(guard.website) || FormGuard.isTooFast(FormGuard.startOf(session, START_ATTRIBUTE), clock.millis())) return confirmation(pending, session)`.
- Add `private fun confirmation(pending: PendingMandate, session: HttpSession): String`: remove `PendingMandate.SESSION_ATTRIBUTE` and `START_ATTRIBUTE`, set `SubmittedMandate(email = pending.email.orEmpty(), whatsappNumber = pending.whatsappNumber.orEmpty(), preferredContactPeriod = pending.preferredContactPeriod, listingType = pending.listingType ?: ListingType.RENTAL, confirmationRequired = true, confirmationTtlHours = 0, maskedEmail = "")`, and `return redirect(STEP_CONFIRMATION)`. The success path also removes `START_ATTRIBUTE` when it removes the pending.
- In the `catch (ex: RestClientException)`, before the generic error, add
  `if (ex is HttpClientErrorException && errorCode(ex) == ErrorCode.MANDATE_RATE_LIMITED) return confirmation(pending, session)`.

The KDoc of `submit` names the three refusals (honeypot, too fast, cap) and says they land on the confirmation.

- [ ] **Step 5: Write the failing template tests and run them**

In `FindPropertyTemplateTest`, build the controller with the same fixed `Clock`, and add assertions:
- `GET /find-property?step=review` renders `input[name=website]` inside `div[aria-hidden=true].visually-hidden` with `tabindex="-1"`.
- `GET /find-property?step=confirmation` with a `SubmittedMandate` of `confirmationTtlHours = 0` contains `Ouvrez l'e-mail envoyé à` and not `Sans confirmation sous`.
- The same render with `72` contains `Sans confirmation sous 72`.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyTemplateTest'`
Expected: FAIL (no honeypot in the review form; the confirmation always shows the window).

- [ ] **Step 6: Update the template**

In the review `<form>` of `find-property.html`, before the submit button, add the honeypot block (Task 3's Review Focus test pins it):

```html
<!--/* Honeypot: a bot fills it, a person never sees it. A filled one creates nothing. */-->
<div aria-hidden="true" class="visually-hidden">
    <label for="website">Site web</label>
    <input autocomplete="off" id="website" name="website" tabindex="-1" type="text">
</div>
```

In the confirmation section, wrap the window sentence in `<th:block th:if="${confirmationTtlHours != null && confirmationTtlHours > 0}">…</th:block>`, leaving "Ouvrez l'e-mail envoyé à …" always shown. Re-run the template test; it passes.

- [ ] **Step 7: Run the controller and template tests together**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyControllerTest,FindPropertyTemplateTest'`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/common/FormGuardForm.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty \
  modules/ndopify-partner-central/src/main/resources/templates/find-property.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty
git commit -m "feat(npc): guard the find-property wizard and map the search cap" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

### Task 4: Guard the "Proposer un bien" wizard

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer-property.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyTemplateTest.kt`

**Interfaces:**
- Consumes: `FormGuardForm` (Task 3), `FormGuard` (Task 1); the controller already has a `Clock`.
- Produces: `OfferPropertyController.START_ATTRIBUTE = "npc.offer-property.started"`; the same guard on `POST /offer-property/review`. This wizard creates a `LISTING`, so it has no 409 mapping.

- [ ] **Step 1: Write the failing controller tests**

Mirror Task 3's honeypot and too-fast tests in `OfferPropertyControllerTest`, using its existing fixed `clock`:
- a filled `website` → `redirect:/offer-property?step=confirmation`, `verify(mandateClient, never()).create(any())`, `SubmittedMandate.confirmationRequired == true` and `confirmationTtlHours == 0`;
- `session.setAttribute(OfferPropertyController.START_ATTRIBUTE, clock.millis() - 1_000)` → the same redirect and no create.

- [ ] **Step 2: Run them and watch them fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferPropertyControllerTest'`
Expected: FAIL.

- [ ] **Step 3: Implement the guard**

Add `const val START_ATTRIBUTE = "npc.offer-property.started"`; in `show`, reset it with `session.setAttribute(START_ATTRIBUTE, clock.millis())` on the new-run branch and `FormGuard.markStart(...)` otherwise; `submit` takes `@ModelAttribute guard: FormGuardForm` and, after the completeness check, returns `confirmation(pending, session)` when `FormGuard.isHoneypotFilled(guard.website) || FormGuard.isTooFast(FormGuard.startOf(session, START_ATTRIBUTE), clock.millis())`. Add the same `confirmation` helper as Task 3 (it also removes `START_ATTRIBUTE`), and remove `START_ATTRIBUTE` on the success path where the pending is removed.

- [ ] **Step 4: Write the failing template tests and run them**

In `OfferPropertyTemplateTest`, assert the review form renders `input[name=website]` inside `div[aria-hidden=true].visually-hidden` with `tabindex="-1"`, and that the confirmation shows the window for 72 and omits it for 0.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferPropertyTemplateTest'`
Expected: FAIL.

- [ ] **Step 5: Update the template and run both tests**

Add the same honeypot block to the review form of `offer-property.html`, and wrap its window sentence (`Sans confirmation sous … votre bien n'est pas proposé aux agents.`) in the same `confirmationTtlHours > 0` block.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferPropertyControllerTest,OfferPropertyTemplateTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty \
  modules/ndopify-partner-central/src/main/resources/templates/offer-property.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty
git commit -m "feat(npc): guard the offer-property wizard" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

### Task 5: Guard "Rejoindre" (agent registration)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/join/JoinController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/join.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt`

**Interfaces:**
- Consumes: `FormGuardForm` (Task 3), `FormGuard` (Task 1).
- Produces: `JoinController.START_ATTRIBUTE = "npc.join.started"`; the same guard on `POST /join/review`; a refused registration shows `JoinedAgent` and creates no agent.

- [ ] **Step 1: Write the failing controller tests**

In `JoinControllerTest`, add a fixed `Clock` to the controller construction and add:
- a filled `website` → `redirect:/join?step=confirmation`, `verify(agentClient, never()).create(any())`, `session.getAttribute(JoinedAgent.SESSION_ATTRIBUTE) != null`;
- `session.setAttribute(JoinController.START_ATTRIBUTE, clock.millis() - 1_000)` → the same.

- [ ] **Step 2: Run them and watch them fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='JoinControllerTest'`
Expected: FAIL.

- [ ] **Step 3: Implement the guard**

Add `private val clock: Clock` and `const val START_ATTRIBUTE = "npc.join.started"`. At the top of `show`, call `FormGuard.markStart(session, START_ATTRIBUTE, clock.millis())` (this wizard keeps a returning run's answers, so the first view's mark stands). `submit` takes `@ModelAttribute guard: FormGuardForm`, and after the completeness check, on a filled honeypot or `FormGuard.isTooFast(FormGuard.startOf(session, START_ATTRIBUTE), clock.millis())`, removes the pending and the start, sets `JoinedAgent(email = pending.email.orEmpty())` and `return redirect(STEP_CONFIRMATION)`. The success path removes `START_ATTRIBUTE` too.

- [ ] **Step 4: Write the failing template test and run it**

In `JoinTemplateTest`, assert the review form renders `input[name=website]` inside `div[aria-hidden=true].visually-hidden` with `tabindex="-1"`. Run:

`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='JoinTemplateTest'`
Expected: FAIL.

- [ ] **Step 5: Update the template and run both tests**

Add the same honeypot block to the review form of `join.html`. Run:

`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='JoinControllerTest,JoinTemplateTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/join \
  modules/ndopify-partner-central/src/main/resources/templates/join.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join
git commit -m "feat(npc): guard the agent registration wizard" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

### Task 6: Guard the listing page's "Contacter l'agent" form's minimum time

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingInterestForm.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt`
- Modify: `modules/ndopify-web/src/main/resources/templates/listing.html`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt`

**Interfaces:**
- Consumes: `FormGuard` (Task 1).
- Produces: `ListingInterestForm.startedAt: String? = null`; the honeypot and the hidden start both feed the refusal.

- [ ] **Step 1: Write the failing controller tests**

The test's `interest(...)` helper gains a default `"startedAt" to (clock.millis() - 10_000).toString()` that a test can override. Add:

```kotlin
@Test fun `a submission before the minimum fill time shows the confirmation`() {
    val result = interest(
        "firstName" to "Awa", "lastName" to "Ndiaye", "email" to "awa.ndiaye@gmail.com",
        "whatsappNumber" to "+237650000001", "movingPeriod" to "WITHIN_1_MONTH",
        "startedAt" to clock.millis().toString(),
    )
    assertEquals("/douala/bonapriso/listing/123/appartement?interest=done#visit", result.redirectedUrl)
    verify(mandateClient, never()).create(any())
}

@Test fun `a missing start shows the confirmation`() {
    val result = interest("firstName" to "Awa", "lastName" to "Ndiaye", "email" to "awa.ndiaye@gmail.com",
        "whatsappNumber" to "+237650000001", "movingPeriod" to "WITHIN_1_MONTH", "startedAt" to "")
    assertEquals("/douala/bonapriso/listing/123/appartement?interest=done#visit", result.redirectedUrl)
    verify(mandateClient, never()).create(any())
}
```

The existing `the honeypot shows the confirmation without creating anything` and the normal tests stay, now carrying the default old `startedAt`.

- [ ] **Step 2: Run them and watch them fail**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ListingControllerTest'`
Expected: FAIL (`startedAt` unbound, no time check).

- [ ] **Step 3: Implement the start and the refusal**

- `ListingInterestForm` gains `val startedAt: String? = null`, documented as the page's render time, posted only to this app.
- In `ListingController.page(...)`, add `model.addAttribute("startedAt", clock.millis().toString())`.
- In `interest(...)`, replace the honeypot-only check with:
  ```kotlin
  val startedAt = form.startedAt?.toLongOrNull()
  if (startedAt == null || FormGuard.isHoneypotFilled(form.website) || FormGuard.isTooFast(startedAt, clock.millis())) {
      return confirmation(listing, sent = false, maskedEmail = null, ttlHours = null, redirect = redirect)
  }
  ```
- Update the controller KDoc to name the two hidden checks alongside the cap.

- [ ] **Step 4: Write the failing template test and run it**

In `ListingTemplateTest`, assert the rendered form contains `input[name=startedAt][type=hidden]` and the existing `input[name=website]`. Run:

`mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ListingTemplateTest'`
Expected: FAIL (no `startedAt`).

- [ ] **Step 5: Update the template and run both tests**

Inside the listing interest `<form>`, next to the honeypot, add
`<input name="startedAt" th:value="${startedAt}" type="hidden">`.

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ListingControllerTest,ListingTemplateTest'`
Expected: PASS.

- [ ] **Step 6: Run the whole touched modules' fast suites**

Run: `mvn -Pfast -pl modules/ndopify-web-core,modules/ndopify-partner-central,modules/ndopify-web -am test`
Expected: PASS. Then run the server suite with its local MySQL: `mvn -Pfast -pl modules/ndopify-server -am test`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing \
  modules/ndopify-web/src/main/resources/templates/listing.html \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing
git commit -m "feat(web): guard the listing interest form's fill time" \
  -m "Refs #675" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Harness: opencode\nAI-Model: deepseek/deepseek-flash#high'
```

## QA

The profile configures no `qa` block (`qa.ui`/`qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run these on TEST after the deployment; a suspected-bot check needs a terminal or the browser's devtools to submit a hidden field or to submit faster than three seconds, and the cap needs three searches on one address.

```yaml
- ac: AC1
  type: manual
  title: Every public form carries an unreachable hidden anti-bot field
  expect:
    - On the listing's "Contacter l'agent" popup, the "Trouver un bien" review, the "Proposer un bien" review and the "Rejoindre" review, the "Site web" field is not visible and Tab never lands on it.
    - A screen reader does not announce that field.
    - With JavaScript disabled, each of the four forms still submits.
  note: no runner on — the profile configures no qa.ui; needs four public forms in a browser, DevTools and a screen reader.

- ac: AC2
  type: manual
  title: A filled honeypot shows the confirmation and creates nothing
  expect:
    - Submitting each of the four forms with text in the hidden "Site web" field lands on that form's usual confirmation.
    - No new search or listing appears for the typed e-mail in the agent's offers, and no new agent account exists.
  note: no runner on — needs the hidden field in DevTools and an agent account to check what was created.

- ac: AC3
  type: manual
  title: A submission under the minimum fill time shows the confirmation and creates nothing
  expect:
    - Submitting each of the four forms less than three seconds after its first page (or the listing page) loads lands on the usual confirmation.
    - No new search, listing or agent is created for the typed e-mail.
  note: no runner on — needs a scripted submit faster than three seconds and a check of what was created.

- ac: AC4
  type: manual
  title: The daily cap applies to the wizard as to the listing page
  expect:
    - Creating three searches with one e-mail through "Trouver un bien" and then a fourth through "Trouver un bien" lands on "Demande enregistrée" and creates no fourth search.
    - Creating three searches with one e-mail and then contacting a listing whose city and type have no existing search lands on "Contacter l'agent"'s waiting confirmation and creates no fourth search.
  note: no runner on — needs three submissions on one address and a direct check that the fourth row was not created.

- ac: AC5
  type: manual
  title: Attaching to an existing search is not capped
  expect:
    - With three searches already created for one e-mail, contacting a listing whose city and type match one of them still records the interest on that existing search (the agent sees the interest), and no fourth search is created.
  note: no runner on — needs an agent view of the existing search's interest and a direct check of the search count.

- ac: AC6
  type: manual
  title: A real visitor still creates and sees today's confirmation
  expect:
    - Submitting each of the four forms with the hidden field empty and after three seconds creates the search, listing or agent.
    - A new e-mail sees the e-mail-confirmation screen with the server's window; an already-confirmed address sees the sent screen.
  note: no runner on — needs the public forms, a fresh and an already-confirmed address, and an agent account.

- ac: AC7
  type: manual
  title: Refused submissions are indistinguishable
  expect:
    - The honeypot, the too-fast submission and the fourth-search cap all land on the same confirmation screen for that form.
    - None of them shows an error message, a 409 page, or any text naming which check refused it.
  note: no runner on — needs the four paths and a visual comparison of the resulting pages.

- ac: AC8
  type: manual
  title: The server refuses the fourth direct API search
  expect:
    - With three recent searches for one customer, a direct `POST /v1/mandates` for a fourth SEARCH returns 409 with error code `MANDATE_RATE_LIMITED`.
    - The fourth search does not appear for the customer or the agent.
  note: no runner on — the profile configures no qa.api; needs curl with the tenant header and a check of the search list.
```
