# Review / info list Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One `.review` info-list component — anatomy, four variants, a row view and a Thymeleaf item fragment — replacing the five per-page layouts and the e-signature copy.

**Architecture:** The anatomy and every variant live in `partner-central.css` (first in the concatenated bundle); the page sheets lose all `.review` layout rules. `ReviewRowView` + `fragments/review.html :: items(rows)` renders the plain rows of the lists the view builds; rich rows (hint, photo, badge, share, edit link) stay inline with the same classes, so a page keeps its `<dl>`, its variant class and its `data-*` hooks.

**Tech Stack:** Kotlin, Spring Boot + Thymeleaf, plain CSS built by esbuild (`build-assets.mjs`), `kotlin.test` + MockMvc + jsoup template tests, `mockito-kotlin`.

**Spec:** `docs/superpowers/specs/2026-12-04-review-info-list-design.md`

## Global Constraints

- Keep the class names `.review`, `.review__item`, `.review__term`, `.review__value`, `.review__edit`,
  `.review__multiline`; add modifiers only (`--edit`, `--reference`, `--specs`, `--media`).
- Every list carries exactly one variant. The bare `.review` is the anatomy, not a look.
- The hairline is a `border-top` on `.review__item + .review__item` — never after the last row.
- Variants live in `src/main/assets/css/partner-central.css`, first in `build-assets.mjs`'s `CSS` list. No page sheet
  may keep a `.review` layout rule.
- No JavaScript, server or DTO change. Every page still works without JavaScript.
- Values shown to users go through `TenantFormatter` (they already do — don't reformat while moving).
- UI text French; code, comments and docs English.
- Tests use `kotlin.test` assertions (`assertEquals`, `assertNull`, …), never `org.junit.jupiter.api.Assertions.*`.
- `DESIGN.md` is the shared UI rule set; the component is documented there, not in a module file.
- The v1 prototype (`src/main/html/*.html`, `src/main/html/assets/`) is left untouched; only the active v2 prototype
  (`src/main/html/v2/`) is updated.

## Review Focus

- **A rich row losing its markup when its list moves to the fragment** — a hint block, a co-brokerage share + amount +
  base, a KYC photo, an edit link. Expected: unchanged. Only plain-text lists move to the fragment; the existing rich
  rows stay inline, pinned by `MandateTemplateTest` (hint inside `.review__item`, co-brokerage value) and the KYC and
  contract template tests.
- **A page hook dropped from the `<dl>`** — `data-reading-fields`, `data-mandate-key-criteria`,
  `data-mandate-criteria`, `data-recap-*`, `.doc-data`, `.close-recap`, `.visit-summary`. Expected: still present. The
  fragment renders only the items, so the page keeps its `<dl>` and attributes; existing template tests query exactly
  these hooks.
- **A long value overflowing its `--reference` column at 390px** — expected: wraps inside the value column. Pinned by
  `overflow-wrap: anywhere` and a visual check (no CSS test harness).
- **A one-row list showing a trailing hairline** — expected: none (the co-brokerage and `.signature` hacks exist
  because the border used to be on every item). Pinned by the `+ .review__item` structure and a visual check.
- **The wizard edit link's accessible name** — expected: "Modifier" + the visually hidden context ("votre nom").
  Pinned by an added assertion in `JoinTemplateTest.review`.

---

### Task 1: The component — `ReviewRowView`, `items(rows)`, anatomy and `--reference`, document fields

**Files:**
- Create: `src/main/kotlin/com/wutsi/ndopify/npc/ui/common/ReviewRowView.kt`
- Create: `src/main/resources/templates/fragments/review.html`
- Modify: `src/main/assets/css/partner-central.css:864-935` (the `/* Review list */` block and the `--media` query)
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/document/DocumentReadingView.kt`
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentReadingViews.kt:35-50`
- Modify: `src/main/resources/templates/mandate/document.html:116-121`
- Modify: `src/main/assets/css/document.css:372-410`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentReadingViewsTest.kt:113,127`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt:580-584,609-612,763`

**Interfaces:**
- Produces: `data class ReviewRowView(val label: String, val value: String, val multiline: Boolean = false)` in
  package `com.wutsi.ndopify.npc.ui.common`.
- Produces: `fragments/review.html :: items(rows)` — renders one `<div class="review__item">` per row, nothing else.
  Used as `<th:block th:replace="~{fragments/review :: items(${rows})}"></th:block>` inside a `<dl class="review
  review--{variant}">` the page owns.
- Consumes: nothing.

- [ ] **Step 1: Write the failing view test**

In `MandateDocumentReadingViewsTest`, replace the `DocumentFieldRowView` expectations (lines 113 and 127) with
`ReviewRowView`:

```kotlin
assertEquals(ReviewRowView("Autre donnée", "Chargée de clientèle"), view.rows.last())
assertEquals(listOf(ReviewRowView("Montant", "12,5M\u00A0FCFA")), view.rows)
```

- [ ] **Step 2: Run it to see it fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateDocumentReadingViewsTest`
Expected: compilation error, `Unresolved reference: ReviewRowView`.

- [ ] **Step 3: Create `ReviewRowView`**

```kotlin
package com.wutsi.ndopify.npc.ui.common

/** One row of the info list (`DESIGN.md`, *Info lists*): a French label and its value, already formatted. */
data class ReviewRowView(val label: String, val value: String, val multiline: Boolean = false)
```

- [ ] **Step 4: Switch the reading view to the shared row**

In `DocumentReadingView.kt`: `val rows: List<ReviewRowView> = emptyList()` and delete `DocumentFieldRowView`.
In `MandateDocumentReadingViews.kt`, map to `ReviewRowView(label, value)` where it builds the rows.

- [ ] **Step 5: Run the view test to verify it passes**

Run: `mvn test -Dtest=MandateDocumentReadingViewsTest`
Expected: PASS.

- [ ] **Step 6: Create the item fragment**

`src/main/resources/templates/fragments/review.html` (same document shape as `fragments/agent-card.html`):

```html
<!doctype html>
<html lang="fr" xmlns:th="http://www.thymeleaf.org">
<body>
<!--/* The plain rows of an info list (`DESIGN.md`, *Info lists*). The page keeps the <dl> and its variant class, so
  its data-* hooks and any rich row (hint, photo, badge, link) stay in the page. */-->
<th:block th:fragment="items(rows)">
    <div class="review__item" th:each="row : ${rows}">
        <dt class="review__term" th:text="${row.label}">Label</dt>
        <dd class="review__value" th:classappend="${row.multiline} ? 'review__multiline'"
            th:text="${row.value}">Valeur</dd>
    </div>
</th:block>
</body>
</html>
```

- [ ] **Step 7: Rewrite the review block in `partner-central.css`**

Replace the block from `/* Review list */` (line 864) through the `--media` media query with:

```css
/* Review list */
.review {
    margin-inline: 0;
    margin-bottom: 0;
}

.review__item {
    display: grid;
    gap: var(--space-2);
    padding-block: var(--space-4);
}

/* The hairline sits between the rows, never after the last. */
.review__item + .review__item {
    border-top: 1px solid var(--color-border);
}

.review__item:first-child {
    padding-top: 0;
}

.review__term {
    font-weight: 600;
}

.review__value {
    margin: 0;
}

/* Comments keep the line breaks the user typed. */
.review__multiline {
    white-space: pre-line;
}

/* A reference sheet: label and value on one line, dense, at every width. */
.review--reference .review__item {
    grid-template-columns: minmax(6.5rem, 12rem) minmax(0, 1fr);
    column-gap: var(--space-3);
    align-items: baseline;
    padding-block: var(--space-2);
}

.review--reference .review__term {
    font-size: var(--step-hint);
}

.review--reference .review__value {
    overflow-wrap: anywhere;
}

/* Media rows (KYC photos): unchanged. */
```

Keep `.review__thumb`, `.review__missing` and the whole `.review--media` media query after it.

- [ ] **Step 8: Use the fragment for the document's reading fields**

`mandate/document.html`:

```html
<dl class="review review--reference doc-data" data-reading-fields>
    <th:block th:replace="~{fragments/review :: items(${reading.rows})}"></th:block>
</dl>
```

- [ ] **Step 9: Delete the `.doc-data` layout rules**

Remove the `.doc-data .review__item`, `:first-child`, `.review__term`, `.review__value` and the `max-width: 359px`
blocks from `document.css` (keep `.doc-data` in the template; it is now only a test/JS hook).

- [ ] **Step 10: Run the document template tests**

Run: `mvn test -Dtest=MandateDocumentTemplateTest`
Expected: PASS — the labels, values, `.doc-data` and `[data-reading-fields]` selectors are unchanged.

- [ ] **Step 11: Commit**

```bash
git add src/main/kotlin/com/wutsi/ndopify/npc/ui/common/ReviewRowView.kt \
        src/main/kotlin/com/wutsi/ndopify/npc/ui/document/ \
        src/main/resources/templates/fragments/review.html \
        src/main/resources/templates/mandate/document.html \
        src/main/assets/css/partner-central.css src/main/assets/css/document.css \
        src/test/kotlin/com/wutsi/ndopify/npc/ui/document/
git commit -m "refactor(npc): add the review info-list component"
```

---

### Task 2: The lists the view builds — mandate criteria and assignment details

**Files:**
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt:52-54`
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt:275-281` (inside `criteria`)
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt:27`
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt:62-77`
- Modify: `src/main/resources/templates/mandate.html:637-641, 658-662`
- Modify: `src/main/resources/templates/index.html:166-170`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt:496-606`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt:136-216`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:1051-1102, 1350-1351`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: `ReviewRowView` and `fragments/review :: items(rows)` from Task 1.
- Produces: `MandateView.keyCriteria: List<ReviewRowView>`, `MandateView.moreCriteria: List<ReviewRowView>`,
  `AssignmentView.details: List<ReviewRowView>` — every criteria row `multiline = true`.

- [ ] **Step 1: Update the view tests first**

In `MandateViewsTest`, replace `"Terme" to "Valeur"` by `ReviewRowView("Terme", "Valeur", multiline = true)` (the
criteria rows keep the multiline flag the template used to set). In `AssignmentViewsTest`, replace
`view.details.toMap()` by `view.details.associate { it.label to it.value }` and `it.first` by `it.label`.

- [ ] **Step 2: Run them to see them fail**

Run: `mvn test -Dtest='MandateViewsTest,AssignmentViewsTest'`
Expected: compilation error, `type mismatch: inferred type is List<Pair<String, String>> but List<ReviewRowView> was
expected`.

- [ ] **Step 3: Change the view types**

`MandateView` / `AssignmentView`: `List<ReviewRowView>`. In `MandateViews.criteria`, map the final `key` and `more` to
`ReviewRowView(term, value, multiline = true)`; in `AssignmentViews.details`, map the built pairs to
`ReviewRowView(it.first, it.second)`.

- [ ] **Step 4: Run the view tests to verify they pass**

Run: `mvn test -Dtest='MandateViewsTest,AssignmentViewsTest'`
Expected: PASS.

- [ ] **Step 5: Render the two lists through the fragment**

`mandate.html`:

```html
<dl class="review review--reference" data-mandate-key-criteria>
    <th:block th:replace="~{fragments/review :: items(${m.keyCriteria})}"></th:block>
</dl>
```

and the same for `m.moreCriteria` inside the `<details>`. `index.html`:

```html
<dl class="review review--reference">
    <th:block th:replace="~{fragments/review :: items(${a.details})}"></th:block>
</dl>
```

- [ ] **Step 6: Run the template tests**

Run: `mvn test -Dtest='MandateTemplateTest,HomeTemplateTest'`
Expected: PASS — `[data-mandate-key-criteria] .review__item`, `[data-mandate-criteria] .review__item` and the row
texts are unchanged.

- [ ] **Step 7: Commit**

```bash
git add src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/ \
        src/main/kotlin/com/wutsi/ndopify/npc/ui/home/ \
        src/main/resources/templates/mandate.html src/main/resources/templates/index.html \
        src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/ \
        src/test/kotlin/com/wutsi/ndopify/npc/ui/home/
git commit -m "refactor(npc): render the built info lists through the review fragment"
```

---

### Task 3: The remaining reference sheets — classes, CSS deletions, tests

**Files:**
- Modify: `src/main/resources/templates/mandate.html:550, 579` (co-brokerage, contract terms)
- Modify: `src/main/resources/templates/mandate/contract.html:44`
- Modify: `src/main/resources/templates/visit.html:469`
- Modify: `src/main/resources/templates/mandate/close.html:164`
- Modify: `src/main/assets/css/home.css` (delete the overrides, list below)
- Modify: `src/main/assets/css/visit.css:483-490`
- Test: `MandateTemplateTest`, `MandateContractTemplateTest`, `MandateCoBrokerageTemplateTest`,
  `VisitTemplateTest`, `MandateCloseTemplateTest`

**Interfaces:**
- Consumes: the `--reference` variant from Task 1.
- Produces: nothing new.

- [ ] **Step 1: Add the variant to the five lists**

`<dl class="review">` → `<dl class="review review--reference">` at each file/line above (keep every existing extra
class and `data-*` attribute: `close-recap`, `visit-summary`, `data-preview-terms`, …). The rows stay inline: the
co-brokerage value (share + amount + base), the contract term (value + hint), the recap's `data-recap-*` values, the
visit summary.

- [ ] **Step 2: Delete the page layouts from `home.css`**

Remove, keeping the spacing rules that are not layout:

- the `[data-mandate] .review__item` / `.review__term` block and its `@media`, with its comment
- `.review__multiline` (now in `partner-central.css`)
- `.contract-preview .review__item`, `.contract-preview .review__item:first-child`,
  `.contract-preview .review__value` (keep `.contract-preview > .review { margin-top }` and
  `.contract-preview__hint`)
- `.close-recap .review__value` (keep `.close-recap { margin-bottom }`)
- `.co-brokerage .review__item`

- [ ] **Step 3: Delete the visit override**

In `visit.css`, remove `.visit-summary .review__value` and `.visit-summary .review__multiline`.

- [ ] **Step 4: Run the five template tests**

Run: `mvn test -Dtest='MandateTemplateTest,MandateContractTemplateTest,MandateCoBrokerageTemplateTest,VisitTemplateTest,MandateCloseTemplateTest'`
Expected: PASS — the terms, hint-inside-item, co-brokerage value and recap text are unchanged.

- [ ] **Step 5: Check the CSS still builds**

Run: `cd modules/ndopify-partner-central && node build-assets.mjs target/classes`
Expected: exit 0, no esbuild warning.

- [ ] **Step 6: Commit**

```bash
git add src/main/resources/templates/ src/main/assets/css/home.css src/main/assets/css/visit.css
git commit -m "refactor(npc): move the reference sheets to the review variant"
```

---

### Task 4: The wizard recaps — `--edit`, and the `join.css` reshape removed

**Files:**
- Modify: `src/main/assets/css/partner-central.css` (add `--edit` after `--reference`)
- Modify: `src/main/resources/templates/join.html:337`
- Modify: `src/main/resources/templates/offer-property.html:667`
- Modify: `src/main/resources/templates/find-property.html:647`
- Modify: `src/main/assets/css/join.css:310-336` (delete the block and its comment)
- Modify: `src/main/assets/css/find-property.css:55-58` (delete `.review__multiline`)
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt:359-381`

**Interfaces:**
- Consumes: the anatomy from Task 1.
- Produces: `.review--edit` — term full width; the value and the edit link share one line (value left, edit right).

- [ ] **Step 1: Pin the edit link's accessible name in the test**

In `JoinTemplateTest.review`, add:

```kotlin
assertEquals(
    listOf("modifier votre nom", "modifier votre adresse email"),
    page.select(".review__edit").take(2).map { it.text().lowercase() },
)
```

Run: `mvn test -Dtest=JoinTemplateTest#review`
Expected: PASS — this is a characterization pin. If it fails, the expectation is off by the visually hidden span's
text; match the rendered text before going on.

- [ ] **Step 2: Add the `--edit` variant**

In `partner-central.css`, after the `--reference` block:

```css
/* A form review: "Modifier" on the value's line, at the right, so the list stays short. */
.review--edit .review__item {
    grid-template-columns: minmax(0, 1fr) auto;
    column-gap: var(--space-3);
    align-items: center;
}

.review--edit .review__term {
    grid-column: 1 / -1;
}

.review--edit .review__value:has(.review__edit) {
    grid-column: 2;
    grid-row: 2;
}

.review--edit .review__value {
    overflow-wrap: anywhere;
}

/* Keeps the 44px tap target without making the row taller. */
.review--edit .review__edit {
    margin-block: calc((1.25em - var(--target)) / 2);
}
```

- [ ] **Step 3: Add the variant to the three recaps**

`<dl class="review">` → `<dl class="review review--edit">` in `join.html`, `offer-property.html`,
`find-property.html`. Nothing else changes: the rows stay static, `data-review-value` and `.review__edit` stay.

- [ ] **Step 4: Delete the unscoped `join.css` rules**

Remove the whole `/* Review: ... */` block in `join.css` (the `.review:not(.review--media)` rules and the comment).
Delete `.review__multiline` from `find-property.css`.

- [ ] **Step 5: Run the three wizard template tests**

Run: `mvn test -Dtest='JoinTemplateTest,OfferPropertyTemplateTest,FindPropertyTemplateTest'`
Expected: PASS — the review values, edit hrefs and their order are unchanged.

- [ ] **Step 6: Commit**

```bash
git add src/main/assets/css/partner-central.css src/main/assets/css/join.css \
        src/main/assets/css/find-property.css \
        src/main/resources/templates/join.html src/main/resources/templates/offer-property.html \
        src/main/resources/templates/find-property.html \
        src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt
git commit -m "refactor(npc): scope the form review to the --edit variant"
```

---

### Task 5: The listing sheet — `--specs`

**Files:**
- Modify: `src/main/assets/css/partner-central.css` (add `--specs`)
- Modify: `src/main/resources/templates/listing.html:195, 248`
- Modify: `src/main/assets/css/listing.css:774-799` (delete `.listing-specs`)
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt`, `ListingSectionTemplateTest.kt`

**Interfaces:**
- Consumes: the anatomy from Task 1.
- Produces: `.review--specs` — label left at hint size, value right, bold.

- [ ] **Step 1: Add the `--specs` variant**

```css
/* A spec sheet: the label left, the value right and bold. */
.review--specs .review__item {
    grid-template-columns: minmax(0, 1fr) auto;
    column-gap: var(--space-3);
    padding-block: var(--space-2);
}

.review--specs .review__term {
    font-size: var(--step-hint);
}

.review--specs .review__value {
    font-weight: 600;
    text-align: end;
}
```

- [ ] **Step 2: Move the two listing lists onto the component**

In `listing.html` (the property and the terms blocks):

```html
<dl class="review review--specs">
    <div class="review__item" th:each="spec : ${l.published.property}">
        <dt class="review__term" th:text="${spec.label}">Type de bien</dt>
        <dd class="review__value" th:text="${spec.value}">Appartement</dd>
    </div>
</dl>
```

and the same for `l.published.terms`.

- [ ] **Step 3: Delete `.listing-specs` from `listing.css`**

- [ ] **Step 4: Run the listing template tests**

Run: `mvn test -Dtest='ListingTemplateTest,ListingSectionTemplateTest,ListingPhotoTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/assets/css/partner-central.css src/main/assets/css/listing.css \
        src/main/resources/templates/listing.html src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/
git commit -m "refactor(npc): fold the listing specs into the review component"
```

---

### Task 6: e-signature — align the copy with the spec

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css:591-610, 750-752, 774-783`
- Modify: `modules/ndopify-esignature/src/main/resources/templates/sign.html:203`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignTemplateTest.kt`

**Interfaces:**
- Consumes: the spec's anatomy and `--reference` layout (same values as Task 1).
- Produces: nothing shared — the module keeps its own stylesheet.

- [ ] **Step 1: Align the base**

`.review__item`: `padding-block: var(--space-4)` (was `padding-top`/`padding-bottom: var(--space-3)`), hairline on
`.review__item + .review__item` instead of `border-bottom`, keep `:first-child { padding-top: 0 }`.

- [ ] **Step 2: Rename the modifier**

`sign.html`: `class="review review--compact"` → `class="review review--reference"`. In the CSS, replace the
`--compact` rule with:

```css
.review--reference .review__item {
    grid-template-columns: minmax(6.5rem, 12rem) minmax(0, 1fr);
    column-gap: var(--space-3);
    align-items: baseline;
    padding-block: var(--space-2);
}

.review--reference .review__term {
    font-size: var(--step-hint);
}

.review--reference .review__value {
    overflow-wrap: anywhere;
}
```

- [ ] **Step 3: Delete the trailing-border hack**

Remove `.signature .review__item:last-child { border-bottom: 0 }` — the anatomy no longer draws a trailing rule.

- [ ] **Step 4: Run the sign template tests**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=SignTemplateTest`
Expected: PASS (`dl.review`, the `aria-label` filter and the summarized text are unchanged).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css \
        modules/ndopify-esignature/src/main/resources/templates/sign.html
git commit -m "refactor(esignature): align the review list with the shared spec"
```

---

### Task 7: The v2 prototype

**Files (CSS):** `src/main/html/v2/assets/css/partner-central.css`, `rejoindre.css`, `home.css`, `visit.css`,
`listing.css`, `documents.css`
**Files (pages):** `src/main/html/v2/index.html`, `mandate.html`, `mandate/close.html`, `mandate/contract.html`,
`mandate/document.html`, `visit.html`, `rejoindre.html`, `offer-property.html`, `find-property.html`, `listing.html`,
`offer/new.html`, `offer/show.html`, `kyc.html`, `kyc/revue.html`
**Files (scripts):** the v2 JS that builds a review list (`rejoindre.js`, `find-property.js`, `offer-property.js`,
`partner-central.js` if present)

**Interfaces:**
- Consumes: the final class contract from Tasks 1–5.
- Produces: the static prototype rendering the same lists with the same classes.

- [ ] **Step 1: Mirror the CSS**

Copy the Task 1/4/5 blocks into `v2/assets/css/partner-central.css` (anatomy, `--reference`, `--edit`, `--specs`,
`.review__multiline`), and delete the same page overrides from `v2/assets/css/{rejoindre,home,visit,listing,documents}.css`
as their served counterparts.

- [ ] **Step 2: Add the variant classes to the static lists**

Mapping — `--edit` on the wizard recaps (`rejoindre.html`, `offer-property.html`, `find-property.html` and the
`offer/new.html` / `offer/show.html` lists if they are recaps); `--reference` on `index.html` details, `mandate.html`
(co-brokerage, terms, criteria), `mandate/close.html`, `mandate/contract.html`, `mandate/document.html`, `visit.html`;
`--specs` on `listing.html` (replace `listing-specs`). `kyc.html` / `kyc/revue.html` keep `review--media`.

- [ ] **Step 3: Add the class where a script builds the list**

Where a script creates the `<dl>` or its items, give the generated list the matching variant class (the generated items
stay `review__item`).

- [ ] **Step 4: Check the prototype renders**

Open the v2 pages that use each variant and confirm the same look as the served page at 390px and 1024px. The
prototype is never served by the app; do not delete anything in it.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): mirror the review component in the v2 prototype"
```

---

### Task 8: Document the component

**Files:**
- Modify: `DESIGN.md` (new `### Info lists (review)` under `## Components`, and two lines in *Do's and Don'ts*)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (one line in the Resources paragraph)
- Modify: `docs/superpowers/specs/2026-12-04-review-info-list-design.md` (fragment signature)

**Interfaces:**
- Consumes: the final CSS and fragment from Tasks 1–6.
- Produces: the written rule the next page follows.

- [ ] **Step 1: Add the component to `DESIGN.md`**

After *Tables* and before *Cards*, add `### Info lists (review)`: the `<dl class="review review--{variant}">` anatomy,
the hairline between rows (not after the last), the variants table (`--edit`, `--reference`, `--specs`, `--media`) with
where each is used, the rule that a row with markup (photo, hint, badge, link, share) stays inline, and that values go
through `TenantFormatter`. Prose only — no new token, like *Navigation*.

- [ ] **Step 2: Add the Do's and Don'ts lines**

- Do give every info list one variant and keep its layout in `partner-central.css`; don't restyle `.review__item` from
  a page stylesheet.
- Do put the hairline between rows; don't draw a rule after the last row.

- [ ] **Step 3: Point the module doc at it**

In `modules/ndopify-partner-central/CLAUDE.md`, in the Resources paragraph that names `fragments/agent-card.html`, add
`fragments/review.html` — the label/value info list (`ui/common/ReviewRowView`), its variants in `DESIGN.md` — and the
rule that the page keeps the `<dl>` and its variant.

- [ ] **Step 4: Correct the spec's fragment signature**

The spec says `fragments/review.html :: review(rows, variant)`; the fragment renders the **items** so the page keeps its
`<dl>` and `data-*` hooks. Update that paragraph to `items(rows)` and say why.

- [ ] **Step 5: Commit**

```bash
git add DESIGN.md modules/ndopify-partner-central/CLAUDE.md \
        docs/superpowers/specs/2026-12-04-review-info-list-design.md
git commit -m "docs(design): document the review info list"
```

---

### Task 9: Verify

- [ ] **Step 1: Grep for leftovers**

Run: `grep -rn "listing-specs\|review--compact\|\[data-mandate\] \.review\|\.doc-data \.review" modules/ndopify-partner-central/src/main modules/ndopify-esignature/src/main`
Expected: no match (the v1 prototype may still match `listing-specs`; it is untouched on purpose).

- [ ] **Step 2: Build the served assets**

Run: `cd modules/ndopify-partner-central && node build-assets.mjs target/classes`
Expected: exit 0.

- [ ] **Step 3: Run both modules' verification**

Run: `cd modules/ndopify-partner-central && mvn verify` and `cd modules/ndopify-esignature && mvn verify`
Expected: BUILD SUCCESS in both (ktlint, tests, JaCoCo).

- [ ] **Step 4: Visual check**

At 390px and 1024px: the join review (edit links), the mandate page (terms, criteria, co-brokerage), a document's
reading fields, a completed visit, the close recap and the listing sheet. Confirm no trailing hairline, no value
overflowing its column, and the same copy as before.

- [ ] **Step 5: Report**

Summarize the commits, the four variants and the fragment, and list any look that changed on purpose (two columns at
every width on the mandate/visit/close/contract sheets; the bold values of the completed visit and close recap dropped;
the e-signature summary adopting `--reference`).
