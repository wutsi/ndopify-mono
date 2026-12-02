# Land on the mandate page after sending its contract — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A successful `POST /mandates/{id}/contract` redirects to `/mandates/{id}` (never back to the contract page), and the contract page keeps none of the outcome-flash machinery #447 added for it.

**Architecture:** `MandateContractController.act()` always returns `back(id)`; `MandateController` renders the flash on the mandate page as it already does for every other mandate action, via `MandateOutcomes`. The contract page's flash hand-off, model attributes, template block, script hook and script fixture are deleted; the approved prototype already shows the landing and its tones.

**Tech Stack:** Kotlin 2 / Spring Boot MVC, Thymeleaf, `MockMvc` + Jsoup tests, `kotlin.test`, jsdom page-script tests, Maven.

**Spec:** story [#466](https://github.com/wutsi/ndopify-mono/issues/466) (enriched body; the issue is the design document). Approved prototype, already on the default branch: `modules/ndopify-partner-central/src/main/html/v2/mandate/contract.html`, `v2/mandate.html`, `v2/assets/js/partner-central.js`, `v2/assets/css/home.css`, `v2/README.md`.

## Global Constraints

- SOC-1, SOC-2 — `MandateContractController` keeps one concern (the send form and its POST); no target/render logic moves into it.
- DRY-1 — every sentence and tone stays in `ui/mandate/MandateOutcomes`; never copy one into a controller, a template or a script.
- KISS-1, KISS-5 — the simplest change that satisfies the story: one redirect target, the module's existing post-redirect-get pattern.
- TDD-1, TDD-2, TDD-4 — the failing regression test first; assert the observable redirect/flash, never a private detail.
- YAGNI-2 — delete the dead flash hand-off, model attributes, template block, script hook and fixture; no other cleanup rides along.
- DOC-2, DOC-3 — the controller KDoc, the `MandateOutcomes` KDoc and `modules/ndopify-partner-central/CLAUDE.md` change in the same PR as the behaviour.
- WEB-1, WEB-2 — the form posts and the outcome renders without JavaScript; nothing becomes script-only.
- WEB-5 — the French wording is unchanged and comes from `MandateOutcomes`; dates/amounts untouched.
- A11Y-3, A11Y-4 — the mandate page's flash keeps `tabindex="-1"` and its focus, and its tone always carries an icon and a sentence, never colour alone.
- DS-3, DS-5 — the success, warning and error states render as the approved prototype; the prototype is ported, never redesigned.

## Review Focus

- A send whose mandate moves on between the POST and the redirect: the mandate page must show `changed`, never a silent landing. Task 1's `send - a mandate that moved on goes to the mandate page` and `send - a mandate gone while the form was shown is changed` pin it.
- A form with field errors on a sendable mandate must still re-render the contract page with the agent's answers, not redirect away. Task 1 keeps `send - invalid terms show the page again`.
- A direct `GET /mandates/{id}/contract` on a mandate whose contract can't be read must still flash `error` and go to the mandate page; removing the hand-off must not swallow it. Task 2 keeps `show - a contract that can't be read doesn't offer the defaults`.
- The e-mail conflict's error tone and party wording must come from `MandateOutcomes`, not from the deleted contract-page copy. Task 1's `send - an e-mail conflict lands on the mandate page` and the existing `MandateControllerTest` outcome tests pin it.
- A leftover `[data-contract-flash]` reference would focus nothing or leave a dead fixture: no template, script, CSS or test may name it. Task 2's grep pins it.

---

### Task 1: Land every send outcome on the mandate page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt:215-233` (`act`), `:40-49` (KDoc)
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractControllerTest.kt:150-170, 280-380`
- Modify: `modules/ndopify-partner-central/CLAUDE.md:339-346` (the contract-page paragraph)

**Interfaces:**
- Consumes: `MandateController.OUTCOME`, `MandateController.SENT`, `RESENT`, `EMAIL_CONFLICT`, `CHANGED`, `FAILED`.
- Produces: `MandateContractController.act(id: Long, outcome: String, redirect: RedirectAttributes, call: () -> Unit): String` returns `"redirect:/mandates/$id"` for every outcome.

- [ ] **Step 1: Update the failing tests to the new landing**

In `MandateContractControllerTest`, change these expectations from `"redirect:/mandates/201/contract"` to `"redirect:/mandates/201"`, and rename the test strings to match:

- `a sale at 7 percent sends the rate` and `a rental sends its rate` (lines ~157 and ~168).
- `send - posts the terms and comes back to the contract page` → `send - posts the terms and lands on the mandate page` (line ~281); keep `assertEquals("sent", outcome(result))` and the `requestApproval` verification.
- `send - sending again says resent on the contract page` → `send - sending again says resent on the mandate page` (line ~290); keep `assertEquals("resent", outcome(result))`.
- `send - an e-mail conflict comes back to the contract page` → `send - an e-mail conflict lands on the mandate page` (line ~359); keep `assertEquals("email-conflict", outcome(result))`.
- `send - a server error comes back to the contract page` → `send - a server error lands on the mandate page` (line ~369); both `failed` and `down` assert `/mandates/201` and `"error"`.

- [ ] **Step 2: Run the test class and watch it fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateContractControllerTest`
Expected: FAIL on the five renamed tests, expected `redirect:/mandates/201` but got `redirect:/mandates/201/contract`.

- [ ] **Step 3: Return to the mandate page for every outcome**

In `MandateContractController.act()`, replace:

```kotlin
// The mandate moved on: its own page says where it stands. Anything else is shown where the agent sent from.
return if (result == MandateController.CHANGED) back(id) else "redirect:/mandates/$id/contract"
```

with `return back(id)`. No other branch moves: the outcome flash attribute is added just above it, before the return.

- [ ] **Step 4: Run the test class and see it pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateContractControllerTest`
Expected: PASS (the class's other tests unchanged).

- [ ] **Step 5: Update the controller KDoc**

In `MandateContractController`'s class KDoc, replace the `POST` paragraph (`Its outcome ([MandateController.OUTCOME], worded by [MandateOutcomes] as on the mandate page) lands back on this page for `sent` / `resent`, ... never dropped.`) with: the POST validates the answers, sends the approval request, then lands on the mandate page (`back`, `redirect:/mandates/{id}`) with the flash worded by `MandateOutcomes` — `sent` / `resent` success, `email-conflict` and `error` error, `changed` for a 403 / 404 / 409 or a form posted on a mandate gone or no longer sendable. This page shows no outcome of its own.

- [ ] **Step 6: Update `modules/ndopify-partner-central/CLAUDE.md`**

In the contract-page paragraph, replace the sentence `Since #447, `sent`, `resent`, `email-conflict` and `error` land back on the contract page, its flash worded by `MandateOutcomes` (the mandate page's own wording, shared, never copied); `changed`, and a form posted on a mandate gone or no longer sendable, land on the mandate page. A mandate that isn't ASSIGNED / PENDING_APPROVAL redirects to its page, handing on any outcome flash it was given ...` with: every outcome lands on the mandate page, worded by `MandateOutcomes` (`sent` / `resent` success, `email-conflict` and `error`, `changed` for a 403 / 404 / 409 or a form posted on a mandate gone or no longer sendable); the contract page shows no flash of its own, and a mandate that isn't ASSIGNED / PENDING_APPROVAL redirects to its page.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractControllerTest.kt \
  modules/ndopify-partner-central/CLAUDE.md
git commit -m "fix(npc): land a sent contract on the mandate page" -m "Refs #466" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: Delete the dead contract-page flash machinery

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt:84-180` (`show`, `render`)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomes.kt:4-7` (KDoc)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html:39-46`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js:565-571` (`initMandateContract`)
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractControllerTest.kt:390-433`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt:394-425`
- Modify: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs:168, 183-188`

**Interfaces:**
- Consumes: the redirect from Task 1; `MandateController.render`'s `outcomeText` / `outcomeStyle` on the mandate page (already rendered by `templates/mandate.html`).
- Produces: `MandateContractController.show()` reads no `MandateController.OUTCOME` from the model; `render()` sets no `outcomeText` / `outcomeStyle`.

- [ ] **Step 1: Write the failing no-flash test**

In `MandateContractTemplateTest`, replace the three tests `the sent flash is a status at the top of the page`, `an error flash is an alert` and `no flash without an outcome` with one:

```kotlin
@Test
fun `the contract page shows no outcome flash`() {
    val page = render(get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.SENT))

    assertNull(page.selectFirst("[data-contract-flash]"))
    assertNull(page.selectFirst("[data-contract-flash-text]"))
}
```

Delete its `ScriptFixtures.write("mandate-contract-sent", page)` line with the old test. In `MandateContractControllerTest`, delete `show - renders the outcome flash`, `show - an e-mail conflict is an error worded for the party`, `show - passes the outcome on to the mandate page when the mandate can't be sent any more` and `show - without an outcome there is no flash`; drop the now-unused `MandateViewsTest.Companion.APPROVED` import.

- [ ] **Step 2: Run the two test classes and watch the new test fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateContractTemplateTest,MandateContractControllerTest'`
Expected: FAIL on `the contract page shows no outcome flash` — `[data-contract-flash]` is still rendered from the flash attribute.

- [ ] **Step 3: Remove the template block and its model documentation**

Delete `templates/mandate/contract.html`'s `<!-- The outcome of the last send ... -->` comment and the `<div th:if="${outcomeText}" ... data-contract-flash>` block (lines 39-46). In the template's Thymeleaf comment, delete the last sentence (`"outcomeText" / "outcomeStyle" (success, warning, error) are the flash of the last send, which now lands back here.`) and end the #447 paragraph at the *Modifier le mandat* warning. Leave the page intro and the *Ce que le client signera* section untouched.

- [ ] **Step 4: Remove the hand-off and the model attributes**

In `MandateContractController.show()`, delete the `// Spring consumed the flash ...` comment and `val outcome = model.getAttribute(MandateController.OUTCOME) as? String`; the not-sendable branch becomes `if (mandate.status !in SENDABLE) return back(mandate.id)`, and the unreadable-contract branch flashes `MandateController.FAILED` (with its KDoc comment adjusted to say it is the direct-open outcome). In `render()`, delete the `(model.getAttribute(MandateController.OUTCOME) as? String)?.let { ... }` block that adds `outcomeText` / `outcomeStyle`; `customer`, `email`, `preview` and every other attribute stay.

- [ ] **Step 5: Remove the script hook**

In `src/main/assets/js/mandate.js`'s `initMandateContract()`, delete the `[data-contract-flash]` lookup and `focus()` call, and trim its comment to the visit fee: the flash is no longer on this page.

- [ ] **Step 6: Remove the script fixture and its test**

In `src/test/js/page-scripts.test.mjs`, remove `"mandate-contract-sent"` from `ALL_FIXTURES` and delete the `mandate-contract-sent: the outcome flash takes the focus (#447)` test. `"mandate-contract-pending"` and `"mandate-contract"` stay.

- [ ] **Step 7: Update the `MandateOutcomes` KDoc**

Change its class KDoc from "shared by the mandate page and the contract page ([MandateContractController]) so a send reads the same on both" to: the wording of the mandate page's action outcomes, the contract send included; it is set and rendered by `MandateController` only.

- [ ] **Step 8: Run the two test classes and the page-script tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateContractTemplateTest,MandateContractControllerTest'`
Expected: PASS.
Then run the page-script tests the Maven `test` phase runs (fixtures written by the template tests): `cd modules/ndopify-partner-central && npm test`
Expected: PASS, no `mandate-contract-sent` fixture missing.

- [ ] **Step 9: Prove nothing still names the old flash**

Run: `grep -rn "data-contract-flash\|outcomeText\|outcomeStyle" modules/ndopify-partner-central/src/main`
Expected: only `templates/mandate.html` and `MandateController` (the mandate page's own flash); no contract-page file, no `mandate.js`, no prototype under `src/main/html`.

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomes.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html \
  modules/ndopify-partner-central/src/main/assets/js/mandate.js \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt \
  modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
git commit -m "refactor(npc): drop the contract page's outcome flash" -m "Refs #466" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Verify the module

**Files:** none.

- [ ] **Step 1: Run the module's verification gate**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, Kotlin tests, the page-script tests, and the JaCoCo gate.

- [ ] **Step 2: Confirm the approved prototype and the port agree**

Open `src/main/html/v2/mandate/contract.html` (no flash; submit opens the mandate page) and `src/main/html/v2/mandate.html` (`sent` / `resent` success, `email-conflict` / `error` error, `changed` warning): the template's contract page renders no flash and the mandate page's `outcomeText` / `outcomeStyle` is the same appearance. No code change is expected; a deviation would be named in the PR (DS-5).
