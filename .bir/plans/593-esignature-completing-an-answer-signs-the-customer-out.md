# An Accepted Answer Ends the Customer's Session — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After ndopify-server accepts a contract signature or an offer answer, clear the signer's token cookie and HTTP session and show a data-light terminal confirmation; a reload, Back or a later visit is the signed-out intro.

**Architecture:** A short-lived `SignedOutNotice` (link key, outcome, side, expiry) is recorded in the fresh session by a shared `SignInSteps.complete`, which clears the token cookie and invalidates the old session. Both controllers check that notice before reading any contract or offer and render a new `signed-out` view step from it. A `NoStoreFilter` keeps `/sign/**` and `/offers/**` out of the browser's cache and history.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, Jsoup, MockMvc, `kotlin.test`, `mockito-kotlin`, Maven.

**Spec:** [story #593](https://github.com/wutsi/ndopify-mono/issues/593) — its *Decision*, *Enriched context*, *Acceptance criteria*, *Prototype (approved)*, *Risks* and *Assumptions* are the design artifact. The approved prototype is the baseline to port, never to redesign:

- [sign.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/sign.html) — the contract's terminal `data-step="done"` copy (now `signed-out` in the served page);
- [offer.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/offer.html) — `buyer-signed-done`, `buyer-refused`, `owner-approved`, `owner-refused`, and the `signin-intro` a reload reaches;
- [esignature.css](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/assets/css/esignature.css) — `--step-h3` terminal title, `text-wrap: pretty`, and the page-level `confirmation__mark--refused` exception (`--color-error-fg`);
- [README.md](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/README.md) — the #593 state rule.

There is no open story-level prerequisite, no parent epic and no PRD. The implementation changes `modules/ndopify-esignature` only; `Shared code: none`.

## Global Constraints

- **Modules:** `modules/ndopify-esignature` only — `ui/signin/` (the new notice and the shared sign-out), `ui/sign/`, `ui/offer/`, `config/`, `templates/sign.html`, `templates/offer.html`, `src/main/resources/public/assets/css/esignature.css`, and the module's tests. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, partner-central, PRD, migration, `pom.xml` or release.
- **Prototype is the baseline (DS-5):** port the approved blocks and copy from `src/main/html/sign.html` and `src/main/html/offer.html`; do not redesign, do not serve the prototype tree, and do not edit it (the designer's update is already committed). Every deviation goes in the PR and is shown to the approver.
- **Copy, exact:** contract — « Votre signature est enregistrée. Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. »; offer signed — « Votre signature est enregistrée. Votre agent en est prévenu et vous tient informé de la suite. Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. »; offer approved — « Vous avez approuvé cette offre. Votre décision est enregistrée : les deux mandats sont sous offre. Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. »; buyer refused — « Vous avez refusé cette offre. Votre agent en est prévenu et peut vous proposer une nouvelle offre. Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. »; owner refused — « Vous avez refusé cette offre. Votre refus est enregistré : l'agent de l'acheteur en est prévenu. Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. ».
- **The notice (SEC-4, PRIV-2):** 5 minutes (`SignedOutNotice.TTL`), consumed on the first matching `?step=done` render; it carries only the link key, the outcome word and whether the owner answered. Never a token, an e-mail, a contract/offer number or any personal data; never logged.
- **Only an accepted answer clears (AC-6):** a refused, settled, changed or busy answer keeps the session and the page's current behaviour. The contract's `SIGN_SETTLED` catch and the offer's `failed()` / settled paths must not call `complete`.
- **No cache, no restore (AC-7):** `Cache-Control: no-store` on `/sign/*` and `/offers/*`; assets and `/verify/*` keep their own headers.
- **Tokens and layout (DS-1, DS-2, DS-5):** no new colour, size, radius or component; the terminal title uses `--step-h3`, the refusal mark the existing `info` icon with `--color-error-fg` through the page-level `confirmation__mark--refused` exception; the success mark keeps `--color-success-fg`.
- **Tests (TDD-1, TDD-2, TDD-3):** write the failing test first and report red → green; assert rendered HTML and observable HTTP/session behaviour; use `kotlin.test` and `mockito-kotlin`, the existing `MockMvc` / real-Thymeleaf patterns and the module's fixtures.
- **Documentation (DOC-3):** KDoc on `SignedOutNotice`, `complete`, `notice` and `signedOut` carries the non-obvious rules. No module `CLAUDE.md` change: its rule that a signed-out page shows nothing of the contract or the offer still holds; the terminal page is another signed-out page.

## Review Focus

1. **A refused or settled answer clears the session.** The contract's catch must return the settled `done` redirect itself, and the offer's `failed()` / `view.step != STEP_*` paths must not reach `complete`. Pinned by Task 2's `contract no longer signable…` / `second sign…` and Task 3's `a 409 shows the outcome` / `a late owner answer…` assertions.
2. **The terminal render reads no data.** The signed-out branch checks `notice` before `pending`/`find`; a contract terminal must not `search`/`fetch`, an offer terminal must not `getByLink`/`get` a listing. Pinned by the terminal GET tests' `never()` verifications.
3. **The notice belongs to its link and expires.** Another link's notice and an expired one are the intro, not the terminal; the first matching render consumes it. Pinned by Task 1's notice tests and the controllers' other-link/expired tests.
4. **The offer's refusal copy follows the side.** The buyer and owner refuse with different sentences; the `owner` flag on the notice and the view must reach the template. Pinned by Task 3's buyer- and owner-refusal template tests.
5. **The dead outcome flashes go.** After an accepted answer there is no `outcome` flash, so the three success alerts and the `OUTCOME_*` constants are unreachable; leaving them is dead markup and code (`YAGNI-2`). Pinned by Task 3's flash-removal assertion.
6. **The detailed `done` and the new `signed-out` stay distinct.** A signed-in party who already signed still gets the detailed `done`; the terminal is a separate step with no data. Pinned by Task 2's existing `done after signing` test plus the new terminal test.
7. **A Back never shows the signed-in page.** The `no-store` filter must cover `/sign/*` and `/offers/*` and must not cover assets or `/verify/*`. Pinned by Task 4's filter test and the controller header assertion.
8. **The old session is never written after invalidation.** `complete` calls `logout` first, then `request.getSession(true)`; the marker goes into the new session. Pinned by Task 1's `complete` test and the controllers' notice assertions.

---

### Task 1: The shared sign-out and its short-lived notice

**Files:**
- Create: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignedOutNotice.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignInSteps.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignInStepsTest.kt`

**Interfaces:**
- Produces: `data class SignedOutNotice(val linkKey: String, val outcome: String, val owner: Boolean, val expiresAt: Long) : Serializable` with `SESSION_ATTRIBUTE = "nes.signed-out-notice"`, `TTL = Duration.ofMinutes(5)`, `SIGNED = "signed"`, `APPROVED = "approved"`, `REFUSED = "refused"`.
- Produces: `SignInSteps.complete(request: HttpServletRequest, session: HttpSession, linkKey: String, outcome: String, owner: Boolean = false)` and `SignInSteps.notice(session: HttpSession, linkKey: String): SignedOutNotice?`.
- Consumes: the existing `SignInSteps.logout(session: HttpSession)`, `clock: Clock`.

- [ ] **Step 1: Write the failing tests in `SignInStepsTest`**

Add, next to `logout clears the cookie and the session`:

```kotlin
@Test
fun `the signed-out notice's session attribute`() {
    assertEquals("nes.signed-out-notice", SignedOutNotice.SESSION_ATTRIBUTE)
}

@Test
fun `completing an answer clears the session and leaves a short-lived notice`() {
    val request = MockHttpServletRequest()
    val old = request.getSession(true)

    steps.complete(request, old, linkKey, SignedOutNotice.REFUSED, owner = true)

    verify(accessTokenService).remove()
    assertTrue(old.isInvalid)
    val newSession = request.getSession(false)!!
    assertEquals(
        SignedOutNotice(linkKey, SignedOutNotice.REFUSED, owner = true, expiresAt = now.toEpochMilli() + 300_000),
        newSession.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE),
    )
}

@Test
fun `the notice is consumed by its own link only`() {
    val notice = SignedOutNotice(linkKey, SignedOutNotice.SIGNED, false, now.toEpochMilli() + 300_000)
    session.setAttribute(SignedOutNotice.SESSION_ATTRIBUTE, notice)

    assertNull(steps.notice(session, "cp-other"))
    assertEquals(notice, session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    assertEquals(notice, steps.notice(session, linkKey))
    assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    assertNull(steps.notice(session, linkKey))
}

@Test
fun `an expired notice is none and is removed`() {
    session.setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice(linkKey, SignedOutNotice.SIGNED, false, now.toEpochMilli() - 1),
    )

    assertNull(steps.notice(session, linkKey))
    assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=SignInStepsTest`
Expected: FAIL — `SignedOutNotice`, `complete` and `notice` are unresolved.

- [ ] **Step 3: Create `SignedOutNotice`**

KDoc: what a completed answer leaves in the fresh session, keyed by the link; the outcome and side the terminal page renders; short-lived and consumed by `SignInSteps.notice`; no personal data.

```kotlin
package com.wutsi.ndopify.esignature.ui.signin

import java.io.Serializable
import java.time.Duration

data class SignedOutNotice(
    val linkKey: String,
    val outcome: String,
    val owner: Boolean,
    val expiresAt: Long,
) : Serializable {
    companion object {
        const val SESSION_ATTRIBUTE = "nes.signed-out-notice"
        val TTL: Duration = Duration.ofMinutes(5)
        const val SIGNED = "signed"
        const val APPROVED = "approved"
        const val REFUSED = "refused"
    }
}
```

- [ ] **Step 4: Add `complete` and `notice` to `SignInSteps`**

KDoc on both: `complete` ends the completed answer's session (cookie, invalidation) and records the notice in the new one; a settled or refused answer never calls it. `notice` returns the link's notice, removes it, and returns null when absent, another link's, or expired.

```kotlin
fun complete(
    request: HttpServletRequest,
    session: HttpSession,
    linkKey: String,
    outcome: String,
    owner: Boolean = false,
) {
    logout(session)
    request.getSession(true).setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice(linkKey, outcome, owner, clock.millis() + SignedOutNotice.TTL.toMillis()),
    )
}

fun notice(session: HttpSession, linkKey: String): SignedOutNotice? {
    val notice = session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as? SignedOutNotice ?: return null
    if (notice.linkKey != linkKey) return null
    session.removeAttribute(SignedOutNotice.SESSION_ATTRIBUTE)
    return notice.takeIf { it.expiresAt > clock.millis() }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=SignInStepsTest`
Expected: PASS (all methods, including the existing logout test).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignedOutNotice.kt \
        modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignInSteps.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/signin/SignInStepsTest.kt
git commit -m "feat(esignature): record the completed answer's sign-out notice" -m "Refs #593"
```

### Task 2: The contract answer ends the session

**Files:**
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignView.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignViews.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignController.kt`
- Modify: `modules/ndopify-esignature/src/main/resources/templates/sign.html` (the terminal block, the page-intro centering)
- Modify: `modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css` (the three #593 rules)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignControllerTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignTemplateTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignViewsTest.kt`

**Interfaces:**
- Consumes: `SignInSteps.complete`, `SignInSteps.notice`, `SignedOutNotice.SIGNED` from Task 1.
- Produces: `SignView.STEP_SIGNED_OUT = "signed-out"`; `SignViews.signedOut(): SignView` = `SignView(step = STEP_SIGNED_OUT)`; `SignController.sign` takes `session: HttpSession`.

- [ ] **Step 1: Write the failing controller tests**

In `SignControllerTest`, on `signs with ip and user agent`, add `.session(session)` to the POST and after the redirect assertion:

```kotlin
verify(accessTokenService).remove()
assertTrue(session.isInvalid)
val notice = result.request.getSession(false)!!
    .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
assertEquals(
    SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
    notice,
)
```

Add:

```kotlin
@Test
fun `signed out done shows the terminal confirmation`() {
    val fresh = MockHttpSession()
    fresh.setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
    )

    val result = mvc.perform(get(path).param("step", "done").session(fresh)).andReturn()

    assertEquals(SignView.STEP_SIGNED_OUT, view(result).step)
    assertNull(fresh.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    verify(contractClient, never()).search(any())
    verify(contentClient, never()).fetch(any())
}

@Test
fun `another link's terminal notice shows the intro`() {
    session.setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice("cp-other", SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
    )

    val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

    assertEquals(SignView.STEP_INTRO, view(result).step)
    assertNotNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
}

@Test
fun `an expired terminal notice shows the intro`() {
    session.setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() - 1),
    )

    val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

    assertEquals(SignView.STEP_INTRO, view(result).step)
    assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
}
```

In `contract no longer signable goes to done without signing` and `second sign shows done`, add `.session(session)` where the POST is made and assert the session is untouched:

```kotlin
verify(accessTokenService, never()).remove()
assertFalse(session.isInvalid)
```

`SignedOutNotice` joins `SignControllerTest`'s imports; `assertNotNull` and `assertFalse` join its `kotlin.test` imports.

The template and view tests are red as well. Add to `SignTemplateTest`:

```kotlin
@Test
fun `signed-out terminal shows only the confirmation`() {
    val page = render(SignView(step = SignView.STEP_SIGNED_OUT))

    assertEquals("Votre signature est enregistrée.", page.selectFirst("#signed-out-title")?.text())
    assertEquals(
        "Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page.",
        page.selectFirst("[data-step=signed-out] p")?.text(),
    )
    assertTrue(page.selectFirst(".page-intro")!!.hasClass("page-intro--center"))
    assertFalse(page.text().contains("MNDT-"))
    assertNull(page.selectFirst("dl.review"))
    assertNull(page.selectFirst("form"))
    assertNull(page.selectFirst(".progress"))
}
```

And to `SignViewsTest`: `assertEquals(SignView(step = SignView.STEP_SIGNED_OUT), views.signedOut())`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='SignControllerTest,SignTemplateTest,SignViewsTest'`
Expected: FAIL — `SignView.STEP_SIGNED_OUT`, `SignViews.signedOut` and the `signed-out` block are unresolved/missing.

- [ ] **Step 3: Add the view step and the terminal view**

`SignView`: `const val STEP_SIGNED_OUT = "signed-out"`, and the KDoc says `signed-out` carries nothing of the contract.
`SignViews`: `fun signedOut(): SignView = SignView(step = STEP_SIGNED_OUT)`.

- [ ] **Step 4: Clear on the accepted signature, render from the notice**

`SignController.show`, in the signed-out branch, before `pending`:

```kotlin
if (step == STEP_DONE && signIn.notice(session, contractPartyId) != null) {
    return render(contractPartyId, views.signedOut(), model)
}
```

`SignController.sign` takes `session: HttpSession`. In the `catch`, keep the content-mismatch and version-conflict renders; when `ex.statusCode.value() !in SIGN_SETTLED`, keep the failure render; for a settled code return the done redirect explicitly. After the `try`/`catch` (only the accepted signature reaches it):

```kotlin
signIn.complete(request, session, contractPartyId, SignedOutNotice.SIGNED)
return "redirect:/sign/$contractPartyId?step=$STEP_DONE"
```

- [ ] **Step 5: Port the terminal block and the CSS**

In `templates/sign.html`, after the existing `done` section, add the approved terminal block; center the page title for it too (the `page-intro` `th:classappend` gains `or view.step == 'signed-out'`):

```html
<!-- The accepted signature cleared the session: the terminal page carries nothing of the contract. -->
<section class="confirmation stack" th:if="${view.step == 'signed-out'}" aria-labelledby="signed-out-title" data-step="signed-out">
    <span class="confirmation__mark" aria-hidden="true">
        <svg class="confirmation__icon" viewBox="0 0 48 48" focusable="false"><circle cx="24" cy="24" r="21" fill="none" stroke="currentColor" stroke-width="2.5"/><path d="m15 24.5 6 6 12-13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/></svg>
    </span>
    <h2 id="signed-out-title">Votre signature est enregistrée.</h2>
    <p>Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page.</p>
</section>
```

In `src/main/resources/public/assets/css/esignature.css`, after `.confirmation { text-align: center; }`, add only the three #593 rules (do not port the prototype's unrelated `.review__item` drift):

```css
/* #593: the terminal title reads at the h3 step so its outcome sentence fits one line on desktop. */
.confirmation h2 {
    font-size: var(--step-h3);
}

.confirmation p {
    text-wrap: pretty;
}

/* #593 page-level exception: a recorded refusal is marked in the error tone; signed/approved keep the success tone. */
.confirmation__mark--refused {
    color: var(--color-error-fg);
}
```

The served `.confirmation p` already carries `margin-inline: auto;`; keep it.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='SignControllerTest,SignTemplateTest,SignViewsTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/sign \
        modules/ndopify-esignature/src/main/resources/templates/sign.html \
        modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign
git commit -m "feat(esignature): the contract signature ends the session" -m "Refs #593"
```

### Task 3: The offer answers end the session

**Files:**
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignView.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignViews.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignController.kt`
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (the terminal block, the title map, the three success flashes removed)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignControllerTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignViewsTest.kt`

**Interfaces:**
- Consumes: `SignInSteps.complete`, `SignInSteps.notice`, `SignedOutNotice` from Task 1.
- Produces: `OfferSignView.STEP_SIGNED_OUT = "signed-out"`, `val outcome: String? = null`; `OfferSignViews.signedOut(outcome: String, owner: Boolean): OfferSignView` = `OfferSignView(step = STEP_SIGNED_OUT, outcome = outcome, owner = owner)`; `answer`/`approve`/`refuse`/`ownerRefuse` take `session: HttpSession`.

- [ ] **Step 1: Write the failing controller tests**

For the four accepted answers, pass `.session(session)` and replace the `flashMap["outcome"]` assertions with the notice assertions:

```kotlin
verify(accessTokenService).remove()
assertTrue(session.isInvalid)
val notice = result.request.getSession(false)!!
    .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
assertEquals("offer:$LINK_ID", notice.linkKey)
assertEquals(SignedOutNotice.SIGNED, notice.outcome)   // APPROVED / REFUSED for the others
assertEquals(false, notice.owner)                       // true for the owner's answers
```

The mapping: buyer sign → `SIGNED`, `owner = false`; buyer refuse → `REFUSED`, `owner = false`; owner approve → `APPROVED`, `owner = true`; owner refuse → `REFUSED`, `owner = true`.

The template and view tests are red as well. In `OfferSignTemplateTest`, one test per outcome via `views.signedOut(...)`, each asserting the title, the sentence, `assertEquals("Offre enregistrée — Ndopify", page.title())`, no `OFF-2026`, no `[data-offer-header]`, no `[data-offer-sheet]`, no `form`, no `[role=status]`; plus:

- signed and approved: `assertFalse(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))`;
- buyer refused and owner refused: `assertTrue(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))` and the side's exact sentence;
- `assertNull(page.selectFirst("[data-flash]"))` (the dead flashes are gone).

In `OfferSignViewsTest`:

```kotlin
@Test
fun `signed out after an answer carries only the outcome and the side`() {
    assertEquals(
        OfferSignView(step = OfferSignView.STEP_SIGNED_OUT, outcome = SignedOutNotice.REFUSED, owner = true),
        views.signedOut(SignedOutNotice.REFUSED, owner = true),
    )
}
```

Add the terminal reads:

```kotlin
@Test
fun `a signed-out done renders the approved answer, not the offer`() {
    val fresh = MockHttpSession()
    fresh.setAttribute(
        SignedOutNotice.SESSION_ATTRIBUTE,
        SignedOutNotice("offer:$LINK_ID", SignedOutNotice.APPROVED, owner = true, NOW.toEpochMilli() + 300_000),
    )

    val result = mvc.perform(get(path).param("step", "done").session(fresh)).andReturn()

    val view = view(result)
    assertEquals(OfferSignView.STEP_SIGNED_OUT, view.step)
    assertEquals(SignedOutNotice.APPROVED, view.outcome)
    assertTrue(view.owner)
    assertNull(fresh.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    verify(offerClient, never()).getByLink(any())
    verify(listingClient, never()).get(any())
}
```

Add the other-link and expired cases as in Task 2 (notice of `offer:other`, `NOW - 1`), and add `verify(accessTokenService, never()).remove(); assertFalse(session.isInvalid)` to `a 409 shows the outcome`, `a late owner answer goes to the expired step`, `the owner before transmit is refused`, `answering another party's offer sends nothing` and `answers need a token`. `SignedOutNotice` joins the imports of `OfferSignControllerTest`, `OfferSignTemplateTest` and `OfferSignViewsTest`; `assertFalse` joins `OfferSignControllerTest`'s `kotlin.test` imports.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='OfferSignControllerTest,OfferSignTemplateTest,OfferSignViewsTest'`
Expected: FAIL — `OfferSignView.STEP_SIGNED_OUT`/`outcome` and `OfferSignViews.signedOut` are unresolved, and the accepted tests still see a flash instead of a cleared session.

- [ ] **Step 3: Add the view step and the terminal view**

`OfferSignView`: `const val STEP_SIGNED_OUT = "signed-out"`, `val outcome: String? = null`; the KDoc says `signed-out` carries only the outcome and the side.
`OfferSignViews`: `fun signedOut(outcome: String, owner: Boolean): OfferSignView = OfferSignView(step = STEP_SIGNED_OUT, outcome = outcome, owner = owner)`.

- [ ] **Step 4: Clear on the four accepted answers, render from the notice**

`OfferSignController.show`, signed-out branch, before `pending`:

```kotlin
if (step == STEP_DONE) {
    signIn.notice(session, linkKey(linkId))?.let { notice ->
        return render(linkId, views.signedOut(notice.outcome, notice.owner), model)
    }
}
```

In `answer`, `approve`, `refuse` and `ownerRefuse`: add `session: HttpSession`, and after the successful client call replace `redirect.addFlashAttribute("outcome", …); done(linkId)` with the matching `signIn.complete(request, session, linkKey(linkId), …)` followed by `done(linkId)`. Remove the `redirect: RedirectAttributes` parameters (the `otp` keeps its own) and the `OUTCOME_SIGNED`/`OUTCOME_APPROVED`/`OUTCOME_REFUSED` constants; use `SignedOutNotice.*`.

- [ ] **Step 5: Port the terminal block and remove the dead flashes**

In `templates/offer.html`, add `'signed-out': 'Offre enregistrée'` to the `titles` map; remove the three `outcome == 'signed' / 'approved' / 'refused'` success-alert blocks; add the terminal block before the closed states:

```html
<!-- The accepted answer cleared the session: the terminal page carries nothing of the offer. -->
<section class="confirmation stack" th:if="${view.step == 'signed-out'}" aria-labelledby="signed-out-title" data-step="signed-out">
    <span class="confirmation__mark" th:classappend="${view.outcome == 'refused'} ? 'confirmation__mark--refused'" aria-hidden="true">
        <svg th:if="${view.outcome != 'refused'}" class="confirmation__icon" viewBox="0 0 48 48" focusable="false"><circle cx="24" cy="24" r="21" fill="none" stroke="currentColor" stroke-width="2.5"/><path d="m15 24.5 6 6 12-13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/></svg>
        <svg th:if="${view.outcome == 'refused'}" class="confirmation__icon" viewBox="0 0 20 20" focusable="false"><circle cx="10" cy="10" r="8.25" fill="none" stroke="currentColor" stroke-width="1.5"/><path d="M10 9v5" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/><circle cx="10" cy="6.25" r="1" fill="currentColor"/></svg>
    </span>
    <h2 id="signed-out-title" th:switch="${view.outcome}">
        <th:block th:case="'signed'">Votre signature est enregistrée.</th:block>
        <th:block th:case="'approved'">Vous avez approuvé cette offre.</th:block>
        <th:block th:case="*">Vous avez refusé cette offre.</th:block>
    </h2>
    <p>
        <th:block th:switch="${view.outcome}">
            <th:block th:case="'signed'">Votre agent en est prévenu et vous tient informé de la suite.</th:block>
            <th:block th:case="'approved'">Votre décision est enregistrée : les deux mandats sont sous offre.</th:block>
            <th:block th:case="*">
                <th:block th:if="${view.owner}">Votre refus est enregistré : l'agent de l'acheteur en est prévenu.</th:block>
                <th:block th:unless="${view.owner}">Votre agent en est prévenu et peut vous proposer une nouvelle offre.</th:block>
            </th:block>
        </th:block>
        Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page.
    </p>
</section>
```

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-esignature && mvn test -Dtest='OfferSignControllerTest,OfferSignTemplateTest,OfferSignViewsTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer \
        modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer
git commit -m "feat(esignature): the offer answers end the session" -m "Refs #593"
```

### Task 4: The two pages are never restored from the cache

**Files:**
- Create: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/NoStoreFilter.kt`
- Create: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/PageCacheConfiguration.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/NoStoreFilterTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignControllerTest.kt` (header assertion)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignControllerTest.kt` (header assertion)

**Interfaces:**
- Produces: `NoStoreFilter : OncePerRequestFilter` with `CACHE_CONTROL = "no-store"`; `PageCacheConfiguration.noStoreFilter(): NoStoreFilter`.

- [ ] **Step 1: Write the failing filter test**

Mirror `AssetCacheFilterTest`:

```kotlin
class NoStoreFilterTest {
    private val filter = NoStoreFilter()

    private fun cacheControl(path: String): String? {
        val response = MockHttpServletResponse()
        filter.doFilter(MockHttpServletRequest("GET", path), response, MockFilterChain())
        return response.getHeader("Cache-Control")
    }

    @Test
    fun `the sign page is never stored`() = assertEquals("no-store", cacheControl("/sign/cp-1"))

    @Test
    fun `the offer page is never stored`() = assertEquals("no-store", cacheControl("/offers/link-1"))

    @Test
    fun `assets keep their own cache headers`() = assertNull(cacheControl("/assets/css/esignature.css"))

    @Test
    fun `the public verify pages are not affected`() = assertNull(cacheControl("/verify/42/hash"))
}
```

- [ ] **Step 2: Run the filter test to verify it fails**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=NoStoreFilterTest`
Expected: FAIL — `NoStoreFilter` is unresolved.

- [ ] **Step 3: Implement the filter and its registration**

`NoStoreFilter` sets `Cache-Control: no-store` and skips every path outside the sign and offer prefixes (document why: the accepted answer clears the session, and a Back from the terminal must not restore the signed-in page from the back-forward cache):

```kotlin
class NoStoreFilter : OncePerRequestFilter() {
    companion object {
        const val CACHE_CONTROL = "no-store"
        private val PREFIXES = listOf("/sign/", "/offers/")
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        PREFIXES.none { prefix -> request.requestURI.startsWith(prefix) }

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        response.setHeader("Cache-Control", CACHE_CONTROL)
        chain.doFilter(request, response)
    }
}
```

```kotlin
@Configuration
class PageCacheConfiguration {
    @Bean
    fun noStoreFilter(): NoStoreFilter = NoStoreFilter()
}
```

- [ ] **Step 4: Run the filter test to verify it passes**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=NoStoreFilterTest`
Expected: PASS.

- [ ] **Step 5: Prove the pages get the header**

Add `.addFilters(NoStoreFilter())` to the `MockMvcBuilders.standaloneSetup(...)` in `SignControllerTest` and `OfferSignControllerTest`, and in each terminal GET test assert:

```kotlin
assertEquals("no-store", result.response.getHeader("Cache-Control"))
```

Run: `cd modules/ndopify-esignature && mvn test -Dtest='SignControllerTest,OfferSignControllerTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/NoStoreFilter.kt \
        modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/PageCacheConfiguration.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/NoStoreFilterTest.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignControllerTest.kt \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignControllerTest.kt
git commit -m "feat(esignature): never store the sign and offer pages" -m "Refs #593"
```

### Task 5: The module passes its gates

**Files:** none (verification only).

- [ ] **Step 1: Run the module's tests**

Run: `cd modules/ndopify-esignature && mvn test`
Expected: PASS — every test in `SignInStepsTest`, `SignControllerTest`, `SignTemplateTest`, `SignViewsTest`, `OfferSignControllerTest`, `OfferSignTemplateTest`, `OfferSignViewsTest`, `NoStoreFilterTest`, `ApplicationTest` and the existing suites.

- [ ] **Step 2: Run the module's full verification**

Run: `cd modules/ndopify-esignature && mvn verify`
Expected: BUILD SUCCESS — ktlint, the tests and the JaCoCo coverage gate.

- [ ] **Step 3: Check the diff**

Run: `git status --porcelain && git diff --stat`
Expected: only the files named in Tasks 1–4; no prototype-tree change, no `pom.xml`, no other module. (`src/main/html/` was committed before this plan.)

No commit: Tasks 1–4 carry their own.

---

## Self-Review

- **Spec coverage:** AC-1 → Task 2; AC-2 → Task 3; AC-3 → Task 3; AC-4 (single-use marker) → Task 1 + Tasks 2–3's terminal reads; AC-5 (another link) → Task 1 + Tasks 2–3; AC-6 (refused answers unchanged) → Tasks 2–3's settled tests; AC-7 (no cache/history restore) → Task 4; AC-8 (no data read) → Tasks 2–3's `never()` assertions. The prototype copy and classes → Tasks 2–3.
- **Types:** `SignedOutNotice(linkKey, outcome, owner, expiresAt)`; `complete(request, session, linkKey, outcome, owner)`; `notice(session, linkKey)`; `SignView.STEP_SIGNED_OUT` / `SignViews.signedOut()`; `OfferSignView.STEP_SIGNED_OUT` / `outcome` / `OfferSignViews.signedOut(outcome, owner)` — the same names across tasks and tests.
- **Review Focus:** each line names a test in the task that owns the code (settled/refused, no-data reads, notice link/expiry, refusal side, dead flashes, detailed `done` vs terminal, cache scope, invalidation order).
- **Proportion:** five tasks, exact signatures and copy, no function body the tests already determine except the two short shared methods.
