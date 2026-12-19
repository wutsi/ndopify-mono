# Confirm a mandate link in one click on Safari and clarify the confirmation page's titles — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #733 · **Epic:** none · **Blocked by:** none (builds on the merged #678 / #700)

**Goal:** Make a normal confirmation-link navigation confirm the mandate's e-mail address in one click on every browser, including Safari/WebKit, while keeping the recap fallback for non-navigation clients, and give `/confirm-mandate`'s H1 and state H2 a clear hierarchy on one line at desktop.

**Architecture:** One, page-scoped CSS delta in `partner-central.css` ported from the approved prototype (`body[data-page="confirm-mandate"]`: 42rem column, H1 at least the H3 step, state H2 fluid H3–H4) and one rule change in `ConfirmMandateRules` (drop the `Sec-Fetch-User` requirement; a navigation is a GET with `Sec-Fetch-Mode: navigate` and no `prefetch`/`prerender` purpose). The controller drops the `Sec-Fetch-User` header argument; no template, model, endpoint, DTO, token or JavaScript changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockMvc` with jsoup, esbuild CSS bundle checked by `BundledAssetsTest`.

**Spec:** [story #733](https://github.com/wutsi/ndopify-mono/issues/733): its enriched body, acceptance criteria AC1–AC3, assumptions and approved prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-17):** [docs/prototype/partner-central/confirm-mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/confirm-mandate.html) and its [docs/prototype/partner-central/assets/css/partner-central.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/assets/css/partner-central.css) — already the standing prototype committed on `main`: port its page-scoped heading block, never redesign it. No PRD exists.

## File Structure

- `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`: the page-scoped `confirm-mandate` heading block appended (ported from the approved prototype).
- `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`: pins the bundled page-scoped rules and the unchanged shared tokens.
- `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateTemplateTest.kt`: pins the heading markup hooks the CSS targets and the untouched alert-title states.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt`: `isUserNavigation` signature and rule without `Sec-Fetch-User`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt`: drops the `Sec-Fetch-User` header argument and updates its KDoc.
- `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRulesTest.kt` and `ConfirmMandateControllerTest.kt`: AC1/AC2 behavior and header variants.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 2 `ConfirmMandateRulesTest` (`AC1 - …`), `ConfirmMandateControllerTest` (`AC1 - …`) |
| AC2 | Task 2 `ConfirmMandateRulesTest` (`AC2 - …`), `ConfirmMandateControllerTest` (`AC2 - …`) |
| AC3 | Task 1 `ConfirmMandateTemplateTest` (`AC3 - …`), `BundledAssetsTest` (`AC3 - …`) |

## Global Constraints

- **Modules:** `modules/ndopify-partner-central` only; `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, `ndopify-esignature`, `ndopify-cli`, `DESIGN.md` and `docs/references/design/` are untouched; `docs/prototype/partner-central/` is already approved and committed on `main` — do not edit it.
- **SOC-1, SOC-4:** the navigation predicate stays in `ConfirmMandateRules`; the page's heading look stays in `partner-central.css` scoped to `body[data-page="confirm-mandate"]`; no controller view rule or template computation is added.
- **DRY-1, DRY-4:** the page-scoped rules reuse the existing `--step-h1`, `--step-h3`, `--step-h4` tokens; no second navigation predicate and no shared token value changes.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** drop the unused `secFetchUser` parameter (no dead parameter); no new filter, config key, JavaScript, template or dependency; no heading refactor of other pages.
- **TDD-1, TDD-2, TDD-4, TDD-8:** each behaviour and the CSS port start as failing tests through the public surface (Rules object, MockMvc controller, rendered Thymeleaf, bundled CSS); test names carry `AC1` / `AC2` / `AC3`; `kotlin.test` assertions and mockito-kotlin only.
- **DOC-2, DOC-3:** update the `ConfirmMandateRules.isUserNavigation` KDoc (no `Sec-Fetch-User` requirement; why) and the controller KDoc; the prototype comment already states the new rule; no `AGENTS.md` change.
- **SEC-1, SEC-2:** `Sec-Fetch-Mode` is compared case-insensitively against the single allowed value `navigate`; `Purpose`/`Sec-Purpose` tokens are matched after trimming and lowercasing; client headers stay best-effort, never an authorization; the token is never logged.
- **WEB-1, WEB-3, WEB-5:** the page stays server-rendered and works without JavaScript; the CSS is mobile-first and page-scoped, with no horizontal scroll at 390px; all visible copy stays French.
- **A11Y-1:** the document outline stays `h1` (page intro) then the state `h2`; no heading level changes.
- **DS-1, DS-2, DS-5, DS-9:** the port copies the approved prototype's page-level exception (`body[data-page="confirm-mandate"]` block) with its DS-2 label; no new token, no re-declared hex, no untouched page restyled; alert titles stay body size per `patterns.md`.

## Review Focus

1. **Another page's headings or column regress.** A rule written without the `body[data-page="confirm-mandate"]` scope, or a change to `--step-h1` / `--step-h2` / `--column`, restyles every Partner Central page. Pin: Task 1 `BundledAssetsTest` asserts the three rules are scoped and the shared tokens keep their values.
2. **The rule stops consuming the token or consumes it too often.** Removing `Sec-Fetch-User` must not accept HEAD, a headerless GET, a non-`navigate` `Sec-Fetch-Mode`, or a `prefetch`/`prerender` purpose, and must not leave the `Sec-Fetch-User` requirement in the controller call. Pin: Task 2 Rules and Controller tests for every header variant.
3. **The alert-title states change size.** The CSS child selector `[data-confirm-state] > h2` must not match the `h2.alert__title` nested inside `.alert > div` in expired, invalid and unavailable. Pin: Task 1 template test asserts those states have no direct-child state `h2`, and the existing `BundledAssetsTest.alertTitlesAreBodySizeWhateverTheirHeadingLevel` stays green.
4. **The redirect or POST fallback drifts.** A navigation must still redirect `303` to `/confirm-mandate?done=1` (not 302, which a reload can replay), and the ready form's `POST /confirm-mandate` must still confirm and redirect 303. Pin: Task 2 Controller tests.
5. **The template or copy changes beyond the CSS port.** The port needs no template edit; the markup hooks (`body[data-page="confirm-mandate"]`, `.page-intro h1`, direct-child `h2` IDs, form fields) must already satisfy the CSS. Pin: Task 1 template test and the existing `ConfirmMandateTemplateTest` cases.

---

### Task 1: Port the approved prototype's page-scoped heading treatment (AC3)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` (append the page-scoped block at the end of the file)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: existing page hooks `body[data-page="confirm-mandate"]`, `.column`, `.page-intro h1`, and sections `[data-confirm-state]` with a direct-child `h2` in the ready, success and already-confirmed states; the existing tokens `--step-h1`, `--step-h3`, `--step-h4`, `--column`.
- Produces: the bundled `body[data-page="confirm-mandate"]` rules (42rem column; H1 `max(var(--step-h1), var(--step-h3))`; state H2 `clamp(var(--step-h4), 0.95rem + 1vw, var(--step-h3))`), with the shared tokens unchanged.

- [ ] **Step 1: write the failing template test**

Add to `ConfirmMandateTemplateTest`:

```kotlin
@Test
fun `AC3 - the confirmation page exposes the heading hooks for the page-scoped treatment`() {
    doReturn(ready()).whenever(client).confirmation("t")
    doReturn(ready().copy(state = MandateConfirmationState.ALREADY_CONFIRMED)).whenever(client).confirmation("used")
    doReturn(ready().copy(state = MandateConfirmationState.EXPIRED)).whenever(client).confirmation("expired")
    doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirmation("down")

    val readyPage = render(get("/confirm-mandate?token=t"))
    assertEquals("confirm-mandate", readyPage.body().attr("data-page"))
    assertEquals("Confirmation de votre demande", readyPage.selectFirst(".column .page-intro > h1")?.text())
    assertEquals(listOf("ready-title"), readyPage.select("[data-confirm-state] > h2").map { it.id() })

    val successPage = render(get("/confirm-mandate?done=1"))
    assertEquals(listOf("success-title"), successPage.select("[data-confirm-state] > h2").map { it.id() })

    val usedPage = render(get("/confirm-mandate?token=used"))
    assertEquals(listOf("already-confirmed-title"), usedPage.select("[data-confirm-state] > h2").map { it.id() })

    val expiredPage = render(get("/confirm-mandate?token=expired"))
    assertEquals(0, expiredPage.select("[data-confirm-state] > h2").size)
    assertNotNull(expiredPage.selectFirst("h2.alert__title#expired-title"))

    val invalidPage = render(get("/confirm-mandate"))
    assertEquals(0, invalidPage.select("[data-confirm-state] > h2").size)
    assertNotNull(invalidPage.selectFirst("h2.alert__title#invalid-title"))

    val unavailablePage = render(get("/confirm-mandate?token=down"))
    assertEquals(0, unavailablePage.select("[data-confirm-state] > h2").size)
    assertNotNull(unavailablePage.selectFirst("h2.alert__title#unavailable-title"))
}
```

- [ ] **Step 2: write the failing bundle test**

Add to `BundledAssetsTest`:

```kotlin
@Test
fun `AC3 - the confirm-mandate heading treatment is page-scoped and keeps the shared tokens`() {
    val css = resource("public/assets/dist/app.min.css")
    assertTrue(
        Regex("body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\.column\\{max-width:42rem\\}").containsMatchIn(css),
        "the confirmation page widens its column to 42rem so the H1 stays on one line",
    )
    assertTrue(
        Regex(
            "body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\.page-intro h1\\{[^}]*font-size:max\\(var\\(--step-h1\\),var\\(--step-h3\\)\\)",
        ).containsMatchIn(css),
        "the confirmation H1 keeps at least the h3 step",
    )
    assertTrue(
        Regex(
            "body\\[data-page=[\"']?confirm-mandate[\"']?\\] \\[data-confirm-state\\]>h2\\{[^}]*font-size:clamp\\(var\\(--step-h4\\),0\\.95rem \\+ 1vw,var\\(--step-h3\\)\\)",
        ).containsMatchIn(css),
        "the state H2 takes the fluid h3-h4 scale",
    )
    assertTrue(css.contains("--column:34rem"), "the shared column token is unchanged")
    assertTrue(css.contains("--step-h1:clamp(1.25rem,7.5vw - 0.25rem,2.5rem)"), "the shared H1 token is unchanged")
    assertTrue(css.contains("--step-h2:clamp(var(--h3-size),1.2rem + 1.5vw,var(--h2-size))"), "the shared H2 token is unchanged")
    assertFalse(css.contains("}.column{max-width:42rem}") || css.startsWith(".column{max-width:42rem}"), "no unscoped column override")
}
```

Adjust only the quoting/whitespace in the regexes to what esbuild actually emits (inspect `target/classes/public/assets/dist/app.min.css` after a build); keep every fact asserted.

- [ ] **Step 3: run the tests to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ConfirmMandateTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: the two new tests FAIL (the page-scoped CSS rules are absent from the bundle); the existing template and bundle tests PASS.

- [ ] **Step 4: port the approved prototype's CSS block**

The production template already carries the hooks (`body data-page="confirm-mandate"`, `.page-intro > h1`, direct-child `h2` in ready, success and already-confirmed): do not edit `templates/confirm-mandate.html`. Append to the end of `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`:

```css
/* ---------- confirm-mandate: page-scoped heading hierarchy (story #733) ---------- */
/*
 * Page-level exception (DS-2): the page's H1 (--step-h1, 40px at desktop) and state H2 (--step-h2, 38.4px)
 * read as one size, and both wrapped in the 34rem column. Here only, the column widens to 42rem so the H1
 * (609px natural) stays on one line, and the state H2 takes the h3 scale, fluid down to h4 on phones; the
 * H1 keeps at least the h3 step so the hierarchy holds on a 320px phone. The H1 is at least 1.3× the H2 at
 * every width. Shared tokens and every other page are unchanged; the alert titles of the
 * expired/invalid/unavailable states are not matched and keep their body size.
 */
body[data-page="confirm-mandate"] .column {
    max-width: 42rem;
}

body[data-page="confirm-mandate"] .page-intro h1 {
    font-size: max(var(--step-h1), var(--step-h3));
}

body[data-page="confirm-mandate"] [data-confirm-state] > h2 {
    font-size: clamp(var(--step-h4), 0.95rem + 1vw, var(--step-h3));
}
```

This is the approved prototype's block verbatim (same declarations, same page-scoped selectors, same DS-2 comment); nothing else in the stylesheet changes.

- [ ] **Step 5: run the tests to see them pass**

Run: the command of Step 3. Expected: all PASS.

- [ ] **Step 6: full verification and commit**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including `page-scripts.test.mjs`, JaCoCo gate).

```bash
git add modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateTemplateTest.kt
git commit -m "feat(npc): clarify the confirm-mandate heading hierarchy" -m "Refs #733"
```

---

### Task 2: Drop the Sec-Fetch-User requirement from the confirmation navigation rule (AC1, AC2)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateControllerTest.kt`

**Interfaces:**
- Consumes: the existing `ConfirmMandateController.show` GET handler and its `NdMandateClient.confirmation` / `confirm` calls; `HttpServletRequest` headers `Purpose`, `Sec-Purpose`, `Sec-Fetch-Mode`.
- Produces: `ConfirmMandateRules.isUserNavigation(method: String, purpose: String?, secPurpose: String?, secFetchMode: String?): Boolean` (the `secFetchUser` parameter is gone).

- [ ] **Step 1: write the failing rule tests**

Replace the tests in `ConfirmMandateRulesTest` with these (the four-argument call makes the old `secFetchUser` tests obsolete):

```kotlin
@Test
fun `AC1 - a GET navigating without Sec-Fetch-User is a user navigation`() {
    assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate"))
    assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "NAVIGATE"))
}

@Test
fun `AC2 - a GET without Sec-Fetch-Mode navigate is not a navigation`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, null))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "cors"))
}

@Test
fun `AC2 - a HEAD is never a navigation, even with Sec-Fetch-Mode navigate`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("HEAD", null, null, "navigate"))
}

@Test
fun `AC2 - a prefetch or prerender purpose wins`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch", null, "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch;prerender", null, "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prefetch", "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prerender", "navigate"))
}
```

- [ ] **Step 2: write the failing controller tests**

In `ConfirmMandateControllerTest`, update and add tests as follows (keep the existing setup and helpers):

```kotlin
@Test
fun `AC2 - a lookup without navigation headers renders ready and does not consume the token`() {
    doReturn(ready()).whenever(client).confirmation("t")

    val result = mvc.perform(get("/confirm-mandate?token=t")).andReturn()

    assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
    assertEquals("t", model(result)["token"])
    assertEquals("ra•••@gmail.com", (model(result)["confirmation"] as MandateConfirmation).maskedEmail)
    verify(client).confirmation("t")
    verify(client, never()).confirm(any())
}

@Test
fun `AC2 - a non-navigate Sec-Fetch-Mode renders ready and does not consume the token`() {
    doReturn(ready()).whenever(client).confirmation("t")

    val result = mvc.perform(get("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "cors")).andReturn()

    assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
    verify(client).confirmation("t")
    verify(client, never()).confirm(any())
}

@Test
fun `AC2 - prefetch and prerender hints keep the ready fallback`() {
    doReturn(ready()).whenever(client).confirmation("t")

    val prefetch = mvc.perform(
        get("/confirm-mandate?token=t")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Purpose", "prefetch"),
    ).andReturn()
    val prerender = mvc.perform(
        get("/confirm-mandate?token=t")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Purpose", "prefetch;prerender"),
    ).andReturn()

    assertEquals(ConfirmMandateController.STATE_READY, model(prefetch)["state"])
    assertEquals(ConfirmMandateController.STATE_READY, model(prerender)["state"])
    verify(client, times(2)).confirmation("t")
    verify(client, never()).confirm(any())
}

@Test
fun `AC2 - a HEAD request never consumes the token`() {
    doReturn(ready()).whenever(client).confirmation("t")

    val result = mvc.perform(
        head("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "navigate"),
    ).andReturn()

    assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
    verify(client).confirmation("t")
    verify(client, never()).confirm(any())
}

@Test
fun `AC1 - a navigation without Sec-Fetch-User confirms and redirects to the token-free success URL`() {
    val result = mvc.perform(
        get("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "navigate"),
    ).andReturn()

    verify(client).confirm("t")
    verify(client, never()).confirmation(any())
    assertEquals(303, result.response.status)
    assertEquals("/confirm-mandate?done=1", result.response.getHeader("Location"))
}

@Test
fun `AC1 - a navigation with Sec-Fetch-User still confirms and redirects`() {
    val result = mvc.perform(
        get("/confirm-mandate?token=t")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-User", "?1"),
    ).andReturn()

    verify(client).confirm("t")
    verify(client, never()).confirmation(any())
    assertEquals(303, result.response.status)
    assertEquals("/confirm-mandate?done=1", result.response.getHeader("Location"))
}
```

Also rename the existing POST test to `AC2 - the POST confirms and redirects 303` (its body stays unchanged). Keep all other tests unchanged.

- [ ] **Step 3: run the tests to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ConfirmMandateRulesTest,ConfirmMandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `ConfirmMandateRulesTest` does not compile against the old five-argument signature, and `AC1 - a navigation without Sec-Fetch-User confirms and redirects to the token-free success URL` fails because the rule still requires `Sec-Fetch-User: ?1`.

- [ ] **Step 4: implement the rule and its call site**

In `ConfirmMandateRules.isUserNavigation`, drop `secFetchUser` and make the last line:

```kotlin
return secFetchMode.equals("navigate", ignoreCase = true)
```

Final signature and KDoc:

```kotlin
/**
 * Whether a request is a user-initiated navigation of the confirmation link — the only case that consumes its token.
 * A GET navigates when `Sec-Fetch-Mode` is `navigate` (case-insensitive) and neither `Purpose` nor `Sec-Purpose` asks
 * for a prefetch or prerender; `Sec-Fetch-User` is deliberately not required, since Safari/WebKit never sends it. A
 * prefetcher, a security scanner's HEAD, or a client that sends no `Sec-Fetch-Mode` gets the recap and the button
 * instead.
 *
 * `Purpose` / `Sec-Purpose` and `Sec-Fetch-Mode` are client-controlled and best-effort, never an authorization: the
 * link itself is the credential, and the accepted risk (a gateway that mimics a navigation consumes it) is documented
 * in the story and the plan.
 */
object ConfirmMandateRules {
    private val NON_NAVIGATION_PURPOSES = setOf("prefetch", "prerender")

    fun isUserNavigation(
        method: String,
        purpose: String?,
        secPurpose: String?,
        secFetchMode: String?,
    ): Boolean {
        if (!method.equals("GET", ignoreCase = true)) return false
        if (hasNonNavigationPurpose(purpose) || hasNonNavigationPurpose(secPurpose)) return false
        // An absent or non-navigate Sec-Fetch-Mode is not a navigation: a headerless client (curl, a scanner) gets the fallback
        return secFetchMode.equals("navigate", ignoreCase = true)
    }
    // hasNonNavigationPurpose stays unchanged
}
```

In `ConfirmMandateController.show`, remove the `secFetchUser = request.getHeader("Sec-Fetch-User"),` argument from the `isUserNavigation(...)` call. Update the controller's class KDoc to say *every other client (a prefetcher, a HEAD, one without `Sec-Fetch-Mode: navigate`) gets the recap and a real form POST*. Nothing else in the controller changes.

- [ ] **Step 5: run the tests to see them pass**

Run: the command of Step 3. Expected: all PASS.

- [ ] **Step 6: full verification and commit**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including `page-scripts.test.mjs`, JaCoCo gate).

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateControllerTest.kt
git commit -m "fix(npc): confirm a mandate link on Safari without Sec-Fetch-User" -m "Refs #733"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so every script is `manual`, with the reason no runner checks it. Run these on TEST after the deployment, with a fresh confirmation e-mail link, a real Safari/WebKit browser, a terminal for the header variants, and the approved prototype open for comparison.

```yaml
- ac: AC1
  type: manual
  title: A normal browser click confirms the address in one step, including Safari/WebKit
  expect:
    - Opening a fresh confirmation link from the e-mail in Safari (or another WebKit browser) lands directly on "Adresse e-mail confirmée" and "Votre demande a été envoyée aux agents de votre secteur" — no recap page and no "Confirmer mon adresse e-mail" button.
    - Opening the same link from a browser that sends Sec-Fetch-User: ?1 still lands on the same success page in one step.
    - Reopening the used link shows "Adresse e-mail déjà confirmée" in the success layout and dispatches no second offer.
  note: no runner on — the profile configures no qa.ui; needs a confirmation e-mail sent by TEST, a real Safari/WebKit browser and the deployed confirmation endpoint.
  prototype: docs/prototype/partner-central/confirm-mandate.html

- ac: AC2
  type: manual
  title: A HEAD, headerless, non-navigate or prefetch request keeps the recap fallback
  expect:
    - Fetching a fresh link with curl (no Sec-Fetch-* headers) shows "Votre demande est enregistrée", the masked address and "Confirmer mon adresse e-mail", and does not consume the token: opening the link in a browser afterwards still confirms.
    - Fetching a fresh link with curl -I (HEAD) and Sec-Fetch-Mode: navigate shows the recap without consuming the token.
    - Fetching a fresh link with Sec-Fetch-Mode: navigate and Purpose: prefetch shows the recap without consuming the token.
    - Submitting the recap form (POST /confirm-mandate with the token) confirms the address and redirects to /confirm-mandate?done=1 showing "Adresse e-mail confirmée".
  note: no runner on — the profile configures no qa.ui; needs terminal header variants, fresh tokens and the deployed confirmation endpoint.
  prototype: docs/prototype/partner-central/confirm-mandate.html

- ac: AC3
  type: manual
  title: The confirmation page's H1 and state H2 are clearly distinct and each on one line on desktop
  expect:
    - At 1440px (and 1024px) in the ready, success and already-confirmed states, "Confirmation de votre demande" and "Votre demande est enregistrée" / "Adresse e-mail confirmée" / "Adresse e-mail déjà confirmée" each render on one line, and the H1 is visibly larger than the state title (about 40px vs 25.6px at 1440px).
    - At 390px the page does not scroll horizontally; headings may wrap, and the H1 remains larger than the state title.
    - In the expired, invalid and unavailable states the alert titles ("Ce lien a expiré", "Ce lien n'est pas valide", "Confirmation indisponible") stay at body size, clearly smaller than the H1.
  note: no runner on — the profile configures no qa.ui; font loading, wrapping and computed sizes are observable only in a browser.
  prototype: docs/prototype/partner-central/confirm-mandate.html
```
