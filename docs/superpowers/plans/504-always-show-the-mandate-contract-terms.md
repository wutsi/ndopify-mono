# Mandate page: always-visible *Termes du contrat* and page-level edit — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The mandate page's *Termes du contrat* section is always visible, shows the send page's default terms before a contract exists, carries the single `Envoyer au client` / `Renvoyer` action on its heading's line (light-blue compact), and `Modifier le mandat` becomes a page-level action next to *Retour à l'espace agent*. The *Co-courtage* action takes the same light-blue style.

**Architecture:** `MandateView` gains `contractExpected` and `termsPreview`, and its existing term fields are populated from the contract or, on an editable mandate that never had one, from `MandateContractRules.prefill(null, …)` — the send page's single source of defaults. `templates/mandate.html` renders the section on every status, puts the contract link in the shared `.section-head` (extracted from the Documents head), and puts the edit link in a `.page-toolbar` wrapping the back link. The approved v2 prototype is the baseline and is committed with this plan; the production template ports it. The v2 README and the module `CLAUDE.md` already record it.

**Approved prototype:** `modules/ndopify-partner-central/src/main/html/v2/mandate.html`, `.../assets/js/partner-central.js`, `.../assets/css/home.css`, `.../assets/css/documents.css`, `.../README.md` (approved 2026-12-04).

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, Jsoup template tests, ktlint, JaCoCo; static HTML/JS prototype.

**Spec:** `docs/superpowers/specs/2026-12-04-mandate-terms-section-design.md`

## Global Constraints

- Assertions use `kotlin.test` (`assertEquals`, `assertTrue`, `assertNull`, …), never `org.junit.jupiter.api.Assertions.*`.
- Mocks use `mockito-kotlin` (`doReturn`, `doThrow`, `whenever`), as the existing tests do.
- UI text, e-mails and contracts are in French; code, comments and docs in English.
- No new design tokens: the note/fallback lines use `var(--step-hint)` and `var(--color-fg-disabled)`; the action is `btn--secondary btn--compact`.
- The production send stays an `<a data-send-link>` to `/mandates/{id}/contract`; the prototype's button only simulates the send.
- Module commands run from `modules/ndopify-partner-central`: `mvn test -Dtest=MandateTemplateTest,MandateViewsTest`, `mvn validate` (ktlint), `mvn verify` (coverage gate).
- Rule IDs this change commits to: SOC-1, DRY-1, KISS-1, YAGNI-1, TDD-2, DOC-3, WEB-1, A11Y-4, DS-1.

## Review Focus

- An *Assigné* mandate that never had a contract shows the default terms and the note, never an empty or hidden section.
- A mandate that points at a contract whose read fails shows *« Les termes du contrat ne peuvent pas être affichés pour le moment. »* and never the defaults.
- An ended mandate (closed or cancelled) with no contract shows *« Le contrat n'a pas été envoyé. »*, no rows, no actions.
- `Modifier le mandat` appears only on editable statuses and never on the locked view.
- The contract action is a link to the contract page, and `Renvoyer` keeps the same href on *En approbation*.

Each line is pinned by a test in the task that owns the behavior.

---

### Task 1: View model — always expose the terms

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`

**Interfaces:**
- Consumes: `MandateContractRules.prefill(contract, separator, sale)`, `MandateRates.parse`, `TenantFormatter.decimalSeparator()`.
- Produces: `MandateView.contractExpected: Boolean`, `MandateView.termsPreview: Boolean`; `contractDuration`, `commission`, `commissionHint` and `visitFee` populated for a preview.

- [ ] **Step 1: Replace `contract terms - no contract` with the preview tests**

```kotlin
@Test
fun `contract terms - preview before the contract`() {
    val view = view(MANDATE, contract = null)

    assertFalse(view.hasContract)
    assertFalse(view.contractExpected)
    assertTrue(view.termsPreview)
    assertEquals("6 mois", view.contractDuration)
    assertNull(view.visitFee)
    assertEquals("8,33 % du loyer total sur la durée du bail signé", view.commission)
}

@Test
fun `contract terms - a contract that cannot be read is not a preview`() {
    val view = view(PENDING, contract = null)

    assertFalse(view.hasContract)
    assertTrue(view.contractExpected)
    assertFalse(view.termsPreview)
    assertNull(view.contractDuration)
    assertNull(view.commission)
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn test -Dtest=MandateViewsTest`
Expected: compilation fails on `contractExpected` / `termsPreview` (unresolved references).

- [ ] **Step 3: Add the flags and the preview values**

In `MandateView`, after `hasContract`:

```kotlin
    /** The mandate points at a contract (it was sent at least once), readable or not. */
    val contractExpected: Boolean,
    /** An editable mandate that never had a contract: the terms shown are the send page's defaults. */
    val termsPreview: Boolean,
```

In `MandateViews.of`, after `val editable = status in MandateRules.EDITABLE`:

```kotlin
        val preview = contract == null && editable && mandate.contractId == null
        val previewTerms = if (preview) {
            MandateContractRules.prefill(null, formatter.decimalSeparator(), sale)
        } else {
            null
        }
        val durationMonths = contract?.durationMonths?.takeIf { it > 0 }
            ?: previewTerms?.durationMonths?.toIntOrNull()
        val commissionRate = contract?.commissionRate?.takeIf { it > 0 }
            ?: previewTerms?.let { MandateRates.parse(it.commissionRate) }
```

Keep the existing contract-based values and fall back to these in the constructor:
`contractDuration = durationMonths?.let { "$it mois" }`, `commission = commissionRate?.let { commission(mandate, it, formatter) }`, `commissionHint = commissionRate?.let { commissionHint(mandate) }`, `visitFee = contract?.visitFee?.takeIf { it.amount > 0 }?.let { … }` (unchanged, so a preview has no fee row value), `contractExpected = mandate.contractId != null`, `termsPreview = preview`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn test -Dtest=MandateViewsTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt
git commit -m "feat(partner-central): preview a mandate contract's terms before it is sent"
```

---

### Task 2: Production page — section always visible, heading action, page toolbar

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/document.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `MandateView.contractExpected`, `MandateView.termsPreview`, `MandateView.editable`, `MandateView.status`, and the populated term fields from Task 1.
- Produces: the `[data-terms-section]` markup and `.section-head` / `.page-toolbar` classes the prototype mirrors.

- [ ] **Step 1: Update the template tests**

In `pending approval`, replace the panel action assertions with:

```kotlin
        val section = page.selectFirst("[data-terms-section]")!!
        val resend = section.selectFirst("a[data-send-link]")!!
        assertEquals("/mandates/201/contract", resend.attr("href"))
        assertEquals("btn btn--secondary btn--compact", resend.className())
        assertEquals("Renvoyer", resend.text())
        assertEquals("/mandates/201/edit", page.selectFirst("a[data-edit-link]")?.attr("href"))
        assertNull(panel.selectFirst("a[data-send-link]"))
        assertNull(panel.selectFirst("a[data-edit-link]"))
```

In `assigned`, replace the panel links with:

```kotlin
        val section = page.selectFirst("[data-terms-section]")!!
        val send = section.selectFirst("a[data-send-link]")!!
        assertEquals("Envoyer au client", send.text())
        assertEquals("btn btn--secondary btn--compact", send.className())
        assertEquals("/mandates/201/contract", send.attr("href"))
        assertEquals("/mandates/201/edit", page.selectFirst("a[data-edit-link]")?.attr("href"))
        assertNull(panel.selectFirst("a[data-send-link]"))
        assertNull(panel.selectFirst("a[data-edit-link]"))
```

Replace `no contract terms section without a contract` with:

```kotlin
@Test
fun `assigned - the terms preview the send page's defaults`() {
    val page = render(MANDATE)

    val section = page.selectFirst("[data-terms-section]")!!
    assertEquals(listOf("Durée", "Commission", "Frais de visite"),
        section.select(".review__term").map { it.text() })
    assertEquals("6 mois", section.select(".review__value")[0].text())
    assertTrue(section.text().contains("Aucun frais de visite"))
    assertTrue(section.text().contains("Valeurs par défaut"))
    assertNull(section.selectFirst("[data-terms-commission-hint]"))
}

@Test
fun `a cancelled mandate without a contract says it was never sent`() {
    val page = render(MANDATE.copy(status = MandateStatus.CANCELLED))

    val section = page.selectFirst("[data-terms-section]")!!
    assertTrue(section.text().contains("Le contrat n'a pas été envoyé."))
    assertNull(section.selectFirst(".review"))
    assertNull(section.selectFirst("a[data-send-link]"))
    assertNull(page.selectFirst("a[data-edit-link]"))
}

@Test
fun `a contract that cannot be read shows the unavailable line and keeps the action`() {
    doThrow(ResourceAccessException("down")).whenever(contractClient).get("c-201")

    val page = render(get("/mandates/201"))

    val section = page.selectFirst("[data-terms-section]")!!
    assertTrue(section.text().contains("Les termes du contrat ne peuvent pas être affichés pour le moment."))
    assertNull(section.selectFirst(".review"))
    assertEquals("Renvoyer", section.selectFirst("a[data-send-link]")?.text())
    assertNotNull(page.selectFirst("a[data-edit-link]"))
}
```

Add a sale-defaults assertion to the preview test:

```kotlin
@Test
fun `assigned - a sale's defaults use the sale commission`() {
    val page = render(MANDATE.copy(
        listingType = ListingType.SALE,
        price = Money(250_000_000, "XAF", PeriodicityType.NONE),
    ))

    val section = page.selectFirst("[data-terms-section]")!!
    assertTrue(section.text().replace('\u00a0', ' ').contains("5 %"), section.text())
}
```

In `approved`, add `assertNull(page.selectFirst("[data-terms-section] a[data-send-link]"))`.

In `locked`, add `assertNull(page.selectFirst("a[data-edit-link]"))` (the toolbar shows only the way back).

Replace `the co-brokerage section sits just above the contract terms` with:

```kotlin
@Test
fun `the contract terms section sits above the co-brokerage`() {
    doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

    val page = render(get("/mandates/201"))
    val next = page.selectFirst("[data-terms-section]")?.nextElementSibling()

    assertNotNull(next)
    assertTrue(next.hasClass("co-brokerage"), next.outerHtml())
}
```

In `a sale's co-brokerage section reads the share, the estimate, the base and the hint`, add:

```kotlin
        assertEquals(
            "btn btn--secondary btn--compact",
            section.selectFirst("a[data-co-brokerage-edit]")?.className(),
        )
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn test -Dtest=MandateTemplateTest`
Expected: FAIL on the section's new links/classes and the reordered section.

- [ ] **Step 3: Edit `templates/mandate.html`**

Wrap the back link (line 43) in the page toolbar:

```html
            <div class="page-toolbar">
                <p class="back-link"><a th:href="@{/#mandates-title}">← Retour à l'espace agent</a></p>
                <a class="btn btn--secondary btn--compact" th:if="${mandate != null and mandate.editable}"
                   th:href="@{/mandates/{id}/edit(id=${mandate.id})}" data-edit-link>Modifier le mandat</a>
            </div>
```

Remove the action rows of the *Assigné* panel (lines 166–169) and the *En approbation* panel (lines 187–190); keep their sentence, `Envoyé le…` line and *Comment ça marche ?* details.

Move the whole terms block (comment and section, lines 572–610) to immediately after the progress section's `</section>` (line 386), before the *Propositions et visites* comment. Remove `th:if="${m.hasContract}"`. Replace its heading and add the fallbacks:

```html
                <section class="home-section" aria-labelledby="terms-title" data-terms-section>
                    <div class="section-head">
                        <div class="section-head__title">
                            <h2 id="terms-title">Termes du contrat</h2>
                        </div>
                        <a class="btn btn--secondary btn--compact" th:if="${m.editable}"
                           th:href="@{/mandates/{id}/contract(id=${m.id})}" data-send-link
                           th:text="${m.status.name() == 'PENDING_APPROVAL'} ? 'Renvoyer' : 'Envoyer au client'">Envoyer au client</a>
                    </div>
                    <dl class="review review--reference" th:if="${m.hasContract or m.termsPreview}">
                        <!-- the existing rows, unchanged -->
                    </dl>
                    <p class="section-note" th:if="${m.termsPreview}">Valeurs par défaut : vous pourrez les ajuster juste
                        avant l'envoi.</p>
                    <p class="section-note" th:if="${m.contractExpected and !m.hasContract}">Les termes du contrat ne
                        peuvent pas être affichés pour le moment.</p>
                    <p class="section-note" th:if="${!m.contractExpected and !m.hasContract and !m.termsPreview}">Le
                        contrat n'a pas été envoyé.</p>
                </section>
```

Change the *Co-courtage* edit link (line 541) from `btn btn--outline btn--compact` to `btn btn--secondary btn--compact`.

- [ ] **Step 4: Extract the shared section head and add the two classes**

In `fragments/mandate-documents.html` (lines 21–22) and `src/main/assets/css/document.css` (lines 17, 29, 50), rename `documents__head` → `section-head` and `documents__title` → `section-head__title`, comment updated to "A section's head: its title and its one action."

Append to `src/main/assets/css/home.css`:

```css
/* The page's top line: the way back and the mandate-level action (Modifier le mandat), apart from the title. */
.page-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-2) var(--space-3);
}

/* A quiet note under a section's rows: what the terms are, or why they are missing. */
.section-note {
    font-size: var(--step-hint);
    color: var(--color-fg-disabled);
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `mvn test -Dtest=MandateTemplateTest,MandateViewsTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html \
        modules/ndopify-partner-central/src/main/assets/css/document.css \
        modules/ndopify-partner-central/src/main/assets/css/home.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(partner-central): always show the mandate contract's terms and its send action"
```
