# The activity line's interested count reads *N intéressé(s)* everywhere (#659) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Partner Central activity line words the number of interested clients as *N intéressé(s)* — masculine,
concise, no *personnes* — on Mes mandats' cards, the mandate page and the listing page, through one rule; and the design
system's *Activity line* rule states that one wording.

**Architecture:** `ndopify-partner-central` views only. `MatchRules.interest` becomes the single wording rule:
`ListingStatsView` (Mes mandats, the listing page), `MandateController` (the mandate page's listing band) and
`SearchStatsView` (a signed search's line) all call it, and `MatchRules.interestShort` is deleted with its separate
wording. No template markup, CSS, server, DTO or web-core change, no release.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, `kotlin.test` + mockito-kotlin, jsoup template tests.

**Spec:** story [#659](https://github.com/wutsi/ndopify-mono/issues/659) — its body is the design. Approved prototype
(committed on `main` in `351ffe153`):
[`v2/assets/js/partner-central.js`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js)
(its `interestedLabel` is the wording to port),
[`v2/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/README.md)
(#659 row) and
[`v2/mandate.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/mandate.html)
(its page note). Port the wording; do not redesign. The prototype's `?activity=one` mock state is a review switch and
must not reach production.

## Baseline

- `MatchRules.interest` (l.140-145, "2 personnes intéressées") and `MatchRules.interestShort` (l.147-152,
  "2 intéressées"), both null at 0.
- `SearchStatsView.label` (l.29-36) builds the same segment inline
  (`plural(it, "intéressé", "intéressés")`) — the string's third copy; `SearchStatsView` already imports
  `MatchRules`.
- `ListingStatsView` (l.9-13 KDoc, l.25) uses `MatchRules.interest`; its KDoc says the mandate page differs.
- `MandateController` (l.553) builds the mandate page's listing band with `MatchRules.interestShort`.
- KDocs stating the old listing wording: `ListingView.kt:39`, `MandateCardView.kt:20`, `ListingStatsView.kt:9-13`,
  `MatchRules.kt:140-152`; `SearchStatsView.kt:29-36` states the search wording (already correct).
- Design system: [`docs/references/design/components.md` *Activity line*](https://github.com/wutsi/ndopify-mono/blob/main/docs/references/design/components.md#activity-line)
  (l.162-185) — the intro example (l.164-165) and *Wording* (l.182-183) prescribe the old split.
- Tests pinning the old wording: `MatchRulesTest` (l.461-472, `interest` + `interestShort`), `ListingStatsViewTest`
  (l.12-19, 27, 35, 43), `ListingViewsTest` (l.1163), `ListingControllerTest` (l.191), `ListingTemplateTest` (l.470,
  634), `HomeTemplateTest` (l.574, 660), `MandateCardsTest` (l.172, 187, 356), `HomeControllerTest` (l.652),
  `MandateControllerTest` (l.233, 260, 271), `MandateTemplateTest` (l.572).
- Call-site audit (grep `interestShort`, `MatchRules.interest`, `intéress` on `main`): the callers above and the tests
  above, nothing else. The v1 prototype (`src/main/html/` outside `v2/`) and
  `docs/prd/001-offer-process/prototype/` keep the old copy as records.

## Global Constraints

- Rules this change commits to: DRY-1 (one user-visible string, one home — the third inline copy goes), DRY-2 (the two
  rules change for the same reason and become one), KISS-1 and YAGNI-1 (delete `interestShort`, add no abstraction),
  TDD-2 (each behaviour is asserted through the rendered label and page), DOC-3 (KDocs and the design-system rule ship
  in the same PR), DS-5 (the wording is the approved prototype's; nothing else about the line moves), A11Y-4 (the
  visually-hidden prefix stays, so the number keeps its context).
- The wording is exactly `1 intéressé` / `N intéressés` (masculine, `N > 1`), the number joined to the word by a
  no-break space (U+00A0), and `null` at 0 so the segment is left out.
- Only the noun changes. Counts, segment order, the « · » join, the zero rule, the wrapping between counts, the gates,
  the links, the icon, the visually-hidden prefix, the classes and every `data-*` hook are untouched.
- No template, CSS, ndopify-server, DTO or ndopify-web-core change; no release.
- Never edit the v1 prototype, the PRD-001 prototype or the prototype README's historical rows.
- Never edit an existing test to make it pass unless this plan says the behaviour it pins changes (AC-1, AC-2); every
  other test passes unchanged.

## Review Focus

- A surviving *personne(s)* or *intéressée(s)* under `modules/ndopify-partner-central/src/main` or `src/test` — the
  third task's grep is the check, and a template or KDoc left with the old wording is the likely miss.
- `SearchStatsView.label` rebuilding the string inline instead of calling `MatchRules.interest` (DRY-1), or the view
  losing the zero rule while delegating.
- `interestShort` deleted but its test kept, or its KDoc merged into `interest` as a page exception (YAGNI-2, DRY-2).
- No-break spaces in expected strings: copy each test's existing convention — `.text()` assertions in
  `ListingTemplateTest` / `MandateTemplateTest` use plain spaces, `.wholeText()` assertions in `HomeTemplateTest` and
  the unit tests use `\u00A0`. Change only the words.
- `ListingStatsView`'s KDoc still claiming the mandate page says *N intéressées*.
- `components.md` leaving a *N personnes intéressées* mention or a mandate-page exception.
- `git status` showing anything this plan does not name.

---

### Task 1: the one rule and its call sites (TDD)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt` (l.140-152),
  `.../ui/mandate/SearchStatsView.kt` (l.29-36), `.../ui/listing/ListingStatsView.kt` (l.9-13), `.../ui/mandate/MandateController.kt`
  (l.553), `.../ui/listing/ListingView.kt` (l.39), `.../ui/mandate/MandateCardView.kt` (l.20)
- Test: `MatchRulesTest`, `SearchStatsViewTest`, `ListingStatsViewTest`, `ListingViewsTest`, `ListingControllerTest`,
  `MandateCardsTest`, `HomeControllerTest`, `MandateControllerTest` (same packages under `src/test/kotlin`)

- [ ] **Step 1: failing tests.** From `modules/ndopify-partner-central`, run
  `mvn -Pfast test -Dtest='MatchRulesTest,SearchStatsViewTest,ListingStatsViewTest'`.
  - `MatchRulesTest`: `interest(0)` is null; `interest(1)` is `"1\u00A0intéressé"`; `interest(3)` is
    `"3\u00A0intéressés"`. Delete the `interestShort` test with the function (the compiler will flag it until Step 3).
  - `SearchStatsViewTest`: keep the existing `"12\u00A0biens · 1\u00A0intéressé · …"` cases (they already pin the
    wording) and add the plural: a search with 2 interested reads `"2\u00A0biens · 2\u00A0intéressés"`.
  - `ListingStatsViewTest`: `ListingStats(501, 2, 1, 2)` → `"2\u00A0intéressés · 3\u00A0visites"`;
    `ListingStats(501, 1, 0, 1)` → `"1\u00A0intéressé · 1\u00A0visite"`; l.19's `MatchRules.interest(2)` case →
    `"2\u00A0intéressés"`; the `MatchRules.interestShort(0)` line (l.20) becomes `MatchRules.interest(0)`; the offers
    cases (l.27, 35, 43) read `"2\u00A0intéressés · …"`.
  - Then the controller/view tests: `ListingViewsTest` l.1163, `ListingControllerTest` l.191, `MandateCardsTest` l.172,
    187 and 356, `HomeControllerTest` l.652 → the same two words; `MandateControllerTest` l.233, 260 and 271 →
    `"2\u00A0intéressés · 2\u00A0visites"`, `"2\u00A0intéressés · 2\u00A0visites · 2\u00A0offres"`,
    `"2\u00A0intéressés"`. Leave the search-line assertions (l.870, 884, 899, `MandateCardsTest` l.266,
    `HomeControllerTest` l.548) untouched: they already read *intéressé(s)*.

- [ ] **Step 2: run them red.** The listing-side assertions and the `interestShort` test fail; report the failure
  output in the PR.

- [ ] **Step 3: the code.**
  - `MatchRules.interest`: `accepted.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "intéressé", "intéressés") }`.
    Its KDoc: one wording for every activity line (no *personnes*: the band's visually-hidden prefix says what the
    count is), null at 0 so the line leaves it out.
  - Delete `MatchRules.interestShort` and its KDoc; the mandate page is not a case of its own any more.
  - `SearchStatsView.label`: replace the inline `interested.takeIf { it > 0 }?.let { … }` with
    `MatchRules.interest(interested)` in the `listOfNotNull`.
  - `MandateController` l.553: `MatchRules.interestShort(…)` → `MatchRules.interest(…)`.
  - `ListingStatsView` KDoc l.9-13: one wording on every page, built by `MatchRules.interest`; drop the
    `interestShort` / *2 intéressées* sentence.
  - `ListingView.kt:39` and `MandateCardView.kt:20`: example strings become `"2 intéressés · 3 visites"`.

- [ ] **Step 4: green.** `mvn -Pfast test -Dtest='MatchRulesTest,SearchStatsViewTest,ListingStatsViewTest,ListingViewsTest,ListingControllerTest,MandateCardsTest,HomeControllerTest,MandateControllerTest'`.

### Task 2: the rendered pages say the same words

**Files:**
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt`
  (l.470, 634), `.../ui/home/HomeTemplateTest.kt` (l.574, 660), `.../ui/mandate/MandateTemplateTest.kt` (l.572)

- [ ] **Step 1: update the three expectations.** Keep each assertion's space convention (plain spaces under `.text()`,
  `\u00A0` under `.wholeText()`) and change only the words: `"2 personnes intéressées · 3 visites"` →
  `"2 intéressés · 3 visites"` (both `ListingTemplateTest` lines), `"2\u00A0personnes intéressées · 3\u00A0visites ·
  3\u00A0offres"` and `"2\u00A0personnes intéressées · 3\u00A0visites"` (`HomeTemplateTest`), `"2 intéressées · 2
  visites"` → `"2 intéressés · 2 visites"` (`MandateTemplateTest`). No template, fragment or CSS file changes: the
  templates render the label they are given.

- [ ] **Step 2: green.** `mvn -Pfast test -Dtest='ListingTemplateTest,HomeTemplateTest,MandateTemplateTest'`, then
  confirm `git status` names no file under `src/main/resources` or `src/main/assets`.

### Task 3: the design system and the last copies

**Files:**
- Modify: [`docs/references/design/components.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/references/design/components.md)
  (l.162-185)

- [ ] **Step 1: the wording rule.** In the *Activity line* intro (l.164-165), the listing example becomes
  *128 vues · 3 intéressés · 3 visites*; in *Wording* (l.182-183), replace the mandate-page / elsewhere split with one
  sentence: every activity line reads *N intéressé(s)*, the same word the search's line uses, with the no-break space
  between the number and the word and the line's zero rule unchanged. No other bullet moves.

- [ ] **Step 2: sweep for leftovers.** From the repository root:
  `rg -n "personnes? intéress|intéressées?" modules/ndopify-partner-central/src docs/references/design`.
  Every hit under `src/main` / `src/test` / `docs/references/design` is a miss; hits under
  `modules/ndopify-partner-central/src/main/html/` (the prototypes) and `docs/prd/` are records and stay.

- [ ] **Step 3: the module's verification command.** From `modules/ndopify-partner-central`: `mvn verify` (ktlint, the
  whole test suite, the coverage gate; no MySQL or server needed). It passes before the push.

---

## Self-review

- **Spec coverage:** AC-1 → Task 1 (one rule, every call site) and Task 2 (the pages); AC-2 → Task 1's null-at-0
  assertions and the untouched search/count tests; AC-3 → Task 3 Step 1; AC-4 → Task 1's untouched markup and Task 2's
  Step 2 check that no template/CSS file changed.
- **Placeholders:** none — every changed string and file is named, with the space convention it must keep.
- **Type consistency:** `MatchRules.interest(accepted: Int): String?` keeps its signature; `SearchStatsView.label` stays
  `String?` and still lists `String?` segments; `ListingStatsView.interest` stays `String?`.
