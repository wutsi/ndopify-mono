# Listing mandate page: activity band, client cards and listing facts (#643) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On a LISTING mandate's page, the activity line is a full-width light-gray band reading "N intéressées", the *Suivi des correspondances* client cards share the SEARCH match card's rules, and the *L'annonce* card states the listing's facts.

**Architecture:** `ndopify-partner-central` only. A short interest label for the mandate page, a facts list on `MandateListingCardView` rendered through the existing `fragments/listing-facts` fragment, and a CSS port of the approved prototype into `src/main/assets/css/home.css`. No server, DTO or web-core change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain CSS bundled by `build-assets.mjs`, `kotlin.test` + mockito-kotlin.

**Spec:** story #643 (its body is the design); approved prototype `modules/ndopify-partner-central/src/main/html/v2/mandate.html` with `v2/assets/css/home.css` (sections tagged `#643`), `v2/assets/css/listing.css` (the `.listing-facts` base rule the prototype lacked) and `v2/assets/js/partner-central.js` (`statsSummary`, `renderListingFacts`). Reference: <https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/mandate.html>.

## Global Constraints

- Rules this change commits to: SOC-4 (one concern per package: label in `ui/match`, card facts in `ui/listing`), DRY-1 and DRY-4 (the card reuses `PublishedListingViews.facts` and `fragments/listing-facts`; no copied markup or wording), KISS-1, YAGNI-1 (no new fact, no parking), TDD-2 (tests assert the rendered page and the view, not internals), DOC-3 (KDoc updated where the label or card changes), WEB-1 (page works without JavaScript), A11Y-4 (tokens only, so contrast follows the design system), DS-1 (design-system tokens, no hard-coded colour or size).
- No new colour, spacing or size value: `--color-surface-alt`, `--space-1/2/3`, `--step-body`, `--step-hint` only.
- SEARCH mandate page, listing page, offer pages and Mes mandats look and read unchanged; `.listing-facts` (listing.css) keeps its look for its existing callers.
- The mandate page's interest label is the only one that changes: "N intéressées"; `MatchRules.interest` ("N personnes intéressées") stays for Mes mandats and the listing page.
- Facts: rooms, bathrooms, area, furnished, in `PublishedListingViews.facts`' order and wording; never parking on this card.
- Standing prototype `src/main/html/` is never deleted or cleaned up.

## Review Focus

- A listing stating no fact must render no `[data-listing-facts]` element at all (the fragment guards on an empty list); a listing that could not be loaded (`listing == null`) must render none either.
- A sale states no furnishing: no *Meublé* fact even when `furnitureType` is `FULLY_FURNISHED`; `UNKNOWN`/`null` furnishing shows nothing.
- A fifth shared fact (parking) must not leak onto the card.
- `.listing-stats` lives in `home.css` for three pages: the band must stay scoped to `[data-page="mandate"]` so `listing.html` and Mes mandats keep the plain line.
- The band's `max-width: none` is the fix for the global `p` measure; without it the band stops short of its section.
- A zero interest on the mandate page reads "Aucune intéressée", one reads "1 intéressée" (non-breaking space after the number).

---

### Task 1: The mandate page's short interest label

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt` (next to `interest`, line ~140)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:552-554`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsView.kt` (KDoc only, if the example wording needs it)
- Test: `.../ui/match/MatchRulesTest.kt`, `.../ui/mandate/MandateTemplateTest.kt:515-532`

**Interfaces:**
- Produces: `MatchRules.interestShort(accepted: Int): String` — `0` → `"Aucune intéressée"`, `1` → `"1 intéressée"`, `n > 1` → `"n intéressées"`.
- Consumes: `ListingStatsView(interest: String, visits: VisitStats?, offers: Int)` unchanged.

- [ ] **Step 1: Write the failing tests**
  - In `MatchRulesTest`, `fun interestShort()` asserting the three cases above; `interest()` stays as is.
  - In `MandateTemplateTest` `approved - landlord with listing published - activity`, change the expected text to `"2 intéressées · 2 visites"` (non-breaking spaces as the label emits them).
- [ ] **Step 2: Run** `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='MatchRulesTest,MandateTemplateTest'` — expect the two to FAIL.
- [ ] **Step 3: Implement** `MatchRules.interestShort` with KDoc ("the mandate page's activity band: it already says it is the listing's, so no *personnes*"), and call it instead of `MatchRules.interest` where `MandateController` builds `listingStats`. `MandateCards` / `ListingViews` keep `ListingStatsView.of` and `interest`. Grep `MandateControllerTest` and other tests for the old mandate-page wording and update only assertions on the mandate page's `listingStats`.
- [ ] **Step 4: Run** the same command — PASS.
- [ ] **Step 5: Commit** `feat(npc): the mandate page's listing activity reads "N intéressées"` with `Refs #643`.

### Task 2: The *L'annonce* card states the listing's facts

**Files:**
- Modify: `.../ui/listing/PublishedListingViews.kt` (add `cardFacts`)
- Modify: `.../ui/listing/ListingView.kt` (`MandateListingCardView.facts`, KDoc)
- Modify: `.../ui/listing/ListingViews.kt:604-640` (`forMandate` takes a `TenantFormatter`)
- Modify: `.../ui/mandate/MandateController.kt:557` (pass `formatter()`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (inside `.listing-summary__body`, after `[data-listing-title]`)
- Test: `.../ui/listing/ListingViewsTest.kt`, `.../ui/listing/PublishedListingViewsTest.kt`, `.../ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Produces: `PublishedListingViews.cardFacts(listing: Listing, formatter: TenantFormatter): List<FactView>` = `facts(listing, formatter).filter { it.icon != "parking" }` (internal, same order and wording as `facts`); `MandateListingCardView.facts: List<FactView>` (default `emptyList()`, last constructor parameter, so existing constructions compile); `ListingViews.forMandate(mandate, listingId, listing, locations, images, formatter: TenantFormatter)`.
- Consumes: `FactView(icon, value)`, `fragments/listing-facts :: facts(items)` (guards on an empty list, markup `ul.listing-facts[data-listing-facts]`).

- [ ] **Step 1: Write the failing tests**
  - `PublishedListingViewsTest`: `cardFacts` of a rental stating rooms 3, bathrooms 2, area 120, parkings 1, `FULLY_FURNISHED` equals `[bed "3 chambres", bath "2 salles de bains", area "120 m²", furnished "Meublé"]` (value formatting as `facts` does, no parking); a sale with `FULLY_FURNISHED` has no `furnished`; a listing stating none is empty; `furnitureType` `UNKNOWN` shows no `furnished`.
  - `ListingViewsTest`: `mandate - published` and a draft (`status = DRAFT`) cards carry the facts; `listing == null` gives `facts` empty.
  - `MandateTemplateTest`: a published listing mandate page renders `[data-listing-card] [data-listing-facts] li` with texts `3 chambres`, `2 salles de bains`, `120 m²`, `Meublé` after `[data-listing-title]`; a listing stating none renders no `[data-listing-facts]`; a draft listing with facts renders them.
- [ ] **Step 2: Run** `mvn -Pfast test -Dtest='PublishedListingViewsTest,ListingViewsTest,MandateTemplateTest'` — expect FAIL (compile or assertion).
- [ ] **Step 3: Implement** the signatures above. In `forMandate`, set `facts = listing?.let { PublishedListingViews.cardFacts(it, formatter) } ?: emptyList()` on the card; update the `MandateListingCardView` and `forMandate` KDoc (facts, not parking). In `mandate.html`, add `<th:block th:replace="~{fragments/listing-facts :: facts(${card.facts})}"></th:block>` right after the `[data-listing-title]` paragraph, with a short `#643` comment. Update every `forMandate(...)` call in tests to the new signature.
- [ ] **Step 4: Run** the same command — PASS.
- [ ] **Step 5: Commit** `feat(npc): the listing card on a mandate states its facts` with `Refs #643`.

### Task 3: Port the approved prototype's CSS

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (`.listing-stats` ~line 600; the `.match` block ~1302-1345 and its `[data-match-list]` gap; `.listing-summary` block ~652-725)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the markup of Tasks 1-2 (no template change here); `.listing-facts` base rule already in `listing.css` (production), unchanged.

Port every declaration of the prototype's `#643` hunks (`git diff main -- modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css`), named so none is dropped:
- `[data-page="mandate"] .listing-stats`: `box-sizing: border-box; max-width: none; padding: var(--space-2) var(--space-3); background: var(--color-surface-alt);` (after the plain `.listing-stats` rules, so `listing.html` and Mes mandats stay plain).
- Group `.proposal-card` with `.match` in each shared rule: `padding: var(--space-2) var(--space-3)`; `article > * + *` margin `var(--space-1)`; `.assignment__head` `flex-wrap: nowrap; align-items: center; gap: var(--space-2)`; title `.match__title, .proposal-card .assignment__type` `min-width: 0; font: 600 var(--step-body) / 1.3 var(--font-body)`; `.assignment__details summary` `min-height: var(--target); font-size: var(--step-hint)`; list gap `[data-match-list] > * + *, [data-proposals-list] > .assignment + .assignment` (the existing `[data-proposals-list] > * + *` rule is replaced by it; keep the group-title rule it already has).
- `.listing-summary .listing-facts` (`gap: var(--space-1) var(--space-3); padding: 0; border: 0; background: none`), `.listing-summary .listing-facts li { gap: var(--space-1) }`, `.listing-summary .listing-facts strong { font-size: var(--step-hint) }`, `.listing-summary .listing-facts .icon { width: 1rem; height: 1rem; margin-top: 0 }`.

- [ ] **Step 1: Write the failing test** in `BundledAssetsTest`: `theMandatePageBandCardsAndFactsShipScoped` asserting on `app.min.css`: a `[data-page=mandate] .listing-stats{...}` rule containing `max-width:none` and `background:var(--color-surface-alt)`; `.match,.proposal-card{` present; `.proposal-card .assignment__type` present in the grouped title rule with `--step-body`; `.listing-summary .listing-facts{` containing `border:0`; and that the plain `.listing-stats{` rule has no `background`.
- [ ] **Step 2: Run** `mvn -Pfast test -Dtest=BundledAssetsTest` — expect FAIL.
- [ ] **Step 3: Implement** the port above; a later rule wins, so keep each hunk after the rule it overrides and do not reorder `build-assets.mjs`'s files.
- [ ] **Step 4: Run** `BundledAssetsTest`, then `mvn verify` in `modules/ndopify-partner-central` (ktlint, tests, coverage) — PASS. Open `target/classes` is not needed; eyeball the page against the prototype at 360 px and 1440 px if a local server is available.
- [ ] **Step 5: Commit** `feat(npc): style the listing mandate's band, client cards and facts` with `Refs #643`.
