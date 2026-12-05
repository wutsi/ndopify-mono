# An Agent Drafts an Offer from an Accepted Match — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

> **Revision 2026-12-05.** PRD-001 decision 13 replaced the property picker with the accepted match card as the only
> entry point. This plan is revised in place (same file, same story) against the prototype approved on 2026-12-05;
> the 2026-12-04 picker plan is superseded.

**Goal:** A buyer's agent records a proposal from an ACCEPTED match of an APPROVED SEARCH mandate as a numbered DRAFT in the mandate's *Offres*, with the match's PUBLISHED listing's terms, a comment and 0..5 of the mandate's extracted (never identity) documents; he can edit or delete the draft, and one non-deleted offer per mandate × listing is enforced.

**Architecture:**
- `ndopify-dto` gains a new `offer` package (the offer, its summary, its requests/responses, `OfferStatus`) and four error codes. It is released first.
- `ndopify-server` gains a new `offer` domain: `T_OFFER`, `T_OFFER_DOCUMENT` and `T_OFFER_SEQUENCE`; an `OfferEntity` referencing the search mandate, the accepted match and the match's listing; an `OFF-<year>-<sequence>` number per tenant and year; a service that validates the mandate/match/terms/documents, **derives the listing from the match**, enforces one non-deleted offer per mandate × listing under the mandate's lock, and returns the documents' current extracted figures, never a page, path or URL.
- `ndopify-partner-central` gains `ui/offer/`: the mandate page's *Offres* thread, the accepted match card's *Offre* section, the offer form (create/edit), the draft page and the server-rendered deletion. It reuses the existing match-card, review, badge and form components; no new DESIGN.md component or token.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `RestClient`/`MockRestServiceServer`, Node/esbuild for the CSS bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/514 — the enriched story is the design artifact (AC-1 to AC-16). Approved prototype (on the default branch with this plan, the baseline to port — never design again): `docs/prd/001-offer-process/prototype/` — `mandate-search.html` (the *Offres* thread and the accepted match card's *Offre* section), `offer-form.html` (property fixed, three locked views), `offer-a.html`, `index.html`, `README.md`, `assets/css/app.css`; `offer-picker.html` is deleted; the later-story pages were adjusted for links only.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/` — the contracts; `error/dto/ErrorCode.kt` for the four codes.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/{domain,dao,service,mapper,endpoint}/` — the domain; `mandate/server/service/MandateAccessService.kt` gains the agent-only checks; `db/migration/common/V33_0__offer.sql`.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/...` — endpoint, number and mapper tests; fixtures under `src/test/resources/db/test/offer/`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/` — controller, rules, forms and views; `client/ndopify/NdOfferClient.kt`; `ui/match/MatchView.kt` / `MatchViews.kt` gain the accepted flag.
- `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`, `templates/fragments/mandate-offers.html`, `templates/offer/{form,show}.html`; `src/main/assets/css/offers.css`; `build-assets.mjs`.
- `modules/ndopify-partner-central/src/main/html/v2/` — the standing prototype aligned with the approved one.
- The module `CLAUDE.md` files (`dto`, `server`, `partner-central`) change in the same PR.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-2 | Task 6: `MandateOfferViewsTest`, `MandateTemplateTest` (`shows the Offres section on an approved search only`, `thread lists the offers newest first`, `offers unavailable is not an empty list and renders no match cards`), `MandateControllerTest` |
| AC-3 | Task 5: `MatchOfferViewsTest`; Task 6: `MandateTemplateTest` (`accepted match carries the offer box`, `no offer shows Aucune offre and Faire une offre`, `draft shows the linked number and Brouillon`, `a non-accepted match has no action`), `MatchViewsTest` (accepted flag) |
| AC-4 | Task 3: `CreateOfferEndpointTest` (`rejects a non-accepted match`, `rejects another mandate's match`, `rejects an unpublished listing`); Task 7: `OfferControllerTest` (`form is opened from the accepted match`, `prefills a rental from the listing`, `prefills a sale from the listing`, `match not accepted is the locked view`, `listing no longer published is the locked view`), `OfferTemplateTest` (`property is fixed`) |
| AC-5 | Task 7: `OfferRulesTest` (`offers only extracted non-identity documents`), `OfferTemplateTest` (`no identity document`, `no documents state`) |
| AC-6 | Task 3: `CreateOfferEndpointTest` (`creates a numbered draft`, `creates a sale draft`); Task 7: `OfferControllerTest` (`creates a numbered draft`, `draft page shows only Modifier and Supprimer`) |
| AC-7 | Task 7: `OfferRulesTest` (`errors`), `OfferControllerTest` (`server refusal keeps the answers`), Task 3/4 endpoint 400 tests |
| AC-8 | Task 7: `OfferControllerTest` (`edits the same offer`, `stale version shows the answers`), `OfferTemplateTest` (`property is read-only on edit`) |
| AC-9 | Task 7: `OfferControllerTest` (`delete confirmation posts`, `deletes and returns to the mandate`), `OfferTemplateTest` (`delete is a POST form`) |
| AC-10 | Task 3: `CreateOfferEndpointTest` (`rejects a second offer on the same listing`, `accepts a new offer after deletion`), Task 7: `OfferControllerTest` (`conflict points to the existing offer`) |
| AC-11 | Task 3: `CreateOfferEndpointTest` (`rejects an unapproved mandate`, `rejects a listing mandate`, `rejects an unknown match`, `rejects another mandate's match`, `rejects a non-accepted match`, `rejects an unpublished listing`, `rejects another type`), Task 4: `UpdateOfferEndpointTest` |
| AC-12 | Task 3/4: the endpoint access tests and `MandateAccessServiceTest` (`ensureIsAgent refuses an admin`, `refuses another agent`); Task 3: `GetOfferEndpointTest` / `SearchOfferEndpointTest` tenant tests |
| AC-13 | Task 3: `CreateOfferEndpointTest` (`rejects an identity document`, `a foreign document`, `a non-extracted document`), Task 4 update tests |
| AC-14 | Task 3: `GetOfferEndpointTest` (`returns the live figures`, `leaves out a deleted document`, `never carries a page, path or URL`), `OfferMapperTest` |
| AC-15, AC-16 | Task 7: `OfferTemplateTest` / `OfferFormTemplateTest` / `MandateTemplateTest` (no JS: real forms, labels, errors, full amounts, 390 px CSS); Task 8 manual walk |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched; `DESIGN.md` is untouched (the match card's offer box is the shipped #486/#487 `.match__offer*` pattern, and the thread reuses `.offer-list`/`.offer-row*`, `.card`, `.status-tag`, `.alert`, `.empty-state`).
- **API-1, API-2, API-3, API-4, API-5:** a new `com.wutsi.ndopify.offer.dto` package; no existing DTO changes. All new fields have defaults; `OfferStatus` starts with `UNKNOWN, DRAFT` only. `CreateOfferRequest` names the mandate and the accepted match, **never a listing**; the server derives the listing. The server never exposes an entity, column, storage path, page or URL. Error codes are stable, grouped by entity, and checked in the order the service KDoc lists. The DTO is merged and released, and `<ndopify-dto.version>` is bumped, before the server and Partner Central build against it (Task 2 is the gate).
- **DATA-1, DATA-2, DATA-3, DATA-4:** one new script, `V33_0__offer.sql` (the next free version at implementation time; renumber if another story lands first, never edit an applied script). `T_OFFER` carries `tenant_id`, `mandate_id`, `match_id`, `listing_id`, `number`, `status`, the terms and timestamps; `UNIQUE(tenant_id, number)` and the indexes `(tenant_id, mandate_id)`, `(tenant_id, match_id)`, `(tenant_id, mandate_id, listing_id)`. `T_OFFER_DOCUMENT` and `T_OFFER_SEQUENCE` are tenant-scoped. No backfill: the previous release's code ignores the tables.
- **TEN-1, TEN-2, TEN-5, TEN-6:** `OfferEntity` is `@TenantId`. The mandate, match, listing and documents are resolved through tenant-filtered repositories; a foreign id is not found, never written. The endpoint tests run a second tenant for the mandate, the match, the listing and the offer.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7:** reads are the search mandate's agent or an admin; creates, updates and deletes are the search mandate's agent **only** (PRD-001 §7: an admin acts on nothing). Another agent is 403 `MANDATE_ACCESS_DENIED`; an unknown offer or match is 404; a match of another mandate is 404 `MATCH_NOT_FOUND`; another tenant is not found. The tests call each route with no token and with an insufficient one.
- **SEC-1, SEC-4, SEC-5:** validate at the edge (mandate/match/listing, price, lease term, advance/deposit, comment, document ids); the match id is client input and is resolved and authorized, never trusted to name a listing. Errors name a code and a parameter, never an internal or a value. No document's path, page, storage URL, raw `data` JSON or extracted value reaches a log or an error.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the offer references the mandate documents by id and projects only type, title, `fields`, `issuedAt` and `expiresAt`; the file, pages and paths are never copied nor served. Access follows the mandate's agent and an admin. Logs carry ids and statuses only. Fixtures are synthetic; no real person, contact detail or identity document. **BIND-1:** the repository has no data-classification or provider register to update; report that in the PR, do not invent one.
- **SOC-1, SOC-2, SOC-3, SOC-4; DRY-1, DRY-4:** the new server domain is `offer/server/{endpoint,service,dao,domain,mapper}`; the NPC feature is `ui/offer/`; shared page infrastructure stays in the existing fragments and `offers.css` (never copied into a page). The number format is one generator (`OfferNumberGenerator`), the currency and date formats are the module's `TenantFormatter`, and the identity set is `OwnershipDocumentTypes.IDENTITY` on the server; the NPC mirrors it once in `MandateDocumentRules.IDENTITY` for display (the server stays authoritative). The "signed search" predicate is `MatchRules.matched` in the NPC, not a second constant.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one `OfferEntity` with nullable rental/sale fields; `OfferStatus` only `DRAFT`; no `OFFER_NOT_DRAFT`, no notification, no e-mail, no PDF, no public listing change, no property picker, no listing search. Reuse `.card`, `.review`, `.status-tag`, `.alert`, `.match__offer*`, `.offer-list`/`.offer-row*`, `.empty-state`, `.btn--danger`, `.form__actions`; no new component, hex, size, radius or spacing.
- **TDD-1, TDD-2, TDD-3:** write the failing test first; tests go through the endpoints, the rules, the controllers (MockMvc) and the rendered templates (real Thymeleaf), with `kotlin.test` and mockito-kotlin. Never assert private internals.
- **DOC-2, DOC-3:** KDoc on the DTOs, the service (error order), `OfferNumberGenerator`, `MandateAccessService.ensureIsAgent`/`isAgent` and the NPC views/rules. `modules/ndopify-dto/CLAUDE.md`, `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-partner-central/CLAUDE.md` change in the same PR.
- **WEB-1, WEB-2, WEB-3, WEB-5:** every page and action works without JavaScript; forms post and redirect with an outcome flash; the server re-checks every rule; one column at 390 px; French copy and the tenant's formatter, never a hard-coded pattern or currency.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-5:** semantic landmarks, a real label per control, keyboard order, visible focus, text errors next to the field and in the step's summary, the user's answers kept on refusal, no colour-only status.
- **DS-1, DS-2, DS-3, DS-4, DS-5, DS-6:** port the approved prototype's markup, copy and CSS; design every state (default, empty, loading, error, success, partial, denied); the deletion is two steps with a `btn--danger` submit, never a JavaScript `confirm()`. The *Brouillon* badge is `neutral`, as the approved 2026-12-05 prototype; the earlier plan's `warning` suggestion is not adopted. Any other deviation from the approved prototype is named in the PR and shown to the approver.
- **OPS-1:** the new `NdOfferClient` uses the module's Spring `RestClient.Builder`; the `spring.http.clients.*` timeouts (5 s / 30 s) apply, as for every existing client. No new dependency or configuration key.

## Review Focus

1. **The match is the authority; the listing is derived.** The create request carries `mandateId` and `matchId`, never a listing. The server loads the mandate, then the match; a match of another mandate or an unknown one is 404 `MATCH_NOT_FOUND`; a match that is not ACCEPTED is 409 `MATCH_NOT_ACCEPTED`; the match's listing must be PUBLISHED (409) and of the mandate's type (400 on `matchId`). The offer records the match and its listing. Pinned by Task 3's `rejects another mandate's match`, `rejects a non-accepted match`, `rejects an unpublished listing`, `rejects another type`.
2. **Two creates for the same mandate × listing race.** The existence check is not a database constraint (a terminal offer must stay for a later story), so it runs **after `MandateService.findById(mandateId, forUpdate = true)`**; delete takes the same lock. The second transaction sees the first's committed row and answers 409 `OFFER_ALREADY_EXISTS`. Pinned by Task 3's sequential `rejects a second offer on the same listing`; the lock itself is reviewed in the PR (a two-thread race test is flaky in CI and is not added).
3. **A document replaced, re-read or deleted after the offer was saved.** The read resolves the mandate's current document: its figures change, and a vanished document is left out. The offer never falls back to a stored copy and never fails the page. Pinned by Task 3's `returns the live figures` and `leaves out a deleted document`.
4. **A hand-edited match or document id.** Another mandate's match is 404; a non-ACCEPTED match is 409; an identity document, another mandate's document and a non-extracted one are each 400 on `documentIds`, and nothing is written, even though the form only renders eligible ones. Pinned by Task 3's three document tests and Task 4's update test.
5. **The admin and another agent.** An admin reads an offer (its figures included) but every write is 403 `MANDATE_ACCESS_DENIED`; `Offer.documentIds` is empty for an admin; another agent is 403 or 404. Pinned by `MandateAccessServiceTest` and the endpoint access tests.
6. **The listing moved on between the card and the save.** A listing SOLD/RENTED/withdrawn after it was accepted is 409 `LISTING_NOT_PUBLISHED`; the form re-renders its locked view with the way back, never a 500 or a draft on a dead listing. Pinned by Task 3's `rejects an unpublished listing` and Task 7's `listing no longer published is the locked view`.

---

### Task 1: Align the standing prototype with the approved accepted-match prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html` (the match card's `.match__offer` line, the *Offres* section intro)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/new.html` (the approved form's copy and its three locked views; the accepted-match flow stays, no picker)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html` (the draft's fixed-property copy and back links)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css` (the `.match__offer-box` / `-line` wrapping)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` (the match card's offer link text)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md` (the #514 record)

**Interfaces:**
- Consumes: the approved prototype in `docs/prd/001-offer-process/prototype/`; the existing standing prototype's header, user menu, asset paths and `partner-central.css`.
- Produces: the standing prototype's match card offer box and form the production templates will mirror.

- [ ] **Step 1:** In `v2/mandate.html` and `v2/assets/js/partner-central.js`, make the accepted match's offer line show the linked number visibly, in the approved `Offre n° OFF-<year>-<sequence>` shape (add a small `formatOfferNumber` helper for the prototype's numeric fixtures; production reads the server's number), and its badge, as the approved prototype does; keep *Aucune offre* + *Faire une offre* when there is none and no action on a non-accepted match. Do not add a *Faire une offre* to the *Offres* section head.
- [ ] **Step 2:** In `v2/offer/new.html`, keep the accepted-match form (`?mandate=&match=`) and align its copy/states with `offer-form.html`: the property fixed and the fixed-property hint, the match-not-accepted / inactive-mandate / unpublished-listing locked views, the conflict pointing only to the existing offer, no *Changer de bien*.
- [ ] **Step 3:** In `v2/offer/show.html`, add the approved draft's fixed-property sentence and point its back link and its way-back actions at the mandate page's `#matches-title`; keep only *Modifier* / *Supprimer* on a draft.
- [ ] **Step 4:** Port the approved prototype's `.match__offer-box` / `.match__offer-line` wrapping into `v2/assets/css/offers.css` (tokens only; no new hex, size, radius or spacing). The box wraps at 390 px rather than widening the page.
- [ ] **Step 5:** Update `v2/README.md` with the #514 record: the accepted match card is the only entry point, the *Offres* thread has no action of its own, the form's property is fixed, and the three locked views. Keep the badges and the file's existing structure.
- [ ] **Step 6:** Open `v2/mandate.html?id=204`, `v2/offer/new.html?mandate=204&match=9008`, `v2/offer/show.html?id=8002` and check the card → form → draft → delete flow at 390 px and with JavaScript disabled. No build yet.
- [ ] **Step 7:** Commit `docs(npc): align the offer prototype with the accepted match` (`Refs #514`).

### Task 2: DTO — the offer contracts and error codes (release gate)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`, `OfferDocument.kt`, `Offer.kt`, `OfferSummary.kt`, `CreateOfferRequest.kt`, `CreateOfferResponse.kt`, `UpdateOfferRequest.kt`, `GetOfferResponse.kt`, `SearchOfferRequest.kt`, `SearchOfferResponse.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` (add `MANDATE_NOT_SEARCH`, `OFFER_NOT_FOUND`, `OFFER_ALREADY_EXISTS`, `OFFER_VERSION_CONFLICT`; keep `MATCH_NOT_FOUND`, `MATCH_NOT_ACCEPTED`, `LISTING_NOT_PUBLISHED`, `MANDATE_NOT_APPROVED` as they are)

**Interfaces:**
- Produces:
  - `enum class OfferStatus { UNKNOWN, DRAFT }`.
  - `data class OfferDocument(type: DocumentType = UNKNOWN, title: String = "", fields: List<DocumentField> = emptyList(), issuedAt: LocalDate? = null, expiresAt: LocalDate? = null)` — no id, page, path or URL.
  - `data class Offer(id: Long = -1, number: String = "", mandateId: Long = -1, matchId: Long = -1, listingId: Long = -1, status: OfferStatus = UNKNOWN, listingType: ListingType = UNKNOWN, price: Money = Money(), advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Money? = null, comment: String? = null, documentIds: List<Long> = emptyList(), documents: List<OfferDocument> = emptyList(), createdAt: Date = Date(), modifiedAt: Date = Date(), version: Long = 0)`.
  - `data class OfferSummary(id: Long = -1, number: String = "", mandateId: Long = -1, matchId: Long = -1, listingId: Long = -1, status: OfferStatus = UNKNOWN, listingType: ListingType = UNKNOWN, price: Money = Money(), createdAt: Date = Date(), modifiedAt: Date = Date())` — never a document nor the terms.
  - `data class CreateOfferRequest(mandateId: Long = -1, matchId: Long = -1, price: Long = 0, advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Long? = null, comment: String? = null, documentIds: List<Long> = emptyList())` — no listingId.
  - `data class UpdateOfferRequest(version: Long = 0, price: Long = 0, advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null, earnestMoney: Long? = null, comment: String? = null, documentIds: List<Long> = emptyList())` — no mandateId/matchId/listingId: the property never changes.
  - `data class CreateOfferResponse(offerId: Long = -1)`, `GetOfferResponse(offer: Offer = Offer())`, `SearchOfferRequest(@param:BindParam("mandate-id") mandateId: Long? = null, limit: Int = 20, offset: Int = 0)`, `SearchOfferResponse(offers: List<OfferSummary> = emptyList(), total: Long = 0)`.
  - Error codes: `MANDATE_NOT_SEARCH = "$PREFIX:mandate:not-search"`, `OFFER_NOT_FOUND = "$PREFIX:offer:not-found"`, `OFFER_ALREADY_EXISTS = "$PREFIX:offer:already-exists"`, `OFFER_VERSION_CONFLICT = "$PREFIX:offer:version-conflict"`.
- [ ] **Step 1:** Add the files with KDoc. On `Offer.documentIds`: « The mandate documents announced; only an agent who may edit the offer receives them. » On `Offer.documents`: « The current type, title and extracted figures of those documents, in the mandate's order; never a page, path or URL. » On `OfferSummary`: « What the mandate's *Offres* thread shows; never a document, a path nor the terms. » On `CreateOfferRequest`: « The accepted match the offer starts from; the server derives its listing, never a client-sent one. »
- [ ] **Step 2:** Add the four codes to `ErrorCode`, grouped with the mandate/offer entries; keep the existing constants untouched.
- [ ] **Step 3:** `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS.
- [ ] **Step 4:** Commit `feat(dto): add the offer contracts` (`Refs #514`), merge, and let `ndopify-dto-main.yml` release it. Bump `<ndopify-dto.version>` in the root `pom.xml` to the released version (`fix dependencies: ndopify-dto <version>`). Tasks 3–7 build against it.

### Task 3: Server — schema, entity, number, create/read endpoints

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V33_0__offer.sql`
- Create: `offer/server/domain/OfferEntity.kt`, `offer/server/dao/OfferRepository.kt`, `offer/server/service/OfferNumberGenerator.kt`, `offer/server/service/OfferService.kt`, `offer/server/mapper/OfferMapper.kt`, `offer/server/endpoint/OfferEndpoints.kt`
- Modify: `mandate/server/service/MandateAccessService.kt` (`ensureIsAgent`, `isAgent`)
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/CreateOfferEndpointTest.kt`, `SearchOfferEndpointTest.kt`, `GetOfferEndpointTest.kt`, `offer/server/service/OfferNumberGeneratorTest.kt`, `offer/server/mapper/OfferMapperTest.kt`, `mandate/server/service/MandateAccessServiceTest.kt`, fixtures under `src/test/resources/db/test/offer/`

**Interfaces:**
- Consumes: Task 2's DTOs; `MandateService.findById(id, forUpdate = true)`, `MatchService.findById`, `ListingService.findById`, `MandateDocumentService.search`, `OwnershipDocumentTypes.IDENTITY`, `TenantService.findById`, `TenantContext`, `Clock`.
- Produces:
  - `MandateAccessService.ensureIsAgent(mandate: MandateEntity)` — 403 `MANDATE_ACCESS_DENIED` unless the caller's party is the mandate's agent; never an admin.
  - `MandateAccessService.isAgent(mandate: MandateEntity): Boolean` — true only for the mandate's agent.
  - `OfferService.create(request): OfferEntity`; `OfferService.find(id): Offer`; `OfferService.search(mandateId, limit, offset): List<OfferSummary>`; `OfferService.count(mandateId): Long`.
  - `OfferMapper.toOffer(entity, documents, withDocumentIds): Offer`; `OfferMapper.toSummary(entity): OfferSummary`.
  - `POST /v1/offers` → `CreateOfferResponse`; `GET /v1/offers?mandate-id=` → `SearchOfferResponse`; `GET /v1/offers/{id}` → `GetOfferResponse`.
  - Create error order: 404 `MANDATE_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, 409 `MANDATE_NOT_APPROVED`, 409 `MANDATE_NOT_SEARCH`, 404 `MATCH_NOT_FOUND` (unknown or another mandate), 409 `MATCH_NOT_ACCEPTED`, 404 `LISTING_NOT_FOUND`, 409 `LISTING_NOT_PUBLISHED`, 400 `HTTP_INVALID_PARAMETER` on `matchId` (listing type mismatch), 409 `OFFER_ALREADY_EXISTS` (with `data["offerId"]`), 400 `HTTP_INVALID_PARAMETER` on `price` / `leaseTerm` / `advanceRent` / `securityDeposit` / `comment`, 400 on `documentIds`.
- [ ] **Step 1: Write the failing endpoint tests.**
  - `CreateOfferEndpointTest` (fixtures: an APPROVED SEARCH mandate of agent A; an ACCEPTED match of it on A's PUBLISHED rental listing; a second ACCEPTED match on another listing; an ACTIVE match; a match of another mandate; a SALE listing on a RENTAL mandate; an unpublished listing; an identity document, a payslip, another mandate's payslip, an UPLOADED document; a second tenant):
    - `creates a numbered draft`: POST as A with `mandateId` and `matchId`; 200; the response's id; the row has `OFF-<year>-000001`, DRAFT, the mandate, the match, the match's listing, the tenant's currency, `MONTHLY` for a rental, the terms; the document ids saved.
    - `creates a sale draft`: price, arrhes, `NONE` periodicity.
    - `increments the number per tenant and year`: two creates → 000001, 000002; another tenant's first is 000001.
    - `rejects an unapproved mandate` (ASSIGNED): 409 `MANDATE_NOT_APPROVED`, no row.
    - `rejects a listing mandate`: 409 `MANDATE_NOT_SEARCH`.
    - `rejects an unknown match`: 404 `MATCH_NOT_FOUND`.
    - `rejects another mandate's match`: 404 `MATCH_NOT_FOUND`, no row.
    - `rejects a non-accepted match` (ACTIVE): 409 `MATCH_NOT_ACCEPTED`, no row.
    - `rejects an unpublished listing` (SOLD): 409 `LISTING_NOT_PUBLISHED`, no row.
    - `rejects another type`: a SALE match on a RENTAL mandate → 400, parameter `matchId`.
    - `rejects a second offer on the same listing`: 409 `OFFER_ALREADY_EXISTS`, `error.data["offerId"]` is the existing id.
    - `accepts a new offer after deletion`: delete the first, create another → 200.
    - `rejects an identity document`, `a foreign document`, `a non-extracted document`: 400 on `documentIds`, no row.
    - `rejects a zero price`, `a missing lease term`, `an advance over 24`, `a comment over 1000`: 400 on the field, no row.
    - `refuses another agent and an admin`: 403 `MANDATE_ACCESS_DENIED` (admin too); no row.
    - `refuses another tenant`: 404 `MANDATE_NOT_FOUND` / `MATCH_NOT_FOUND`.
  - `SearchOfferEndpointTest`: `requires mandate-id` (400 `HTTP_MISSING_PARAMETER`); `returns the mandate's offers newest first` (number/price/status/matchId/listingId, no terms); `refuses another agent` (403); `a second tenant` (404/403).
  - `GetOfferEndpointTest`: `returns the terms and the live document figures` (a payslip's fields, then replace/re-extract it and read the new value); `leaves out a deleted document`; `never carries a page, path or URL` (assert the JSON body has no `path`, `pages`, `url`, `data` key and no document id when read as an admin); `returns documentIds only to the agent`; `unknown` 404; `another agent` 403; `another tenant` 404.
  - `OfferNumberGeneratorTest`: one sequence per tenant and year; a rollback leaves no gap.
  - `OfferMapperTest`: the `Money` (amount/currency/periodicity, `earnestMoney` in `NONE`), the summary, and the announced documents in the mandate's order; no page/path/url.
  - `MandateAccessServiceTest`: `ensureIsAgent refuses an admin`, `refuses another agent`, `accepts the mandate's agent`; `isAgent` false for an admin.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='CreateOfferEndpointTest,SearchOfferEndpointTest,GetOfferEndpointTest,OfferNumberGeneratorTest,OfferMapperTest,MandateAccessServiceTest'` → FAIL (unknown tables/classes).
- [ ] **Step 3: Implement.**
  - Write `V33_0__offer.sql`: `T_OFFER_SEQUENCE(tenant_id, year, value, PK(tenant_id, year))`; `T_OFFER` with the fields above, `UNIQUE(tenant_id, number)`, the three indexes; `T_OFFER_DOCUMENT(offer_id, document_id, PK both, FK offer ON DELETE CASCADE, FK document)`.
  - `OfferEntity` (`@TenantId`, `@Version`; `@ManyToOne` mandate, match and listing; `@ElementCollection` of `Long` for `documentIds` with `@CollectionTable(name="T_OFFER_DOCUMENT", joinColumns=[JoinColumn(name="offer_id")])` and `@Column(name="document_id")`; the terms, `currencyCode`, `pricePeriodicityType`, timestamps).
  - `OfferRepository`: `findByMandateIdOrderByIdDesc`, `existsByMandateIdAndListingId`, `countByMandateId`.
  - `OfferNumberGenerator`: the `T_OFFER_SEQUENCE` `LAST_INSERT_ID` pattern of `ContractNumberGenerator`, `OFF-<year>-%06d`, in the transaction.
  - `OfferService.create`: load the mandate (404), `ensureIsAgent` (403), status/type checks, load the match (404), check `match.mandate.id == mandate.id` (404 `MATCH_NOT_FOUND`), `match.status == ACCEPTED` (409), load the match's listing (404), `listing.status == PUBLISHED` (409), `listing.listingType == mandate.listingType` (400 on `matchId`), `mandateService.findById(mandateId, forUpdate = true)`, `existsByMandateIdAndListingId` (409 with `data["offerId"]`), validate terms (`price > 0`; rental `leaseTerm in 1..12`, `advanceRent`/`securityDeposit` null or `0..24`; `comment.length <= 1000`), validate documents (≤5, distinct, each `EXTRACTED` and not `OwnershipDocumentTypes.IDENTITY`, all of the mandate), normalize (a rental keeps advance/deposit/lease term, a sale keeps earnest money and clears the rental fields; the tenant's currency; `MONTHLY` for a rental, `NONE` for a sale), generate the number, save the entity with `match` and `listing` from the match.
  - `OfferService.find`: load the offer (404), the mandate, `ensureCanRead`, map with `withDocumentIds = access.isAgent(mandate)`.
  - `OfferService.search`: load the mandate, `ensureCanRead`, list and map summaries for the page; `count` returns the whole set for the response's `total`.
  - `OfferMapper`: the `Money` (amount/currency/periodicity, `earnestMoney` in `NONE`), the summary, and the documents from the mandate's documents by id in the mandate's order (`documentMapper.toMandateDocument(entity, emptyList())` then an `OfferDocument`).
  - `OfferEndpoints`: map HTTP; `search` requires `mandate-id` (400 `HTTP_MISSING_PARAMETER`); `limit` through `OffsetLimitPageRequest.limit`.
  - `MandateAccessService.ensureIsAgent`/`isAgent`.
- [ ] **Step 4:** Re-run the tests → PASS. Then `mvn verify` in `modules/ndopify-server`.
- [ ] **Step 5:** Commit `feat(server): draft an offer from an accepted match` (`Refs #514`).

### Task 4: Server — update, delete and the concurrency guard

**Files:**
- Modify: `offer/server/service/OfferService.kt` (`update`, `delete`), `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}`, `DELETE /{id}`)
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/UpdateOfferEndpointTest.kt`, `DeleteOfferEndpointTest.kt`

**Interfaces:**
- Consumes: Task 3's service/entity/repository.
- Produces: `POST /v1/offers/{id}` (`UpdateOfferRequest` → 200, no body); `DELETE /v1/offers/{id}` → 204.
  - Update order: 404 `OFFER_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, 409 `MANDATE_NOT_APPROVED`, 409 `MATCH_NOT_ACCEPTED`, 409 `OFFER_VERSION_CONFLICT`, 400 on the terms, 400 on `documentIds`.
  - Delete order: 404 `OFFER_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, then 204; the mandate lock is taken before the delete.

- [ ] **Step 1: Write the failing tests.**
  - `UpdateOfferEndpointTest`: `updates the draft in place` (same id/number, new price/comment/documents, version+1); `rejects a stale version` (409 `OFFER_VERSION_CONFLICT`, nothing changed); `rejects a mandate no longer approved` (409 `MANDATE_NOT_APPROVED`); `rejects a match no longer accepted` (409 `MATCH_NOT_ACCEPTED`); `rejects an identity document` / `a foreign document` (400 `documentIds`); `rejects a zero price` (400 `price`); `refuses another agent and an admin` (403); `refuses another tenant` (404).
  - `DeleteOfferEndpointTest`: `deletes the draft and its document rows` (204; the row and `T_OFFER_DOCUMENT` rows gone); `frees the property` (a create afterwards is 200); `refuses another agent and an admin` (403); `unknown` 404; `another tenant` 404.
  - The sequential endpoint test `rejects a second offer on the same listing` covers the rule; the mandate lock is the design the PR reviews (no two-thread race test: flaky in CI).
- [ ] **Step 2:** `mvn test -Dtest='UpdateOfferEndpointTest,DeleteOfferEndpointTest'` → FAIL.
- [ ] **Step 3: Implement.**
  - `update`: load the offer, load the mandate, `ensureIsAgent`, `mandate.status == APPROVED` (409), `offer.match.status == ACCEPTED` (409), `request.version != offer.version` (409), validate terms/documents (same rules as create), save `modifiedAt`, return the mapped offer.
  - `delete`: load the offer, load the mandate, `ensureIsAgent`, `mandateService.findById(mandate.id, forUpdate = true)`, `dao.delete(offer)`; the element collection rows go with it.
  - Add the endpoint methods and their KDoc error order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-server`.
- [ ] **Step 5:** Commit `feat(server): edit and delete an offer draft` (`Refs #514`).

### Task 5: Partner Central — the offer client and the pure rules/views

**Files:**
- Create: `ui/offer/OfferForm.kt`, `ui/offer/OfferRules.kt`, `ui/offer/OfferOutcomes.kt`, `ui/offer/OfferView.kt`, `ui/offer/OfferViews.kt`, `ui/offer/OfferDocumentViews.kt`, `ui/offer/MandateOfferView.kt`, `ui/offer/MandateOfferViews.kt`, `ui/offer/MatchOfferCardView.kt`, `ui/offer/MatchOfferViews.kt`
- Create: `client/ndopify/NdOfferClient.kt`
- Modify: `ui/match/MatchView.kt` (`accepted`), `ui/match/MatchViews.kt` (set it), `ui/document/MandateDocumentRules.kt` (`IDENTITY`)
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`, `ui/offer/OfferRulesTest.kt`, `OfferOutcomesTest.kt`, `OfferViewsTest.kt`, `OfferDocumentViewsTest.kt`, `MandateOfferViewsTest.kt`, `MatchOfferViewsTest.kt`, `ui/match/MatchViewsTest.kt` (the accepted flag)

**Interfaces:**
- Consumes: Task 2's DTOs (`MandateDocument`, `OfferDocument`, `DocumentField`); `TenantFormatter`, `TenantContext`, `DocumentFieldLabels`/`DocumentFieldValues`, `MandateDocumentLabels`, `ListingViews.label`, `MandateLabels.formatNumber`, `MandateRules.words`.
- Produces:
  - `MandateDocumentRules.IDENTITY: Set<DocumentType>` = `NATIONAL_ID`, `PASSPORT`.
  - `NdOfferClient.create(CreateOfferRequest): Long`, `get(id): Offer`, `search(mandateId): List<OfferSummary>` (`limit=100`), `update(id, UpdateOfferRequest)`, `delete(id)`.
  - `OfferForm(rent: String = "", price: String = "", advanceRent: String = "", securityDeposit: String = "", leaseTerm: String = "", earnestMoney: String = "", comment: String = "", documentIds: List<Long> = emptyList(), version: Long = 0)`.
  - `OfferRules.forListing(listing: Listing): OfferForm` (full amounts via `MandateLabels.formatNumber`, lease term only 1..12, advance/deposit as their months or "0"); `OfferRules.forOffer(offer: Offer): OfferForm`; `OfferRules.errors(form, listing, eligibleIds): Map<String, String>`; `OfferRules.createRequest(mandateId, matchId, form): CreateOfferRequest`; `OfferRules.updateRequest(form): UpdateOfferRequest`.
  - `OfferRules.eligible(documents: List<MandateDocument>): List<MandateDocument>` — `EXTRACTED` and not identity.
  - `OfferRules.tag(status: OfferStatus): MandateRules.Tag` — `DRAFT` is `Tag("Brouillon", "neutral")`, as the approved prototype; do not change it to `warning`.
  - `OfferRules.typeLabel(listingType: ListingType): String` (Location / Vente); `OfferRules.price(price: Money, formatter): String` (full money with `/ mois` for a rental); `OfferRules.documentLabel(type: DocumentType): String` (`MandateDocumentLabels.type`).
  - `OfferView(id, number, tag, typeLabel, listingTitle, place, listingUrl, terms: List<ReviewRowView>, documents: List<OfferDocumentView>, createdAt: String, customerName: String?, editable: Boolean, deletable: Boolean, mandateId: Long)` / `OfferViews.of(offer, listing: Listing?, locations, customerName, formatter)` — a missing listing leaves the property line with the offer's listing number.
  - `OfferDocumentView(typeLabel: String, title: String, figures: List<String>)` / `OfferDocumentViews.of(document: OfferDocument, formatter): OfferDocumentView` — each figure is the `DocumentFieldLabels` label and its `DocumentFieldValues` value; never a page/path.
  - `MandateOfferRowView(id: Long, number: String, price: String, tag: MandateRules.Tag, dateLine: String, title: String?, place: String?, listingId: Long)` and `MandateOfferSectionView(rows, unavailable)`; `MandateOfferViews.section(mandate, offers, listings, locations, formatter)` — `offers` null is `unavailable`.
  - `MatchOfferCardView(offerId: Long, number: String, href: String, tag: MandateRules.Tag)` and `MatchOfferViews.byMatch(offers: List<OfferSummary>): Map<Long, MatchOfferCardView>` keyed by `matchId`.
  - `OfferOutcomes.text(outcome: String): String?` / `OfferOutcomes.style(outcome: String): String` — `created`, `updated`, `changed`, `error`, `offer-deleted`, like `MandateOutcomes`.
  - `MatchView.accepted: Boolean = false` (set by `MatchViews.view` from `MatchStatus.ACCEPTED`).
- [ ] **Step 1: Write the failing tests.**
  - `NdOfferClientTest` (MockRestServiceServer): each method's URL/method/JSON body and the response parsing; `search` sends `mandate-id` and `limit=100`; `create` sends `mandateId` and `matchId` and no `listingId`.
  - `OfferRulesTest`: `prefills a rental from the listing` (300 000 with spaces, advance/deposit, lease term 12); `a listing lease term of 24 pre-fills none`; `prefills a sale` (price, no arrhes); `form of an offer`; `errors` for a zero rent/price, a missing lease term, an advance 25, a deposit 25, a 1 001-char comment, an ineligible document; `createRequest` carries `mandateId`/`matchId` and no listing; `updateRequest` carries the version and no mandate/match; `eligible` keeps only extracted non-identity documents.
  - `OfferViewsTest`: the rental rows (full money with `/ mois`), the sale rows (price, arrhes), the customer line, `editable`/`deletable` true for DRAFT; `OfferDocumentViewsTest` formats a payslip's fields with `DocumentFieldValues`, no path.
  - `MandateOfferViewsTest`: the thread rows newest first, `Brouillon` `neutral`, the number/price link, the date line, the listing line, `unavailable`.
  - `MatchOfferViewsTest`: an offer maps by its `matchId` to its linked number and badge; a match with no offer is absent from the map.
  - `MatchViewsTest`: an ACCEPTED match has `accepted = true`; an ACTIVE one false.
  - `OfferOutcomesTest`: `created`, `updated`, `changed`, `error` and `offer-deleted` texts and styles; an unknown outcome has no text.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='NdOfferClientTest,OfferRulesTest,OfferOutcomesTest,OfferViewsTest,OfferDocumentViewsTest,MandateOfferViewsTest,MatchOfferViewsTest,MatchViewsTest'` → FAIL.
- [ ] **Step 3: Implement** the pure classes and the client. Use `FindPropertyRules.parseAmount` for the strings; the error messages are the approved French copy. `OfferDocumentViews` uses the existing `DocumentFieldLabels`/`DocumentFieldValues`; never renders `pages`. `MatchOfferViews` keys by `OfferSummary.matchId`.
- [ ] **Step 4:** Re-run → PASS.
- [ ] **Step 5:** Commit `feat(npc): add the offer client and views` (`Refs #514`).

### Task 6: Partner Central — the mandate's *Offres* thread and the accepted match card's offer section

**Files:**
- Create: `templates/fragments/mandate-offers.html` (the section, like `mandate-documents.html`)
- Modify: `ui/mandate/MandateController.kt` (inject `NdOfferClient`; read the offers, add `offerSection` and `matchOffers`, word the deleted flash), `templates/mandate.html` (the *Offres* section before *Biens correspondants*; the match card's offer box)
- Create: `src/main/assets/css/offers.css` (the approved prototype's thread, match offer box and form-document rules; tokens only); modify `build-assets.mjs` (add `offers` after `document`)
- Test: `ui/mandate/MandateOfferViewsTest.kt` (already Task 5), `MandateTemplateTest.kt`, `MandateControllerTest.kt`, `MandateEditTemplateTest.kt` (constructor)

**Interfaces:**
- Consumes: Task 5's `NdOfferClient`, `MandateOfferViews`, `MatchOfferViews`, `MatchRules.matched`, `MatchView.accepted`, the mandate page's existing matches/listings/locations reads.
- Produces:
  - `MandateController` constructor gains `private val offerClient: NdOfferClient`.
  - `MandateController.render`: for a matched mandate, one secondary `offerClient.search(mandate.id)`; failing → `offerSection.unavailable = true`, never an empty section; `model.addAttribute("offerSection", MandateOfferViews.section(mandate, offers, listings, locations, formatter()))`; `model.addAttribute("matchOffers", MatchOfferViews.byMatch(offers.orEmpty()))`. When the offers read fails, the *Offres* section is unavailable and the match cards are not rendered (the approved prototype's `unavailable` state: an error is not *Aucune offre*).
  - The deleted-draft flash: `OfferController` redirects to `/mandates/{id}#offers-title` with the `offerDeleted` flash attribute; `MandateController.render` words it as « Brouillon supprimé. Le bien peut de nouveau recevoir une offre. » (success, `tabindex="-1"`) in the *Offres* section. `MandateController.OFFER_DELETED` is the constant.
  - The *Offres* section: the rows link `/offers/{id}`; no *Faire une offre* in the section head; the empty state points to the accepted match card. The match card's box: an offer → the linked number + `Brouillon`; no offer → *Aucune offre* + *Faire une offre* to `/mandates/{id}/offers/new?match={matchId}`; a non-accepted match → no box.
- [ ] **Step 1: Write the failing tests.**
  - `MandateTemplateTest`: `shows the Offres section on an approved search only` (none on a LISTING or an ASSIGNED search); `thread lists the offers newest first` (number, price, `Brouillon`, property, listing link); `offers unavailable is not an empty list and renders no match cards`; `empty state shows no Faire une offre`; `accepted match carries the offer box`; `no offer shows Aucune offre and Faire une offre`; `draft shows the linked number and Brouillon`; `a non-accepted match has no action`; `the deleted flash sits in the Offres section`.
  - `MandateControllerTest`: the offers read failure leaves the page usable, shows the unavailable alert and renders no match cards; the section is not called on a non-offerable mandate (verify `never`); the match offers map is built from the offer's `matchId`.
  - `MandateEditTemplateTest`: the constructor's new `offerClient` mock.
- [ ] **Step 2:** `mvn test -Dtest='MandateTemplateTest,MandateControllerTest,MandateEditTemplateTest'` → FAIL.
- [ ] **Step 3: Implement.** Add `offers.css` with the approved prototype's `.offer-list`, `.offer-row*`, `.match__offer*` and the form's document rows (tokens only) and add it to the CSS order after `document`. Add the *Offres* section to `mandate.html` before the `#matches-title` section, `th:if="${offerSection != null}"`. Port the match card's offer box from the approved prototype; build its rows with `MandateOfferViews` and `MatchOfferViews`.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-partner-central` (the Node build and the page-script suite).
- [ ] **Step 5:** Commit `feat(npc): show the mandate's offers and the accepted match's offer section` (`Refs #514`).

### Task 7: Partner Central — the offer form, the draft page, edit and delete (port the prototype)

**Files:**
- Create: `ui/offer/OfferController.kt` (the form GET/POST, the offer page, edit, delete), `templates/offer/form.html`, `templates/offer/show.html`
- Modify: `ui/offer/OfferRules.kt` (add `serverError(parameter: String?): Map<String, String>` mapping a server 400 parameter to the same French message), `ui/offer/OfferView.kt`/`OfferViews.kt`
- Modify: `templates/mandate.html` / `templates/fragments/mandate-offers.html` (the section's success alert), `src/main/assets/js/mandate.js` (the `offer-form` page's comment counter and the submit's busy state, ported from the prototype; every step still posts without it), `modules/ndopify-partner-central/CLAUDE.md`
- Test: `ui/offer/OfferControllerTest.kt` (form/draft/edit/delete), `OfferTemplateTest.kt`, `OfferFormTemplateTest.kt`, `MandateTemplateTest` (the flash after deletion)

**Interfaces:**
- Consumes: Task 5's classes; Task 6's mandate page; `CurrentAgent` and `ProfileRules.header` (every signed-in page), `NdMandateClient`, `NdMatchClient`, `NdMandateDocumentClient`, `NdCustomerClient`, `NdListingClient.get`, `NdLocationClient`/`SectorValidator` for the place names. The listing and customer reads are secondary: a failure leaves the property line with the listing number and the customer name out, never a 500.
- Produces:
  - `GET /mandates/{id}/offers/new?match={matchId}` — the form: the mandate (`MatchRules.matched`), the match (`matchClient.get`, `match.mandateId == mandate.id`, `match.status == ACCEPTED`), the listing (`listingClient.get(match.listingId)`, PUBLISHED and the mandate's type), the eligible documents (the mandate's `EXTRACTED`, non-identity), the prefilled `OfferForm`, `errors`, `sale`, `currency`, `documents`, `selectedIds`, `listing`, `back`, and the three locked views (`locked-match`, `locked-mandate`, `listing-unpublished`). The property is fixed; no picker.
  - `POST /mandates/{id}/offers` — validate (`OfferRules.errors`), create (`NdOfferClient.create`), redirect to `/offers/{offerId}?outcome=created`; a 400 re-renders the form with the field errors and the answers; a 409 `OFFER_ALREADY_EXISTS` renders the conflict view with the existing `offerId` from `error.data`; a 409 `MATCH_NOT_ACCEPTED` / `LISTING_NOT_PUBLISHED` / `MANDATE_NOT_APPROVED` / `MANDATE_NOT_SEARCH` / 403 / 404 renders the matching locked view; any other failure the generic form error.
  - `GET /offers/{id}` — the draft page: the offer (the mandate's agent), the mandate, the listing, the customer, the locations; `?delete=1` opens the server-rendered confirmation; the outcome flash (`created`, `updated`); a 404/403 renders the unknown/denied view.
  - `GET /mandates/{id}/offers/{offerId}/edit` — the form prefilled from the offer; the property read-only; the mandate's eligible documents; version hidden; the fixed-property hint.
  - `POST /mandates/{id}/offers/{offerId}` — validate, update; 409 `OFFER_VERSION_CONFLICT` re-renders with the answers and the changed message; 409 `MANDATE_NOT_APPROVED` / `MATCH_NOT_ACCEPTED` / 403 / 404 → the mandate page with `changed`.
  - `POST /offers/{id}/delete` — delete, redirect to `/mandates/{id}#offers-title` with the `offerDeleted` flash; the *Offres* section shows « Brouillon supprimé. Le bien peut de nouveau recevoir une offre. ».
- [ ] **Step 1: Write the failing tests.**
  - `OfferControllerTest` (form): `form is opened from the accepted match` (the match id is read; its listing is loaded); `form is prefilled from the listing` (300 000, advance/deposit, lease term); `a sale form`; `no eligible document`; `creates a numbered draft` (argumentCaptor<CreateOfferRequest>: `mandateId` and `matchId`; redirect to `/offers/{id}`; the flash); `server 400 keeps the answers and the field error`; `conflict points to the existing offer`; `match not accepted is the locked view`; `listing no longer published is the locked view`; `form of another agent's mandate is refused`.
  - `OfferControllerTest` (draft/edit/delete): `draft page shows only Modifier and Supprimer` (no send); `edit prefills and the property is read-only`; `updates the same offer` (argumentCaptor<UpdateOfferRequest>); `stale version keeps the answers and shows the changed message`; `delete confirmation is rendered on ?delete=1`; `delete posts and returns to the mandate`; `unknown/denied`.
  - `OfferTemplateTest` / `OfferFormTemplateTest`: a real label per control; the rental and sale terms; the document checkboxes carry the eligible ids and no `NATIONAL_ID`/`PASSPORT`; the no-documents empty state; the error summary links to the fields; the full amounts with the tenant's currency and no hard-coded FCFA; the property is fixed and says so; the draft page's number, *Brouillon*, *Modifier*, *Supprimer*, no *Envoyer*; the deletion form is `method="post"` with a `btn--danger` submit; the back link to `/mandates/{id}#matches-title`.
- [ ] **Step 2:** `mvn test -Dtest='OfferControllerTest,OfferTemplateTest,OfferFormTemplateTest,MandateTemplateTest'` → FAIL.
- [ ] **Step 3: Implement** the controller routes and port the approved `form.html`/`show.html` markup and copy. The form's document list comes from `OfferRules.eligible`; the offer page's document figures from `OfferDocumentViews`. The delete confirmation is the approved two-step `btn--danger` form. No send action anywhere.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-partner-central` (the page-script suite must stay green).
- [ ] **Step 5:** Commit `feat(npc): draft, edit and delete an offer from an accepted match` (`Refs #514`).

### Task 8: Documentation and the whole-change verification

**Files:**
- Modify: `modules/ndopify-dto/CLAUDE.md` (the `offer` package in the list), `modules/ndopify-server/CLAUDE.md` (the `offer` domain bullet: the endpoints, the error order, the number, the match-derived listing, the document reference, the one-open rule and the mandate lock, the access), `modules/ndopify-partner-central/CLAUDE.md` (the mandate page's *Offres* section, the accepted match card's offer box, the form/draft/edit/delete, the CSS bundle order, the new standing prototype pages)

- [ ] **Step 1:** Update the three module `CLAUDE.md` files with the exact rules the story adds, in the same PR (DOC-3). Do not duplicate the DESIGN.md components.
- [ ] **Step 2:** From the repository root, `mvn install -Dheadless=true` → BUILD SUCCESS (local MySQL running).
- [ ] **Step 3: Walk the flows with JavaScript disabled at 390 px.**
  - As A on an APPROVED SEARCH mandate: the *Offres* thread → an ACCEPTED match card → *Faire une offre* → form with the property fixed → save → draft `OFF-2026-000042` → *Modifier* → save → *Supprimer* → confirmation → back to the thread with the flash; the match card returns to *Aucune offre*.
  - Try a second offer on the same listing from a stale card: the conflict points to the existing draft.
  - Try a listing that left the market: the locked view.
  - Try a non-accepted match, an inactive mandate and an admin token at the API: locked/denied; an admin reads the offer but every write is refused; another agent sees neither the section nor the direct URLs.
- [ ] **Step 4:** The PR description: the deploy order (DTO release, then server, then Partner Central), the migration's version, the approved prototype (the accepted match card's *Offre* section, no picker, the fixed property, the three locked views, `Brouillon` `neutral`), the BIND-1 note (no data classification/provider register), and the coding, API/data, security, web and privacy definition-of-done checklists with a `Deviation:` line for any MUST not followed.
