# Restrict the co-brokerage share to listing mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the co-brokerage share an action of a LISTING mandate only: ndopify-server refuses a SEARCH mandate with 400 `MANDATE_NOT_LISTING`, and Partner Central shows no *Co-courtage* section or *Modifier* link on a SEARCH mandate and redirects its direct form URL back to the mandate page.

**Architecture:** A single type guard (`MandateService.ensureIsListing`) enforces the rule in ndopify-server for both the read and the write; the two endpoints keep their existing access check before it. Partner Central asks for a mandate's offer only when the mandate is a LISTING one, so a SEARCH page makes no refused call, and its form controller redirects a SEARCH mandate before validating or posting. The database, the match / proposal cards, the e-mails and the listing read are untouched.

**Tech Stack:** Kotlin, Spring Boot + Thymeleaf, Spring Data JPA, kotlin.test + mockito-kotlin, MySQL-backed endpoint tests, JUnit 5 in the web app.

**Spec:** GitHub issue #525 (enriched body and acceptance criteria) — https://github.com/wutsi/ndopify-mono/issues/525. Approved prototype: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`, `modules/ndopify-partner-central/src/main/html/v2/mandate/co-brokerage.html`, `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` and its design note in `modules/ndopify-partner-central/src/main/html/v2/README.md` (*To review #525*).

## Global Constraints

- The refusal is **400 `MANDATE_NOT_LISTING`** (`mandate:not-listing`), the existing `ndopify-dto` error code — no new error code, no DTO release, no `ndopify-dto` version bump. Its KDoc broadens from the ownership verdict alone to every LISTING-only action (#297, #525).
- Error order, both endpoints: 404 `MANDATE_NOT_FOUND` → 403 `MANDATE_ACCESS_DENIED` → 400 `MANDATE_NOT_LISTING` (a SEARCH mandate, whatever its status) → the existing 409 `MANDATE_ALREADY_CLOSED`, 409 `MANDATE_CO_BROKERAGE_LOCKED`, 400 `HTTP_INVALID_PARAMETER`, 409 `MANDATE_VERSION_CONFLICT` checks for a LISTING mandate.
- The rule exists once: `MandateService.ensureIsListing(mandate)` is the only place that decides "a LISTING mandate only". The GET endpoint and `updateCoBrokerage` both call it; do not copy the condition.
- Server-side enforcement first: the page hiding the section is not a permission (AUTH-2). Partner Central must also not *call* the endpoint for a SEARCH mandate — no refused request, no warning log.
- No schema change, no migration, no backfill, no delete: `T_MANDATE.co_brokerage_rate` and its `DEFAULT 50` stay, and a SEARCH mandate's stored value stays inert.
- The approved prototype is the baseline: port its behaviour (section absent on a SEARCH page, direct form URL redirects), do not redesign it (DS-5). No new component, token, endpoint, DTO, config key or error state.
- Every page works without JavaScript (WEB-1): the redirect is a server redirect, never a script.
- Docs ship in the same PR (DOC-3): both module `CLAUDE.md` files state the restriction; the KDoc of `MandateService.coBrokerage` / `updateCoBrokerage` and `MandateEndpoints` names the 400.
- Tests use the repository's `kotlin.test` assertions, mockito-kotlin, and the existing fixture conventions; every bug fix starts with a regression test that fails before the fix (TDD-4), asserting observable behaviour (TDD-2).
- Verification: `mvn verify` at the repository root (ktlint + tests + coverage gate; `ndopify-server` needs a local MySQL).

## Review Focus

1. **A closed or cancelled SEARCH mandate answers 400 `MANDATE_NOT_LISTING`, not 409** — the guard must run before `ensureNotClosed`, and the POST test uses a cancelled SEARCH row.
2. **A 403 still wins over the 400** — another agent's SEARCH mandate is `MANDATE_ACCESS_DENIED`, not `MANDATE_NOT_LISTING`; the access check stays before the guard on both endpoints.
3. **A SEARCH mandate's page makes no co-brokerage call at all**, and a LISTING mandate's failed read still leaves the section out with no error page.
4. **Both the GET and the POST of a SEARCH mandate's form URL redirect to the mandate page** — no form, no write, no stale "changed" notice, no 500.
5. **The converted fixtures keep every existing LISTING behaviour** — estimate, #440 lock, 409 version, closed/cancelled — and still hold a SEARCH row for the 400 and the 403-order tests; a fixture silently changed only to make a test green is a defect.
6. **Nothing else moves** — the match card, proposal card, match e-mail, Telegram message, listing read and schema are byte-identical in behaviour, and no unrelated formatting or refactor rides along.

---

### Task 1: Refuse a SEARCH mandate on the server

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt:181-218`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt:102-122`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt:98-99`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/UpdateMandateCoBrokerageEndpointTest.kt`
- Fixture: `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateCoBrokerageEndpoint.sql`
- Fixture: `modules/ndopify-server/src/test/resources/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql`

**Interfaces:**
- Produces: `MandateService.ensureIsListing(mandate: MandateEntity): Unit` — throws `BadRequestException(Error(ErrorCode.MANDATE_NOT_LISTING))` when `mandate.mandateType != MandateType.LISTING`; no-op otherwise. Task 2 does not use it; it is server-only.
- Produces: `GET|POST /v1/mandates/{id}/co-brokerage` answer 400 `MANDATE_NOT_LISTING` for a SEARCH mandate, unchanged for a LISTING one.

- [ ] **Step 1: Move the GET fixture's offer rows to LISTING and add a SEARCH row**

In `GetMandateCoBrokerageEndpoint.sql`, change `mandate_type` of rows `1`, `2`, `4`, `5`, `6`, `9` from `'SEARCH'` to `'LISTING'`, and align their contracts (`c-1`, `c-6`: `SALE_LISTING`; `c-2`, `c-4`: `LISTING`). Leave row `3` as it is. Keep row `8` (another agent's SEARCH mandate) for the 403 test. Add one SEARCH row owned by agent 20:

```sql
-- 12: a SEARCH mandate: the co-brokerage share has no effect there (#525)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, co_brokerage_rate, version, created_at, modified_at
) VALUES
    (12, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 50, 0,
     '2024-06-10 00:00:00', '2024-06-10 00:00:00');
```

- [ ] **Step 2: Write the failing GET test**

Add to `GetMandateCoBrokerageEndpointTest`:

```kotlin
@Test
fun `get - an unknown mandate is 404`() {
    val response = rest.getForEntity("/v1/mandates/999/co-brokerage", ErrorResponse::class.java)

    assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
    assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body!!.error.code)
}

@Test
fun `get - a search mandate is 400`() {
    val response = rest.getForEntity("/v1/mandates/12/co-brokerage", ErrorResponse::class.java)

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body!!.error.code)
}
```

- [ ] **Step 3: Run it to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetMandateCoBrokerageEndpointTest`
Expected: FAIL on `get - a search mandate is 400` — the response is 200 with an offer, not 400.

- [ ] **Step 4: Move the POST fixture's writable rows to LISTING and add a cancelled SEARCH row**

In `UpdateMandateCoBrokerageEndpoint.sql`, change `mandate_type` of rows `1` and `9` from `'SEARCH'` to `'LISTING'` (row `1`'s contract `c-1` becomes `SALE_LISTING`), keep row `8` as another agent's SEARCH mandate for the 403 test, and add:

```sql
-- 12: a CANCELLED SEARCH mandate: the type wins over the closed status (#525)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, co_brokerage_rate, version, created_at, modified_at
) VALUES
    (12, 1, 10, 20, 'CANCELLED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 50, 0,
     '2024-06-10 00:00:00', '2024-06-10 00:00:00');
```

- [ ] **Step 5: Write the failing POST test**

Add to `UpdateMandateCoBrokerageEndpointTest`:

```kotlin
@Test
fun `update - a cancelled search mandate is 400 and stores nothing`() {
    val response = rest.postForEntity(
        "/v1/mandates/12/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
        ErrorResponse::class.java,
    )

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body!!.error.code)
    assertEquals(50, mandateDao.findById(12).get().coBrokerageRate)
}
```

- [ ] **Step 6: Run it to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=UpdateMandateCoBrokerageEndpointTest`
Expected: FAIL on `update - a cancelled search mandate is 400 and stores nothing` — 409 `MANDATE_ALREADY_CLOSED` today, or 200 before the fixtures moved.

- [ ] **Step 7: Add the single guard to `MandateService`**

Above `coBrokerage` in `MandateService.kt`:

```kotlin
/** The co-brokerage share exists only where the flow consumes it: a LISTING mandate (#525). */
fun ensureIsListing(mandate: MandateEntity) {
    if (mandate.mandateType != MandateType.LISTING) {
        throw BadRequestException(error = Error(code = ErrorCode.MANDATE_NOT_LISTING))
    }
}
```

Call it in `updateCoBrokerage` right after `access.ensureCanUpdate(mandate)` and before `ensureNotClosed(mandate)`. Update the method's KDoc to insert `400 MANDATE_NOT_LISTING (a SEARCH mandate, whatever its status)` between the 403 and the 409 `MANDATE_ALREADY_CLOSED` in the error order.

- [ ] **Step 8: Call the guard from the GET endpoint**

In `MandateEndpoints.coBrokerage`, after `access.ensureCanUpdate(mandate)` and before `service.coBrokerage(mandate)`:

```kotlin
service.ensureIsListing(mandate)
```

Update its KDoc: the offer is "for its agent (or an admin) on a LISTING mandate", with errors in order 404 `MANDATE_NOT_FOUND` → 403 `MANDATE_ACCESS_DENIED` → 400 `MANDATE_NOT_LISTING`. Update the POST endpoint's KDoc to say it sets a LISTING mandate's share and point at the service's order.

- [ ] **Step 9: Broaden the error code's KDoc**

In `ndopify-dto`'s `ErrorCode.kt`:

```kotlin
/** The action only exists on a LISTING mandate: the ownership verdict (#297) and the co-brokerage share (#525). */
val MANDATE_NOT_LISTING = "$PREFIX:mandate:not-listing"
```

No other `ndopify-dto` change; no release is needed for a comment.

- [ ] **Step 10: Run the two endpoint test classes and the existing LISTING coverage**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetMandateCoBrokerageEndpointTest,UpdateMandateCoBrokerageEndpointTest`
Expected: PASS — every existing estimate, lock and 409 test still passes on its LISTING fixture, the two new 400 tests pass, `another agent is 403` still passes.

- [ ] **Step 11: Run ktlint on the module**

Run: `cd modules/ndopify-server && mvn validate`
Expected: `BUILD SUCCESS`.

- [ ] **Step 12: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/UpdateMandateCoBrokerageEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateCoBrokerageEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql \
  modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt
git commit -m "feat(server): refuse the co-brokerage share on a search mandate"
```

---

### Task 2: Stop reading a SEARCH mandate's offer in Partner Central

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:431-433`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: the server's 400 for a SEARCH mandate (Task 1) — this task removes the only UI caller that would trigger it.
- Produces: `MandateController` passes `coBrokerage = null` for a SEARCH mandate, so `MandateView.coBrokerage` is null and `templates/mandate.html` renders no `[data-co-brokerage]` section; a LISTING mandate keeps today's read and render.

- [ ] **Step 1: Write the failing controller tests**

Add to `MandateControllerTest` (its default `PENDING` is a SEARCH mandate; `listingMandate` is already the APPROVED LISTING fixture):

```kotlin
@Test
fun `a search mandate does not read its co-brokerage offer`() {
    mvc.perform(get("/mandates/201")).andReturn()

    verify(mandateClient, never()).coBrokerage(any())
}

@Test
fun `a listing mandate reads its co-brokerage offer`() {
    doReturn(listingMandate).whenever(mandateClient).get(201)

    mvc.perform(get("/mandates/201")).andReturn()

    verify(mandateClient).coBrokerage(201)
}
```

- [ ] **Step 2: Run them to verify the first fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: FAIL on `a search mandate does not read its co-brokerage offer` — the controller calls `coBrokerage(201)` for today's SEARCH mandate.

- [ ] **Step 3: Skip the read for a SEARCH mandate**

In `MandateController.show`, replace:

```kotlin
val coBrokerage = lookup("co-brokerage of mandate ${mandate.id}") { mandateClient.coBrokerage(mandate.id) }
```

with:

```kotlin
// A LISTING mandate's own offer: a SEARCH mandate's share is never consumed (#525), so its page never asks.
val coBrokerage = if (mandate.mandateType == MandateType.LISTING) {
    lookup("co-brokerage of mandate ${mandate.id}") { mandateClient.coBrokerage(mandate.id) }
} else {
    null
}
```

`MandateType` is already imported in this controller.

- [ ] **Step 4: Update the template tests to the new baseline**

In `MandateTemplateTest`, the four existing section tests render a SEARCH mandate today. Give each a LISTING mandate before its `coBrokerage` stub:
- `a sale's co-brokerage section reads the share, the estimate and the base` — `MANDATE.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE)`.
- `the contract terms section sits above the co-brokerage` — `MANDATE.copy(mandateType = MandateType.LISTING)`.
- `a closed mandate's co-brokerage has no modifier` — `MANDATE.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED)`.
- `a published listing's co-brokerage has no modifier` — already `mandateType = MandateType.LISTING`; keep.

Replace `no co-brokerage read renders no section` with the LISTING no-offer case and add the SEARCH no-section/no-read regression:

```kotlin
@Test
fun `a listing mandate without a readable offer renders no section`() {
    doReturn(MANDATE.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)

    val page = render(get("/mandates/201"))

    assertNull(page.selectFirst("[data-co-brokerage]"))
}

@Test
fun `a search mandate renders no section and reads no offer`() {
    doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

    val page = render(get("/mandates/201"))

    assertNull(page.selectFirst("[data-co-brokerage]"))
    verify(mandateClient, never()).coBrokerage(201)
}
```

- [ ] **Step 5: Run the controller and template tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest,MandateTemplateTest`
Expected: PASS — the LISTING tests render the section, the SEARCH tests render none and make no read.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show no co-brokerage section on a search mandate"
```

---

### Task 3: Redirect a SEARCH mandate's form URL in Partner Central

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageController.kt:27-110`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt`

**Interfaces:**
- Consumes: nothing from Task 2; this is the other half of the approved prototype (`mandate/co-brokerage.html?id=201` redirects).
- Produces: `GET /mandates/{id}/co-brokerage` on a SEARCH mandate redirects to `/mandates/{id}` with no flash; `POST` does the same without validating or writing; a LISTING mandate keeps the current form.

- [ ] **Step 1: Write the failing controller tests**

Add to `MandateCoBrokerageControllerTest`:

```kotlin
@Test
fun `a search mandate's form URL goes back to its page`() {
    doReturn(MANDATE).whenever(mandateClient).get(201)

    val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

    assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
    assertNull(outcome(result))
    verify(mandateClient, never()).coBrokerage(any())
}

@Test
fun `a search mandate's form post goes back and writes nothing`() {
    doReturn(MANDATE).whenever(mandateClient).get(201)

    val result = mvc.perform(form("30")).andReturn()

    assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
    assertNull(outcome(result))
    verify(mandateClient, never()).updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())
}
```

The existing tests in this class must switch their fixture to a LISTING mandate: add

```kotlin
// The form only exists for a LISTING mandate (#525); MANDATE itself is a SEARCH one.
private val listingMandate = MANDATE.copy(mandateType = MandateType.LISTING)
```

and use `listingMandate` in `setUp` and in the `assertEquals(..., model(result)["mandate"])` / closed-mandate stubs (replace `MANDATE.copy(status = ...)` with `listingMandate.copy(status = ...)`).

- [ ] **Step 2: Run them to verify the first fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateCoBrokerageControllerTest`
Expected: FAIL on `a search mandate's form URL goes back to its page` — today the SEARCH mandate renders `mandate/co-brokerage` after reading its offer.

- [ ] **Step 3: Redirect before the status, validation and write path**

In `MandateCoBrokerageController.show`, right after the mandate is loaded and before the `ACTIVE` check:

```kotlin
// Only a LISTING mandate has a share to set: a SEARCH mandate's share is never consumed (#525).
if (mandate.mandateType != MandateType.LISTING) return back(mandate.id)
```

In `save`, right after `val mandate = load(id) ?: return "redirect:/"`, and before `MandateCoBrokerageRules.errors(form)`:

```kotlin
if (mandate.mandateType != MandateType.LISTING) return back(id)
```

Update the class KDoc: the page is "the co-brokerage page of one of the agent's LISTING mandates"; a SEARCH mandate's direct URL and POST go back to its mandate page with no flash and no write. Keep `published()` and its comment; it is now only reached for a LISTING mandate (its `!= LISTING` early return stays as a defensive branch, not the new rule).

- [ ] **Step 4: Move the template test's fixture to a listing**

In `MandateCoBrokerageTemplateTest`, add the same `listingMandate = MANDATE.copy(mandateType = MandateType.LISTING)` (import `com.wutsi.ndopify.mandate.dto.MandateType`), use it in `setUp`, and in `?listingType=SALE` cases (`listingMandate.copy(listingType = ListingType.SALE)`). The form's markup and wording do not change.

- [ ] **Step 5: Run the controller and template tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateCoBrokerageControllerTest,MandateCoBrokerageTemplateTest`
Expected: PASS — the listing form renders as before, and both SEARCH tests redirect with no flash and no call.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt
git commit -m "feat(npc): redirect a search mandate's co-brokerage form URL"
```

---

### Task 4: State the restriction in both module docs

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md:404-417`
- Modify: `modules/ndopify-partner-central/CLAUDE.md:383-407`

**Interfaces:**
- Consumes: the behaviour of Tasks 1–3 (this task documents it; no code).
- Produces: the two module docs are true after the change; a future reader learns the LISTING-only rule and the 400 / redirect without reading the diff.

- [ ] **Step 1: Update the server's co-brokerage paragraph**

In the **Co-brokerage (#427)** paragraph of `modules/ndopify-server/CLAUDE.md`:
- Insert `400 MANDATE_NOT_LISTING (a SEARCH mandate, whatever its status)` after `403 MANDATE_ACCESS_DENIED` and before the 409 `MANDATE_ALREADY_CLOSED` in the error order.
- Replace the closing sentence "A SEARCH mandate, and a LISTING mandate whose listing is unpublished or absent, stay editable; …" with: "Only a LISTING mandate has the action: a SEARCH mandate's stored rate is inert and both endpoints answer 400 `MANDATE_NOT_LISTING` (#525); a LISTING mandate whose listing is unpublished or absent stays editable. The listing projection and the co-brokerage e-mail are unchanged."
- Add `(#525)` beside the restriction; keep `#427` for the feature and `#440` for the lock.

- [ ] **Step 2: Update Partner Central's *Co-courtage* paragraph**

In `modules/ndopify-partner-central/CLAUDE.md`, at the **Co-courtage (#427)** paragraph:
- Change the opening to "**Co-courtage** (#427, #525) is its own section … on a **LISTING mandate only**".
- Add, after the #440 sentence: "A SEARCH mandate has no co-brokerage share to set: its page renders no section and no *Modifier*, and `MandateController` makes no `GET /v1/mandates/{id}/co-brokerage` call for it (the server would answer 400 `MANDATE_NOT_LISTING`); a direct `GET|POST /mandates/{id}/co-brokerage` on a SEARCH mandate redirects to its mandate page with no form, no write and no flash. The form page itself is unchanged for a LISTING mandate."
- Remove or correct any sentence that says a SEARCH mandate keeps today's render.

- [ ] **Step 3: Check the docs against the code**

Run: `git diff --check && grep -n "SEARCH mandate" modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md`
Expected: no whitespace errors; every remaining "SEARCH mandate" line about co-brokerage says it is refused / absent, not editable.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs: state that the co-brokerage share is a listing mandate's"
```

---

### Task 5: Verify the whole change

**Files:** none (verification only).

- [ ] **Step 1: Run the repository verification**

Run: `mvn verify`
Expected: `BUILD SUCCESS` — ktlint, every module's tests, the coverage gate. `ndopify-server` needs the local MySQL from the root `CLAUDE.md`; if it is not running, start it and re-run.

- [ ] **Step 2: Run the web app's page-script test**

Run: `cd modules/ndopify-partner-central && mvn test`
Expected: PASS, including the `node:test` page-scripts phase. The mandate page script is unchanged by this plan; this catches an accidental template id / data-attribute drift.

- [ ] **Step 3: Confirm the unchanged surfaces**

Run: `git diff origin/main...HEAD --stat`
Expected: only the server service/endpoint/tests/fixtures, the `ErrorCode` KDoc, the Partner Central controller/tests and the two module docs. No `Match*`, `ListingCoBrokerage*`, `CoBrokerageMatchMailet`, `mandate/co-brokerage.html`, `mandate.html`, `T_MANDATE` or prototype file in the diff.

- [ ] **Step 4: Report the red → green evidence**

In the PR body, name the regression tests that failed before the fix: `get - a search mandate is 400`, `update - a cancelled search mandate is 400 and stores nothing`, `a search mandate does not read its co-brokerage offer`, `a search mandate renders no section and reads no offer`, `a search mandate's form URL goes back to its page`, `a search mandate's form post goes back and writes nothing`, plus the LISTING tests kept green.
