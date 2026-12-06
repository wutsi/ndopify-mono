# Alert Titles Fit on One Line on a Phone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every alert title body-size (`--step-body`, 16 px), weight 600, line-height 1.3, whatever its heading level, and get every alert title on the current mandate, visit and offer pages onto one line at 390 px.

**Architecture:** `modules/ndopify-partner-central` only, plus the `DESIGN.md` record. The shared rule moves from the heading tag to `.alert__title` in `src/main/assets/css/partner-central.css`; the one-off `h1.alert__title` overrides in `home.css` and `agent.css` go; five French copies shorten where the measured title is wider than the 269 px an alert title has at 390 px. No server, DTO, controller, script, `ndopify-web-core` or e-signature change; `Shared code: none`.

**Tech Stack:** Kotlin, Thymeleaf 3, JUnit 5 with `kotlin.test` and jsoup, CSS in the esbuild bundle built by `mvn verify`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/547. The enriched story (its *Enrichment* and *Prototype approved (2026-12-06)* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:
- `docs/prd/001-offer-process/prototype/offer-form.html` — the conflict state, *Offre déjà faite*;
- `docs/prd/001-offer-process/prototype/offer-a.html` — the unknown state, *Offre introuvable*;
- `docs/prd/001-offer-process/prototype/assets/css/app.css` — the `.alert__title` rule and the removed `h1`/`h2` override;
- `modules/ndopify-partner-central/src/main/html/v2/` — the standing prototype's visit, offer and mandate states with *Déclaration géolocalisée*, *Vérification en cours*, *Offre introuvable* and the shared rule;
- `docs/prd/001-offer-process/README.md` — PRD-001, the story's product input.

The story's original text, its reporter's context and its `UI: yes` / `Shared code: none` lines stay as they are. There is no open story-level prerequisite: the plan builds on merged work only. #543 is a concurrent edit to `templates/offer/show.html`, not a `blockedBy`; whichever lands second rebases.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only, plus the `DESIGN.md` record. No `ndopify-dto`, `ndopify-server`, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change, and no release.
- **DS-1, DS-2, DS-5:** one existing component (`.alert` / `.alert__title`) with the token values `--step-body` and `--font-body`; no new class, variant, hex, size, radius or spacing value. The approved prototype is ported, not redesigned; a deviation is named in the PR and shown to the approver.
- **DRY-1, SOC-1, SOC-4:** the size exists once, on `.alert__title` in `partner-central.css`; the `h1.alert__title` overrides in `home.css` and `agent.css` are deleted, never copied to another page. A copy string lives in the one template that renders it.
- **KISS-1, YAGNI-1:** no new controller, model attribute, endpoint, script, flag, CSS file or state. No layout, icon, colour or spacing change to `.alert`; the title fits because of its size and copy, not because the alert is re-padded.
- **TDD-1, TDD-2, TDD-3, TDD-7:** the tests change first and assert the rendered DOM or the built bundle through the public surface; `kotlin.test` assertions, jsoup on the real Thymeleaf render, the existing `BundledAssetsTest`. No new test library or fixture framework.
- **DOC-3, DOC-4:** `DESIGN.md` records the rule in the same PR; the French copies are the product language, the code and comments stay English.
- **WEB-1, WEB-3, A11Y-4:** server-rendered CSS only (no script enables the look); one column at 390 px with no horizontal scroll; contrast, colour and the heading outline are unchanged. The heading level (`h1`/`h2`) stays for the document outline.

## Review Focus

1. **A page override survives and wins.** `home.css` or `agent.css` still sets `h1.alert__title`, or a new override is added; because they load after `partner-central.css`, the shared rule loses. Pinned by Task 1's `BundledAssetsTest` (`no h1/h2.alert__title`).
2. **One copy is changed, the other page keeps the long one.** The unknown-offer copy exists on A's `offer/show.html` and B's `offer/received.html`; the conflict copy exists on the offer form only; the visit and ownership copies have their own templates. Pinned by Task 2's four template tests.
3. **A title still wraps at 390 px.** A copy not in the audit (a dynamic outcome title, a new state) or a wide glyph; the 28-character cap is approximate, not a guarantee. Pinned by Task 3's 390 px check of every changed state, not by character counting alone.
4. **The fix becomes a layout change.** Someone edits `.alert`'s padding, gap or icon, or lowers the font below body size, instead of shortening the title. Pinned by the CSS diff and the token constraints.
5. **The prototype and production drift.** The v2 prototype carries the rule and copy but the production templates or CSS do not, or the production port redesigns the title. Pinned by Task 1's bundle test, Task 2's template tests and the approved prototype.
6. **The heading outline is lost.** Someone replaces the `h1`/`h2` with a `p` or a `div` to make the title fit. The heading level stays; only its visual size changes. Pinned by the templates' unchanged tags and the tests that select them.

---

### Task 1: The shared alert-title rule

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/agent.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the approved rule in `docs/prd/001-offer-process/prototype/assets/css/app.css` and `modules/ndopify-partner-central/src/main/html/v2/assets/css/partner-central.css`.
- Produces: the built `app.min.css` with one `.alert__title` rule at `--step-body`, and no `h1.alert__title` / `h2.alert__title` size rule.

- [ ] **Step 1: Write the failing bundle test.** Add to `BundledAssetsTest`:

```kotlin
@Test
fun alertTitlesAreBodySizeWhateverTheirHeadingLevel() {
    val css = resource("public/assets/dist/app.min.css")
    assertTrue(Regex("\\.alert__title\\{[^}]*--step-body").containsMatchIn(css), "the .alert__title rule is body-size")
    assertFalse(Regex("h[12]\\.alert__title").containsMatchIn(css), "no heading-level alert-title size override")
}
```

Add `import kotlin.test.assertFalse`.

- [ ] **Step 2: Run the test to verify it fails.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`
Expected: FAIL — the bundle has `.alert__title{font-weight:600}` and `h1.alert__title{...}`.

- [ ] **Step 3: Change the rule.** In `src/main/assets/css/partner-central.css`, replace

```css
.alert__title {
    font-weight: 600;
}
```

with

```css
/* The heading level is for the document outline only: the visible title is body copy (#547). */
.alert__title {
    font: 600 var(--step-body) / 1.3 var(--font-body);
}
```

- [ ] **Step 4: Delete the page overrides.** In `src/main/assets/css/home.css`, delete the comment and rule:

```css
/* The locked view's page title sits in a warning box: sized like an alert title, not a page heading. */
h1.alert__title {
    font: 600 var(--step-h4) / 1.3 var(--font-body);
}
```

In `src/main/assets/css/agent.css`, delete the comment and rule:

```css
/* The "Agent introuvable" panel: the same alert title rule as home.css, which this page doesn't load. */
h1.alert__title {
    font: 600 var(--step-h4) / 1.3 var(--font-body);
}
```

- [ ] **Step 5: Run the bundle test to verify it passes.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`
Expected: PASS.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/main/assets/css/agent.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "fix(npc): size every alert title at body size" -m "Refs #547"
```

### Task 2: The alert-title copy on the current pages

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`

**Interfaces:**
- Consumes: the approved copies — *Offre déjà faite*, *Offre introuvable*, *Offre indisponible*, *Vérification en cours*, *Déclaration géolocalisée*; the existing controller model attributes (`conflictOfferId`, `conflictNumber`, `unknown`, `unavailable`, `ownership`, `close=no-show`).
- Produces: the five rendered alert titles below, at their current hooks (`[data-offer-conflict]`, `[data-offer-unknown]`, `[data-received-unknown]`, `[data-received-unavailable]`, `[data-ownership-pending]`, `[data-close-form=no-show]`).

- [ ] **Step 1: Write the failing template tests.**

In `OfferFormTemplateTest`, extend the `conflict` helper to carry the existing offer id and add the conflict test:

```kotlin
private fun conflict(code: String, offerId: Long? = null): HttpClientErrorException {
    val ex = HttpClientErrorException(HttpStatus.CONFLICT)
    ex.setBodyConvertFunction {
        ErrorResponse(Error(code = code, data = offerId?.let { mapOf("offerId" to it) } ?: emptyMap()))
    }
    return ex
}

@Test
fun `an offer already open on the match reads Offre deja faite`() {
    doThrow(conflict(ErrorCode.OFFER_ALREADY_EXISTS, 8002)).whenever(offerClient).create(any())

    val result = perform(
        form("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
    )
    val page = Jsoup.parse(result.response.contentAsString)

    assertEquals("Offre déjà faite", page.selectFirst("[data-offer-conflict] .alert__title")?.text())
    assertEquals("/offers/8002", page.selectFirst("[data-conflict-offer]")?.attr("href"))
}
```

In `OfferTemplateTest`, change the unknown title assertion in `an unknown offer and another agent's offer have their own view`:

```kotlin
assertEquals("Offre introuvable", unknown.selectFirst("[data-offer-unknown] .alert__title")?.text())
```

In `ReceivedOfferTemplateTest`, add `doThrow`, `HttpStatus`, `HttpClientErrorException` and `HttpServerErrorException` imports, then:

```kotlin
@Test
fun `an unknown received offer reads Offre introuvable`() {
    doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)

    val page = render(get("/mandates/203/offers-received/999"))

    assertEquals("Offre introuvable", page.selectFirst("[data-received-unknown] .alert__title")?.text())
}

@Test
fun `an unreadable received offer reads Offre indisponible`() {
    doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(offerClient).get(999L)

    val page = render(get("/mandates/203/offers-received/999"))

    assertEquals("Offre indisponible", page.selectFirst("[data-received-unavailable] .alert__title")?.text())
}
```

In `MandateTemplateTest`, change the two pending-title assertions:

```kotlin
assertFalse(missingBlock.text().contains("Vérification en cours"))
assertTrue(readingBlock.text().contains("Vérification en cours"))
```

In `VisitTemplateTest`, change the no-show test:

```kotlin
@Test
fun `the no-show warning says the declaration is geolocated`() {
    doReturn(window()).whenever(visitClient).get(7001)
    val panel = panel(render(get("/visits/7001?close=no-show")), "WINDOW")!!
    assertTrue(panel.text().contains("Déclaration géolocalisée"))
}
```

- [ ] **Step 2: Run the tests to verify they fail.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest,OfferTemplateTest,ReceivedOfferTemplateTest,MandateTemplateTest,VisitTemplateTest`
Expected: FAIL — the five old copies are still rendered.

- [ ] **Step 3: Change the five templates.**

In `templates/offer/form.html:101`:

```html
<h2 class="alert__title">Offre déjà faite</h2>
```

In `templates/offer/show.html:38`:

```html
<h1 class="alert__title">Offre introuvable</h1>
```

In `templates/offer/received.html`, line 37 and line 47:

```html
<h1 class="alert__title">Offre introuvable</h1>
```

```html
<h1 class="alert__title">Offre indisponible</h1>
```

In `templates/fragments/mandate-ownership.html:70`:

```html
<p class="alert__title">Vérification en cours</p>
```

In `templates/visit.html:376`:

```html
<p class="alert__title">Déclaration géolocalisée</p>
```

Do not change the heading tags, the alert's icon, classes or the surrounding sentences.

- [ ] **Step 4: Run the tests to verify they pass.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest,OfferTemplateTest,ReceivedOfferTemplateTest,MandateTemplateTest,VisitTemplateTest`
Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html \
  modules/ndopify-partner-central/src/main/resources/templates/visit.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt
git commit -m "fix(npc): shorten the alert titles that still wrap on a phone" -m "Refs #547"
```

### Task 3: The design-system record and the 390 px check

**Files:**
- Modify: `DESIGN.md`

**Interfaces:**
- Consumes: Task 1's rule and Task 2's copies; the approved prototype's 390 px review.
- Produces: the *Message length* rule and the Do's and Don'ts line the next page author follows.

- [ ] **Step 1: Record the rule in `DESIGN.md`.** In *Alerts and outcome flashes* → *Message length (mobile first)*, add before the *Shape* bullet:

```markdown
- **Title:** body size (`--step-body`), weight 600, line-height 1.3, whatever its heading level — the `h1`/`h2` is
  for the document outline only. It fits one line at 390 px: about 28 characters at most. The 6-word cap below does
  not guarantee that on its own.
```

Add one line to *Do's and Don'ts*:

```markdown
- Do keep an alert title at body size and one line at 390 px, whatever its heading level; don't let the heading tag
  set its size — see *Alerts and outcome flashes › Message length*.
```

- [ ] **Step 2: Run the full module verification.**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, `BundledAssetsTest`, the template tests, the whole module's tests and the JaCoCo gate. The CSS is rebuilt by the frontend plugin; no MySQL is needed.

- [ ] **Step 3: Check every changed state at 390 px.** The production CSS is the approved prototype's rule (Task 1's bundle test) and the production copies are the approved ones (Task 2's template tests), so the visual proof is the approved v2 prototype; open these states at 390 px:

- `v2/offer/show.html?id=9999` — *Offre introuvable*, one line;
- `v2/offer/show.html?id=8010&as=a` — *Cette offre n'est pas disponible*, one line;
- `v2/offer/new.html?mandate=204&match=9001` — *Offre déjà faite*, one line;
- `v2/visit.html?id=7007` — *Déclaration géolocalisée*, one line;
- `v2/mandate.html?id=301&ownership=pending&reason=in-flight` — *Vérification en cours*, one line.

`offer/received.html`'s unavailable state has no v2 twin: its copy is pinned by `ReceivedOfferTemplateTest`, and the measured *Offre indisponible* is 149 px in the 269 px title box. Every title computes 16 px / 600 / 20.8 px, occupies one line, and adds no horizontal scroll. A copy that still wraps is a finding: shorten it to the approved wording, never the layout.

- [ ] **Step 4: Check the diff.** `git diff --stat` names only the files above; the templates keep their `h1`/`h2` tags; `DESIGN.md` has one rule and one Do/Don't line; no prototype file changed (the approved prototype is already committed with this plan).

- [ ] **Step 5: Commit.**

```bash
git add DESIGN.md
git commit -m "docs(npc): record the one-line alert-title rule" -m "Refs #547"
```

## Definition of Done

- [ ] AC-1, AC-2: `.alert__title` is body-size / 600 / 1.3 in the built bundle, and no `h1`/`h2.alert__title` size override survives (Task 1).
- [ ] AC-3, AC-4: the five approved copies render, and every alert title on the mandate, visit and offer pages fits one line at 390 px (Task 2, Task 3).
- [ ] AC-5: `DESIGN.md` records the title rule and its 28-character / one-line limit under *Message length* (Task 3).
- [ ] AC-6: the approved PRD and v2 prototypes are the baseline; the production port follows them and the standing prototype is not re-edited (Spec, Task 3).
- [ ] AC-7: heading levels, alert anatomy, icons, colours and spacing are unchanged; pages without an alert are untouched (Tasks 1–2).
- [ ] `mvn verify` passes; no production file outside the list is touched; no prototype file is re-edited in the implementation branch.
