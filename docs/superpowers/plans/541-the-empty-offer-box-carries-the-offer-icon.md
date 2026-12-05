# The empty offer box carries the offer icon — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the accepted match's empty offer box (*Aucune offre*) the same decorative price-tag icon the filled offer line already carries, so the two states of the match card's *Offre* section read consistently.

**Architecture:** The approved PRD-001 prototype is ported into the Thymeleaf template (`templates/mandate.html`) and the module's bundled CSS (`src/main/assets/css/offers.css`), and mirrored in the standing prototype (`src/main/html/v2/mandate.html`, `src/main/html/v2/assets/css/offers.css`, `src/main/html/v2/README.md`). The empty line reuses the shipped `fragments/icon :: offer` fragment and the `.match__offer-icon` rule; no new component or token. A template test changes from asserting no icon to asserting the icon, so the change is test-first.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, plain CSS in `src/main/assets/css` (bundled by `build-assets.mjs`), `kotlin.test` + Jsoup `MockMvc` template tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/541 — approved prototype: `docs/prd/001-offer-process/prototype/{mandate-search.html,assets/css/app.css,README.md}` (committed with this plan).

## Global Constraints

- **Scope:** only `modules/ndopify-partner-central`; `Shared code: none`. No `ndopify-dto`, `ndopify-web-core` or `ndopify-server` change (SOC-4).
- **The approved prototype is the appearance baseline** (DS-5): port it, do not redesign. The PRD prototype files are committed with this plan; do not edit them in implementation.
- **One concern** (SOC-1): only the accepted match's empty offer box changes. Leave the filled offer line, its linked number, its badge, the *Faire une offre* action and the card's other rows untouched (YAGNI-1).
- **Reuse, no new token** (DRY-1, DS-1, DS-2): the icon is the shipped `fragments/icon :: offer` SVG; the empty line reuses `.match__offer-line`'s flex rule and `.match__offer-icon`. No new token, size, colour, component or hard-coded value.
- **Decorative icon** (A11Y-4, A11Y-9): the SVG stays `aria-hidden="true"`, `focusable="false"`; the state is carried by the visible *Aucune offre* text, then the *Faire une offre* link.
- **No-JS baseline** (WEB-1, WEB-2): the icon and the text are server-rendered; the box works without JavaScript.
- **French copy** unchanged; code, comments and docs in English (DOC-4).
- **Tests** (TDD-2, TDD-3): `kotlin.test` assertions and the module's existing Jsoup template test; no new test framework.
- **Docs** (DOC-3): the module instructions and the standing prototype's README change in the same PR.
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` passes (ktlint + tests + coverage).

## Review Focus

1. **The empty box at 390 px / 200 % zoom** — icon + *Aucune offre* at the left, *Faire une offre* at the right; no collision, no horizontal scroll, the box wraps. Pin with the template render and the CSS review.
2. **The filled line is unchanged** — `the offer line starts with a decorative offer icon, before the link` must still assert the icon, the linked number and the badge. A careless CSS fold must not restyle `.match__offer-line`.
3. **The test reversal** — the shipped `no offer renders no offer icon` asserted the opposite; it must become the positive assertion. A developer who "fixes" a red suite by removing the icon ships the bug.
4. **The standing prototype's JS** — `fillMatchOffer` hides `.match__offer-line` and shows `.match__offer-none`; the icon must live inside the `none` element and the JS must not overwrite its text.
5. **The decorative icon** — `aria-hidden="true"`, `focusable="false"`; the empty state is still announced as *Aucune offre*, not as an image.

---

### Task 1: The empty offer box carries the icon in production

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:545-562`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css:83-120`
- Modify: `modules/ndopify-partner-central/CLAUDE.md:499-501`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:2098-2106`

**Interfaces:**
- Consumes: `fragments/icon :: offer` — the shipped inline SVG (`class="icon"`, `aria-hidden="true"`, `focusable="false"`); `MatchOfferViews.byMatch` — the model's `matchOffers[match.id]`, `null` in the `none` state.
- Produces: `[data-match-offer-none]` is a `<p class="match__offer-none">` whose first element child is a `.match__offer-icon` span holding the SVG, followed by the *Aucune offre* text; `.match__offer-none` shares `.match__offer-line`'s flex rule.

- [ ] **Step 1: Replace the no-icon test with the icon test**

In `MandateTemplateTest`, replace `no offer renders no offer icon` (around line 2098) with:

```kotlin
@Test
fun `no offer renders the offer icon before Aucune offre`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))

    val box = render(APPROVED).selectFirst("[data-match-id=9001] .match__offer-box")!!
    val none = box.selectFirst("[data-match-offer-none]")!!

    val icon = none.children().single()
    assertEquals("span", icon.tagName())
    assertTrue(icon.hasClass("match__offer-icon"))
    val svg = icon.selectFirst("svg")!!
    assertTrue(svg.hasClass("icon"))
    assertEquals("true", svg.attr("aria-hidden"))
    assertEquals("false", svg.attr("focusable"))
    assertEquals("Aucune offre", plain(none))
    assertNotNull(box.selectFirst("[data-match-offer-new]"))
}
```

Leave `no offer shows Aucune offre and Faire une offre` and `the offer line starts with a decorative offer icon, before the link` unchanged — they guard the text/action and the filled line (AC-2).

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: FAIL — `[data-match-offer-none]` has no `.match__offer-icon`.

- [ ] **Step 3: Add the icon to the empty box in `templates/mandate.html`**

In the offer box's `th:block th:if="${offer == null}"`, replace:

```html
<p class="match__offer-none" data-match-offer-none>Aucune offre</p>
```

with:

```html
<p class="match__offer-none" data-match-offer-none>
    <span class="match__offer-icon"><svg th:replace="~{fragments/icon :: offer}"></svg></span>
    Aucune offre
</p>
```

Update the comment above `.match__offer` to name #541: the empty box now leads with the same decorative offer icon as the filled line, with *Aucune offre* and *Faire une offre* unchanged.

- [ ] **Step 4: Share the filled line's flex rule with the empty line in `src/main/assets/css/offers.css`**

Change the `.match__offer-line` selector to `.match__offer-line, .match__offer-none`, keep its declarations, and delete the standalone:

```css
.match__offer-none {
    font-size: var(--step-hint);
}
```

Add a short comment naming #541 (the empty box carries the same decorative icon; the two lines are one flex row). Do not touch `.match__offer-icon`, `.match__offer-icon .icon`, `.match__offer-link` or `.match__offer-new`.

- [ ] **Step 5: Update the module instructions**

In `modules/ndopify-partner-central/CLAUDE.md`, the sentence that describes the accepted match's offer box (around line 501), say that each offer line — the filled line and the *Aucune offre* box — starts with the decorative offer icon.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: PASS, including `the offer line starts with a decorative offer icon, before the link` and `no offer shows Aucune offre and Faire une offre`.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/assets/css/offers.css \
        modules/ndopify-partner-central/CLAUDE.md \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "fix(npc): the empty offer box carries the offer icon (#541)"
```

---

### Task 2: Keep the standing prototype in sync

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html:700-720`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css:160-235`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md` (the prototype change table, after the #535 row)
- Verify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` (`fillMatchOffer`, around line 4402)

**Interfaces:**
- Consumes: the Task 1 production change as the reference; the standing prototype's `fillMatchOffer` toggles `.match__offer-none.hidden` and never rewrites its text.
- Produces: `src/main/html/v2/mandate.html?id=204#match-9011` (accepted match, no offer) shows the icon, *Aucune offre* and *Faire une offre*; `#match-9008` (filled line) is unchanged; the v2 README records the #541 change.

- [ ] **Step 1: Add the icon to the standing prototype's empty box**

In `src/main/html/v2/mandate.html`, inside `<p class="match__offer-none" data-match-offer-none hidden>`, add the same inline price-tag SVG the filled line uses (`<span class="match__offer-icon"><svg class="icon" ... aria-hidden="true" focusable="false">...</svg></span>`) before *Aucune offre*. Update the comment above the offer box.

- [ ] **Step 2: Share the flex rule in `src/main/html/v2/assets/css/offers.css`**

Fold `.match__offer-none` into `.match__offer-line`'s flex selector (same declarations), delete the standalone `.match__offer-none { font-size: var(--step-hint); }`, and add a #541 comment. Do not change the other `.match__offer-*` rules.

- [ ] **Step 3: Confirm the prototype JS keeps the icon visible**

Open `src/main/html/v2/assets/js/partner-central.js`, find `fillMatchOffer`: it sets `none.hidden = false` / `true` and does not assign `none.textContent`. If any path rewrites the element's text, keep the icon (build it in markup and only toggle `hidden`). No change is expected.

- [ ] **Step 4: Walk the two states**

Open `src/main/html/v2/mandate.html?id=204#match-9011` (accepted match, no offer): the grey box shows the decorative icon, *Aucune offre* and *Faire une offre*. Open `src/main/html/v2/mandate.html?id=204#match-9008` (accepted match with an offer): the filled line is unchanged (icon, linked number, badge).

- [ ] **Step 5: Update the standing prototype's README**

In `src/main/html/v2/README.md`, add a row to the prototype change table after the #535 row: the empty offer box of an accepted match now leads with the same decorative price-tag icon as the filled line; `.match__offer-none` shares `.match__offer-line`'s flex rule; *Aucune offre*, *Faire une offre*, the filled line, badge and card rows are unchanged.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/mandate.html \
        modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css \
        modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "docs(npc): mirror the empty offer icon in the standing prototype (#541)"
```

---

## Self-Review

- **Spec coverage:** AC-1 (empty box icon) → Task 1 Steps 1–4; AC-2 (filled line unchanged) → Task 1 Step 1's unchanged filled-line test; AC-3 (decorative) → Task 1 Step 1 asserts `aria-hidden` / `focusable`; AC-4 (390 px / 200 %) → Review Focus 1 and the CSS fold; AC-5 (standing prototype) → Task 2. Dependencies: none, so no `blockedBy`.
- **Step scan:** each step is one action with a checkable result; the template, test and CSS changes carry code; the doc step names the sentence to change.
- **Type consistency:** the template/class names (`match__offer`, `match__offer-box`, `match__offer-line`, `match__offer-none`, `match__offer-icon`, `data-match-offer-none`) match the shipped markup; no new Kotlin type or signature.
- **Review Focus:** each line has an owning task/test (1 → Task 1 Steps 4, 6; 2 → Task 1 Step 1's filled-line test; 3 → Task 1 Step 1; 4 → Task 2 Step 3; 5 → Task 1 Step 1).
- **Proportion:** the change is a template line, a CSS fold, a test reversal and a prototype sync; the plan matches it.
