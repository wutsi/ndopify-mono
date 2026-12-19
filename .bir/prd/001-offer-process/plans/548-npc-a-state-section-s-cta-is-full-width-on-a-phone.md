# A State Section's CTA Is Full Width on a Phone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every `.btn` CTA in a state section (a `.mandate-panel` or an `.alert`) span the section's content below
640px, one per row, by making the alert's content div fill the alert and the alert's buttons full-width on a phone;
above 640px nothing changes.

**Architecture:** `modules/ndopify-partner-central` CSS only, plus the `DESIGN.md` record.
`src/main/assets/css/partner-central.css` gains `.alert > div { flex: 1; min-width: 0 }` and a mobile
`.alert .btn { width: 100% }`; the one-off `.doc-manage .alert > div` in `document.css` and
`.assignment__confirm > div` in `home.css` go. No template, controller, script, server, DTO, `ndopify-web-core`,
`ndopify-web` or `ndopify-esignature` change; `Shared code: none`.

**Tech Stack:** CSS in the esbuild bundle built by `mvn verify`; Kotlin, JUnit 5 with `kotlin.test` for the bundle
test.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/548. The enriched story (its *Enrichment* and *Prototype
approved (2026-12-06)* sections) is the design artifact. The approved prototype is the baseline to port, never to
redesign:

- `docs/prd/001-offer-process/prototype/assets/css/app.css` — the two rules on the PRD's offer states;
- `modules/ndopify-partner-central/src/main/html/v2/` — the same rules on the standing prototype (offer and received
  states, Telegram, home banner, ownership, publication), and the `.alert > .offer-state__icons { flex: none }`
  guard;
- `docs/prd/001-offer-process/README.md` — PRD-001, the story's product input.

The story's original text, its reporter's context and its `UI: yes` / `Shared code: none` lines stay as they are. There
is no open story-level prerequisite: the plan builds on merged work only. #543 and #547 are concurrent edits to
`offer/show.html` and `partner-central.css` / the v2 prototype, not `blockedBy`; whichever lands second rebases.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only, plus the `DESIGN.md` record. No `ndopify-dto`,
  `ndopify-server`, `ndopify-web-core`, `ndopify-web` or `ndopify-esignature` change, and no release.
- **DRY-1, SOC-1, SOC-4:** one content rule and one mobile CTA rule, both in `partner-central.css`; the page-level
  `.doc-manage .alert > div` and `.assignment__confirm > div` copies are deleted, never left beside the shared rule.
- **KISS-1, YAGNI-1:** no new class, variant, token, hex, size, radius, breakpoint, script or page rule. Do not add
  the `.alert > .offer-state__icons` guard to the served CSS: no production template has that markup; it is the v2
  prototype's own DOM guard.
- **DS-1, DS-2, DS-5:** reuse `.alert`, `.alert--*`, `.btn`, `.btn--compact` and the existing `--space-*`, `--step-*`,
  `--color-*` tokens; the approved prototype is ported, not redesigned, and a deviation is named in the PR.
- **TDD-2, TDD-3, TDD-4, TDD-7:** `BundledAssetsTest` fails first and pins the compiled artifact (rule present,
  one-offs absent); no template or jsdom test can measure a width, so the visual proof is the 390/768/1440 px check
  of the approved prototype. `kotlin.test` assertions only.
- **DOC-3, DOC-4:** the `DESIGN.md` rule ships in the same PR; the page copy stays French and is unchanged.
- **WEB-1, WEB-3, A11Y-8:** CSS only, server-rendered, mobile-first; at 390px and 200% zoom the page reflows with no
  horizontal scroll and each label stays inside its button.

## Review Focus

1. **The rule is copied instead of shared.** A page stylesheet or a new class carries the width/flex rule, or the
   `.doc-manage` / `.assignment__confirm` one-offs survive; `partner-central.css` is first in the bundle, so a later
   page sheet silently wins. Pinned by Task 1's `BundledAssetsTest` (rule present, one-offs absent).
2. **Desktop changes.** The mobile rule leaks above 640px, or a compact/outline button becomes full width there. The
   media query is `max-width: 639.98px`; Task 1's 768/1440 px check names each CTA's natural width.
3. **The rule hits a control it must not.** `.alert .btn` also reaches the assignment decline confirmation
   (`.assignment__actions .btn { flex: 1 1 0 }` keeps its two halves), but `.link-button--inline`, `.form__actions`
   and the KYC banners' inline links are not `.btn`s and must not change. Task 1's check covers the decline
   confirmation, a form and the home banners.
4. **The v2 icon block is stretched.** `.alert > div { flex: 1 }` has higher specificity than
   `.offer-state__icons { flex: none }`; the prototype keeps its `.alert > .offer-state__icons { flex: none }` guard,
   and the served CSS needs none because no production template has that markup. Check the v2 offer/received alert
   states' icon at 20px.
5. **The publication label widens the page.** `listing.css` makes its button `inline-block` with `white-space: normal`;
   the mobile `width: 100%` must reach it and its label must wrap inside the button at 390px.
6. **The design record drifts.** `DESIGN.md` restates token values instead of the rule, or contradicts the approved
   prototype. One short rule and one Do/Don't line only.

---

### Task 1: The shared rule in the served CSS and the one-offs

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/document.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the approved `.alert > div { flex: 1; min-width: 0 }` and mobile `.alert .btn { width: 100% }` in
  `docs/prd/001-offer-process/prototype/assets/css/app.css` and
  `modules/ndopify-partner-central/src/main/html/v2/assets/css/partner-central.css`; the v2
  `.alert > .offer-state__icons { flex: none }` guard.
- Produces: the built `public/assets/dist/app.min.css` with `.alert>div{flex:1;min-width:0}` and
  `.alert .btn{width:100%}`, and without `.doc-manage .alert>div` or `.assignment__confirm>div`.

- [ ] **Step 1: Write the failing bundle test.**

Add to `BundledAssetsTest` (and `import kotlin.test.assertFalse`):

```kotlin
@Test
fun stateSectionsGiveTheirActionsTheFullWidthOnAPhone() {
    val css = resource("public/assets/dist/app.min.css")
    assertTrue(css.contains(".alert>div{flex:1;min-width:0}"), "the alert content fills the alert")
    assertTrue(css.contains(".alert .btn{width:100%}"), "the mobile rule makes an alert CTA full width")
    assertFalse(css.contains(".doc-manage .alert>div"), "no doc-manage alert-content one-off")
    assertFalse(css.contains(".assignment__confirm>div"), "no assignment-confirm alert-content one-off")
}
```

- [ ] **Step 2: Run the test to verify it fails.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`
Expected: FAIL — the bundle has neither shared rule and still has both one-offs.

- [ ] **Step 3: Add the shared rules and delete the one-offs.**

In `src/main/assets/css/partner-central.css`, right after the `.alert { … }` rule and before
`.alert > div > * + *`, add:

```css
/* The alert's content fills the alert: its sentence must never size a state's action (#548). */
.alert > div {
    flex: 1;
    min-width: 0;
}
```

After the `.alert--error { … }` rule, add:

```css
/* Phones: a state section's CTA takes the panel's full width, whatever the sentence above it (#548). */
@media (max-width: 639.98px) {
    .alert .btn {
        width: 100%;
    }
}
```

In `src/main/assets/css/document.css`, delete:

```css
.doc-manage .alert > div {
    flex: 1;
    min-width: 0;
}
```

In `src/main/assets/css/home.css`, delete:

```css
.assignment__confirm > div {
    flex: 1;
    min-width: 0;
}
```

Do not change the `.alert` box (padding, gap, border, icon) nor the button variants. Do not add the
`.alert > .offer-state__icons` rule to the served CSS.

- [ ] **Step 4: Run the test to verify it passes.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`
Expected: PASS.

- [ ] **Step 5: Check the approved prototype at 390, 768 and 1440 px.**

Serve the standing prototype and open the states at 390px, then 768px and 1440px:

```bash
cd modules/ndopify-partner-central/src/main/html/v2
python3 -m http.server 8099
```

- `offer/show.html?id=8003` (refused), `?id=8004` (withdrawn), `?id=8005` (expired) — *Faire une nouvelle offre*
  spans the alert content at 390px, natural width at 768/1440px;
- `offer/new.html?mandate=204&match=9001` (conflict) and `?match=9002` (not accepted) — each CTA spans the alert
  content, one per row;
- `telegram.html?connected=1&disconnect=1` — *Déconnecter Telegram* and *Annuler* each span the alert content, one
  per row;
- `mandate.html?id=301&ownership=pending&reason=in-flight` (*Voir les documents*) and
  `mandate.html?id=301&listing=published&ownership=verified` (*Voir l'annonce*) — the compact CTA spans the alert
  content at 390px, keeps its compact width at 768/1440px;
- `listing.html?id=706` — *Voir les documents du mandat* spans the alert content and its label wraps inside it;
- `index.html` — *Connecter Telegram* spans the banner; the decline confirmation's *Accepter* / *Refuser* keep their
  two halves.

At 390px and at 195px (390 at 200% zoom), no page scrolls sideways. At 768/1440px the alert's content div fills the
alert, the CTAs keep their natural/compact widths, and the offer/received alert states keep their icon at 20px. The
form page (`offer/new.html?mandate=204&match=9008`) is unchanged, and the production KYC banners are not edited: the
diff names no `index.html`.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/main/assets/css/document.css \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "fix(npc): give a state section's CTA the full width on a phone" -m "Refs #548"
```

### Task 2: The design-system record and the full verification

**Files:**
- Modify: `DESIGN.md`

**Interfaces:**
- Consumes: Task 1's shared rules; the approved prototype's 390/768/1440 px review.
- Produces: the *State actions* rule and the Do/Don't line the next page author follows.

- [ ] **Step 1: Record the rule in `DESIGN.md`.**

In *Alerts and outcome flashes*, after the *Message length (mobile first)* note and before `### Tables`, add:

```markdown
#### State actions

A state section is a `.mandate-panel` or an `.alert` that reports where an item stands. The alert's content fills the
alert, so the sentence never sizes its action. Below 640px, every CTA of a state section is full width, one per row,
whatever the length of the sentence above it; from 640px it keeps its natural or compact width. A long label wraps
inside the button, never widening the page.
```

In *Do's and Don'ts*, add near the other button/message lines:

```markdown
- Do give a state section's CTA the panel's full width below 640px; don't size it by the sentence above it, and don't
  add a page-level width or flex rule — see *Alerts and outcome flashes › State actions*.
```

- [ ] **Step 2: Run the full module verification.**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, `BundledAssetsTest`, the module's tests and the JaCoCo gate. The CSS is rebuilt by the
frontend plugin; no MySQL is needed.

- [ ] **Step 3: Check the diff.**

`git diff --stat` names only `partner-central.css`, `document.css`, `home.css`, `BundledAssetsTest.kt` and
`DESIGN.md`. No template, script, controller, prototype or other module changed. The KYC banners' inline links are
untouched.

- [ ] **Step 4: Commit.**

```bash
git add DESIGN.md
git commit -m "docs(npc): record the full-width state-section CTA rule" -m "Refs #548"
```

## Definition of Done

- [ ] AC-1, AC-2: the closed offer and the four locked offer forms' CTAs span the alert content at 390px (Task 1,
      Step 5).
- [ ] AC-3, AC-4, AC-5, AC-6: Telegram disconnect, ownership, publication and the home Telegram banner CTAs span the
      alert content at 390px (Task 1, Step 5).
- [ ] AC-7: `.alert > div { flex: 1; min-width: 0 }` is in the built bundle; the v2 offer/received icon block keeps
      `flex: none` (Task 1, Step 1; prototype guard).
- [ ] AC-8: at 768/1440px every CTA keeps its natural/compact width (Task 1, Step 5).
- [ ] AC-9: at 390px and 195px no page scrolls sideways and the publication label wraps inside its button (Task 1,
      Step 5).
- [ ] AC-10: the one-offs are gone from both `document.css` and `home.css`; the rules exist once in
      `partner-central.css`; `DESIGN.md` records the rule (Task 1, Task 2).
- [ ] AC-11: `.assignment__actions` keeps its two halves, `.form__actions` and the cards are unchanged, and no
      `index.html` edit touches the KYC banners (Task 1, Steps 3 and 5).
- [ ] `mvn verify` passes; no production file outside the list is touched; no prototype file is re-edited in the
      implementation branch.
