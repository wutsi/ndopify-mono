# The Offer Page's Signature Section — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move every signed offer's proof out of the state panel into one *Signature* section after *Conditions de l'offre* and before the danger zone, with one two-column block per signed signature.

**Architecture:** `ndopify-partner-central` only. `OfferViews` exposes the signed signatures as a list, `templates/offer/show.html` renders the section with a repeated block, `src/main/assets/css/offers.css` carries the section and block styles, the standing prototype is aligned from the approved PRD prototype, and `DESIGN.md` records the component. No server, DTO, controller, script, `ndopify-web-core` or e-signature change; B's offer page is #516's.

**Tech Stack:** Kotlin, Thymeleaf 3, JUnit 5 with `kotlin.test` and jsoup, CSS in the esbuild bundle built by `mvn verify`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/543. The enriched story (its *Enrichment* and *Prototype (approved 2026-12-05)* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:
- `docs/prd/001-offer-process/prototype/offer-a.html` — A's signed states;
- `docs/prd/001-offer-process/prototype/offer-b.html` — B's signed states (#516's page; the component reference);
- `docs/prd/001-offer-process/prototype/assets/css/app.css` — the `#543` `.offer-signatures` / `.signature` rules;
- `docs/prd/001-offer-process/prototype/README.md` — the #543 anatomy and review decisions.

The story's original text, its reporter's context and its `UI: yes` / `Shared code: none` line stay as they are. #515's merged work is the prerequisite; its issue is still open in *In Testing*, so it is a `blockedBy` link, not an open plan dependency. #516 adds the owner's block and B's page later; this story leaves the seam (a repeated block, one label builder) and does not create them.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only, plus the `DESIGN.md` record. `Shared code: none`: no `ndopify-dto`, `ndopify-server`, `ndopify-web-core` or `ndopify-esignature` change and no release. B's offer page (`/mandates/{id}/offers-received/{offerId}`) is #516's and is not created here.
- **DS-1, DS-2, DS-5:** tokens and shipped components only — `.home-section`, `.card`, `.signature-qr`, `.signature-qr__code`, `.signature-qr__lines`, `.hash`; no new hex, size, radius or spacing value. The block is a deliberately denser card (`--space-3` inset, DESIGN.md *Cards*, with the reason recorded), the details are `--step-hint`, and the signer label is `--step-h4`. Port the approved look; a deviation is named in the PR and shown to the approver.
- **WEB-1, WEB-3, A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6, A11Y-8:** server-rendered (no script to reveal the section); one column at 390 px and 200 % zoom with no horizontal scroll; headings in order (`h2` *Signature*, `h3` signer label); the QR link is keyboard-operable with visible focus; the image's `alt` is the link's accessible name and names the signer; no colour-only cue.
- **DRY-1, SOC-1, SOC-4:** the signer label and the QR `alt` are built once in `OfferViews`; the template repeats one block for every signed signature; no per-signer copy, no user-visible string hard-coded in the template.
- **TDD-2, TDD-3, TDD-7:** tests change first and assert the rendered DOM and the view model through their public surface; `kotlin.test` assertions, jsoup on the real Thymeleaf render, no new test library.
- **KISS-1, YAGNI-1, YAGNI-6:** no new controller, model attribute, endpoint, script, flag or CSS file. The only view change is the list the repeated block needs; #516 adds the owner's role and B's page, not this story.
- **DOC-3:** `DESIGN.md` gains the *Signature block* component and `modules/ndopify-partner-central/CLAUDE.md` describes the section in the same PR; the template's header comment is updated with the move.
- **PRIV-2, PRIV-7, PRIV-13:** the block shows the signature's record only — legal name, date and time, hash, QR/verify URL. Never the IP address, browser, salt, a contact detail or an identity document, and never a verified-identity claim. Fixtures stay synthetic.

## Review Focus

1. **The section's position and presence.** It must sit after the `offer-sheet` (whose last group is *Documents*) and before the danger zone, and only when the offer carries a signed signature. A wrong sibling or a section inside `[data-offer-panel]` is the regression. Pinned by Task 1's template test.
2. **Two signatures must not become one.** The template iterates `offer.signatures`; a hard-coded buyer row, or a view mapping that keeps only the last signature, drops the owner #516 adds. Pinned by the two-block view and template tests.
3. **The QR link is the image alone.** A null QR must render no empty anchor; the `alt` must name the action and the signer so two blocks have distinct accessible names; no visible caption or visually hidden duplicate. Pinned by Task 1's alt and no-QR tests.
4. **The panel keeps its own dates.** Removing the signature row must not remove the sent date (signed state) or the closed offers' dates, and the buyer's agreement date must not linger in the panel. Pinned by the panel-row assertion on the signed state and the existing awaiting/refused/expired/withdrawn tests.
5. **The standing prototype is script-driven, the production page is not.** The port must render the section in Thymeleaf; do not copy `partner-central.js` into production, and do not leave the prototype showing the old signature row in its panel. Pinned by reading the template diff and opening the prototype.
6. **Signature evidence never leaks.** The view model maps only the fields the page already showed; no `ipAddress`, `userAgent` or `salt` appears in the model, template or test fixtures.

---

### Task 1: The Signature section on the production offer page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: `Offer.signatures: List<OfferSignature>` (`role`, `decision`, `legalName`, `decidedAt`, `signatureHash`, `qrCodeUrl`, `verifyUrl`), `TenantFormatter.date/time`, the existing `OfferViews.dateTime`.
- Produces: `OfferView.signatures: List<OfferSignatureView>`; `OfferSignatureView(roleLabel, legalName, decidedAt, hash, qrCodeUrl, verifyUrl)` with `qrAlt: String`; the template hooks `[data-offer-signatures]`, `article.signature`, `.signature__title`, `.signature-qr__code`, `.signature-qr__lines`, `.signature__name`.

- [ ] **Step 1: Write the failing view tests.** In `OfferViewsTest`, replace the `buyerSignature` assertions and add:

```kotlin
@Test
fun `a signed offer exposes each signed signature with its label, date, hash and QR`() {
    val view = of(SIGNED_OFFER)

    assertEquals(listOf("Votre client"), view.signatures.map { it.roleLabel })
    val signature = view.signatures.single()
    assertEquals("Sandrine Eboa", signature.legalName)
    assertEquals(dateTime(DECIDED), signature.decidedAt)
    assertEquals(HASH, signature.hash)
    assertEquals(
        "https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-buyer.png",
        signature.qrCodeUrl,
    )
    assertEquals("https://sign.ndopify.com/verify/offers/8002/$HASH", signature.verifyUrl)
    assertEquals("Vérifier la signature de Sandrine Eboa (QR code)", signature.qrAlt)
}

@Test
fun `the signed signatures keep their server order`() {
    val second = OfferFixtures.SIGNATURE.copy(legalName = "Mme Ngo Bassong")
    val view = of(SIGNED_OFFER.copy(signatures = listOf(OfferFixtures.SIGNATURE, second)))

    assertEquals(listOf("Sandrine Eboa", "Mme Ngo Bassong"), view.signatures.map { it.legalName })
}

@Test
fun `a refused answer is not a signature block`() {
    val view = of(REFUSED_OFFER)

    assertTrue(view.signatures.isEmpty())
    assertNotNull(view.refusal)
}

@Test
fun `an unknown signature role gets a neutral label`() {
    val view = of(
        SIGNED_OFFER.copy(
            signatures = listOf(OfferFixtures.SIGNATURE.copy(role = OfferSignatureRole.UNKNOWN)),
        ),
    )

    assertEquals("Signataire", view.signatures.single().roleLabel)
}
```

Change the awaiting and refused tests' `assertNull(view.buyerSignature)` to
`assertTrue(view.signatures.isEmpty())`; add `import kotlin.test.assertNotNull` and
`import com.wutsi.ndopify.offer.dto.OfferSignatureRole` if the file does not import them.

- [ ] **Step 2: Run the view tests to verify they fail.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferViewsTest`
Expected: compilation failure on `view.signatures` / `roleLabel` / `qrAlt`.

- [ ] **Step 3: Write the failing template tests.** In `OfferTemplateTest`, replace `a signed offer shows the buyer's signature and its QR code` with assertions on the section, and add the other cases. Keep the old test's withdrawal-form assertion at the end of the signed test.

```kotlin
@Test
fun `a signed offer shows its signature in a Signature section, not in the panel`() {
    withOffer(OfferFixtures.SIGNED_OFFER)

    val page = render(get("/offers/8002"))

    val section = page.selectFirst("section[data-offer-signatures]")!!
    assertEquals("Signature", section.selectFirst("h2")?.text())
    assertTrue(section.previousElementSibling()!!.hasAttr("data-offer-sheet"))
    assertTrue(section.nextElementSibling()!!.hasAttr("data-offer-danger"))
    val block = section.selectFirst("article.signature")!!
    assertTrue(block.hasClass("card"))
    assertEquals("Votre client", block.selectFirst("h3")?.text())
    val link = block.selectFirst("a.signature-qr__code")!!
    assertEquals(OfferFixtures.SIGNATURE.verifyUrl, link.attr("href"))
    val img = link.selectFirst("img")!!
    assertEquals(OfferFixtures.SIGNATURE.qrCodeUrl, img.attr("src"))
    assertEquals("96", img.attr("width"))
    assertEquals("96", img.attr("height"))
    assertEquals("Vérifier la signature de Sandrine Eboa (QR code)", img.attr("alt"))
    assertNull(link.selectFirst(".signature-qr__label"))
    assertEquals(
        listOf("Sandrine Eboa", "Signée le " + dateTime(OfferFixtures.DECIDED), "Hash : ${OfferFixtures.HASH}"),
        block.select(".signature-qr__lines p").map { plain(it) },
    )
    val panel = page.selectFirst("[data-offer-panel]")!!
    assertNull(panel.selectFirst(".signature-qr"))
    assertNull(panel.selectFirst(".signature__name"))
    assertEquals(listOf("Envoyée au client"), rows(panel).map { it.first })
}

@Test
fun `each signed signature is one block, in server order`() {
    val second = OfferFixtures.SIGNATURE.copy(legalName = "Mme Ngo Bassong")
    withOffer(OfferFixtures.SIGNED_OFFER.copy(signatures = listOf(OfferFixtures.SIGNATURE, second)))

    val blocks = render(get("/offers/8002")).select("[data-offer-signatures] article.signature")

    assertEquals(2, blocks.size)
    assertEquals(
        listOf("Sandrine Eboa", "Mme Ngo Bassong"),
        blocks.map { plain(it.selectFirst(".signature__name")) },
    )
    assertEquals(
        listOf(
            "Vérifier la signature de Sandrine Eboa (QR code)",
            "Vérifier la signature de Mme Ngo Bassong (QR code)",
        ),
        blocks.map { it.selectFirst("img")?.attr("alt") },
    )
}

@Test
fun `an offer without a signed signature has no Signature section`() {
    listOf(
        OfferFixtures.AWAITING_OFFER,
        OfferFixtures.REFUSED_OFFER,
        OfferFixtures.EXPIRED_OFFER,
        OfferFixtures.WITHDRAWN_OFFER,
    ).forEach {
        withOffer(it)
        assertNull(render(get("/offers/8002")).selectFirst("[data-offer-signatures]"), it.status.name)
    }
}

@Test
fun `a signature without a QR renders its details and no link`() {
    withOffer(
        OfferFixtures.SIGNED_OFFER.copy(
            signatures = listOf(OfferFixtures.SIGNATURE.copy(qrCodeUrl = null, verifyUrl = null)),
        ),
    )

    val block = render(get("/offers/8002")).selectFirst("[data-offer-signatures] article.signature")!!

    assertNull(block.selectFirst("a.signature-qr__code"))
    assertNotNull(block.selectFirst(".signature-qr__lines"))
}
```

Add `assertNull(page.selectFirst("[data-offer-signatures]"))` to the draft test.

- [ ] **Step 4: Run the template tests to verify they fail.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`
Expected: FAIL — no `[data-offer-signatures]`, the buyer's row still in the panel.

- [ ] **Step 5: Change the view model.** In `OfferView.kt`, replace `buyerSignature: OfferSignatureView?` with `signatures: List<OfferSignatureView>` and give `OfferSignatureView` its role label and alt:

```kotlin
/** One signed answer as the offer page shows it: the signer's side, name, date, hash and QR links. */
data class OfferSignatureView(
    val roleLabel: String,
    val legalName: String,
    val decidedAt: String,
    val hash: String,
    /** The QR code's image; null when the server stored none. */
    val qrCodeUrl: String?,
    /** The public check page the QR code opens. */
    val verifyUrl: String?,
) {
    /** The QR link's accessible name: the action and the signer, so repeated blocks stay distinct. */
    val qrAlt: String get() = "Vérifier la signature de $legalName (QR code)"
}
```

In `OfferViews.kt`, map every signed answer instead of the last buyer one:

```kotlin
val signatures = offer.signatures
    .filter { it.decision == OfferSignatureDecision.SIGNED }
    .map {
        OfferSignatureView(
            roleLabel = signatureLabel(it.role),
            legalName = it.legalName,
            decidedAt = dateTime(it.decidedAt, formatter),
            hash = it.signatureHash.orEmpty(),
            qrCodeUrl = it.qrCodeUrl?.ifBlank { null },
            verifyUrl = it.verifyUrl?.ifBlank { null },
        )
    }
```

and pass `signatures = signatures`. Keep the refusal mapping as it is. Add:

```kotlin
// #516 adds OfferSignatureRole.OWNER and its label; today the buyer is the only role the server sends.
private fun signatureLabel(role: OfferSignatureRole): String = when (role) {
    OfferSignatureRole.BUYER -> "Votre client"
    else -> "Signataire"
}
```

Update the `OfferView` and `OfferViews` KDoc: the page shows its signed signatures, not one buyer row.

- [ ] **Step 6: Change the template and the CSS.** In `templates/offer/show.html`:
  - delete the `th:if="${offer.buyerSignature}"` `review__item` from the signed panel (the QR block and its details); keep the `Envoyée au client` row;
  - after the `offer-sheet` section and before the first danger-zone section, add:

```html
<section class="home-section offer-signatures" aria-labelledby="signatures-title"
         th:if="${!#lists.isEmpty(offer.signatures)}" data-offer-signatures>
    <h2 id="signatures-title">Signature</h2>
    <article class="signature card" th:each="sig : ${offer.signatures}">
        <h3 class="signature__title" th:text="${sig.roleLabel}">Votre client</h3>
        <div class="signature-qr">
            <a class="signature-qr__code" th:if="${sig.qrCodeUrl != null}"
               th:href="${sig.verifyUrl} ?: ${sig.qrCodeUrl}">
                <img th:src="${sig.qrCodeUrl}" width="96" height="96" th:alt="${sig.qrAlt}">
            </a>
            <div class="signature-qr__lines">
                <p class="signature__name" th:text="${sig.legalName}">Sandrine Eboa</p>
                <p th:text="|Signée le ${sig.decidedAt}|">Signée le 10 déc. 2026 à 09:14</p>
                <p>Hash&nbsp;: <span class="hash" th:text="${sig.hash}">7d06…</span></p>
            </div>
        </div>
    </article>
</section>
```

  - update the template's header comment: the state panel keeps its own dates; the *Signature* section follows the sheet.

In `src/main/assets/css/offers.css`, after the existing `.signature-qr` / `.hash` rules, add the approved rules:

```css
/* #543: the offer page's Signature section ... (the block is a deliberately denser card, DESIGN.md Cards) */
.offer-sheet + .offer-signatures {
    margin-top: var(--space-4);
    padding-top: var(--space-4);
    border-top: 1px solid var(--color-border);
}

.signature.card {
    padding: var(--space-3);
}

.signature + .signature {
    margin-top: var(--space-3);
}

.signature > * + * {
    margin-top: var(--space-3);
}

.signature__title {
    font-size: var(--step-h4);
}

.signature__name {
    font-weight: 600;
}

.signature .signature-qr__lines {
    font-size: var(--step-hint);
}

@media (max-width: 639.98px) {
    .signature .signature-qr {
        flex-direction: column;
    }

    .signature .signature-qr__lines {
        flex: none;
    }
}
```

- [ ] **Step 7: Run the focused tests.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferViewsTest,OfferTemplateTest`
Expected: PASS.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): show an offer's signatures in a Signature section" -m "Refs #543"
```

### Task 2: The standing prototype follows the approved pages

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-a.html` (A's signed states) and `assets/css/app.css`.
- Produces: the standing prototype's `[data-offer-signatures]` section, the `.signature` block and its `renderSignatures()` JS; the prototype README's #543 row.

- [ ] **Step 1: Add the section and the static sample.** In `v2/offer/show.html`, after the `home-section offer-sheet` section (line ~203) and before the `offer-ending data-offer-refusal` block, add a sample section copied from the approved `offer-a.html`:

```html
<section class="home-section offer-signatures" aria-labelledby="offer-signatures-title" data-offer-signatures>
    <h2 id="offer-signatures-title">Signature</h2>
    <div data-offer-signatures-list>
        <article class="signature card">
            <h3 class="signature__title">Votre client</h3>
            <div class="signature-qr">
                <a class="signature-qr__code" href="#">
                    <img src="../assets/images/qr-placeholder.svg" width="96" height="96"
                         alt="Vérifier la signature de Sandrine Eboa (QR code)">
                </a>
                <div class="signature-qr__lines">
                    <p class="signature__name">Sandrine Eboa</p>
                    <p>Signée le 1 décembre 2026 à 09:14</p>
                    <p>Hash&nbsp;: <span class="hash">7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd</span></p>
                </div>
            </div>
        </article>
    </div>
</section>
```

Remove the static `Accord de l'acheteur` row from `[data-offer-dates]`; keep the sent row. The standing prototype has no verify page, so the QR anchor uses `href="#"` as the current `signatureNode` does; do not create a new page.

- [ ] **Step 2: Render the signature from the record, not from the dates.** In `v2/assets/js/partner-central.js`:
  - replace `signatureNode()` with `signatureBlock(label)` returning an `article.signature.card` with the `h3.signature__title`, the `.signature-qr` box, the QR anchor (image alt `"Vérifier la signature de " + name + " (QR code)"`), and the `.signature-qr__lines` (name, `Signée le …`, `Hash : …`);
  - delete the `if (record.status === "BUYER_SIGNED") row("Signature de votre client", signatureNode());` line from `renderSentDates`;
  - add `renderSignatures()`: clear `[data-offer-signatures-list]`, append one block with label `"Votre client"` when `record.status === "BUYER_SIGNED"` (the only signed status this prototype has today), and set the section's `hidden` to `!list.firstChild`;
  - call `renderSignatures()` beside `renderDates()` in the state render (line ~5866).
  #516's owner block and B's page are not added here; the repeated list is the seam.

- [ ] **Step 3: Add the CSS.** In `v2/assets/css/offers.css`, add the same `#543` rules as Task 1's `.offer-signatures` / `.signature` block, using the existing tokens. The prototype's `.home-section` already carries the separator; do not duplicate it.

- [ ] **Step 4: Update the prototype README.** Add a `#543` row after the `#541` row: the signature leaves the panel for a *Signature* section after the sheet; the QR image alone is the link with the alt naming the signer; details at `--step-hint`; denser `--space-3` card; two columns/stacking; #516 adds the owner block and B's page.

- [ ] **Step 5: Open the prototype at the three widths.** Open `v2/offer/show.html` (default, signed) and `?status=BUYER_SIGNED` at 390, 768 and 1440 px (and 200 % zoom): the section follows the sheet, the panel has no signature row, the QR is 96 px and the hash wraps, no horizontal scroll. Open a draft state: no section. Check the console has no error.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/offer/show.html \
  modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css \
  modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
  modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "docs(npc): port the offer page signature section into the standing prototype" -m "Refs #543"
```

### Task 3: The design-system record, the module note and the verification

**Files:**
- Modify: `DESIGN.md`
- Modify: `modules/ndopify-partner-central/CLAUDE.md`

**Interfaces:**
- Consumes: Task 1's component hooks and the approved prototype's README anatomy.
- Produces: the *Signature block* component record and the module note the reviewer reads.

- [ ] **Step 1: Add the component to `DESIGN.md`.** Insert `### Signature block` after *Info lists (review)* and before *Cards*, with: the section `.home-section.offer-signatures` and its `h2` *Signature*; one `article.signature.card` per signer in server order with an `h3.signature__title`; the `.signature-qr` two columns (QR link left, details right); the `.signature-qr__code` anchor holding the 96 × 96 image alone with its `alt` naming the action and signer and no visible caption; the `.signature-qr__lines` at `--step-hint` (legal name at 600, *Signée le …*, `.hash` monospace); the denser `--space-3` card inset (DESIGN.md *Cards* allows it) and the stacking below 640 px; the tokens used; and the truth rule (the signature's record only, never the IP, browser, salt, contact or a verified-identity claim). Add one *Do's and Don'ts* line: repeat the block once per signer and give the QR link an accessible name naming the signer; do not copy a per-signer block or rely on the image alone.

- [ ] **Step 2: Update the module note.** In `modules/ndopify-partner-central/CLAUDE.md`, in the offer paragraph, add the signed state's *Signature* section: it follows *Conditions de l'offre* and precedes the danger zone; `OfferViews.signatures` carries one `OfferSignatureView` per signed answer (the buyer today; the owner with #516); the QR image alone links to the public check page with its `alt` naming the signer; the details are the legal name, the signing date and time and the hash; the panel keeps only its own dates. Keep the existing #514/#515 sentences that still hold.

- [ ] **Step 3: Run the full module verification.**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, `OfferViewsTest` / `OfferTemplateTest`, the whole module's tests, and the JaCoCo gate. The CSS is rebuilt by the frontend plugin; no MySQL is needed.

- [ ] **Step 4: Check the diff and the rendered page.** `git diff --stat` names only the files above; the template has one `[data-offer-signatures]` and no `buyerSignature`; the page rendered by `OfferTemplateTest` shows the section after the sheet and before the danger zone. Compare the signed page to the approved `offer-a.html` at 390 px and 1440 px; a deviation is named in the PR and shown to the approver.

- [ ] **Step 5: Commit.**

```bash
git add DESIGN.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(npc): document the offer page's signature block" -m "Refs #543"
```

## Definition of Done

- [ ] AC-1, AC-2: the section is after *Conditions de l'offre* / *Documents* and before the danger zone, only when a signed signature exists (Task 1).
- [ ] AC-3, AC-4: one labelled block per signed signature, in server order; the buyer today, the owner's seam ready for #516 (Task 1).
- [ ] AC-5, AC-6: the QR image alone is the link, its `alt` names the action and signer, no empty link, keyboard focus, headings in order (Task 1).
- [ ] AC-7: every state panel keeps only its own sentence, actions and dates (Task 1).
- [ ] AC-8, AC-9: 390 px / 200 % stacking, no horizontal scroll, works without JavaScript (Task 1, Task 2).
- [ ] AC-10: the same signature data and no verification/identity claim; no server, DTO or endpoint change (Task 1).
- [ ] AC-11, AC-12: `DESIGN.md` records the component, the offer page and the two PRD-001 prototypes follow it, and the standing prototype is ported from the approved pages (Task 2, Task 3).
- [ ] `mvn verify` passes; no production file outside the list is touched; #516's owner block and B's page remain its own work.
