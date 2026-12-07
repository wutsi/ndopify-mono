# The Final Offer PDF's Header, Answer and Parties — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The final offer PDF opens on the offer's title and reference, names both parties with their masked mandate identity, shows the owner's answer as a bold centred status after *Parties*, and prints signature blocks that repeat no party name and no verification-method line.

**Architecture:** `ndopify-server` only. `OfferPartyIdentityService` reads each party's mandate identity document and returns the short type and last four characters; `OfferFinalPdfLabels` builds the view (title, answer, parties, signatures), `OfferFinalPdfService` feeds it the buyer's and the owner's mandate identities, and `resources/offer/final.html` + `final.css` print the approved prototype. The pipeline's storage, first-copy record, e-mail, catch-up job and DTOs are untouched.

**Tech Stack:** Kotlin 2 / Spring Boot, Mustache, Flying Saucer (`xhtmlrenderer`) + OpenPDF, PDFBox (test assertions), `kotlin.test`, Mockito-Kotlin. Run from `modules/ndopify-server`.

**Spec:** [story #600](https://github.com/wutsi/ndopify-mono/issues/600) (its enriched body) and its approved prototype [offer-pdf.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-pdf.html), with [PRD-001](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) §5.10 and §6 *Answer copy*. The prior plan [562-server-final-offer-pdf-parties-property-and-signature-qrs.md](562-server-final-offer-pdf-parties-property-and-signature-qrs.md) is the baseline this plan extends.

## Global Constraints

- **Modules:** `modules/ndopify-server` only. No `ndopify-dto`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`, `ndopify-web-core`, `DESIGN.md`, root `pom.xml`, migration or version change. No e-mail body, page, DTO or schema change.
- **SOC-1, SOC-2, SOC-4.** The identity service reads a mandate and masks its number; the labels format the view; the service generates/stores/records/e-mails; the template prints fixed copy. Do not make the labels a repository reader, nor the template a formatter.
- **DOC-2, DOC-3.** Update the `OfferFinalPdfView`, `OfferFinalPdfLabels`, `OfferFinalPdfService` and `OfferFinalMailet` KDocs that state the old rules; no feature behaviour in `CLAUDE.md`.
- **DRY-1, DRY-4, DRY-5.** Every date and amount goes through `TenantFormatter`; the document labels through `MandateDocumentLabels` (including the new short identity labels); the verify URL through `OfferMapper.verifyUrl`; the QR PNG through `QrCodes.png`. Do not copy a short label into the offer service.
- **KISS-1, KISS-5.** Extend the existing view/template/service; no new dependency, endpoint, queue, outbox or retry. The identity read is one small component beside the existing offer services.
- **TDD-1, TDD-2, TDD-3.** A failing test precedes each behaviour; assertions are `kotlin.test` (`assertEquals`, `assertTrue`, `assertNull`, `assertFalse`) through the view and the rendered PDF's text; mocks are `mockito-kotlin`; run the named test class before moving on.
- **YAGNI-1, YAGNI-2.** Add only the fields the approved prototype prints; no speculative view field, query or configuration.
- **API-3, DATA-3.** No wire contract and no schema change; the identity is read from existing `T_MANDATE_DOCUMENT` rows.
- **TEN-2.** The identity read runs under the caller's `TenantContext`; never query another tenant's documents. `MandateDocumentService.search` is tenant-filtered.
- **SEC-2, SEC-4, SEC-5.** Mustache escapes every interpolated value; the full identity number, an identity image, a path/URL, an IP address, a user agent or a salt never reaches the view or the document.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-13, PRIV-19, PRIV-22, PRIV-23.** The only identity data added is the document type and the last four characters of its number, on the one document both customers receive; no log carries it; fixtures are synthetic; the story records the superseded PRD text; no verified-identity claim.
- **OPS-1, OPS-10.** The QR stays a data URI generated at render time; the PDF fetches nothing; the catch-up job and its idempotence are unchanged.
- **DS-1, DS-5.** The approved prototype is ported, not redesigned. The PDF's standalone stylesheet uses the DESIGN.md token values: blue rule `#1d7edf`, approved `#155724`, refused `#8b0000`;
  the document-only rules are named in Task 2. No new colour, size or spacing value.
- **A11Y-4.** *Approuvée* / *Refusée* are words as well as dark-green / dark-red text; colour is never the only cue.
- **Exact copy.** Header: `Offre de location` / `Offre de vente`, then `Offre n° {number} · {answer date}`. Status: `Approuvée` / `Refusée`. Party labels: `Acheteur`, `Propriétaire`; identity `CNI •••• {last4}`, `Passeport •••• {last4}`. Signature labels: `Accord de l'acheteur`, `Décision du propriétaire`; buyer `Signée le {date} à {time}`; owner `{Approuvée|Refusée} · {date}`; reason `Motif : {reason}.`; comment `« {comment} »`; relayed declaration `Refus déclaré par l'agent du bien, pour le compte du propriétaire.`; hash `Empreinte du document : {hash}`. Footer: `Document généré par {tenantName}.` followed by the existing approved/refused sentences.

## Review Focus

1. **The identity read from the wrong mandate or another party's document** — the buyer's identity comes from the search mandate `offer.mandate`, the owner's from the listing mandate `offer.listing.mandate`; the service reads no other mandate and no party's KYC.
2. **The full identity number printed, or a short number partially printed** — the view carries only the short label plus the last four characters; a number with fewer than four characters prints no identity.
3. **The signature blocks repeating a party name or the method sentence** — the buyer's name appears once (in *Parties*), the method lines are gone, and the relayed refusal keeps its declaration without naming the agent.
4. **The owner's date after the reason/comment, or a colour-only answer** — the answer and its date precede any reason or comment, and the word carries the meaning.
5. **The empty QR cell dropped on a refusal** — the owner's column must keep the same width as the buyer's, so both detail columns align.
6. **The tenant's name lost** — the footer's `Document généré par {tenantName}.` uses the tenant's name, not the hardcoded "Ndopify"; #521 and #562 require the tenant's name to print.
7. **The port dropping a declaration** — the approved prototype is the baseline (DS-5); the port must copy every declaration named in Task 2's port step (the #580 lesson: a port that only says "as the prototype's block" drops declarations).

---

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDocumentLabels.kt` — add the short identity labels used by the final PDF.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferPartyIdentityService.kt` — new: the masked identity a mandate holds.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt` — the display model: party identity, answer tone, declaration; remove `listingType` and the signature's `legalName` / `method` / `relayed`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt` — the French view: title, answer status, parties with identity, signature blocks, tenant footer.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt` — reads each mandate's identity and passes it to the labels.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt` — KDoc only.
- `modules/ndopify-server/src/main/resources/offer/final.html`, `final.css` — the printed document, ported from the approved prototype.
- Tests: `OfferPartyIdentityServiceTest.kt`, `OfferFinalPdfLabelsTest.kt`, `OfferFinalPdfRendererTest.kt`, `OfferFinalPdfServiceTest.kt`.
- No change: `OfferFinalPdfRecordService.kt`, `OfferFinalPdfEventListener.kt`, `OfferJobs.kt`, `final.mjml`, migrations, DTOs, the offer page and every web template.

---

### Task 1: The masked identity a mandate holds

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDocumentLabels.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferPartyIdentityService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferPartyIdentityServiceTest.kt`

**Interfaces:**
- Consumes: `MandateDocumentService.search(mandateId: Long): List<MandateDocumentEntity>`, `DocumentDataCodec.read(json: String?, type: DocumentType, dataVersion: Int?): DocumentData?`, `IdentityData.number: String?`, `DocumentStatus.EXTRACTED`, `DocumentType.NATIONAL_ID` / `PASSPORT`.
- Produces:
  ```kotlin
  /** The short identity label the final PDF prints for [type]; null for a type that is not an identity document. */
  fun MandateDocumentLabels.identityTitle(type: DocumentType): String?

  @Component
  class OfferPartyIdentityService(
      private val documents: MandateDocumentService,
      private val codec: DocumentDataCodec,
  ) {
      /** The type and last four characters of the newest extracted identity document [mandateId] holds, or null. */
      fun identity(mandateId: Long): String?
  }
  ```

- [ ] **Step 1: Write the failing identity-service tests**

Create `OfferPartyIdentityServiceTest` with these tests (imports: `com.nhaarman.mockitokotlin2.doReturn`, `mock`, `whenever`;
`com.wutsi.ndopify.mandate.dto.DocumentStatus`, `DocumentType`;
`com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity`;
`com.wutsi.ndopify.mandate.server.service.MandateDocumentService`;
`com.wutsi.ndopify.mandate.server.service.document.DocumentData`, `DocumentDataCodec`, `NationalId`, `Passport`, `PaySlipData`;
`com.wutsi.ndopify.util.jpa.JsonHelper`; `tools.jackson.databind.json.JsonMapper`; `kotlin.test.*`):

```kotlin
class OfferPartyIdentityServiceTest {
    private val documents = mock<MandateDocumentService>()
    private val codec = DocumentDataCodec(JsonHelper(JsonMapper.builder().build()))
    private val service = OfferPartyIdentityService(documents, codec)

    private fun document(
        type: DocumentType,
        data: DocumentData? = null,
        status: DocumentStatus = DocumentStatus.EXTRACTED,
        rawData: String? = null,
        id: Long = 1L,
    ) = MandateDocumentEntity(
        id = id,
        mandateId = 10L,
        type = type,
        status = status,
        data = rawData ?: data?.let { codec.write(it) },
        dataVersion = if (rawData != null) 1 else data?.let { DocumentData.VERSION },
    )

    @Test
    fun `a national identity card prints CNI and its last four characters`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"))))
            .whenever(documents).search(10L)

        assertEquals("CNI •••• 6789", service.identity(10L))
    }

    @Test
    fun `a passport prints Passeport and its last four characters`() {
        doReturn(listOf(document(DocumentType.PASSPORT, Passport(number = "AB 12 34 56"))))
            .whenever(documents).search(10L)

        assertEquals("Passeport •••• 3456", service.identity(10L))
    }

    @Test
    fun `a mandate without an identity document prints nothing`() {
        doReturn(listOf(document(DocumentType.PAY_SLIP, PaySlipData(netSalary = java.math.BigDecimal("400000")))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `an identity document that is not extracted is ignored`() {
        doReturn(
            listOf(
                document(
                    DocumentType.NATIONAL_ID,
                    NationalId(number = "123456789"),
                    status = DocumentStatus.UPLOADED,
                ),
            ),
        ).whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `an identity without a number prints nothing`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = null))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `a number shorter than four characters prints no partial number`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123"))))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `the newest extracted identity with a number wins`() {
        doReturn(
            listOf(
                document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"), id = 2L),
                document(DocumentType.PASSPORT, Passport(number = "AB123456"), id = 1L),
            ),
        ).whenever(documents).search(10L)

        assertEquals("CNI •••• 6789", service.identity(10L))
    }

    @Test
    fun `a malformed identity payload prints nothing`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, rawData = "{not-json")))
            .whenever(documents).search(10L)

        assertNull(service.identity(10L))
    }

    @Test
    fun `the full number never leaves the service`() {
        doReturn(listOf(document(DocumentType.NATIONAL_ID, NationalId(number = "123456789"))))
            .whenever(documents).search(10L)

        val identity = service.identity(10L)

        assertEquals("CNI •••• 6789", identity)
        assertFalse(identity!!.contains("123456789"))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferPartyIdentityServiceTest`
Expected: compilation failure — `OfferPartyIdentityService` and `MandateDocumentLabels.identityTitle` do not exist.

- [ ] **Step 3: Add the short identity labels to `MandateDocumentLabels`**

Add, beside `title`, with a KDoc saying it is the final PDF's short identity label:

```kotlin
/** The short identity label the final PDF prints for [type]; null for a type that is not an identity document. */
fun identityTitle(type: DocumentType): String? = when (type) {
    DocumentType.NATIONAL_ID -> "CNI"
    DocumentType.PASSPORT -> "Passeport"
    else -> null
}
```

- [ ] **Step 4: Implement `OfferPartyIdentityService`**

```kotlin
@Component
class OfferPartyIdentityService(
    private val documents: MandateDocumentService,
    private val codec: DocumentDataCodec,
) {
    companion object {
        private val IDENTITY_TYPES = setOf(DocumentType.NATIONAL_ID, DocumentType.PASSPORT)
    }

    /**
     * The identity [mandateId] holds, as the final PDF prints it: the short type label and the last four
     * characters of the newest `EXTRACTED` national ID or passport that carries a number. Null when the mandate
     * holds none, when the document is not extracted, when its payload is unreadable, or when the number has
     * fewer than four characters. The full number never leaves this class.
     */
    fun identity(mandateId: Long): String? =
        documents.search(mandateId)
            .asSequence()
            .filter { it.status == DocumentStatus.EXTRACTED && it.type in IDENTITY_TYPES }
            .mapNotNull { document -> masked(document) }
            .firstOrNull()

    private fun masked(document: MandateDocumentEntity): String? {
        val data = codec.read(document.data, document.type, document.dataVersion) as? IdentityData
        val suffix = data?.number?.filterNot { it.isWhitespace() }?.takeLast(4)?.takeIf { it.length == 4 }
        return suffix?.let { last ->
            MandateDocumentLabels.identityTitle(document.type)?.let { label -> "$label •••• $last" }
        }
    }
}
```

`MandateDocumentLabels.identityTitle` returns a non-null label for the two filtered types; the template above interpolates it.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferPartyIdentityServiceTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
cd modules/ndopify-server
git add src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDocumentLabels.kt \
        src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferPartyIdentityService.kt \
        src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferPartyIdentityServiceTest.kt
git commit -m "feat(server): read a mandate's masked identity for the final offer PDF"
```

---

### Task 2: The final PDF's header, answer status and signature blocks

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt`
- Modify (KDoc only): `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt`
- Modify: `modules/ndopify-server/src/main/resources/offer/final.html`, `final.css`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt`, `OfferFinalPdfRendererTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  data class OfferFinalPdfParty(
      val label: String,
      val name: String,
      val email: String,
      val identity: String?,
  )

  data class OfferFinalPdfSignature(
      val label: String,
      val decision: String?,
      val tone: String,          // "approved" | "refused" | "" (buyer)
      val reason: String?,
      val comment: String?,
      val decidedAt: String,     // the buyer's date + time, the owner's date
      val declaration: String?,  // the relayed refusal's declaration; null otherwise
      val hash: String?,
      val qrCodeDataUri: String?,
  )

  data class OfferFinalPdfView(
      val tenantName: String,
      val title: String,
      val documentDate: String,
      val offerNumber: String,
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

  class OfferFinalPdfLabels(private val locationService: LocationService, private val mapper: OfferMapper) {
      fun view(
          offer: OfferEntity,
          listing: ListingEntity,
          buyer: OfferSignatureEntity,
          owner: OfferSignatureEntity,
          tenant: TenantEntity,
          documents: List<OfferDocument>,
          buyerIdentity: String? = null,
          ownerIdentity: String? = null,
      ): OfferFinalPdfView
  }
  ```
  Remove `listingType` from the view and `legalName`, `method`, `relayed` from the signature. Task 3 passes the identity arguments; until then they default to `null`.

- [ ] **Step 1: Update the failing labels tests**

In `OfferFinalPdfLabelsTest`, change the `view()` helper to:

```kotlin
private fun view(
    offer: OfferEntity = this.offer,
    listing: ListingEntity = this.listing,
    buyer: OfferSignatureEntity = this.buyer,
    owner: OfferSignatureEntity = this.owner,
    documents: List<OfferDocument> = emptyList(),
    buyerIdentity: String? = "CNI •••• 6789",
    ownerIdentity: String? = "Passeport •••• 1234",
    tenant: TenantEntity = this.tenant,
) = labels.view(offer, listing, buyer, owner, tenant, documents, buyerIdentity, ownerIdentity)
```

Replace the old party test with:

```kotlin
@Test
fun `the parties carry their name, e-mail and masked identity`() {
    assertEquals(
        listOf(
            OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com", "CNI •••• 6789"),
            OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com", "Passeport •••• 1234"),
        ),
        view().parties,
    )
}

@Test
fun `a party without an identity still prints its name and e-mail`() {
    val parties = view(buyerIdentity = null, ownerIdentity = null).parties

    assertNull(parties.first().identity)
    assertEquals("Sandrine Eboa", parties.first().name)
    assertEquals("buyer@example.com", parties.first().email)
}
```

In `a sale's terms`, replace the `view.listingType` assertion with `assertEquals("Offre de vente", view.title)`.
In `the approved copy`, replace the title/listingType/party/signature assertions with:

```kotlin
assertEquals("Offre de location", view.title)
assertEquals("Ndopify", view.tenantName)
assertEquals("OFF-2026-000042", view.offerNumber)
assertEquals(formatter.date(owner.decidedAt), view.documentDate)
assertEquals(
    listOf(
        OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com", "CNI •••• 6789"),
        OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com", "Passeport •••• 1234"),
    ),
    view.parties,
)
assertEquals("Accord de l'acheteur", view.buyerSignature.label)
assertNull(view.buyerSignature.decision)
assertEquals("", view.buyerSignature.tone)
assertEquals("${formatter.date(buyer.decidedAt)} à ${formatter.time(buyer.decidedAt)}", view.buyerSignature.decidedAt)
assertEquals("b".repeat(64), view.buyerSignature.hash)
assertNull(view.buyerSignature.declaration)
assertEquals("Décision du propriétaire", view.ownerSignature.label)
assertEquals("Approuvée", view.ownerSignature.decision)
assertEquals("approved", view.ownerSignature.tone)
assertEquals(formatter.date(owner.decidedAt), view.ownerSignature.decidedAt)
assertEquals("a".repeat(64), view.ownerSignature.hash)
assertNull(view.ownerSignature.declaration)
assertEquals(
    "Document généré par Ndopify. Une copie est envoyée à chaque client. " +
        "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
        "ni un contrat de vente.",
    view.disclaimer,
)
```

In `the refused copy`, replace the title/method assertions with:

```kotlin
assertEquals("Offre de location", view.title)
assertEquals("Refusée", view.ownerSignature.decision)
assertEquals("refused", view.ownerSignature.tone)
assertEquals("Conditions", view.ownerSignature.reason)
assertEquals("Je veux un bail de 2 ans minimum.", view.ownerSignature.comment)
assertEquals(formatter.date(owner.decidedAt), view.ownerSignature.decidedAt)
assertNull(view.ownerSignature.hash)
assertNull(view.ownerSignature.qrCodeDataUri)
assertNull(view.ownerSignature.declaration)
assertTrue(view.disclaimer.contains("Document généré par Ndopify."))
assertTrue(view.disclaimer.contains("Le refus met fin à cette offre"))
```

In `a relayed refusal names the owner but prints no QR and names no agent`, keep the party name/e-mail assertions and add:

```kotlin
assertEquals("Passeport •••• 1234", view.parties.last().identity)
assertEquals("refused", view.ownerSignature.tone)
assertEquals(
    "Refus déclaré par l'agent du bien, pour le compte du propriétaire.",
    view.ownerSignature.declaration,
)
assertFalse(view.toString().contains("Kim Possible"))
```

Add the tenant-footer test:

```kotlin
@Test
fun `the tenant's name prints in the footer`() {
    val view = view(tenant = tenant.copy(name = "Agence Test"))

    assertTrue(view.disclaimer.startsWith("Document généré par Agence Test."))
}
```

- [ ] **Step 2: Run the labels tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfLabelsTest`
Expected: compilation failure — the view has no `identity`, `tone` or `declaration`, the title is the old one, and `listingType` is still asserted.

- [ ] **Step 3: Update `OfferFinalPdfView`**

Replace the data classes with the interfaces above. Keep `OfferFinalPdfRow` and `OfferFinalPdfDocument` unchanged. Update the KDocs: the view names the two parties with their legal name, e-mail and masked identity (the only personal data it carries); the signature carries the answer, its tone, the date, any reason/comment, the relayed declaration, the fingerprint and the QR; no party name and no method line.

- [ ] **Step 4: Update `OfferFinalPdfLabels`**

- `title = if (sale) "Offre de vente" else "Offre de location"`.
- `parties = listOf(OfferFinalPdfParty("Acheteur", buyer.legalName.trim(), buyer.legalEmail.trim(), buyerIdentity), OfferFinalPdfParty("Propriétaire", owner.legalName.trim(), owner.legalEmail.trim(), ownerIdentity))`.
- `disclaimer = disclaimer(tenant.name, refused)`; replace the two `DISCLAIMER_*` constants with:
  ```kotlin
  private fun disclaimer(tenantName: String, refused: Boolean): String {
      val intro = "Document généré par $tenantName. Une copie est envoyée à chaque client. "
      return if (refused) {
          intro + "Le refus met fin à cette offre ; l'agent de l'acheteur peut en proposer une nouvelle. " +
              "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
              "ni un contrat de vente."
      } else {
          intro + "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
              "ni un contrat de vente."
      }
  }
  ```
- `buyerSignature`:
  ```kotlin
  OfferFinalPdfSignature(
      label = "Accord de l'acheteur",
      decision = null,
      tone = "",
      reason = null,
      comment = null,
      decidedAt = "${formatter.date(buyer.decidedAt)} à ${formatter.time(buyer.decidedAt)}",
      declaration = null,
      hash = buyer.signatureHash,
      qrCodeDataUri = qrCode(tenant, offer.id ?: -1, buyer.signatureHash),
  )
  ```
- `ownerSignature`: `val refused = owner.decision == OfferSignatureDecision.REFUSED`; `decision = when (owner.decision) { OfferSignatureDecision.SIGNED -> "Approuvée"; OfferSignatureDecision.REFUSED -> "Refusée"; else -> null }`, `tone = if (refused) "refused" else "approved"`, `decidedAt = formatter.date(owner.decidedAt)`, `declaration = if (owner.relayed) RELAYED_DECLARATION else null`, `hash`/`qrCodeDataUri` null on a refusal.
- Keep `RELAYED_DECLARATION` with the old `RELAYED_METHOD` string; delete `BUYER_METHOD`, `OWNER_APPROVED_METHOD` and `OWNER_REFUSED_METHOD`.
- Keep `qrcode`, `property`, `terms`, `documents`, `figure` unchanged.

- [ ] **Step 5: Run the labels tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfLabelsTest`
Expected: PASS.

- [ ] **Step 6: Write the failing renderer tests and update the renderer test helper**

In `OfferFinalPdfRendererTest`, change the view helper:

```kotlin
private fun buyerSignature(hash: String? = buyerHash, qrCodeDataUri: String? = qrDataUri) =
    OfferFinalPdfSignature(
        label = "Accord de l'acheteur",
        decision = null,
        tone = "",
        reason = null,
        comment = null,
        decidedAt = "10/12/2026 à 14:32",
        declaration = null,
        hash = hash,
        qrCodeDataUri = qrCodeDataUri,
    )

private fun ownerSignature(
    decision: String? = "Approuvée",
    tone: String = "approved",
    reason: String? = null,
    comment: String? = null,
    declaration: String? = null,
    hash: String? = ownerHash,
    qrCodeDataUri: String? = qrDataUri,
) = OfferFinalPdfSignature(
    label = "Décision du propriétaire",
    decision = decision,
    tone = tone,
    reason = reason,
    comment = comment,
    decidedAt = "13/12/2026",
    declaration = declaration,
    hash = hash,
    qrCodeDataUri = qrCodeDataUri,
)
```

Update `view(...)` to drop `listingType`, add the identity to the two parties, and keep the title default `"Offre de location"`. Then replace the approved-copy test with assertions on the order and the new content:

```kotlin
@Test
fun `the approved copy prints the title first, then the answer and the parties' identity`() {
    val pdf = renderer.render(view())
    val text = text(pdf)

    assertTrue(text.indexOf("Offre de location") < text.indexOf("Offre n° OFF-2026-000042"))
    assertTrue(text.indexOf("Offre n° OFF-2026-000042") < text.indexOf("Parties"))
    assertTrue(text.indexOf("Parties") < text.indexOf("Approuvée"))
    assertTrue(text.indexOf("Approuvée") < text.indexOf("Propriété"))
    assertTrue(text.contains("Sandrine Eboa"))
    assertTrue(text.contains("buyer@example.com"))
    assertTrue(text.contains("CNI •••• 6789"))
    assertTrue(text.contains("Proprietaire Secret"))
    assertTrue(text.contains("owner@example.com"))
    assertTrue(text.contains("Passeport •••• 1234"))
    assertEquals(1, Regex("Sandrine Eboa").findAll(text).count(), "the buyer is named once, in Parties")
    assertEquals(1, Regex("Proprietaire Secret").findAll(text).count(), "the owner is named once, in Parties")
    assertFalse(text.contains("Signé électroniquement"))
    assertFalse(text.contains("Signée électroniquement"))
    assertTrue(text.contains("Ndopify"))
    assertTrue(text.contains("Signatures"))
    assertEquals(2, images(pdf))
}
```

Add the refusal assertions:

```kotlin
@Test
fun `the refused copy keeps the empty QR cell and puts the reason after the answer`() {
    val pdf = renderer.render(
        view(
            owner = ownerSignature(
                decision = "Refusée",
                tone = "refused",
                reason = "Conditions",
                comment = "Je veux un bail de 2 ans minimum.",
                qrCodeDataUri = null,
                hash = null,
            ),
        ),
    )
    val text = text(pdf)

    assertTrue(text.contains("Refusée"))
    assertTrue(text.contains("13/12/2026"))
    assertTrue(text.indexOf("Refusée") < text.indexOf("Motif : Conditions."), "the answer precedes the reason")
    assertTrue(text.contains("« Je veux un bail de 2 ans minimum. »"))
    assertEquals(1, images(pdf))
}
```

Update the relayed test to assert `declaration` and no agent name; the sale test's title to `"Offre de vente"`; the contact test to allow the masked identity and assert the full number absent:

```kotlin
assertFalse(text.contains("123456789"))
```

- [ ] **Step 7: Run the renderer tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: FAIL — the old template still prints the tenant brand and the old title, the method lines, and the buyer's name in the signature block.

- [ ] **Step 8: Port the approved prototype into `final.html` and `final.css`**

The approved prototype is [offer-pdf.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-pdf.html) (DS-5). Port these blocks and declarations, not a new design:

**Header** — replace the tenant brand / right-hand meta with:
```html
<header class="offer-final__head">
    <h1 class="offer-final__title">{{title}}</h1>
    <p class="offer-final__meta">Offre n° <span class="nowrap">{{offerNumber}}</span> · <span class="nowrap">{{documentDate}}</span></p>
</header>
```

**Answer status after *Parties*** — immediately after the parties table:
```html
{{#ownerSignature}}
<p class="offer-final__answer offer-final__answer--{{tone}}">{{decision}}</p>
{{/ownerSignature}}
```

**Parties** — the value cell gains the identity line:
```html
<td>{{#name}}{{name}}{{/name}}{{#email}}<br/>{{email}}{{/email}}{{#identity}}<br/>{{identity}}{{/identity}}</td>
```

**Signatures** — the buyer's and owner's tables each always render the QR cell, even when empty; the buyer's block prints no name and no method:
```html
<td class="signature__qr">
    {{#qrCodeDataUri}}<img src="{{qrCodeDataUri}}" width="96" height="96" alt="QR code de vérification"/>{{/qrCodeDataUri}}
</td>
<td>
    <p><strong>{{label}}</strong></p>
    <p>Signée le {{decidedAt}}</p>
    {{#hash}}<p>Empreinte du document : <span class="hash">{{hash}}</span></p>{{/hash}}
</td>
```
The owner's block:
```html
<td class="signature__qr">
    {{#qrCodeDataUri}}<img src="{{qrCodeDataUri}}" width="96" height="96" alt="QR code de vérification"/>{{/qrCodeDataUri}}
</td>
<td>
    <p><strong>{{label}}</strong></p>
    <p class="signature__answer signature__answer--{{tone}}">{{decision}} · {{decidedAt}}</p>
    {{#reason}}<p>Motif : {{reason}}.</p>{{/reason}}
    {{#comment}}<p>« {{comment}} »</p>{{/comment}}
    {{#declaration}}<p>{{declaration}}</p>{{/declaration}}
    {{#hash}}<p>Empreinte du document : <span class="hash">{{hash}}</span></p>{{/hash}}
</td>
```
The disclaimer stays at the bottom: `<p class="disclaimer">{{disclaimer}}</p>`.

**CSS** — copy these declarations, replacing the old `.offer-final__brand`, `.offer-final__meta` float/right rules,
`.offer-final__meta p` and the header's `overflow: hidden`:
```css
.offer-final__head { border-bottom: 2px solid #1d7edf; padding-bottom: 8px; margin-bottom: 16px; }
.offer-final__title { font-size: 18pt; font-weight: bold; margin: 0; }
.offer-final__meta { margin: 4px 0 0; }
.offer-final__answer { font-size: 13pt; font-weight: bold; text-align: center; margin: 16px 0; }
.signature__answer { font-weight: bold; }
.offer-final__answer--approved, .signature__answer--approved { color: #155724; }
.offer-final__answer--refused, .signature__answer--refused { color: #8b0000; }
```
Keep `.signature { width: 100%; page-break-inside: avoid; border-top: 1px solid #cccccc; padding: 8px 0; }`,
`.signature__qr { width: 110px; vertical-align: top; }`, `.signature p { margin: 2px 0; }` and `.hash`. The empty
`<td class="signature__qr">` is what keeps the two detail columns aligned (AC-5); do not conditionally remove it.
Update the existing `.offer-final h1 { margin: 0 0 4px; }` to `margin: 0` (or let the `.offer-final__title` rule
above, placed after it, override the margin).

Update the `OfferFinalMailet` KDoc's "never the owner's identity" sentence to say it is the e-mail body; the
attached PDF names both parties and prints their masked identity.

- [ ] **Step 9: Run the renderer tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: PASS.

- [ ] **Step 10: Commit**

```bash
cd modules/ndopify-server
git add src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt \
        src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt \
        src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt \
        src/main/resources/offer/final.html src/main/resources/offer/final.css \
        src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt \
        src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRendererTest.kt
git commit -m "feat(server): print the final offer PDF's header, answer and signature blocks"
```

---

### Task 3: Feed each party's mandate identity into the generated PDF

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfServiceTest.kt`

**Interfaces:**
- Consumes: `OfferPartyIdentityService.identity(mandateId: Long): String?`; `OfferFinalPdfLabels.view(..., buyerIdentity: String?, ownerIdentity: String?)`.
- Produces: the `OfferFinalPdfService` constructor gains `identityService: OfferPartyIdentityService` after `labels`; `generate` reads `offer.mandate.id!!` and `offer.listing.mandate.id!!`.

- [ ] **Step 1: Update the failing service tests**

In `OfferFinalPdfServiceTest`, add the mock and the constructor argument:
```kotlin
private val identityService = mock<OfferPartyIdentityService>()

private val service = OfferFinalPdfService(
    offerDao, signatureDao, recordService, tenantService, labels, identityService, renderer, mailet,
    storageProvider, json, clock, delayMinutes = 10, windowDays = 7,
)
```
Give the offer the two mandates:
```kotlin
private val offer = OfferEntity(
    id = 12L,
    tenantId = 1L,
    number = "OFF-2026-000042",
    mandate = MandateEntity(id = 10L),
    listing = ListingEntity(id = 101L, mandate = MandateEntity(id = 20L)),
)
```
In `stubAnswered`, add:
```kotlin
doReturn("CNI •••• 6789").whenever(identityService).identity(10L)
doReturn("Passeport •••• 1234").whenever(identityService).identity(20L)
doReturn(view).whenever(labels).view(any(), any(), any(), any(), any(), any(), any(), any())
```
Add:
```kotlin
@Test
fun `reads each party's identity from its own mandate`() {
    stubAnswered()

    service.generate(12L)

    verify(identityService).identity(10L)
    verify(identityService).identity(20L)
    verify(labels).view(
        any(), any(), any(), any(), any(), any(),
        eq("CNI •••• 6789"), eq("Passeport •••• 1234"),
    )
}
```
Import `com.wutsi.ndopify.listing.server.domain.ListingEntity` and `com.wutsi.ndopify.mandate.server.domain.MandateEntity`.

- [ ] **Step 2: Run the service tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfServiceTest`
Expected: compilation failure — the constructor has no identity service and the labels are called with six arguments.

- [ ] **Step 3: Wire the identity into `OfferFinalPdfService`**

- Add `private val identityService: OfferPartyIdentityService` after `labels`.
- In `generate`, before rendering:
  ```kotlin
  val buyerIdentity = identityService.identity(offer.mandate.id!!)
  val ownerIdentity = identityService.identity(offer.listing.mandate.id!!)
  val pdf = renderer.render(
      labels.view(offer, offer.listing, buyer, owner, tenant, documents, buyerIdentity, ownerIdentity),
  )
  ```
- Update the class KDoc: the view now names each party's masked mandate identity; the offer's status is still never read, the owner's signature row is the answer.

- [ ] **Step 4: Run the service tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfServiceTest`
Expected: PASS.

- [ ] **Step 5: Run the whole feature's tests and the verification command**

Run:
```bash
cd modules/ndopify-server
mvn test -Dtest=OfferPartyIdentityServiceTest,OfferFinalPdfLabelsTest,OfferFinalPdfRendererTest,OfferFinalPdfServiceTest
mvn verify
```
Expected: PASS; `mvn verify` also runs ktlint, the other tests and the JaCoCo gate. The `ndopify-server` tests need the local MySQL described in the root `CLAUDE.md`.

- [ ] **Step 6: Commit**

```bash
cd modules/ndopify-server
git add src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt \
        src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfServiceTest.kt
git commit -m "feat(server): feed each party's mandate identity into the final offer PDF"
```

---

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 | Task 2 `the approved copy prints the title first, then the answer and the parties' identity`; Task 2 `the tenant's name prints in the footer` |
| AC-2 | Task 2 `the approved copy…` (Parties → Approuvée → Propriété order); `the refused copy…` |
| AC-3 | Task 1 `a national identity card…`, `a passport…`, `a party without an identity…`; Task 2 parties assertions |
| AC-4 | Task 2 `the approved copy…` (names once, no method), `the refused copy…` (answer · date before Motif), Task 1/2 relayed assertions |
| AC-5 | Task 2 `the refused copy keeps the empty QR cell…` (one image, owner block present); the template's always-rendered `<td class="signature__qr">` |
| AC-6 | Task 2 relayed test (`declaration`, no agent name, no owner QR/hash) |
| AC-7 | The unchanged tests `a rental's terms`, `a sale's terms`, `a sale's property…`, `the snapshot's figures…`, `no documents…` |
| AC-8 | Existing `the QR codes are embedded and nothing is fetched`, `the full fingerprint prints and wraps`, Task 2 tenant footer; `TenantFormatter` in the labels |
| AC-9 | The approved prototype paths in the story; this plan ports it in Task 2 Step 8 |

## Self-review

- **Spec coverage:** AC-1 (Task 2), AC-2 (Task 2), AC-3 (Tasks 1–3), AC-4/AC-5/AC-6 (Task 2), AC-7 (unchanged tests), AC-8 (existing renderer tests), AC-9 (Task 2 port). No spec requirement is left without a task; the e-mail, DTOs, schema and pages are explicitly out of scope.
- **Step scan:** each step names one action and a checkable result; the port step names every declaration the template/CSS must carry, so it cannot silently drop one.
- **Type consistency:** `OfferPartyIdentityService.identity(Long)`, `OfferFinalPdfLabels.view(..., String?, String?)`, `OfferFinalPdfParty(..., identity)`, `OfferFinalPdfSignature(..., tone, declaration, ...)` are used with the same names in Tasks 1–3.
- **Review Focus:** each line maps to a test (wrong mandate: Task 3 identity args; full/short number: Task 1; names/method: Task 2; date/colour: Task 2; empty QR cell: Task 2; tenant name: Task 2; port declarations: Task 2's named list and the renderer assertions).
- **Proportion:** the plan names interfaces and test assertions; the body of each implementation is left to the implementer except where the exact copy or the mask is the specification.
