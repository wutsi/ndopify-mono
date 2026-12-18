# Confirm a Visit on the Mandate Page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #756 · **Epic:** none · **Blocked by:** none

**Goal:** A successful confirmation of a requested visit from Partner Central's visit page (`POST /visits/{id}/schedule`, not `from=home`) redirects the agent to the visit's mandate page `/mandates/{mandateId}` with the mandate page's existing success outcome flash « Visite confirmée : le client a reçu date, adresse et code par e-mail. »; failed confirmations, the home page's inline confirmation, the server's confirmation and customer e-mail, and every other visit action stay unchanged.

**Architecture:** Partner Central only. `VisitController.schedule` redirects a successful visit-page confirmation to `/mandates/{visit.mandateId}` with the existing `visitOutcome` flash value `confirmed`, keeps the home queue's inline confirmation on `/#visits-title` with its `visitOutcomeText`, keeps every failure on `/visits/{id}`, and drops its now-unreachable visit-page `confirmed` flash copy. `MandateController.visitOutcome` words the new `confirmed` outcome into the existing `outcomeText` / `outcomeStyle` model attributes so the mandate page's existing `[data-mandate-flash]` alert (`alert--success`, `role="status"`, `tabindex="-1"`, focused by `mandate.js`) renders it server-side with no template, CSS, JavaScript, DTO or server change. The two controllers share the wire pair `visitOutcome` = `confirmed` (the value each controller's own constant already or newly names), pinned by literal assertions on both sides.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #756](https://github.com/wutsi/ndopify-mono/issues/756) — its enriched body, acceptance criteria AC1–AC6, assumptions and approved prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-18, on `main`):** [visit.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/visit.html), [mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [visit.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/visit.js), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*#756* row and *To review #756*). No PRD. Port its behavior; never edit the prototype.

## File Structure

- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt` — schedule flow: `successUrl` on `perform`, visit-page confirmation redirects to `/mandates/{visit.mandateId}` with `visitOutcome` = `confirmed` and no `visitOutcomeText`; home path builds the confirmation text; the unreachable visit-page `confirmed` flash wording, its unused parameters and imports are removed; KDocs updated.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — `VISIT_CONFIRMED = "confirmed"` constant, `visitOutcome` wording and success style, KDocs updated.
- `modules/ndopify-partner-central/src/main/resources/templates/visit.html` — template comment only: the schedule form's successful confirmation redirects to `/mandates/{mandateId}` with the mandate page's flash; other actions redirect back.
- Tests: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt`, `VisitTemplateTest.kt`, `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`.

## Global Constraints

- **Scope:** `ndopify-partner-central` only — two controllers, one template comment and their tests. No CSS, JavaScript, template markup, component, token, DTO, server, web-core, e-signature or other-module change; `docs/prototype/partner-central/v2/` is already approved and committed on `main` — do not edit it (SOC-1, SOC-4, KISS-1, YAGNI-1, BIND-1).
- **One concern per unit (SOC-1, SOC-4):** the schedule destination lives in `VisitController.schedule` / `perform`; the mandate flash wording lives in `MandateController.visitOutcome`; no new helper object, constant table or view-model property.
- **Shared wire pair pinned (DRY-1, DRY-2):** the flash attribute is `visitOutcome` and the value is `confirmed` on both sides (`VisitController.OUTCOME`/`CONFIRMED`, `MandateController.VISIT_OUTCOME`/`VISIT_CONFIRMED`); tests assert the literal key and value at the emitting and reading sides, never only each controller's own constants.
- **Reuse the shipped design (DRY-1, DRY-4, DS-1, DS-2, DS-5, DS-9):** the flash is the mandate page's existing `[data-mandate-flash]` alert (`alert--success`, `role="status"`, `tabindex="-1"`, success icon, existing tokens and `home.css` rule), already focused by `mandate.js`; no new component, variant, token, CSS or JavaScript. Copy is fixed: « Visite confirmée : le client a reçu date, adresse et code par e-mail. » (same for on-site and video visits, no call instruction) (DS-4, WEB-5).
- **Failures and other paths untouched (WEB-1, WEB-2, WEB-3, A11Y-1, A11Y-4):** failed confirmations still return to `/visits/{id}` with their existing warning/error flash; the home page's `from=home` confirmation still returns to `/#visits-title` with `visitOutcomeText`; every other visit action and the mandate page's existing `visitOutcome` wording (`scheduled` plan-visit booking, warning, error) stay unchanged. Every page still works without JavaScript.
- **Tenancy and privacy unchanged (TEN-2, PRIV-2, PRIV-19):** no data, view-model field or read change beyond skipping the home-only customer read on the visit-page path; fixtures stay synthetic.
- **Docs ship with the code (DOC-2, DOC-3):** update the `VisitController` class KDoc, the `MandateController` constant comment and `visitOutcome` KDoc, and the `visit.html` template comment whose statements become false; no `AGENTS.md` edit.
- **Tests (TDD-1, TDD-2, TDD-8):** every criterion is pinned by a controller or template test named `AC<n> - …`, using MockMvc, jsoup and `kotlin.test`; obsolete old-confirmation-flash tests are removed and every failure/home/other-action assertion stays.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + full suite including page-script tests + JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **The home queue's inline confirmation is sent to the mandate page (AC5).** `perform` gains a success destination; if the mandate URL is applied to every success, or `successUrl` overrides the `from=home` `returnUrl`, the home inline confirmation stops returning to `/#visits-title` with its `visitOutcomeText`. Pinned by the `AC5 - …` test and the kept `schedule - unreadable customer still confirms with le client` test.
2. **A failed confirmation is sent to the mandate page or loses its flash (AC4).** The mandate `successUrl` must apply only when `visitClient.schedule` succeeds; a stale visit, invalid form slot, server `VISIT_INVALID_SLOT`, `VISIT_WHATSAPP_MISSING`, changed status or server error must still return `/visits/7001` with its existing outcome flash. Pinned by the five `AC4 - …` tests, each asserting `redirectedUrl` and its outcome.
3. **The mandate page renders the wrong wording, tone or wire value (AC2, AC6).** `visitOutcome` = `confirmed` must map to the exact sentence and `outcomeStyle` = `success` (not the `else` warning branch), and the existing `scheduled` plan-visit booking sentence and warning/error cases must keep their wording. Pinned by the `AC2 - …` template test using literal `"visitOutcome"` / `"confirmed"`, the existing `contact - a scheduled visit is confirmed at the top` and `contact - a refused slot warns` tests, and the `AC1 - …` controller test asserting literal `"visitOutcome"` / `"confirmed"`.
4. **A stale statement or dead confirmation branch survives (DOC-3, SOC-1).** The visit page's old `confirmed` flash wording and its unused `customer` / `tenant` parameters and imports must go, and the `visit.html` / controller KDocs must no longer say every action redirects back to the visit page; other flash outcomes (e.g. `CODE_LOCKED`, refusals) stay. Pinned by the removed old flash tests, the kept `code locked flash` test and the `AC6 - …` test.
5. **The confirmation request or target changes (AC1, AC3).** The schedule call must send the same `ScheduleVisitRequest` (visit id, date, time, type) once to `visitClient.schedule`, using the visit's own `mandateId` from the visit read before the call — not a form value or path id; no other visit client action is invoked and the customer read is only needed for the home confirmation text. Pinned by the `AC1 - …` and `AC3 - …` tests.

---

### Task 1: Redirect a confirmed visit to its mandate page; keep failures and the home queue

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html` (comment only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`

**Interfaces:**
- Consumes: `Visit.mandateId` from the visit returned by `visitClient.get(visitId)` inside `current(...)`, `ScheduleVisitRequest`, existing `VisitController.OUTCOME = "visitOutcome"`, `VisitController.CONFIRMED = "confirmed"`, `VisitController.OUTCOME_TEXT = "visitOutcomeText"`, `VisitViews.confirmation(...)`, `perform(...)`.
- Produces: `POST /visits/{id}/schedule` on success without `from=home` returns view name `"redirect:/mandates/${visit.mandateId}"` and flashes `visitOutcome` = `"confirmed"` with no `visitOutcomeText`; on success with `from=home` returns `"redirect:/#visits-title"` with `visitOutcome` = `"confirmed"` and `visitOutcomeText` = the existing confirmation text; on any failure returns `"redirect:/visits/{id}"` (or `"redirect:/#visits-title"` for `from=home`) with the existing outcome. `perform` gains `successUrl: String? = null`, used only on success. `VisitController.flash(outcome, visit, formatter, model)` no longer words `CONFIRMED` and takes no `customer` / `tenant`.

- [ ] **Step 1: Write the failing tests in `VisitControllerTest.kt`**

Replace `schedule` with the AC1 test, add the AC3 and AC6 tests, rename the AC4/AC5 schedule tests, and add the redirect assertions:

```kotlin
@Test
fun `AC1 - confirming a visit from the visit page redirects to its mandate page`() {
    val result = mvc.perform(
        post("/visits/7001/schedule")
            .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
    ).andReturn()

    assertEquals("/mandates/204", result.response.redirectedUrl)
    assertEquals("confirmed", result.flashMap["visitOutcome"])
    assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
}

@Test
fun `AC3 - confirming a visit sends the same schedule request once`() {
    val result = mvc.perform(
        post("/visits/7001/schedule")
            .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
    ).andReturn()

    verify(visitClient, times(1)).schedule(
        7001,
        ScheduleVisitRequest(Date.from(Instant.parse("2026-11-07T09:30:00Z")), VisitType.ON_SITE),
    )
    verify(visitClient, times(1)).get(7001)
    assertEquals("/mandates/204", result.response.redirectedUrl)
}
```

Rename `schedule from the home queue comes back to the queue` to `AC5 - schedule from the home queue comes back to the queue`, and assert the literal wire value inside it:

```kotlin
assertEquals("confirmed", result.flashMap["visitOutcome"])
```

Rename the five failing-schedule tests with the `AC4 - ` prefix (`AC4 - schedule - stale slot`, `AC4 - schedule - status moved`, `AC4 - schedule - server slot`, `AC4 - schedule - video without whatsapp`, `AC4 - schedule - server error`) and add to each, before its outcome assertion:

```kotlin
assertEquals("/visits/7001", result.response.redirectedUrl)
```

Add the AC6 test (copies the parameters of the existing cancel, check-in, no-show and check-out tests):

```kotlin
@Test
fun `AC6 - the other visit actions still come back to the visit page`() {
    var result = mvc.perform(post("/visits/7001/cancel")).andReturn()
    assertEquals("/visits/7001", result.response.redirectedUrl)
    assertEquals(VisitController.REFUSED, outcome(result))

    doReturn(confirmed()).whenever(visitClient).get(7001)
    result = mvc.perform(post("/visits/7001/cancel")).andReturn()
    assertEquals("/visits/7001", result.response.redirectedUrl)
    assertEquals(VisitController.CANCELLED, outcome(result))

    doReturn(window()).whenever(visitClient).get(7001)
    result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()
    assertEquals("/visits/7001", result.response.redirectedUrl)
    assertEquals(VisitController.CHECKED_IN, outcome(result))

    result = mvc.perform(post("/visits/7001/no-show").param("reason", "CUSTOMER_ABSENT")).andReturn()
    assertEquals("/visits/7001", result.response.redirectedUrl)
    assertEquals(VisitController.NO_SHOW, outcome(result))

    doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 20 * 60_000)))
        .whenever(visitClient).get(7001)
    result = mvc.perform(post("/visits/7001/check-out").param("comment", "Client intéressé.")).andReturn()
    assertEquals("/visits/7001", result.response.redirectedUrl)
    assertEquals(VisitController.COMPLETED, outcome(result))
}
```

Remove the obsolete visit-page confirmation flash tests: `flash` and `video flash keeps the video hint` in `VisitControllerTest.kt`, and `flash` in `VisitTemplateTest.kt` (the old `CONFIRMED` wording on the visit page is no longer produced).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `AC1 - confirming a visit from the visit page redirects to its mandate page` FAILS with expected `/mandates/204` but got `/visits/7001`.

- [ ] **Step 3: Implement the schedule redirect in `VisitController.kt`**

In `schedule(...)`, keep the visit read and `returnUrl` for the home queue, compute the customer lookup and confirmation text only for `from == "home"`, and pass a visit-page success destination to `perform`:

```kotlin
val fromHome = form.from == "home"
val returnUrl = if (fromHome) "redirect:/#visits-title" else null
val visit = current(agent, visitId, redirect) { it.status == VisitStatus.REQUESTED }
    ?: return returnUrl ?: back(visitId)

val request = form.toRequest(tenantContext.getTenant(), visit.type)
    ?: return flashed(visitId, INVALID_SLOT, redirect, returnUrl)
val confirmation = if (fromHome) {
    val tenant = tenantContext.getTenant()
    val customer = lookup("customer ${visit.customerId} of visit $visitId") {
        customerClient.get(visit.customerId)
    }
    VisitViews.confirmation(request.scheduledAt, customer, tenant, TenantFormatter(tenant))
} else {
    null
}
return perform(
    visitId,
    redirect,
    CONFIRMED,
    returnUrl = returnUrl,
    successUrl = if (fromHome) null else "redirect:/mandates/${visit.mandateId}",
    flash = confirmation?.let { mapOf(OUTCOME_TEXT to it) }.orEmpty(),
    map = { ex ->
        when (errorCode(ex)) {
            "VISIT_INVALID_SLOT" -> INVALID_SLOT
            "VISIT_WHATSAPP_MISSING" -> WHATSAPP_MISSING
            else -> changed(ex)
        }
    },
) { visitClient.schedule(visitId, request) }
```

Give `perform(...)` an optional `successUrl: String? = null` after `returnUrl`, set a `var succeeded = false` before the `try`, set it `true` right after `call()`, and return:

```kotlin
return if (succeeded) successUrl ?: returnUrl ?: back(id) else returnUrl ?: back(id)
```

Update `perform`'s KDoc (or comment) to say `successUrl` overrides the destination only when `call()` succeeds; `returnUrl` is the failure destination (and the success destination when `successUrl` is null).

Remove the now-unreachable `CONFIRMED` branch from `flash(...)` (and its `at` line), drop the `customer: Customer?` and `tenant: Tenant` parameters and update its call in `show(...)` to `flash(it, visit, formatter, model)`. Remove the imports that become unused in `VisitController.kt`: `com.wutsi.ndopify.customer.dto.Customer`, `com.wutsi.ndopify.refdata.dto.Tenant`, `com.wutsi.ndopify.visit.dto.VisitType` (verify with grep before removing; `TenantFormatter`, `VisitViews` and `Visit` remain used).

Update the `VisitController` class KDoc: every action posts and redirects back to the visit page with the `[OUTCOME]` flash, except a successful confirmation submitted from the visit page (not the home queue), which redirects to the visit's mandate page `/mandates/{mandateId}` with that page's `visitOutcome` flash `confirmed`; the home queue's inline confirmation returns to the Espace agent home with its confirmation text.

Update the `templates/visit.html` Thymeleaf comment: the schedule form's successful confirmation redirects to `/mandates/{mandateId}` with the mandate page's flash (not this page's); every other action redirects back here with `"flashText"` / `"flashStyle"`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS, including the kept cancel/check-in/no-show/check-out and home-confirmation tests and the `code locked flash` template test.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/visit.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt
git commit -m "feat(npc): redirect a confirmed visit to its mandate page" -m "Refs #756"
```

---

### Task 2: Word the confirmed visit flash on the mandate page

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: the flash attribute `visitOutcome` = `confirmed` produced by `VisitController.schedule` (Task 1), read by `MandateController.show` into `model.getAttribute(VISIT_OUTCOME)` and passed to `visitOutcome(outcome, model)`; the existing mandate page `[data-mandate-flash]` alert rendered from `outcomeText` / `outcomeStyle` and focused by `mandate.js`.
- Produces: `MandateController.VISIT_CONFIRMED = "confirmed"`; `MandateController.visitOutcome` adds `VISIT_CONFIRMED` → `"Visite confirmée : le client a reçu date, adresse et code par e-mail."` with `outcomeStyle = "success"`; `VISIT_SCHEDULED`, `VISIT_INVALID_SLOT`, `VISIT_WHATSAPP_MISSING`, `CHANGED` and `FAILED` keep their existing text and style.

- [ ] **Step 1: Write the failing test in `MandateTemplateTest.kt`**

Add next to `contact - a scheduled visit is confirmed at the top`:

```kotlin
@Test
fun `AC2 - a visit confirmed from the visit page shows its success flash`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
    doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

    val page = render(get("/mandates/201").flashAttr("visitOutcome", "confirmed"))

    assertEquals(
        "Visite confirmée : le client a reçu date, adresse et code par e-mail.",
        page.selectFirst("[data-mandate-flash-text]")?.text(),
    )
    assertEquals("alert alert--success", page.selectFirst("[data-mandate-flash]")?.className())
    assertEquals("status", page.selectFirst("[data-mandate-flash]")?.attr("role"))
    assertEquals("-1", page.selectFirst("[data-mandate-flash]")?.attr("tabindex"))
    assertNull(render(get("/mandates/201")).selectFirst("[data-mandate-flash]"))
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `AC2 - a visit confirmed from the visit page shows its success flash` FAILS (no `[data-mandate-flash-text]` because `visitOutcome` ignores `"confirmed"`).

- [ ] **Step 3: Implement `VISIT_CONFIRMED` in `MandateController.kt`**

In the companion, next to the visit outcome constants, add:

```kotlin
// Confirming a requested visit from the visit page (VisitController)
const val VISIT_CONFIRMED = "confirmed"
```

and update the comment above `VISIT_OUTCOME` to cover both `MandateVisitController` (planning a visit) and `VisitController` (confirming one).

In `visitOutcome(outcome, model)`, add the branch and success style:

```kotlin
VISIT_CONFIRMED -> "Visite confirmée : le client a reçu date, adresse et code par e-mail."
```

```kotlin
when (outcome) {
    VISIT_SCHEDULED, VISIT_CONFIRMED -> "success"
    FAILED -> "error"
    else -> "warning"
}
```

Update `visitOutcome`'s KDoc to name both sources and the confirmed outcome; no change to `templates/mandate.html` is needed (`[data-mandate-flash]` already renders `outcomeText` / `outcomeStyle`, `role="status"` for success, `tabindex="-1"`, and the success icon).

- [ ] **Step 4: Run the test to verify it passes**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS, including the kept `contact - a scheduled visit is confirmed at the top` and `contact - a refused slot warns` tests.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): word the confirmed visit flash on the mandate page" -m "Refs #756"
```

---

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the browser and e-mail checks are `manual`
with the reason no runner checks them; AC4–AC6 are pinned by the module's controller and template tests. Run the
manual checks on TEST after the deployment with a signed-in agent who has a requested visit and the approved
prototype open for comparison.

```yaml
- ac: AC1
  type: manual
  title: Confirming a visit from the visit page lands on the visit's mandate page
  expect:
    - On a requested visit's page (GET /visits/{id}), submitting Confirmer with a valid slot and type lands on the visit's mandate page /mandates/{mandateId}, where {mandateId} is that visit's own mandate, and not still on /visits/{id}.
    - The URL shows the mandate page and the visit is no longer offered for confirmation; clicking the browser's back button returns to the visit page.
  note: no runner on — the profile configures no qa.ui; the redirect is server-rendered by VisitController and needs a signed-in agent with a requested visit and a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC2
  type: manual
  title: The mandate page shows a confirmation flash
  expect:
    - On arrival at /mandates/{mandateId}, the top success alert above the contact card reads exactly « Visite confirmée : le client a reçu date, adresse et code par e-mail. », with its success icon, role="status", focus on the alert, and two lines at 390 px with no horizontal scroll.
    - Reloading the mandate page shows no confirmation flash; the confirmed visit remains in Suivi des correspondances (Visite vidéo for a video visit).
    - The same flash appears after confirming an on-site visit and a video visit, with no video call instruction inside the flash.
  note: no runner on — the profile configures no qa.ui; the rendered alert, its exact copy and the one-time flash need a browser and the approved prototype for comparison.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC3
  type: manual
  title: The visit is confirmed and the customer receives the same e-mail
  expect:
    - After the confirmation, the visit reads Confirmée on the mandate page and the customer receives the same confirmation e-mail as before (date, address and 4-digit code), exactly once.
    - A double click or a reload of the visit page sends no second confirmation and no duplicate e-mail.
  note: no runner on — the real confirmation e-mail is sent by ndopify-server, which this story does not change; VisitControllerTest's AC3 test pins the same schedule request sent once.

- ac: AC4
  type: covered
  title: A failed confirmation stays on the visit page
  note: VisitControllerTest's AC4 tests post each refused or failed confirmation (invalid slot, stale visit, server VISIT_INVALID_SLOT, missing WhatsApp, server error) and assert redirectedUrl /visits/7001 and the existing warning/error outcome; TEST cannot change the controller's mapping.

- ac: AC5
  type: covered
  title: The home page's inline confirmation is unchanged
  note: VisitControllerTest's AC5 test posts from=home and asserts redirectedUrl /#visits-title, visitOutcome=confirmed and the existing visitOutcomeText; HomeTemplateTest pins the home rendering of that flash, so TEST cannot change this path.

- ac: AC6
  type: covered
  title: Every other visit action is unchanged
  note: VisitControllerTest's AC6 test asserts cancel/refuse, check-in, no-show and check-out still redirect to /visits/7001 with their outcomes, and the existing MandateTemplateTest scheduled/refused-slot tests plus MandateVisitControllerTest pin the plan-visit flash and other mappings.
```
