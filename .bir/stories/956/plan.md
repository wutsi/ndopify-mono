# #956 The Lease agreement alerts show one icon of their tone: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-008
**Story:** [#956](https://github.com/wutsi/ndopify-mono/issues/956) (bug, `UI: yes`)
**Base:** 436b8b2aa0ee7eadabfe64935fb59f5180ab436a
**Builds on:** none
**Stands on:** merged #936 (the cancelled panel, the danger zone and the `cancelled` success flash on the same page and its tests), whose merged markup, tests and copy this plan builds on; no open blocker remains.
**Prototype (approved with PRD-008, reused unchanged; delta: none):** [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html`](../../prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html), [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html`](../../prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html)

**Goal:** Every alert on the Lease agreement page and its form shows exactly one icon — the check for a success, the warning triangle for a warning, the cross for an error — as the approved prototype shows it.

**Architecture:** Partner Central templates only. Thymeleaf runs `th:replace` (precedence 100) before `th:if` (precedence 300) and `th:unless` (precedence 400), so a condition on the same `<svg>` as `th:replace` is never read and the icon always renders. Moving each condition onto a `<th:block>` that wraps its `<svg>` — the pattern `offer/show.html` and `mandate/document.html` already use — evaluates it before the replacement.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup.

**Spec:** the story body of #956 (`## Root cause`, `AC1`–`AC3`); the investigation record is `.bir/stories/956/investigation.md`.

Paths are relative to `modules/ndopify-partner-central/`.

## File Structure

| File | Change |
| --- | --- |
| `src/main/resources/templates/mandate/lease-agreement.html` | The three conditional flash icons each move inside a `<th:block th:if>`; a comment says why |
| `src/main/resources/templates/mandate/lease-agreement-form.html` | The form error's warning icon moves inside a `<th:block th:unless>`; a comment says why |
| `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementTemplateTest.kt` | One test per criterion and an icon-count helper |

## Global Constraints

- **YAGNI-1, SOC-4, KISS-1.** No change to any alert's copy, tone, role, classes or layout, nor to a controller, view, script, stylesheet, DTO or other module.
- **Remove the cause, not the symptom.** Never hide an extra icon with CSS or a script; move the condition off the replaced element.
- **DS-5.** Nothing to port: production returns to PRD-008's approved prototype. The standing prototype of the page, `docs/prototype/partner-central/v2/mandate/lease-agreement.html`, already shows every alert with its single icon, so it does not change.
- **TDD-4, TDD-8.** The tests come first and fail before the fix (AC1 and AC2 count 3 icons; AC3 counts 2 on the error), each named after its `AC<n>`.
- **DOC-2.** The one comment added in each template says why the condition wraps the icon.
- No data needs repair: the fault is in the rendered HTML only.

## Review Focus

- **Any other `<svg>` that combines `th:replace` with a condition.** The investigation scanned every module's templates and found none; re-check the three web apps' templates with the grep of Step 5.
- **The icon fragment's class.** The success icon stays `fragments/icon :: check('icon')`, so it keeps `class="icon"` like the other two.
- **The form's two tones.** A stale edit keeps the warning triangle; a failed save keeps the cross; neither renders the other.
- **#936's markup is landed and untouched.** It added the cancelled panel, the danger zone and the `cancelled` success flash, which shares the flash block; this story changes only the flash block's three `<svg>` lines and the form's two icon lines, leaving #936's markup alone.

---

### Task 1: The regression tests for the alert icons

**Files:** `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementTemplateTest.kt`.

**Interfaces:**
- Consumes: the test class's `render`, `editForm`, `DRAFT`, `CONTRACT` and its mocked `leaseClient`; `LeaseAgreementOutcomes`'s keys.
- Produces: the icon path constants `checkIcon`, `warningIcon`, `errorIcon` and the helper `assertAlertIcon(alert, expectedPath)` in `LeaseAgreementTemplateTest`.

- [ ] **Step 1: Write the failing tests** in `LeaseAgreementTemplateTest`.

The helper, after `text`:

```kotlin
    private val checkIcon = "m6.5 10.5 2.5 2.5 4.5-5"
    private val warningIcon = "M10 2.5 18.5 17h-17z"
    private val errorIcon = "m7 7 6 6M13 7l-6 6"

    private fun assertAlertIcon(alert: Element, expectedPath: String) {
        val icons = alert.select("svg")
        assertEquals(1, icons.size, alert.outerHtml())
        assertTrue(icons.single().select("path").any { it.attr("d") == expectedPath }, alert.outerHtml())
    }
```

The three tests, after `AC9 - each outcome flash renders with its text and tone` at the end of the class:

```kotlin
    @Test
    fun `AC1 - the sent success alert shows only the check icon`() {
        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(LeaseAgreementOutcomes.SENT, true))

        val flash = page.selectFirst("[data-lease-flash=sent]")!!

        assertAlertIcon(flash, checkIcon)
    }

    @Test
    fun `AC2 - every outcome flash on the agreement page shows only its own tone icon`() {
        for ((key, path) in listOf(
            LeaseAgreementOutcomes.SAVED to checkIcon,
            LeaseAgreementOutcomes.UPDATED to checkIcon,
            LeaseAgreementOutcomes.SENT to checkIcon,
            LeaseAgreementOutcomes.RESENT to checkIcon,
            LeaseAgreementOutcomes.CANCELLED to checkIcon,
            LeaseAgreementOutcomes.CHANGED to warningIcon,
            LeaseAgreementOutcomes.ERROR to errorIcon,
        )) {
            val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(key, true))

            assertAlertIcon(page.selectFirst("[data-lease-flash]")!!, path)
        }
    }

    @Test
    fun `AC3 - the form error alert shows only its own tone icon`() {
        doThrow(
            HttpClientErrorException(HttpStatus.CONFLICT).apply {
                setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.CONTRACT_VERSION_CONFLICT)) }
            },
        ).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT.copy(contract = CONTRACT.copy(version = 5))).whenever(leaseClient).get("ctr-lease-3014")

        val warning = render(editForm()).selectFirst("[data-lease-form-error]")!!

        assertTrue(warning.hasClass("alert--warning"))
        assertAlertIcon(warning, warningIcon)

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT).whenever(leaseClient).get("ctr-lease-3014")

        val error = render(editForm()).selectFirst("[data-lease-form-error]")!!

        assertTrue(error.hasClass("alert--error"))
        assertAlertIcon(error, errorIcon)
    }
```

- [ ] **Step 2: See them fail**

From the repository root:

```bash
mvn -Pfast test -pl modules/ndopify-partner-central -am -Dtest='*TemplateTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the three new tests fail and no other does — AC1 and AC2 with `expected: <1> but was: <3>`; AC3 with `expected: <1> but was: <2>` on the save failure. Keep `*TemplateTest`: with `LeaseAgreementTemplateTest` alone, the page-script-tests phase that follows fails for want of the other pages' fixtures, not for this change.

### Task 2: Each alert renders only its tone's icon

**Files:** `src/main/resources/templates/mandate/lease-agreement.html`, `src/main/resources/templates/mandate/lease-agreement-form.html`.

**Interfaces:**
- Consumes: `LeaseAgreementView.flash` (`LeaseFlashView` with `style` and `outcome`), `LeaseAgreementFormView.formErrorStyle`, and the fragments `fragments/icon :: check('icon')`, `warning` and `close`.
- Produces: no interface change.

- [ ] **Step 3: Fix the page's flash icons** — in `lease-agreement.html`, replace the three conditional `<svg>` lines of the flash block with:

```html
                    <!--/* Each condition wraps its icon: on one <svg>, th:replace (100) runs before th:if (300), so the condition would be lost and every icon would render (#956). */-->
                    <th:block th:if="${v.flash.style == 'success'}"><svg th:replace="~{fragments/icon :: check('icon')}"></svg></th:block>
                    <th:block th:if="${v.flash.style == 'warning'}"><svg th:replace="~{fragments/icon :: warning}"></svg></th:block>
                    <th:block th:if="${v.flash.style == 'error'}"><svg th:replace="~{fragments/icon :: close}"></svg></th:block>
```

- [ ] **Step 4: Fix the form's error icon** — in `lease-agreement-form.html`, replace the error-style `<th:block>` and the warning `<svg>` with:

```html
                    <!--/* th:replace (100) runs before th:unless (400) on one <svg>: the warning icon would always render (#956). */-->
                    <th:block th:if="${v.formErrorStyle == 'error'}"><svg th:replace="~{fragments/icon :: close}"></svg></th:block>
                    <th:block th:unless="${v.formErrorStyle == 'error'}"><svg th:replace="~{fragments/icon :: warning}"></svg></th:block>
```

- [ ] **Step 5: See them pass**

Run Step 2's command. Expected: `BUILD SUCCESS`, page-script tests included.

```bash
git grep -nE '<svg[^>]*(th:(if|unless)[^>]*th:replace|th:replace[^>]*th:(if|unless))' -- modules/ndopify-partner-central modules/ndopify-esignature modules/ndopify-web
```

Expected: no output (before the fix it prints the three page icons and the form's warning icon).

- [ ] **Step 6: Run the component's full verification**

```bash
python3 ~/.bir/kit/scripts/verify.py full partner-central
```

Expected: `All coverage checks have been met.` and `BUILD SUCCESS`.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src
git commit -m "fix(npc): show each Lease agreement alert with one icon of its tone"
```

## Acceptance

| Criterion | Proven by |
| --- | --- |
| AC1 | `LeaseAgreementTemplateTest` `AC1 - the sent success alert shows only the check icon` |
| AC2 | `LeaseAgreementTemplateTest` `AC2 - every outcome flash on the agreement page shows only its own tone icon` |
| AC3 | `LeaseAgreementTemplateTest` `AC3 - the form error alert shows only its own tone icon` |

## QA

```yaml
- ac: AC1
  type: manual
  title: The success alert after sending shows one icon
  as: busy-agent
  start: "partner-central: /mandates/3014/lease-agreement/ctr-3014"
  steps:
    - Click Envoyer aux parties
    - Look at the alert at the top of the page
  expect:
    - The success alert Contrat de bail envoyé au propriétaire et au locataire pour signature. shows one icon, the check, before the text
    - No warning triangle and no error cross appear in the alert
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The sandbox's busy-agent holds the complete draft ctr-lease-3014 and answers the send with 200 without changing it, so the script can be run again; LeaseAgreementTemplateTest pins the single icon of each outcome flash.
- ac: AC2
  type: covered
  title: Every flash of the Lease agreement page shows only its tone's icon
  note: LeaseAgreementTemplateTest renders every outcome flash (saved, updated, sent, resent, cancelled, changed, error) through the controller and counts one icon matching each tone (check, warning triangle, cross); TEST changes nothing in the rendered template.
- ac: AC3
  type: covered
  title: The Lease agreement form's error alert shows only its tone's icon
  note: LeaseAgreementTemplateTest renders the stale-edit warning and the save failure through the controller and counts one icon matching each tone; TEST changes nothing in the rendered template.
```
