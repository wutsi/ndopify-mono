# One Final PDF to Both Customers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Once the owner has approved or refused an offer, render one final PDF of the offer — property, terms, the announced documents' figures, the buyer's signature and the owner's answer with their evidence — store it once on the offer, and e-mail it once to both customers, with the owner's identity never reproduced.

**Architecture:** `ndopify-server` only. `platform/pdf/PdfRenderer` is extracted from the signed contract's renderer (page CSS, embedded DejaVu fonts, offline user agent); `OfferFinalPdfRenderer` renders `/offer/final.html` + `/offer/final.css` from an `OfferFinalPdfView` built by `OfferFinalPdfLabels`; `OfferFinalPdfService` renders, stores, asks `OfferFinalPdfRecordService` to record the first copy on `T_OFFER` under the offer's lock and e-mails both customers through `OfferFinalMailet`; `OfferFinalPdfEventListener` runs after the owner's answer commits, and `OfferJobs.finalPdf` catches up a run lost before it. The owner's `T_OFFER_SIGNATURE` row is the answer; the offer's status is never read.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring Data JPA, Flyway on MySQL 8, Flying Saucer (`xhtmlrenderer`) + OpenPDF, Jsoup, Mustache, PDFBox (tests), MJML (`jcputney`) + Mustache, Spring events (`@Async`, `@TransactionalEventListener`), the platform `MailService` and `StorageServiceProvider`, `kotlin.test`, Mockito-Kotlin. Run from `modules/ndopify-server`.

**Spec:** story [#521](https://github.com/wutsi/ndopify-mono/issues/521) — its enriched body and grooming record are the design document (context, dependencies, risks, assumptions, AC-1..AC-13). It builds on [#516](https://github.com/wutsi/ndopify-mono/blob/design/docs/prd/001-offer-process/plans/516-server-npc-esignature-b-relays-the-offer-owner-decides.md), the open story-level prerequisite; #516 is built on #515's merged buyer signature and snapshot. **UI: no**, **Shared code: none**: no `ndopify-dto` change, no page, no download page/link. PRD-001's final-PDF annex, `docs/prd/001-offer-process/prototype/offer-pdf.html` (approved/refused), is the visual reference; the annex does not draw the sale and the relayed refusal, and its print sample uses brand webfonts and a logo the offline renderer cannot fetch. Those variants and print deviations are named in the Global Constraints, not designed again.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 | Task 6 `OfferFinalPdfServiceTest` (`stores, records and e-mails both customers`, `the same PDF for both`); Task 5 `OfferFinalMailetTest` |
| AC-2 | Task 3 `OfferFinalPdfLabelsTest` (rental terms, title, property); Task 4 `OfferFinalPdfRendererTest` (`the approved copy prints ...`) |
| AC-3 | Task 3 (reason, comment, refused disclaimer); Task 4 (`the refused copy prints the reason ...`) |
| AC-4 | Task 3 (`a relayed refusal is role-only`); Task 4 (`a relayed refusal prints no owner signature nor hash ...`) |
| AC-5 | Task 3 (owner `legalName` null, no contact); Task 4 (`no owner identity`, `no contact/IP/UA/salt`); Task 5 (`no other side's contact`) |
| AC-6 | Task 3 (`a sale's terms`, `a rental's terms`); Task 4 (`a sale's copy`); Task 3 `TenantFormatterTest` (`month`) |
| AC-7 | Task 6 (`a run that loses the record sends nothing`, `the same address gets one e-mail`); Task 7 (`two concurrent runs send one copy`) |
| AC-8 | Task 6 (`generateMissing selects the window`, `one failing offer doesn't stop the others`); Task 7 (`nothing left on the next run`) |
| AC-9 | Task 6 (`an owner without an e-mail still sends to the buyer`); Task 5 |
| AC-10 | Task 6 (`another tenant is left alone`); Task 7 (`another tenant's offer is left alone`) |
| AC-11 | Task 6 (`the frozen snapshot's documents are printed, not the live ones`) |
| AC-12 | Task 6 (`a buyer-only offer generates nothing`); Task 7 (a buyer-only offer and an expired one are left alone) |
| AC-13 | Task 1 `PdfRendererTest` (`render fetches nothing`, fonts); Task 4 (`A4, no logo, no images`, full hash) |

## Global Constraints

- **Modules:** `modules/ndopify-server` only. No `ndopify-dto` change (the owner answer and signature rows ship with #516's release; the final PDF's path/hash stay on `T_OFFER` and are never mapped to a DTO), no `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`, `ndopify-web-core`, `DESIGN.md` or root `pom.xml` change, no version bump. The story's `ndopify-dto` module line is kept as filed; the slice adds nothing to it.
- **API-3, API-5.** No wire contract changes and no endpoint. No `finalPdfUrl` field: the PDF is an e-mail attachment and its storage path is server-only.
- **SOC-1, SOC-2, SOC-4.** `PdfRenderer` renders a page; `OfferFinalPdfLabels` builds the French view; `OfferFinalPdfRenderer` renders the view; `OfferFinalPdfService` generates/stores/records/delivers one final PDF; `OfferFinalMailet` sends one e-mail; the listener and the job only trigger. The offer domain owns the lifecycle data; the endpoint layer is untouched.
- **DRY-1, DRY-4, DRY-5.** The PDF page (fonts, page CSS, offline user agent) exists once (`PdfRenderer`), shared with `SignedContractRenderer`; dates and amounts go through the server's `TenantFormatter`; document type labels through `MandateDocumentLabels`; property type through `MandateMailLabels.propertyType`; the dynamic French strings live once in `OfferFinalPdfLabels`, the fixed PDF copy once in `/offer/final.html`. The server cannot depend on Partner Central's `DocumentFieldLabels`; its `OfferFinalPdfLabels` mirrors the same field keys, which are the contract between the server's extraction and the document's presentation.
- **KISS-1, KISS-5.** Mirror the signed contract's pipeline (`SignedContractService` / `ContractSignedMailet` / `ContractJobs` / `ContractEventListener`): no new dependency, outbox, queue, endpoint, retry loop or endpoint surface; `OfferFinalPdfRecordService` is one bean whose single `@Transactional` method records the first copy under the offer's lock, as `OfferAnswerService`'s transitions do.
- **TDD-1, TDD-2, TDD-3, TDD-6.** A failing test precedes each behaviour; tests assert through the public surface and the rendered PDF's text, with `kotlin.test` assertions and `mockito-kotlin` mocks. Task 1's refactor keeps every `SignedContractRendererTest` assertion green; only its construction changes.
- **YAGNI-1, YAGNI-2.** No DTO field, download page/link, resend endpoint, admin surface, retry inside the story, dead template block or speculative configuration. The only new keys are the job's cron, delay and window.
- **DOC-2, DOC-3.** KDoc on the new classes and public methods (what the PDF carries, the owner-role rule, the first-wins rule, the error-free job); `modules/ndopify-server/CLAUDE.md`'s offer bullet, mail list, job list and configuration keys change in the same PR.
- **BIND-1.** The existing `PdfRenderer` (extracted), `StorageServiceProvider`, `MailService`, `MailBodyResolver`, `TenantService`, `LocationService`, event and scheduling patterns are used as they are; nothing is invented.
- **DATA-1, DATA-2, DATA-3, DATA-4, DATA-9.** One new forward migration `V36_0__offer-final-pdf.sql` (the next free version at implementation; renumber if another story lands first; never edit `V33_0`, `V34_0` or `V35_0`). Additive nullable columns and two indexes, no backfill; the previous release ignores them. The catch-up selection is bounded and indexed.
- **TEN-1, TEN-2, TEN-3, TEN-6.** Every storage operation runs with `TenantContext` set — by the listener (`event.tenantId`) or the job (per tenant). The offer and signature rows are tenant-scoped; the tests include a second tenant whose answer is untouched.
- **SEC-2, SEC-4, SEC-5.** Mustache escapes every interpolated value; the template is XHTML parsed by Jsoup; no personal data, e-mail, IP, user agent, salt, figure, comment or storage path in a log; log lines carry the offer id and, for a mail failure, the recipient role.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19.** The PDF goes only to the two customers; the buyer's name is printed, the owner's identity never; no contact detail, identity document, file/page/path/URL, IP address, user agent or salt is printed. The PDF is an e-mail attachment; its storage path is random and server-only, never linked in a DTO, an e-mail or a page. The e-mail subject carries no personal data. Fixtures are synthetic.
- **OPS-1, OPS-7, OPS-9, OPS-10, OPS-11.** The PDF fetches nothing (no remote image, no tenant logo). The generation is idempotent (an offer with a recorded copy is never regenerated nor re-sent), bounded (`BATCH_SIZE` = 100 per tenant and run), runs hourly with a 10-minute delay and a 7-day window, and leaves the answer's request path through an after-commit async listener; the job is the documented catch-up. A mail failure after the record is logged and does not undo the answer.
- **DS-5.** The annex's layout and hierarchy are ported; the deviations are named in the PR and here: the tenant's name replaces its logo (nothing is fetched), the signature fingerprint prints in full (the annex's ellipsis is a sample), the disclaimer is type-neutral for rental and sale, the relayed refusal is a role-only answer with no owner fingerprint, and the annex draws neither the sale nor the relayed refusal.
- **Formatting (DRY-1).** Every amount and date in the PDF and the e-mail goes through the server's `TenantFormatter`: full amounts on the PDF, the tenant's currency and periodicity, the tenant's date/time format and time zone. Document figures use full amounts (`formatter.money`), never a hard-coded `FCFA`, pattern or short K/M/G form.
- **Decisions (story).** One PDF for both customers; the owner's identity is never reproduced; the answer is the owner signature row (`OWNER_APPROVED` or `OWNER_REFUSED`, relayed included); no PDF for a buyer refusal, an expiry or a withdrawal; the e-mail is the platform's voice; the PDF is delivered only as an attachment; no DTO, page or download link.

## Review Focus

1. **The owner's identity or the listing agent's identity in the buyer's copy.** One document for both means any owner field is a leak. The owner's signature block is role-only (`legalName = null`), a relayed refusal names the agent's role only, and no party's e-mail/phone/address is printed. Pinned by Task 3's `the owner's signature carries no identity`, Task 4's `no owner identity`/`no contact, IP, UA or salt`, and Task 5's `no other side's identity or contact`.
2. **A relayed refusal printed as an owner's signature.** #516 records it with no signature hash/QR and `relayed = true`; the PDF must not invent a fingerprint or a signature sentence. Pinned by Task 3's `a relayed refusal is role-only` and Task 4's `a relayed refusal prints no owner signature nor hash and names no agent`.
3. **Duplicate copies from the listener and the job, or two concurrent runs.** The offer's first-wins record decides the one sending run; the other sends nothing; a shared address gets one e-mail. Pinned by Task 6's `a run that loses the record sends nothing`/`the same address gets one e-mail` and Task 7's `two concurrent runs send one copy`.
4. **A PDF generated from live terms or documents.** The terms are frozen on the offer at sending; the documents are the snapshot; the service must never read the mandate's current documents. Pinned by Task 6's `the frozen snapshot's documents are printed, not the live ones` and Task 3's `the snapshot's figures, never the live ones`.
5. **A PDF that fetches the tenant's logo or a remote image, or a failure undoing the answer.** The renderer fetches nothing; the listener runs after commit and catches; the job catches up. Pinned by Task 1's `render fetches nothing`, Task 4's `no logo and no images`, Task 6's `a failing generation is logged, not thrown`, and Task 7's `nothing left on the next run`.
6. **A buyer refusal, an expiry or a withdrawal producing a final PDF.** Those have no owner signature row; the listener only subscribes to the owner outcomes and the job selects the owner role. Pinned by Task 6's `a buyer-only offer generates nothing` and Task 7's buyer-only/expired cases.
7. **A hard-coded amount/date, a truncated fingerprint or a leaked storage link.** Pinned by Task 3's `TenantFormatterTest` (`month`) and `OfferFinalPdfLabelsTest` (full amounts), Task 4's `the full fingerprint prints`, Task 5's `no link, no figure`, and Task 6's record of a path, never a public URL.
8. **A later close or fall-through suppressing the answer's PDF.** The service reads the owner signature, never the offer's current status. Pinned by Task 6's `an answered offer generates whatever its later status`.

---

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/pdf/PdfRenderer.kt` — the shared PDF page: Jsoup cleaning, page CSS, DejaVu fonts, offline user agent, PDF output.
- `modules/ndopify-server/src/main/resources/pdf/fonts/` — the three DejaVu faces and their licence, moved from `contract/fonts/`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt` — keeps the QR code, the signature blocks and its own CSS; delegates the page to `PdfRenderer`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt` — the PDF's display model (rows, documents, signatures).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt` — the French labels and formatted values (terms, document figures, decision, disclaimer, property line).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRenderer.kt` — the template + PDF bytes.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRecordService.kt` — the first-wins record on `T_OFFER`, under the offer's lock.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt` — generate, store, record first, e-mail both; catch-up selection.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt` — the platform's e-mail with the PDF attached.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferFinalPdfEventListener.kt` — after the owner's answer.
- `modules/ndopify-server/src/main/resources/offer/final.html`, `final.css` — the PDF's body and print CSS.
- `modules/ndopify-server/src/main/resources/mail/offer/final.mjml` — the e-mail body.
- `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-final-pdf.sql` — the final PDF's record.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt` — `finalPdfPath`, `finalPdfHash`, `finalPdfAt`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferSignatureRepository.kt` — the catch-up selection.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt` — `finalPdf()`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt` — `month(YearMonth)`.
- `modules/ndopify-server/src/main/resources/application.yml` — `ndopify.offer.final-pdf.*`.
- Tests mirror the packages under `modules/ndopify-server/src/test/kotlin/...`; fixtures under `src/test/resources/db/test/offer/`.

---

### Task 1: Share the PDF page renderer

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/pdf/PdfRenderer.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/pdf/PdfRendererTest.kt`
- Move: `modules/ndopify-server/src/main/resources/contract/fonts/DejaVuSans.ttf`, `DejaVuSans-Bold.ttf`, `DejaVuSansMono.ttf`, `LICENSE_DEJAVU` → `modules/ndopify-server/src/main/resources/pdf/fonts/` (`git mv`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/image/ImagePreviewService.kt` (`FONT_RESOURCE = "pdf/fonts/DejaVuSans.ttf"`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt` — construction only, **no assertion changes**
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/image/ImagePreviewServiceTest.kt` — unchanged behaviour

**Interfaces:**
- Consumes: nothing new (`Jsoup`, `xhtmlrenderer`, `openpdf` already in the module).
- Produces: `com.wutsi.ndopify.platform.pdf.PdfRenderer` with `fun body(html: String): String` and `fun render(bodyXhtml: String, css: String = ""): ByteArray`; `SignedContractRenderer(mustache: MustacheFactory, pdf: PdfRenderer)` keeps `qrCode(url)` and `render(contentHtml, signatures)`.

- [ ] **Step 1: Write the failing `PdfRendererTest`**

Four tests, mirroring the signed contract's page tests:
- `render prints the body`: `"%PDF"` prefix and the body's text through PDFBox.
- `body drops scripts, comments and the mail chrome`: the `<script>`, the MSO comment and the inline `background` on `.body`/`.main-content` are gone; the text stays.
- `render embeds the DejaVu fonts`: a name with `Ŋgɛssi` and the formatter's no-break space prints.
- `render fetches nothing`: a local `HttpServer` receives no request for an `<img>` and a remote `<link>` passed to `render`.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=PdfRendererTest`
Expected: FAIL — `PdfRenderer` is unresolved.

- [ ] **Step 3: Move the fonts and extract the page**

`git mv` the four files to `src/main/resources/pdf/fonts/`. Create `PdfRenderer` with the current `SignedContractRenderer` page constants and methods: `DOTS_PER_POINT`, `DOTS_PER_PIXEL`, `FONTS` (`pdf/fonts/...`), `PAGE_CSS` (`@page A4 15mm`, `* { font-family: 'DejaVu Sans' !important; }`, `.mj-outlook-group-fix { display: block !important; }`), `body(html)` (Jsoup parse, scripts/comments removed, `.body`/`.main-content` styles removed, XML output, body HTML) and `render(bodyXhtml, css)` (parse the page, add the page CSS and the caller's CSS, add the fonts, `ITextRenderer` with `OfflineUserAgent`, `createPDF`). Move `OfflineUserAgent` and `removeComments` verbatim.

`SignedContractRenderer` keeps `SignatureBlock`, `qrCode`, `signaturesHtml` and its own `CSS` (the signatures' rules) and its `render(contentHtml, signatures)` becomes `pdf.render(pdf.body(contentHtml) + signaturesHtml(signatures), CSS)`.

- [ ] **Step 4: Fix the constructions and run the PDF suites**

`SignedContractRendererTest` initialises `SignedContractRenderer(DefaultMustacheFactory(ClasspathResolver()), PdfRenderer())`; every assertion stays. `ImagePreviewService.FONT_RESOURCE` follows the move.

Run: `cd modules/ndopify-server && mvn test -Dtest='PdfRendererTest,SignedContractRendererTest,SignedContractServiceTest,ImagePreviewServiceTest'`
Expected: PASS — the contract's real mandate template and signature blocks render exactly as before.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/pdf \
        modules/ndopify-server/src/main/resources/pdf/fonts \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/image/ImagePreviewService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/pdf/PdfRendererTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt
git commit -m "refactor(server): share the PDF page renderer" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: Record the final PDF on the offer

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-final-pdf.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRecordService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferSignatureRepository.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRecordServiceTest.kt`

**Interfaces:**
- Consumes: #516's `OfferSignatureRole.OWNER`, `OfferEntity.finalPdfPath` (new), `OfferRepository.findByIdForUpdate` (#515).
- Produces:
  - `V36_0`: `T_OFFER` adds `final_pdf_path VARCHAR(1000) NULL`, `final_pdf_hash CHAR(64) NULL`, `final_pdf_at DATETIME NULL`; `I_OFFER_final_pdf (tenant_id, final_pdf_path)`; `I_OFFER_SIGNATURE_owner (tenant_id, role, decided_at)`.
  - `OfferEntity.finalPdfPath: String? = null`, `finalPdfHash: String? = null`, `finalPdfAt: Date? = null`.
  - `OfferSignatureRepository.findOfferIdsWithoutFinalPdf(role: OfferSignatureRole, from: Date, to: Date, page: Pageable): List<Long>`:
    ```kotlin
    @Query("""
        SELECT s.offerId FROM OfferSignatureEntity s
        WHERE s.role = :role AND s.decidedAt >= :from AND s.decidedAt < :to
          AND s.offerId IN (SELECT o.id FROM OfferEntity o WHERE o.finalPdfPath IS NULL)
        ORDER BY s.decidedAt ASC, s.offerId ASC
    """)
    ```
    The signature row and the offer are both tenant-scoped, so the query runs inside the job's `TenantContext`.
  - `OfferFinalPdfRecordService` with `@Transactional fun record(offerId: Long, path: String, hash: String, at: Date): Boolean` — loads the offer with `findByIdForUpdate`, returns false when it is unknown or already has a `finalPdfPath`, otherwise saves the three fields and returns true. It never reads the offer's status.

- [ ] **Step 1: Write the failing record tests**

`OfferFinalPdfRecordServiceTest`, with a mocked `OfferRepository`:
- `record stores the first copy`: an offer with a null `finalPdfPath` → the repository saves `finalPdfPath`, `finalPdfHash`, `finalPdfAt`, returns true.
- `record keeps the first copy`: an offer with a path → no save, returns false.
- `record an unknown offer`: no save, false.
- `record ignores the offer's status`: an offer in a later closed status still records; the answer, not the status, owns the copy.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRecordServiceTest`
Expected: FAIL — the fields, the record service and the query do not exist.

- [ ] **Step 3: Write the migration, the entity fields, the record service and the query**

The migration comments explain the additive, nullable choice and the two indexes (the job's per-tenant, per-role, per-date selection; the offer's missing-copy subquery). The record service's KDoc states the first-one-wins rule and why the status is not checked.

- [ ] **Step 4: Run it and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRecordServiceTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-final-pdf.sql \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferSignatureRepository.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRecordService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRecordServiceTest.kt
git commit -m "feat(server): record an offer's final PDF" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Build the final PDF's view and labels

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt` (`month`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt` (`month`)

**Interfaces:**
- Consumes: #515's `OfferEntity` (number, listing type, price, currency, periodicity, advance, deposit, lease term, earnest money, comment, snapshot), `OfferDocument` (type, title, fields, issuedAt, expiresAt), `MandateDocumentLabels.title`, `MandateMailLabels.propertyType`; #516's `OfferSignatureEntity` (role, decision, legalName, legalEmail, decidedAt, reason, comment, relayed, signatureHash) and `OfferRefusalReason`; `LocationService.findByIdOrNull`.
- Produces:
  ```kotlin
  data class OfferFinalPdfView(
      val tenantName: String,
      val title: String,
      val documentDate: String,
      val offerNumber: String,
      val listingType: String,
      val propertyLine: String,
      val buyerName: String,
      val ownerRole: String,
      val terms: List<OfferFinalPdfRow>,
      val documents: List<OfferFinalPdfDocument>,
      val hasDocuments: Boolean,
      val buyerSignature: OfferFinalPdfSignature,
      val ownerSignature: OfferFinalPdfSignature,
      val disclaimer: String,
      val documentsNote: String,
  )
  data class OfferFinalPdfRow(val label: String, val value: String)
  data class OfferFinalPdfDocument(val type: String, val title: String?, val figures: List<String>)
  data class OfferFinalPdfSignature(
      val label: String,
      val legalName: String?,
      val decision: String?,
      val reason: String?,
      val comment: String?,
      val decidedAt: String,
      val method: String,
      val hash: String?,
      val relayed: Boolean,
  )
  ```
  `OfferFinalPdfLabels(private val locationService: LocationService)` with `fun view(offer: OfferEntity, listing: ListingEntity, buyer: OfferSignatureEntity, owner: OfferSignatureEntity, tenant: TenantEntity, documents: List<OfferDocument>): OfferFinalPdfView`; `TenantFormatter.month(value: YearMonth): String`.

- [ ] **Step 1: Write the failing label tests**

`OfferFinalPdfLabelsTest` (mock `LocationService`, a real `TenantFormatter`):
- `a rental's terms`: `Loyer mensuel` full amount with the tenant's currency and ` / mois`; `Avance`/`Caution`/`Durée du bail` as months; the comment; no `Prix`/`Arrhes`.
- `a sale's terms`: `Prix` full amount and `Arrhes`; no rental rows.
- `a pay slip's figures`: `Mois de paie : Octobre 2026`, `Salaire net : 450 000 FCFA` and `Salaire brut : …`, full amounts, the currency hidden as a row.
- `a land title's figures`: `Numéro du titre`, `Propriétaires`, `Surface : 120 m²`, `Localité`; no identity fields.
- `a proof of funds' figures`: `Compte : •••• 1234`, `Nature du montant : Solde`, `Date du relevé`, full amount.
- `the property line`: `Appartement meublé · Bonapriso, Douala · annonce n° 101`; the title falls back to the property type and the listing number when blank; the place is omitted when unknown.
- `the approved copy`: title `Offre de location — décision du propriétaire`, the owner's `legalName` is null, decision `Approuvée`, the full fingerprint, the buyer's name and fingerprint, the neutral disclaimer.
- `the refused copy`: title `… — refus du propriétaire`, decision `Refusée`, the reason label and the comment, no fingerprint on the owner's answer.
- `a relayed refusal is role-only`: method `Refus déclaré par l'agent du bien, pour le compte du propriétaire.`, no owner fingerprint, no agent name, no contact.
- `the snapshot's figures, never the live ones`: the same business label built from the frozen `OfferDocument` list has no path/URL.

`TenantFormatterTest.month`: `Octobre 2026` in `fr-CM`, `October 2026` in `en-CM`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfLabelsTest,TenantFormatterTest'`
Expected: FAIL — the classes and `month` do not exist.

- [ ] **Step 3: Implement the view and the labels**

The exact presentation rules:
- `title` / `listingType`: `Location` / `Vente` from the listing's type; `title` is `Offre de location — décision du propriétaire` / `… — refus du propriétaire` (sale uses `vente`).
- `documentDate`: `formatter.date(owner.decidedAt)`; each signature's `decidedAt`: `"${formatter.date(d)} à ${formatter.time(d)}"`.
- `ownerRole`: `Le propriétaire du bien (identité non reproduite)`.
- terms: `Loyer mensuel` (`MandateMailLabels.price(offer.price, offer.currencyCode, offer.pricePeriodicityType, formatter)`), `Avance`, `Caution`, `Durée du bail`, `Arrhes` (`formatter.money(offer.earnestMoney, offer.currencyCode)`), `Commentaire`; sale: `Prix`, `Arrhes`, `Commentaire`.
- documents: type through `MandateDocumentLabels.title`; the title omitted when blank or equal to the type; figures `label : value` in the field order, with `currency` hidden, dates through `formatter.date(LocalDate)`, `payMonth` through `formatter.month(YearMonth)`, `amount`/`grossSalary`/`netSalary` through `formatter.money(amount, documentCurrency ?: tenant.currencyCode)`, `amountKind` `BALANCE`/`CERTIFIED` → `Solde`/`Attesté`, `accountLast4` masked `•••• 1234`, `surface` `"$value m²"`; an unknown key reads `Autre donnée`. The field labels are the server's French map for the non-identity types (`number` is the identity's, so the land title's is `Numéro du titre`; identity types are excluded by the offer).
- signatures: buyer `Accord de l'acheteur`, `legalName` = buyer's, `method` `Signé électroniquement depuis le lien reçu par e-mail, après vérification par code.`, hash = buyer's full `signatureHash`; owner `Décision du propriétaire`, `legalName` null, decision `Approuvée`/`Refusée`, reason `Prix`/`Conditions`/`Bien indisponible`/`Autre` (`UNKNOWN` → null), method `Signée électroniquement …` for an approval, `Réponse donnée depuis le lien reçu par e-mail, après vérification par code.` for the owner's own refusal, `Refus déclaré par l'agent du bien, pour le compte du propriétaire.` for a relayed refusal, hash only for the approval.
- `disclaimer`: approved `Document généré par Ndopify. Une copie est envoyée à chaque client. Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location ni un contrat de vente.`; refused adds `Le refus met fin à cette offre ; l'agent de l'acheteur peut en proposer une nouvelle.` before `Ce document en est le relevé…`.
- `documentsNote`: `Données extraites des documents du mandat. L'original a été présenté en main propre ; aucune pièce d'identité n'est incluse.`

- [ ] **Step 4: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfLabelsTest,TenantFormatterTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfView.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabels.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfLabelsTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt
git commit -m "feat(server): build the final offer PDF's view" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 4: Render the final PDF

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRenderer.kt`
- Create: `modules/ndopify-server/src/main/resources/offer/final.html`, `offer/final.css`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRendererTest.kt`

**Interfaces:**
- Consumes: Task 1's `PdfRenderer.body`/`render`; Task 3's `OfferFinalPdfView`.
- Produces: `OfferFinalPdfRenderer(private val mustache: MustacheFactory, private val pdf: PdfRenderer)` with `fun render(view: OfferFinalPdfView): ByteArray`.

- [ ] **Step 1: Write the failing renderer test**

`OfferFinalPdfRendererTest` (the real renderer, `DefaultMustacheFactory(ClasspathResolver())`, `PdfRenderer`; PDFBox text with newlines removed):
- `the approved copy prints the property, terms, documents and both signatures`: tenant name, `Offre n° OFF-2026-000042`, `Location`, the property line, `Loyer mensuel`/`235 000 FCFA / mois`, `Documents`, `Bulletin de paie`, `Salaire net : 450 000 FCFA`, `Accord de l'acheteur`, the buyer's name, `Décision du propriétaire`, `Approuvée`, the two full fingerprints, the neutral disclaimer.
- `the refused copy prints the reason and the comment`: `Refusée`, `Conditions`, the comment, no `Approuvée`.
- `a relayed refusal prints no owner signature nor hash and names no agent`: the relay sentence, the buyer's fingerprint, no owner fingerprint, no `Kim Possible` (the relaying agent's test name).
- `a sale's copy prints the price and the arrhes`: `Offre de vente`, `Prix`, `Arrhes`, no `Loyer mensuel`.
- `no owner identity`: the owner's test name is absent; the buyer's name present; `Le propriétaire du bien (identité non reproduite)` present.
- `no contact, IP, UA or salt`: none of the test values print.
- `no logo and no images`: zero image XObjects, and a local `HttpServer` receives no request for an `<img>` in the view's context (the template has none).
- `the full fingerprint prints and wraps`: `"a".repeat(64)` present after removing newlines.
- `a long comment still renders`: 1 000 characters, the first 40 present, the PDF readable.
- `no documents prints the empty note`: `Aucun document annoncé.`; the documents note stays.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: FAIL — the renderer, the template and the CSS do not exist.

- [ ] **Step 3: Implement the template, the CSS and the renderer**

`final.html` is a body-only XHTML fragment: `<article class="offer-final">`; a head with the tenant name, `Offre n° {{offerNumber}} · {{listingType}}` and `Document final · {{documentDate}}`; an `h1` `{{title}}`; the property line; `Parties` (`Acheteur` `{{buyerName}}`, `Propriétaire` `{{ownerRole}}`); `Conditions de l'offre` as a table of `{{#terms}}{{label}}`/`{{value}}`; `Documents` with the note, `{{#hasDocuments}}<ul>{{#documents}}…{{/documents}}</ul>{{/hasDocuments}}` and `{{^hasDocuments}}Aucun document annoncé.{{/hasDocuments}}`; `Signatures et preuves` with the buyer's block and the owner's block (`{{#legalName}}`, `{{#decision}}`, `{{#reason}}`, `{{#comment}}`, `{{#hash}}`); `{{disclaimer}}`. No image, no link, no `url()`.

`final.css` styles the sheet like the annex (`h1`, `h2`, a two-column table, `.signature` with `page-break-inside: avoid`, `.hash` in `DejaVu Sans Mono` 8 pt with `word-wrap: break-word`, `.disclaimer` 8 pt `#555555`, `.note`), with no `@page` and no `font-family` on `*`: those are `PdfRenderer`'s. The brand webfonts are not fetched; DejaVu is the page's face.

`OfferFinalPdfRenderer.render` compiles `/offer/final.html` with the view's context (the view's fields; the list sections), reads `/offer/final.css` from the classpath and returns `pdf.render(pdf.body(html), css)`.

- [ ] **Step 4: Run it and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferFinalPdfRendererTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRenderer.kt \
        modules/ndopify-server/src/main/resources/offer/final.html \
        modules/ndopify-server/src/main/resources/offer/final.css \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfRendererTest.kt
git commit -m "feat(server): render the final offer PDF" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 5: E-mail the final PDF

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/final.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailetTest.kt`, `OfferFinalTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferEntity`, #516's `OfferSignatureEntity`, `OfferSignatureRole`, `OfferSignatureDecision`, `TenantService`, `MailService`, `MailBodyResolver`, `EmailAttachment`.
- Produces: `OfferFinalMailet.send(offer: OfferEntity, recipient: OfferSignatureEntity, role: OfferSignatureRole, owner: OfferSignatureEntity, attachment: EmailAttachment)`; `TEMPLATE = "/mail/offer/final.mjml"`.

- [ ] **Step 1: Write the failing mailet and template tests**

`OfferFinalMailetTest` (mirror `OfferSentMailetTest`):
- `the buyer's approved copy`: recipient is the buyer's `legalEmail`/`legalName`; subject `Ndopify: le document final de l'offre n° OFF-2026-000042`; attachment `offre-OFF-2026-000042.pdf`, `application/pdf`, the same bytes; the resolver is called with `buyer = true`, `approved = true`; no owner name.
- `the buyer's refused copy`: `refused = true`; no agent/owner name.
- `the owner's approved copy`: `owner = true`, `approved = true`; the owner's name.
- `the owner's relayed refusal`: `relayed = true`; the wording says the agent declared it for the owner's account; no agent name.
- `no link, no figure`: the body has no `href`/`button`/amount; the logo `src` alone is not a link.

`OfferFinalTemplateTest` renders the real template: the buyer's/owner's wording, `document final`, `pièce jointe`, no `http` other than the logo `src`, no other side's identity or contact.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalMailetTest,OfferFinalTemplateTest'`
Expected: FAIL — the mailet and the template do not exist.

- [ ] **Step 3: Implement the mailet and the template**

The subject is the tenant's name and the offer number only. The body opens `Bonjour **{{recipient_name}}**`; the paragraph per flag:
- buyer/approved: `le propriétaire a approuvé l'offre n° … pour le bien …`; buyer/refused: `l'offre n° … pour le bien … a été refusée.`
- owner/approved: `vous avez approuvé l'offre n° …`; owner/refused: `vous avez refusé l'offre n° …`; owner/relayed: `votre agent a déclaré le refus de l'offre n° … pour votre compte.`
Then `Vous trouverez le document final en pièce jointe, pour l'archiver ou l'imprimer.` and `L'équipe {{tenant_name}}`. The tenant logo/divider and `mail/fragments/styles.mjml` are reused; no button, no WhatsApp reply, no agent footer. French copy, no link.

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalMailetTest,OfferFinalTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailet.kt \
        modules/ndopify-server/src/main/resources/mail/offer/final.mjml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferFinalTemplateTest.kt
git commit -m "feat(server): e-mail the final offer PDF" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 6: Generate it on the owner's answer

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferFinalPdfEventListener.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfServiceTest.kt` (generation cases added here)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferFinalPdfEventListenerTest.kt`

**Interfaces:**
- Consumes: Task 2's entity fields, query and `OfferFinalPdfRecordService`; Task 3's view/labels; Task 4's renderer; Task 5's mailet; `OfferRepository.findById`; `OfferSignatureRepository.findByOfferIdOrderByDecidedAtAsc`; `TenantService`; `StorageServiceProvider`; `JsonHelper`; `OfferSnapshot`; `Clock`; #516's `OfferAnsweredEvent` and `OfferAnswerOutcome.OWNER_APPROVED`/`OWNER_REFUSED`.
- Produces:
  - `OfferFinalPdfService.generate(offerId: Long): String?` — the storage path of the copy this run recorded, else null; `generateMissing(): Int`; `BATCH_SIZE = 100`.
  - `OfferFinalPdfEventListener.onAnswered(event: OfferAnsweredEvent)` — `@Async @TransactionalEventListener(phase = AFTER_COMMIT)`.

- [ ] **Step 1: Write the failing generation and listener tests**

`OfferFinalPdfServiceTest` (mocked `OfferRepository`, `OfferFinalPdfRecordService`, `OfferSignatureRepository`, `TenantService`, `OfferFinalPdfRenderer`, `OfferFinalMailet`, `OfferFinalPdfLabels`, `Clock`; a real `JsonHelper` and the `SignedContractServiceTest`'s `FakeStorage`):
- `stores, records and e-mails both customers`: an `OWNER_APPROVED` offer with buyer/owner signatures; the storage holds `offer/12/OFF-2026-000042-<32 hex>.pdf` with `application/pdf`; `recordService.record` is called with the path/hash; the mailet is called for the buyer and the owner with the same `EmailAttachment`.
- `the same PDF for both`: both mailet calls receive the same attachment bytes/name.
- `the frozen snapshot's documents are printed, not the live ones`: the offer's snapshot has a document; the labels receive that document, never the mandate's current one.
- `a buyer-only offer generates nothing`: no owner signature → null, no render/store/mail.
- `a run that loses the record sends nothing`: `recordService.record` returns false → no mail, null, and the just-stored object is deleted.
- `an owner without an e-mail still sends to the buyer`: the owner's `legalEmail` blank → one mail to the buyer.
- `the same address gets one e-mail`: the buyer/owner share an address → one mail.
- `a failing mail doesn't undo the record and doesn't stop the other customer`: the mailet throws for the buyer → the owner is still called, the path returned, no exception.
- `an answered offer generates whatever its later status`: the offer's status is a later closed status and the owner signature exists → still generated (the service never reads the status).
- `a relayed refusal is generated`: the owner row is `REFUSED`, `relayed = true`, no hash → rendered and sent.
- `generateMissing selects the window`: mock `findOfferIdsWithoutFinalPdf(OWNER, now-7d, now-10m, page(0,100))` → each id generated once.
- `one failing offer doesn't stop the others`: the first throws, the second is generated, the count is 1.

`OfferFinalPdfEventListenerTest` (mirror `OfferEventListenerTest`):
- `an owner approval generates`: `TenantContext` 1 and a KV logger set, `generate(12)` called, `success = true`, both removed.
- `an owner refusal generates`.
- `a buyer signature, a buyer refusal and an expiry do nothing`: `generate` never called.
- `a failing generation is logged, not thrown`: the service throws → the listener returns and removes the context.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfServiceTest,OfferFinalPdfEventListenerTest'`
Expected: FAIL — the service and the listener do not exist.

- [ ] **Step 3: Implement the service and the listener**

`generate(offerId)`:
1. `offerDao.findById(offerId)` → null when unknown.
2. `offer.finalPdfPath != null` → null (already generated).
3. `signatureDao.findByOfferIdOrderByDecidedAtAsc(offerId)`; the buyer is `role = BUYER, decision = SIGNED`; the owner is `role = OWNER` with `decision = SIGNED/REFUSED`; a missing one → null (the answer is not recorded).
4. `tenantService.findById(offer.tenantId!!)`; `documents = OfferSnapshot.read(offer.snapshot, json)?.documents ?: emptyList()`.
5. `val view = labels.view(offer, offer.listing, buyer, owner, tenant, documents)`; `val pdf = renderer.render(view)`.
6. `val path = "offer/${offer.id}/${offer.number}-${token()}.pdf"`; `storage.store(path, ByteArrayInputStream(pdf), "application/pdf")`; `val hash = DigestUtils.sha256Hex(pdf)`.
7. `if (!recordService.record(offerId, path, hash, Date(clock.millis()))) { storage.delete(path); return null }` — a losing run removes its own object, so exactly one copy is stored.
8. `send(offer, buyer, owner, pdf)`; return `path`.

`send`: `EmailAttachment("offre-${offer.number}.pdf", pdf, "application/pdf")`; recipients `[buyer to BUYER, owner to OWNER]`, blank `legalEmail` skipped (logged with the role only), distinct by `legalEmail.trim().lowercase()`; each `mailet.send(offer, recipient, role, owner, attachment)` in a `try/catch` that logs `Offer#<id> - Unable to e-mail the final PDF to <role>` (ids only) and continues.

`generateMissing`: `val now = clock.millis(); val ids = signatureDao.findOfferIdsWithoutFinalPdf(OWNER, Date(now - windowDays*86400000), Date(now - delayMinutes*60000), PageRequest.of(0, BATCH_SIZE)); return ids.count { id -> try { generate(id) != null } catch (ex) { LOGGER.warn("Offer#$id - Unable to generate the final PDF", ex); false } }`.

`OfferFinalPdfEventListener.onAnswered`: if `event.outcome !in setOf(OWNER_APPROVED, OWNER_REFUSED)` return; otherwise the same thread setup as `OfferEventListener.onAnswered`: `DefaultKVLogger`, `KVLoggerThreadLocal`, `TenantContext.set(event.tenantId)`, log `event`/`tenant_id`/`offer_id`/`outcome`/`final_pdf`, call `service.generate(event.offerId)`, log `success = path != null`, catch into the logger, `finally` remove both.

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferFinalPdfServiceTest,OfferFinalPdfEventListenerTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferFinalPdfEventListener.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferFinalPdfServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferFinalPdfEventListenerTest.kt
git commit -m "feat(server): generate the final offer PDF on the owner's answer" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 7: Catch up the missing copies

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobsTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/GenerateOfferFinalPdfJobTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OfferFinalPdfJob.sql`

**Interfaces:**
- Consumes: Task 6's `generateMissing`; the `ContractJobs.forEachTenant` pattern; `TenantService`.
- Produces: `OfferJobs.finalPdf()`; `ndopify.offer.final-pdf.cron` (`0 0 * * * ?`), `.delay-minutes` (10), `.window-days` (7).

- [ ] **Step 1: Write the failing job tests**

`OfferJobsTest` (extend the existing class; the constructor gains `OfferFinalPdfService`):
- `finalPdf - each active tenant, with its tenant set`: `generateMissing` called for 1 and 2, return counts, contexts removed.
- `finalPdf - a failing tenant doesn't stop the others`.

`GenerateOfferFinalPdfJobTest` (`@SpringBootTest` as `GenerateSignedContentJobTest`, `@Sql([clean, OfferFixtures, OfferFinalPdfJob])`, a `@TempDir` local storage, `@MockitoBean OfferFinalPdfRenderer` returning `"%PDF"`, `@MockitoBean OfferFinalMailet`):
- `generates the missing copies of each tenant`: only the offers with an owner signature, no `final_pdf_path`, inside the window and past the delay get one; the file exists; the paths are read with `JdbcTemplate`, not the repository; the buyer and owner each received one mail.
- `nothing left on the next run`: the second run stores nothing and sends nothing more.
- `another tenant's offer is left alone`: tenant 2 keeps a null path.
- `a buyer-only or expired offer is left alone`: no owner signature → no copy.
- `two concurrent runs send one copy`: two threads call `service.generate(id)` behind a `CountDownLatch` released once both are inside the mocked renderer; exactly one non-null path and one mail per recipient.
- `a mail failure leaves the copy recorded`: the mailet throws; the path is stored; the run doesn't fail.

The fixture `OfferFinalPdfJob.sql`: tenant 1 with two answered offers (approved/refused) 2 h ago, one answered 20 min ago (inside the delay), one answered 10 days ago (outside the window), one already with `final_pdf_path`, one buyer-only; tenant 2 with one answered offer. Synthetic parties, mandates, listings and offers, no contact detail in the names beyond the fixture's e-mails.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferJobsTest,GenerateOfferFinalPdfJobTest'`
Expected: FAIL — `finalPdf`, the config keys and the fixture's selection do not exist.

- [ ] **Step 3: Implement the job and the keys**

`OfferJobs` takes `OfferFinalPdfService` and adds:
```kotlin
@Scheduled(cron = "\${ndopify.offer.final-pdf.cron}")
fun finalPdf() {
    forEachTenant("finalPdf") { finalPdfService.generateMissing() }
}
```
`application.yml`, under `ndopify.offer` after `expire`:
```yaml
        final-pdf:
            cron: "0 0 * * * ?"            # Every hour: the final PDFs a lost run did not generate
            delay-minutes: 10              # Not before 10 minutes after the answer, the listener's time
            window-days: 7                 # Given up 7 days after the answer (logged on each run until then)
```

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferJobsTest,GenerateOfferFinalPdfJobTest'`
Expected: PASS (local MySQL and the test harness).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt \
        modules/ndopify-server/src/main/resources/application.yml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobsTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/GenerateOfferFinalPdfJobTest.kt \
        modules/ndopify-server/src/test/resources/db/test/offer/OfferFinalPdfJob.sql
git commit -m "feat(server): catch up the missing final offer PDFs" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 8: Documentation and whole-change verification

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the `offer` bullet's final-PDF paragraph; the mail list; the scheduled-jobs list; the `ndopify.offer.final-pdf.*` keys)

- [ ] **Step 1: Document the final PDF**

In the offer bullet: the answer's one PDF (property, terms, snapshot figures, the buyer's signature and the owner's answer, the owner's identity never reproduced, a relayed refusal without an owner fingerprint), storage `offer/{offerId}/{number}-{token}.pdf` with its path/hash/at first-one-wins on `T_OFFER` (server-only), the `OfferFinalPdfEventListener` on `OWNER_APPROVED`/`OWNER_REFUSED`, the e-mail to both customers in the platform's voice, and `OfferJobs.finalPdf` (hourly, the 10-minute delay and the 7-day window); the `mail/offer/final.mjml` in the mail paragraph; the keys with their defaults.

- [ ] **Step 2: Run the module's full verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — ktlint, every test (local MySQL, SMTP/GreenMail harness) and the JaCoCo gate.

- [ ] **Step 3: Walk the flow with the real server, JavaScript off at 390 px where a page is involved**

As an agent, create and send a rental offer; as the owner, approve it from the e-signature link; Mailpit receives one e-mail to the buyer and one to the owner, each with the same `offre-<number>.pdf`; open the PDF: property, terms, the pay slip's full figures, the buyer's signature and the owner's approval, no owner name/contact, the tenant's formats. Repeat a sale (Prix/Arrhes), an owner refusal with a reason and *Précisions*, and a relayed refusal (the PDF says the agent declared it for the owner, no agent name, no owner hash). Re-run `OfferJobs.finalPdf` and confirm no second e-mail. Check the signed contract's PDF still renders.

- [ ] **Step 4: The PR description**

Say: no DTO release (the #516 contract is the last one consumed); the migration version; the `ndopify.offer.final-pdf.*` keys; the approved PRD annex and every deviation (tenant name instead of logo, full fingerprint, neutral disclaimer, sale, relayed refusal, no QR); the BIND-1 note (no data-classification or provider register exists); the definition-of-done checklists with a `Deviation:` line for any MUST not followed.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): record the final offer PDF" -m "Refs #521" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

## Self-Review

- **Spec coverage:** AC-1 → Task 6 (generate/send both) and Task 5 (the e-mail); AC-2 → Task 3 (labels) and Task 4 (approved copy); AC-3 → Task 3/4 (refused); AC-4 → Task 3/4 (relayed); AC-5 → Task 3/4/5 (owner identity, no contact, no evidence); AC-6 → Task 3/4 (sale/rental, formatter); AC-7 → Task 6/7 (first-wins, one e-mail); AC-8 → Task 6/7 (generateMissing, job); AC-9 → Task 6 (blank address); AC-10 → Task 6/7 (tenant); AC-11 → Task 6 (snapshot); AC-12 → Task 6/7 (buyer-only/expired); AC-13 → Task 1/4 (PdfRenderer, no fetch, full hash). The story's dependencies/risks/assumptions are the Global Constraints and the Review Focus.
- **Type consistency:** `OfferFinalPdfView`/`Row`/`Document`/`Signature` (Task 3) are consumed by the renderer (Task 4) and the service (Task 6); `OfferFinalPdfService.generate(offerId): String?`, `generateMissing(): Int`, `BATCH_SIZE` and `OfferFinalPdfRecordService.record(offerId, path, hash, at): Boolean` are used by the listener/job (Tasks 6–7); `OfferFinalPdfRenderer.render(view)`, `OfferFinalPdfLabels.view(...)`, `OfferFinalMailet.send(...)`, `OfferSignatureRepository.findOfferIdsWithoutFinalPdf(role, from, to, page)` and `OfferEntity.finalPdfPath/finalPdfHash/finalPdfAt` are used with those exact names throughout.
- **Review Focus:** each line names its test in the owning task: the owner-identity leak (Task 3/4/5), the relayed refusal (Task 3/4), duplicate copies (Task 6/7), the frozen snapshot (Task 6), the remote fetch/failure (Task 1/4/6/7), the buyer-only/expired cases (Task 6/7), the hard-coded money/truncated hash/link (Task 3/4/5/6), and the later status (Task 6).
- **Proportion:** the plan is longer than the story because the story touches a shared PDF pipeline, a new print template, a two-recipient delivery and a catch-up job; the steps carry signatures, exact French copy and test names, not function bodies.
