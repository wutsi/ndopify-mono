# NPC: Present the Mobile Money Number as Identity Verification — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The join wizard's payment step and the sign-in page's *Rejoindre Ndopify* section present the Mobile Money number as identity verification, with no payout, commission or visit-indemnity promise.

**Architecture:** Copy-only change in two Thymeleaf templates of `modules/ndopify-partner-central`, ported from the approved `src/main/html/v2` prototype. Each page gains one template test that pins the new copy and rejects the old payout wording; no controller, rule, client, style, script, DTO or web-core change.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, Jsoup, `kotlin.test`, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/472 — the approved prototype is `modules/ndopify-partner-central/src/main/html/v2/rejoindre.html`, `v2/login.html` and the `#472` entries of `v2/README.md` (already on `main`; this plan ports them, never redesigns them).

## Global Constraints

- **DS-4:** every sentence on the page is true today. Ndopify pays no agent through Mobile Money and no visit indemnity: neither page may name a payment, a commission, an indemnity or an amount.
- **DS-5:** port the approved prototype verbatim (words, `&nbsp;`, order); a deviation is named in the PR and shown to the approver.
- **WEB-1:** the copy is server-rendered; no script is needed to read it.
- **WEB-5:** the copy is French; dates and amounts do not appear.
- **A11Y-1 / A11Y-2:** the payment step keeps its real `legend` and `h3`; the legend names the step *compte Mobile Money*.
- **TDD-1 / TDD-2 / TDD-3:** the failing test comes first, asserts the rendered HTML through the existing `MockMvc` + Jsoup + `kotlin.test` pattern, and never reaches into the controller.
- **SOC-4 / KISS-1:** one module, two templates, two tests; the production template is the only place each sentence lives.
- **DRY-1:** the tests repeat the sentences as literals; they are the regression pin, not a second copy of the page.
- **YAGNI-1:** no other page, prototype, style, script, controller or shared module is touched.

## Review Focus

- **An old payout phrase survives in the payment step** (the hint, the review step, the head's meta description, the field's help): the new join test asserts the step's whole text has no *Comment souhaitez-vous être payé* and no *Ndopify vous paie*.
- **A broad replacement removes the #454 operator block or the account-holder hint:** the new join test asserts both are still there, after the intro, and the existing `#454` tests must still pass.
- **The login section pins the new sentence but not the silence about money:** the new login test asserts no *commission*, *indemnis*, *FCFA* or *arrive directement*.
- **`&nbsp;` vs plain space in Jsoup's `text()`:** the two tests normalise `\u00a0` to a space before comparing, so the assertion is about words, not entities.
- **A payout phrase survives elsewhere on the login page** (another section, a hint, the head's description): the login test asserts the whole rendered body has no *commission*, *indemnis*, *FCFA* or *arrive directement*, not only the *Rejoindre Ndopify* section.

---

### Task 1: The join payment step presents the number as identity verification

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/join.html:259-264`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt`

**Interfaces:**
- Consumes: the existing `complete` `PendingJoin` fixture, `session`, and `render(request)` helper of `JoinTemplateTest`.
- Produces: nothing another task uses.

- [ ] **Step 1: Write the failing test**

Add this test to `JoinTemplateTest`, after `payment()`:

```kotlin
@Test
fun `the payment step presents the Mobile Money number as identity verification`() {
    session.setAttribute(PendingJoin.SESSION_ATTRIBUTE, complete)

    val page = render(get("/join?step=payment"))

    val step = page.selectFirst("[data-step=payment]")!!
    val text = step.text().replace('\u00a0', ' ')
    assertEquals("Étape 4 sur 5 : votre compte Mobile Money", step.selectFirst("legend")?.text())
    assertEquals("Votre compte Mobile Money", step.selectFirst("h3")?.text())
    assertEquals(
        "Indiquez le numéro Mobile Money enregistré à votre nom. Il sert uniquement à vérifier votre identité.",
        step.selectFirst("h3 + p")?.text(),
    )
    assertFalse(text.contains("Comment souhaitez-vous être payé"))
    assertFalse(text.contains("Ndopify vous paie"))
    // The #454 operators and the account-holder hint stay around the copy.
    assertEquals(listOf("MTN Mobile Money", "Orange Money"), step.select(".momo-operators li").map { it.text() })
    assertTrue(step.selectFirst("#payment-hint")!!.text().contains("nous comparons le nom du titulaire"))
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=JoinTemplateTest`
Expected: FAIL on `the payment step presents the Mobile Money number as identity verification` — the legend reads *votre numéro Mobile Money*, the `h3` reads *Comment souhaitez-vous être payé ?* and the intro reads *Ndopify vous paie directement…*.

- [ ] **Step 3: Port the approved prototype into `join.html`**

Replace the step's legend, heading and intro (lines 259-263) with exactly:

```html
                    <legend class="visually-hidden"
                            th:text="|Étape ${stepNumber} sur ${stepCount} : votre compte Mobile Money|">
                        Étape 4 sur 5 : votre compte Mobile Money</legend>
                    <h3 aria-hidden="true">Votre compte Mobile Money</h3>
                    <p>Indiquez le numéro Mobile Money enregistré à votre nom. Il sert uniquement à vérifier
                        votre&nbsp;identité.</p>
```

Keep everything after it unchanged: the `#454` `.momo-operators` block, the field, the `#payment-hint` (its account-holder sentence), the buttons and the review step.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=JoinTemplateTest`
Expected: PASS, including the existing `the payment step lists the accepted operators above the field` and its two states.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/join.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt
git commit -m "feat(npc): present the join payment step as identity verification" -m "Refs #472"
```

### Task 2: The sign-in page promises verification, not payment

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/login.html:40-43`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginTemplateTest.kt`

**Interfaces:**
- Consumes: the existing `render(request)` helper of `LoginTemplateTest`.
- Produces: nothing another task uses.

- [ ] **Step 1: Write the failing test**

Add this test to `LoginTemplateTest`, after `emailStepRendersTheRememberedFragment()`:

```kotlin
@Test
fun `join section promises verification, not payment`() {
    val page = render(get("/login"))

    val section = page.selectFirst("#join-title")!!.parent()!!
    val text = section.text().replace('\u00a0', ' ')
    val pageText = page.text().replace('\u00a0', ' ')

    assertTrue(text.contains("Votre identité et votre compte Mobile Money sont vérifiés avant votre premier mandat."))
    assertTrue(text.contains("Les contacts des bailleurs restent masqués : personne ne peut vous contourner."))
    assertFalse(pageText.contains("arrive directement sur votre compte Mobile Money"))
    assertFalse(pageText.contains("commission"))
    assertFalse(pageText.contains("indemnis"))
    assertFalse(pageText.contains("FCFA"))
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=LoginTemplateTest`
Expected: FAIL on `join section promises verification, not payment` — the section still promises the visit indemnity and the commission on Mobile Money, and no verification sentence exists.

- [ ] **Step 3: Port the approved prototype into `login.html`**

Replace the section's paragraph (lines 40-42) with exactly:

```html
            <p>Votre identité et votre compte Mobile Money sont vérifiés avant votre premier mandat. Les contacts des
                bailleurs restent masqués&nbsp;: personne ne peut vous&nbsp;contourner.</p>
```

Keep the `section`, the `h2` and the *Rejoindre Ndopify* button unchanged.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=LoginTemplateTest`
Expected: PASS.

- [ ] **Step 5: Run the module gate**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS — ktlint clean, every test green, both JaCoCo thresholds met.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/login.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginTemplateTest.kt
git commit -m "feat(npc): drop the payout promise from the sign-in page" -m "Refs #472"
```
