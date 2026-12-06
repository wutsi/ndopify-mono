# Close at the Offer's Price — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A closes an accepted offer from *Sous offre* at the offer's frozen price; both mandates close together, the listing leaves the market, its open visits are cancelled, and each closed mandate names the offer with its price and both approval dates. No mandate closes any other way.

**Architecture:**
- `ndopify-dto` adds `Mandate.dealOfferId`, `CloseOfferRequest`, the deal-closed `OfferCloseReason` and two error codes; the old close request types and mandate fields are deprecated, not deleted, in this release (API-3).
- `ndopify-server` adds `OfferCloseService` and `POST /v1/offers/{id}/close`. It locks the offer, then the search and listing mandates in one transaction, closes both `CLOSED` at the offer's price and publishes the existing `MandateClosedEvent`; the listing and visit listeners then take the listing off the market and cancel its open visits. The mandate/match close endpoints, their services and tests retire.
- `ndopify-partner-central` adds A's close action and confirmation on the accepted offer page, the offer's closed state, and the closed search and listing mandate pages that read the deal's offer. The closing wizard and the mandate page's *Fermer le mandat* link retire.
- `ndopify-web` is unchanged: the existing `SOLD` / `RENTED` public page is the closed-listing surface this story pins.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/520 — the enriched story is the design artifact (AC-1 to AC-14, *Assumptions*, *Risks*). Product input: `docs/prd/001-offer-process/README.md` (§5.9, §5.10, §6 *Close*, §9 decision 7). Approved prototype (2026-12-05, on the default branch with this plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`accepted`, `accepted-sale`, `close-confirm`, `close-confirm-sale`, `close-busy`, `close-busy-sale`, `closed`, `closed-sale`, and the `close-changed` / `close-not-accepted` / `close-not-under-offer` flashes), `offer-b.html` (`closed`, `closed-sale`), `mandate-search.html` (`closed`, `closed-sale`, `closed-legacy`, `closed-offer-unavailable`), `mandate-listing.html` (`closed`, `closed-sale`), `listing-public.html` (`closed`, `closed-sale` — the shipped baseline, confirmed), `index.html`, `README.md` (the #520 record).

**Prerequisite:** #516 *B relays the offer and the owner decides* must be merged. This plan builds on its `MandateStatus.UNDER_OFFER`, `OfferStatus.OWNER_APPROVED`, `OfferAcceptanceService`, the two mandates' acceptance in one transaction, the offer's `closedAt` / `closeReason`, its buyer and owner `OfferSignature` rows and its listing-mandate access. If #516's merged interface differs from the names below, adapt the calls, not the design; a plan revision is due only if a status, field or transition changes.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/` — `CloseOfferRequest.kt` (new), `OfferCloseReason.kt` (add `DEAL_CLOSED`). `mandate/dto/Mandate.kt` (add `dealOfferId`). `error/dto/ErrorCode.kt` (two codes). `CloseMandateRequest.kt` / `CloseMatchRequest.kt` (deprecate).
- `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__mandate-deal-offer.sql` (new; renumber if V36 is taken at implementation) — `T_MANDATE.deal_offer_id`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferCloseService.kt` (new), `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/close`), `mandate/server/service/MandateService.kt` (`closeOnOffer`, remove `close` / `closeDeal`), `mandate/server/domain/MandateEntity.kt` (`dealOfferId`), `mandate/server/mapper/MandateMapper.kt`, `mandate/server/endpoint/MandateEndpoints.kt` and `match/server/endpoint/MatchEndpoints.kt` (remove `close`), `match/server/service/MatchService.kt` (remove `close`).
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/` — `client/ndopify/NdOfferClient.kt` (`close`), `client/ndopify/NdMandateClient.kt` / `NdMatchClient.kt` (remove `close`); `ui/offer/{OfferController,OfferView,OfferViews,OfferRules,OfferOutcomes,ReceivedOfferController,ReceivedOfferView,ReceivedOfferViews}.kt`; `ui/mandate/{MandateController,MandateView,MandateViews,MandateRules}.kt`; remove `ui/mandate/{MandateCloseController,MandateCloseForm,MandateCloseRules,MandateCloseViews,PendingMandateClose}.kt`.
- `modules/ndopify-partner-central/src/main/resources/templates/` — `offer/show.html`, `offer/received.html`, `mandate.html`; remove `mandate/close.html`.
- `modules/ndopify-partner-central/src/main/html/v2/` — `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js`, `assets/css/offers.css` only if a state needs a rule (expected none), `README.md`. Keep `mandate/close.html` and `v2/mandate/close.html`: they are historical prototype files, never deleted.
- `modules/ndopify-partner-central/src/main/assets/css/offers.css` — only if the production port needs a rule (expected none; the approved design reuses `.mandate-close`, `.review--reference`, `.status-tag` and alerts).
- Module docs: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`; `MEMORY.md` (one lesson).

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-2 | Task 4 `OfferCloseEndpointTest` (`closes both mandates`, `keeps the offer accepted`); Task 5 `OfferViewsTest` / `OfferTemplateTest` (`accepted` close action, `close-confirm`, `closed`) |
| AC-3, AC-4 | Task 4 `OfferCloseEndpointTest` (`refuses a second close`, `a stale version`, `refuses the listing agent and an admin`, `another tenant`, `two closes race`); Task 5 `OfferControllerTest` (the 409 outcomes) |
| AC-5 | Task 4 `OfferCloseEndpointTest` (`refuses a mandate that is not under offer` asserts neither mandate changed) |
| AC-6 | Task 4 `OfferCloseEndpointTest` (`the published listing of a sale is sold`, `a rental is rented`, `a listing not published is left as is`); Task 8 `ListingPagesTest` / `ListingTemplateTest` unchanged and passing |
| AC-7 | Task 4 `OfferCloseEndpointTest` (`publishes a MandateClosedEvent for each mandate`); the existing `VisitMandateEventListenerTest` / `VisitServiceTest` pin the visit sweep |
| AC-8, AC-9 | Task 6 `MandateControllerTest` / `MandateTemplateTest` / `MandateViewsTest` (the offer number, full price, both approval dates, rental and sale) |
| AC-10 | Task 6 `MandateControllerTest` / `MandateTemplateTest` (legacy no offer read, failed offer read shows unavailable) |
| AC-11 | Task 5 `OfferTemplateTest` (closed offer, no action) and `ReceivedOfferTemplateTest` (B's closed state) |
| AC-12 | Task 7 (the old endpoints and services removed; a grep proves no route or client remains) |
| AC-13 | Task 4 `OfferCloseEndpointTest` (`never carries`), Task 6 `MandateTemplateTest` (no contact/document/path) |
| AC-14 | Tasks 5–6 template tests (no JS, labels, 390 px, formatter, flash), Task 8 manual walk |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web` and `ndopify-esignature` are untouched; `ndopify-web-core` is untouched; `DESIGN.md` is untouched.
- **API-1, API-2, API-3, API-4, API-5:** additive DTO changes only in this release — a new optional `dealOfferId`, a new request type, a new enum value and two error codes. The deprecated `CloseMandateRequest`, `CloseMatchRequest`, `dealMatchId` and `dealOutside` remain in the published contract with a KDoc deprecation and are removed in a later release, after this one ships; no code writes or reads them. The DTO is merged, released and `<ndopify-dto.version>` bumped before the server and the web app build against it (Task 2 is the gate). Wire types stay separate from entities: no column, path or storage URL reaches a DTO.
- **DATA-1, DATA-2, DATA-3, DATA-4, DATA-6:** one new migration adds `T_MANDATE.deal_offer_id BIGINT NULL`, additive and nullable; the previous release ignores it. Never edit `V33_0`/`V34_0`/`V35_0`; renumber V36 if another story lands first. The legacy `deal_match_id` / `deal_outside` columns stay (dropping them is destructive, DATA-6, out of scope); the entity keeps reading them for legacy rows.
- **TEN-1, TEN-2, TEN-5, TEN-6:** every read and write stays tenant-filtered; the offer, the listing, the listing's mandate and the search mandate are resolved through tenant-scoped repositories; a foreign id is not found, never written. `OfferCloseEndpointTest` runs a second tenant.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7, TRUST-1:** the search mandate's agent alone closes; the listing's agent and an admin are refused; another party gets the repository's not-found answer (no existence leak); the buyer and owner act on their own e-signature link and never close. **No admin bypass, nobody closes on another's behalf.**
- **SEC-1, SEC-4, SEC-5:** validate the status, the version and the tenant; errors name a stable error code and parameter, never a value; a refusal writes nothing. No contact detail, document, path, signature IP, user agent or salt in a log, an error or a page.
- **PRIV-2, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the closed mandate page shows the offer's number, price and the two answers' dates only; the offer read remains the #516 agent/admin projection (never contact, document file/path/URL, IP, user agent or salt). Fixtures are synthetic.
- **SOC-1, SOC-2, SOC-4; DRY-1, DRY-4:** the close transition lives in the `offer` domain (`OfferCloseService`), the mandate fields in `MandateService`, the page rules in `ui/offer/` and `ui/mandate/`; the `TenantFormatter`, the status→tag map, the offer access, the `MandateClosedEvent` and its listing/visit listeners are reused, never copied. The shared contract is released, never copied.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one close service, one endpoint, one offer closed state derived from `closedAt`; no new status, notification, job, flag or component. Delete the old close code the change can reach (endpoints, services, wizard, clients, tests); the deprecated DTO types and legacy columns stay only for the stated compatibility path.
- **TDD-1, TDD-2, TDD-3, TDD-7:** write the failing test first, through the endpoint, the service, the controller (MockMvc), the rendered templates (real Thymeleaf) and the clients (`MockRestServiceServer`), with `kotlin.test` and mockito-kotlin; never assert private internals.
- **DOC-2, DOC-3:** KDoc on the DTO fields and types, the close service (error order in the order checked), `MandateService.closeOnOffer` and the page views; `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-partner-central/CLAUDE.md` change in the same PR; `MEMORY.md` gets the one lesson below.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-5; DS-1..DS-6:** every page and action works without JavaScript; the close confirmation is a server-rendered form, never a JavaScript `confirm()`; one column at 390 px; named controls, visible labels and focus, text errors next to the field and in a summary, the typed answers kept; the status badges carry their words; port the approved prototype's markup, copy and CSS; no new component, hex, size, radius or spacing. Full amounts on the offer sheet, the close confirmation and the closed mandates; short amounts on rows and threads; the `TenantFormatter` is the only formatter.
- **OPS-1, OPS-7, OPS-10, OPS-12:** the close is a synchronous state transition guarded by the offer status and version; it is idempotent (a second close is a 409 and writes nothing); the events run after the transaction through the existing listeners; no new job, provider or configuration key. The existing clients keep their configured timeouts.
- **Truthfulness:** the close records A's declaration; the copy never says the payment was collected, the lease/sale contract was produced or the customer is verified. The closed rental reads *Location conclue*, not *Bail signé*.

## Review Focus

1. **Two mandates, one transaction, one price.** The close locks the offer and both mandates in a fixed id order; if either mandate is not `UNDER_OFFER`, neither closes and the offer keeps its accepted state. A partial write would close one mandate at the deal's price while the other stays under offer. Pinned by Task 4's `OfferCloseEndpointTest` (`refuses a mandate that is not under offer`, `two closes race`) and Task 3's `MandateServiceTest`.
2. **A closes, B follows, nobody else acts.** Only the search mandate's agent may close; the listing's agent, an admin and another tenant are refused without an existence leak; the buyer and owner never act from their link. Pinned by Task 4's access tests and Task 5's controller tests.
3. **A close racing a fall-through.** #519 can return both mandates to `APPROVED`; the close checks the status under the locks, refuses with `MANDATE_NOT_UNDER_OFFER` and writes nothing. The page also stops offering the close when the search mandate is no longer `UNDER_OFFER`. Pinned by Task 4's refusal test and Task 5's `closeable` test.
4. **The listing and the visits follow the mandates.** The existing `MandateClosedEvent` listeners must still take a PUBLISHED listing to `SOLD` / `RENTED` and cancel the open visits of both mandates and the listing, while leaving a `CHECKED_IN` visit alone. Pinned by Task 4's listing test, the event assertion, and the existing `VisitMandateEventListenerTest` / `VisitServiceTest`.
5. **The closed mandate page tells the truth without a dead link.** A legacy `CLOSED` row has no `dealOfferId`: the page shows the close date and price and no offer line. A failed offer read shows *Offre indisponible*, never an empty list or a broken link. Pinned by Task 6's `MandateControllerTest` / `MandateTemplateTest`.
6. **The old close path is gone everywhere.** No endpoint, controller, template, client, test or page copy still offers a typed close; `grep` finds no `mandates/{id}/close`, `matches/{id}/close`, *Fermer le mandat* or *Bail signé* on the closed state. Pinned by Task 7 and Task 6.
7. **The contract moves in the right order.** The additive DTO is released before the server and the web app build against it; the deprecated types are not deleted in the same release that stops using them. Pinned by Task 2's release gate and the root `ndopify-dto.version` bump.
8. **The money and the dates.** Every close statement shows the frozen offer price in full, through `TenantFormatter`, with the buyer's and owner's approval dates and the close date; no hard-coded currency, pattern or *FCFA*. Pinned by Task 6's `MandateViewsTest` and Task 5's `OfferTemplateTest` and Task 8's manual walk.

---

### Task 1: Port the approved #520 delta into the standing prototypes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/assets/js/partner-central.js`, `v2/README.md`
- Modify only if a state needs a rule: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Do not delete: `modules/ndopify-partner-central/src/main/html/mandate/close.html`, `v2/mandate/close.html` (historical prototype)

**Interfaces:**
- Consumes: the approved prototype `docs/prd/001-offer-process/prototype/` (`offer-a.html`, `offer-b.html`, `mandate-search.html`, `mandate-listing.html`, `listing-public.html`), the #516 standing files (`v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`) and the #543 *Signature* section.
- Produces: the standing markup Tasks 5–6 port into the production templates; the prototype record of the #520 states.

- [ ] **Step 1:** In `v2/offer/show.html`, port A's #520 states from `offer-a.html`: the close action on `accepted` / `accepted-sale` (in the existing *Fin de l'offre* zone), `close-confirm` / `close-confirm-sale` (the server-rendered form, full non-editable price, offer number, listing), `close-busy` / `close-busy-sale`, `closed` / `closed-sale` (the neutral *Clôturée* tag, full price, both approval dates, link to the closed mandate) and the `close-changed` / `close-not-accepted` / `close-not-under-offer` warning flashes. Keep the #514/#515/#516/#527/#543 states unchanged.
- [ ] **Step 2:** In `v2/mandate.html`, add the closed search mandate (`closed`, `closed-sale`), the legacy closed mandate (`closed-legacy`) and the failed offer read (`closed-offer-unavailable`) from `mandate-search.html`; add the closed listing mandate (`closed`, `closed-sale`) from `mandate-listing.html`. Each closed state names the offer (linked), the full close price and both approval dates. Do not add a *Fermer le mandat* action; the flow now closes from the offer.
- [ ] **Step 3:** In `v2/offer/received.html`, add B's `closed` / `closed-sale` accepted outcome from `offer-b.html`: the accepted offer, the listing off the market, the two approval dates and no action.
- [ ] **Step 4:** In `v2/assets/js/partner-central.js`, add the new state ids (`close-confirm`, `close-confirm-sale`, `close-busy`, `close-busy-sale`, `closed`, `closed-sale`, the mandate closed states and the B closed states) to the existing state switch, if the file keeps one. Keep the default render server-complete without JavaScript; the switch only reveals a pre-rendered state.
- [ ] **Step 5:** In `v2/README.md`, record the #520 states and their relation to #516/#543; note that `mandate/close.html` is historical and no longer linked. Keep the existing structure and every existing record.
- [ ] **Step 6:** Open `v2/offer/show.html?state=accepted`, `?state=close-confirm`, `?state=closed`, `v2/mandate.html?state=closed`, `v2/mandate.html?state=closed-legacy`, `v2/offer/received.html?state=closed` at 390 px with JavaScript off: one column, full amounts, both dates, no action on a closed page.
- [ ] **Step 7:** Commit.

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the offer close and closed-mandate prototype"
```

### Task 2: DTO — the deal offer, the close request and the release gate

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/CloseOfferRequest.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferCloseReason.kt`, `mandate/dto/Mandate.kt`, `error/dto/ErrorCode.kt`, `mandate/dto/CloseMandateRequest.kt`, `match/dto/CloseMatchRequest.kt`

**Interfaces:**
- Consumes: #516's `OfferStatus.OWNER_APPROVED`, `Offer.closedAt`, `Offer.closeReason`, `OfferSignature` (role `BUYER` / `OWNER`, decision `SIGNED`, `decidedAt`) and `Mandate.dealMatchId` / `dealOutside`.
- Produces:
  - `data class CloseOfferRequest(val version: Long = 0)` — the offer version the confirmation was rendered with.
  - `OfferCloseReason` appends `DEAL_CLOSED` after the existing values; KDoc: the deal settled at this offer's price (#520).
  - `Mandate.dealOfferId: Long? = null` after `finalPrice`; KDoc: the offer this mandate closed on, null for a legacy close and for an open mandate.
  - `ErrorCode.OFFER_NOT_OWNER_APPROVED` (`urn:wutsi:ndopify:error:offer:not-owner-approved`), `ErrorCode.MANDATE_NOT_UNDER_OFFER` (`urn:wutsi:ndopify:error:mandate:not-under-offer`).
  - `CloseMandateRequest`, `CloseMatchRequest`, `Mandate.dealMatchId`, `Mandate.dealOutside` keep their signatures and gain a KDoc deprecation: legacy close, never written after #520, removed in a later release.
- [ ] **Step 1:** Add the new types and fields with their KDoc; append `DEAL_CLOSED` to the end of `OfferCloseReason` (stored by name, so no migration and existing values keep their meaning).
- [ ] **Step 2:** Add the two error codes, grouped with the offer and mandate entries; keep every existing constant untouched.
- [ ] **Step 3:** Add the deprecation KDoc to the two old request types and the two old `Mandate` fields; do not remove them. `@Deprecated` is optional; if used, the warning must not fail the build (no `allWarningsAsErrors`).
- [ ] **Step 4:** Build the module alone: `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS. The DTO has no tests.
- [ ] **Step 5:** Commit. If #516's DTO release has not shipped, this additive change may ride in that release; otherwise it is a second, small release. Either way `ndopify-dto-main.yml` releases it, `<ndopify-dto.version>` in the root `pom.xml` is bumped, and Tasks 3–7 build against the released version.

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto
git commit -m "feat(dto): add the offer close contract"
```

### Task 3: Server — the mandate's deal offer and the paired close

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__mandate-deal-offer.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt`, `mandate/server/mapper/MandateMapper.kt`, `mandate/server/service/MandateService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`, `mandate/server/mapper/MandateMapperTest.kt`, `mandate/server/endpoint/GetMandateEndpointTest.kt`

**Interfaces:**
- Consumes: `MandateRepository.findByIdForUpdate`, `MandateEntity.status`, `approvedAt`, `finalPrice`, `age`, `ApplicationEventPublisher`, `TenantContext`, `Clock`.
- Produces:
  - `V36_0`: `ALTER TABLE T_MANDATE ADD COLUMN deal_offer_id BIGINT NULL;` (renumber if another story landed first; never edit an applied migration).
  - `MandateEntity.dealOfferId: Long? = null`; `MandateMapper.toMandate` maps it; the legacy `dealMatchId` / `dealOutside` stay mapped for old rows.
  - `MandateService.closeOnOffer(searchMandateId: Long, listingMandateId: Long, offerId: Long, finalPrice: Long, now: Date): List<MandateEntity>` — locks both mandates in ascending id order (`findByIdForUpdate`), 404 `MANDATE_NOT_FOUND` if either is missing, 409 `MANDATE_NOT_UNDER_OFFER` if either is not `UNDER_OFFER` (no write), otherwise saves each `CLOSED` with `finalPrice`, `dealOfferId = offerId`, `closedAt = now`, `age = age(approvedAt ?: createdAt, now)`, `modifiedAt = now`; publishes one `MandateClosedEvent` per mandate. KDoc lists the error order.
- [ ] **Step 1: Write the failing tests.** `MandateServiceTest` (`closeOnOffer closes both mandates`, `refuses either mandate not under offer and writes nothing`, `ages each mandate from its own approval`, `publishes one event per mandate`); `MandateMapperTest` (`maps the deal offer id`); `GetMandateEndpointTest` (`a closed mandate carries its deal offer`).
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='MandateServiceTest,MandateMapperTest,GetMandateEndpointTest'` → FAIL.
- [ ] **Step 3:** Implement the migration, the entity field, the mapper field and `closeOnOffer`; KDoc the method's lock order, error order and event publication.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-server/src/main/resources/db/migration modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate modules/ndopify-server/src/test
git commit -m "feat(server): close both mandates on an offer"
```

### Task 4: Server — the offer close and its consequences

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferCloseService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferCloseEndpointTest.kt`, `offer/server/service/OfferCloseServiceTest.kt`
- Test data: `modules/ndopify-server/src/test/resources/db/test/offer/CloseOfferEndpoint.sql`

**Interfaces:**
- Consumes: #516's `OfferRepository.findByIdForUpdate`, `OfferAccessService.ensureIsSearchAgent`, `Offer.status`, `closedAt`, `version`, `mandateId`, `listingId`, `price`; Task 3's `MandateService.closeOnOffer`; `ListingRepository.findById`; `OfferMapper`; `Clock`.
- Produces:
  - `OfferCloseService.close(id: Long, request: CloseOfferRequest): OfferEntity` — errors in order: 404 `OFFER_NOT_FOUND`, 403 `OFFER_ACCESS_DENIED` (not the search agent; an admin is refused), 409 `OFFER_NOT_OWNER_APPROVED` (status not `OWNER_APPROVED` or already closed), 409 `OFFER_VERSION_CONFLICT`, 404 `LISTING_NOT_FOUND` (the offer's listing is gone), then `MandateService.closeOnOffer`'s 404/409. Under the offer's lock; saves the offer `closedAt = now`, `closeReason = DEAL_CLOSED`, `modifiedAt = now`; the offer's status stays `OWNER_APPROVED`. One transaction: a mandate refusal rolls the offer change back.
  - `POST /v1/offers/{id}/close` → 200, no body.
- [ ] **Step 1: Write the failing tests.** `OfferCloseEndpointTest`: `closes both mandates at the offer price` (both `CLOSED`, `finalPrice`, `dealOfferId`, `closedAt`, `age`; offer `closedAt` and `DEAL_CLOSED`), `closes a sale at the offer price`, `keeps the offer accepted`, `refuses an offer not accepted by the owner` (409), `refuses a mandate that is not under offer` (409, neither mandate nor offer changed), `refuses a stale version` (409), `refuses a second close` (409), `refuses the listing agent and an admin` (403), `another tenant is not found` (404), `no token` (401), `the published listing of a sale is sold` / `a rental is rented`, `a listing not published is left as is`, `publishes a MandateClosedEvent for each mandate` (the listing/visit listeners are the existing ones; `VisitMandateEventListenerTest` / `VisitServiceTest` pin the visit sweep and a `CHECKED_IN` visit is left alone), `two closes race` (exactly one 200), `never carries` (no contact/document/path in the response or read). `OfferCloseServiceTest`: `a mandate refusal rolls the offer back`.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='OfferCloseEndpointTest,OfferCloseServiceTest'` → FAIL.
- [ ] **Step 3:** Implement the service and the endpoint; KDoc the error order and the transaction.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer modules/ndopify-server/src/test
git commit -m "feat(server): close an accepted offer at its price"
```

### Task 5: Partner Central — A closes the offer, the offer's closed state

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`, `ui/offer/{OfferController,OfferView,OfferViews,OfferRules,OfferOutcomes,ReceivedOfferController,ReceivedOfferView,ReceivedOfferViews}.kt`, `resources/templates/offer/show.html`, `resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`, `ui/offer/{OfferControllerTest,OfferViewsTest,OfferRulesTest,OfferOutcomesTest,OfferTemplateTest,ReceivedOfferControllerTest,ReceivedOfferViewsTest,ReceivedOfferTemplateTest}.kt`

**Interfaces:**
- Consumes: Task 2's `CloseOfferRequest`, Task 4's `POST /v1/offers/{id}/close`, #516's `Offer` (status, `closedAt`, signatures, listing) and `Mandate.status`.
- Produces:
  - `NdOfferClient.close(id: Long, version: Long)` — `POST /v1/offers/{id}/close` with `CloseOfferRequest(version)`, no response body.
  - `OfferController.show` accepts `?close=1`; when the offer is `OWNER_APPROVED`, not closed and the search mandate is `UNDER_OFFER`, the page offers the close; `closing` renders the server-side confirmation. `POST /offers/{id}/close` posts the version and redirects with `outcome=closed`, or `close-changed` (`OFFER_VERSION_CONFLICT`), `close-not-accepted` (`OFFER_NOT_OWNER_APPROVED`), `close-not-under-offer` (`MANDATE_NOT_UNDER_OFFER`); any other 403/404/409 is `close-changed` / the denied view; a `RestClientException` is `error`.
  - `OfferView` gains `closedAt`, `buyerApprovedAt`, `ownerApprovedAt`, `closeable`, `closing`; `state = closed` when `status == OWNER_APPROVED && closedAt != null`; no action on a closed offer. `OfferRules.tag` reads *Clôturée* `neutral` in that state on A's page; B's received page keeps *Acceptée* `success` (the offer is still accepted) with the closed alert.
  - `OfferOutcomes` gains `CLOSED`, `CLOSE_CHANGED`, `CLOSE_NOT_ACCEPTED`, `CLOSE_NOT_UNDER_OFFER` with the approved prototype's French copy.
  - `ReceivedOfferView` / `ReceivedOfferViews` add B's closed state (`closedAt`, both approval dates, no action); `ReceivedOfferController` never calls `close`.
- [ ] **Step 1: Write the failing tests.** `OfferControllerTest` (`the confirmation only for a closeable accepted offer`, `closes and redirects with closed`, `a stale version is close-changed`, `a non-accepted offer is close-not-accepted`, `a mandate not under offer is close-not-under-offer`, `the listing agent gets no close`); `OfferViewsTest` (`closed` state, closeable, both dates, no action); `OfferRulesTest` (*Clôturée* tag); `OfferTemplateTest` (`accepted` close action, `close-confirm` full price, `closed` no action and both dates); `ReceivedOfferViewsTest` / `ReceivedOfferTemplateTest` (B closed, no action); `NdOfferClientTest` (`close posts the version`).
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='OfferControllerTest,OfferViewsTest,OfferRulesTest,OfferOutcomesTest,OfferTemplateTest,ReceivedOfferControllerTest,ReceivedOfferViewsTest,ReceivedOfferTemplateTest,NdOfferClientTest'` → FAIL.
- [ ] **Step 3:** Implement; port the approved `offer-a.html` / `offer-b.html` markup into `offer/show.html` / `offer/received.html`; every amount through `TenantFormatter`, full on the close statement, short on rows.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc modules/ndopify-partner-central/src/main/resources/templates/offer modules/ndopify-partner-central/src/test
git commit -m "feat(npc): close the accepted offer at its price"
```

### Task 6: Partner Central — the closed mandates and the wizard's retirement

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/{MandateController,MandateView,MandateViews,MandateRules}.kt`, `resources/templates/mandate.html`, `client/ndopify/NdMandateClient.kt`, `client/ndopify/NdMatchClient.kt`
- Delete: `ui/mandate/{MandateCloseController,MandateCloseForm,MandateCloseRules,MandateCloseViews,PendingMandateClose}.kt`, `resources/templates/mandate/close.html`, and their tests `MandateCloseControllerTest`, `MandateCloseFormTest`, `MandateCloseRulesTest`, `MandateCloseTemplateTest`, `MandateCloseViewsTest`, `PendingMandateCloseTest`
- Test: `ui/mandate/{MandateControllerTest,MandateTemplateTest,MandateViewsTest,MandateRulesTest}.kt`, `client/ndopify/{NdMandateClientTest,NdMatchClientTest}.kt`

**Interfaces:**
- Consumes: Task 2's `Mandate.dealOfferId`, Task 5's `NdOfferClient.get`; #516's `Offer` (number, signatures).
- Produces:
  - `MandateController` reads the deal's offer (`dealOfferId`) as a secondary read; a failed read sets `dealOfferUnavailable`, never fails the page. `MandateViews.of` takes `dealOffer: Offer?` and `dealOfferUnavailable: Boolean`.
  - `MandateView` gains `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt`, `dealOfferUnavailable`; removes `listingId`, `listingLabel`, `counterpartId`, `counterpartLabel`, `clientLabel`, `outside` and `closable`.
  - `templates/mandate.html`: the `CLOSED` alert reads *Location conclue* / *Vente conclue* (never *Bail signé*), states the close date, price and age, then an info list with the offer link, the full close price, the buyer's approval date (labelled *Accord de votre client* on a search, *Accord de l'acquéreur* on a listing), the owner's approval date and the close date. A legacy close shows the date and price and no offer line; a failed offer read shows the offer section as *Offre indisponible*. Remove the *Fermer le mandat* action and change the *Et ensuite ?* hint to close the accepted offer from its page.
  - `NdMandateClient.close` and `NdMatchClient.close` are removed with their tests; `MandateController` loses the `?end=close` redirect.
- [ ] **Step 1: Write the failing tests.** `MandateControllerTest` (`a closed mandate reads its offer`, `a legacy close makes no offer read`, `a failed offer read marks it unavailable`, `no close link on an approved mandate`, `?end=close no longer redirects to a wizard`); `MandateTemplateTest` (`closed rental names the offer, full price and both dates`, `closed sale`, `legacy closed`, `offer unavailable`, `no Fermer le mandat`, `the hint points at the offer`); `MandateViewsTest` (the deal offer fields, no `closable`); `MandateRulesTest` (*Clôturé* `neutral`); `NdMandateClientTest` / `NdMatchClientTest` (no close method).
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='MandateControllerTest,MandateTemplateTest,MandateViewsTest,MandateRulesTest,NdMandateClientTest,NdMatchClientTest'` → FAIL.
- [ ] **Step 3:** Implement the offer read and the closed states; set `MandateRules.TAGS[CLOSED]` to *Clôturé* `neutral` (the approved prototype); delete the closing wizard and its tests; remove the close clients and the mandate page's close link; port the approved `mandate-search.html` / `mandate-listing.html` markup.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Prove the retirement: `grep -rn "Fermer le mandat\|mandates/{id}/close\|Bail signé" modules/ndopify-partner-central/src/main/kotlin modules/ndopify-partner-central/src/main/resources/templates || true` prints nothing.
- [ ] **Step 6:** Commit.

```bash
git add -u modules/ndopify-partner-central/src
git commit -m "feat(npc): name the closed mandate's offer and retire the closing wizard"
```

### Task 7: Server — retire the mandate and match close paths

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`, `mandate/server/service/MandateService.kt`, `match/server/endpoint/MatchEndpoints.kt`, `match/server/service/MatchService.kt`
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CloseMandateEndpointTest.kt`, `mandate/server/service/MandateServiceCloseDealTest.kt`, `match/server/endpoint/CloseMatchEndpointTest.kt`, `src/test/resources/db/test/mandate/CloseMandateEndpoint.sql`, `src/test/resources/db/test/match/CloseMatchEndpoint.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt` (remove the close case), `mandate/server/service/MandateServiceTest.kt` (remove the old `close` cases)

**Interfaces:**
- Consumes: Task 4's `OfferCloseService` being the only close path.
- Produces: no `POST /v1/mandates/{id}/close`, no `POST /v1/matches/{id}/close`, no `MandateService.close` / `closeDeal`, no `MatchService.close`. The deprecated DTO types remain unused; the legacy `Mandate` fields remain mapped for old rows.
- [ ] **Step 1:** Remove the two endpoints and their service methods; remove the close tests, fixtures and the `MandateAccessEndpointTest` close case. Keep the `Listing` and `Visit` listeners untouched: they consume `MandateClosedEvent`, which Task 3/4 still publish.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test` → PASS; `mvn verify`.
- [ ] **Step 3:** Prove the removal: `grep -rn "mandates/{id}/close\|matches/{id}/close\|fun closeDeal\|fun close(id: Long, request: CloseMandateRequest)" modules/ndopify-server/src/main || true` prints nothing.
- [ ] **Step 4:** Commit.

```bash
git add -u modules/ndopify-server/src
git commit -m "refactor(server): retire the mandate and match close paths"
```

### Task 8: Documentation, the whole-change verification and the public page

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`, `MEMORY.md`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/{ListingPagesTest,ListingTemplateTest}.kt` (run, unchanged), `modules/ndopify-esignature` (run, unchanged)

**Interfaces:**
- Consumes: every earlier task's code.
- Produces: the module docs that describe the close and the retired paths; the one `MEMORY.md` lesson; the proof that `ndopify-web` needs no change.

- [ ] **Step 1:** Update `modules/ndopify-server/CLAUDE.md`: the mandate section's close paragraph now says the only close is `OfferCloseService` / `POST /v1/offers/{id}/close`, the migration and `dealOfferId`, and the deprecated fields; add the offer domain's close service to its listing. Update `modules/ndopify-partner-central/CLAUDE.md`: the offer page's close/closed states, the closed mandate page's offer read, and the closing wizard's removal (with the historical standing-prototype note).
- [ ] **Step 2:** Add the lesson to `MEMORY.md` (format from `CLAUDE.md`):
  ```text
  - 2026-12-05 · [analyst] A published DTO type cannot be removed in the same release that stops using it — the DTO releases before its consumers build, so removing it breaks main between the two; mark it deprecated and remove it in a later release (#520's close requests/fields stay one release). (#520)
  ```
- [ ] **Step 3:** Run the full verification: `cd modules/ndopify-dto && mvn install`, then `cd modules/ndopify-server && mvn verify`, `cd modules/ndopify-partner-central && mvn verify`, `cd modules/ndopify-web && mvn verify`, `cd modules/ndopify-esignature && mvn verify`. All PASS. `ndopify-server` needs its local MySQL.
- [ ] **Step 4:** Confirm `ndopify-web` has no production change: `git diff --stat origin/main -- modules/ndopify-web` prints nothing; `ListingPagesTest` / `ListingTemplateTest` pass, including `Vendu` / `Loué` with the last published price and no call to action.
- [ ] **Step 5:** Walk the production pages with JavaScript off at 390 px: A's accepted offer → close confirmation → closed offer; the closed search mandate; B's closed listing mandate; the public closed listing. Every amount is in the tenant's format, every date has its year, the confirmation is server-rendered, no page scrolls sideways.
- [ ] **Step 6:** Commit.

```bash
git add MEMORY.md modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(server, npc): document the offer close and the retired close paths"
```

## Self-Review Notes

- **Spec coverage:** AC-1..AC-14 map to Tasks 1–8 in the table; AC-12's deprecation path is Task 2 + Task 7 and the grep in Task 7; AC-6's public surface is Task 8's unchanged `ndopify-web` run.
- **Type consistency:** `MandateService.closeOnOffer` uses the exact `(searchMandateId, listingMandateId, offerId, finalPrice: Long, now: Date)` signature in Tasks 3–4; `OfferCloseService.close` returns `OfferEntity`; `CloseOfferRequest.version` is the only request field; `MandateView` fields match the template names in Task 6.
- **No spec gap left open:** the offer's status stays `OWNER_APPROVED` and the closed state is derived from `closedAt` (so no e-signature status mapping changes); the public closed page is the shipped baseline; the legacy rows read without an offer; the deprecated DTO types are not deleted in this release.
