# Final Offer PDF: Parties, Property and Signature QRs — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The final offer PDF names both parties with their e-mail addresses, prints a *Propriété* section (listing number, title, address with landmark, asking price, published conditions), and a *Signatures* section that prints each signature's QR code.

**Architecture:** `ndopify-server` only. `OfferFinalPdfLabels` builds the new view — parties, property rows, and a QR data URI per signature from `OfferMapper.verifyUrl` + `QrCodes.png` — and `OfferFinalPdfRenderer` prints `resources/offer/final.html` + `final.css`. The service, storage, recording, e-mail, catch-up job and DTOs are untouched.

**Tech Stack:** Kotlin 2 / Spring Boot, Mustache, Flying Saucer (`xhtmlrenderer`) + OpenPDF, the platform `QrCodes` (ZXing), PDFBox (tests), `kotlin.test`, Mockito-Kotlin. Run from `modules/ndopify-server`.

**Spec:** story [#562](https://github.com/wutsi/ndopify-mono/issues/562) — its enriched body is the design document (context, product decision, decisions, AC-1..AC-9). **UI: no**, **Shared code: none**: a server-rendered PDF, no page, no `ndopify-dto` change, no migration, no e-mail change. PRD-001's final-PDF annex (`docs/prd/001-offer-process/prototype/offer-pdf.html`) is the style reference; it does not draw this delta, and the plan specifies it, as #521 did for its sale and relayed-refusal deviations.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 | Task 1 `the parties are named with their e-mails`; Task 2 `the approved copy prints the parties, property, terms and both QR codes` |
| AC-2 | Task 1 `the property section`, `the property section falls back to the type and omits what is not set`; Task 2 `the approved copy …`, `a sale's copy prints the asking price and the offer's price` |
| AC-3 | Task 2 `the approved copy …` (asserts `Signatures`, not `Signatures et preuves`) |
| AC-4 | Task 1 `the buyer's and the owner's approvals carry a QR code`, `a refusal carries no QR code`; Task 2 `the QR codes are embedded and nothing is fetched` |
| AC-5 | Task 1 `a relayed refusal names the owner but prints no QR and names no agent`; Task 2 `a relayed refusal names the owner and prints no owner QR nor agent name` |
| AC-6 | Task 1 `a relayed refusal …`; Task 2 `the parties' e-mails print and no other contact or evidence does` |
| AC-7 | Task 1 uses `TenantFormatter`; Task 2 keeps the existing A4 / embedded-fonts page (`PdfRenderer`) |
| AC-8 | Unchanged: `OfferFinalPdfServiceTest` (`the same PDF for both`) |
| AC-9 | Global Constraints (scope) |

## Global Constraints

- **Modules:** `modules/ndopify-server` only. No `ndopify-dto`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`, `ndopify-web-core`, `DESIGN.md`, root `pom.xml`, migration or version change.
- **SOC-1, SOC-2, SOC-4.** The labels build the French view; the renderer renders it; the template holds fixed copy only; the service keeps generating/storing/recording/e-mailing one PDF.
- **DRY-1, DRY-4, DRY-5.** Every amount and date goes through `TenantFormatter`; the asking price and property type through `MandateMailLabels.price` / `propertyType`; the document labels through `MandateDocumentLabels`; the verify URL through `OfferMapper.verifyUrl`; the QR PNG through `QrCodes.png`.
- **KISS-1, KISS-5.** Extend the existing view/template; no new bean, endpoint, dependency, outbox, queue or retry.
- **TDD-1, TDD-2, TDD-3.** A failing test precedes each behaviour; assertions are `kotlin.test` (`assertEquals`, `assertTrue`, `assertNull`, `assertFalse`) through the view and the rendered PDF's text; mocks are `mockito-kotlin`.
- **YAGNI-1, YAGNI-2.** Add only the fields the three sections need; no DTO, no schema, no e-mail, no page, no download link, no speculative configuration.
- **DOC-2, DOC-3.** Update the `OfferFinalPdfView` / `OfferFinalPdfLabels` KDocs that state the old role-only rule, and the `OfferFinalMailet` KDoc's “never the owner's identity” sentence to say it is the e-mail body; no feature behaviour in `CLAUDE.md`.
- **BIND-1.** Reuse `PdfRenderer`, `QrCodes`, `OfferMapper.verifyUrl`, `TenantFormatter`, `MandateMailLabels`; invent no renderer, formatter or label holder.
- **PRIV-1, PRIV-2, PRIV-6, PRIV-13, PRIV-19, PRIV-22, PRIV-23.** The product decision names the two parties (name + e-mail only) from the offer onward; no phone, postal address, identity document, agent identity, IP, user agent or salt; the two parties are the document's recipients/subjects; no personal data in a log or the e-mail subject; fixtures synthetic; the story records the superseded PRD text; no verified-identity claim.
- **SEC-2, SEC-4, SEC-5.** Mustache escapes every interpolated value; no path, URL, IP, user agent or salt in the document.
- **OPS-1, OPS-10.** The QR is generated at render time and embedded as a data URI: the PDF fetches nothing, and the generation stays idempotent (the service is unchanged).
- **API-3, DATA-3, TEN-2.** No wire contract or schema change; the listing and signatures read are the offer's own tenant.
- **DS-5 (not applicable as an approved prototype).** No approved prototype covers this delta (`UI: no`); PRD-001's final-PDF annex is the style reference, and the deviations are named here — parties with e-mails, *Propriété*, *Signatures* with QR, the tenant's name instead of its logo.
- **Exact copy.** Sections: `Parties`, `Propriété`, `Conditions de l'offre`, `Documents`, `Signatures`. Party labels: `Acheteur`, `Propriétaire`. Property labels: `Annonce` (`n° {id}`), `Titre`, `Adresse`, `Loyer demandé` / `Prix demandé`, `Avance`, `Caution`, `Durée du bail`, `Disponible le`. Address: `{quartier}, {ville}` then ` — près de {repère}` when set. QR image: 96 × 96, `alt="QR code de vérification"`.

## Review Focus

1. **The *Propriété* section printing the offer's terms as the property's** — the asking price (`listing.price`) and the agreed price (`offer.price`) are different amounts, and the labels must keep them apart (`Loyer demandé` vs `Loyer mensuel`; `Prix demandé` vs `Prix`).
2. **More personal data than the product decision allows** — only the two parties' names and e-mails are added; a phone, a postal address, the listing agent, an IP address, a user agent or a salt must never print.
3. **A relayed refusal printed as a signature** — no owner QR or fingerprint, no agent name, the owner still named in *Parties*.
4. **The QR fetched instead of generated** — the stored `qrCodeUrl` is a storage URL; the QR must be a data URI built from `OfferMapper.verifyUrl` during rendering, and the PDF must make no network request.
5. **A missing property field printing an empty row** — a blank title, an unknown neighbourhood/city, an unset landmark or an unset condition must omit its row, not print `Titre :` with nothing after it.
6. **The existing anonymity tests weakened rather than inverted** — the owner-role-only and no-contact assertions are replaced by the new product decision, while the no-IP/user-agent/salt/agent assertions stay.

---

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt` — the display model: parties, property rows, signature QR data URI.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt` — builds the parties, property rows and QR data URIs in French.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRenderer.kt` — unchanged: renders the view with `/offer/final.html` + `/offer/final.css`.
- `modules/ndopify-server/src/main/resources/offer/final.html`, `final.css` — the parties, *Propriété*, *Signatures* markup and the QR image.
- Tests: `OfferFinalPdfLabelsTest.kt`, `OfferFinalPdfRendererTest.kt`.
- No change: `OfferFinalPdfService.kt`, `OfferFinalPdfRecordService.kt`, `OfferFinalPdfEventListener.kt`, `OfferJobs.kt`, `OfferFinalMailet.kt` (KDoc only), `final.mjml`, migrations, DTOs.

---

### Task 1: Extend the final PDF's view and labels

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt`
- Modify (KDoc only): `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt`

**Interfaces:**
- Consumes: `OfferEntity` (id, listing, terms), `ListingEntity` (`id`, `title`, `cityId`, `neighborhoodId`, `landmark`, `price`, `currencyCode`, `pricePeriodicityType`, `advanceRent`, `securityDeposit`, `effectiveLeaseTerm()`, `availableFrom`), `OfferSignatureEntity` (`legalName`, `legalEmail`, `signatureHash`, `decision`, `relayed`, `relayedByName`), `TenantEntity.eSignaturePortalUrl`, `TenantFormatter`, `MandateMailLabels.price`/`propertyType`, `OfferMapper.verifyUrl`, `QrCodes.png`.
- Produces:
  ```kotlin
  data class OfferFinalPdfParty(val label: String, val name: String, val email: String)

  data class OfferFinalPdfView(
      val tenantName: String,
      val title: String,
      val documentDate: String,
      val offerNumber: String,
      val listingType: String,
      val parties: List<OfferFinalPdfParty>,
      val property: List<OfferFinalPdfRow>,
      val terms: List<OfferFinalPdfRow>,
      val documents: List<OfferFinalPdfDocument>,
      val hasDocuments: Boolean,
      val buyerSignature: OfferFinalPdfSignature,
      val ownerSignature: OfferFinalPdfSignature,
      val disclaimer: String,
      val documentsNote: String,
  )

  data class OfferFinalPdfSignature(
      /* ... existing fields ... */
      val qrCodeDataUri: String?,
  )

  class OfferFinalPdfLabels(
      private val locationService: LocationService,
      private val mapper: OfferMapper,
  ) {
      fun view(offer: OfferEntity, listing: ListingEntity, buyer: OfferSignatureEntity,
               owner: OfferSignatureEntity, tenant: TenantEntity,
               documents: List<OfferDocument>): OfferFinalPdfView
  }
  ```
  Remove `propertyLine`, `buyerName` and `ownerRole` from `OfferFinalPdfView`; the property summary is the `property` rows.

- [ ] **Step 1: Write the failing label tests**

In `OfferFinalPdfLabelsTest`, give the tenant `eSignaturePortalUrl = "https://esign.test"`, build the labels as
`OfferFinalPdfLabels(locationService, OfferMapper(mock(), Clock.systemUTC()))`, and give the listing the published
fields (`price = 250000`, `currencyCode = "XAF"`, `pricePeriodicityType = MONTHLY`, `advanceRent = 4`,
`securityDeposit = 3`, `leaseTerm = 24`, `availableFrom = LocalDate.parse("2027-01-15")`,
`landmark = "Derrière la pharmacie"`). Add:

```kotlin
@Test
fun `the parties are named with their e-mails`() {
    assertEquals(
        listOf(
            OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com"),
            OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com"),
        ),
        view().parties,
    )
}

@Test
fun `the property section`() {
    doReturn(LocationEntity(id = 2370001L, name = "Douala")).whenever(locationService).findByIdOrNull(2370001L)
    doReturn(LocationEntity(id = 42L, name = "Bonapriso")).whenever(locationService).findByIdOrNull(42L)

    val rows = view().property.associate { it.label to it.value }

    assertEquals("n° 101", rows["Annonce"])
    assertEquals("Appartement meublé", rows["Titre"])
    assertEquals("Bonapriso, Douala — près de Derrière la pharmacie", rows["Adresse"])
    assertEquals("250 000 FCFA / mois", rows["Loyer demandé"])
    assertEquals("4 mois", rows["Avance"])
    assertEquals("3 mois", rows["Caution"])
    assertEquals("24 mois", rows["Durée du bail"])
    assertEquals("15/01/2027", rows["Disponible le"])
    assertEquals("235 000 FCFA / mois", view().terms.associate { it.label to it.value }["Loyer mensuel"])
}

@Test
fun `the property section falls back to the type and omits what is not set`() {
    doReturn(null).whenever(locationService).findByIdOrNull(2370001L)
    doReturn(null).whenever(locationService).findByIdOrNull(42L)
    val bare = listing.copy(
        title = "", cityId = -1, neighborhoodId = null, landmark = null,
        advanceRent = null, securityDeposit = null, leaseTerm = null, availableFrom = null,
    )

    val rows = view(listing = bare).property.associate { it.label to it.value }

    assertEquals("Appartement", rows["Titre"])
    assertFalse(rows.containsKey("Adresse"))
    assertFalse(rows.containsKey("Avance"))
    assertFalse(rows.containsKey("Caution"))
    assertFalse(rows.containsKey("Durée du bail"))
    assertFalse(rows.containsKey("Disponible le"))
    assertEquals("250 000 FCFA / mois", rows["Loyer demandé"])
}

@Test
fun `the buyer's and the owner's approvals carry a QR code`() {
    val view = view()
    assertTrue(view.buyerSignature.qrCodeDataUri!!.startsWith("data:image/png;base64,"))
    assertTrue(view.ownerSignature.qrCodeDataUri!!.startsWith("data:image/png;base64,"))
}

@Test
fun `a refusal carries no QR code`() {
    val refused = owner.copy(decision = OfferSignatureDecision.REFUSED, signatureHash = null, reason = OfferRefusalReason.TERMS)

    val view = view(owner = refused)

    assertNull(view.ownerSignature.qrCodeDataUri)
    assertNotNull(view.buyerSignature.qrCodeDataUri)
}

@Test
fun `a relayed refusal names the owner but prints no QR and names no agent`() {
    val relayed = owner.copy(
        decision = OfferSignatureDecision.REFUSED, signatureHash = null,
        reason = OfferRefusalReason.PRICE, comment = "Trop cher.", relayed = true, relayedByName = "Kim Possible",
    )

    val view = view(owner = relayed)

    assertEquals("Proprietaire Secret", view.parties.last().name)
    assertEquals("owner@example.com", view.parties.last().email)
    assertNull(view.ownerSignature.qrCodeDataUri)
    assertNull(view.ownerSignature.hash)
    assertEquals("Refus déclaré par l'agent du bien, pour le compte du propriétaire.", view.ownerSignature.method)
    assertFalse(view.toString().contains("Kim Possible"))
}
```

In `the approved copy` and `the refused copy`, replace the `buyerName` / `ownerRole` assertions with the party
rows, assert the owner's QR is null on a `Refusée`, and remove the old
`assertFalse(view.toString().contains("Proprietaire Secret"))` /
`assertFalse(view.toString().contains("owner@example.com"))` assertions (the product decision now prints both).
Replace the old `a relayed refusal is role-only` test with the new relayed test above — it now asserts the
owner's name and e-mail print, and it keeps `assertFalse(view.toString().contains("Kim Possible"))`. Keep the
existing document-figure tests unchanged.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfLabelsTest`
Expected: FAIL — `OfferFinalPdfParty`, `parties`, `property` and `qrCodeDataUri` are unresolved.

- [ ] **Step 3: Implement the view and the labels**

In `OfferFinalPdfView`, add `OfferFinalPdfParty`, replace `propertyLine`/`buyerName`/`ownerRole` with `parties` and
`property`, and add `qrCodeDataUri` to `OfferFinalPdfSignature`. Update both KDocs: the two parties' names and
e-mails print; no other contact, document, path, URL, IP, user agent or salt does.

In `OfferFinalPdfLabels`, add the `OfferMapper` constructor parameter and build:
- `parties`: `OfferFinalPdfParty("Acheteur", buyer.legalName.trim(), buyer.legalEmail.trim())` and
  `OfferFinalPdfParty("Propriétaire", owner.legalName.trim(), owner.legalEmail.trim())`.
- `property(listing, sale, formatter)`: rows in this order —
  `Annonce` / `n° ${listing.id}`, `Titre` / `listing.title?.ifBlank { null } ?: MandateMailLabels.propertyType(listing.propertyType)`,
  `Adresse` / `address(listing)` when non-null,
  `Loyer demandé` (rental) or `Prix demandé` (sale) / `MandateMailLabels.price(listing.price, listing.currencyCode, listing.pricePeriodicityType, formatter)`,
  and for a rental only `Avance` / `Caution` / `Durée du bail` through the existing `months()` helper on
  `listing.advanceRent`, `listing.securityDeposit`, `listing.effectiveLeaseTerm()`, then `Disponible le` /
  `formatter.date(listing.availableFrom)` when set.
- `address(listing)`: the neighbourhood and city names from `LocationService` joined with `, `, plus
  `près de ${listing.landmark.trim()}` when set, joined with ` — `; null when none is known.
- `qrCode(offer, tenant, hash)`: `hash?.let { mapper.verifyUrl(tenant.eSignaturePortalUrl, offer.id ?: -1, it) }`
  → `QrCodes.png(it)` → `"data:image/png;base64," + Base64.getEncoder().encodeToString(png)`; null when the hash
  or the portal URL is missing. The buyer uses `buyer.signatureHash`; the owner uses `owner.signatureHash` only
  when the decision is not `REFUSED`.
- Remove `OWNER_ROLE`; keep the buyer/owner method strings and the disclaimer unchanged.

In `OfferFinalMailet`'s KDoc, say “never the owner's identity **in the e-mail body**; the attached PDF names both
parties (#562)”, since the attachment now carries it.

- [ ] **Step 4: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfLabelsTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt
git commit -m "feat(server): name the parties and describe the property in the final offer PDF" -m "Refs #562" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: Print the sections and the QR codes

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/offer/final.html`
- Modify: `modules/ndopify-server/src/main/resources/offer/final.css`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRendererTest.kt`

**Interfaces:**
- Consumes: Task 1's `OfferFinalPdfView` and `OfferFinalPdfSignature.qrCodeDataUri`.
- Produces: the PDF's bytes (`OfferFinalPdfRenderer.render(view)` unchanged).

- [ ] **Step 1: Write the failing renderer tests**

Update the `view()` helper to the new fields (`parties`, `property`, `qrCodeDataUri` instead of `propertyLine`,
`buyerName`, `ownerRole`). Use a real PNG:
`private val qrDataUri = "data:image/png;base64," + Base64.getEncoder().encodeToString(QrCodes.png("https://esign.test/verify/offers/12/" + "a".repeat(64)))`.
Add an `images(pdf)` helper that sums `page.resources.isImageXObject` over the pages. Add:

```kotlin
@Test
fun `the approved copy prints the parties, property, terms and both QR codes`() {
    val pdf = renderer.render(view())
    val text = text(pdf)
    assertTrue(text.contains("Parties"))
    assertTrue(text.contains("Acheteur"))
    assertTrue(text.contains("Sandrine Eboa"))
    assertTrue(text.contains("buyer@example.com"))
    assertTrue(text.contains("Propriétaire"))
    assertTrue(text.contains("Proprietaire Secret"))
    assertTrue(text.contains("owner@example.com"))
    assertTrue(text.contains("Propriété"))
    assertTrue(text.contains("Annonce"))
    assertTrue(text.contains("n° 101"))
    assertTrue(text.contains("Titre"))
    assertTrue(text.contains("Adresse"))
    assertTrue(text.contains("Bonapriso, Douala — près de Derrière la pharmacie"))
    assertTrue(text.contains("Loyer demandé"))
    assertTrue(text.contains("250 000 FCFA / mois"))
    assertTrue(text.contains("Loyer mensuel"))
    assertTrue(text.contains("235 000 FCFA / mois"))
    assertTrue(text.contains("Signatures"))
    assertFalse(text.contains("Signatures et preuves"))
    assertEquals(2, images(pdf))
}

@Test
fun `the refused copy prints the reason and only the buyer's QR`() {
    val pdf = renderer.render(
        view(owner = ownerSignature(decision = "Refusée", reason = "Conditions",
            comment = "Je veux un bail de 2 ans minimum.", qrCodeDataUri = null, hash = null)),
    )
    val text = text(pdf)
    assertTrue(text.contains("Refusée"))
    assertTrue(text.contains("Conditions"))
    assertTrue(text.contains("Je veux un bail de 2 ans minimum."))
    assertEquals(1, images(pdf))
}

@Test
fun `a relayed refusal names the owner and prints no owner QR nor agent name`() {
    val pdf = renderer.render(
        view(owner = ownerSignature(decision = "Refusée", reason = "Prix",
            method = "Refus déclaré par l'agent du bien, pour le compte du propriétaire.",
            qrCodeDataUri = null, hash = null, relayed = true)),
    )
    val text = text(pdf)
    assertTrue(text.contains("Proprietaire Secret"))
    assertTrue(text.contains("owner@example.com"))
    assertTrue(text.contains("Refus déclaré par l'agent du bien, pour le compte du propriétaire."))
    assertFalse(text.contains("Kim Possible"))
    assertEquals(1, images(pdf))
}

@Test
fun `a sale's copy prints the asking price and the offer's price`() {
    val text = text(
        renderer.render(
            view(
                title = "Offre de vente — décision du propriétaire", listingType = "Vente",
                property = listOf(OfferFinalPdfRow("Prix demandé", "250 000 FCFA")),
                terms = listOf(OfferFinalPdfRow("Prix", "235 000 FCFA")),
            ),
        ),
    )
    assertTrue(text.contains("Prix demandé"))
    assertTrue(text.contains("250 000 FCFA"))
    assertTrue(text.contains("Prix"))
    assertTrue(text.contains("235 000 FCFA"))
    assertFalse(text.contains("Loyer mensuel"))
}

@Test
fun `the parties' e-mails print and no other contact or evidence does`() {
    val text = text(renderer.render(view()))
    assertTrue(text.contains("buyer@example.com"))
    assertTrue(text.contains("owner@example.com"))
    assertFalse(text.contains("192.168.1.10"))
    assertFalse(text.contains("Mozilla"))
    assertFalse(text.contains("0123456789abcdef"))
    assertFalse(text.contains("+237"))
    assertFalse(text.contains("BP 123"))
}

@Test
fun `the QR codes are embedded and nothing is fetched`() {
    val requests = AtomicInteger()
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { exchange -> requests.incrementAndGet(); exchange.sendResponseHeaders(404, -1); exchange.close() }
    server.start()
    try {
        val pdf = renderer.render(view())
        assertEquals(2, images(pdf))
        assertEquals(0, requests.get())
    } finally {
        server.stop(0)
    }
}
```

Replace the old `no owner identity`, `no contact, IP, UA or salt` and `no logo and no images` tests with the
tests above; keep `the full fingerprint prints and wraps`, `a long comment still renders` and
`no documents prints the empty note`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: FAIL — the template has no *Propriété* section, no party e-mail, no QR image, and still says
`Signatures et preuves`.

- [ ] **Step 3: Implement the template and the CSS**

`final.html`: drop the `<p class="offer-final__property">` line. Render `Parties` as a table of
`{{#parties}}{{label}}` / `{{name}}` + `{{email}}`, with `{{#name}}` and `{{#email}}` sections so a blank value
prints nothing; `Propriété` as a table of `{{#property}}{{label}}`/`{{value}}` (the labels already omit unset
rows); keep `Conditions de l'offre` and `Documents`; rename the last heading to `Signatures`. Each signature becomes a
two-column `<table class="signature">`: when `{{#qrCodeDataUri}}` is set, a `<td class="signature__qr">` with
`<img src="{{qrCodeDataUri}}" width="96" height="96" alt="QR code de vérification"/>`, then the existing detail
`<td>` (label, legal name, decision, reason, comment, date, method, full hash). No image, link or `url()` other
than the QR data URIs.

`final.css`: `.signature { width: 100%; page-break-inside: avoid; border-top: 1px solid #cccccc; padding: 8px 0; }`,
`.signature__qr { width: 110px; vertical-align: top; }`; keep `.signature p`, `.hash`, `.note`, `.disclaimer`,
`.offer-final__terms`; remove the unused `.offer-final__property`.

- [ ] **Step 4: Run the renderer and the offer PDF suites**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: PASS.

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfLabelsTest,OfferFinalPdfRendererTest,OfferFinalPdfServiceTest,OfferFinalPdfRecordServiceTest,OfferFinalPdfEventListenerTest'`
Expected: PASS — the service still stores, records and e-mails the same bytes; its tests are unchanged.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/resources/offer/final.html \
        modules/ndopify-server/src/main/resources/offer/final.css \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRendererTest.kt
git commit -m "feat(server): print the parties, property and signature QR codes in the final offer PDF" -m "Refs #562" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Final verification

**Files:** none.

- [ ] **Step 1: Run the targeted suite**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfLabelsTest,OfferFinalPdfRendererTest,OfferFinalPdfServiceTest,OfferFinalPdfRecordServiceTest,OfferFinalPdfEventListenerTest'`
Expected: PASS.

- [ ] **Step 2: Run the style gate**

Run: `cd modules/ndopify-server && mvn validate`
Expected: PASS — ktlint reports no violation.

- [ ] **Step 3: Confirm the scope**

Run: `git diff --stat origin/main`
Expected: only `OfferFinalPdfView.kt`, `OfferFinalPdfLabels.kt`, `OfferFinalMailet.kt`, `final.html`, `final.css`,
`OfferFinalPdfLabelsTest.kt` and `OfferFinalPdfRendererTest.kt`. No migration, DTO, e-mail template, service or job
change.
