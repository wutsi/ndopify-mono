# E-mail the customers a PDF copy of what they validated — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Once a customer answers an offer, render a PDF receipt of what he validated (the sheet, his decision, the electronic-signature evidence) into the platform storage and e-mail it to him, exactly once, with a job that catches up a missed run.

**Architecture:** `ndopify-server` only, on top of #485's offer domain and #493's answers. `platform/pdf/PdfRenderer` takes the page CSS, the embedded DejaVu fonts and the offline user agent out of `SignedContractRenderer`; a new `OfferReceiptRenderer` renders the receipt from an XHTML template and a CSS, `OfferReceiptService` stores it, `OfferService.setReceipt` records it under the approval's lock and `OfferReceiptMailet` e-mails the stored bytes. `OfferReceiptEventListener` runs after commit on #493's `OfferSubmittedEvent` / `OfferAnsweredEvent`; `OfferReceiptJob` regenerates the missing copies per tenant.

**Tech Stack:** Kotlin 2 / Spring Boot, Flying Saucer (`xhtmlrenderer`), Jsoup, Mustache, `openpdf` (fonts), Flyway on MySQL 8, Spring events (`@Async`, `@TransactionalEventListener`), MJML (`jcputney`) + Mustache, the platform `MailService` and `StorageServiceProvider`, PDFBox (tests), `kotlin.test`, Mockito-Kotlin. Run from `modules/ndopify-server`.

**Spec:** story [#496](https://github.com/wutsi/ndopify-mono/issues/496) — its enriched body and grooming record are the design document (context, decisions, acceptance criteria, assumptions). The epic design (`docs/superpowers/specs/2026-12-02-offer-management-design.md`) lives on `feat/484-npc-offer-prototype`, not on the default branch; the story restates what this plan needs. It builds on the merged plans of [#485](https://github.com/wutsi/ndopify-mono/blob/main/docs/superpowers/plans/485-server-the-offer-from-draft-to-the-buyer-s-approval.md) (revised 2026-12-03 so `OfferApproval` releases `receiptUrl`) and [#493](https://github.com/wutsi/ndopify-mono/blob/main/docs/superpowers/plans/493-both-customers-approve-and-acceptance-closes-the-deal.md).

## Global Constraints

- **Scope.** `modules/ndopify-server` only: no `ndopify-dto` change (the `receiptUrl` field ships with #485's release), no migration (`receipt_url` / `receipt_hash` are #485's `V33_0`), no Partner Central / e-signature / public-site change, no version bump in the root `pom.xml`.
- **SOC-1, SOC-2, SOC-4.** One concern per unit: `PdfRenderer` renders a document, `OfferReceiptRenderer` builds the receipt's content, `OfferReceiptMailet` builds one e-mail, `OfferReceiptService` drives store/record/send, `OfferReceiptJob` and `OfferReceiptEventListener` trigger it. The endpoint layer is not touched.
- **DRY-1, DRY-4, DRY-5.** Amounts, terms and labels exist once (`OfferMailLabels`, `MandateDocumentLabels`, `MandateMailLabels.propertyType`, `TenantFormatter`); the receipt reuses them rather than adding a second set of French strings. `PdfRenderer` is the single PDF page; the contract's renderer delegates to it.
- **KISS-1, KISS-5.** Mirror the signed contract's pipeline (`SignedContractService` / `ContractSignedMailet` / `ContractJobs` / `ContractEventListener`): no outbox, no queue, no new dependency, no retry inside the story.
- **TDD-1, TDD-2, TDD-3.** A failing test precedes each behaviour; tests assert through the public surface; `kotlin.test` assertions and `mockito-kotlin` mocks only.
- **YAGNI-1, YAGNI-2.** No resend endpoint, no download link, no DTO field, no admin surface, no dead or speculative code, no empty package.
- **DOC-3.** `modules/ndopify-server/CLAUDE.md`'s offer bullet, mail list, job list and configuration keys change in the same PR as the behaviour.
- **BIND-1.** The existing storage, mail, event, scheduling and PDF mechanisms are used as they are; nothing is invented.
- **TEN-2, TEN-3.** Every storage operation runs with `TenantContext` set — by the listener (`event.tenantId`) or the job (per tenant) — and the job's query reads only its own tenant's approvals (`T_OFFER_APPROVAL` has no `@TenantId`).
- **OPS-7, OPS-9, OPS-10.** The generation is idempotent (an approval that already has a copy is never re-sent), bounded (`BATCH_SIZE` = 100 per run), and the job has a cadence, a delay and a window.
- **PRIV-2, PRIV-6, PRIV-13.** The copy goes only to the customer who answered (the approval's snapshotted address); no IP, user agent, address or other side's contact in the PDF; no personal data in a log line or in the e-mail's subject.
- **API-3.** The only contract change is #485's additive, nullable, defaulted `OfferApproval.receiptUrl`; no consumer breaks and this story adds no DTO change of its own.
- **SEC-2, SEC-4.** The template escapes every interpolated value (Mustache HTML escaping); the logged context is the offer's and approval's ids, never the content.

## Review Focus

- **A relay, a withdrawal or an expiry producing a copy.** `OWNER_AGENT` has no approval row, and neither terminal event is subscribed — `OfferReceiptServiceTest`'s `an offer whose only answer is a relay generates nothing` and `OfferReceiptEventListenerTest`'s two subscribed events only.
- **Two runs on one answer (the listener and the job, or two listeners) sending two e-mails.** One stored copy, one e-mail; the loser keeps the first row and sends nothing — `OfferServiceTest`'s `setReceipt keeps the first copy` and `GenerateOfferReceiptJobTest`'s `two concurrent runs send one copy`.
- **The PDF fetching the tenant's logo or the listing's cover.** The receipt has no image at all and `PdfRenderer` never opens a URL — `OfferReceiptRendererTest`'s `no logo and no QR code` (zero image XObjects) and `PdfRendererTest`'s `render fetches nothing` (a local HTTP server receives no request).
- **The owner's copy printing the buyer's answer (or the reverse).** Each receipt prints its own approval only — `OfferReceiptRendererTest`'s `the owner's refused copy prints his reason, not the buyer's`.
- **A failure of the render, the store or the mail undoing the answer or the close.** The listener runs after commit and catches; nothing in Task 4/5 may throw back into the transition — `OfferReceiptEventListenerTest`'s `a failing receipt is logged, not thrown` and `OfferReceiptServiceTest`'s `a failing mail leaves the copy stored`.
- **A tenant's approvals being generated for another tenant.** The job's query joins `T_OFFER` — `GenerateOfferReceiptJobTest`'s `another tenant's approval is left alone`.
- **A 1000-character comment or refusal comment breaking the layout.** The receipt wraps and still renders — `OfferReceiptRendererTest`'s `a long comment still renders`.
- **A missing `receiptUrl` shown as a broken link.** Before generation the field is null, not a URL — #485's `OfferMapperTest` (amended with the field) is the read-side proof; no page builds the link itself.

---

## File Structure

- `platform/pdf/PdfRenderer.kt` — the shared page: Jsoup cleaning, page CSS, DejaVu fonts, offline user agent, PDF output.
- `platform/pdf/fonts/` — the three DejaVu faces and their licence, moved from `contract/fonts/`.
- `contract/server/service/SignedContractRenderer.kt` — keeps the QR code, the signature blocks and its own CSS; delegates the page.
- `offer/server/service/OfferReceiptRenderer.kt` — one offer approval's receipt as PDF bytes.
- `offer/server/mail/OfferReceiptMailet.kt` — the e-mail with the copy attached.
- `offer/server/service/OfferReceiptService.kt` — render, store, record, send; the catch-up selection.
- `offer/server/event/OfferReceiptEventListener.kt` — after-commit trigger on #493's two events.
- `offer/server/job/OfferReceiptJob.kt` — the hourly per-tenant catch-up.
- `offer/server/dao/OfferApprovalRepository.kt` — the lock and the missing-copy query (modified).
- `offer/server/service/OfferService.kt` — `setReceipt` (modified).
- `resources/offer/receipt.html`, `resources/offer/receipt.css` — the receipt's XHTML template and CSS.
- `resources/mail/offer/receipt.mjml` — the e-mail body.
- `resources/application.yml` — `ndopify.offer.receipt.*`.

---

### Task 1: `PdfRenderer`, the shared PDF page

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/pdf/PdfRenderer.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/pdf/PdfRendererTest.kt`
- Move: `modules/ndopify-server/src/main/resources/contract/fonts/DejaVuSans.ttf`, `DejaVuSans-Bold.ttf`, `DejaVuSansMono.ttf`, `LICENSE_DEJAVU` → `modules/ndopify-server/src/main/resources/pdf/fonts/` (`git mv`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt` — construction only, **no assertion changes**

**Interfaces:**
- Consumes: nothing new (`Jsoup`, `xhtmlrenderer`, `openpdf`, `mustachejava` are already dependencies).
- Produces: `com.wutsi.ndopify.platform.pdf.PdfRenderer` with `fun body(html: String): String` (the XHTML of an HTML fragment's body: scripts and comments dropped, the mail chrome's `.body` / `.main-content` inline styles removed) and `fun render(bodyXhtml: String, css: String = ""): ByteArray`. Task 2 uses both.

- [ ] **Step 1: Write the failing `PdfRendererTest`**

```kotlin
class PdfRendererTest {
    private val renderer = PdfRenderer()

    private fun text(pdf: ByteArray): String = Loader.loadPDF(pdf).use { PDFTextStripper().getText(it) }

    @Test
    fun `render prints the body`() {
        val pdf = renderer.render("<p>Article 1</p>")
        assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
        assertTrue(text(pdf).contains("Article 1"))
    }

    @Test
    fun `body drops scripts, comments and the mail chrome`() {
        val body = renderer.body(
            """<body><script>alert(1)</script><!-- MSO --><div class="body" style="background:#eef"><p>Texte</p></div></body>""",
        )
        assertFalse(body.contains("script"))
        assertFalse(body.contains("MSO"))
        assertFalse(body.contains("background"))
        assertTrue(body.contains("Texte"))
    }

    @Test
    fun `render embeds the DejaVu fonts`() {
        // A name in Latin Extended and the formatter's no-break space: the built-in fonts would print nothing
        val text = text(renderer.render("<p>Sylvie Ŋgɛssi — 150 000\u00A0XAF</p>"))
        assertTrue(text.contains("Ŋgɛssi"))
        assertTrue(text.contains("150 000\u00A0XAF"))
    }

    @Test
    fun `render fetches nothing`() { /* the local HttpServer and AtomicInteger assertions of
        SignedContractRendererTest.render fetches nothing, with the <img> and <link> in the body passed to render() */ }
}
```

Keep those four tests; `SignedContractRendererTest` (unchanged) proves that a caller's CSS applies.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=PdfRendererTest`
Expected: FAIL — `PdfRenderer` is unresolved.

- [ ] **Step 3: Move the fonts and create `PdfRenderer`**

`git mv` the four files to `src/main/resources/pdf/fonts/`. `PdfRenderer` is the current `SignedContractRenderer` without the QR code, the signature template and the contract's signature rules:

```kotlin
package com.wutsi.ndopify.platform.pdf

/** Renders an XHTML body to PDF, on one A4 page style, in the embedded DejaVu Sans: Flying Saucer only knows XHTML
 *  and CSS 2.1, the built-in fonts can't print the tenant formatter's no-break spaces nor names in Latin Extended
 *  (ex: Ŋ, Ɛ), and nothing is ever fetched — a fetch has no timeout on the e-mails' executor. */
@Component
class PdfRenderer {
    companion object {
        private const val DOTS_PER_POINT = 20f * 4f / 3f
        private const val DOTS_PER_PIXEL = 20
        private val FONTS = listOf("DejaVuSans.ttf", "DejaVuSans-Bold.ttf", "DejaVuSansMono.ttf")
            .map { font -> "pdf/fonts/$font" }
        // !important: wins over the content's inline styles, and its MJML columns (inline-block) can't be split
        // across pages: a long one would start on the next page
        private const val PAGE_CSS = """
            @page { size: A4; margin: 15mm; }
            * { font-family: 'DejaVu Sans' !important; }
            .mj-outlook-group-fix { display: block !important; }
        """
    }

    /** The XHTML of an HTML fragment's body: scripts and comments dropped, the mail chrome's page and card styles removed. */
    fun body(html: String): String { /* Jsoup.parse; select("script").remove(); removeComments; select(".body, .main-content") removeAttr("style"); outputSettings().syntax(xml); body().html() */ }

    /** Returns the PDF's bytes: [bodyXhtml] is the body's XHTML, [css] the caller's own rules. */
    fun render(bodyXhtml: String, css: String = ""): ByteArray { /* parse "<html><head><style>$PAGE_CSS $css</style></head><body>$bodyXhtml</body></html>", XML output, ITextRenderer with OfflineUserAgent, addFont FONTS, createPDF */ }
}
```

Move `OfflineUserAgent`, `removeComments`, `DOTS_PER_*` and the font registration verbatim. `SignedContractRenderer` keeps `SignatureBlock`, `qrCode`, `signaturesHtml` and its own CSS:

```kotlin
private const val CSS = """
    .signatures { margin-top: 24px; }
    .signature { width: 100%; page-break-inside: avoid; border-top: 1px solid #cccccc; padding: 8px 0; }
    .signature__qr { width: 110px; vertical-align: top; }
    .signature__hash { font-family: 'DejaVu Sans Mono' !important; font-size: 8pt; word-wrap: break-word; }
    .signature__hint { font-size: 8pt; color: #555555; }
"""
```

its constructor becomes `class SignedContractRenderer(private val mustache: MustacheFactory, private val pdf: PdfRenderer)`, and `render` becomes `pdf.render(pdf.body(contentHtml) + signaturesHtml(signatures), CSS)`.

- [ ] **Step 4: Fix the contract test's construction and run both suites**

In `SignedContractRendererTest`, only the field's initialisation changes: `SignedContractRenderer(DefaultMustacheFactory(ClasspathResolver()), PdfRenderer())`. Every assertion stays as it is (AC 5: unchanged behaviour).

Run: `cd modules/ndopify-server && mvn test -Dtest='PdfRendererTest,SignedContractRendererTest,SignedContractServiceTest'`
Expected: PASS — the extracted page prints the real mandate template and the two signature blocks exactly as before.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/pdf/ \
        modules/ndopify-server/src/main/resources/pdf/fonts \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/pdf/PdfRendererTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt
git commit -m "refactor(server): extract the PDF page from the signed contract's renderer" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: `OfferReceiptRenderer`, the receipt's XHTML and CSS

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptRenderer.kt`
- Create: `modules/ndopify-server/src/main/resources/offer/receipt.html`, `modules/ndopify-server/src/main/resources/offer/receipt.css`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptRendererTest.kt`

**Interfaces:**
- Consumes: Task 1's `PdfRenderer.body` / `render`; #485's `OfferEntity` (`listingId`, `listingType`, `currencyCode`, `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `comment`, `rejectionReason`, `rejectionComment`, `tenantId`), `OfferDocumentEntity` (`type`, `title`, `position`), `OfferApprovalEntity` (`legalName`, `decision`, `signedAt`, `signatureHash`), `OfferMailLabels` (`priceLabel(offer)`, `price(offer, formatter)`, `advanceRent(offer)`, `securityDeposit(offer)`, `leaseTerm(offer)`, `depositAmount(offer, formatter)`, and #493's `rejectionReason(reason)`); `MandateDocumentLabels.title(type)`; `MandateMailLabels.propertyType(type)`; `TenantFormatter`.
- Produces: `OfferReceiptRenderer.render(offer: OfferEntity, documents: List<OfferDocumentEntity>, listing: ListingEntity, approval: OfferApprovalEntity, tenant: TenantEntity): ByteArray`. Task 4 calls it.

If #485 or #493 left one of the term labels inline in a mailet, move it into `OfferMailLabels` unchanged (DRY-1): the sheet and the receipt must word a term identically.

- [ ] **Step 1: Write the failing test**

```kotlin
class OfferReceiptRendererTest {
    private val renderer = OfferReceiptRenderer(PdfRenderer(), DefaultMustacheFactory(ClasspathResolver()))

    private val tenant = TenantEntity(
        id = 1L, name = "Ndopify", locales = listOf("fr-FR"), timeZone = "Africa/Douala",
        dateFormat = "dd MMMM yyyy", // The formatter's pattern: the test's date is read as "18 octobre 2026"
    )
    private val listing = ListingEntity(id = 101, title = "Appartement meublé, Bonapriso", propertyType = PropertyType.APARTMENT)
    private val signedAt = Date(1792330320000) // 2026-10-18 13:32 UTC, 14:32 in Douala
    private val rental = OfferEntity(
        id = 12, listingId = 101, listingType = ListingType.RENTAL, currencyCode = "XAF", price = 150_000,
        advanceRent = 2, securityDeposit = 2, leaseTerm = 12, comment = "Bon état", tenantId = 1L,
    )
    private val documents = listOf(
        OfferDocumentEntity(offerId = 12, type = DocumentType.NATIONAL_ID, title = "Carte d'identité", position = 1),
        OfferDocumentEntity(offerId = 12, type = DocumentType.PAY_SLIP, title = "Bulletin de septembre", position = 2),
    )
    private val buyer = OfferApprovalEntity(
        id = 1, offerId = 12, side = OfferAnswerer.BUYER, legalName = "Ray Sponsible", legalEmail = "ray@x.com",
        decision = OfferDecision.ACCEPTED, signedAt = signedAt, ipAddress = "1.2.3.4", userAgent = "Firefox",
        termsHash = "t", signatureSalt = "s", signatureHash = "a".repeat(64),
    )

    private fun text(pdf: ByteArray) = Loader.loadPDF(pdf).use { PDFTextStripper().getText(it) }
        .replace("\r", "").replace("\n", "")

    @Test
    fun `the buyer's accepted copy prints what he validated`() {
        val text = text(renderer.render(rental, documents, listing, buyer, tenant))

        assertTrue(text.contains("Ndopify"))
        assertTrue(text.contains("Appartement meublé, Bonapriso"))
        assertTrue(text.contains("Appartement"))
        assertTrue(text.contains("Loyer"))
        assertTrue(text.contains("150"))            // The formatter's grouping space is the tenant's: assert the code
        assertTrue(text.contains("XAF / mois"))     // and the period, not its exact spacing
        assertTrue(text.contains("2 mois"))
        assertTrue(text.contains("12 mois"))
        assertTrue(text.contains("Carte nationale d'identité"))
        assertTrue(text.contains("Bulletin de septembre"))
        assertTrue(text.contains("Bon état"))
        assertTrue(text.contains("Acceptée"))
        assertTrue(text.contains("Ray Sponsible"))
        assertTrue(text.contains("18 octobre 2026 à 14:32"))
        assertTrue(text.contains("a".repeat(64)))
        assertTrue(text.contains("ni un contrat de location ni un contrat de vente"))
    }
}
```

Add: `the owner's refused copy prints his reason, not the buyer's` (offer `REJECTED` with `PRICE` and a comment, approval OWNER/REJECTED; assert `Refusée`, the reason label, the comment; `assertFalse` the buyer's name and hash), `a sale's copy prints the price and the arrhes` (`ListingType.SALE`, `depositAmount`, ADVERT `"Prix"`, no `"Loyer"`, no rental terms), `no logo and no QR code` (lazy-load the PDF and assert `pages.sumOf { it.resources.xObjectNames.count(page.resources::isImageXObject) } == 0`), `no ip nor user agent` (the approval's `1.2.3.4` / `Firefox` absent), `a long comment still renders` (1000 characters, the first 40 present), `the hash is monospaced and wrapped` if it is asserted through the text (`a".repeat(64)` present after wrapping).

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferReceiptRendererTest`
Expected: FAIL — `OfferReceiptRenderer`, `receipt.html` and `receipt.css` do not exist.

- [ ] **Step 3: Implement the renderer, the template and the CSS**

`render` builds the context and returns `pdf.render(mustache("/offer/receipt.html", context), String(stylesheet("/offer/receipt.css")))`:

```kotlin
private fun context(offer, documents, listing, approval, tenant, formatter) = mapOf(
    "tenant_name" to tenant.name,
    "offer_id" to offer.id,
    "listing_title" to (listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"),
    "property_type" to MandateMailLabels.propertyType(listing.propertyType),
    "price_label" to OfferMailLabels.priceLabel(offer),
    "price" to OfferMailLabels.price(offer, formatter),
    "advance_rent" to OfferMailLabels.advanceRent(offer),
    "security_deposit" to OfferMailLabels.securityDeposit(offer),
    "lease_term" to OfferMailLabels.leaseTerm(offer),
    "deposit_amount" to OfferMailLabels.depositAmount(offer, formatter),
    "documents" to documents.sortedBy { it.position }.map { mapOf("type" to MandateDocumentLabels.title(it.type), "title" to it.title) },
    "has_documents" to documents.isNotEmpty(),
    "comment" to offer.comment,
    "accepted" to (approval.decision == OfferDecision.ACCEPTED),
    "refused" to (approval.decision == OfferDecision.REJECTED),
    "rejection_reason" to OfferMailLabels.rejectionReason(offer.rejectionReason),
    "rejection_comment" to offer.rejectionComment,
    "legal_name" to approval.legalName,
    "signed_at" to "${formatter.date(approval.signedAt!!)} à ${formatter.time(approval.signedAt)}",
    "signature_hash" to approval.signatureHash,
)
```

`receipt.html` is the body only (the page, the fonts and the A4 margins are `PdfRenderer`'s), with this fixed copy: header `{{tenant_name}}` / *Copie de votre validation* / `Offre n° {{offer_id}}`; **Bien** with `{{listing_title}}` and `{{#property_type}}{{property_type}}{{/property_type}}`; **Conditions** as a two-column table `{{price_label}}`/`{{price}}`, then `Avance`, `Caution`, `Durée` and `Arrhes` each in `{{#advance_rent}}`-style sections; **Documents annoncés** as a `<ul>` of `{{#documents}}<li><strong>{{type}}</strong> — {{title}}</li>{{/documents}}` inside `{{#has_documents}}`; **Commentaire** in `{{#comment}}`; the decision `{{#accepted}}Décision : Acceptée{{/accepted}}` and `{{#refused}}Décision : Refusée{{#rejection_reason}} — Motif : {{rejection_reason}}{{/rejection_reason}}{{#rejection_comment}} — {{rejection_comment}}{{/rejection_comment}}{{/refused}}`; **Signature électronique** with `{{legal_name}}`, `{{signed_at}}` and `<p class="hash">{{signature_hash}}</p>`; and the disclaimer, verbatim:

```html
<p class="disclaimer">Ce document est le reçu de la validation de cette offre. Il ne constitue ni un contrat de location
ni un contrat de vente.</p>
```

`receipt.css` styles `.receipt` (10 pt), `h1`, `h2`, the table (`width: 100%`, `th { text-align: left; width: 30% }`), `.title`, `.hash` (`DejaVu Sans Mono`, 8 pt, `word-wrap: break-word`) and `.disclaimer` (8 pt, `#555555`) — no `@page`, no `font-family` on `*`: those are `PdfRenderer`'s. No image, no remote `@import`, no `url()`.

- [ ] **Step 4: Run it and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferReceiptRendererTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptRenderer.kt \
        modules/ndopify-server/src/main/resources/offer/ \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptRendererTest.kt
git commit -m "feat(server): render an offer answer's PDF receipt" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: `OfferReceiptMailet` and the e-mail body

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferReceiptMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/receipt.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferReceiptMailetTest.kt`, `OfferReceiptTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferEntity`, `ListingEntity`, `OfferApprovalEntity`, `TenantService`, `MailService`, `MailBodyResolver`, `EmailAttachment` (already byte-based), `OfferMailLabels.rejectionReason`.
- Produces: `OfferReceiptMailet.send(offer: OfferEntity, listing: ListingEntity, approval: OfferApprovalEntity, attachment: EmailAttachment)`; `TEMPLATE = "/mail/offer/receipt.mjml"`. Task 4 calls `send`.

- [ ] **Step 1: Write the failing mailet and template tests**

`OfferReceiptMailetTest` (mirror `ContractSignedMailetTest`): mock the tenant, the mail service and the resolver; assert `Email.recipient.email == approval.legalEmail`, `recipient.displayName == approval.legalName`, `subject == "Ndopify: Votre copie de l'offre n° 12"`, `attachments.single().name == "offre-12.pdf"`, `.contentType == "application/pdf"`, `.content` is the same array, and the resolver was called with `/mail/offer/receipt.mjml`, `offer_id = 12`, `decision = "Acceptée"`; a second case for a refusal (`decision = "Refusée"`, `rejection_reason = "Prix"`).

`OfferReceiptTemplateTest` renders the real template: `assertTrue(text.contains("Votre validation de l'offre n° 12"))`, `assertTrue(text.contains("Acceptée"))`, `assertTrue(text.contains("pièce jointe"))`, `assertTrue(text.contains("ni un contrat de location ni un contrat de vente"))`, `assertFalse(text.contains("http"))` (no link), and the refusal case names the reason.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferReceiptMailetTest,OfferReceiptTemplateTest'`
Expected: FAIL — the mailet, the template and the label do not exist.

- [ ] **Step 3: Implement the mailet and the template**

The mailet loads the tenant (`tenantService.findById(offer.tenantId!!)`), resolves the listing title as the sheet does (`listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"`), and sends:

```kotlin
Email(
    recipient = Receipient(email = approval.legalEmail, displayName = approval.legalName),
    subject = "${tenant.name}: Votre copie de l'offre n° ${offer.id}",
    attachments = listOf(attachment),
    body = mailBodyResolver.resolve(
        path = TEMPLATE,
        context = mapOf(
            "tenant_logo_url" to tenant.logoUrl,
            "tenant_name" to tenant.name,
            "recipient_name" to approval.legalName,
            "offer_id" to offer.id,
            "listing_title" to listingTitle,
            "decision" to if (approval.decision == OfferDecision.ACCEPTED) "Acceptée" else "Refusée",
            "rejection_reason" to OfferMailLabels.rejectionReason(offer.rejectionReason),
        ),
    ),
)
```

No sender override (the platform's address) and no conversation headers: this is the platform's receipt, never an agent's message.

`receipt.mjml` follows `mail/contract/signed.mjml`: `mail/fragments/styles.mjml`, the tenant logo, the divider, "Bonjour **{{recipient_name}}**", "Votre validation de l'offre n° **{{offer_id}}** pour **{{listing_title}}** est enregistrée : **{{decision}}**." (`{{#rejection_reason}}Motif : {{rejection_reason}}{{/rejection_reason}}`), "Vous trouverez votre copie en pièce jointe, pour l'archiver ou l'imprimer.", the disclaimer sentence from the PDF, the sign-off "L'équipe {{tenant_name}}", and `mail/fragments/agent-footer.mjml` only if it renders without an agent (otherwise the platform footer used by the contract's non-customer copy). French copy, no button, no link.

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferReceiptMailetTest,OfferReceiptTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferReceiptMailet.kt \
        modules/ndopify-server/src/main/resources/mail/offer/receipt.mjml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferReceiptMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferReceiptTemplateTest.kt
git commit -m "feat(server): e-mail an offer answer's PDF receipt" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 4: storing the copy, `OfferReceiptService` and `OfferReceiptJob`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferApprovalRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`setReceipt`)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferReceiptJob.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.offer.receipt.*`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/GenerateOfferReceiptJobTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/GenerateOfferReceiptJob.sql` (new fixture)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferServiceTest.kt` (two `setReceipt` cases)

**Interfaces:**
- Consumes: Task 2's `OfferReceiptRenderer.render`, Task 3's `OfferReceiptMailet.send`; #485's `OfferService.findById`, `OfferDocumentRepository.findByOfferIdOrderByPosition`, `OfferApprovalRepository.findByOfferIdOrderBySignedAtAsc`; `ListingService.findById`, `TenantService.findById`, `StorageServiceProvider`, `TenantContext`, `Clock`; `DigestUtils.sha256Hex`.
- Produces:
  - `OfferApprovalRepository.findByIdForUpdate(id: Long): OfferApprovalEntity?` (`@Lock(PESSIMISTIC_WRITE)`) and `findIdsWithoutReceipt(tenantId: Long, from: Date, to: Date, page: Pageable): List<Long>`.
  - `OfferService.setReceipt(approvalId: Long, url: String, hash: String): Boolean` — true when this run stored it, false when one was already there.
  - `OfferReceiptService.generate(approvalId: Long): String?`, `sendReceipts(offerId: Long): Int`, `generateMissing(): Int`, `BATCH_SIZE = 100`.
  - `OfferReceiptJob.receipts()`. Task 5 calls `sendReceipts`.

- [ ] **Step 1: Write the failing tests**

`OfferReceiptServiceTest` (unit, `SignedContractServiceTest`'s `FakeStorage`):

- `stores, records and e-mails a missing copy`: approval without `receipt_url` → the storage holds `offer/12/12-<32 hex>.pdf`, `OfferService.setReceipt(1, url, DigestUtils.sha256Hex(bytes))` is called and returns true, `mailet.send(offer, listing, approval, EmailAttachment("offre-12.pdf", bytes, "application/pdf"))` is called once; the returned URL is `https://s.com/offer/12/12-….pdf`.
- `an approval that already has a copy is left alone`: `receiptUrl` set → no render, no store, no `setReceipt`, no mail, returns null.
- `a run that loses the store sends nothing`: `setReceipt` returns false → no mail, returns null.
- `a failing mail leaves the copy stored`: the mailet throws → no exception, `setReceipt` was called.
- `the job selects only the window`: mock `findIdsWithoutReceipt(1, now - 7 d, now - 10 min, page(0, 100))` → called with `TenantContext` = 1, and each id generated once.
- `an offer whose only answer is a relay generates nothing`: `sendReceipts(offerId)` with no missing approval → 0, no render, no mail.
- `one failing approval doesn't stop the others`: the first throws, the second is generated, the count is 1.

`OfferServiceTest` gains `setReceipt stores the first copy` (approval with null URL → save with the URL and hash, true) and `setReceipt keeps the first copy` (approval with a URL → no save, false).

`GenerateOfferReceiptJobTest` (`@SpringBootTest`, `@Sql([clean, OfferFixtures, GenerateOfferReceiptJob])`, `@TempDir` local storage, `@MockitoBean OfferReceiptRenderer` returning `"%PDF"`, `@MockitoBean OfferReceiptMailet`):

- `generates the missing copies of each tenant`: only the approvals inside the window with no `receipt_url` get one (read with `JdbcTemplate`, not the repository), and the file exists in the temp storage.
- `nothing left on the next run`: the second run stores nothing, `verify(mailet, times(n)).send(...)`.
- `another tenant's approval is left alone`: tenant 2's row keeps `receipt_url` null.
- `two concurrent runs send one copy`: two threads call `service.generate(id)` behind a `CountDownLatch` released once both are inside the mocked renderer; exactly one `send` and one non-null URL (the second `setReceipt` waits on the lock, then reads the first one's URL and returns false).

`GenerateOfferReceiptJob.sql`: tenant 1 with two approvals signed 2 h ago (both missing), one signed 20 min ago (inside the delay), one signed 10 days ago (outside the window), one already with `receipt_url`; a tenant-2 approval signed 2 h ago.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferReceiptServiceTest,OfferServiceTest,GenerateOfferReceiptJobTest'`
Expected: FAIL — the service, the job, the query and `setReceipt` do not exist.

- [ ] **Step 3: Implement the repository, the service and the job**

```kotlin
// OfferApprovalRepository — the approval's lock (only this story writes a row after its insert), and the job's selection.
// T_OFFER_APPROVAL has no tenant of its own: the subquery is what keeps a run inside its tenant.
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT a FROM OfferApprovalEntity a WHERE a.id = :id")
fun findByIdForUpdate(id: Long): OfferApprovalEntity?

@Query(
    """
    SELECT a.id FROM OfferApprovalEntity a
    WHERE a.receiptUrl IS NULL AND a.signedAt >= :from AND a.signedAt < :to
      AND a.offerId IN (SELECT o.id FROM OfferEntity o WHERE o.tenantId = :tenantId)
    ORDER BY a.signedAt
    """
)
fun findIdsWithoutReceipt(tenantId: Long, from: Date, to: Date, page: Pageable): List<Long>
```

```kotlin
// OfferService — the first of two runs wins, so an answer is e-mailed once
@Transactional
fun setReceipt(approvalId: Long, url: String, hash: String): Boolean {
    val approval = approvalDao.findByIdForUpdate(approvalId) ?: return false
    if (approval.receiptUrl != null) return false
    approvalDao.save(approval.copy(receiptUrl = url, receiptHash = hash))
    return true
}
```

`OfferReceiptService.generate(approvalId)` follows `SignedContractService.generate`: not transactional; skip when the approval has a URL; load the offer, the listing, the tenant (`TenantContext.get()!!`) and the documents; render; store under `offer/${offer.id}/${offer.id}-${token()}.pdf` (`token()` = `UUID.randomUUID().toString().replace("-", "")`); `val url = storage.publicUrl(path).toString()`; `if (!offerService.setReceipt(approvalId, url, DigestUtils.sha256Hex(pdf))) return null`; then send in a `try/catch` that logs `Offer#<id> - Unable to e-mail the receipt of approval#<id>` and returns the URL either way. `generateMissing()` mirrors `SignedContractService.generateMissing` with `findIdsWithoutReceipt(TenantContext.get()!!, now - windowDays, now - delayMinutes, PageRequest.of(0, BATCH_SIZE))`, counting the non-null results and logging a failure per id. `sendReceipts(offerId)` = `findByOfferIdOrderBySignedAtAsc(offerId).filter { it.receiptUrl == null }.count { generate(it.id!!) != null }`.

`OfferReceiptJob` mirrors `ContractJobs`: `@Scheduled(cron = "\${ndopify.offer.receipt.cron}") fun receipts()` loops the active tenants, sets `TenantContext`, calls `service.generateMissing()`, logs the count, catches per tenant and removes the context in `finally`.

`application.yml`, under `ndopify.offer` after `expire`:

```yaml
        receipt:
            cron: "0 0 * * * ?"            # Every hour: the customers' copies whose generation failed
            delay-minutes: 10              # Not before 10 minutes after the answer, the time for the listener to do it
            window-days: 7                 # Given up 7 days after the answer (logged on each run until then)
```

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferReceiptServiceTest,OfferServiceTest,GenerateOfferReceiptJobTest'`
Expected: PASS (the integration test needs the local MySQL).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferApprovalRepository.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferReceiptJob.kt \
        modules/ndopify-server/src/main/resources/application.yml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferReceiptServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/GenerateOfferReceiptJobTest.kt \
        modules/ndopify-server/src/test/resources/db/test/offer/GenerateOfferReceiptJob.sql
git commit -m "feat(server): store and e-mail an offer answer's PDF copy once" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 5: the after-commit listener

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferReceiptEventListener.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferReceiptEventListenerTest.kt`

**Interfaces:**
- Consumes: #493's `OfferSubmittedEvent(offerId, tenantId)` and `OfferAnsweredEvent(offerId, tenantId)`; Task 4's `OfferReceiptService.sendReceipts(offerId)`; `DefaultKVLogger`, `KVLoggerThreadLocal`, `TenantContext`.
- Produces: `OfferReceiptEventListener.onSubmitted(event)` and `.onAnswered(event)`, both `@Async @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`.

- [ ] **Step 1: Write the failing test**

`OfferReceiptEventListenerTest` (mirror `OfferEventListenerTest`): `onSubmitted` and `onAnswered` each set `TenantContext` 1 and `KVLoggerThreadLocal`, call `service.sendReceipts(12)`, remove both, and log `success = true`; `a failing receipt is logged, not thrown` (the service throws → the listener returns and removes the context) — the relay, withdrawal and expiry silences are Task 4's `sendReceipts` cases, not listeners here.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferReceiptEventListenerTest`
Expected: FAIL — the listener does not exist.

- [ ] **Step 3: Implement the listener**

Both handlers share one private `generate(event.offerId, event.tenantId)`: set `TenantContext`, call `service.sendReceipts(offerId)`, log `event` / `tenant_id` / `offer_id` / `success`, catch every exception into the logger, and remove the context and the KV logger in `finally` — exactly `OfferEventListener.onSubmitted` (#493). KDoc: after commit and asynchronous on purpose, so a render or a mail failure can never undo the answer or the close; the job is the catch-up. Do **not** subscribe to `OfferWithdrawnEvent` or to the expiry: those answer nothing (AC 7).

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferReceiptEventListenerTest,OfferReceiptServiceTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferReceiptEventListener.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferReceiptEventListenerTest.kt
git commit -m "feat(server): generate an offer answer's PDF copy after commit" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 6: the module's documentation and the full verification

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the `offer` bullet's receipt paragraph, the `mail/<domain>/` list, the scheduled-jobs list, the `ndopify.offer.receipt.*` keys)

- [ ] **Step 1: Document the receipt**

In the offer bullet: the receipt of an answer (the PDF, its `offer/{id}/{id}-{token}.pdf` storage, `receipt_url` / `receipt_hash` first-one-wins under the approval's lock, both events it listens to, the relay/withdrawal/expiry silence, the job). In the mail paragraph: `mail/offer/receipt.mjml`. In the jobs paragraph: `OfferJobs` (#493) and `OfferReceiptJob` (hourly, the 10-minute delay and the 7-day window). The `ndopify.offer.receipt.cron` / `delay-minutes` / `window-days` keys with their defaults. No new public endpoint, so nothing in the endpoints' conventions changes.

- [ ] **Step 2: Run the module's full verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — ktlint, every test (local MySQL and the SMTP/GreenMail harness required) and the JaCoCo gate; the new classes are covered by Tasks 1–5's tests.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): record the offer receipt" -m "Refs #496" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

## Self-Review

**Spec coverage.** AC 1 → Task 2; AC 2 → Task 4 (`generate`, `setReceipt`, the `offer/{offerId}/` path); AC 3 → Tasks 3, 4, 5; AC 4 → Task 4 (`generateMissing`, the job, the yml); AC 5 → Task 1; AC 6 → Tasks 1 and 2; AC 7 → Task 5 (no subscription) and the relay case in Task 4; AC 8 → #485's amended `OfferApproval` / `OfferMapper` (this plan's Spec links the revision), no code here; AC 9 → each task's tests. The docs (DOC-3) → Task 6.

**Type consistency.** `render(offer, documents, listing, approval, tenant)`, `send(offer, listing, approval, attachment)`, `generate(approvalId): String?`, `sendReceipts(offerId): Int`, `generateMissing(): Int` and `setReceipt(approvalId, url, hash): Boolean` are used with those exact signatures throughout; the context keys of Task 2's renderer and Task 3's mailet are distinct by design (the PDF's French labels versus the e-mail's sentence).

**Review Focus.** Each line names its test above; the relay and the two-run cases are the ones most likely to ship broken, and they are the last two of Task 4 and the second of Task 5.
