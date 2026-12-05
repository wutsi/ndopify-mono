# An Agent Drafts an Offer on a Published Property — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A buyer's agent records a proposal on a tenant PUBLISHED listing from an APPROVED SEARCH mandate, as a numbered DRAFT in the mandate's *Offres*, with the listing's terms, a comment and 0..5 of the mandate's extracted (never identity) documents; he can edit or delete the draft, and one non-deleted offer per mandate × listing is enforced.

**Architecture:**
- `ndopify-dto` gains a new `offer` package (the offer, its summary, its requests/responses, `OfferStatus`) and four error codes. It is released first.
- `ndopify-server` gains a new `offer` domain: `T_OFFER`, `T_OFFER_DOCUMENT` and `T_OFFER_SEQUENCE`; an `OfferEntity` referencing the search mandate, the listing and the mandate document ids; an `OFF-<year>-<sequence>` number per tenant and year; a service that validates the mandate/listing/terms/documents, enforces one non-deleted offer per mandate × listing under the mandate's lock, and returns the documents' **current** extracted figures, never a page, path or URL.
- `ndopify-partner-central` gains `ui/offer/`: the mandate page's *Offres* section, a property picker, the offer form (create/edit), the draft page and the server-rendered deletion. It reuses the existing listing-card, review and badge components; no new DESIGN.md component or token.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `RestClient`/`MockRestServiceServer`, Node/esbuild for the CSS bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/514 — the enriched story is the design artifact (AC-1 to AC-16). Approved prototype (on the default branch with this plan, the baseline to port — never design again): `docs/prd/001-offer-process/prototype/` — `offer-picker.html` (new), `offer-form.html`, `mandate-search.html`, `offer-a.html`, `index.html`, `README.md`, `assets/css/app.css`, plus the later-story pages adjusted only for the number/document consistency.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-2 | Task 6: `MandateOfferViewsTest`, `MandateTemplateTest` (`shows the Offres section on an approved search only`, `thread lists the offers newest first`, `offers unavailable is not an empty list`), `MandateControllerTest` |
| AC-3 | Task 6: `OfferControllerTest` (`picker lists the published listings of the mandate's type`, `picker marks own listings`, `picker defaults to the mandate's city and widens to all cities`, `picker empty`, `picker unavailable`), `OfferPickerTemplateTest` |
| AC-4 | Task 7: `OfferRulesTest` (`prefills a rental from the listing`, `prefills a sale from the listing`), `OfferTemplateTest` |
| AC-5 | Task 7: `OfferRulesTest` (`offers only extracted non-identity documents`), `OfferTemplateTest` (`no identity document`, `no documents state`) |
| AC-6 | Task 7: `OfferControllerTest` (`creates a numbered draft`, `draft page shows only Modifier and Supprimer`), Task 3: `CreateOfferEndpointTest` (`creates a numbered draft`) |
| AC-7 | Task 7: `OfferRulesTest` (`errors`), `OfferControllerTest` (`server refusal keeps the answers`), Task 3/4 endpoint 400 tests |
| AC-8 | Task 7: `OfferControllerTest` (`edits the same offer`, `stale version shows the answers`), `OfferTemplateTest` (`property is read-only on edit`) |
| AC-9 | Task 7: `OfferControllerTest` (`delete confirmation posts`, `deletes and returns to the mandate`), `OfferTemplateTest` (`delete is a POST form`) |
| AC-10 | Task 3: `CreateOfferEndpointTest` (`rejects a second offer on the same listing`, `accepts a new offer after deletion`), Task 7: `OfferControllerTest` (`conflict points to the existing offer`) |
| AC-11 | Task 3: `CreateOfferEndpointTest` (`rejects an unapproved mandate`, `rejects an unpublished listing`, `rejects another type`, `unknown mandate/listing`), Task 4: `UpdateOfferEndpointTest` |
| AC-12 | Task 3/4: the endpoint access tests and `MandateAccessServiceTest` (`ensureIsAgent refuses an admin`, `refuses another agent`); Task 3: `GetOfferEndpointTest` / `SearchOfferEndpointTest` tenant tests |
| AC-13 | Task 3: `CreateOfferEndpointTest` (`rejects an identity document`, `a foreign document`, `a non-extracted document`), Task 4 update tests |
| AC-14 | Task 3: `GetOfferEndpointTest` (`returns the live figures`, `never carries a page, path or URL`), `OfferMapperTest` |
| AC-15, AC-16 | Task 7: `OfferTemplateTest` / `OfferPickerTemplateTest` (no JS: real forms, labels, errors, full amounts, 390 px CSS); Task 8 manual walk |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched; `DESIGN.md` is untouched (the picker is a page composition over `.card`, the existing list-card order and the shipped tokens).
- **API-1, API-2, API-3, API-4, API-5:** a new `com.wutsi.ndopify.offer.dto` package; no existing DTO changes. All new fields have defaults; `OfferStatus` starts with `UNKNOWN, DRAFT` only. The server never exposes an entity, column, storage path, page or URL. Error codes are stable, grouped by entity, and checked in the order the service KDoc lists. The DTO is merged and released, and `<ndopify-dto.version>` is bumped, before the server and Partner Central build against it (Task 2 is the gate).
- **DATA-1, DATA-2, DATA-3, DATA-4:** one new script, `V33_0__offer.sql` (the next free version at implementation time; renumber if another story lands first, never edit an applied script). `T_OFFER`, `T_OFFER_DOCUMENT` and `T_OFFER_SEQUENCE` carry `tenant_id`; `T_OFFER` has `UNIQUE(tenant_id, number)` and the indexes `(tenant_id, mandate_id)` and `(tenant_id, mandate_id, listing_id)`. No backfill: the previous release's code ignores the tables.
- **TEN-1, TEN-2, TEN-5, TEN-6:** `OfferEntity` is `@TenantId`. The mandate, listing and documents are resolved through tenant-filtered repositories; a foreign id is not found, never written. The endpoint tests run a second tenant for the mandate, the listing and the offer.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7:** reads are the search mandate's agent or an admin; creates, updates and deletes are the search mandate's agent **only** (PRD-001 §7: an admin acts on nothing). Another agent is 403 `MANDATE_ACCESS_DENIED`; an unknown offer is 404 `OFFER_NOT_FOUND`; the tests call each route with no token and with an insufficient one.
- **SEC-1, SEC-4, SEC-5:** validate at the edge (price, lease term, advance/deposit, comment, document ids, listing/mandate type); errors name a code and a parameter, never an internal or a value. No document's path, page, storage URL, raw `data` JSON or extracted value reaches a log or an error.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the offer references the mandate documents by id and projects only type, title, `fields`, `issuedAt` and `expiresAt`; the file, pages and paths are never copied nor served. Access follows the mandate's agent and an admin. Logs carry ids and statuses only. Fixtures are synthetic; no real person, contact detail or identity document. **BIND-1:** the repository has no data-classification or provider register to update; report that in the PR, do not invent one.
- **SOC-1, SOC-2, SOC-3, SOC-4; DRY-1, DRY-4:** the new server domain is `offer/server/{endpoint,service,dao,domain,mapper}`; the NPC feature is `ui/offer/`; shared page infrastructure stays in the existing fragments and `offers.css` (never copied into a page). The number format is one generator (`OfferNumberGenerator`), the currency and date formats are the module's `TenantFormatter`, and the identity set is `OwnershipDocumentTypes.IDENTITY` on the server; the NPC mirrors it once in `MandateDocumentRules.IDENTITY` for display (the server stays authoritative).
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one `OfferEntity` with nullable rental/sale fields; `OfferStatus` only `DRAFT`; no `OFFER_NOT_DRAFT`, no notification, no e-mail, no PDF, no public listing change. Reuse `.card`, `.review`, `.status-tag`, `.alert`, `.mandate-panel`, `.choices`, `.empty-state`, `.btn--danger`, `.form__actions`; no new component, hex, size, radius or spacing.
- **TDD-1, TDD-2, TDD-3:** write the failing test first; tests go through the endpoints, the rules, the controllers (MockMvc) and the rendered templates (real Thymeleaf), with `kotlin.test` and mockito-kotlin. Never assert private internals.
- **DOC-2, DOC-3:** KDoc on the DTOs, the service (error order), `OfferNumberGenerator`, `MandateAccessService.ensureIsAgent`/`isAgent` and the NPC views/rules. `modules/ndopify-dto/CLAUDE.md`, `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-partner-central/CLAUDE.md` change in the same PR.
- **WEB-1, WEB-2, WEB-3, WEB-5:** every page and action works without JavaScript; forms post and redirect with an outcome flash; the server re-checks every rule; one column at 390 px; French copy and the tenant's formatter, never a hard-coded pattern or currency.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-5:** semantic landmarks, a real label per control, keyboard order, visible focus, text errors next to the field and in the step's summary, the user's answers kept on refusal, no colour-only status.
- **DS-1, DS-2, DS-3, DS-5, DS-6:** port the approved prototype's markup, copy and CSS; design every state (default, empty, loading, error, success, partial, denied); the deletion is two steps with a `btn--danger` submit, never a JavaScript `confirm()`. Two named deviations from the approved prototype, both stated in the PR: (1) `DS-4`/truth — the production *Offres* intro reads « Un brouillon reste modifiable et supprimable. » (the « jusqu'à son envoi » clause is dropped because this slice has no send action); (2) the *Brouillon* badge is `warning`, not `neutral`, because the agent has something to do (DESIGN.md's tone table) — a rule correction, not a redesign.
- **OPS-1:** the new `NdOfferClient` and the listing-picker search use the module's Spring `RestClient.Builder`; the `spring.http.clients.*` timeouts (5 s / 30 s) apply, as for every existing client. No new dependency or configuration key.

## Review Focus

1. **Two creates for the same mandate × listing race.** The existence check is not a database constraint (a terminal offer must stay for a later story), so it runs **after `MandateRepository.findByIdForUpdate(mandateId)`**; delete takes the same lock. The second transaction sees the first's committed row and answers 409 `OFFER_ALREADY_EXISTS`. Pinned by Task 3's sequential `rejects a second offer on the same listing`; the lock itself is reviewed in the PR (a two-thread race test is flaky in CI and is not added).
2. **A document replaced, re-read or deleted after the offer was saved.** The read resolves the mandate's current document: its figures change, and a vanished document is left out. The offer never falls back to a stored copy and never fails the page. Pinned by Task 3's `returns the live figures` and `leaves out a deleted document`.
3. **A hand-edited document id: identity, another mandate's, or not extracted.** The server refuses all three with a 400 on `documentIds` and writes nothing, even though the form only renders eligible ones. Pinned by Task 3's three document tests and Task 4's update test.
4. **The admin.** An admin reads an offer (its figures included) but every write is 403 `MANDATE_ACCESS_DENIED`; `Offer.documentIds` is empty for an admin. Pinned by `MandateAccessServiceTest` and the endpoint access tests.
5. **The listing moved on between the picker and the save.** A listing SOLD/RENTED/withdrawn after it was picked is 409 `LISTING_NOT_PUBLISHED`; the form re-renders its locked view with the way back, never a 500 or a draft on a dead listing. Pinned by Task 3's `rejects an unpublished listing` and Task 7's `listing-unpublished` test.

---

### Task 1: Port the approved prototype into the standing prototype

**Files:**
- Create: `modules/ndopify-partner-central/src/main/html/v2/offer/pick.html` (from `docs/prd/001-offer-process/prototype/offer-picker.html`)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/new.html` (from `offer-form.html`: the approved form, `listing`/`offer` samples, edit state; remove the old accepted-match flow and its identity documents)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html` (from `offer-a.html`: the approved draft states, sheets and delete confirmation; keep the later-story state samples already there, aligned only for the number/document types)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html` (the *Offres* section: a *Brouillon* row, *Faire une offre* to `/offer/pick.html`, the deleted/unsigned states; keep the existing sections)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css` (the picker's layout rules from the prototype's `app.css`; tokens only), `v2/README.md` (the #514 record: screens, states, journey/critique note)

**Interfaces:**
- Consumes: the approved prototype; the standing prototype's header, user menu, asset paths and `partner-central.css`.
- Produces: the standing prototype's pages the production templates will mirror: `v2/offer/pick.html`, `v2/offer/new.html`, `v2/offer/show.html`, the mandate page's *Offres* section.

- [ ] **Step 1:** Replace the standing `v2/offer/new.html` with the approved `offer-form.html` markup adapted to the standing prototype's `<header>`/`<footer>`, `assets/` paths and `data-page` values. Keep the approved states (`rental`, `sale`, `errors`, `no-documents`, `edit`, `edit-sale`, `changed`, `conflict`, `listing-unpublished`, `saving`) and the real `DocumentType`s. Remove `EMPLOYMENT_CONTRACT`/`TAX_NOTICE`/`BANK_STATEMENT`, every identity document and the old match-first wording.
- [ ] **Step 2:** Add `v2/offer/pick.html` from the approved `offer-picker.html`, keeping its states and the two city links; replace the approved `offer-form.html` links with the standing page's `?listing=` samples.
- [ ] **Step 3:** Update `v2/offer/show.html` with the approved `offer-a.html` **draft states** (`draft`, `draft-sale`, `draft-delete`, `draft-delete-sale`), the approved rental/sale sheets and no send action. Keep the later-story state samples already in the file (their markup may stay; align only the offer number and document types) — the standing prototype is never cleaned up or stripped.
- [ ] **Step 4:** In `v2/mandate.html`, replace the old `#486/#487` offers comment and section with the approved `mandate-search.html` thread: the *Brouillon* row, the empty/deleted/unsigned states, *Faire une offre* to `offer/pick.html`; keep it above *Biens correspondants*.
- [ ] **Step 5:** Port the picker's `.picker-*` rules from the approved `app.css` into `v2/assets/css/offers.css` (tokens only; no hex, size, radius or spacing). Update `v2/README.md` with the #514 screens/states and the journey/critique note.
- [ ] **Step 6:** Open `v2/mandate.html?id=204`, `v2/offer/pick.html`, `v2/offer/new.html?listing=3012`, `v2/offer/show.html` and check the flow picker → form → draft → delete at 390 px and with JavaScript disabled. No build yet.
- [ ] **Step 7:** Commit `docs(npc): mirror the offer draft prototype` (`Refs #514`).

### Task 2: DTO — the offer contracts and error codes (release gate)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`, `OfferDocument.kt`, `Offer.kt`, `OfferSummary.kt`, `CreateOfferRequest.kt`, `CreateOfferResponse.kt`, `UpdateOfferRequest.kt`, `GetOfferResponse.kt`, `SearchOfferRequest.kt`, `SearchOfferResponse.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` (add `MANDATE_NOT_SEARCH`, `OFFER_NOT_FOUND`, `OFFER_ALREADY_EXISTS`, `OFFER_VERSION_CONFLICT`)

**Interfaces:**
- Produces:
  - `enum class OfferStatus { UNKNOWN, DRAFT }`.
  - `data class OfferDocument(type: DocumentType = UNKNOWN, title: String = "", fields: List<DocumentField> = emptyList(), issuedAt: LocalDate? = null, expiresAt: LocalDate? = null)` — no id, page, path or URL.
  - `data class Offer(id: Long = -1, number: String = "", mandateId: Long = -1, listingId: Long = -1, status: OfferStatus = UNKNOWN, listingType: ListingType = UNKNOWN, price: Money = Money(), advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Money? = null, comment: String? = null, documentIds: List<Long> = emptyList(), documents: List<OfferDocument> = emptyList(), createdAt: Date = Date(), modifiedAt: Date = Date(), version: Long = 0)`.
  - `data class OfferSummary(id: Long = -1, number: String = "", mandateId: Long = -1, listingId: Long = -1, status: OfferStatus = UNKNOWN, listingType: ListingType = UNKNOWN, price: Money = Money(), createdAt: Date = Date(), modifiedAt: Date = Date())` — never a document nor the terms.
  - `data class CreateOfferRequest(mandateId: Long = -1, listingId: Long = -1, price: Long = 0, advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Long? = null, comment: String? = null, documentIds: List<Long> = emptyList())`.
  - `data class UpdateOfferRequest(version: Long = 0, price: Long = 0, advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Long? = null, comment: String? = null, documentIds: List<Long> = emptyList())` — no mandateId/listingId: the property never changes.
  - `data class CreateOfferResponse(offerId: Long = -1)`, `GetOfferResponse(offer: Offer = Offer())`, `SearchOfferRequest(@param:BindParam("mandate-id") mandateId: Long? = null, limit: Int = 20, offset: Int = 0)`, `SearchOfferResponse(offers: List<OfferSummary> = emptyList(), total: Long = 0)`.
  - Error codes: `MANDATE_NOT_SEARCH = "$PREFIX:mandate:not-search"`, `OFFER_NOT_FOUND = "$PREFIX:offer:not-found"`, `OFFER_ALREADY_EXISTS = "$PREFIX:offer:already-exists"`, `OFFER_VERSION_CONFLICT = "$PREFIX:offer:version-conflict"`.

- [ ] **Step 1:** Add the files with KDoc. On `Offer.documentIds`: « The mandate documents announced; only an agent who may edit the offer receives them. » On `Offer.documents`: « The current type, title and extracted figures of those documents, in the mandate's order; never a page, path or URL. » On `OfferSummary`: « What the mandate's *Offres* thread shows; never a document, a path nor the terms. »
- [ ] **Step 2:** Add the four codes to `ErrorCode`, grouped with the mandate/offer entries; keep the existing constants untouched.
- [ ] **Step 3:** `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS.
- [ ] **Step 4:** Commit `feat(dto): add the offer contracts` (`Refs #514`), merge, and let `ndopify-dto-main.yml` release it. Bump `<ndopify-dto.version>` in the root `pom.xml` to the released version (`fix dependencies: ndopify-dto <version>`). Tasks 3–7 build against it.

### Task 3: Server — schema, entity, number, create/read endpoints

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V33_0__offer.sql`
- Create: `offer/server/domain/OfferEntity.kt`, `offer/server/dao/OfferRepository.kt`, `offer/server/service/OfferNumberGenerator.kt`, `offer/server/service/OfferService.kt`, `offer/server/mapper/OfferMapper.kt`, `offer/server/endpoint/OfferEndpoints.kt`
- Modify: `mandate/server/service/MandateAccessService.kt` (`ensureIsAgent`, `isAgent`)
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/CreateOfferEndpointTest.kt`, `SearchOfferEndpointTest.kt`, `GetOfferEndpointTest.kt`, `src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferNumberGeneratorTest.kt`, `src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt`, fixtures under `src/test/resources/db/test/offer/`

**Interfaces:**
- Consumes: Task 2's DTOs; `MandateService.findById`, `MandateRepository.findByIdForUpdate`, `ListingService.findById`, `MandateDocumentService.search`, `TenantService.findById`, `TenantContext`, `Clock`.
- Produces:
  - `MandateAccessService.ensureIsAgent(mandate: MandateEntity)` — 403 `MANDATE_ACCESS_DENIED` unless the caller's party is the mandate's agent; never an admin.
  - `MandateAccessService.isAgent(mandate: MandateEntity): Boolean` — true only for the mandate's agent.
  - `OfferService.create(request): OfferEntity`; `OfferService.find(id): Offer`; `OfferService.search(mandateId, limit, offset): List<OfferSummary>`; `OfferService.count(mandateId): Long`.
  - `OfferService.toOffer(entity, withDocumentIds): Offer` through `OfferMapper`.
  - `POST /v1/offers` → `CreateOfferResponse`; `GET /v1/offers?mandate-id=` → `SearchOfferResponse`; `GET /v1/offers/{id}` → `GetOfferResponse`.
  - Create error order: 404 `MANDATE_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, 409 `MANDATE_NOT_APPROVED`, 409 `MANDATE_NOT_SEARCH`, 404 `LISTING_NOT_FOUND`, 409 `LISTING_NOT_PUBLISHED`, 400 `HTTP_INVALID_PARAMETER` on `listingId` (type mismatch), 409 `OFFER_ALREADY_EXISTS` (with `data["offerId"]`), 400 `HTTP_INVALID_PARAMETER` on `price` / `leaseTerm` / `advanceRent` / `securityDeposit` / `comment`, 400 on `documentIds`.

- [ ] **Step 1: Write the failing endpoint tests.**
  - `CreateOfferEndpointTest` (fixtures: an APPROVED SEARCH mandate of agent A, a PUBLISHED listing of A, another agent's PUBLISHED listing, a DRAFT listing, a SALE listing, an identity document, a payslip, another mandate's payslip, an UPLOADED document; a second tenant):
    - `creates a numbered draft`: POST as A; 200; the response's id; the row has `OFF-<year>-000001`, DRAFT, the mandate/listing, the tenant's currency, `MONTHLY` for a rental, the terms; the document ids saved.
    - `creates a sale draft`: price, arrhes, `NONE` periodicity.
    - `increments the number per tenant and year`: two creates → 000001, 000002; another tenant's first is 000001.
    - `rejects an unapproved mandate` (ASSIGNED): 409 `MANDATE_NOT_APPROVED`, no row.
    - `rejects a listing mandate`: 409 `MANDATE_NOT_SEARCH`.
    - `rejects an unpublished listing` (DRAFT/SOLD): 409 `LISTING_NOT_PUBLISHED`, no row.
    - `rejects another type`: a SALE listing on a RENTAL mandate → 400, parameter `listingId`.
    - `rejects an unknown mandate/listing`: 404 `MANDATE_NOT_FOUND` / `LISTING_NOT_FOUND`.
    - `rejects a second offer on the same listing`: 409 `OFFER_ALREADY_EXISTS`, `error.data["offerId"]` is the existing id.
    - `accepts a new offer after deletion`: delete the first, create another → 200.
    - `rejects an identity document`, `a foreign document`, `a non-extracted document`: 400 on `documentIds`, no row.
    - `rejects a zero price`, `a missing lease term`, `an advance over 24`, `a comment over 1000`: 400 on the field, no row.
    - `refuses another agent and an admin`: 403 `MANDATE_ACCESS_DENIED` (admin too); no row.
    - `refuses another tenant`: 404 `MANDATE_NOT_FOUND` / `LISTING_NOT_FOUND`.
  - `SearchOfferEndpointTest`: `requires mandate-id` (400 `HTTP_MISSING_PARAMETER`); `returns the mandate's offers newest first` (number/price/status, no terms); `refuses another agent` (403); `a second tenant` (404/403).
  - `GetOfferEndpointTest`: `returns the terms and the live document figures` (a payslip's fields, then replace/re-extract it and read the new value); `leaves out a deleted document`; `never carries a page, path or URL` (assert the JSON body has no `path`, `pages`, `url`, `data` key and no document id when read as an admin); `returns documentIds only to the agent`; `unknown` 404; `another agent` 403; `another tenant` 404.
  - `OfferNumberGeneratorTest`: one sequence per tenant and year; a rollback leaves no gap.
  - `MandateAccessServiceTest`: `ensureIsAgent refuses an admin`, `refuses another agent`, `accepts the mandate's agent`; `isAgent` false for an admin.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='CreateOfferEndpointTest,SearchOfferEndpointTest,GetOfferEndpointTest,OfferNumberGeneratorTest,MandateAccessServiceTest'` → FAIL (unknown tables/classes).
- [ ] **Step 3: Implement.**
  - Write `V33_0__offer.sql`: `T_OFFER_SEQUENCE(tenant_id, year, value, PK(tenant_id, year))`; `T_OFFER` with the fields above, `UNIQUE(tenant_id, number)`, the two indexes; `T_OFFER_DOCUMENT(offer_id, document_id, PK both, FK offer ON DELETE CASCADE, FK document)`.
  - `OfferEntity` (as in the Interfaces/Architecture; `@ElementCollection` of `Long` for `documentIds` with `@CollectionTable(name="T_OFFER_DOCUMENT", joinColumns=[JoinColumn(name="offer_id")])` and `@Column(name="document_id")`; `@Version`).
  - `OfferRepository`: `findByMandateIdOrderByIdDesc`, `existsByMandateIdAndListingId`, `countByMandateId`.
  - `OfferNumberGenerator`: the `T_OFFER_SEQUENCE` `LAST_INSERT_ID` pattern of `ContractNumberGenerator`, `OFF-<year>-%06d`, in the transaction.
  - `OfferService.create`: load the mandate (404), `ensureIsAgent` (403), status/type checks, load the listing (404), status/type checks, `mandateDao.findByIdForUpdate`, `existsByMandateIdAndListingId` (409 with `data["offerId"]`), validate terms (`price > 0`; rental `leaseTerm in 1..12`, `advanceRent`/`securityDeposit` null or `0..24`; `comment.length <= 1000`), validate documents (≤5, distinct, each `EXTRACTED` and not `OwnershipDocumentTypes.IDENTITY`, all of the mandate), normalize (a rental keeps advance/deposit/lease term, a sale keeps earnest money and clears the rental fields), generate the number, save the entity.
  - `OfferService.find`: load the offer (404), the mandate, `ensureCanRead`, map with `withDocumentIds = access.isAgent(mandate)`.
  - `OfferService.search`: load the mandate, `ensureCanRead`, list and map summaries for the page; `count` returns the whole set for the response's `total`.
  - `OfferMapper`: the `Money` (amount/currency/periodicity, `earnestMoney` in `NONE`), the summary, and the documents from the mandate's documents by id in the mandate's order (`documentMapper.toMandateDocument(entity, emptyList())` then an `OfferDocument`).
  - `OfferEndpoints`: map HTTP; `search` requires `mandate-id` (400 `HTTP_MISSING_PARAMETER`); `limit` through `OffsetLimitPageRequest.limit`.
  - `MandateAccessService.ensureIsAgent`/`isAgent`.
- [ ] **Step 4:** Re-run the tests → PASS. Then `mvn verify` in `modules/ndopify-server`.
- [ ] **Step 5:** Commit `feat(server): draft an offer on a published listing` (`Refs #514`).

### Task 4: Server — update, delete and the concurrency guard

**Files:**
- Modify: `offer/server/service/OfferService.kt` (`update`, `delete`), `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}`, `DELETE /{id}`)
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/UpdateOfferEndpointTest.kt`, `DeleteOfferEndpointTest.kt`

**Interfaces:**
- Consumes: Task 3's service/entity/repository.
- Produces: `POST /v1/offers/{id}` (`UpdateOfferRequest` → 200, no body); `DELETE /v1/offers/{id}` → 204.
  - Update order: 404 `OFFER_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, 409 `MANDATE_NOT_APPROVED`, 409 `OFFER_VERSION_CONFLICT`, 400 on the terms, 400 on `documentIds`.
  - Delete order: 404 `OFFER_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, then 204; the mandate lock is taken before the delete.

- [ ] **Step 1: Write the failing tests.**
  - `UpdateOfferEndpointTest`: `updates the draft in place` (same id/number, new price/comment/documents, version+1); `rejects a stale version` (409 `OFFER_VERSION_CONFLICT`, nothing changed); `rejects a mandate no longer approved` (409 `MANDATE_NOT_APPROVED`); `rejects an identity document` / `a foreign document` (400 `documentIds`); `rejects a zero price` (400 `price`); `refuses another agent and an admin` (403); `refuses another tenant` (404).
  - `DeleteOfferEndpointTest`: `deletes the draft and its document rows` (204; the row and `T_OFFER_DOCUMENT` rows gone); `frees the property` (a create afterwards is 200); `refuses another agent and an admin` (403); `unknown` 404; `another tenant` 404.
  - The sequential endpoint test `rejects a second offer on the same listing` covers the rule; the mandate lock is the design the PR reviews (no two-thread race test: flaky in CI).
- [ ] **Step 2:** `mvn test -Dtest='UpdateOfferEndpointTest,DeleteOfferEndpointTest'` → FAIL.
- [ ] **Step 3: Implement.**
  - `update`: load the offer, load the mandate, `ensureIsAgent`, `mandate.status == APPROVED` (409), `request.version != offer.version` (409), validate terms/documents (same rules as create), save `modifiedAt`, return the mapped offer.
  - `delete`: load the offer, load the mandate, `ensureIsAgent`, `mandateDao.findByIdForUpdate`, `dao.delete(offer)`; the element collection rows go with it.
  - Add the endpoint methods and their KDoc error order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-server`.
- [ ] **Step 5:** Commit `feat(server): edit and delete an offer draft` (`Refs #514`).

### Task 5: Partner Central — the offer client and the pure rules/views

**Files:**
- Create: `ui/offer/OfferForm.kt`, `ui/offer/OfferRules.kt`, `ui/offer/OfferOutcomes.kt`, `ui/offer/OfferView.kt`, `ui/offer/OfferViews.kt`, `ui/offer/OfferDocumentViews.kt`, `ui/offer/OfferPickerView.kt`, `ui/offer/OfferPickerViews.kt`, `ui/offer/MandateOfferView.kt`, `ui/offer/MandateOfferViews.kt`
- Create: `client/ndopify/NdOfferClient.kt`; modify `client/ndopify/NdListingClient.kt` (`searchPublished`)
- Modify: `ui/mandate/MandateRules.kt` (`offerable`), `ui/document/MandateDocumentRules.kt` (`IDENTITY`)
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`, `ui/offer/OfferRulesTest.kt`, `OfferOutcomesTest.kt`, `OfferViewsTest.kt`, `OfferDocumentViewsTest.kt`, `OfferPickerViewsTest.kt`, `MandateOfferViewsTest.kt`

**Interfaces:**
- Consumes: Task 2's DTOs (`MandateDocument`, `OfferDocument`, `DocumentField`); `TenantFormatter`, `TenantContext`, `DocumentFieldLabels`/`DocumentFieldValues`, `MandateDocumentLabels`, `AgentProfileRules.listingTitle/listingPlace/listingFacts/listingPrice`, `MandateRules.words`.
- Produces:
  - `MandateRules.offerable(mandate: Mandate): Boolean` = SEARCH and APPROVED.
  - `MandateDocumentRules.IDENTITY: Set<DocumentType>` = `NATIONAL_ID`, `PASSPORT`.
  - `NdListingClient.searchPublished(listingType: ListingType, cityId: Long?, limit: Int, offset: Int): SearchListingResponse` — `GET /v1/listings?status=PUBLISHED&listing-type=…&city-id=…&limit=&offset=`.
  - `NdOfferClient.create(CreateOfferRequest): Long`, `get(id): Offer`, `search(mandateId): List<OfferSummary>` (`limit=100`), `update(id, UpdateOfferRequest)`, `delete(id)`.
  - `OfferForm(rent: String = "", price: String = "", advanceRent: String = "", securityDeposit: String = "", leaseTerm: String = "", earnestMoney: String = "", comment: String = "", documentIds: List<Long> = emptyList(), version: Long = 0)`.
  - `OfferRules.forListing(listing: Listing): OfferForm` (full amounts via `MandateLabels.formatNumber`, lease term only 1..12, advance/deposit as their months or "0"); `OfferRules.forOffer(offer: Offer): OfferForm`; `OfferRules.errors(form, listing, eligibleIds): Map<String, String>`; `OfferRules.createRequest(mandateId, listingId, form): CreateOfferRequest`; `OfferRules.updateRequest(form): UpdateOfferRequest`.
  - `OfferRules.eligible(documents: List<MandateDocument>): List<MandateDocument>` — `EXTRACTED` and not identity.
  - `OfferRules.tag(status: OfferStatus): MandateRules.Tag` — `DRAFT` is `Tag("Brouillon", "warning")`: the agent has something to do (finish or delete it), per DESIGN.md's tone table; this corrects the approved prototype's neutral tone, a named DS deviation in the PR.
  - `OfferRules.typeLabel(listingType: ListingType): String` (Location / Vente); `OfferRules.price(price: Money, formatter): String` (full money with `/ mois` for a rental); `OfferRules.documentLabel(type: DocumentType): String` (`MandateDocumentLabels.type`).
  - `OfferView(id, number, tag, typeLabel, listingTitle, place, listingUrl, terms: List<ReviewRowView>, documents: List<OfferDocumentView>, createdAt: String, customerName: String?, editable: Boolean, deletable: Boolean, mandateId: Long)` / `OfferViews.of(offer, listing, locations, customerName, formatter)`.
  - `OfferDocumentView(typeLabel: String, title: String, figures: List<String>)` / `OfferDocumentViews.of(document: OfferDocument, formatter): OfferDocumentView` — each figure is the `DocumentFieldLabels` label and its `DocumentFieldValues` value; never a page/path.
  - `OfferPickerCardView(id: Long, title: String, place: String?, facts: String?, price: String?, own: Boolean, href: String)` and `OfferPickerView(cards, page, pages, total, allCities, cityLabel, prevUrl, nextUrl, unavailable)`; `OfferPickerViews.of(listings, locations, agentId, mandateId, page, pages, total, allCities, formatter)`.
  - `MandateOfferRowView(id: Long, number: String, price: String, tag: MandateRules.Tag, dateLine: String, title: String?, place: String?, listingId: Long)` and `MandateOfferSectionView(rows, unavailable)`; `MandateOfferViews.section(mandate, offers, listings, locations, formatter)`.
  - `OfferOutcomes.text(outcome: String): String?` / `OfferOutcomes.style(outcome: String): String` — `created`, `updated`, `changed`, `error`, `offer-deleted`, like `MandateOutcomes`.
- [ ] **Step 1: Write the failing tests.**
  - `NdOfferClientTest` (MockRestServiceServer): each method's URL/method/JSON body and the response parsing; `search` sends `mandate-id` and `limit=100`.
  - `NdListingClientTest`: `searchPublished` sends `status=PUBLISHED`, `listing-type`, the optional `city-id`, the pagination; parses the total.
  - `OfferRulesTest`: `prefills a rental from the listing` (300 000 with spaces, advance/deposit, lease term 12); `a listing lease term of 24 pre-fills none`; `prefills a sale` (price, no arrhes); `form of an offer`; `errors` for a zero rent/price, a missing lease term, an advance 25, a deposit 25, a 1 001-char comment, an ineligible document; `createRequest`/`updateRequest` values; `eligible` keeps only extracted non-identity documents.
  - `OfferViewsTest`: the rental rows (full money with `/ mois`), the sale rows (price, arrhes), the customer line, `editable`/`deletable` true for DRAFT; `OfferDocumentViewsTest` formats a payslip's fields with `DocumentFieldValues`, no path.
  - `OfferPickerViewsTest`: the own tag, the place, the title/facts/price, the href `/mandates/204/offers/new?listing=3012`; the page/total math.
  - `OfferOutcomesTest`: `created`, `updated`, `changed`, `error` and `offer-deleted` texts and styles; an unknown outcome has no text.
  - `MandateOfferViewsTest`: the thread rows newest first, `Brouillon` `warning`, the number/price link, the date line, the listing line, `unavailable`.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='NdOfferClientTest,NdListingClientTest,OfferRulesTest,OfferOutcomesTest,OfferViewsTest,OfferDocumentViewsTest,OfferPickerViewsTest,MandateOfferViewsTest'` → FAIL.
- [ ] **Step 3: Implement** the pure classes and the client. Use `FindPropertyRules.parseAmount` for the strings; the error messages are the approved French copy. `OfferDocumentViews` uses the existing `DocumentFieldLabels`/`DocumentFieldValues`; never renders `pages`.
- [ ] **Step 4:** Re-run → PASS.
- [ ] **Step 5:** Commit `feat(npc): add the offer client and views` (`Refs #514`).

### Task 6: Partner Central — the mandate's *Offres* section and the property picker (port the prototype)

**Files:**
- Create: `ui/offer/OfferController.kt` (the picker and the form routes; the picker is complete here, the form is wired in Task 7), `templates/fragments/mandate-offers.html` (the section, like `mandate-documents.html`), `templates/offer/pick.html`
- Modify: `ui/mandate/MandateController.kt` (read the offers and the listings, add `offerSection`), `templates/mandate.html` (the *Offres* section before *Biens correspondants*), `src/main/assets/css/offers.css` (new), `build-assets.mjs` (add `offers` after `document`). Do not add a field to `MandateView`: the section is its own model attribute.
- Test: `ui/mandate/MandateOfferViewsTest.kt` (already Task 5), `MandateTemplateTest.kt`, `MandateControllerTest.kt`, `MandateEditTemplateTest.kt` (constructor), `ui/offer/OfferControllerTest.kt` (picker), `OfferPickerTemplateTest.kt`

**Interfaces:**
- Consumes: Task 5's `NdOfferClient`, `NdListingClient.searchPublished`, `MandateOfferViews`, `OfferPickerViews`, `MandateRules.offerable`, `NdLocationClient`/`SectorValidator` for the page's place names.
- Produces:
  - `MandateController.render`: for an offerable mandate, one parallel `offerClient.search(mandate.id)` and one `listingClient.searchByIds(offer listing ids)`; failing → `offerSection.unavailable = true`, never an empty section; the locations lookup includes the offers' listings. The `MandateController` constructor gains `private val offerClient: NdOfferClient`.
  - `OfferController` (method-level mappings, no class-level prefix):
    - `GET /mandates/{id}/offers/new` with `params = ["!listing"]` — the picker; optional `city` (`all` = every city, absent = the mandate's city) and `page`; 404/403/not-offerable → the locked view; the listing read failing → the picker's unavailable.
    - `GET /mandates/{id}/offers/new?listing={id}` with `params = ["listing"]` — the form (Task 7); here the picker's links point to it.
  - The section's model: `offerSection` (`MandateOfferSectionView`), the rows linking to `/offers/{id}`, *Faire une offre* to `/mandates/{id}/offers/new`.
- [ ] **Step 1: Write the failing tests.**
  - `MandateTemplateTest`: `shows the Offres section on an approved search only` (none on a LISTING or an ASSIGNED search); `thread lists the offers newest first` (number, price, `Brouillon`, property, listing link); `offers unavailable is not an empty list`; `empty state shows Faire une offre`.
  - `MandateControllerTest`: the offers read failure leaves the page usable; the section is not called on a non-offerable mandate (verify `never`).
  - `OfferControllerTest` (picker): `picker lists the published listings of the mandate's type` (the client receives `status=PUBLISHED`, the mandate's `listing-type`, the mandate's city); `marks own listings` (the card's `own` flag); `all cities` (`city=all` sends no `city-id`); `page` math; `empty`; `unavailable`; `locked` for a non-offerable mandate/another agent; `another agent's customer is never shown` (no customer client call, no name in the view).
  - `OfferPickerTemplateTest`: the card links `?listing=`, the own tag, the pagination, the empty state, the unavailable alert; a visible `<h1>` and one `<h2>`; no `mailto`/phone/customer.
- [ ] **Step 2:** `mvn test -Dtest='MandateTemplateTest,MandateControllerTest,MandateEditTemplateTest,OfferControllerTest,OfferPickerTemplateTest'` → FAIL.
- [ ] **Step 3: Implement.** Add `offers.css` with the picker's `.picker-*` rules from the approved prototype (tokens only) and add it to the CSS order after `document`. Add the section to `mandate.html` before the `#matches-title` section, `th:if="${offerSection != null}"`. Port the picker's markup from `v2/offer/pick.html`; build its cards with `OfferPickerViews`.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-partner-central` (the Node build and the page-script suite).
- [ ] **Step 5:** Commit `feat(npc): show the mandate's offers and pick a published property` (`Refs #514`).

### Task 7: Partner Central — the offer form, the draft page, edit and delete (port the prototype)

**Files:**
- Modify: `ui/offer/OfferController.kt` (the form GET/POST, the offer page, edit, delete), `ui/offer/OfferRules.kt` (add `serverError(parameter: String?): Map<String, String>` mapping a server 400 parameter to the same French message), `ui/offer/OfferView.kt`/`OfferViews.kt`
- Create: `templates/offer/form.html`, `templates/offer/show.html`
- Modify: `ui/mandate/MandateController.kt` (read the `offerDeleted` flash), `templates/mandate.html` / `templates/fragments/mandate-offers.html` (the section's success alert), `src/main/assets/js/mandate.js` (the `offer-form` page's comment counter and the submit's busy state, ported from the prototype; every step still posts without it), `modules/ndopify-partner-central/CLAUDE.md`
- Test: `ui/offer/OfferControllerTest.kt` (form/draft/edit/delete), `OfferTemplateTest.kt`, `OfferFormTemplateTest.kt`, `MandateTemplateTest` (the flash after deletion)

**Interfaces:**
- Consumes: Task 5's classes; Task 6's picker; `NdMandateClient`, `NdMandateDocumentClient`, `NdCustomerClient`, `NdListingClient`, `NdLocationClient`/`SectorValidator` for the place names.
- Produces:
  - `GET /mandates/{id}/offers/new?listing={id}` — the form: the mandate (offerable, the agent's), the listing (PUBLISHED, the mandate's type; else the locked view), the eligible documents (the mandate's `EXTRACTED`, non-identity), the prefilled `OfferForm`, `errors`, `sale`, `currency`, `documents`, `selectedIds`, `listing`, `back`.
  - `POST /mandates/{id}/offers` — validate (`OfferRules.errors`), create (`NdOfferClient.create`), redirect to `/offers/{offerId}` with `outcome=created`; a 400 re-renders the form with the field errors and the answers; a 409 `OFFER_ALREADY_EXISTS` renders the conflict view with the existing `offerId` from `error.data`; a 409 `LISTING_NOT_PUBLISHED` / `MANDATE_NOT_APPROVED` / 403 / 404 renders the locked view; any other failure the generic form error.
  - `GET /offers/{id}` — the draft page: the offer (the mandate's agent), the mandate, the listing, the customer, the locations; `?delete=1` opens the server-rendered confirmation; the outcome flash (`created`, `updated`); a 404/403 renders the unknown/denied view.
  - `GET /mandates/{id}/offers/{offerId}/edit` — the form prefilled from the offer; the property read-only; the mandate's eligible documents; version hidden.
  - `POST /mandates/{id}/offers/{offerId}` — validate, update; 409 `OFFER_VERSION_CONFLICT` re-renders with the answers and the changed message; 409 `MANDATE_NOT_APPROVED`/403/404 → the mandate page with `changed`.
  - `POST /offers/{id}/delete` — delete, redirect to `/mandates/{id}#offers-title` with `offerDeleted=1`; `MandateController` reads the flash and the *Offres* section shows « Brouillon supprimé. Le bien peut de nouveau recevoir une offre. » (success, `tabindex="-1"`).
- [ ] **Step 1: Write the failing tests.**
  - `OfferControllerTest` (form): `form is prefilled from the listing` (300 000, advance/deposit, lease term); `a sale form`; `no eligible document`; `creates a numbered draft` (argumentCaptor<CreateOfferRequest>; redirect to `/offers/{id}`; the flash); `server 400 keeps the answers and the field error`; `conflict points to the existing offer`; `listing no longer published is the locked view`; `form of another agent's mandate is refused`.
  - `OfferControllerTest` (draft/edit/delete): `draft page shows only Modifier and Supprimer` (no send); `edit prefills and the property is read-only`; `updates the same offer` (argumentCaptor<UpdateOfferRequest>); `stale version keeps the answers and shows the changed message`; `delete confirmation is rendered on ?delete=1`; `delete posts and returns to the mandate`; `unknown/denied`.
  - `OfferTemplateTest` / `OfferFormTemplateTest`: a real label per control; the rental and sale terms; the document checkboxes carry the eligible ids and no `NATIONAL_ID`/`PASSPORT`; the no-documents empty state; the error summary links to the fields; the full amounts with the tenant's currency and no hard-coded FCFA; the draft page's number, *Brouillon*, *Modifier*, *Supprimer*, no *Envoyer*; the deletion form is `method="post"` with a `btn--danger` submit; the back link to `/mandates/{id}#offers-title`.
- [ ] **Step 2:** `mvn test -Dtest='OfferControllerTest,OfferTemplateTest,OfferFormTemplateTest,MandateTemplateTest'` → FAIL.
- [ ] **Step 3: Implement** the controller routes and port the approved `form.html`/`show.html` markup and copy. The form's document list comes from `OfferRules.eligible`; the offer page's document figures from `OfferDocumentViews`. The delete confirmation is the approved two-step `btn--danger` form. No send action anywhere.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-partner-central` (the page-script suite must stay green).
- [ ] **Step 5:** Commit `feat(npc): draft, edit and delete an offer` (`Refs #514`).

### Task 8: Documentation and the whole-change verification

**Files:**
- Modify: `modules/ndopify-dto/CLAUDE.md` (the `offer` package in the list), `modules/ndopify-server/CLAUDE.md` (the `offer` domain bullet: the endpoints, the error order, the number, the document reference, the one-open rule and the mandate lock, the access), `modules/ndopify-partner-central/CLAUDE.md` (the mandate page's *Offres* section, the picker, the form/draft/edit/delete, the CSS bundle order, the new standing prototype pages)

- [ ] **Step 1:** Update the three module `CLAUDE.md` files with the exact rules the story adds, in the same PR (DOC-3). Do not duplicate the DESIGN.md components.
- [ ] **Step 2:** From the repository root, `mvn install -Dheadless=true` → BUILD SUCCESS (local MySQL running).
- [ ] **Step 3: Walk the flows with JavaScript disabled at 390 px.**
  - As A on an APPROVED SEARCH mandate: *Offres* empty → *Faire une offre* → picker (mandate's city, own + a confrère's listing) → all cities → pick → form prefilled → save → draft `OFF-2026-000042` → *Modifier* → save → *Supprimer* → confirmation → back to the thread with the flash.
  - Try a second offer on the same listing: the conflict points to the existing draft.
  - Try a listing that left the market: the locked view.
  - With an admin token at the API: reads the offer; every write is refused. As another agent: the section is absent and the direct URLs are locked.
- [ ] **Step 4:** The PR description: the deploy order (DTO release, then server, then Partner Central), the migration's version, the two approved-prototype deviations (the `DS-4` *Offres* copy « jusqu'à son envoi » dropped; the *Brouillon* badge `warning` instead of the prototype's `neutral`), the BIND-1 note (no data classification/provider register), and the coding, API/data, security, web and privacy definition-of-done checklists with a `Deviation:` line for any MUST not followed.
