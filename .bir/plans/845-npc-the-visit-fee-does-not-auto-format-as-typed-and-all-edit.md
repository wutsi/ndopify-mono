# #845 Money fields auto-format as typed: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#845](https://github.com/wutsi/ndopify-mono/issues/845) (`UI: yes`)
**Base:** c8a20ca8f7e07d58317d27b2a80254619d6cc8fc
**Builds on:** none
**Prototype (approved):** [`.bir/stories/845/prototype/index.html`](../stories/845/prototype/index.html)

**Goal:** Every editable money field in Partner Central groups whole amounts by thousands while the agent types,
keeping the caret after the same digit, through one shared formatter bound by the existing `data-kind="amount"`
marker; a template test and the page-scripts fixtures stop a new money field from shipping unformatted.

**Architecture:** `assets/js/util.js` gains the shared whole-number formatter (`window.NdUtil.bindNumber`) and a
`DOMContentLoaded` auto-binder that applies the existing `mandate.js` amount behavior (grouping, caret, 12-digit cap,
invalid server values left as typed) to every editable `[data-kind="amount"]` input. The templates mark the money
inputs (`#visitFee`, `#rent`, `#price`, `#earnestMoney`, `#priceAmount`; `listing/section.html`'s `#price` already has
the marker), and the per-page copies and dead `mandate-close` branch leave `mandate.js`, `find-property.js` and
`offer-property.js`. A Kotlin template test requires the marker on every money `.input-unit` input, and page-scripts
fixtures/tests cover every page carrying a money field.

**Tech Stack:** Vanilla JavaScript (IIFE, concatenated and minified by `build-assets.mjs`), Thymeleaf templates,
Kotlin tests with JUnit 5 + Jsoup, `node:test` + jsdom in `page-scripts.test.mjs`.

**Spec:** the story body of #845 (acceptance criteria AC1–AC3, *Context*, *Expected*, *Assumptions*) and the approved
prototype.

## Global Constraints

- **DRY-1, SOC-1.** One shared holder for grouping whole numbers as typed: `modules/ndopify-partner-central/src/main/assets/js/util.js`
  (`NdUtil.bindNumber` and the `[data-kind="amount"]` auto-binding). No page script keeps its own grouping copy;
  `mandate.js`, `find-property.js` and `offer-property.js` lose theirs. One marker: `data-kind="amount"` (the
  `data-kind="int"` listing counts stay).
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2.** Reuse the existing `bindAmount`/`bindNumber` logic and the existing
  `data-kind="amount"` on `listing/section.html`; add no dependency, option, CSS, endpoint, DTO or new visual
  component. Delete the unreachable `mandate-close` branch left in `mandate.js` by `db0db8233`.
- **TDD-2, TDD-7, TDD-8.** Every criterion has a test named `AC<n> - <intent>`: jsdom page-script tests for AC1 and
  AC2 in `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`, a Kotlin template test for AC3 in
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/MoneyFieldsTest.kt`. Tests assert the value
  and caret behavior, not private internals.
- **WEB-1, WEB-2, WEB-5.** Every page keeps working without JavaScript: the form still posts the shown value and the
  server re-parses it (`MandateVisitFeeRules`, `FindPropertyRules`). No validation, error code or copy change. No
  hard-coded currency: the suffix stays in the template; amounts are edited in full (`DESIGN.md` › Values) with the
  existing space grouping.
- **API-4, YAGNI-1.** No change outside `modules/ndopify-partner-central` (plus the standing prototype delta in
  `docs/prototype/partner-central/`): no endpoint, DTO, migration, error code, `ndopify-server`, `ndopify-dto`,
  `ndopify-web-core`, `ndopify-web`, `ndopify-esignature`, `ndopify-demo` or `ndopify-cli` change.
- **DOC-2, DOC-3.** Update the touched script header comments (`mandate.js`, `find-property.js`, `offer-property.js`,
  `util.js`); no `AGENTS.md`, `GLOSSARY.md`, `DESIGN.md` or `docs/references/design/` edit.
- **DS-5.** The approved prototype is the baseline: no new layout, label, suffix, CSS or token. Only this story's
  delta goes into the standing prototype (the markers and the visit-fee formatting); never copy the review index or
  the `states/` pages into `docs/prototype/partner-central/`, never delete a baseline page, never edit the prototype
  record on the `bir` branch in the story PR.

## Review Focus

- **Listener order for the values the pages read on `input`.** The shared formatter attaches its `input` listener to
  the field before the page scripts register theirs (`util.js`'s `DOMContentLoaded` listener runs first), so the
  offer form's rent/price delta (#591), the mandate edit page's folded summaries and sale rate, and the two wizards'
  rate lines read the grouped value. A page that shows the raw or empty value after typing is the failure; the
  existing #591 delta test plus `AC2 - offer-form #rent ...`, `AC2 - offer-form-sale ...` and
  `AC2 - mandate edit: the budget summary follows the typed amount` pin it.
- **Double binding and non-money fields.** `#priceAmount` in `find-property.js` and `offer-property.js` and
  `#priceAmount` in `mandate.js` lose their own bindings in the same change that marks them; two listeners format
  twice and move the caret. Surfaces (`#area`, `m²`) never get `data-kind="amount"` and keep
  `NdUtil.bindNumber(..., 7)`; percentages, counts, GPS decimals and codes are not touched. The existing
  offer-property surface/rate tests and the AC3 scanner test (spares `m²` and `%`) pin it.
- **Invalid server values stay as typed.** A rendered `-500` or `abc` on the visit-fee page must not be regrouped or
  emptied on load; the auto-binder's initial grouping runs only for a digits/spaces value. The fixtures
  `mandate-visit-fee-error` and `mandate-visit-fee-error-abc` and the `AC1 - an invalid visit fee the server sent back
  stays as typed` test pin it.
- **A disabled money input is left as rendered.** The listing terms price of a sent section is disabled; the
  auto-binder skips disabled and read-only inputs so its value (the server's `150\u00a0000` with a no-break space) is
  untouched and no listener runs on it. The `listing-terms-sent` fixture and the `AC2 - a disabled money field is
  left as rendered` test pin it.
- **A new money input cannot ship unmarked.** A money `.input-unit` input (not `input-unit--percent`, not the `m²`
  surface suffix) without `data-kind="amount"` fails `MoneyFieldsTest` naming the template and the field; the
  scanner test proves an unmarked money field is flagged while a surface and a percentage are spared. Never flag the
  existing counts (`data-kind="int"`), percentages or codes to make the test pass.

---

## File Structure

**Partner Central assets** (`modules/ndopify-partner-central/src/main/assets/js/`)
- `util.js`: add `MAX_AMOUNT_DIGITS = 12`, `digitsOf`, `formatNumber`, `bindNumber`, `bindAmount`,
  `bindMarkedAmounts` and its `DOMContentLoaded` listener; export `bindNumber` on `window.NdUtil`.
- `mandate.js`: remove `MAX_AMOUNT_DIGITS`, `digitsOf`, `formatAmount`, `bindAmount`, the `#priceAmount` input handler,
  `initMandateClose` and the `"mandate-close"` branch; `area` uses `window.NdUtil.bindNumber`
  (`MAX_AREA_DIGITS` stays); update the header comment (closing wizard and edit-page amount copy leave).
- `find-property.js`: remove the local `bindNumber`; `#area` uses `window.NdUtil.bindNumber`; remove the
  `bindNumber($("#priceAmount", form), 12)` call; update the header comment. Local `digitsOf`/`formatNumber` stay
  for the rate lines.
- `offer-property.js`: remove the local `bindNumber`; `#area` uses `window.NdUtil.bindNumber`; remove the
  `bindNumber($("#priceAmount", form), 12)` call; update the header comment. Local `digitsOf`/`formatNumber` stay
  for the rate lines.

**Partner Central templates** (`modules/ndopify-partner-central/src/main/resources/templates/`)
- `mandate/visit-fee.html`: `data-kind="amount"` on `#visitFee`.
- `offer/form.html`: `data-kind="amount"` on `#rent`, `#price`, `#earnestMoney`.
- `mandate/edit.html`: `data-kind="amount"` on `#priceAmount`.
- `find-property.html`: `data-kind="amount"` on `#priceAmount`.
- `offer-property.html`: `data-kind="amount"` on `#priceAmount`.
- `listing/section.html`: unchanged — `#price` already carries `data-kind="amount"`.

**Standing prototype** (`docs/prototype/partner-central/`, repository root)
- Add `data-kind="amount"` to the money inputs that mirror the production templates: `mandate/visit-fee.html`,
  `v2/mandate/visit-fee.html`, `v2/offer/new.html` (`#rent`, `#price`, `#depositAmount`),
  `v2/mandate/edit.html` (`#price`), `mandate/edit.html` (`#price`), `find-property.html`,
  `v2/find-property.html`, `offer-property.html`, `v2/offer-property.html` (`#priceAmount`);
  `listing/conditions.html` and `v2/listing/conditions.html` already carry it on `#price`.
- `v2/assets/js/partner-central.js`: add `initMandateVisitFee()` binding `#visitFee` with the existing `bindAmount`,
  and add `"mandate-visit-fee": initMandateVisitFee` to the `pages` map, so the standing visit-fee page formats as
  typed like the approved prototype. No review index or `states/` page is copied into the standing prototype.

**Tests** (`modules/ndopify-partner-central/src/test/`)
- `kotlin/com/wutsi/ndopify/npc/MoneyFieldsTest.kt` (new): the AC3 template scan and its scanner test.
- `kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeTemplateTest.kt`: write `mandate-visit-fee`,
  `mandate-visit-fee-error`, `mandate-visit-fee-error-abc` fixtures.
- `kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`: write `offer-form-sale`.
- `kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt`: write `listing-terms` and
  `listing-terms-sent`.
- `js/page-scripts.test.mjs`: add the new fixtures to `ALL_FIXTURES`; add the AC1 tests, the AC2 per-fixture map
  and tests, the cap test, the disabled test and the mandate-edit summary test.

---

### Task 1: Shared whole-number formatter and the visit-fee page (AC1)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/js/util.js`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/visit-fee.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`

**Interfaces:**
- Produces on `window.NdUtil`: `bindNumber(input: HTMLInputElement, maxDigits: number): void` — attaches the
  caret-preserving grouping `input` listener (digits grouped by thousands, capped at `maxDigits`, caret after the
  same digit). Also, on `DOMContentLoaded`, `util.js` binds every editable `[data-kind="amount"]` input
  (`!input.disabled && !input.readOnly`): a value matching `/^[\d\s\u00a0\u202f]*$/` is grouped in full (at most 12
  digits); any other value stays as typed; then the typing listener is attached.
- Consumes: the existing server-rendered values (`mandate/visit-fee.html` renders `5 000` or `0`; an error re-render
  renders `-500` or `abc`), `MandateVisitFeeRules` unchanged.

- [ ] **Step 1: Write the failing fixtures and AC1 tests**

  In `MandateVisitFeeTemplateTest.kt`, add the import `com.wutsi.ndopify.npc.ui.ScriptFixtures`; at the end of
  `AC1 - the page shows the approved title, field, unit, hint and actions` add:

  ```kotlin
  ScriptFixtures.write("mandate-visit-fee", page)
  ```

  At the end of `AC5 - the error shows next to the field with aria-invalid` add:

  ```kotlin
  ScriptFixtures.write("mandate-visit-fee-error", page)
  ```

  Add this test to the same class:

  ```kotlin
  @Test
  fun `writes the invalid value fixtures the page-script test runs`() {
      val page = render(post("/mandates/201/visit-fee").param("visitFee", "abc").param("version", "7"))

      assertEquals("abc", page.selectFirst("input[name=visitFee]")?.attr("value"))
      ScriptFixtures.write("mandate-visit-fee-error-abc", page)
  }
  ```

  In `page-scripts.test.mjs`, add `"mandate-visit-fee"`, `"mandate-visit-fee-error"` and
  `"mandate-visit-fee-error-abc"` to `ALL_FIXTURES`. Add these tests near the other mandate tests:

  ```js
  test("AC1 - the visit fee is grouped by thousands as it is typed", async () => {
      const page = await load("mandate-visit-fee");
      assert.deepEqual(page.errors, []);
      const input = page.document.querySelector("#visitFee");
      assert.equal(input.getAttribute("data-kind"), "amount");
      assert.equal(type(page, "#visitFee", "5000"), "5\u202f000");
      assert.equal(type(page, "#visitFee", "50000"), "50\u202f000");
      assert.equal(type(page, "#visitFee", "123456"), "123\u202f456");

      // Inserting a digit after the first one keeps the caret after that digit, not at the end.
      input.value = "52\u202f000";
      input.setSelectionRange(2, 2);
      input.dispatchEvent(new page.window.Event("input", { bubbles: true }));
      assert.equal(input.value, "52\u202f000");
      assert.equal(input.selectionStart, 2);
  });

  test("AC1 - an invalid visit fee the server sent back stays as typed", async () => {
      const minus = await load("mandate-visit-fee-error");
      assert.deepEqual(minus.errors, []);
      assert.equal(minus.document.querySelector("#visitFee").value, "-500");

      const abc = await load("mandate-visit-fee-error-abc");
      assert.deepEqual(abc.errors, []);
      assert.equal(abc.document.querySelector("#visitFee").value, "abc");
  });
  ```

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  Expected: the Kotlin template test passes and writes the three fixtures; the `page-script-tests` execution fails
  on `AC1 - the visit fee is grouped by thousands as it is typed` (`#visitFee` has no `data-kind="amount"`, typing
  stays `5000`).

- [ ] **Step 2: Implement the shared formatter in `util.js`**

  Inside the IIFE in `modules/ndopify-partner-central/src/main/assets/js/util.js`, after the `compactNumber` function
  and before `maskEmail`, add:

  ```js
  /*
   * Whole numbers as typed (#845): "150 000" (DESIGN.md › Values: an edited amount is shown in full). Digits are
   * grouped by thousands, capped at [maxDigits], and the caret stays after the same digit. bindNumber is the shared
   * typing behavior; bindAmount also groups a server-rendered digits/spaces value on load and leaves an invalid one
   * ("-500", "abc") as typed. On DOMContentLoaded every editable input marked data-kind="amount" is bound by
   * bindAmount, so no page script binds a money field itself; surfaces call NdUtil.bindNumber directly.
   */
  var MAX_AMOUNT_DIGITS = 12;

  function digitsOf(value) {
      return String(value || "").replace(/\D/g, "").replace(/^0+(?=\d)/, "");
  }

  function formatNumber(digits) {
      return digits ? Number(digits).toLocaleString("fr-FR") : "";
  }

  function bindNumber(input, maxDigits) {
      if (!input) return;
      input.addEventListener("input", function () {
          var caretDigits = digitsOf(input.value.slice(0, input.selectionStart)).length;
          var formatted = formatNumber(digitsOf(input.value).slice(0, maxDigits));
          var pos = 0;
          for (var seen = 0; pos < formatted.length && seen < caretDigits; pos++) {
              if (/\d/.test(formatted.charAt(pos))) seen++;
          }
          input.value = formatted;
          input.setSelectionRange(pos, pos);
      });
  }

  function bindAmount(input) {
      if (!input) return;
      if (/^[\d\s\u00a0\u202f]*$/.test(input.value)) {
          input.value = formatNumber(digitsOf(input.value).slice(0, MAX_AMOUNT_DIGITS));
      }
      bindNumber(input, MAX_AMOUNT_DIGITS);
  }

  function bindMarkedAmounts() {
      Array.prototype.forEach.call(document.querySelectorAll('[data-kind="amount"]'), function (input) {
          if (input.disabled || input.readOnly) return;
          bindAmount(input);
      });
  }

  document.addEventListener("DOMContentLoaded", bindMarkedAmounts);
  ```

  In `window.NdUtil = { ... }`, add `bindNumber: bindNumber,` beside `compactNumber: compactNumber,`.

- [ ] **Step 3: Mark the visit-fee input**

  In `modules/ndopify-partner-central/src/main/resources/templates/mandate/visit-fee.html`, add the marker to the
  input:

  ```html
  <input class="input" id="visitFee" name="visitFee" type="text" inputmode="numeric"
         autocomplete="off" required data-kind="amount" th:value="${form.visitFee}"
         th:attr="aria-describedby=${errors['visitFee'] != null ? 'visitFee-hint visitFee-error' : 'visitFee-hint'},aria-invalid=${errors['visitFee'] != null ? 'true' : null}">
  ```

- [ ] **Step 4: Run the tests to see them pass**

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  Expected: PASS, including the two new AC1 page-script tests.

- [ ] **Step 5: Commit**

  ```bash
  git add modules/ndopify-partner-central/src/main/assets/js/util.js \
    modules/ndopify-partner-central/src/main/resources/templates/mandate/visit-fee.html \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeTemplateTest.kt \
    modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
  git commit -m "feat(npc): format the visit fee as typed"
  ```

### Task 2: Every editable money field and the shared marker (AC2)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`,
  `mandate/edit.html`, `find-property.html`, `offer-property.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js`, `find-property.js`, `offer-property.js`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`,
  `src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`
- Modify: `docs/prototype/partner-central/` (standing prototype delta listed in *File Structure*)

**Interfaces:**
- Consumes `window.NdUtil.bindNumber(input, maxDigits)` and the `[data-kind="amount"]` auto-binder from Task 1.
- Produces: `data-kind="amount"` on every editable money input listed in *File Structure*; page scripts no longer
  bind money inputs themselves.

- [ ] **Step 1: Write the failing fixtures and AC2 tests**

  In `OfferFormTemplateTest.kt`, at the end of `the sale form asks the price and the arrhes` add:

  ```kotlin
  ScriptFixtures.write("offer-form-sale", page)
  ```

  In `ListingSectionTemplateTest.kt`, add `import com.wutsi.ndopify.npc.ui.ScriptFixtures` and add this test:

  ```kotlin
  @Test
  fun `renders the terms sections the page-script test runs listing js on`() {
      ScriptFixtures.write("listing-terms", render("terms"))
      ScriptFixtures.write(
          "listing-terms-sent",
          render("terms", LISTING.copy(status = ListingStatus.UNDER_VERIFICATION)),
      )
  }
  ```

  In `page-scripts.test.mjs`, add `"offer-form-sale"`, `"listing-terms"` and `"listing-terms-sent"` to
  `ALL_FIXTURES`. Add the money-field map and tests:

  ```js
  const MONEY_FIXTURES = {
      "mandate-visit-fee": ["#visitFee"],
      "offer-form": ["#rent"],
      "offer-form-sale": ["#price", "#earnestMoney"],
      "listing-terms": ["#price"],
      "mandate-edit": ["#priceAmount"],
      "mandate-edit-rental": ["#priceAmount"],
      "find-budget-building-sale": ["#priceAmount"],
      "offer-terms-sale": ["#priceAmount"]
  };

  for (const [name, selectors] of Object.entries(MONEY_FIXTURES)) {
      for (const selector of selectors) {
          test(`AC2 - ${name} ${selector} formats 5000 as 5 000 while typing`, async () => {
              const page = await load(name);
              assert.deepEqual(page.errors, []);
              const input = page.document.querySelector(selector);
              assert.ok(input, `${selector} is on ${name}`);
              assert.equal(input.getAttribute("data-kind"), "amount");
              assert.equal(type(page, selector, "5000"), "5\u202f000");
              assert.equal(input.selectionStart, input.value.length, "the caret stays after the last typed digit");
          });
      }
  }

  test("AC2 - the shared amount formatter caps a value at 12 digits", async () => {
      const page = await load("mandate-visit-fee");
      assert.equal(type(page, "#visitFee", "1234567890123"), "123\u202f456\u202f789\u202f012");
  });

  test("AC2 - a disabled money field is left as rendered", async () => {
      const page = await load("listing-terms-sent");
      assert.deepEqual(page.errors, []);
      const input = page.document.querySelector("#price");
      assert.equal(input.disabled, true);
      assert.equal(input.value, "150\u00a0000");
  });

  test("AC2 - mandate edit: the budget summary follows the typed amount", async () => {
      const { fetch } = stubLocations({});
      const page = await load("mandate-edit-rental", { fetch });
      const summary = page.document.querySelector('[data-edit-group="budget"] [data-group-value]');
      assert.equal(type(page, "#priceAmount", "5000"), "5\u202f000");
      assert.ok(summary.textContent.replace(/[\u00a0\u202f]/g, " ").includes("5K FCFA"), summary.textContent);
  });
  ```

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  Expected: the Kotlin tests pass and write the fixtures; the `page-script-tests` execution fails on the new AC2
  tests (the unmarked `#rent`, `#price`, `#earnestMoney`, `#priceAmount` inputs and the unformatted fields).

- [ ] **Step 2: Mark the remaining money inputs**

  - `templates/offer/form.html`: add `data-kind="amount"` on `#rent` (rental), and on `#price` and `#earnestMoney`
    (sale).
  - `templates/mandate/edit.html`: add `data-kind="amount"` on `#priceAmount` (leave its existing
    `data-currency`/`data-decimal-separator` attributes as they are).
  - `templates/find-property.html`: add `data-kind="amount"` on `#priceAmount`.
  - `templates/offer-property.html`: add `data-kind="amount"` on `#priceAmount`.
  - `templates/listing/section.html`: no change (`#price` already carries `data-kind="amount"`).

- [ ] **Step 3: Remove the per-page copies and dead close branch**

  In `mandate.js`:
  - Delete `MAX_AMOUNT_DIGITS`, `digitsOf`, `formatAmount` and `bindAmount`; keep `formatNumber`, `parseAmount` and
    `parseCount`.
  - In `initMandateEdit`, replace the `price` input handler (`var price = form.elements.priceAmount;` and its
    `input` listener) and `bindAmount(form.elements.area, MAX_AREA_DIGITS)` with
    `window.NdUtil.bindNumber(form.elements.area, MAX_AREA_DIGITS)`. Leave the form's `input` listener that calls
    `syncRate()`/`syncSummaries()`.
  - Delete the `/* ---------- mandate/close.html ---------- */` section and `initMandateClose`; remove the
    `if (page === "mandate-close") initMandateClose();` line in `DOMContentLoaded`.
  - Update the header comment: drop "and the closing wizard (templates/mandate/close.html)", drop "amounts formatted
    as typed" from the edit-page line and the closing-page line.

  In `find-property.js`:
  - Delete the local `bindNumber` function (keep local `digitsOf`/`formatNumber` for the rate lines).
  - In `initFindProperty`, replace `bindNumber($("#priceAmount", form), 12);` and
    `bindNumber($("#area", form), 7);` with `window.NdUtil.bindNumber($("#area", form), 7);` — `#priceAmount` is
    bound by the shared `[data-kind="amount"]` auto-binder.
  - Update the header comment to name the shared helper.

  In `offer-property.js`:
  - Delete the local `bindNumber` function (keep local `digitsOf`/`formatNumber` for the rate lines).
  - In `initOfferProperty`, replace `bindNumber($("#priceAmount", form), 12);` and
    `bindNumber($("#area", form), 7);` with `window.NdUtil.bindNumber($("#area", form), 7);`.
  - Update the header comment to name the shared helper.

- [ ] **Step 4: Bring this story's delta into the standing prototype**

  In `docs/prototype/partner-central/`, add `data-kind="amount"` to the money inputs of the pages listed in
  *File Structure* (`mandate/visit-fee.html`, `v2/mandate/visit-fee.html`, `v2/offer/new.html`, `v2/mandate/edit.html`,
  `mandate/edit.html`, `find-property.html`, `v2/find-property.html`, `offer-property.html`,
  `v2/offer-property.html`; `listing/conditions.html` and `v2/listing/conditions.html` already carry it on `#price`).
  In `docs/prototype/partner-central/v2/assets/js/partner-central.js`, add an initializer using the existing
  `bindAmount` and register it in the `pages` map:

  ```js
  /* ---------- mandate/visit-fee.html (#845) ---------- */

  // The visit fee is grouped by thousands as it is typed, like every money field (#845).
  function initMandateVisitFee() {
      bindAmount($("#visitFee"));
  }
  ```

  ```js
  "mandate-visit-fee": initMandateVisitFee,
  ```

  Copy no review index or `states/` page into `docs/prototype/partner-central/` and delete no baseline page.

- [ ] **Step 5: Run the tests to see them pass**

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  Expected: PASS, including the existing page-scripts tests (`offer-property, terms`, `find-property, budget`, the
  #591 delta test, the mandate-edit summaries test) and all new AC2 tests.

- [ ] **Step 6: Commit**

  ```bash
  git add modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
    modules/ndopify-partner-central/src/main/resources/templates/mandate/edit.html \
    modules/ndopify-partner-central/src/main/resources/templates/find-property.html \
    modules/ndopify-partner-central/src/main/resources/templates/offer-property.html \
    modules/ndopify-partner-central/src/main/assets/js/mandate.js \
    modules/ndopify-partner-central/src/main/assets/js/find-property.js \
    modules/ndopify-partner-central/src/main/assets/js/offer-property.js \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt \
    modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs \
    docs/prototype/partner-central/
  git commit -m "feat(npc): format every editable money field as typed"
  ```

### Task 3: Build-time guard for a new money input (AC3)

**Files:**
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/MoneyFieldsTest.kt`

**Interfaces:**
- Consumes the templates under `modules/ndopify-partner-central/src/main/resources/templates/` and their
  `data-kind="amount"` markers from Task 2.
- Produces a build-failing check that names `<template>:<field>` for any editable money input missing the marker.

- [ ] **Step 1: Write the guard test**

  Create `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/MoneyFieldsTest.kt`:

  ```kotlin
  package com.wutsi.ndopify.npc

  import org.jsoup.Jsoup
  import org.jsoup.nodes.Document
  import java.nio.file.Files
  import java.nio.file.Path
  import kotlin.test.Test
  import kotlin.test.assertEquals
  import kotlin.test.assertTrue

  /**
   * Every editable money input carries the shared `data-kind="amount"` marker (#845): the page scripts' shared
   * formatter binds only marked inputs, so an unmarked money field would ship unformatted. A money input is an input
   * inside `.input-unit` whose suffix is not a surface (`m²`) or a percentage (`%`, or `input-unit--percent`).
   */
  class MoneyFieldsTest {
      private val templates = Path.of("src/main/resources/templates")

      @Test
      fun `AC3 - every editable money input carries the amount marker`() {
          val missing =
              Files.walk(templates).use { paths ->
                  paths.filter { it.toString().endsWith(".html") }.sorted().toList()
              }.flatMap { file ->
                  unmarkedMoneyFields(Jsoup.parse(file.toFile(), "UTF-8"))
                      .map { "${templates.relativize(file)}:$it" }
              }

          assertTrue(
              missing.isEmpty(),
              "An editable money input is missing data-kind=\"amount\":\n" + missing.joinToString("\n"),
          )
      }

      @Test
      fun `AC3 - the marker check flags an unmarked money field and spares a surface and a percentage`() {
          val html =
              """
              <div class="input-unit"><input id="price" inputmode="numeric"><span class="input-unit__suffix">FCFA</span></div>
              <div class="input-unit"><input id="rent" inputmode="numeric" data-kind="amount"><span class="input-unit__suffix">FCFA / mois</span></div>
              <div class="input-unit"><input id="area" inputmode="numeric"><span class="input-unit__suffix">m²</span></div>
              <div class="input-unit input-unit--percent"><input id="rate" inputmode="numeric"><span class="input-unit__suffix">%</span></div>
              """.trimIndent()

          assertEquals(listOf("price"), unmarkedMoneyFields(Jsoup.parseBodyFragment(html)))
      }

      private fun unmarkedMoneyFields(html: String): List<String> =
          unmarkedMoneyFields(Jsoup.parseBodyFragment(html))

      private fun unmarkedMoneyFields(page: Document): List<String> =
          page.select("div.input-unit")
              .filter { !it.hasClass("input-unit--percent") }
              .mapNotNull { unit ->
                  val input = unit.selectFirst("input") ?: return@mapNotNull null
                  val suffix = unit.selectFirst(".input-unit__suffix")?.text()?.trim().orEmpty()
                  val money = !suffix.contains("m²") && !suffix.contains("%")
                  input.id().ifEmpty { input.attr("name") }.takeIf { money && input.attr("data-kind") != "amount" }
              }
  }
  ```

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  Expected: PASS; the scanner test reports `price` and spares `rent`, `area` and `rate`.

- [ ] **Step 2: Run the full module verification**

  Run: `mvn -pl modules/ndopify-partner-central -am verify`
  Expected: PASS — ktlint clean, Kotlin tests, page-script tests (all fixtures and AC1/AC2/AC3 tests) and the JaCoCo
  coverage gate.

- [ ] **Step 3: Commit**

  ```bash
  git add modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/MoneyFieldsTest.kt
  git commit -m "test(npc): guard editable money fields against missing formatting"
  ```

---

## QA

```yaml
- ac: AC1
  type: manual
  title: An agent sets the visit fee of a search mandate from its page
  as: busy-agent
  start: "partner-central: /mandates/<one of your Search mandates (Trouver un bien) that is not closed>"
  steps:
    - In the "Frais de visite" section, click "Modifier"
    - Type 5000 in "Frais de visite"
    - Click "Enregistrer"
    - Click "Modifier" again, type the amount the mandate had before, and click "Enregistrer"
  expect:
    - After the first save, the mandate page shows "Frais de visite enregistrés."
    - The "Frais de visite" section reads "Par visite" 5K FCFA
    - After the second save, the section shows the previous amount again (or "Aucun frais de visite" for 0)
    - "Termes du contrat" has no "Frais de visite" row
  prototype: .bir/stories/845/prototype/states/mandate-visit-fee-saved.html
  note: "was #835 AC1"
- ac: AC2
  type: covered
  title: Every editable money field groups its digits by thousands as typed
  note: client-side formatting in one bundle, decided by the page-scripts fixtures and their 5000-to-5 000 assertions; TEST adds nothing.
- ac: AC3
  type: covered
  title: The build fails when a new editable money input lacks the shared amount marker
  note: a Kotlin template scan and the page-scripts fixtures decide it; no deployed configuration can change it.
```
