# B Relays the Offer and the Owner Decides — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A hands the buyer-signed offer to B, the listing's agent, who transmits it to the owner; the owner approves or refuses it on the e-signature portal, B may relay a refusal heard on the phone, an approval parks both mandates *Sous offre* and closes the competing offers, and A/B/the buyer each see the outcome from their own side.

**Architecture:**
- `ndopify-dto` gains the handoff/transmit/relay/owner-answer contracts, the new statuses and signature role, the refusal reason, the listing-mandate search filter and the new error codes. It is released first.
- `ndopify-server` grows the `offer` domain: `V35_0` adds the handoff/closure columns to `T_OFFER` and the relayed/reason columns to `T_OFFER_SIGNATURE`; `OfferHandoffService` moves `BUYER_SIGNED → WITH_AGENT → WITH_OWNER`, with the own-inventory collapse; `OfferAnswerService` adds the owner's read/approve/refuse; `OfferAcceptanceService` parks both mandates `UNDER_OFFER` and closes the competing offers in one transaction; `OfferAccessService` learns the listing agent and the owner, and B's received-offer search reads by listing mandate.
- `ndopify-partner-central` adds A's *Envoyer à l'agent du bien* (or the own-inventory *Transmettre au propriétaire*), B's *Offres reçues* on the listing mandate and B's offer page, and the *Sous offre* states on both mandates.
- `ndopify-esignature` extends `/offers/{linkId}` with the owner's decision states and the buyer's read-only outcome states, selected by the server-reported caller role.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, MJML mail templates, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/516 — the enriched story is the design artifact (AC-1 to AC-20, *Decisions taken in grooming*, *Assumptions*). Approved prototype (2026-12-05, on the default branch with this plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`signed`, `signed-own`, `with-b`, `with-owner`, `with-owner-own`, `relay-form-own`, `refused-own`, `accepted`, `refused`, `accepted-sale`, `closed-by-acceptance`), `offer-b.html` (`to-send`, `with-owner`, `approved`, `refused`, `closed-by-acceptance`, `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`), `offer-customer.html` (`owner-review`, `owner-review-sale`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `buyer-approved`, `buyer-refused-owner`), `mandate-search.html` (`under-offer`), `mandate-listing.html` (`under-offer`), `index.html`, `README.md` (the #516 record and the amount convention). No owner deadline (#518) and no final-PDF promise (#521).

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/` — `OfferStatus`, `OfferSignatureRole`, `Offer`, `OfferSignature`, `OfferSummary`, `SearchOfferRequest`, the new request types, `OfferRefusalReason`, `OfferCloseReason`; `mandate/dto/MandateStatus.kt`; `error/dto/ErrorCode.kt`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/` — `domain/OfferEntity.kt`, `OfferSignatureEntity.kt`, `OfferStatuses.kt`; `dao/OfferRepository.kt`, `OfferSignatureRepository.kt`; `service/OfferAccessService.kt`, `OfferHandoffService.kt`, `OfferAcceptanceService.kt`, `OfferAnswerService.kt`, `OfferService.kt`, `OfferSnapshot.kt`, `OfferHasher.kt`, `OfferAnsweredNotifier.kt`, `OfferHandoffNotifier.kt`; `event/OfferForwardedEvent.kt`, `OfferTransmittedEvent.kt`, `OfferAnsweredEvent.kt`, `OfferEventListener.kt`; `mail/OfferTransmittedMailet.kt`, `OfferForwardedMailet.kt`, `OfferAnsweredMailet.kt`; `bot/OfferForwardedBotlet.kt`, `OfferAnsweredBotlet.kt`; `endpoint/OfferEndpoints.kt`; `mandate/server/service/MandateService.kt`; `db/migration/common/V35_0__offer-handoff.sql`.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/...` — endpoint, service, mapper and notifier tests; fixtures under `src/test/resources/db/test/offer/`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/` — `client/ndopify/NdOfferClient.kt`; `ui/offer/{OfferController,ReceivedOfferController,OfferView,ReceivedOfferView,OfferViews,ReceivedOfferViews,OfferRules,OfferOutcomes,NdOfferClient}.kt`; `ui/mandate/{MandateController,MandateView,MandateViews,MandateRules}.kt`.
- `modules/ndopify-partner-central/src/main/resources/templates/` — `offer/show.html`, `offer/received.html`, `fragments/mandate-offers-received.html`, `mandate.html`; `src/main/assets/css/offers.css`; `src/main/html/v2/` (standing prototype).
- `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/` — `ui/offer/{OfferSignController,OfferSignForm,OfferRefuseForm,OfferSignView,OfferSignViews,OfferLabels}.kt`; `client/ndopify/NdOfferClient.kt`; `templates/offer.html`; `src/main/html/` (standing prototype).
- The four module `CLAUDE.md` files change in the same PR.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-3 | Task 4 `ForwardOfferEndpointTest`; Task 7 `OfferControllerTest` (forward confirmation and the refused forward), `OfferTemplateTest` (`signed` has *Envoyer à l'agent du bien* and *Retirer l'offre`) |
| AC-2 | Task 4 `ForwardOfferEndpointTest` (`forwards`, one notification); `OfferHandoffNotifierTest`; Task 7 `OfferOutcomesTest` |
| AC-4 | Task 4 `ForwardOfferEndpointTest` (`own inventory collapses`); Task 7 `OfferTemplateTest` (`signed-own` offers *Transmettre au propriétaire*, no *Envoyer à l'agent du bien*) |
| AC-5 | Task 6 `SearchOfferEndpointTest` (listing mandate, received statuses, empty/unavailable); Task 7 `ReceivedOfferViewsTest`, `MandateTemplateTest` (the *Offres reçues* section) |
| AC-6 | Task 6 `GetOfferEndpointTest` (B read); Task 7 `ReceivedOfferTemplateTest` (`no Accepter`, frozen terms, buyer name, no contact) |
| AC-7 | Task 4 `TransmitOfferEndpointTest`, `OfferTransmittedMailetTest`; Task 7 `ReceivedOfferControllerTest` |
| AC-8 | Task 4 `RelayOfferRefusalEndpointTest`, `OfferAnsweredNotifierTest`; Task 7 `ReceivedOfferControllerTest` (relay form) |
| AC-9 | Task 4/6 access tests; Task 7 `ReceivedOfferControllerTest` (denied) |
| AC-10 | Task 5 `GetOfferLinkEndpointTest` (owner role, owner before transmit, not-yours); Task 8 `OfferSignControllerTest` (`not-yours`, signed out) |
| AC-11 | Task 5/8 `OfferSignViewsTest`, `OfferSignTemplateTest` (owner review, consent, no deadline/PDF, no contact) |
| AC-12 | Task 5 `ApproveOfferEndpointTest`; Task 8 `OfferSignControllerTest` (approve, consent error), `OfferSignTemplateTest` (QR) |
| AC-13 | Task 5 `RefuseOfferByOwnerEndpointTest`; Task 8 `OfferSignControllerTest` (refuse with reason/comment) |
| AC-14 | Task 5 `GetOfferLinkEndpointTest` (buyer outcome, second submit); Task 8 `OfferSignView`/`OfferSignTemplateTest` (`buyer-approved`, `buyer-refused-owner`, `buyer-closed`) |
| AC-15 | Task 5 `OfferAcceptanceTest`, `ApproveOfferEndpointTest`; Task 6 `CreateOfferEndpointTest` (`listing under offer`); Task 7 `MandateTemplateTest` (*Sous offre* on both mandates) |
| AC-16 | Task 5 `RefuseOfferByOwnerEndpointTest`, `OfferAcceptanceTest` (no mandate change); Task 7 `OfferTemplateTest` (refused, reason, relayed) |
| AC-17 | Task 5 `OfferAcceptanceTest` (two approvals race, approval vs relay, second approve); Task 4 `RelayOfferRefusalEndpointTest` |
| AC-18 | Tasks 4–6 access tests (search agent, listing agent, owner, admin, another tenant) |
| AC-19 | Tasks 7–8 template tests (no JS, labels, errors, tenant formats, 390 px), Task 9 manual walk |
| AC-20 | Task 5/6 `GetOfferLinkEndpointTest` and `GetOfferEndpointTest` (`never carries`); Task 8 `OfferSignTemplateTest` |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`, `modules/ndopify-esignature`. `ndopify-web` and `ndopify-web-core` are untouched; `DESIGN.md` is untouched.
- **API-1, API-2, API-3, API-4, API-5:** additive DTO changes only; every new field has a default; new enum values are appended after the existing ones; error codes are stable, grouped by entity, and checked in the order each service KDoc lists. The DTO is merged, released and `<ndopify-dto.version>` bumped before the server and the web apps build against it (Task 2 is the gate). No entity, column, storage path, page or URL reaches a DTO.
- **DATA-1, DATA-2, DATA-3, DATA-4:** one new script `V35_0__offer-handoff.sql` (the next free version at implementation; renumber if another story lands first, never edit `V33_0`/`V34_0`). Additive nullable columns, no backfill: the previous release ignores them. Indexes `(tenant_id, listing_id, status)` and `(tenant_id, mandate_id, status)` for the received/closing reads. `T_OFFER_SIGNATURE` stays one row per role (`UNIQUE(offer_id, role)`).
- **TEN-1, TEN-2, TEN-5, TEN-6:** the new entity fields and the signature rows stay `@TenantId`; the listing mandate, the listing, the search mandate and the owner are resolved through tenant-filtered repositories; a foreign id is not found, never written. Every endpoint test runs a second tenant.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7, TRUST-1:** the search agent alone forwards; the listing's agent alone transmits or relays; the listing mandate customer alone approves or refuses, from an `e-signature` JWT whose party is theirs; an admin reads but never acts. Another agent is 403 or 404, another tenant is not found. The web apps act on no token claim: the server decides and tells the e-signature page the caller's role. **No admin bypass, nobody answers on another's behalf** (CLAUDE.md *Contract signing* applies to offers too).
- **SEC-1, SEC-4, SEC-5:** validate the status/version, the content hash, the refusal reason, the comment length (owner/relay 1 000, buyer 500), the IP address and the user agent as #515 does. Errors name a code and a parameter, never a value. No IP, user agent, salt, e-mail, link id, figure or comment in a log.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** B and the owner read the frozen documents' projection (type, title, fields, dates), never a file, page, path or URL; never the buyer's e-mail or phone, the mandate's other data, nor the signature's IP/user agent/salt. The owner's e-mail carries the property, the number and the link only. Fixtures synthetic. **BIND-1:** the repository has no data-classification or provider register to update; say so in the PR, do not invent one.
- **SOC-1, SOC-4; DRY-1, DRY-4:** the transitions live in the `offer` domain (`OfferHandoffService`, `OfferAcceptanceService`, `OfferAnswerService`), the page rules in `ui/offer/`; the owner's e-signature sign-in steps, the QR renderer, the `TenantFormatter`, the `ContractSignerService.grantAccess` and the notifier shape are reused, never copied. One status→tag map, one amount formatter, one reason-label map.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one handoff service, one acceptance service; no owner deadline or expiry job (#518), no final PDF (#521), no *Sans suite* or close (#519/#520), no notification to the buyer, a competing offer's agent or an admin, no counter-offer, no new DESIGN.md component. The buyer's 7-day deadline from #515 stays untouched.
- **TDD-1, TDD-2, TDD-3:** write the failing test first, through the endpoints, the services, the controllers (MockMvc), the rendered templates (real Thymeleaf), the mailets/botlets and the pure rules, with `kotlin.test` and mockito-kotlin. Never assert private internals.
- **DOC-2, DOC-3:** KDoc on the DTOs, the services (error order), the access helpers and the page views; `modules/ndopify-dto/CLAUDE.md`, `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md` and `modules/ndopify-esignature/CLAUDE.md` change in the same PR.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-5; DS-1..DS-6:** every page and action works without JavaScript (forms post and redirect with a one-line flash); one column at 390 px; named controls, visible labels, focus order, text errors next to the field and in the summary, the typed answers kept; every confirmation server-rendered, never a JavaScript `confirm()`. Port the approved prototype's markup, copy and CSS; no new component, hex, size, radius or spacing; any deviation named in the PR and shown to the approver.
- **OPS-1, OPS-7, OPS-10, OPS-12:** the new clients use the module's `RestClient.Builder` (existing timeouts); the transitions are guarded by their status under the offer's lock and are idempotent (a second submit is a 409 or shows the outcome); no new job, dependency or configuration key. The e-mail/notifications run after commit through the existing event/listener pattern.
- **Formatting (DRY-1):** every amount on a page or in an e-mail goes through the module's `TenantFormatter`: short on lists/cards/threads, full on the offer sheet, the decision pages, the close statements and the document figures, never a hard-coded pattern, currency symbol or `FCFA`. Dates likewise; the owner's answer shows date and time, never a deadline in this slice.
- **Decisions (story):** B is the listing's agent, the owner its mandate customer; one e-signature link for buyer and owner, the role from the JWT's party; the own-inventory handoff collapses; withdrawal ends at the handoff; the owner's answer has the signature's evidence, a relayed refusal is marked as relayed; acceptance is one transaction; competing offers close as *Refusée*; no notification to them; the buyer's link reads the answer; the public listing is #517.

## Review Focus

1. **The offer crosses the agent boundary.** B's read and the owner's read expose a buyer's financial data; the server must authorize from the offer's mandates (search agent, listing agent, listing customer) and must return the frozen projection only, never the buyer's contact, an identity document, a page, a path or a URL, nor the search mandate's other data. Pinned by Task 6's `GetOfferEndpointTest` (`B reads the offer`, `never carries`) and Task 5's `GetOfferLinkEndpointTest` (`never carries`).
2. **The owner's link is a key to personal data.** The link alone shows nothing; the owner signs in by e-mail → code; the server checks the `e-signature` JWT's party against the listing mandate's customer on every read and write, and the owner's role is refused before `WITH_OWNER`. The buyer and the owner on the same link see their own view, never the other's data. Pinned by `GetOfferLinkEndpointTest` (`owner before transmit`, `buyer after the answer`, `not yours`, `another tenant`) and Task 8's `OfferSignControllerTest`.
3. **One acceptance, two mandates, the competing offers.** The approval saves the owner's signature, sets both mandates `UNDER_OFFER` and closes every other open offer on the listing and every other open offer of the buyer's search mandate in **one transaction**, under locks; if either mandate is no longer `APPROVED`, nothing is written. The second of two racing approvals loses; the loser's offer closes as *Refusée*. Pinned by Task 5's `OfferAcceptanceTest` (`parks both mandates`, `closes the competitors`, `rolls back`, `two approvals race`) and Task 6's `CreateOfferEndpointTest` (`listing under offer`).
4. **A relayed refusal is not the owner's signature.** B's declaration is stored as the owner's refusal marked `relayed`, with B's id and name and no owner hash/QR; the owner's link then says an agent refused for him and offers no action. A must read *Refus relayé par l'agent du bien*, never a signature. Pinned by `RelayOfferRefusalEndpointTest`, `RefuseOfferByOwnerEndpointTest` and Task 7's `OfferTemplateTest`.
5. **The competing closures are bounded and complete.** The listing's open offers and the buyer's other open offers include drafts and awaiting/signed/with-agent/with-owner offers; the accepted one is excluded; each takes `CLOSED_BY_ACCEPTANCE`, its date and the right reason; no notification is sent; the one-open rule frees the properties only when the offer is closed. Pinned by `OfferAcceptanceTest` (`closes a draft`, `the buyer's other offer`, `the listing's other offer`, `the accepted one stays open`).
6. **The frozen content and the owner's signature.** The owner reads and signs the snapshot #515 froze; a document re-read or deleted after the send never changes it; the content hash is the same one the buyer signed; the owner's approve/refuse sends it back and a mismatch is 409. Pinned by `ApproveOfferEndpointTest` (`signs the frozen content`, `rejects a changed hash`), `RefuseOfferByOwnerEndpointTest`, and Task 8's `OfferSignViewsTest`.
7. **A page or e-mail that hard-codes money.** The approved prototype's short/full rule and the tenant's symbol/date formats must survive the port: every amount through `TenantFormatter`, no literal `FCFA` in a template or mailet, no short amount on the offer sheet, no full amount in a thread. Pinned by `OfferTemplateTest` and `OfferSignTemplateTest` (full amounts and the tenant's currency) and `OfferTransmittedMailetTest` (the e-mail carries no figure).

---

### Task 1: Port the approved #516 delta into the standing prototypes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/mandate.html`, `v2/offer/received.html` (new), `v2/assets/css/offers.css`, `v2/README.md`
- Create: `modules/ndopify-partner-central/src/main/html/v2/offer/received.html`
- Modify: `modules/ndopify-esignature/src/main/html/offer.html`, `src/main/html/README.md` (the e-signature prototype notes)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` only if a #516 state needs a reveal helper (the existing one is reused otherwise)

**Interfaces:**
- Consumes: the approved prototype `docs/prd/001-offer-process/prototype/` (`offer-a.html`, `offer-b.html`, `offer-customer.html`, `mandate-search.html`, `mandate-listing.html`), and the standing prototypes' headers, menus and asset paths.
- Produces: the standing markup Tasks 7–8 port into the production templates; the prototype record of the #516 states.

- [ ] **Step 1:** In `v2/offer/show.html`, port the #516 A states from `offer-a.html`: `signed` (*Envoyer à l'agent du bien*, *Retirer l'offre* in the danger zone), `signed-own`/`with-owner-own`/`relay-form-own`/`refused-own` (one *Transmettre au propriétaire* step, *Mon client refuse*, no *Approuver*), `with-b`, `with-owner`, `accepted`, `refused`, `accepted-sale`, `closed-by-acceptance`. Keep the #514/#515/#527 draft, send and buyer states unchanged; the owner deadline and the PDF promise are not ported.
- [ ] **Step 2:** Keep the approved amount convention in every ported state: the offer sheet, the decision pages and the close statements use the full `money` form with non-breaking spaces; the threads, rows and cards use the short `compactMoney` form; no state adds a hard-coded currency or pattern.
- [ ] **Step 3:** Create `v2/offer/received.html` from `offer-b.html`: `to-send`, `with-owner`, `approved`, `refused`, `closed-by-acceptance`, `relay-form`, `forward-error`, the sale states; full sheet amounts, the four refusal reasons, *Précisions* (1 000), no *Accepter*, no edit.
- [ ] **Step 4:** In `v2/mandate.html`, add the listing mandate's *Offres reçues* section from `mandate-listing.html` (`offers`, `under-offer`, `empty`, `unavailable`); in the search mandate's page keep the `under-offer` state; both mandates read *Sous offre* (`success`).
- [ ] **Step 5:** In `modules/ndopify-esignature/src/main/html/offer.html`, port the owner states (`owner-review`, `owner-review-sale`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`) and the buyer outcome states (`buyer-approved`, `buyer-refused-owner`) from `offer-customer.html`; keep the #515 buyer states; the same sign-in steps, the same stylesheet.
- [ ] **Step 6:** Update the standing prototypes' READMEs with the #516 record (states, amounts, no deadline/PDF). Keep the badge blocks and the existing structure.
- [ ] **Step 7:** Open `v2/offer/show.html?state=signed-own`, `v2/offer/received.html?state=to-send`, `v2/mandate.html?id=203`, and the e-signature `offer.html?state=owner-review` at 390 px with JavaScript off; no build yet.
- [ ] **Step 8:** Commit `docs(npc, esignature): port the offer handoff and owner decision prototype` (`Refs #516`).

### Task 2: DTO — handoff, owner answer, statuses and the listing-mandate search (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`, `OfferSignatureRole.kt`, `OfferSignature.kt`, `Offer.kt`, `OfferSummary.kt`, `SearchOfferRequest.kt`
- Create: `offer/dto/OfferRefusalReason.kt`, `OfferCloseReason.kt`, `ForwardOfferRequest.kt`, `TransmitOfferRequest.kt`, `RelayOfferRefusalRequest.kt`, `OwnerRefuseOfferRequest.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateStatus.kt`; `error/dto/ErrorCode.kt`

**Interfaces:**
- Consumes: #515's `OfferStatus` (`DRAFT, AWAITING_BUYER, BUYER_SIGNED, BUYER_REFUSED, WITHDRAWN, EXPIRED`), `OfferSignatureRole` (`UNKNOWN, BUYER`), `Offer`, `OfferSignature`, `OfferSummary`, `SearchOfferRequest`.
- Produces:
  - `enum class OfferStatus { UNKNOWN, DRAFT, AWAITING_BUYER, BUYER_SIGNED, BUYER_REFUSED, WITHDRAWN, EXPIRED, WITH_AGENT, WITH_OWNER, OWNER_APPROVED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE }` — KDoc: open = `DRAFT, AWAITING_BUYER, BUYER_SIGNED, WITH_AGENT, WITH_OWNER`; `CLOSED_BY_ACCEPTANCE` is a system closure.
  - `enum class OfferSignatureRole { UNKNOWN, BUYER, OWNER }`.
  - `enum class OfferRefusalReason { UNKNOWN, PRICE, TERMS, PROPERTY_UNAVAILABLE, OTHER }`.
  - `enum class OfferCloseReason { UNKNOWN, OTHER_OFFER_ACCEPTED, BUYER_ACCEPTED_OTHER_OFFER }`.
  - `Offer` gains `forwardedAt: Date? = null`, `transmittedAt: Date? = null`, `closedAt: Date? = null`, `closeReason: OfferCloseReason = UNKNOWN`, `callerRole: OfferSignatureRole = UNKNOWN` (the link read only; KDoc says so).
  - `OfferSignature` gains `reason: OfferRefusalReason = UNKNOWN`, `relayed: Boolean = false`, `relayedBy: String? = null` (the relaying agent's name for a relayed refusal).
  - `OfferSummary` gains `customerName: String = ""`, `buyerSignedAt: Date? = null`, `ownerDecision: OfferSignatureDecision = UNKNOWN`, `ownerDecidedAt: Date? = null`, `closedAt: Date? = null`, `closeReason: OfferCloseReason = UNKNOWN`.
  - `SearchOfferRequest` gains `@param:BindParam("listing-mandate-id") val listingMandateId: Long? = null`.
  - `ForwardOfferRequest(version: Long = 0)`, `TransmitOfferRequest(version: Long = 0)`, `RelayOfferRefusalRequest(version: Long = 0, reason: OfferRefusalReason = UNKNOWN, @get:Size(max = 1000) comment: String? = null)`, `OwnerRefuseOfferRequest(@get:NotEmpty contentHash: String = "", @get:NotEmpty @get:Size(max = 45) ipAddress: String = "", @get:Size(max = 1024) userAgent: String? = null, reason: OfferRefusalReason = UNKNOWN, @get:Size(max = 1000) comment: String? = null)`.
  - Error codes: `OFFER_NOT_BUYER_SIGNED` (`$PREFIX:offer:not-buyer-signed`), `OFFER_NOT_WITH_AGENT`, `OFFER_NOT_WITH_OWNER`, `OFFER_NOT_RELAYABLE`, `LISTING_UNDER_OFFER` (`$PREFIX:listing:under-offer`).
  - `MandateStatus` appends `UNDER_OFFER`.
- [ ] **Step 1:** Add the types with KDoc. On `Offer.callerRole`: « Which side of the offer the e-signature link's caller is; only the link read carries it. » On `OfferSummary`: « What a thread shows; the buyer's name and the two answers' dates, never a document nor the terms. » On `OfferCloseReason`: « Why an offer closed without an answer; #519/#520 add their own endings. »
- [ ] **Step 2:** Add the five codes to `ErrorCode`, grouped with the offer/listing entries; keep the existing constants untouched.
- [ ] **Step 3:** `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS.
- [ ] **Step 4:** Commit `feat(dto): add the offer's handoff and owner answer` (`Refs #516`); merge, let `ndopify-dto-main.yml` release it, bump `<ndopify-dto.version>` in the root `pom.xml`. Tasks 3–8 build against it.

### Task 3: Server — schema, entities, mandate status and the offer access

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V35_0__offer-handoff.sql`
- Modify: `offer/server/domain/OfferEntity.kt`, `OfferSignatureEntity.kt`, `OfferStatuses.kt`; `offer/server/dao/OfferRepository.kt`, `OfferSignatureRepository.kt`; `offer/server/service/OfferAccessService.kt`; `mandate/server/service/MandateService.kt`
- Test: `offer/server/service/OfferAccessServiceTest.kt`, `offer/server/dao/OfferRepositoryTest.kt` (or the endpoint tests that exercise it), `mandate/server/service/MandateServiceTest.kt`

**Interfaces:**
- Consumes: #515's `OfferEntity`, `OfferSignatureEntity`, `OfferStatuses`, `OfferRepository`, `OfferSignatureRepository`, `OfferAccessService.ensureIsBuyer`, `MandateService.findById(id, forUpdate)`, `MandateAccessService`.
- Produces:
  - `V35_0`: `T_OFFER` adds `forwarded_at DATETIME NULL`, `transmitted_at DATETIME NULL`, `closed_at DATETIME NULL`, `close_reason VARCHAR(50) NULL`; indexes `(tenant_id, listing_id, status)` and `(tenant_id, mandate_id, status)`. `T_OFFER_SIGNATURE` adds `reason VARCHAR(50) NULL`, `relayed BOOLEAN NOT NULL DEFAULT FALSE`, `relayed_by_agent_id BIGINT NULL`, `relayed_by_name VARCHAR(255) NULL`.
  - `OfferEntity` gains `forwardedAt: Date? = null`, `transmittedAt: Date? = null`, `closedAt: Date? = null`, `closeReason: OfferCloseReason? = null`.
  - `OfferSignatureEntity` gains `reason: OfferRefusalReason? = null`, `relayed: Boolean = false`, `relayedByAgentId: Long? = null`, `relayedByName: String? = null`.
  - `OfferStatuses.OPEN = setOf(DRAFT, AWAITING_BUYER, BUYER_SIGNED, WITH_AGENT, WITH_OWNER)`; `RECEIVED = setOf(BUYER_SIGNED, WITH_AGENT, WITH_OWNER, OWNER_APPROVED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE)` (B's thread and page).
  - `OfferRepository`: `findByListingIdAndStatusInOrderByIdDesc(listingId, statuses, page)`, `countByListingIdAndStatusIn(listingId, statuses)`, `findByListingIdAndStatusIn(listingId, statuses)`, `findByMandateIdAndStatusIn(mandateId, statuses)` (the acceptance closures), `findByListingIdAndStatusIn` (no page) as needed; `OfferSignatureRepository.findByOfferIdInOrderByDecidedAtAsc(offerIds)`.
  - `OfferAccessService`:
    - `data class OfferParty(val role: OfferSignatureRole, val customer: CustomerEntity)`.
    - `ensureIsBuyer(offer): CustomerEntity` unchanged.
    - `ensureIsOwner(offer): CustomerEntity` — the listing mandate's customer's party from an `e-signature` JWT; 403 `OFFER_ACCESS_DENIED` otherwise.
    - `ensureIsParty(offer): OfferParty` — the buyer or the owner; 403 for anyone else (an agent, an admin).
    - `ensureIsSearchAgent(offer)` / `ensureIsListingAgent(offer)` — 403 `MANDATE_ACCESS_DENIED` for the other agent; an admin is refused for writes.
    - `ensureCanRead(offer)` — the search agent, the listing agent or an admin; 403 otherwise; returns whether the caller may edit (`isSearchAgent`).
  - `MandateService.markUnderOffer(id: Long): MandateEntity` — locks the mandate, 409 `MANDATE_NOT_APPROVED` unless `APPROVED`, saves `UNDER_OFFER`, `modifiedAt`; KDoc. `MandateStatus.UNDER_OFFER` in any exhaustive `when`.
- [ ] **Step 1: Write the failing tests.** `OfferAccessServiceTest`: `the search agent reads and writes`, `the listing agent reads but not writes`, `the owner signs from e-signature`, `the buyer signs from e-signature`, `an admin reads but never acts`, `another agent is refused`, `another tenant is not found`; `MandateServiceTest` (`markUnderOffer moves an approved mandate`, `refuses another status`, `another tenant`); the repository tests for the two indexes/`RECEIVED` query.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='OfferAccessServiceTest,MandateServiceTest'` → FAIL.
- [ ] **Step 3:** Implement the migration, the entity fields, the status groups, the repositories and the access helpers; KDoc each access method's error.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): add the offer handoff schema and access` (`Refs #516`).

### Task 4: Server — A hands off, B transmits and relays

**Files:**
- Create: `offer/server/service/OfferHandoffService.kt`, `OfferHandoffNotifier.kt`; `offer/server/event/OfferForwardedEvent.kt`, `OfferTransmittedEvent.kt`; `offer/server/mail/OfferTransmittedMailet.kt`, `OfferForwardedMailet.kt`; `offer/server/bot/OfferForwardedBotlet.kt`; `resources/mail/offer/transmitted.mjml`, `forwarded.mjml`
- Modify: `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/forward`, `/transmit`, `/relay-refusal`); `offer/server/event/OfferEventListener.kt`; `offer/server/dao/OfferRepository.kt` (the locks it uses); `OfferAnsweredNotifier.kt`/`OfferAnsweredEvent.kt` (the owner outcomes, Task 5 uses them)
- Test: `offer/server/endpoint/ForwardOfferEndpointTest.kt`, `TransmitOfferEndpointTest.kt`, `RelayOfferRefusalEndpointTest.kt`; `OfferHandoffNotifierTest.kt`, `OfferTransmittedMailetTest.kt`, `OfferForwardedMailetTest.kt`

**Interfaces:**
- Consumes: Task 3's access/entities; #515's `OfferRepository.findByIdForUpdate`, `MandateService.findById`, `MandateAccessService`, `AgentService`, `CustomerService`, `ContractSignerService.grantAccess`, `AgentMailContext`, `MailService`, `AgentTelegramService.chatId`, `OfferAnsweredNotifier` shape.
- Produces:
  - `OfferHandoffService.forward(id, request: ForwardOfferRequest)` — errors in order: 404 `OFFER_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED` (search agent only), 409 `OFFER_NOT_BUYER_SIGNED`, 409 `OFFER_VERSION_CONFLICT`, 409 `MANDATE_NOT_APPROVED` (search or listing mandate), 409 `LISTING_NOT_PUBLISHED`. Under `findByIdForUpdate`: if the caller is also the listing's agent, save `WITH_OWNER`, `transmittedAt`, grant the owner, publish `OfferTransmittedEvent`; else save `WITH_AGENT`, `forwardedAt`, publish `OfferForwardedEvent`. Nothing is written on a refusal.
  - `OfferHandoffService.transmit(id, request: TransmitOfferRequest)` — 404, 403 (listing agent only), 409 `OFFER_NOT_WITH_AGENT`, 409 `OFFER_VERSION_CONFLICT`, 409 `MANDATE_NOT_APPROVED`, 409 `LISTING_NOT_PUBLISHED`; under the lock saves `WITH_OWNER`, `transmittedAt`, grants the owner, publishes `OfferTransmittedEvent`.
  - `OfferHandoffService.relayRefusal(id, request: RelayOfferRefusalRequest)` — 404, 403 (listing agent only), 409 `OFFER_NOT_RELAYABLE` unless `WITH_AGENT`/`WITH_OWNER`, 409 `OFFER_VERSION_CONFLICT`, 400 `HTTP_INVALID_PARAMETER` on `reason` (UNKNOWN) and `comment` (> 1 000); loads the listing mandate's customer, saves an `OfferSignatureEntity(role = OWNER, decision = REFUSED, partyId/legalName/legalEmail = the owner's, decidedAt = now, reason, comment, relayed = true, relayedByAgentId/relayedByName = the caller)`, saves the offer `OWNER_REFUSED`, `closedAt`, publishes `OfferAnsweredEvent(OWNER_REFUSED)`.
  - `OfferHandoffNotifier.forwarded(offer)` — one Telegram message when B's chat is linked, else one e-mail (and e-mail on a Telegram failure), in the platform's voice: the offer number, the property, the buyer's name, a button to `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{offerId}`; never a figure or a document.
  - `OfferTransmittedMailet.send(offer, listingMandate, owner, agent)` — the owner's e-mail in B's voice (`AgentMailContext.from(listing agent)`), to the owner's party e-mail, through the listing mandate's conversation: the property and the offer number, one button to `{eSignaturePortalUrl}/offers/{linkId}`; no term, figure, document, buyer contact or deadline. None without a portal URL or an e-mail.
  - `POST /v1/offers/{id}/forward`, `/transmit`, `/relay-refusal` → 200, no body.
- [ ] **Step 1: Write the failing tests.**
  - `ForwardOfferEndpointTest`: `forwards to the listing agent` (WITH_AGENT, forwardedAt, one notification), `own inventory goes straight to the owner` (WITH_OWNER, one owner e-mail, no B notification), `a second forward is refused` (409 `OFFER_NOT_BUYER_SIGNED`), `a stale version`, `an unapproved search or listing mandate`, `an unpublished listing`, `refuses the listing agent and an admin`, `another tenant`, `no token`.
  - `TransmitOfferEndpointTest`: `transmits to the owner` (WITH_OWNER, one owner e-mail), `a second transmit is refused`, `a forward not received` (409 `OFFER_NOT_WITH_AGENT`), `a stale version`, `refuses the search agent and an admin`, `another tenant`.
  - `RelayOfferRefusalEndpointTest`: `relays with the reason and the comment` (OWNER_REFUSED, the row `relayed`, B's id/name, one answered event), `relays from with-agent`, `a missing reason` (400), `a 1001-char comment` (400), `an answered offer` (409), `refuses the search agent and an admin`, `another tenant`.
  - `OfferHandoffNotifierTest`: Telegram when linked; e-mail when not; e-mail when Telegram throws; no figure. `OfferTransmittedMailetTest`: B's voice, the property/number/button, no term/figure/document/buyer contact, the tenant's format; none without a portal URL. `OfferForwardedMailetTest`: the number/property/buyer, no figure.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='ForwardOfferEndpointTest,TransmitOfferEndpointTest,RelayOfferRefusalEndpointTest,OfferHandoffNotifierTest,OfferTransmittedMailetTest,OfferForwardedMailetTest'` → FAIL.
- [ ] **Step 3:** Implement; KDoc each transition's error order and the collapse.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): hand the offer to the listing agent and the owner` (`Refs #516`).

### Task 5: Server — the owner's link and answer, the acceptance

**Files:**
- Create: `offer/server/service/OfferAcceptanceService.kt`
- Modify: `offer/server/service/OfferAnswerService.kt` (the link read role, owner approve/refuse), `OfferAccessService.kt`, `OfferService.kt` (the frozen read, the summaries), `OfferMapper.kt` (the new fields/role), `OfferEndpoints.kt` (`GET /links/{linkId}`, `POST /links/{linkId}/approve`, `/refuse` for the owner); `OfferAnsweredNotifier.kt`, `OfferAnsweredBotlet.kt`, `OfferAnsweredMailet.kt`, `OfferAnsweredEvent.kt` (the owner outcomes, A and B)
- Test: `offer/server/endpoint/ApproveOfferEndpointTest.kt`, `RefuseOfferByOwnerEndpointTest.kt`, `GetOfferLinkEndpointTest.kt` (extend), `offer/server/service/OfferAcceptanceTest.kt`, `OfferAnsweredNotifierTest.kt` (extend), `OfferAnsweredMailetTest.kt` (extend)

**Interfaces:**
- Consumes: Task 3/4; `OfferAccessService.ensureIsParty`, `ensureIsOwner`; `MandateService.findById(id, forUpdate)`, `markUnderOffer`; `OfferRepository` (`findByListingIdAndStatusIn`, `findByMandateIdAndStatusIn`); `QrCodes.png`, `ContractHasher.newSalt`, `OfferHasher.signatureHash`; the #515 e-signature link endpoint.
- Produces:
  - `OfferAnswerService.findByLink(linkId): Offer` — the offer behind the link, for the buyer from `AWAITING_BUYER` on and for the owner from `WITH_OWNER` on; 404 `OFFER_NOT_FOUND` (unknown/draft/another tenant), 403 `OFFER_ACCESS_DENIED` (another party, an agent, an admin), 401 without a token. The `Offer` carries `callerRole` (`BUYER`/`OWNER`), the frozen documents, `customerName`, `contentHash`, `signatures`, `forwardedAt`/`transmittedAt`, `closedAt`/`closeReason`; the buyer's status reads `EXPIRED` past the deadline as #515 does.
  - `OfferAnswerService.approve(linkId, request: SignOfferRequest)` — 400 on the evidence fields, 404, 403 (owner from e-signature only), under the lock 409 `OFFER_NOT_WITH_OWNER`, 409 `OFFER_CONTENT_MISMATCH`; saves the owner's `SIGNED` row (role/owner, evidence, salt/hash, QR `offer/{number}-{token}-signature-owner.png`), then `OfferAcceptanceService.accept(offer, now)` and publishes `OfferAnsweredEvent(OWNER_APPROVED)`.
  - `OfferAnswerService.refuseByOwner(linkId, request: OwnerRefuseOfferRequest)` — 400 on `reason`/`comment`/evidence, 404, 403, 409 `OFFER_NOT_WITH_OWNER`, 409 `OFFER_CONTENT_MISMATCH`; saves the owner's `REFUSED` row (reason/comment, no hash/QR), sets `OWNER_REFUSED`, `closedAt`, publishes `OfferAnsweredEvent(OWNER_REFUSED)`.
  - `OfferAcceptanceService.accept(offer: OfferEntity, now: Date)` — locks the search mandate and the listing mandate (by id, in a fixed id order), 409 `MANDATE_NOT_APPROVED` if either left `APPROVED`; saves the offer `OWNER_APPROVED` (no `closedAt`), both mandates `UNDER_OFFER`; for each open offer of the listing (excluding the accepted) saves `CLOSED_BY_ACCEPTANCE`, `closedAt`, `closeReason = OTHER_OFFER_ACCEPTED`; for each other open offer of the search mandate saves the same with `BUYER_ACCEPTED_OTHER_OFFER`; no notification.
  - `OfferAnsweredNotifier` — the owner outcomes go to A and B (deduplicated when A is B), the buyer outcomes to A as #515; the copy per outcome; never a figure, document, buyer comment or contact. B's link: `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{offerId}`.
  - `OfferMapper.toOffer` maps `forwardedAt`, `transmittedAt`, `closedAt`, `closeReason`, `callerRole`; `toSignature` maps `reason`, `relayed`, `relayedBy`; `toSummary` maps the new summary fields (Task 6 completes the caller).
- [ ] **Step 1: Write the failing tests.**
  - `GetOfferLinkEndpointTest`: `the buyer reads after the answer` (callerRole BUYER, OWNER_APPROVED/OWNER_REFUSED), `the owner reads from with-owner` (callerRole OWNER), `the owner before transmit is refused`, `not yours` (another customer), `another tenant`, `no token`, `never carries` (no `documentIds`, e-mail, phone, path, URL, IP, UA, salt).
  - `ApproveOfferEndpointTest`: `approves with the evidence` (row OWNER/SIGNED, hash, QR, status, one event), `signs the frozen content`, `rejects a changed hash`, `an invalid IP`, `a second approve`, `refuses the buyer/an agent/an admin`, `another tenant`; `OfferAcceptanceTest` (`parks both mandates`, `closes the listing's competitors`, `closes the buyer's other offers`, `keeps the accepted open`, `rolls back when a mandate is not approved`, `two approvals race`, `an approval racing a relay ends once`).
  - `RefuseOfferByOwnerEndpointTest`: `refuses with the reason and comment` (row OWNER/REFUSED, reason, status, one event), `a missing reason`, `a 1001-char comment`, `a second refusal`, `another party`, `another tenant`.
  - `OfferAnsweredNotifierTest`/`OfferAnsweredMailetTest`: the owner outcomes to A and B, deduplicated; the buyer outcomes to A; no figure; B's link.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='GetOfferLinkEndpointTest,ApproveOfferEndpointTest,RefuseOfferByOwnerEndpointTest,OfferAcceptanceTest,OfferAnsweredNotifierTest,OfferAnsweredMailetTest'` → FAIL.
- [ ] **Step 3:** Implement; KDoc the link's role rule, the acceptance's transaction and the closures.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): the owner approves or refuses, both mandates go under offer` (`Refs #516`).

### Task 6: Server — B's received offers, the summaries and the create rule

**Files:**
- Modify: `offer/server/service/OfferService.kt` (`searchByListingMandate`, `find` for B, the summaries, the `LISTING_UNDER_OFFER` create check), `OfferMapper.kt`, `OfferEndpoints.kt` (`GET /v1/offers?listing-mandate-id=`), `OfferRepository.kt` (the received query), `OfferSummary`/`Offer` mapping
- Test: `offer/server/endpoint/SearchOfferEndpointTest.kt` (extend), `GetOfferEndpointTest.kt` (extend), `CreateOfferEndpointTest.kt` (extend), `offer/server/mapper/OfferMapperTest.kt` (extend)

**Interfaces:**
- Consumes: Task 3/5; #515 `OfferService.find`/`search`; `ListingService.findByMandateId` (or the existing listing lookup by mandate); `CustomerService.findByIdOrNull`; `OfferSignatureRepository.findByOfferIdInOrderByDecidedAtAsc`.
- Produces:
  - `OfferService.searchByListingMandate(mandateId, limit, offset): List<OfferSummary>` — 404 `MANDATE_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED` (the listing mandate's agent or an admin), 400 `MANDATE_NOT_LISTING` on a SEARCH mandate; the offers in `OfferStatuses.RECEIVED` newest first; each summary carries the buyer's name, the buyer's signature date and the owner's decision/date (signatures loaded in one query for the page).
  - `OfferService.find(id)` — `OfferAccessService.ensureCanRead(offer)`; B reads the offer (frozen documents, buyer name, no `documentIds`), A reads with the ids, an admin reads with none; `callerRole` not set for the agent read.
  - `OfferService.search(mandateId, ...)` (A's thread) also maps the new summary fields: the mandate's customer name once, and the page's signatures in one `findByOfferIdInOrderByDecidedAtAsc` so the row carries the buyer's signature date and the owner's decision/date.
  - `OfferService.create` — after `LISTING_NOT_PUBLISHED`, 409 `LISTING_UNDER_OFFER` when the listing's mandate is `UNDER_OFFER`; nothing written. The match card's *Faire une offre* is Task 7's.
  - `GET /v1/offers` with `listing-mandate-id` (exactly one of `mandate-id`/`listing-mandate-id`, else 400 `HTTP_MISSING_PARAMETER` on `listing-mandate-id`); `SearchOfferResponse` total.
- [ ] **Step 1: Write the failing tests.** `SearchOfferEndpointTest`: `lists the offers received on a listing mandate` (only received statuses, newest first, buyer name, dates), `an empty thread`, `another agent`, `an admin reads`, `a search mandate is 400`, `another tenant`; `GetOfferEndpointTest`: `B reads the offer without document ids`, `B reads no buyer contact`, `another listing agent is refused`, `an admin reads`; `CreateOfferEndpointTest`: `a listing under offer refuses a new offer` (409 `LISTING_UNDER_OFFER`); `OfferMapperTest`: the summary fields.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='SearchOfferEndpointTest,GetOfferEndpointTest,CreateOfferEndpointTest,OfferMapperTest'` → FAIL.
- [ ] **Step 3:** Implement; KDoc the search's access and the create's new 409 order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): list the offers a listing received` (`Refs #516`).

### Task 7: Partner Central — A hands off, B relays, both mandates under offer

**Files:**
- Modify: `client/ndopify/NdOfferClient.kt` (`forward`, `transmit`, `relayRefusal`, `searchByListingMandate`), `ui/offer/OfferController.kt`, `OfferView.kt`, `OfferViews.kt`, `OfferRules.kt`, `OfferOutcomes.kt`; `ui/mandate/MandateController.kt`, `MandateView.kt`, `MandateViews.kt`, `MandateRules.kt`
- Create: `ui/offer/ReceivedOfferController.kt`, `ReceivedOfferView.kt`, `ReceivedOfferViews.kt`
- Modify: `templates/offer/show.html`, `templates/mandate.html`, `templates/fragments/mandate-offers-received.html` (new), `src/main/assets/css/offers.css`, `build-assets.mjs` only if a new CSS file (none expected), `CLAUDE.md`
- Test: `OfferControllerTest`, `OfferViewsTest`, `OfferRulesTest`, `OfferOutcomesTest`, `OfferTemplateTest`, `ReceivedOfferControllerTest`, `ReceivedOfferViewsTest`, `ReceivedOfferTemplateTest`, `MandateControllerTest`, `MandateTemplateTest`, `MandateRulesTest`, `NdOfferClientTest`

**Interfaces:**
- Consumes: Task 2's DTOs; Tasks 4–6's endpoints; Task 1's standing markup.
- Produces:
  - `NdOfferClient.forward(id, version)`, `transmit(id, version)`, `relayRefusal(id, version, reason, comment)`, `searchByListingMandate(mandateId): List<OfferSummary>` (GET `/v1/offers?listing-mandate-id=`).
  - `OfferRules.tag(status, forListing: Boolean)` — *Chez l'agent du bien* / *Chez le propriétaire* `info`; *Acceptée* `success`; *Refusée* `warning` on A and `neutral` on B; *Clos*? `CLOSED_BY_ACCEPTANCE` *Refusée* `neutral` on both; `open(status)` includes the new open statuses. `OfferRules.reasonLabel(OfferRefusalReason)`.
  - `OfferView` gains `state` values `with-agent`, `with-owner`, `owner-approved`, `owner-refused`, `closed-by-acceptance`; `forwardable` (BUYER_SIGNED, search agent, not the listing agent), `transmittable` (BUYER_SIGNED, the caller is also the listing agent), `relayable` (the caller is the listing agent and the status is WITH_AGENT/WITH_OWNER), `forwardedAt`, `transmittedAt`, `ownerSignature`/`ownerRefusal` (with `relayed`/`reason`/`Précisions`), `reofferUrl` (only `OWNER_REFUSED`), `selfListing`.
  - `OfferController`: `GET /offers/{id}?forward=1` (the in-panel forward confirmation for A, with the version), `POST /offers/{id}/forward` → `?outcome=forwarded`; for the own-inventory page `GET /offers/{id}?transmit=1` and `POST /offers/{id}/transmit` → `?outcome=transmitted`; `GET /offers/{id}?relay=1` and `POST /offers/{id}/relay-refusal` (the own-inventory page) → `?outcome=relayed`. The 409s map to `send-changed`/`already-sent`-style outcomes: `OFFER_NOT_BUYER_SIGNED` → `already-sent`, `OFFER_NOT_WITH_AGENT`/`OFFER_NOT_WITH_OWNER`/`OFFER_NOT_RELAYABLE` → `changed`; 403/404 → the page/denied.
  - `ReceivedOfferViews.section(offers, listingMandate, listing, formatter)` — the *Offres reçues* thread rows (number linked to B's page, short price, buyer's name, B-tone tag, received date, the accepted/closed reasons), the next-action panel when a BUYER_SIGNED offer waits (*Ouvrir et transmettre*), the empty/unavailable states. `ReceivedOfferController` serves `GET /mandates/{id}/offers-received/{offerId}` (the listing mandate, the offer's listing, the caller's agent), `POST /mandates/{id}/offers-received/{offerId}/transmit` and `/relay-refusal`; the template `offer/received.html`.
  - `MandateRules.ACTIVE`/`SHOWN`/`listed` include `UNDER_OFFER`; `tag` adds *Sous offre* `success`; `MandateView` gains the under-offer line (the accepted offer's number and both answer dates, the listing still published and visitable) rendered by `MandateViews`; the mandate page shows the accepted offer's number in the *Offres reçues* / *Offres* thread.
  - `MatchOfferViews`/`MatchOfferCardView`: an open offer keeps no *Faire une offre*; an `OWNER_REFUSED` offer shows its number/state and *Faire une offre* again (the listing is published); an `OWNER_APPROVED` offer shows *Acceptée* with no action; a `CLOSED_BY_ACCEPTANCE` offer (the buyer's other offer) shows the closed state and no *Faire une offre*; a search mandate `UNDER_OFFER` renders no *Faire une offre* anywhere (the server also refuses `LISTING_UNDER_OFFER`).
  - The templates port the approved markup; `offers.css` reuses the shipped classes, no new token.
- [ ] **Step 1: Write the failing tests.** `OfferRulesTest` (the tags/tones/open/reason labels); `OfferViewsTest` (the states/actions for A and own inventory, the owner's signature/refusal/relayed, the reoffer); `OfferControllerTest` (the forward/transmit confirmation and post, the 409 mappings, the relay form, an admin reads without actions); `OfferTemplateTest` (`signed` has *Envoyer à l'agent du bien*, `signed-own` *Transmettre au propriétaire*, no *Accepter*, the owner's reason, full amounts); `ReceivedOfferViewsTest` (the rows, the next action, the empty/unavailable); `ReceivedOfferControllerTest` (the page, transmit, relay, denied, another listing's offer); `ReceivedOfferTemplateTest` (no *Accepter*, no edit, full sheet, buyer name only, the four reasons, 1 000 counter); `MandateControllerTest`/`MandateTemplateTest` (the section on a listing mandate, absent on a search, the *Sous offre* tag, the accepted offer); `MandateRulesTest`; `NdOfferClientTest`.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='OfferRulesTest,OfferViewsTest,OfferControllerTest,OfferTemplateTest,ReceivedOfferViewsTest,ReceivedOfferControllerTest,ReceivedOfferTemplateTest,MandateControllerTest,MandateTemplateTest,MandateRulesTest,NdOfferClientTest'` → FAIL.
- [ ] **Step 3:** Implement and port Task 1's markup; KDoc the new views/outcomes.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(npc): relay the offer to B and the owner` (`Refs #516`).

### Task 8: E-signature — the owner decides, the buyer reads the answer

**Files:**
- Modify: `client/ndopify/NdOfferClient.kt` (`approve`, `refuseByOwner`), `ui/offer/OfferSignController.kt`, `OfferSignForm.kt`, `OfferRefuseForm.kt`, `OfferSignView.kt`, `OfferSignViews.kt`, `OfferLabels.kt`; `templates/offer.html`; `src/main/assets/js/esignature.js` (the consent gate is reused; no owner-only script); `CLAUDE.md`
- Test: `OfferSignControllerTest`, `OfferSignViewsTest`, `OfferSignTemplateTest`, `NdOfferClientTest`

**Interfaces:**
- Consumes: Task 2/5's DTOs/endpoints; #515's `OfferSignController`, `SignInSteps`, `OfferSignViews`, the consent gate, `TenantFormatter`, `OfferLabels`.
- Produces:
  - `NdOfferClient.approve(linkId, request: SignOfferRequest)`, `refuseByOwner(linkId, request: OwnerRefuseOfferRequest)`; `getByLink` carries `callerRole`.
  - `OfferSignController`: the `show` builds the view from `offer.callerRole`; `POST /` with `action=sign` (buyer) / `action=approve` (owner); `POST /refuse` (buyer/owner; the owner sends the reason and comment); the consent gate and the content hash as #515. The owner's steps: `owner-review`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`; the buyer's outcome steps: `buyer-approved`, `buyer-refused-owner`. No owner deadline, no PDF promise.
  - `OfferSignViews`: the owner view shows the buyer's name, the frozen terms in full, the documents' figures, the negotiation-record sentence, the consent « J'ai lu l'offre et je réponds en tant que propriétaire du bien. », *Approuver l'offre* / *Refuser l'offre*, the reason list and *Précisions*; the buyer's outcome view is read-only (`buyer-approved`, `buyer-refused-owner`, and `buyer-closed` for `CLOSED_BY_ACCEPTANCE`, the `buyer-withdrawn` info-alert pattern with the copy « Une autre de vos offres a été acceptée : cette offre est fermée. » — a terminal state the approved prototype did not enumerate, named in the PR as the one DS-5 extension). The tenant's formatter for all amounts/dates; the buyer/owner never sees the other's contact/identity.
  - `templates/offer.html` ports the approved owner/buyer-outcome blocks and the `buyer-closed` alert; the same CSS classes (`.sign-block`, `.signature-qr`, `.choices`, `.field`).
- [ ] **Step 1: Write the failing tests.** `OfferSignControllerTest`: `the owner reads from the owner link` (callerRole OWNER), `the owner approves` (captor: IP/UA/hash), `the owner refuses with the reason/comment` (captor), `no consent shows the error and sends nothing` for approve/refuse, `the buyer reads the outcome` (buyer-approved/buyer-refused-owner), `the owner before transmit is refused`, `another party sees not-yours`, `a 409 shows the outcome`; `OfferSignViewsTest` (the steps per role/status, full amounts, no deadline); `OfferSignTemplateTest` (the owner's copy, the reason list, the consent, no contact/no identity, no deadline/no PDF, the buyer outcomes including `buyer-closed`, the QR on the owner's approval); `NdOfferClientTest`.
- [ ] **Step 2:** `cd modules/ndopify-esignature && mvn test` → FAIL on the new tests.
- [ ] **Step 3:** Implement and port Task 1's `offer.html` markup.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(esignature): the owner approves or refuses the offer` (`Refs #516`).

### Task 9: Documentation and the whole-change verification

**Files:**
- Modify: `modules/ndopify-dto/CLAUDE.md`, `modules/ndopify-server/CLAUDE.md` (the offer bullet), `modules/ndopify-partner-central/CLAUDE.md`, `modules/ndopify-esignature/CLAUDE.md`

- [ ] **Step 1:** Update the four `CLAUDE.md` files with the rules this story adds: the handoff/owner transitions and their error orders, the acceptance transaction and the *Sous offre* mandates, the B/owner access, the one link/two roles, the notifications, the amount/date formatting. No DESIGN.md change.
- [ ] **Step 2:** From the root, `mvn install -Dheadless=true` → BUILD SUCCESS (local MySQL running).
- [ ] **Step 3: Walk the flows with JavaScript off at 390 px, then on.** As A: a buyer-signed offer → *Envoyer à l'agent du bien* → *Chez l'agent du bien*; as B: *Offres reçues* → *Transmettre au propriétaire* → *Chez le propriétaire*; Mailpit has the owner's e-mail in B's voice. As the owner: the link → e-mail → code → *Approuver l'offre* (consent, QR) and *Refuser l'offre* (reason, *Précisions*); check the public check page, both mandates *Sous offre*, the competing offers *Refusée*, the buyer's link outcome. Repeat the own-inventory flow (`signed-own` → *Transmettre au propriétaire*) and a relayed refusal (*Mon client refuse*). With a second tenant, check isolation; with an admin token, reads only.
- [ ] **Step 4:** The PR description: deploy order (DTO release, server, then Partner Central and the e-signature portal), the migration version, the new error codes/statuses, the approved prototype and any deviation, the BIND-1 note, and the definition-of-done checklists with a `Deviation:` line for any MUST not followed.

---

## Self-review

- **Spec coverage:** AC-1–AC-4 (Tasks 4, 7), AC-5–AC-9 (Tasks 4, 6, 7), AC-10–AC-14 (Tasks 5, 8), AC-15–AC-18 (Tasks 5, 6, 7), AC-19–AC-20 (Tasks 7, 8, 9). The story's decisions/assumptions are in the Global Constraints and the task interfaces.
- **Type consistency:** `OfferParty`/`ensureIsParty`/`ensureIsOwner`/`ensureCanRead` (Task 3) are used by Tasks 4–6; `OfferHandoffService`/`OfferAcceptanceService` signatures are used by Tasks 5–7; `OfferSummary.customerName`/`buyerSignedAt`/`ownerDecision`/`ownerDecidedAt` are set in Task 6 and read in Task 7; `Offer.callerRole` is set in Task 5 and read in Task 8; the DTO names are the ones in Task 2.
- **Review Focus:** each line has its test named in the owning task (the cross-side reads, the owner's link, the acceptance transaction, the relayed refusal, the competing closures, the frozen content, the money formatting).
- **Proportion:** the plan is longer than the story because the story spans four modules and two customers' portals; the steps carry signatures and test names, not function bodies.
