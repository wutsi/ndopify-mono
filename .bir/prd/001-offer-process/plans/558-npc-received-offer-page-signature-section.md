# B's Received-Offer Signature Section — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** B's received-offer page shows the same *Signature* section as A's sent-offer page — one block per signed signature, labelled for B — and its dates list keeps only the offer's own dates.

**Architecture:** `ndopify-partner-central` only. `ReceivedOfferViews` builds one `OfferSignatureView` per signed signature with B's labels (*L'acheteur*, *Votre propriétaire*); `templates/offer/received.html` repeats the shipped block in a section after *Conditions de l'offre*; the standing prototype is ported from the approved `offer-b.html`; `DESIGN.md` records the reader-side labels. No server, DTO, controller, production script, `ndopify-web-core` or e-signature change.

**Tech Stack:** Kotlin, Thymeleaf 3, JUnit 5 with `kotlin.test` and jsoup, the existing esbuild CSS/JS bundle for the standing prototype.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/558 — its *Enrichment* section is the design artifact. The approved prototype is the baseline to port, never to redesign:

- `docs/prd/001-offer-process/prototype/offer-b.html` — B's *Signature* sections, buyer *L'acheteur*, owner *Votre propriétaire*;
- `docs/prd/001-offer-process/prototype/assets/css/app.css` — the `#543` `.offer-signatures` / `.signature` rules;
- `docs/prd/001-offer-process/prototype/README.md` — the `#543` anatomy and review decisions.

The story's original text and `UI: yes` / `Shared code: none` line stay as they are. `#516` and `#543` are merged and closed; they are prerequisites but not open `blockedBy` links.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only, plus the `DESIGN.md` record. `Shared code: none`: no `ndopify-dto`, `ndopify-server`, `ndopify-web-core` or `ndopify-esignature` change and no release. A's page (`templates/offer/show.html`) is not touched.
- **DS-1, DS-2, DS-5:** reuse the shipped `.home-section`, `.card`, `.signature.card`, `.signature-qr`, `.signature-qr__code`, `.signature-qr__lines`, `.hash` and `--step-*` tokens; no new hex, size, radius, spacing or CSS file. B's page ports the approved `offer-b.html`; a deviation is named in the PR and shown to the approver.
- **WEB-1, WEB-3, WEB-5, A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6, A11Y-8:** server-rendered, no script to reveal the section; one column at 390 px and 200 % zoom with no horizontal scroll; headings in order (`h2` *Signature*, `h3` signer label); the QR link is keyboard-operable with visible focus; the image's `alt` is the link's accessible name and names the signer; no colour-only cue. Dates go through `TenantFormatter`.
- **DRY-1, DRY-2, SOC-1, SOC-4:** the signer label and the QR `alt` are built once in the views, not in the template; the template repeats one block for every signed signature; B's labels are a different message for a different reader, not a reuse of A's strings.
- **TDD-2, TDD-3, TDD-7:** tests change first and assert the rendered DOM and the view model through their public surface; `kotlin.test` assertions, jsoup on the real Thymeleaf render, no new test library.
- **KISS-1, YAGNI-1, YAGNI-2, YAGNI-6:** no new controller, endpoint, flag, class family or dependency; the only view change is the signed-signature list the repeated block needs; the now-dead `buyerSignedAt` scalar is removed with the two signature scalars.
- **DOC-3:** `DESIGN.md` records B's labels in the same PR, and the view KDoc says what B's page shows; the module `CLAUDE.md` holds conventions only and is not edited for page behaviour.
- **PRIV-2, PRIV-7, PRIV-13, PRIV-19:** the block shows only the signature's record — legal name, date and time, hash, QR/verify URL; never the IP address, browser, salt, contact detail or identity document, and never a verified-identity claim. Fixtures stay synthetic.

## Review Focus

1. **The section's position and presence.** It must follow the *Conditions de l'offre* section (whose last group is *Documents*) and must still render in `buyer-signed` and `closed-by-acceptance`, where the sheet may be hidden. A section inside `[data-received-dates]`, or one tied to the sheet's `th:if`, is the regression. Pinned by Task 1's template tests.
2. **Two signatures must not become one.** The view maps every signed signature in server order, not the last buyer one; the template iterates the list; B's labels are not A's. Pinned by Task 1's view and template tests.
3. **The dates list loses its own dates, or keeps a signature.** Removing the buyer's row must keep *Transmise au propriétaire*, the owner's decision (date only), the refusal and the close; no `.signature-qr`, `.signature__name`, hash or *Signature de l'acheteur* remains there. Pinned by Task 1's template tests.
4. **The QR link is unnamed or duplicated.** A null QR must render no empty anchor; the `alt` must name the action and the signer so two blocks have distinct accessible names; no visible caption or visually hidden duplicate. Pinned by Task 1's alt and no-QR tests.
5. **The standing prototype diverges or is re-designed.** It is script-driven and not served; the port must render the section in the same place with the same labels, remove the buyer's row from the dates, and add the owner block only once the owner signed. Pinned by Task 2's manual state/width checks and the README row.
6. **Signature evidence leaks.** The view maps only the fields the page already showed; no `ipAddress`, `userAgent` or `salt` appears in the model, template or test fixtures. Pinned by Task 1's view and template assertions.

---

### Task 1: The B view and the production page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: `Offer.signatures: List<OfferSignature>` (`role`, `decision`, `legalName`, `decidedAt`, `signatureHash`, `qrCodeUrl`, `verifyUrl`); `OfferSignatureView(roleLabel, legalName, decidedAt, hash, qrCodeUrl, verifyUrl)` with `qrAlt`; `OfferViews.dateTime`, `OfferViews.signatureView`.
- Produces: `OfferViews.signatureView(signature, formatter, sale = false, roleLabel = signatureLabel(signature.role, sale))`; `ReceivedOfferView.signatures: List<OfferSignatureView>` replacing `buyerSignature` / `ownerSignature`; `ReceivedOfferView` keeps `buyerApprovedAt` / `ownerApprovedAt` and drops `buyerSignedAt`; the template hooks `[data-received-signatures]`, `article.signature`, `h3.signature__title`.

- [ ] **Step 1: Write the failing view tests.**

In `ReceivedOfferViewsTest`, change the existing `the B page shows the buyer's signature, the full terms and the documents` assertions from `view.buyerSignature` to the list:

```kotlin
assertEquals(1, view.signatures.size)
val signature = view.signatures.single()
assertEquals("L'acheteur", signature.roleLabel)
assertEquals(SIGNATURE.legalName, signature.legalName)
assertEquals(SIGNATURE.signatureHash, signature.hash)
```

Add these tests to the same class:

```kotlin
@Test
fun `the owner's signature is a second block with B's label`() {
    val view = view(ownerApproved)

    assertEquals(listOf("L'acheteur", "Votre propriétaire"), view.signatures.map { it.roleLabel })
    assertEquals(listOf("Sandrine Eboa", "Rodrigue Essomba"), view.signatures.map { it.legalName })
    assertEquals(SIGNATURE.signatureHash, view.signatures.first().hash)
    assertEquals(OfferFixtures.OWNER_SIGNATURE.signatureHash, view.signatures.last().hash)
    assertEquals(
        "Vérifier la signature de Rodrigue Essomba (QR code)",
        view.signatures.last().qrAlt,
    )
}

@Test
fun `the buyer's refusal is not an owner signature block`() {
    val view = view(ownerRefused)

    assertEquals(listOf("L'acheteur"), view.signatures.map { it.roleLabel })
    assertEquals("Conditions", view.ownerRefusal?.reasonLabel)
}

@Test
fun `an offer without a signed signature has no signature block`() {
    val view = view(withAgent.copy(signatures = emptyList()))

    assertTrue(view.signatures.isEmpty())
}

@Test
fun `a sale keeps B's labels`() {
    val view = ReceivedOfferViews.of(
        withAgent.copy(
            listingType = com.wutsi.ndopify.listing.dto.ListingType.SALE,
            signatures = listOf(SIGNATURE, OfferFixtures.OWNER_SIGNATURE),
        ),
        203,
        com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE,
        LOCATIONS,
        FORMATTER,
        true,
    )

    assertEquals(listOf("L'acheteur", "Votre propriétaire"), view.signatures.map { it.roleLabel })
}
```

Change the `ownerApproved` fixture in the same test class to carry the shipped owner signature:

```kotlin
private val ownerApproved = withAgent.copy(
    status = OfferStatus.OWNER_APPROVED,
    transmittedAt = OfferFixtures.DECIDED,
    signatures = listOf(SIGNATURE, OfferFixtures.OWNER_SIGNATURE),
)
```

- [ ] **Step 2: Run the view tests to verify they fail.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferViewsTest`

Expected: compilation failure on `view.signatures` / `signatures.last()`.

- [ ] **Step 3: Change `OfferViews.signatureView` to take the reader's label.**

In `OfferViews.kt`, replace the existing `signatureView` with:

```kotlin
/**
 * One signed answer as a page shows it. [roleLabel] names the signer's side for the page's reader: it defaults to
 * A's labels (*Votre client* for the buyer, *Le propriétaire* / *Le vendeur* on a sale for the owner). B passes its
 * own (*L'acheteur* / *Votre propriétaire*), so the same block repeats on both pages.
 */
internal fun signatureView(
    signature: com.wutsi.ndopify.offer.dto.OfferSignature,
    formatter: TenantFormatter,
    sale: Boolean = false,
    roleLabel: String = signatureLabel(signature.role, sale),
) = OfferSignatureView(
    roleLabel = roleLabel,
    legalName = signature.legalName,
    decidedAt = dateTime(signature.decidedAt, formatter),
    hash = signature.signatureHash.orEmpty(),
    qrCodeUrl = signature.qrCodeUrl?.ifBlank { null },
    verifyUrl = signature.verifyUrl?.ifBlank { null },
)
```

Keep `private fun signatureLabel(role: OfferSignatureRole, sale: Boolean)` and its A wording unchanged. A's existing calls (`signatureView(it, formatter, sale)` and `signatureView(ownerSignature, formatter)`) keep compiling.

- [ ] **Step 4: Change the B view.**

In `ReceivedOfferView.kt`, replace the three scalar fields with one list and update the KDoc:

```kotlin
/**
 * The signed answers as B's page shows them: one block per signature ndopify-server returned, in its order, with
 * B's labels (*L'acheteur*, *Votre propriétaire*). The dates list keeps only the offer's own dates.
 */
val signatures: List<OfferSignatureView>,
```

Keep `buyerApprovedAt` and `ownerApprovedAt`; delete `buyerSignedAt`, `buyerSignature` and `ownerSignature` (and their KDoc lines).

In `ReceivedOfferViews.kt`, replace the scalar mapping:

```kotlin
signatures = offer.signatures
    .filter { it.decision == OfferSignatureDecision.SIGNED }
    .map { OfferViews.signatureView(it, formatter, roleLabel = signatureLabel(it.role)) },
buyerApprovedAt = buyerSignature?.let { formatter.date(it.decidedAt) },
transmittedAt = offer.transmittedAt?.let { OfferViews.dateTime(it, formatter) },
ownerApprovedAt = ownerSignature?.let { formatter.date(it.decidedAt) },
```

Keep the local `buyerSignature` / `ownerSignature` lookups for `buyerApprovedAt` and `ownerApprovedAt`. Add the B label function and update the KDoc:

```kotlin
/** B's labels: the reader is the listing's agent, so the buyer is *L'acheteur* and the owner *Votre propriétaire*. */
private fun signatureLabel(role: OfferSignatureRole): String = when (role) {
    OfferSignatureRole.BUYER -> "L'acheteur"
    OfferSignatureRole.OWNER -> "Votre propriétaire"
    else -> "Signataire"
}
```

The KDoc of `of` now says the page shows one signature block per signed answer, labelled for B, and the dates keep the handoff, the owner's decision, the refusal and the close.

- [ ] **Step 5: Run the view tests to verify they pass.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferViewsTest`

Expected: PASS.

- [ ] **Step 6: Write the failing template tests.**

In `ReceivedOfferTemplateTest`, replace `the buyer signature is shown with its QR code` with:

```kotlin
@Test
fun `the Signature section follows the sheet and the dates list keeps no signature`() {
    val page = render(get("/mandates/203/offers-received/8002"))

    val section = page.selectFirst("section[data-received-signatures]")!!
    assertEquals("Signature", section.selectFirst("h2")?.text())
    assertTrue(section.previousElementSibling()!!.hasAttr("data-received-sheet"))
    val block = section.selectFirst("article.signature")!!
    assertTrue(block.hasClass("card"))
    assertEquals("L'acheteur", block.selectFirst("h3")?.text())
    val link = block.selectFirst("a.signature-qr__code")!!
    assertEquals(OfferFixtures.SIGNATURE.verifyUrl, link.attr("href"))
    val img = link.selectFirst("img")!!
    assertEquals(OfferFixtures.SIGNATURE.qrCodeUrl, img.attr("src"))
    assertEquals("96", img.attr("width"))
    assertEquals("96", img.attr("height"))
    assertEquals("Vérifier la signature de Sandrine Eboa (QR code)", img.attr("alt"))
    assertNull(link.selectFirst(".signature-qr__label"))
    assertEquals(
        listOf(
            "Sandrine Eboa",
            "Signée le " + OfferViews.dateTime(OfferFixtures.DECIDED, TenantFixtures.FORMATTER),
            "Hash : ${OfferFixtures.HASH}",
        ),
        block.select(".signature-qr__lines p").map { plain(it) },
    )

    val dates = page.selectFirst("[data-received-dates]")!!
    assertNull(dates.selectFirst(".signature-qr"))
    assertNull(dates.selectFirst(".signature__name"))
    assertFalse(dates.text().contains("Signature de l'acheteur"))
}
```

Add the owner fixture and the other cases:

```kotlin
private val ownerSignature = OfferFixtures.OWNER_SIGNATURE.copy(
    qrCodeUrl = "https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-owner.png",
    verifyUrl = "https://sign.ndopify.com/verify/offers/8002/${OfferFixtures.HASH}",
)

@Test
fun `each signed signature is one block, in server order`() {
    doReturn(
        withAgent.copy(
            status = OfferStatus.OWNER_APPROVED,
            transmittedAt = OfferFixtures.DECIDED,
            signatures = listOf(OfferFixtures.SIGNATURE, ownerSignature),
        ),
    ).whenever(offerClient).get(8002)

    val page = render(get("/mandates/203/offers-received/8002"))
    val blocks = page.select("[data-received-signatures] article.signature")

    assertEquals(listOf("L'acheteur", "Votre propriétaire"), blocks.map { plain(it.selectFirst("h3")) })
    assertEquals(
        listOf("Sandrine Eboa", "Rodrigue Essomba"),
        blocks.map { plain(it.selectFirst(".signature__name")) },
    )
    assertEquals(
        listOf(
            "Vérifier la signature de Sandrine Eboa (QR code)",
            "Vérifier la signature de Rodrigue Essomba (QR code)",
        ),
        blocks.map { it.selectFirst("img")?.attr("alt") },
    )
    assertTrue(plain(page.selectFirst("[data-received-dates]"))!!.contains("Accord du propriétaire"))
}

@Test
fun `an offer without a signed signature has no Signature section`() {
    doReturn(withAgent.copy(signatures = emptyList())).whenever(offerClient).get(8002)

    val page = render(get("/mandates/203/offers-received/8002"))

    assertNull(page.selectFirst("[data-received-signatures]"))
    assertNull(page.selectFirst(".signature-qr"))
    assertFalse(page.text().contains("Signature de l'acheteur"))
}

@Test
fun `the closed-by-acceptance keeps the buyer block without a sheet`() {
    doReturn(
        withAgent.copy(
            status = OfferStatus.CLOSED_BY_ACCEPTANCE,
            transmittedAt = OfferFixtures.DECIDED,
            closedAt = OfferFixtures.DECIDED,
            closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
        ),
    ).whenever(offerClient).get(8002)

    val page = render(get("/mandates/203/offers-received/8002"))

    assertNull(page.selectFirst("[data-received-sheet]"))
    assertEquals("L'acheteur", page.selectFirst("[data-received-signatures] article.signature h3")?.text())
}

@Test
fun `a signature without a QR renders its details and no link`() {
    doReturn(
        withAgent.copy(
            signatures = listOf(OfferFixtures.SIGNATURE.copy(qrCodeUrl = null, verifyUrl = null)),
        ),
    ).whenever(offerClient).get(8002)

    val block = render(get("/mandates/203/offers-received/8002"))
        .selectFirst("[data-received-signatures] article.signature")!!

    assertNull(block.selectFirst("a.signature-qr__code"))
    assertNotNull(block.selectFirst(".signature-qr__lines"))
}
```

Add `import kotlin.test.assertNotNull` if it is missing. In the existing `the owner's relayed refusal names the reason and the Precisions` test, add `assertEquals(1, page.select("[data-received-signatures] article.signature").size)`. In the existing `the owner's acceptance links the listing under offer` test, add the two labels:

```kotlin
assertEquals(
    listOf("L'acheteur", "Votre propriétaire"),
    page.select("[data-received-signatures] article.signature h3").map { it.text() },
)
```

- [ ] **Step 7: Run the template tests to verify they fail.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest`

Expected: FAIL — no `[data-received-signatures]`, the buyer's row still in `[data-received-dates]`, the view has no `signatures`.

- [ ] **Step 8: Change the production template.**

In `templates/offer/received.html`:

1. In `[data-received-dates]`, delete the buyer's `review__item` (`th:if="${received.buyerSignature}"` with its `.signature-qr`), and change the owner's row to the date only:

```html
<div class="review__item" th:if="${received.ownerApprovedAt}">
    <dt class="review__term">Accord du propriétaire</dt>
    <dd class="review__value" th:text="${received.ownerApprovedAt}">13 déc. 2026</dd>
</div>
```

Keep *Transmise au propriétaire*, the refusal and its *Précisions*, *Fermée le* and *Motif* exactly as they are. Update the comment above the `<dl>` to "The offer's own dates…; the signed answers are in the Signature section."

2. After the `</section>` that closes the `offer-sheet` (and before the `</div>` that closes `[data-received]`), add:

```html
<!--/* #558: the signed answers, after the sheet and its Documents, one block per signer in the server's order.
    B reads *L'acheteur* for the buyer and *Votre propriétaire* for the owner; the QR image alone is the link,
    its alt names the signer. The dates list above keeps only the offer's own dates. */-->
<section class="home-section offer-signatures" aria-labelledby="received-signatures-title"
         th:if="${!#lists.isEmpty(received.signatures)}" data-received-signatures>
    <h2 id="received-signatures-title">Signature</h2>
    <article class="signature card" th:each="sig : ${received.signatures}">
        <h3 class="signature__title" th:text="${sig.roleLabel}">L'acheteur</h3>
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

3. Update the template's header comment: the page shows one *Signature* block per signed answer, after the sheet, and the dates keep only the offer's own dates.

- [ ] **Step 9: Run the focused tests.**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferViewsTest,ReceivedOfferTemplateTest`

Expected: PASS.

- [ ] **Step 10: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): show the received offer's signatures in a Signature section" -m "Refs #558"
```

### Task 2: The standing prototype takes the section

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-b.html`; the shipped `.offer-signatures` / `.signature` CSS already in `src/main/html/v2/assets/css/offers.css`.
- Produces: the standing prototype's `[data-received-signatures]` section, its `[data-received-signatures-list]`, and `signatureBlock(label, name, at, hash)` / `renderSignatures()` inside `initReceivedOffer`.

- [ ] **Step 1: Add the section and remove the static buyer row from the sheet's dates.**

In `v2/offer/received.html`:

- delete the only static `[data-received-dates]` item, the *Signature de l'acheteur* row (the JS fills the dates);
- after the `</section>` that closes the `offer-sheet`, add the static sample:

```html
<section class="home-section offer-signatures" aria-labelledby="received-signatures-title"
         data-received-signatures>
    <h2 id="received-signatures-title">Signature</h2>
    <div data-received-signatures-list>
        <article class="signature card">
            <h3 class="signature__title">L'acheteur</h3>
            <div class="signature-qr">
                <a class="signature-qr__code" href="#">
                    <img src="../assets/images/qr-placeholder.svg" width="96" height="96"
                         alt="Vérifier la signature de Ariane Tchouta (QR code)">
                </a>
                <div class="signature-qr__lines">
                    <p class="signature__name">Ariane Tchouta</p>
                    <p>Signée le 10 déc. 2026 à 09:14</p>
                    <p>Hash&nbsp;: <span class="hash">7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd</span></p>
                </div>
            </div>
        </article>
    </div>
</section>
```

- update the file's header comment: B's page now reads the same *Signature* section as A's, and its dates list keeps only the offer's own dates.

- [ ] **Step 2: Render the blocks from the record, not from the dates.**

In `v2/assets/js/partner-central.js`, inside `initReceivedOffer`:

1. After `var record = offerRecord(id);`, add:

```js
var signatureSection = $("[data-received-signatures]");
var signatureList = $("[data-received-signatures-list]");
```

2. Replace `signatureNode()` with a labelled block builder and renderer (keep the buyer's sample data; the owner's is the approved prototype's sample):

```js
var OWNER_NAME = "Mme Ngo Bassong";
var OWNER_HASH = "3f9c2e7a1b4d8f60c5e9a2d7b1f84c0e6a3d9f2b7c1e5a8d4f0b6c3e9a2d7f51";

function signatureBlock(label, name, at, hash) {
    var block = document.createElement("article");
    block.className = "signature card";
    var title = document.createElement("h3");
    title.className = "signature__title";
    title.textContent = label;
    block.appendChild(title);
    var box = document.createElement("div");
    box.className = "signature-qr";
    var code = document.createElement("a");
    code.className = "signature-qr__code";
    code.href = "#";
    var img = document.createElement("img");
    img.src = "../assets/images/qr-placeholder.svg";
    img.width = 96;
    img.height = 96;
    img.alt = "Vérifier la signature de " + name + " (QR code)";
    code.appendChild(img);
    box.appendChild(code);
    var lines = document.createElement("div");
    lines.className = "signature-qr__lines";
    lines.appendChild(paragraph(name, "signature__name"));
    lines.appendChild(paragraph("Signée le " + dateTime(at)));
    var hashLine = document.createElement("p");
    hashLine.appendChild(document.createTextNode("Hash\u00A0: "));
    var value = document.createElement("span");
    value.className = "hash";
    value.textContent = hash;
    hashLine.appendChild(value);
    lines.appendChild(hashLine);
    box.appendChild(lines);
    block.appendChild(box);
    return block;
}

function renderSignatures() {
    signatureList.textContent = "";
    signatureList.appendChild(signatureBlock(
        "L'acheteur",
        record.legalName || record.buyerName,
        record.decidedAt || record.buyerApprovedAt,
        record.signatureHash || HASH,
    ));
    if (record.status === "OWNER_APPROVED") {
        signatureList.appendChild(signatureBlock(
            "Votre propriétaire",
            OWNER_NAME,
            record.ownerApprovedAt || record.answeredAt,
            OWNER_HASH,
        ));
    }
    signatureSection.hidden = !signatureList.firstChild;
}
```

3. In the dates renderer, delete `row("Signature de l'acheteur", signatureNode());` and delete `signatureNode()` entirely. Keep the transmitted, owner decision, refusal and close rows.

4. Add an optional class to `paragraph`:

```js
function paragraph(text, className) {
    var p = document.createElement("p");
    if (className) p.className = className;
    p.textContent = text;
    return p;
}
```

5. Call `renderSignatures()` beside the dates render, after `dates.hidden = !dates.children.length;`.

- [ ] **Step 3: Record the port in the prototype README.**

Add a `#558` row after the `#543` row of `src/main/html/v2/README.md`: B's `offer/received.html` takes the same *Signature* section as A's page, after *Conditions de l'offre*; one block per signed signature (buyer *L'acheteur*, owner *Votre propriétaire* once approved), the QR image alone with its alt naming the signer; the dates list keeps only the offer's own dates. It is the port of the already approved `offer-b.html`; no new design.

- [ ] **Step 4: Open the prototype at the three widths and every state.**

Open `v2/offer/received.html?state=to-send`, `with-owner`, `approved`, `refused`, `closed-by-acceptance`, `forward-error`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`, `closed`, and `?id=8010` at 390, 768 and 1440 px (and 200 % zoom). Check: the section follows the sheet, the approved/closed states show two blocks in order, the refused state shows one, the dates list has no signature row and keeps its own dates, the hash wraps, no horizontal scroll and no console error. The prototype is never served.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/offer/received.html \
  modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
  modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "docs(npc): port the received offer signature section into the standing prototype" -m "Refs #558"
```

### Task 3: The design record and the verification

**Files:**
- Modify: `DESIGN.md`

**Interfaces:**
- Consumes: Task 1's `ReceivedOfferView.signatures` and its B labels; Task 2's standing prototype.
- Produces: the *Signature block* record's reader-side wording, which the reviewer reads.

- [ ] **Step 1: Record B's labels in `DESIGN.md`.**

In the *Signature block* section, replace the *Anatomy* bullet with:

```markdown
- **Anatomy:** the section is `.home-section.offer-signatures`, `aria-labelledby` its `h2` *Signature*; one
  `article.signature.card` per signed answer, in the server's order, with an `h3.signature__title` naming the
  signer's side as the reader sees it: on the search mandate's agent's page (A), *Votre client* for the buyer and
  *Le propriétaire* (*Le vendeur* on a sale) for the owner; on the listing mandate's agent's page (B), *L'acheteur*
  and *Votre propriétaire*. The label and the QR `alt` are built once by the view, never hard-coded in the template.
```

- [ ] **Step 2: Run the full module verification.**

Run: `cd modules/ndopify-partner-central && mvn verify`

Expected: PASS — ktlint, the whole module's tests and the JaCoCo gate. The CSS/JS bundle is built by the frontend plugin; no MySQL is needed.

- [ ] **Step 3: Check the diff and the rendered page.**

Run: `git diff --stat` and `git diff --name-only`.

Expected: only the files named in Tasks 1–3. The production template has one `[data-received-signatures]` and no `buyerSignature` / `ownerSignature`; the rendered page shows the section after the sheet and the dates list without the buyer's row. Compare it with the approved `offer-b.html` at 390 px and 1440 px; a deviation is named in the PR and shown to the approver.

- [ ] **Step 4: Commit.**

```bash
git add DESIGN.md
git commit -m "docs(npc): record the signature block's reader-side labels" -m "Refs #558"
```

## Definition of Done

- [ ] AC-1, AC-2: the section is after *Conditions de l'offre* / *Documents*, only when a signed signature exists, and still renders when the sheet is hidden (Task 1).
- [ ] AC-3, AC-4, AC-5, AC-6: one labelled block per signed signature, in server order, buyer *L'acheteur*, owner *Votre propriétaire* on approval, buyer only on refusal; the QR/legal name/date/hash are the same proof as A's (Task 1).
- [ ] AC-7, AC-8: `[data-received-dates]` keeps only the offer's own dates; the signature date/time lives in its block (Task 1).
- [ ] AC-9, AC-10, AC-11: the QR image alone is the link with the signer's alt; headings, keyboard focus and no colour-only; 390 px / 200 % stacking and no-JavaScript rendering (Task 1).
- [ ] AC-12: the same signature data and no verification/identity claim; no server, DTO or endpoint change (Task 1).
- [ ] AC-13: the standing prototype shows the same section, ported from the approved `offer-b.html` (Task 2).
- [ ] AC-14: `DESIGN.md` records the reader-side labels; the PRD prototype is unchanged (Task 3).
- [ ] `mvn verify` passes; no production file outside the list is touched; no release is needed.
