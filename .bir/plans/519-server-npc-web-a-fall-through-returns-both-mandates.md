# A Fall-Through Returns Both Mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A records the *Sans suite* of an offer the owner accepted, with a required reason and optional *Précisions*; both mandates return to approved, the listing loses *Sous offre* and takes offers again, A can re-offer from the same accepted match, and the accepted offer keeps the trace of why the deal ended.

**Architecture:**
- `ndopify-dto` adds the fall-through contract: `OfferCloseReason.FALL_THROUGH` (after #520's already-merged `DEAL_CLOSED`), `OfferFallThroughReason`, `FallThroughOfferRequest`, the offer's and summary's fall-through fields. The two error codes are already on the default branch from #520 (`18f8d29c`). Additive only; released before the server and Partner Central build against it.
- `ndopify-server` adds `MandateService.returnToApproved` and `OfferFallThroughService` behind `POST /v1/offers/{id}/fall-through`. The offer keeps `OWNER_APPROVED`; its end is `closedAt` + `closeReason = FALL_THROUGH` + the reason/comment, the same pattern #520's close uses. The transition locks the offer, then both mandates in ascending id order, reverts them to `APPROVED` and writes nothing on a refusal.
- `ndopify-partner-central` adds A's action, its server-rendered confirmation and the *Sans suite* result on the offer page; every read that could say *Acceptée* (A's thread, the accepted match card, B's *Offres reçues* and received offer) derives *Sans suite* from the close date and reason. The reopened mandate pages need no controller change.
- `ndopify-web` is unchanged: #517's `underOffer` flag is derived from the listing mandate's status, so the revert retracts it on the next read.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/519 — the enriched story is the design artifact (AC-1 to AC-14, *Decisions and assumptions*, *Risks*). Product input: `docs/prd/001-offer-process/README.md` (§5.8, §6 *Fall through*, §9 decisions 3 and 4). Approved prototype (2026-12-06, on the default branch with this plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`sans-suite`, `sans-suite-form`, `sans-suite-form-sale`, `sans-suite-form-error`, `sans-suite-form-too-long`, `sans-suite-busy`, `sans-suite-busy-sale`, and the *Déclarer Sans suite* action on `accepted` / `accepted-sale`), `mandate-search.html` (`fall-through`), `mandate-listing.html` (`fall-through`), `offer-b.html` (`sans-suite`), `index.html` and `README.md` (the #519 record). `listing-public.html` is unchanged; its `published` state is the public state after a fall-through.

**Prerequisite:** #516 *B relays the offer and the owner decides* and #517 *the public listing says Sous offre* are merged. This plan builds on #516's `OfferStatus.OWNER_APPROVED`, `Offer.closedAt` / `closeReason`, `MandateStatus.UNDER_OFFER`, `OfferAcceptanceService`, `OfferAccessService.ensureIsSearchAgent`, `OfferRepository.findByIdForUpdate` and the offer pages. #520 *close at the offer's price* is the sibling at the other end of the same accepted offer: its DTO contract has already landed (`18f8d29c`: `OfferCloseReason.DEAL_CLOSED`, `ErrorCode.OFFER_NOT_OWNER_APPROVED`, `ErrorCode.MANDATE_NOT_UNDER_OFFER`, `CloseOfferRequest`, `Mandate.dealOfferId`), and it derives a `closed` state from the same `closedAt`. Reuse its codes; do not add them again. Tell the two endings apart by `closeReason`. If a shipped interface differs from the names below, adapt the calls, not the design; a plan revision is due only if a status, field or transition changes.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/` — `OfferCloseReason.kt` (append `FALL_THROUGH`), new `OfferFallThroughReason.kt`, new `FallThroughOfferRequest.kt`; `Offer.kt` and `OfferSummary.kt` (fall-through fields).
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` — read only: `OFFER_NOT_OWNER_APPROVED` and `MANDATE_NOT_UNDER_OFFER` are already there from #520; reuse them.
- `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-fall-through.sql` (new; renumber if V36 is taken at implementation — #520 plans a V36 of its own).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt` — `OfferFallThroughReasonConverter`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt` — the two columns.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mapper/OfferMapper.kt` — the two fields on `Offer` and `OfferSummary`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/{MandateService is in mandate/, OfferFallThroughService.kt is new}` — `mandate/server/service/MandateService.kt` (`returnToApproved`), `offer/server/service/OfferFallThroughService.kt` (new).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` — `POST /{id}/fall-through`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt` — `fallThrough`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/` — `OfferController.kt`, `OfferForms.kt`, `OfferOutcomes.kt`, `OfferView.kt`, `OfferViews.kt`, `OfferRules.kt`, `MandateOfferViews.kt`, `MatchOfferViews.kt`, `ReceivedOfferView.kt`, `ReceivedOfferViews.kt`.
- `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` and `offer/received.html`; `fragments/mandate-offers.html` / `fragments/mandate-offers-received.html` / `mandate.html` only if a row needs markup the views cannot supply (expected: none).
- `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/assets/js/partner-central.js`, `v2/README.md` — the standing prototype.
- Module docs: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1, AC-2 | Task 4 `FallThroughOfferEndpointTest` (`declares`, `a second declaration is refused`); Task 5 `OfferViewsTest` (`fallThroughable` only for A on an accepted open offer), `OfferTemplateTest` (the action, the confirmation's four reasons and version) |
| AC-3 | Task 4 `FallThroughOfferEndpointTest` (`declares`, `returns both mandates to approved`, `keeps the signatures and the frozen sheet`); Task 5 `OfferViewsTest` / `OfferTemplateTest` (`sans-suite` state, date, reason, précisions, reoffer, no action) |
| AC-4 | Task 5 `OfferViewsTest` (reoffer URL), Task 6 `MandateOfferViewsTest` / `MatchOfferViewsTest` / `MandateTemplateTest` (thread row and accepted match card *Sans suite*, *Faire une offre*, no *Sous offre* banner) |
| AC-5 | Task 6 `ReceivedOfferViewsTest` / `ReceivedOfferControllerTest` / `ReceivedOfferTemplateTest` / `MandateTemplateTest` (B's row and page with reason and précisions, no action, listing mandate active) |
| AC-6 | Task 4 `FallThroughOfferEndpointTest` (`the public read no longer says under offer`); Task 7 the unchanged `ListingPagesTest` / `ListingTemplateTest` |
| AC-7 | Task 4 `FallThroughOfferEndpointTest` (`a new offer on the same match is allowed`, `a closed competitor stays closed`) |
| AC-8, AC-9 | Task 4 `FallThroughOfferEndpointTest` (`refuses an offer not accepted`, `refuses an ended offer`, `refuses a mandate not under offer` — neither mandate nor offer changed); Task 3 `MandateServiceTest` |
| AC-10 | Task 4 `FallThroughOfferEndpointTest` (`a stale version`); Task 5 `OfferControllerTest` (`changed`), `OfferTemplateTest` (the flash keeps a way forward) |
| AC-11 | Task 4 `FallThroughOfferEndpointTest` (`a missing reason`, `an unknown reason`, `a comment over 1 000`); Task 5 `OfferControllerTest` / `OfferTemplateTest` (field errors, answers kept) |
| AC-12 | Task 4 `FallThroughOfferEndpointTest` (`refuses the listing agent and an admin`, `another tenant is not found`, `no token`); Task 5 `OfferControllerTest` |
| AC-13, AC-14 | Tasks 5–6 template tests (no JS, labels, 390 px manual walk, `TenantFormatter`, no contact/document/path/evidence); the existing tests stay green |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched; `DESIGN.md` is untouched.
- **API-1, API-2, API-3, API-4, API-5:** additive DTO changes only — a new enum value appended after `DEAL_CLOSED`, a new optional enum, a new optional request, two optional fields on `Offer`/`OfferSummary`; the two error codes are #520's and already shipped. A published type is never deleted or reordered into a new meaning (the close reasons are stored by name). The DTO is merged, released and `<ndopify-dto.version>` bumped before the server and Partner Central build against it (Task 2 is the gate). Wire types stay separate from entities: no column, path or storage URL reaches a DTO.
- **DATA-1, DATA-2, DATA-3, DATA-4, DATA-6:** one new migration adds two nullable columns to `T_OFFER`; the previous release ignores them, and an offer that never fell through has neither. Never edit `V33_0`/`V34_0`/`V35_0`; renumber V36 if another story landed first. No new index: the threads already filter on `(tenant_id, mandate_id|listing_id, status)`. No destructive work.
- **TEN-1, TEN-2, TEN-5, TEN-6:** every read and write stays tenant-filtered; the offer, its mandates and its listing are resolved through tenant-scoped repositories; a foreign id is not found, never written. `FallThroughOfferEndpointTest` runs a second tenant.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7, TRUST-1:** the search mandate's agent alone declares the fall-through; the listing's agent and an admin are refused; another party gets the repository's not-found answer (no existence leak); the buyer and the owner act on their e-signature link and never on the agent's action. **No admin bypass, nobody ends a deal on another's behalf.**
- **SEC-1, SEC-4, SEC-5:** validate the status, the version, the reason and the comment; errors name a stable error code and parameter, never a value; a refusal writes nothing. No contact detail, document, path, signature IP, user agent or salt in a log, an error or a page.
- **PRIV-2, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the reason and *Précisions* are the agent's declaration about the deal, shown to the two agents of the same offer; never a customer's contact, a document file/path/URL, an IP address, a user agent or a salt. Fixtures are synthetic. The customer pages are untouched.
- **SOC-1, SOC-2, SOC-4; DRY-1, DRY-4:** the fall-through transition lives in the `offer` domain (`OfferFallThroughService`), the mandate rule in `MandateService`, the page rules in `ui/offer/`; the `TenantFormatter`, the offer access service, the status→tag map, the outcome flashes, the match-card/thread builders and the signature block are reused, never copied. The shared contract is released, never copied.
- **KISS-1, KISS-5; YAGNI-1, YAGNI-2, YAGNI-4:** one service, one endpoint, one request, one derived page state; no new `OfferStatus`, notification, job, flag or component. The accepted status stays `OWNER_APPROVED`; the end is the close date and reason, so the e-signature mapping and the customer's read are unchanged. Delete nothing the story did not add.
- **TDD-1, TDD-2, TDD-3, TDD-7:** write the failing test first, through the endpoint, the service, the controller (MockMvc), the rendered templates (real Thymeleaf) and the client (`MockRestServiceServer`), with `kotlin.test` and mockito-kotlin; never assert private internals.
- **DOC-2, DOC-3:** KDoc on the new DTO types and fields, the fall-through service (error order in the order checked), `MandateService.returnToApproved` and the page views; `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-partner-central/CLAUDE.md` change in the same PR. Update the `Offer.closedAt` / `closeReason` KDoc, whose "null on an owner approval" is now false for an ended accepted offer.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-6; DS-1..DS-6:** every page and action works without JavaScript; the confirmation is a server-rendered form, never a JavaScript `confirm()`; one column at 390 px; named controls, visible labels and focus, text errors next to the field and in a summary, the answers kept; the badges carry their words; port the approved prototype's markup, copy and CSS; no new component, hex, size, radius or spacing. Dates and amounts through the `TenantFormatter`; reason labels from one place.
- **OPS-1, OPS-7, OPS-12:** the declaration is a synchronous state transition guarded by the offer's status, its close date and its version; it is idempotent (a second declaration is a 409 and writes nothing); no new job, provider or configuration key. The existing clients keep their configured timeouts.
- **Truthfulness:** *Sans suite* is the end of an accepted deal, not its close: no page says the transaction settled, a payment was collected, the lease/sale was signed or a final PDF exists. The reason is A's declaration, never presented as the owner's or the buyer's answer.

## Review Focus

1. **The accepted status is not the whole state.** A fallen-through offer stays `OWNER_APPROVED`; every read — A's panel, A's *Offres* row, the accepted match card, B's *Offres reçues* row and page, the mandate banners — must derive *Sans suite* from `closedAt` + `closeReason = FALL_THROUGH`. A reader that checks only the status keeps saying *Acceptée* while the deal is over. Pinned by Task 5's `OfferViewsTest` and Task 6's thread/card/B tests.
2. **Two mandates move together.** If either mandate is not `UNDER_OFFER`, neither reverts and the offer does not end; a partial write would leave one mandate active and the other parked. Pinned by Task 4's `FallThroughOfferEndpointTest` (`refuses a mandate not under offer` asserts neither mandate nor the offer changed) and Task 3's `MandateServiceTest`.
3. **A ends, B follows, nobody else acts.** Only the search mandate's agent declares; the listing's agent, an admin and another tenant are refused without an existence leak; the buyer and owner never act from their link. Pinned by Task 4's access tests and Task 5's controller tests.
4. **The customer's read must not regress.** Keeping the status means the e-signature portal keeps its accepted/approval read and needs no change. A new `OfferStatus` value or a status change here would fall through the portal's `else` branch and tell the buyer his signed offer is merely signed, or the owner a bare closed page. Pinned by the full `ndopify-esignature` run in Task 7.
5. **Two endings, one seam.** #520's close and this fall-through both start from an accepted, open offer and both set `closedAt`; a race must produce exactly one outcome, and the derived page states must tell them apart by `closeReason`. The transition locks the offer first, then both mandates in ascending id order (the order #520's close uses), re-checks the statuses under the locks and writes nothing on refusal. Pinned by Task 4's `a second declaration`, `a stale version` and the status re-checks; when #520 is merged, its `closed` branch must not swallow `FALL_THROUGH`.
6. **The contract moves first, once.** The DTO additions are additive and follow #520's already-merged close contract; its two error codes are reused, never re-added. A duplicate constant or a release that diverges from #520's is the failure. Pinned by Task 2's build and the DTO release gate.
7. **The public page reverts through the derived flag.** `Listing.underOffer` reads the listing mandate's status; no `ndopify-web` change and no second "under offer" source is added. Pinned by Task 4's public-read assertion and Task 7's unchanged web tests.
8. **The trace is kept, and it is true.** The result still shows the frozen terms, the documents and both signatures; the reason and *Précisions* are A's declaration. The copy never calls the fall-through a close and never claims a settlement, a payment, a contract or a PDF. Pinned by Task 5's template test and the manual walk.
9. **The prototype's shared *Fin de l'offre* zone.** Port only the #519 action: #520's *Clôturer* is not shipped before its story, and #543's *Signature* section is reused when it is on the branch, never duplicated. Pinned by Task 1 and Task 5's review of the template diff.

---

### Task 1: Port the approved #519 delta into the standing prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/assets/js/partner-central.js`, `v2/README.md`
- Modify only if a state needs a rule: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css` (expected none)

**Interfaces:**
- Consumes: the approved prototype `docs/prd/001-offer-process/prototype/` (`offer-a.html`, `offer-b.html`, `mandate-search.html`, `mandate-listing.html`), the #516 standing files (`v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`) and #543's signature block when present.
- Produces: the standing markup Tasks 5–6 port into the production templates; the prototype record of the #519 states.

- [ ] **Step 1:** In `v2/offer/show.html`, port A's #519 states from `offer-a.html`: the *Déclarer Sans suite* action in the *Fin de l'offre* zone of the accepted states, the server-rendered confirmation (`sans-suite-form`, `sans-suite-form-sale`) with the four reasons, the optional *Précisions* and the hidden version, the validation renders (`sans-suite-form-error`, `sans-suite-form-too-long`), the busy renders (`sans-suite-busy`, `sans-suite-busy-sale`), the *Sans suite* result and the `sans-suite` success flash. Do not add #520's *Clôturer* action: its story owns it.
- [ ] **Step 2:** In `v2/mandate.html`, add the search mandate's `fall-through` state (active again, the thread row *Sans suite* with the declaration date and reason, the accepted match card reading the ended offer and *Faire une offre*) and the listing mandate's `fall-through` state (*Offres reçues* row *Sans suite*, no *Sous offre* banner, no action), from `mandate-search.html` and `mandate-listing.html`.
- [ ] **Step 3:** In `v2/offer/received.html`, add B's `sans-suite` state from `offer-b.html`: *Sans suite* (neutral), the declaration date, the reason and the *Précisions*, the frozen sheet and both signatures, no action.
- [ ] **Step 4:** In `v2/assets/js/partner-central.js`, add the new state ids to the existing state switch. The default render stays server-complete without JavaScript; the switch only reveals a pre-rendered state.
- [ ] **Step 5:** In `v2/README.md`, record the #519 states and their relation to #516/#520/#543; note that `listing-public.html?state=published` is the public state after a fall-through. Keep every existing record.
- [ ] **Step 6:** Open `v2/offer/show.html?state=accepted`, `?state=sans-suite-form`, `?state=sans-suite-form-error`, `?state=sans-suite`, `v2/mandate.html?offers=fall-through` (search and listing), `v2/offer/received.html?state=sans-suite` at 390 px with JavaScript off: one column, the four reasons, the errors next to their field, the reason and *Précisions* on the result, no action on B's page.
- [ ] **Step 7:** Commit.

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the offer fall-through prototype"
```

### Task 2: DTO — the fall-through contract and the release gate

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferFallThroughReason.kt`, `offer/dto/FallThroughOfferRequest.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferCloseReason.kt`, `offer/dto/Offer.kt`, `offer/dto/OfferSummary.kt`, `error/dto/ErrorCode.kt`

**Interfaces:**
- Consumes: the existing `OfferCloseReason`, `Offer`, `OfferSummary`, `ErrorCode`.
- Produces:
  - `enum class OfferFallThroughReason { UNKNOWN, FINANCING_DECLINED, BUYER_WITHDRAWS, PROPERTY_UNAVAILABLE, OTHER }` — KDoc each value with the approved copy's meaning; `UNKNOWN` is never accepted by the server.
  - `data class FallThroughOfferRequest(val version: Long = 0, val reason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN, val comment: String? = null)` — KDoc: the version the confirmation was rendered at, the required reason, the optional *Précisions* (1 000 characters at most).
  - `OfferCloseReason.FALL_THROUGH` appended after the existing values (after #520's `DEAL_CLOSED` when present) — KDoc: the deal collapsed after the owner accepted; both mandates returned to approved.
  - `Offer.fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN` and `Offer.fallThroughComment: String? = null` after `closeReason`; `OfferSummary.fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN` after `closeReason`.
  - `ErrorCode.OFFER_NOT_OWNER_APPROVED` and `ErrorCode.MANDATE_NOT_UNDER_OFFER` already exist from #520's DTO commit: reuse them, add nothing.
  - The `Offer.closedAt` and `Offer.closeReason` KDoc now read: non-null on an offer that ended after an owner approval (its close or its fall-through); `closeReason` says which end.
- [ ] **Step 1:** Add the enum, the request and the fields with their KDoc; append `FALL_THROUGH` at the end of `OfferCloseReason` (stored by name, so no migration and existing values keep their meaning).
- [ ] **Step 2:** Confirm the two error codes are already present from #520's DTO commit; add nothing and keep every existing constant untouched.
- [ ] **Step 3:** Build the module alone: `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS. The DTO has no tests.
- [ ] **Step 4:** Commit.

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error
git commit -m "feat(dto): add the offer fall-through contract"
```

- [ ] **Step 5: Release gate.** #520's close contract is already on `main`; this story's additions go in the next `ndopify-dto` release. Merge the DTO change, let `ndopify-dto-main.yml` publish it, and bump `<ndopify-dto.version>` in the root `pom.xml`. Tasks 3–6 build against the released version; do not start Task 3 before it.

### Task 3: Server — both mandates return to approved

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`

**Interfaces:**
- Consumes: `MandateRepository.findByIdForUpdate`, `MandateEntity.status`, `modifiedAt`, `approvedAt`, `Clock`.
- Produces:
  - `@Transactional fun returnToApproved(id: Long, now: Date): MandateEntity` — locks the mandate (`findByIdForUpdate`), 404 [ErrorCode.MANDATE_NOT_FOUND] if missing, 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] unless it is `UNDER_OFFER` (no write), otherwise saves it `APPROVED` with `modifiedAt = now` and leaves `approvedAt` untouched. Publishes no event. KDoc: the caller must have locked and refreshed it first when it already holds the row in its session (the same note `markUnderOffer` carries); this is its reverse, never used on a closed mandate.
- [ ] **Step 1: Write the failing tests.** `MandateServiceTest`: `returnToApproved reopens an under-offer mandate` (APPROVED, `modifiedAt` set, `approvedAt` unchanged), `refuses a mandate not under offer and writes nothing` (APPROVED / CLOSED / CANCELLED each 409), `an unknown mandate is not found` (404).
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest=MandateServiceTest` → FAIL.
- [ ] **Step 3:** Implement `returnToApproved`; KDoc the error order and the no-event rule.
- [ ] **Step 4:** Re-run → PASS.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate
git commit -m "feat(server): return a mandate from under offer to approved"
```

### Task 4: Server — the offer fall-through and its consequences

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-fall-through.sql`, `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFallThroughService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt`, `offer/server/domain/OfferEntity.kt`, `offer/server/mapper/OfferMapper.kt`, `offer/server/endpoint/OfferEndpoints.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/FallThroughOfferEndpointTest.kt`, `offer/server/mapper/OfferMapperTest.kt`, plus `src/test/resources/db/test/offer/FallThroughOfferEndpoint.sql`
- Test base: extend `AbstractOwnerAnswerEndpointTest` (its `OwnerAnswerEndpoint.sql` fixture plus the new one), reuse `approve(LINK_WITH_OWNER)` to reach the accepted state where a test needs the real owner signature.

**Interfaces:**
- Consumes: #516's `OfferRepository.findByIdForUpdate`, `OfferAccessService.ensureIsSearchAgent`, `Offer.status`, `closedAt`, `version`, `mandate.id`, `listing.mandate.id`; Task 3's `MandateService.returnToApproved` / `findById(forUpdate = true)`; `EntityManager` for the refresh; `Clock`.
- Produces:
  - `V36_0`: `ALTER TABLE T_OFFER ADD COLUMN fall_through_reason VARCHAR(50) NULL, ADD COLUMN fall_through_comment VARCHAR(1000) NULL;` (renumber if V36 is taken; never edit an applied migration).
  - `OfferFallThroughReasonConverter : EnumConverter<OfferFallThroughReason>(..., null)` in `EnumConverters`.
  - `OfferEntity.fallThroughReason: OfferFallThroughReason? = null`, `OfferEntity.fallThroughComment: String? = null`; `OfferMapper.toOffer` / `toSummary` map them (`?: OfferFallThroughReason.UNKNOWN` on the DTO).
  - `OfferFallThroughService(dao, mandateService, access, em, clock)` with `@Transactional fun fallThrough(id: Long, request: FallThroughOfferRequest): OfferEntity`. Errors, in order: 404 `OFFER_NOT_FOUND` (unknown or another tenant), 403 `MANDATE_ACCESS_DENIED` (not the search agent; an admin is refused), 409 `OFFER_NOT_OWNER_APPROVED` (status not `OWNER_APPROVED` or `closedAt != null`), 409 `OFFER_VERSION_CONFLICT`, 400 `HTTP_INVALID_PARAMETER` on `reason` (`UNKNOWN`) and `comment` (over 1 000), then `returnToApproved`'s 404 `MANDATE_NOT_FOUND` / 409 `MANDATE_NOT_UNDER_OFFER`. Under the offer's lock, it locks both mandate ids in ascending order with `findById(forUpdate = true)` and `em.refresh`, calls `returnToApproved` for each, then saves the offer `closedAt = now`, `closeReason = FALL_THROUGH`, `fallThroughReason`, `fallThroughComment` (trimmed, blank = null), `modifiedAt = now`; the offer's status is unchanged. One transaction: a mandate refusal writes neither the offer nor the other mandate. Publishes no event. KDoc the lock order and the error order.
  - `POST /v1/offers/{id}/fall-through` → 200, no body.
- [ ] **Step 1: Write the failing tests.** `FallThroughOfferEndpointTest`: `declares` (status still `OWNER_APPROVED`, `closedAt`, `closeReason FALL_THROUGH`, reason and comment stored), `returns both mandates to approved` (search and listing, `approvedAt` kept), `keeps the signatures and the frozen sheet`, `the public read no longer says under offer` (`GET /v1/listings/{id}` → `underOffer = false`, `PUBLISHED`), `a new offer on the same match is allowed`, `a closed competitor stays closed`, `refuses an offer not accepted` (409), `refuses an ended offer` (a second declaration 409), `refuses a mandate not under offer` (409; neither mandate nor the offer changed), `a stale version` (409), `a missing reason` / `an unknown reason` / `a comment over 1 000` (400, the parameter names), `refuses the listing agent and an admin` (403), `another tenant is not found` (404), `no token` (401), `two declarations race` (exactly one 200). `OfferMapperTest`: `maps the fall-through fields onto the offer and the summary`, `an offer that never fell through reads UNKNOWN`.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='FallThroughOfferEndpointTest,OfferMapperTest'` → FAIL.
- [ ] **Step 3:** Implement the migration, the converter, the entity, the mapper, the service and the endpoint; update the `Offer`/`closeReason` KDoc; KDoc the service and the endpoint with the error order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-server/src/main/resources/db/migration modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa modules/ndopify-server/src/test
git commit -m "feat(server): declare an accepted offer sans suite"
```

### Task 5: Partner Central — A declares the fall-through

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`, `ui/offer/{OfferController,OfferForms,OfferOutcomes,OfferView,OfferViews,OfferRules}.kt`, `resources/templates/offer/show.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`, `ui/offer/{OfferControllerTest,OfferViewsTest,OfferRulesTest,OfferOutcomesTest,OfferTemplateTest}.kt`

**Interfaces:**
- Consumes: Task 2's `FallThroughOfferRequest`, `OfferFallThroughReason`, `Offer.fallThroughReason`, `Offer.fallThroughComment`, `Offer.closedAt`, `Offer.closeReason`; Task 4's `POST /v1/offers/{id}/fall-through`; the mandate status the controller already reads.
- Produces:
  - `NdOfferClient.fallThrough(id: Long, version: Long, reason: OfferFallThroughReason, comment: String?)` — `POST /v1/offers/{id}/fall-through` with `FallThroughOfferRequest(version, reason, comment)`, no response body.
  - `FallThroughForm(version: Long = 0, reason: String = "", comment: String = "")` in `OfferForms.kt`; `OfferController.show` gains `@RequestParam(required = false) fallThrough: String?` and opens the confirmation when `view.fallThroughable`; `POST /offers/{id}/fall-through` validates `reason` and `comment` (constants `REASON_REQUIRED = "Indiquez la raison de la fin de l'offre."`, `COMMENT_TOO_LONG = "Les précisions dépassent 1 000 caractères."`), re-renders with the answers on a local or server 400, redirects with `outcome=sans-suite` on success and `outcome=changed` on any 409 (`OFFER_VERSION_CONFLICT`, `OFFER_NOT_OWNER_APPROVED`, `MANDATE_NOT_UNDER_OFFER`); a 403/404 goes back to the page, anything else is `outcome=error`.
  - `OfferOutcomes.FALLEN_THROUGH = "sans-suite"` — text `"Sans suite enregistré."`, title null, style `success`.
  - `OfferView` gains `fallThroughable`, `fallThroughReasonLabel`, `fallThroughComment` (the existing `closedAt` carries the declaration date); `OfferViews.of` gains `searchUnderOffer: Boolean = false` and computes `state = "sans-suite"` when `status == OWNER_APPROVED && closedAt != null && closeReason == FALL_THROUGH`, `fallThroughable = actor && !listingAgent && status == OWNER_APPROVED && closedAt == null && searchUnderOffer`, and the reoffer URL for that same ending (a close by #520 is never reofferable).
  - `OfferRules.tag(status, forListing = false, fallThrough = false)` returns *Sans suite* (`warning` on A, `neutral` on B) when `fallThrough`; `OfferRules.fallThroughLabel(reason)` returns the approved labels (`Financement de l'acheteur refusé`, `Le client renonce`, `Le bien n'est plus disponible`, `Autre`). The form's radio copy is the approved prototype's four sentences.
- [ ] **Step 1: Write the failing tests.** `OfferViewsTest`: `sans-suite when the deal fell through`, `fallThroughable only for the search agent on an accepted open offer`, `a fall-through reoffers from the same match`, `a closed accepted offer does not reoffer` (the #520 shape, once present); `OfferRulesTest`: the two tones and the four labels; `OfferOutcomesTest`: the `sans-suite` text/style; `OfferControllerTest`: `the confirmation only for a fall-throughable offer`, `declares and redirects with sans-suite`, `keeps the answers on a missing reason`, `keeps them on a comment over 1 000`, `a stale version is changed`, `a non-accepted offer is changed`, `a mandate not under offer is changed`, `a 403/404 goes back`; `OfferTemplateTest`: the accepted page's action and confirmation (four radios, *Précisions* `maxlength`, hidden version, server-rendered POST), the validation errors, the `sans-suite` result with date/reason/précisions and *Faire une nouvelle offre*, the flash, both signatures kept, no close/withdraw/delete action.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='OfferControllerTest,OfferViewsTest,OfferRulesTest,OfferOutcomesTest,OfferTemplateTest,NdOfferClientTest'` → FAIL.
- [ ] **Step 3:** Implement the client, the controller, the outcomes, the views/rules and the template; port the approved `offer-a.html` markup (the *Fin de l'offre* zone holds only the #519 action; #520's close stays out; #543's signature block is reused when it is on the branch, never duplicated).
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc modules/ndopify-partner-central/src/main/resources/templates/offer modules/ndopify-partner-central/src/test
git commit -m "feat(npc): declare an accepted offer sans suite"
```

### Task 6: Partner Central — the reopened threads, cards and B's read

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/{MandateOfferViews,MatchOfferViews,ReceivedOfferView,ReceivedOfferViews}.kt`, `resources/templates/offer/received.html`; `fragments/mandate-offers.html`, `fragments/mandate-offers-received.html` and `mandate.html` only if a row needs markup the views cannot supply (expected: none)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/{MandateOfferViewsTest,MatchOfferViewsTest,ReceivedOfferViewsTest,ReceivedOfferControllerTest,ReceivedOfferTemplateTest}.kt`, `ui/mandate/{MandateControllerTest,MandateTemplateTest}.kt`

**Interfaces:**
- Consumes: Task 5's `OfferRules.tag(..., fallThrough)` and `OfferRules.fallThroughLabel`; `OfferSummary.status`, `closedAt`, `closeReason`, `fallThroughReason`; `Offer` fields.
- Produces:
  - `MandateOfferViews.dateLine`: for `OWNER_APPROVED` with `closedAt != null && closeReason == FALL_THROUGH`, `"Sans suite le ${date} · ${reason}"`; otherwise the existing lines (the #520 close line when present).
  - `MatchOfferViews.byMatch`: `tag = OfferRules.tag(status, fallThrough = isFallThrough)`, `reofferable = reoffer && (status in REOPENING || isFallThrough)`; `open` unchanged (a fallen-through offer holds nothing).
  - `ReceivedOfferView` gains `fallThroughReasonLabel` and `fallThroughComment`; `ReceivedOfferViews.of` sets `state = "sans-suite"` for the fall-through, `tag` neutral, timestamps, no action; `row` dates `"sans suite le … · raison"` and has no owner-answer sentence; `section` keeps the next action only for `WITH_AGENT`.
  - `templates/offer/received.html`: B's `sans-suite` state (info alert, date, reason, *Précisions*, frozen sheet and the two signatures, no action).
- [ ] **Step 1: Write the failing tests.** `MandateOfferViewsTest` (`the thread reads Sans suite with its date and reason`), `MatchOfferViewsTest` (`the fallen-through card reads Sans suite and offers a new offer`, `an open offer still holds the property`), `ReceivedOfferViewsTest` / `ReceivedOfferControllerTest` (`B reads the fall-through with the reason and précisions`, `no action`, `the row dates it`), `ReceivedOfferTemplateTest` (the state's markup, no action, signatures), `MandateControllerTest` / `MandateTemplateTest` (`a search reopened after a fall-through has no Sous offre banner and its match cards are back`, `a listing mandate reopened shows the Sans suite row and no action`).
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='MandateOfferViewsTest,MatchOfferViewsTest,ReceivedOfferViewsTest,ReceivedOfferControllerTest,ReceivedOfferTemplateTest,MandateControllerTest,MandateTemplateTest'` → FAIL.
- [ ] **Step 3:** Implement the derivations and B's state; port the approved `mandate-search.html` / `mandate-listing.html` / `offer-b.html` markup.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc modules/ndopify-partner-central/src/main/resources/templates modules/ndopify-partner-central/src/test
git commit -m "feat(npc): show the fallen-through offer on both threads"
```

### Task 7: Documentation, the public-page proof and the whole verification

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/{ListingPagesTest,ListingTemplateTest}.kt` (run, unchanged), `modules/ndopify-esignature` (run, unchanged)

**Interfaces:**
- Consumes: every earlier task's code.
- Produces: the module docs that describe the fall-through and the derived end; the proof that `ndopify-web` and `ndopify-esignature` need no change; the lesson, once.

- [ ] **Step 1:** Update `modules/ndopify-server/CLAUDE.md`: the `offer` domain's line names the fall-through service and its consequence (both mandates back to approved, the listing back on the market); the mandate section's under-offer paragraph names the reverse transition and that it publishes no event. Update `modules/ndopify-partner-central/CLAUDE.md`: the offer page's fall-through action/confirmation/result, the derived *Sans suite* state on the threads and the match card, B's read-only state, and the standing-prototype note. Do not narrate copy or field lists (DOC-3).
- [ ] **Step 2:** Confirm `MEMORY.md` holds the grooming lesson once (sibling plans name shared codes and releases); do not edit it — the lesson is already committed.
- [ ] **Step 3:** Run the full verification: `cd modules/ndopify-dto && mvn install`, then `cd modules/ndopify-server && mvn verify`, `cd modules/ndopify-partner-central && mvn verify`, `cd modules/ndopify-web && mvn verify`, `cd modules/ndopify-esignature && mvn verify`. All PASS. `ndopify-server` needs its local MySQL.
- [ ] **Step 4:** Confirm no production change outside the story: `git diff --stat origin/main -- modules/ndopify-web modules/ndopify-esignature modules/ndopify-web-core` prints nothing; the web tests pass, including `Vendu` / `Loué` and the `underOffer` false branch; the e-signature tests pass unchanged.
- [ ] **Step 5:** Walk the production pages with JavaScript off at 390 px: A's accepted offer → *Déclarer Sans suite* → confirmation → validation error → result; the reopened search mandate and match card; B's listing mandate and received offer; the public published listing. Every amount is in the tenant's format, every date has its year, the confirmation is server-rendered, no page scrolls sideways, no page claims a payment, a contract or a PDF.
- [ ] **Step 6:** Commit.

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(server, npc): document the offer fall-through"
```

## Self-Review Notes

- **Spec coverage:** AC-1..AC-14 map to Tasks 1–7 in the table; AC-3's trace is Task 4's stored fields plus Task 5's result; AC-6's public surface is Task 4's read assertion and Task 7's unchanged web run; AC-12's access is Task 4's tests.
- **Type consistency:** `OfferFallThroughReason`, `FallThroughOfferRequest.version/reason/comment`, `OfferFallThroughService.fallThrough`, `MandateService.returnToApproved(id, now)`, `NdOfferClient.fallThrough`, `OfferRules.tag(status, forListing, fallThrough)` and `fallThroughLabel` are used with the same names and types in every task.
- **No spec gap left open:** the offer keeps `OWNER_APPROVED`; every derived read branches on `closedAt` + `closeReason`; the status/field sharing with #520 is resolved by reusing its names; no notification, no #520 close, no #543 section is added here.
