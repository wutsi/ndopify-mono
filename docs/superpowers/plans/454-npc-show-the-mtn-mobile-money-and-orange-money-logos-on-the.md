# NPC: Show the MTN Mobile Money and Orange Money Logos on the Join Wizard's Mobile Money Step — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Step 4 of *Rejoindre Ndopify* (`GET /join?step=payment`) shows the accepted operators, the MTN Mobile Money and Orange Money logos with their names, above the *Numéro Mobile Money* field.

**Architecture:** Markup and two static images only. The block `.momo-operators` (a lead-in *Comptes acceptés :* and a two-item list, each item a 32 × 32 logo with `alt=""` and the operator's name as text) is ported from the approved prototype into `templates/join.html`, between the step's intro sentence and the field. The hint's line « MTN Mobile Money ou Orange Money. » goes. The styles move to `src/main/assets/css/join.css`. No controller, view model, rule or script changes: the block is static and the same on every render of the step.

**Tech Stack:** Thymeleaf, the module's esbuild CSS bundle, JUnit 5 with `kotlin.test`, Jsoup in `JoinTemplateTest` (real Thymeleaf engine).

**Spec:** https://github.com/wutsi/ndopify-mono/issues/454, the enriched story (decisions, AC-1 to AC-7). **Design:** the approved prototype, `modules/ndopify-partner-central/src/main/html/v2/rejoindre.html` (payment step, the `.momo-operators` block), `v2/assets/css/rejoindre.css` (`.momo-operators*` rules) and `v2/README.md` (row #454).

**Prerequisite:** #451 merged (the server accepts Orange Money numbers). Showing the Orange logo before that advertises numbers the server rejects. Before opening the PR, check that `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/orange/MoMoGatewayOrange.kt` exists on `main`. If it doesn't, stop.

**Acceptance criteria → tests (all in `JoinTemplateTest`):**

| AC | Pinned by |
|---|---|
| AC-1 | `the payment step lists the accepted operators above the field` |
| AC-2 | the same test: the block is server-rendered, and the template test runs no script |
| AC-3 | `the payment step lists the accepted operators above the field` (`alt=""`, names as text, the hint no longer names them) |
| AC-4 | `the payment step lists the accepted operators above the field` (relative `/assets/images/` URLs); `the operator logos are packaged with the app` |
| AC-5 | the prototype's 320 px layout, ported as is (CSS, checked by the reviewer); no new script |
| AC-6 | `the payment step keeps the operators when the number is refused`, `the payment step keeps the operators when coming back from the review` |
| AC-7 | existing `payment`, `paymentWithForeignWhatsapp`, `review` and `JoinControllerTest` tests, unchanged and green |

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. No DTO, server, web-core or script change. **Shared code:** none, nothing is released.
- **Exact copy (French, from the approved prototype):** lead-in `Comptes acceptés&nbsp;:` (`id="momo-operators-title"`), items `MTN Mobile Money` then `Orange Money`, in that order. The hint keeps only « Le compte doit être à votre nom : lors de la vérification, nous comparons le nom du titulaire avec celui de votre carte nationale d'identité. »
- **Exact markup:** `<div class="momo-operators">` → `<p class="momo-operators__lead" id="momo-operators-title">`, then `<ul aria-labelledby="momo-operators-title" class="momo-operators__list">` with two `<li class="momo-operators__item">`. Each holds `<img alt="" class="momo-operators__logo" height="32" width="32" th:src="@{/assets/images/mobile-money-mtn.png}">` (resp. `mobile-money-orange.png`) and `<span>` with the name. It sits after `<p>Ndopify vous paie directement…</p>` and before `<div class="field">`.
- **Assets:** `src/main/resources/public/assets/images/mobile-money-mtn.png` and `mobile-money-orange.png` are byte-identical copies of the prototype's `v2/assets/images/` files (192 × 192 PNG, the reporter's). Never resized, recoloured, cropped or hot-linked.
- **WEB-1:** the step works and shows the operators without JavaScript. Nothing is added to `join.js`.
- **A11Y-4:** the logo is never the only signal. The name is visible text, the image is decorative (`alt=""`), and each operator is named once on the step.
- **DS-1:** the `.momo-operators*` rules use the design tokens only (`--step-hint`, `--space-2`, `--space-4`), as in the prototype. The logo has no radius, filter or border.
- **SOC-4 / KISS-1 / YAGNI-1:** one template, one stylesheet, two images. No view-model field, no fragment, no operator list in Kotlin: the block is fixed copy, the same for every tenant and render. No logo anywhere else (review step, profile, KYC, login).
- **TDD-1 / TDD-2:** each test starts red, and the PR reports red → green. Tests assert the rendered HTML through `JoinTemplateTest`'s existing `render(get(...))` / `render(post(...))` helpers, with `kotlin.test` assertions.
- **DOC-3:** the *Rejoindre Ndopify* bullet of `modules/ndopify-partner-central/CLAUDE.md` names the payment step's operators block (one sentence) in the same PR.
- **BIND-1:** nothing here needs a mechanism the module lacks.

## Review Focus

- **Error re-render:** a refused number (`POST /join/payment`) re-renders the step from the same template branch. The operators must still show, with the error unchanged (pinned in Task 1).
- **Coming back from the review** (`?step=payment&returnTo=review`): the block shows, and the button reads *Revenir à la revue* (pinned in Task 1).
- **A screen reader hears an operator twice:** look for a leftover hint line, a non-empty `alt`, or an `aria-describedby` linking the list to the input. The prototype rejected that last one on purpose (pinned in Task 1 by `alt` and hint assertions).
- **320 px phone:** the items wrap one per line, with no horizontal scroll and no shift while the images load (`width`/`height` set). This is CSS, so check it in the browser against the prototype.
- **Asset URL in production:** `@{/assets/images/…}` gets the content-version hash and the one-day cache from `AssetCacheFilter`, like `logo.png`. A hard-coded `src="assets/images/…"` (the prototype's relative path) would break on `/join`.

---

### Task 1: Port the approved operators block into the payment step

**Files:**
- Create: `modules/ndopify-partner-central/src/main/resources/public/assets/images/mobile-money-mtn.png`, `…/mobile-money-orange.png` (copied from `src/main/html/v2/assets/images/`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/join.html` (step 4, around lines 262-290)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/join.css` (append the four `.momo-operators*` rules from `v2/assets/css/rejoindre.css`, with their comment)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (*Rejoindre Ndopify* bullet)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt`

**Interfaces:**
- Consumes: `JoinTemplateTest`'s existing fixtures (`session`, `complete`, `render`, `get`, `post`, `form`).
- Produces: nothing other tasks use.

- [ ] **Step 1: Write the failing tests** in `JoinTemplateTest`

```kotlin
@Test
fun `the payment step lists the accepted operators above the field`() {
    session.setAttribute(PendingJoin.SESSION_ATTRIBUTE, complete)

    val page = render(get("/join?step=payment"))

    val operators = page.selectFirst("[data-step=payment] .momo-operators")!!
    assertEquals("Comptes acceptés :", operators.selectFirst("#momo-operators-title")?.text())
    assertEquals("momo-operators-title", operators.selectFirst("ul")?.attr("aria-labelledby"))
    assertEquals(listOf("MTN Mobile Money", "Orange Money"), operators.select("li").map { it.text() })
    val logos = operators.select("img")
    assertEquals(listOf("/assets/images/mobile-money-mtn.png", "/assets/images/mobile-money-orange.png"), logos.map { it.attr("src") })
    assertTrue(logos.all { it.hasAttr("alt") && it.attr("alt").isEmpty() })
    assertTrue(logos.all { it.attr("width") == "32" && it.attr("height") == "32" })
    // Above the field: the block comes before the field in document order.
    assertTrue(operators.elementSiblingIndex() < page.selectFirst("[data-step=payment] .field")!!.elementSiblingIndex())
    assertFalse(page.selectFirst("#payment-hint")!!.text().contains("Orange Money"))
}

@Test
fun `the payment step keeps the operators when the number is refused`()
// POST /join/payment with a mobileMoneyNumber JoinRules refuses (e.g. "+23712"):
// the `#mobileMoneyNumber-error` is shown (not hidden) AND `.momo-operators li` texts == ["MTN Mobile Money", "Orange Money"].

@Test
fun `the payment step keeps the operators when coming back from the review`()
// complete session, GET /join?step=payment&returnTo=review: `[data-next]` text == "Revenir à la revue"
// AND `.momo-operators li` texts == ["MTN Mobile Money", "Orange Money"].

@Test
fun `the operator logos are packaged with the app`()
// javaClass.getResource("/public/assets/images/mobile-money-mtn.png") and "…-orange.png" are not null.
```

If the step's `render` gives `src` with a context or version prefix, assert `endsWith` on the two file names instead. They must stay relative (no `http`).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=JoinTemplateTest`
Expected: the four new tests FAIL (no `.momo-operators`, no resources). The existing ones pass.

- [ ] **Step 3: Implement**

Copy the two PNGs unmodified (`cmp` must report them identical to the prototype's). In `join.html`, insert the block from *Global Constraints → Exact markup*, keeping the prototype's `<!--/* #454 … */-->` comment as a Thymeleaf parser-level comment. Remove `<p>MTN Mobile Money ou Orange Money.</p>` from `#payment-hint`. Append the prototype's `.momo-operators__lead`, `__list`, `__item` and `__logo` rules to `join.css` as they are.

- [ ] **Step 4: Run the module's tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS. ktlint, every `JoinTemplateTest` / `JoinControllerTest` test, the page-script tests (`page-scripts.test.mjs`, still error-free on the join steps) and the JaCoCo gate all pass.

- [ ] **Step 5: Check the page in the browser**

Run `mvn spring-boot:run` (with ndopify-server running locally) and open `http://localhost:8081/join?step=payment` once the earlier steps are done. Compare against `v2/rejoindre.html?sample=area&etape=paiement` at 320 px and at 390 px: one item per line at 320, side by side at 390, no horizontal scroll. Check it with JavaScript off too.

- [ ] **Step 6: Document and commit**

Add to the *Rejoindre Ndopify* bullet of `modules/ndopify-partner-central/CLAUDE.md` one sentence: the payment step shows the accepted operators (*Comptes acceptés :*, MTN Mobile Money and Orange Money logos in `public/assets/images/`, decorative images with the names as text, static), above the field (#454).

```bash
git add modules/ndopify-partner-central/src/main/resources/public/assets/images/mobile-money-*.png \
  modules/ndopify-partner-central/src/main/resources/templates/join.html \
  modules/ndopify-partner-central/src/main/assets/css/join.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt \
  modules/ndopify-partner-central/CLAUDE.md
git commit -m "feat(npc): show the accepted Mobile Money operators on the join wizard's payment step" -m "Refs #454"
```
