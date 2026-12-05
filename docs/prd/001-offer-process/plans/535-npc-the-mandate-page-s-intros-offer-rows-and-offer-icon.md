# The Mandate Page's Intros, Offer Rows and Offer Icon — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The mandate page of a signed search (`/mandates/{id}`) is consistent between its sections:
- the intros of *Offres* and *Biens correspondants* take the hint size of the *Documents* intro;
- each `.offer-row` is a bordered card like a document row;
- the accepted match's offer line starts with an offer (price-tag) icon.

**Architecture:** Markup and CSS in `ndopify-partner-central` only: `templates/mandate.html`,
`templates/fragments/mandate-offers.html`, `templates/fragments/icon.html`, `src/main/assets/css/offers.css`, with
`MandateTemplateTest`, and the standing prototype `src/main/html/v2/` aligned first. No model attribute, view, DTO,
controller or server change.

**Tech Stack:** Thymeleaf 3; CSS in the esbuild bundle; JUnit 5 with `kotlin.test` and jsoup (real-Thymeleaf
`MandateTemplateTest`).

**Spec:** https://github.com/wutsi/ndopify-mono/issues/535. The enriched story is the design artifact: ACs 1 to 6 and
its *Assumptions*. The approved prototype is the baseline to port, never to redesign. It was approved 2026-12-05 and is
on the default branch with this plan:
- `docs/prd/001-offer-process/prototype/mandate-search.html` and `mandate-listing.html`;
- `assets/css/app.css` (the `#535` rules: `.offer-row`, `.match__offer-icon`) and `README.md` (assumption k).

The story's git stash draft (`story: mandate page section intros, bordered offer rows, offer icon`) is a reference
only. Do not apply it blindly: it lacks the standing-prototype change and the test assertions below.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. `Shared code: none`, so there is no release. `DESIGN.md`, the
  DTO, the server, web-core and the other web apps stay untouched.
- **DS-1, DS-2:** tokens only, no new size, colour or spacing value, no new component. The intros use
  `var(--step-hint)` (the `.documents__intro` value). The row card copies `.doc-row`'s border, surface and padding
  (`var(--space-3) var(--space-4)`, `var(--space-3)` under 360 px), with `var(--space-2)` between rows. The icon is
  `var(--color-info-fg)`, like `.doc-row__icon`.
- **DS-5:** port the approved pages. Name any other deviation in the PR.
- **DRY-1, SOC-4:** one rule serves both new intro classes; the card rule is the only `.offer-row` rule; the icon is
  one `fragments/icon.html` fragment, not an inline copy.
- **A11Y-1, A11Y-4, WEB-1:** the icon is decorative (`aria-hidden="true"`, `focusable="false"`), the offer number
  stays the link's accessible name, and the page reflows at 390 px and 200 % zoom without horizontal scroll. Works
  without JavaScript.
- **TDD-2:** template tests change first and must fail, asserting the rendered DOM with `kotlin.test`.
- **KISS-1, YAGNI-1:** no new model attribute, fragment parameter or script. Listing-mandate *Offres reçues* does not
  exist in production yet (`offerSection` is null there): AC 4 is met by the shared `.offer-row` class when #516 ships
  it.
- **DOC-3:** `modules/ndopify-partner-central/CLAUDE.md` is updated only if it describes the *Offres* rows or the
  offer box (check with grep); `src/main/html/v2/README.md` changes in the same PR.

## Review Focus

1. **The card must not touch the match card's offer box.** `.offer-row` is only the *Offres* list item; the match card
   uses `.match__offer-*`. A selector like `.match-card .offer-row` or a bare `.card` override would leak. Pinned by
   Task 2's class assertions and by reading the CSS diff.
2. **A first-row exception left behind.** `.offer-row:first-child { padding-top: 0; border-top: 0 }` must be removed:
   the first row is a card too.
3. **The icon inside the link.** The icon is a sibling before the link, never inside it: the link's text and its
   accessible name stay `Offre n° <number>`. Pinned by Task 2.
4. **The `.icon` default `margin-top`** (`partner-central.css`, `0.1em`) misaligns the icon in the flex line; the
   prototype zeroes it for `.match__offer-icon .icon`. Keep that.
5. **Standing prototype drift.** `src/main/html/v2/` is the standing prototype: edit only, delete nothing
   (`CLAUDE.md` › *Prototypes*).

---

### Task 1: Align the standing prototype with the approved pages

**Files:**
- Modify `modules/ndopify-partner-central/src/main/html/v2/mandate.html`:
  - line ~577: give the *Offres* intro `class="offers__intro"`;
  - the *Biens correspondants* section (`#matches-title`, ~line 598): check whether it has an intro paragraph. If it
    has, give it `class="matches__intro"`; if it has none, add the production intro (copy from `mandate.html`'s
    `data-matches-intro`) so the prototype matches the template (AC 6);
  - in `.match__offer-line` (~line 710): add the icon as the line's first child, copied from the approved
    `mandate-search.html` (`<span class="match__offer-icon"><svg class="icon" …price tag…></svg></span>`).
- Modify `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`: the same three changes as Task 2's
  CSS (shared intro rule, bordered `.offer-row`, `.match__offer-icon`).
- Modify `modules/ndopify-partner-central/src/main/html/v2/README.md`: add a #535 row after the #514 row (intros share
  the hint size, bordered offer rows, offer icon).

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/mandate-search.html` and `assets/css/app.css`.
- Produces: the standing prototype that the production template mirrors.

- [ ] **Step 1:** Edit `mandate.html` and `offers.css` as listed. `partner-central.js` (line ~4419, the offer line
  filler) writes the link and tag only, so the static icon span needs no script change; confirm by opening the page.
- [ ] **Step 2:** Open `v2/mandate.html` at 390 px and 1440 px with an accepted match that has an offer. Check: the
  console has no error, the rows are bordered cards, the icon sits left of the offer number, and nothing scrolls
  horizontally.
- [ ] **Step 3:** Add the README row.
- [ ] **Step 4:** Commit `docs(npc): align the mandate page's intros, offer rows and offer icon in the standing
  prototype` (`Refs #535`).

### Task 2: The template, its icon fragment and its CSS

**Files:**
- Modify `modules/ndopify-partner-central/src/main/resources/templates/fragments/icon.html`: add
  `<svg th:fragment="offer" class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
  stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">` with the approved price-tag
  paths (`<path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><circle cx="7"
  cy="7" r="1.5"/>`), in the style of the `pin` and `chart` fragments. Update the file's header comment only if it
  lists the fragments.
- Modify `templates/fragments/mandate-offers.html`: `<p … data-offers-intro>` gets `class="offers__intro"`.
- Modify `templates/mandate.html`:
  - `<p data-matches-intro>` (line ~445) gets `class="matches__intro"`;
  - in `.match__offer-line` (line ~548), before `.match__offer-link`:
    `<span class="match__offer-icon"><svg th:replace="~{fragments/icon :: offer}"></svg></span>`.
- Modify `src/main/assets/css/offers.css`:
  - add `.offers__intro, .matches__intro { font-size: var(--step-hint); }` (the `.documents__intro` value; no new
    token);
  - replace the `.offer-row` rule and drop `.offer-row:first-child`: `padding: var(--space-3) var(--space-4); border:
    1px solid var(--color-border); background: var(--color-surface);` plus `@media (max-width: 359px) { .offer-row {
    padding: var(--space-3); } }`;
  - `.offer-list > li + li` margin becomes `var(--space-2)` (the documents list's gap; read `document.css` to confirm
    the value the document rows use, and use it);
  - add `.match__offer-icon { display: inline-flex; color: var(--color-info-fg); }` and
    `.match__offer-icon .icon { margin-top: 0; }`, placed next to `.match__offer-line`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`,
  in the *Offres thread and the accepted match's offer box (#514)* block (~line 1979). Reuse its `offerSummary()`,
  `withMatches(...)`, `render(APPROVED)` and `plain(...)` helpers.

**Interfaces:**
- Consumes: the existing model (`offerSection`, `matchSection`, `matchOffers`). Nothing new.
- Produces: `.offers__intro`, `.matches__intro`, `.match__offer-icon` as test hooks and styles.

- [ ] **Step 1: Change the tests first.** Add to `MandateTemplateTest`:
  - `the Offres and Biens correspondants intros share the hint-size classes`: with two offers and an accepted match,
    `[data-offers-intro]` has class `offers__intro` and `[data-matches-intro]` has class `matches__intro`; their text
    is unchanged (assert the existing copy).
  - `the offer line starts with a decorative offer icon, before the link`: with an accepted match and an offer, in
    `[data-match-offer-line]` the first element child is `span.match__offer-icon` containing one `svg` with
    `aria-hidden="true"` and `focusable="false"` and `class` containing `icon`; the next sibling is
    `a[data-match-offer-link]` whose text is still `Offre n° OFF-2026-000042` and which contains no `svg`; the tag
    `[data-match-offer-tag]` is unchanged. Also assert `match__offer-none` / `data-match-offer-new` render with no
    icon when the accepted match has no offer.
  - `the offer rows are plain list items of the offers list`: each `[data-offers-list] > li` is
    `.offer-row` and keeps its title link and context link (extend the existing `thread lists the offers newest
    first` assertions rather than duplicating them if they already cover it).
  Run `mvn test -Dtest=MandateTemplateTest` in the module: the first two fail (no class, no icon).
- [ ] **Step 2:** Make the template, fragment and CSS edits above. Re-run `MandateTemplateTest`: green.
- [ ] **Step 3:** Run `mvn verify` in `modules/ndopify-partner-central` (ktlint, JaCoCo gate) and `grep` the module's
  `CLAUDE.md` and the `v2/README.md` for text that describes the old border-top rows; fix it (DOC-3).
- [ ] **Step 4:** Render the page (`mvn spring-boot:run`, local seed) or the real-Thymeleaf test output and compare to
  the approved `mandate-search.html` at 390 px and 200 % zoom: bordered cards, the first row included, the icon
  left of the offer number, no horizontal scroll. The match card's own offer box is unchanged apart from the icon.
- [ ] **Step 5:** Commit `feat(npc): the mandate page's intros, offer rows and offer icon` (`Refs #535`).
