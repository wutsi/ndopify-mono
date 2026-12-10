# One activity line (`.activity-stats`) without zero metrics (#645) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every activity line on Partner Central (a signed search's and a published listing's, on Mes mandats' cards, the mandate page and the listing page) is one `p.activity-stats` component in the light-gray band, a count of 0 is never printed, and a line with nothing to count is not rendered. The design-system entry ships with the approved prototype.

**Architecture:** `ndopify-partner-central` only. The zero rule moves into the views that build the labels (`label` becomes `String?`, null when every count is 0), so a template renders a line only when its label exists; the three templates and the bundled CSS swap `.search-stats` / `.listing-stats` for `.activity-stats` (+ `--link` on the card's search line). No server, DTO or web-core change, no release.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain CSS bundled by `build-assets.mjs`, `kotlin.test` + mockito-kotlin, jsoup template tests.

**Spec:** story #645 (its body is the design). Approved prototype (already committed on `main` with this plan's groom): `modules/ndopify-partner-central/src/main/html/v2/` — `index.html`, `mandate.html`, `listing.html`, `assets/css/home.css` (the `#645` block), `assets/js/partner-central.js` (`searchStatsOf` / `statsSummary`, the one zero rule), `README.md`; design system: [`docs/references/design/components.md` *Activity line*](https://github.com/wutsi/ndopify-mono/blob/main/docs/references/design/components.md#activity-line) and the [`DESIGN.md`](https://github.com/wutsi/ndopify-mono/blob/main/DESIGN.md) index row. Port from the prototype; do not redesign it. The `src/main/html/` tree is never edited, deleted or "cleaned up" (the v1 pages there keep the old classes on purpose).

## Baseline

- `src/main/assets/css/home.css` (~l.598-660): `.listing-stats` (+ `[data-page="mandate"] .listing-stats` band), `.search-stats`, `.mandate-card__search-stats`, a `max-width: 360px` rule.
- Templates: `fragments/mandate-card.html` (listing line `m.stats`, search line `m.searchStats`), `mandate.html` (l.195 `searchStats.shown`, l.202 `listingStats`), `listing.html` (l.98 `l.stats`); `index.html`'s header comment names the line.
- Labels: `SearchStatsView.label` (falls back to `EMPTY` = *Aucun bien correspondant*), `ListingStatsView.label` (joins `interest`, `visits.totalLabel`, offers), `MatchRules.interest` / `interestShort` (*Aucune …* at 0), `VisitStats.totalLabel` (*Aucune visite* at 0). `totalLabel`, `interest` and `interestShort` have no caller besides `ListingStatsView` / `MandateController` (verified by grep on `main` and `test`): the zero rule changes them in place. `VisitStats.label` (the visits panel, *Aucune visite*) is a different screen and stays.
- Tests that pin the old behaviour: `SearchStatsViewTest`, `ListingStatsViewTest`, `VisitStatsTest` (`totalLabel`), `MatchRulesTest` (`interest`, `interestShort`), `MandateCardsTest` (l.189, l.281), `HomeControllerTest` (l.548-551, l.656), `HomeTemplateTest` (l.621-623), `MandateControllerTest`, `MandateTemplateTest`, `ListingTemplateTest`, `BundledAssetsTest` (two tests name the old classes).

## Global Constraints

- Rules this change commits to: DRY-1 and DRY-4 (one component, one CSS rule, one zero rule per view, no per-page override), KISS-1 and YAGNI-1 (a nullable label, not a new "empty" view type; no new metric or placement), TDD-2 (each behaviour change starts from a failing test), WEB-1 (every page works without JavaScript; the line is server-rendered, `data-*` hooks unchanged), A11Y-4 (the icon stays `aria-hidden`, the visually-hidden prefix stays; the linked variant keeps a 44px touch target), DOC-3 (the design-system entry exists once, in `components.md`).
- The wording does not change: *N intéressées* on the mandate page, *N personnes intéressées* elsewhere, *N intéressé(s)* in a search line; every segment keeps its no-break space between number and word. Only zero counts and the empty line change.
- The zero rule applies to the activity lines only: `VisitStats.label`, the match/offer fragments' *Aucune offre* and *Aucune visite* empty states and every other screen keep their wording.
- The gates do not change: a search's line shows on an `APPROVED` mandate (`MatchRules.matched`), a listing's when published (and *Sous offre*); no line on a closed mandate or in *L'annonce*.
- A new Thymeleaf comment is `<!--/* … */-->` (#647), never a plain `<!-- -->`.
- Never edit an existing test to make it pass unless this plan says the behaviour it pins changes (AC-4/AC-5); every other template and controller test passes unchanged.
- No `*.search-stats` / `*.listing-stats` class remains under `src/main/resources` and `src/main/assets` (the `data-search-stats*` / `data-listing-stats*` hooks stay).

## Review Focus

- A label that is empty but not null (`""`), or a line gated on `m.searchStats` / `m.stats` being non-null while its label is null: the band would render empty. Check each of the five call sites (`MandateCards` listing + search, `ListingViews.kt:128`, `MandateController` search + listing) and each `th:if`.
- `SearchStatsView.shown` and `label` must agree (a line shows exactly when its label exists); `interested` is part of the label but not of today's `shown`.
- The card's linked search line: the prototype's `.activity-stats--link > a` styles the anchor itself, so the inner `<span>` around the label in `mandate-card.html` goes away; keep the anchor's `data-search-stats-link` and the visually-hidden prefix as the anchor's sibling.
- The old rules had a `mandate-card__search-stats` stacking rule (`position: relative; z-index: 1`, the card's stretched link sits under it): rename it with the class, do not drop it.
- `BundledAssetsTest` reads the minified bundle: a regexp for `.activity-stats` must match what the minifier emits (no spaces).
- Mojibake / no-break spaces (` `) in expected strings: copy them from the existing tests.

---

### Task 1: The zero rule in the views (TDD)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitStats.kt`, `.../ui/match/MatchRules.kt`, `.../ui/listing/ListingStatsView.kt`, `.../ui/mandate/SearchStatsView.kt`, `.../ui/mandate/MandateCards.kt`, `.../ui/mandate/MandateController.kt`
- Test: `VisitStatsTest`, `MatchRulesTest`, `ListingStatsViewTest`, `SearchStatsViewTest`, `MandateCardsTest`, `HomeControllerTest`, `MandateControllerTest` (same packages under `src/test/kotlin`)

- [ ] **Step 1: Failing tests.** Run with `mvn -Pfast test -Dtest=...` from `modules/ndopify-partner-central`.
  - `VisitStatsTest`: `VisitStats(0, 0).totalLabel` is `null`; 1 → `"1 visite"`, 3 → `"3 visites"` (the `label` test is untouched).
  - `MatchRulesTest`: `interest(0)` and `interestShort(0)` are `null`; 1 and 3 keep their texts.
  - `ListingStatsViewTest`: `ListingStats(501, 0, 0, 0)` → `label` is `null`; `ListingStats(501, 0, 0, 2)` (no interest, 2 visits) → `"2 visites"`; interested only → `"2 personnes intéressées"`; a `ListingStatsView(MatchRules.interestShort(0), null, 0).label` is `null`; the offers tests keep their strings, with a zero-offers case that drops the segment (already there).
  - `SearchStatsViewTest`: `MandateStats(201)` → `label` is `null` and `shown` is false (replaces the *Aucun bien correspondant* assertion, and the `EMPTY` constant goes); `shown` equals `label != null` for the offer-alone, visits-alone and interested-alone cases.
  - `MandateCardsTest`: l.189 `stats` for a published listing with nothing to count is `null` (was *Aucune personne intéressée · Aucune visite*); l.281, a signed search with `MandateStats(201)` has `searchStats == null` (was the *Aucun bien correspondant* label).
  - `HomeControllerTest`: l.548-551 the mandate with no pool has `searchStats == null`; l.656 the empty listing card `stats` is `null`.
  - `MandateControllerTest`: a listing mandate whose clients, visits and offers are all 0 puts `listingStats == null` in the model (l.233-261 keep their strings); a search with nothing to count puts `searchStats` in the model but `shown` is false (as today) or null, whichever the code in Step 2 keeps — assert the template-visible fact, no line.
  Run them: they fail.

- [ ] **Step 2: Implement.**
  - `VisitStats.totalLabel: String?` — `null` when `total == 0`, else the current text. Update its KDoc (*"1 visite", "3 visites", null at 0: the activity line leaves a zero out*).
  - `MatchRules.interest` and `interestShort` return `String?`, `null` at 0 (KDoc: the zero rule is the line's).
  - `ListingStatsView(val interest: String?, val visits: VisitStats?, val offers: Int)`; `label: String?` = the non-null segments joined by `" · "`, `null` when none (`.ifEmpty { null }`). Keep `of(stats)` returning the view; callers null the line through `label`.
  - `SearchStatsView.label: String?` — `null` when no segment; delete `EMPTY`; `shown` = `label != null`. Keep the four segments and their order unchanged.
  - `MandateCards`: the listing line's `stats` is `ListingStatsView.of(it)?.label` (already the shape; a null label now means no line); `searchStats` is `SearchStatsView.of(...)?.takeIf { it.shown }`.
  - `ListingViews.kt:128` already reads `ListingStatsView.of(stats)?.label`; nothing to change but check it compiles with the nullable.
  - `MandateController`: `listingStats` is `…?.takeIf { it.label != null }` so the model attribute is null when there is nothing to count; the `searchStats` attribute keeps its `matched` gate (the template still tests `shown`).
  - KDoc on the touched public members says the zero rule in one line; update the `SearchStatsView` class KDoc ("with zero segments left out; null when nothing is left").

- [ ] **Step 3: Run** the Step 1 tests again (green), then `mvn -Pfast test -Dtest='*StatsView*Test,VisitStatsTest,MatchRulesTest,MandateCardsTest,HomeControllerTest,MandateControllerTest'`.

- [ ] **Step 4: Commit** `feat(npc): leave the zero counts out of the activity lines` (`Refs #645`).

---

### Task 2: One component in the templates and the CSS (TDD)

**Files:**
- Modify: `src/main/resources/templates/fragments/mandate-card.html`, `templates/mandate.html`, `templates/listing.html`, `templates/index.html` (header comment), `src/main/assets/css/home.css`
- Test: `BundledAssetsTest`, `HomeTemplateTest`, `MandateTemplateTest`, `ListingTemplateTest`

- [ ] **Step 1: Failing tests.**
  - `BundledAssetsTest`: replace the two tests' old assertions. `theMandateCardActivityLineCentresItsIconOnTheText` becomes the card's linked variant: `.activity-stats--link` rule has `align-items:center` and `white-space:nowrap`, and `.activity-stats--link>a` has `text-overflow:ellipsis` (match the minified output, no spaces). `theMandatePageBandCardsAndFactsShipScoped` keeps its client-card/match-card assertions; its band assertions become: a `.activity-stats{...}` rule carries `max-width:none` and `background:var(--color-surface-alt)`, no `[data-page=mandate] .activity-stats` override exists, the bundle holds neither `.search-stats` nor `.listing-stats`.
  - `HomeTemplateTest`: the card's listing line is `p.activity-stats` and the search line `p.activity-stats.activity-stats--link` whose `a[data-search-stats-link]` text is the label (the `> span > span:last-child` selector for the listing line stays valid); the *Aucun bien correspondant* test (l.621-623) now asserts no `[data-search-stats]` for a search with nothing to count; a listing card whose `stats` is null has no `[data-listing-stats]` (already l.584).
  - `MandateTemplateTest`: both lines under the steps are `p.activity-stats` (no `.search-stats` / `.listing-stats` class); an unshown search line and a null `listingStats` render nothing (existing null assertions pass unchanged).
  - `ListingTemplateTest`: the line is `p.activity-stats`; null `stats` → none (existing).
  Run: they fail.

- [ ] **Step 2: Port the markup** from the prototype (`index.html`, `mandate.html`, `listing.html` under `v2/`), keeping the Thymeleaf attributes: `mandate-card.html` listing line `class="activity-stats"`, search line `class="activity-stats activity-stats--link mandate-card__activity-stats"` with the anchor holding the label directly (`<a th:href="@{${m.searchStats.url}}" th:text="${m.searchStats.label}" data-search-stats-link>`); `mandate.html` and `listing.html` lines `class="activity-stats"`. Update the nearby template comments that name the old classes or the wrap behaviour; write any new or rewritten comment as `<!--/* … */-->`. Update `index.html`'s header description (the search line no longer "wraps on a phone": it keeps one line, cut with an ellipsis).

- [ ] **Step 3: Port the CSS** into `src/main/assets/css/home.css`: replace the `.listing-stats`, `[data-page="mandate"] .listing-stats`, `.search-stats*`, `.mandate-card__search-stats` and the `360px` rules with the prototype's `#645` block (`.activity-stats`, `.activity-stats .icon`, `.activity-stats--link`, `.activity-stats--link > a`, `.mandate-card__activity-stats`, the `360px` rule on `--link`), tokens only (`--space-*`, `--color-surface-alt`, `--step-hint`, `--target`). Rebuild the bundle with the module's asset build (`mvn -Pfast test` runs `BundledAssetsTest` against it; if the bundle is built by `build-assets.mjs`, run it as `CLAUDE.md` of the module says).

- [ ] **Step 4: Verify.** `mvn -Pfast test -Dtest='BundledAssetsTest,HomeTemplateTest,MandateTemplateTest,ListingTemplateTest,HomeControllerTest,MandateControllerTest,ListingControllerTest'` is green. `grep -rnE '(^|[^-_a-z])(search|listing)-stats' src/main/resources src/main/assets` prints nothing but `data-*` attributes (and `mandate-card__activity-stats` is the only renamed hook).

- [ ] **Step 5: Commit** `feat(npc): one .activity-stats component for the activity lines` (`Refs #645`).

---

### Task 3: Design system, docs and the full verification

**Files:**
- Check: `docs/references/design/components.md`, `DESIGN.md` (both committed with the approved prototype), `modules/ndopify-partner-central/CLAUDE.md`

- [ ] **Step 1: AC-6.** Confirm `components.md` has the *Activity line* section and `DESIGN.md`'s index links it (they ship from the groom commit; if either is missing on the branch, restore them from the prototype commit — do not rewrite). Add a line to the module `CLAUDE.md` only if it already describes the old classes (`grep -n 'stats' modules/ndopify-partner-central/CLAUDE.md`); otherwise leave it.
- [ ] **Step 2: AC-1 sweep.** `grep -rn 'search-stats\|listing-stats' modules/ndopify-partner-central/src/main/resources modules/ndopify-partner-central/src/main/assets modules/ndopify-partner-central/src/test` shows only `data-*` hooks and test selectors on them.
- [ ] **Step 3: Verify the whole module.** From `modules/ndopify-partner-central`: `mvn verify` (ktlint, tests, JaCoCo gate) passes. No other module is built or changed.
- [ ] **Step 4: Open the PR** from the story branch to `main` (the plan is on `design`, never in the PR).
