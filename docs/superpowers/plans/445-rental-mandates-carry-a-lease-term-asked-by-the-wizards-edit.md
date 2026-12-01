# Rental Mandates Carry a Lease Term — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every rental mandate carry a required lease term of 1 to 12 months. *Trouver un bien* and *Proposer un bien* ask for it, the mandate edit page lets the agent change it, and the mandate page lists it. The listing's *Conditions* select also accepts the short terms a listing inherits from its mandate.

**Architecture:** The change is in Partner Central only. `ndopify-dto` already carries `leaseTerm` on `Mandate`, `CreateMandateRequest` and `UpdateMandateRequest`. `ndopify-server` already stores it, prints it in the contract, computes the co-brokerage base from it and copies it onto the listing. The month lists and the one error sentence have a single home in `ui/listing/RentalTerms`. Each page's `<Feature>Rules` calls them, and each template renders a native `<select>` built from a model attribute.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, JUnit 5 + `kotlin.test`, mockito-kotlin, standalone MockMvc and real-Thymeleaf template tests, the esbuild bundle and its `node:test` + jsdom suite.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/445 — the enriched story is the design artifact.

**Approved prototype (on the default branch with this plan). Port it; don't design it again:**

- `modules/ndopify-partner-central/src/main/html/v2/find-property.html`, `assets/js/find-property.js` — the budget step's *Durée du bail souhaitée*, the error, and the review's *Bail de N mois*.
- `modules/ndopify-partner-central/src/main/html/v2/offer-property.html`, `assets/js/offer-property.js` — the terms step's *Durée du bail* after *Caution demandée*, and the review's *Conditions* line.
- `modules/ndopify-partner-central/src/main/html/v2/mandate/edit.html`, `assets/js/partner-central.js` — the budget group's field after the moving date, its summary and the refused save (`?id=201&errors=1`). The same JS file holds the mandate page's *Durée du bail* criterion (`mandate.html?id=202`).
- `modules/ndopify-partner-central/src/main/html/v2/listing/conditions.html` — *Non précisée*, 1–12, 24 and 36 mois (`?id=707`).
- `modules/ndopify-partner-central/src/main/html/v2/README.md` — the #445 record, its states table, the journey and the critique.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. `ndopify-dto`, `ndopify-server`, `ndopify-web-core`, `ndopify-web` and `ndopify-esignature` are untouched. No release and no version bump (DRY-4 does not apply).
- **API-3 / DATA-3:** no contract or schema change. `leaseTerm` already exists on the DTOs and in `T_MANDATE` / `T_LISTING`.
- **DRY-1:** these values live in `RentalTerms` only: the mandate's lease months (`1..12`), the listing's choices (`1..12, 24, 36`), the error *Indiquez la durée du bail.* and the review line *Bail de N mois*. No template hard-codes a month list; `listing/section.html`'s literal `{6, 12, 24, 36}` goes.
- **SOC-1:** validation stays in `FindPropertyRules` / `OfferPropertyRules` / `MandateEditRules` / `ListingRules`, which call `RentalTerms`. The controllers bind, save and render.
- **KISS-1 / YAGNI-1:** a native select of 1–12, never a number input. No *Indifférent*, no default value and no server-side validation. There is no re-sync between a listing and its mandate after the listing is created, and no matcher change.
- **Copy (verbatim):** the renter's label is *Durée du bail souhaitée*; the landlord's and the agent's is *Durée du bail*. The empty first option is *Choisissez une durée*, the options are *1 mois* … *12 mois*, and the error is *Indiquez la durée du bail.* The wizards' reviews read *Bail de N mois*, the edit summary appends *N mois*, and the mandate page reads *Durée du bail* / *N mois*. The listing keeps *Non précisée* as its empty option.
- **Sale:** a sale never shows the field. The wizards send `leaseTerm = null`. The edit page sends the mandate's stored value.
- **WEB-1:** every page posts and validates without JavaScript. Scripts only mirror the summary.
- **A11Y-4 / DS-1:** the select reuses the deposit select's markup: `field`, `input select`, `aria-describedby="leaseTerm-error"`, `aria-invalid` on error and the shared error fragment. No new CSS.
- **TDD-2:** each behaviour is proved through the rules, the controller (what is sent to `NdMandateClient`) or the rendered template, using `kotlin.test` assertions.
- **DOC-3:** `modules/ndopify-partner-central/CLAUDE.md` (the *Trouver un bien*, *Proposer un bien* and mandate edit bullets) changes in the same PR.

## Review Focus

- **A wizard session started before the deploy:** a rental `PendingMandate` / `PendingListing` with no `leaseTerm` must send the visitor back to the budget / terms step from the review. It must never submit a rental with `null`. This is pinned in Tasks 2 and 3: `firstIncompleteStep()` returns the step.
- **A hand-edited value** (`0`, `13`, `abc`, `24`) on the wizards and the edit page gets the error, keeps every other answer, and is never sent. This is pinned in Tasks 2–4.
- **Switching the project on step 1 from rental to sale** after the lease term was answered: the stale `leaseTerm` must not reach the SALE request. Pinned in Tasks 2 and 3: the request sends `null` for a sale whatever the session holds.
- **The listing's Conditions save** of a 2-month listing whose agent touches nothing must keep 2. A 24- or 36-month listing stays valid. Pinned in Task 5.
- **The edit page of a SEARCH and of a LISTING rental** both show the field. The saved `version` and the other answers are unchanged on a refused save. Pinned in Task 4.

---

### Task 1: `RentalTerms` — the lease months, the listing's choices, the error and the review line

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/RentalTerms.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/RentalTermsTest.kt`

**Interfaces:**
- Produces (in `object RentalTerms`, next to the existing `MIN_MONTHS`, `MAX_MONTHS` and `MONTHS`, which stay for the advance and the deposit):
  - `const val MAX_LEASE_MONTHS = 12`
  - `val LEASE_MONTHS: IntRange = MIN_MONTHS..MAX_LEASE_MONTHS` — a mandate's choices
  - `val LISTING_LEASE_TERMS: List<Int> = LEASE_MONTHS.toList() + listOf(24, 36)` — a listing's choices
  - `fun leaseTerm(value: Int?): String?` — `null` when `value in LEASE_MONTHS`, else `"Indiquez la durée du bail."` (so a null value fails too: the term is required)
  - `fun parseMonths(value: String?): Int?` — trimmed `toIntOrNull()`. Blank and non-numeric both give `null`, and `leaseTerm(null)` rejects them.
  - `fun leaseTermLabel(months: Int): String` — `"Bail de $months mois"`

- [ ] **Step 1: Write the failing tests** — `RentalTermsTest`:
  - `leaseTerm accepts 1 to 12`: `assertNull(RentalTerms.leaseTerm(1))` and `assertNull(RentalTerms.leaseTerm(12))`.
  - `leaseTerm requires a value within 1 to 12`: for each of `null, 0, 13, 24`, `assertEquals("Indiquez la durée du bail.", RentalTerms.leaseTerm(it))`.
  - `parseMonths`: `" 2 "` gives `2`; `""`, `null` and `"abc"` give `null`.
  - `LISTING_LEASE_TERMS`: `assertEquals((1..12).toList() + listOf(24, 36), RentalTerms.LISTING_LEASE_TERMS)`.
  - `leaseTermLabel`: `assertEquals("Bail de 2 mois", RentalTerms.leaseTermLabel(2))`.
- [ ] **Step 2: Run** `cd modules/ndopify-partner-central && mvn test -Dtest=RentalTermsTest`. Expected: compilation FAIL.
- [ ] **Step 3: Implement** the members above, with KDoc that says the mandate's term is required and capped at 12 months (#445), while the listing's stays optional and also offers 24 and 36.
- [ ] **Step 4: Run** the test again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(npc): add the rental lease-term months and rule`.

### Task 2: *Trouver un bien* asks for the lease term of a rental

**Files:**
- Modify: `.../ui/findproperty/BudgetForm.kt`, `PendingMandate.kt`, `FindPropertyController.kt` (the `budget` handler, the `render` model of the budget and review steps, and `priceLabel`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/find-property.html` (the budget step, after the `movingPeriod` fieldset and before `financingType`)
- Test: `.../ui/findproperty/PendingMandateTest.kt`, `FindPropertyControllerTest.kt`, `FindPropertyTemplateTest.kt`

**Interfaces:**
- Consumes: `RentalTerms.LEASE_MONTHS`, `leaseTerm`, `parseMonths` and `leaseTermLabel` (Task 1).
- Produces: `BudgetForm.leaseTerm: String? = null`; `PendingMandate.leaseTerm: Int? = null`; the model attribute `leaseMonths` (`RentalTerms.LEASE_MONTHS`) on the budget step.

- [ ] **Step 1: Write the failing tests**
  - `PendingMandateTest`:
    - `a rental budget without a lease term is incomplete`: a rental pending with a valid price and moving period but `leaseTerm = null` gives `assertFalse(isComplete("budget"))`, and `firstIncompleteStep()` is `"budget"`.
    - The same with `leaseTerm = 13` is incomplete. With `2` it is complete.
    - `a sale budget needs no lease term`: a SALE pending with `leaseTerm = null` and its financing completes the budget step.
    - `toCreateMandateRequest sends the rental's lease term`: rental with `2` gives `leaseTerm == 2`. SALE with a stale `leaseTerm = 6` gives `assertNull(request.leaseTerm)`.
  - `FindPropertyControllerTest`:
    - Posting `/find-property/budget` for a rental with `priceAmount`, `movingPeriod` and no `leaseTerm` re-renders the step. The model's `errors["leaseTerm"]` is `"Indiquez la durée du bail."` and the `answers` keep the price and the moving period.
    - The same with `leaseTerm=abc` and with `leaseTerm=13` gives the same error.
    - With `leaseTerm=2`, the session's pending holds `2`.
    - The review submit's `argumentCaptor<CreateMandateRequest>` carries `leaseTerm == 2` for a rental and `null` for a purchase.
  - `FindPropertyTemplateTest`:
    - The rental budget step renders `select#leaseTerm[name=leaseTerm][required]` labelled *Durée du bail souhaitée*. It has 13 options: the first is `value=""` *Choisissez une durée* and selected, then *1 mois* … *12 mois*.
    - A purchase's budget step has no `#leaseTerm`.
    - With the error, the select has `aria-invalid="true"` and `#leaseTerm-error` shows the sentence.
    - The rental review's `[data-review-value=price]` text contains *Bail de 2 mois* on its own line after *… par mois*.
- [ ] **Step 2: Run** `mvn test -Dtest='PendingMandateTest,FindPropertyControllerTest,FindPropertyTemplateTest'`. Expected: the new tests FAIL.
- [ ] **Step 3: Implement**
  - `budget()` sets `leaseTerm = RentalTerms.parseMonths(form.leaseTerm).takeIf { !pending.isSale() }` and adds `"leaseTerm" to RentalTerms.leaseTerm(answers.leaseTerm).takeIf { !pending.isSale() }`.
  - `isComplete(STEP_BUDGET)` adds `(isSale() || RentalTerms.leaseTerm(leaseTerm) == null)`.
  - `toCreateMandateRequest` sets `leaseTerm = leaseTerm.takeIf { !sale }`.
  - `priceLabel` inserts `answers.leaseTerm?.takeIf { !answers.isSale() }?.let(RentalTerms::leaseTermLabel)` right after the amount.
  - The template ports the prototype's `div.field[data-group=leaseTerm]` under `th:if="${!sale}"` (the condition the step already uses for its rental-only parts), with `th:each="n : ${leaseMonths}"`, `th:selected` against `answers.leaseTerm` and the shared `error('leaseTerm')` fragment.
  - Update the KDoc of `PendingMandate`, and of `FindPropertyRules` if it lists the budget's questions.
- [ ] **Step 4: Run** the three test classes and then `mvn verify` in the module (this includes `page-scripts.test.mjs`). Expected: PASS.
- [ ] **Step 5: Commit** `feat(npc): ask a renter's lease term on Trouver un bien`.

### Task 3: *Proposer un bien* asks for the lease term of a rental

**Files:**
- Modify: `.../ui/offerproperty/OfferPropertyForms.kt` (`TermsForm`), `PendingListing.kt`, `OfferPropertyController.kt` (the `terms` handler, the terms-step model next to `rentalMonths`, and the rental review's *Conditions* list)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer-property.html` (the terms step, right after the `securityDeposit` field)
- Test: `.../ui/offerproperty/PendingListingTest.kt`, `OfferPropertyControllerTest.kt`, `OfferPropertyTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces: `TermsForm.leaseTerm: String? = null`; `PendingListing.leaseTerm: Int? = null`; the model attribute `leaseMonths` on the terms step.

- [ ] **Step 1: Write the failing tests** — these mirror Task 2:
  - `PendingListingTest`: a rental terms step without a lease term, or with 13, is incomplete and `firstIncompleteStep()` is `"terms"`. A sale needs none. `toCreateMandateRequest` sends `2` for a rental and `null` for a sale holding a stale value.
  - `OfferPropertyControllerTest`: `POST /offer-property/terms` for a rental without, or with `0` / `abc`, a lease term re-renders with `errors["leaseTerm"] == "Indiquez la durée du bail."` and keeps the price, the deposit and the date. The review submit sends `leaseTerm == 12` for a rental and `null` for a sale.
  - `OfferPropertyTemplateTest`: the rental terms step renders `select#leaseTerm[required]` labelled *Durée du bail*, after `#securityDeposit` in DOM order, with *Choisissez une durée* and 1–12. A sale's terms step has none. The rental review's *Conditions* reads *Caution de 2 mois*, then *Bail de 12 mois*, then the availability, in that order.
- [ ] **Step 2: Run** `mvn test -Dtest='PendingListingTest,OfferPropertyControllerTest,OfferPropertyTemplateTest'`. Expected: FAIL.
- [ ] **Step 3: Implement**
  - `terms()` sets `leaseTerm = months(form.leaseTerm, blank = null).takeIf { !pending.isSale() }` (the controller's existing helper, which turns garbage into `0`) and adds `"leaseTerm" to RentalTerms.leaseTerm(answers.leaseTerm).takeIf { !answers.isSale() }`.
  - `isComplete(STEP_TERMS)` adds `(isSale() || RentalTerms.leaseTerm(leaseTerm) == null)`.
  - The request sets `leaseTerm = leaseTerm.takeIf { !isSale() }`.
  - The review list inserts `answers.leaseTerm?.let(RentalTerms::leaseTermLabel)` after the deposit line.
  - The template ports the prototype's field. Use the step's existing rental-only condition, not the prototype's `data-for`.
- [ ] **Step 4: Run** the tests, then `mvn verify`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(npc): ask a landlord's lease term on Proposer un bien`.

### Task 4: The mandate edit page edits a rental's lease term, and the mandate page lists it

**Files:**
- Modify: `.../ui/mandate/MandateEditForm.kt`, `MandateEditRules.kt`, `MandateController.kt` (the edit model, next to `movingLegend`), `MandateLabels.kt` (`criteria`) and `MandateViews.kt` (`criteria`'s key facts)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/edit.html` (the budget group, after the `movingPeriod` fieldset)
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js` (the `budget` summary)
- Test: `.../ui/mandate/MandateEditRulesTest.kt`, `MandateEditTemplateTest.kt`, `MandateLabelsTest.kt`, `MandateViewsTest.kt`, `src/test/js/page-scripts.test.mjs`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `MandateEditForm.leaseTerm: String? = null`, filled by `of(mandate)` with `mandate.leaseTerm?.toString()`.
  - `MandateEditRules.showsLeaseTerm(mandate: Mandate): Boolean`, true for a non-sale.
  - `GROUPS["budget"] == listOf("priceAmount", "movingPeriod", "leaseTerm")`.
  - The model attributes `leaseTermShown` and `leaseMonths`.

- [ ] **Step 1: Write the failing tests**
  - `MandateEditRulesTest`:
    - A rental (SEARCH and LISTING) with `leaseTerm = null`, `"0"`, `"13"` or `"abc"` gives `errors(...)["leaseTerm"] == "Indiquez la durée du bail."`. A sale with `null` gives no `leaseTerm` error.
    - `request` for a rental with `"6"` sends `leaseTerm == 6`. A sale whose mandate stores `null` sends `null`, whatever is posted.
    - `summaries(...)["budget"]` for a rental with `"12"` ends with `" · 12 mois"`, and without a term has no months part. A sale has none.
    - `GROUPS["budget"]` contains `"leaseTerm"`, so a lease-term error opens the budget group.
  - `MandateEditTemplateTest`:
    - A rental mandate with `leaseTerm = 12` renders `select#leaseTerm[required]` labelled *Durée du bail*, *12 mois* selected, after the moving-period fieldset and inside the budget `details`.
    - A rental with none has *Choisissez une durée* selected.
    - A refused save (`leaseTerm` error) renders the budget `details[open]`, `aria-invalid="true"` and the sentence.
    - A sale renders no `#leaseTerm`.
  - `MandateLabelsTest`: a rental with `leaseTerm = 2` has `"Durée du bail" to "2 mois"` right after the date term. A rental without a term and a sale have no such row.
  - `MandateViewsTest`: that row is in `keyCriteria`, not in the folded rest. The card facts (`MandateCards`, the first 3 rows) are unchanged.
  - `page-scripts.test.mjs`: on the `mandate-edit` fixture of a rental, choosing *6 mois* makes the budget summary end with `· 6 mois`. Add the fixture to the template test's `ScriptFixtures.write` if the rental edit page has none.
- [ ] **Step 2: Run** `mvn test -Dtest='MandateEditRulesTest,MandateEditTemplateTest,MandateLabelsTest,MandateViewsTest'`. Expected: FAIL.
- [ ] **Step 3: Implement**
  - `errors` adds `("leaseTerm" to it)` from `RentalTerms.leaseTerm(RentalTerms.parseMonths(form.leaseTerm))`, taken only when `showsLeaseTerm(mandate)`.
  - `request` sets `leaseTerm = if (showsLeaseTerm(mandate)) RentalTerms.parseMonths(form.leaseTerm) else mandate.leaseTerm`. Edit the KDoc: lease terms other than the lease term still travel unchanged.
  - The summary appends `"$n mois"` for a shown, valid term.
  - In `MandateLabels.criteria`, insert `mandate.leaseTerm?.takeIf { !sale }?.let { "Durée du bail" to "$it mois" }` right after the date row.
  - `MandateViews.criteria` keeps that row among the visible facts (as the prototype does), after the type line.
  - `mandate.js`'s `budget` summary appends the selected `leaseTerm` option's text when the field is present and has a value.
  - The template ports the prototype's field under `th:if="${leaseTermShown}"`.
- [ ] **Step 4: Run** the tests, then `mvn verify`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(npc): edit and show a rental mandate's lease term`.

### Task 5: The listing's *Conditions* accepts the short lease terms

**Files:**
- Modify: `.../ui/listing/ListingRules.kt` (`LEASE_TERMS`), `ListingSectionController.kt` (the conditions model, next to `rentalMonths`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing/section.html` (the `leaseTerm` select)
- Test: `.../ui/listing/ListingRulesTest.kt`, `ListingSectionTemplateTest.kt`

**Interfaces:**
- Consumes: `RentalTerms.LISTING_LEASE_TERMS` (Task 1).
- Produces: `ListingRules.LEASE_TERMS = RentalTerms.LISTING_LEASE_TERMS`; the model attribute `leaseTerms`.

- [ ] **Step 1: Write the failing tests**
  - `ListingRulesTest`: a conditions form with `leaseTerm = "2"` has no `leaseTerm` error and its update request carries `2`. `"24"` and `"36"` still pass. `"13"` and `"48"` keep the existing choice error. Blank stays valid and gives `null`.
  - `ListingSectionTemplateTest`: a listing with `leaseTerm = 2` renders the conditions select with *2 mois* selected, and the options are *Non précisée*, 1–12, 24 and 36 mois, in that order.
- [ ] **Step 2: Run** `mvn test -Dtest='ListingRulesTest,ListingSectionTemplateTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** the constant and the model attribute. Replace the template's literal `${ {6, 12, 24, 36} }` with `${leaseTerms}`.
- [ ] **Step 4: Run** the tests, then `mvn verify`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(npc): accept a listing's short lease terms`.

### Task 6: Documentation

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md` — the *Trouver un bien* bullet (a rental's budget step asks the required lease term, 1–12, sent as `leaseTerm`; a purchase sends `null`), the *Proposer un bien* bullet (the same on the terms step), and the mandate edit page's paragraph (a rental's budget group carries the required lease term; the rest of the rental terms still travel unchanged). Make a targeted edit only.

- [ ] **Step 1:** Edit the three passages so they state the behaviour of Tasks 2–5, and name `RentalTerms` as the home of the month lists.
- [ ] **Step 2: Run** `mvn verify` in the module. Expected: PASS.
- [ ] **Step 3: Commit** `docs(npc): document the rental lease term`.
