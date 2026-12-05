# The Buyer Signs or Refuses the Offer — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A, the search mandate's agent, sends a DRAFT offer to his customer, freezing its terms and figures with a
7-day deadline; the buyer signs or refuses it on the e-signature portal (link, code, consent), each answer recorded
with its evidence and each signature with a QR code to a public check page; A follows the outcome, can withdraw an
offer that has not left his side, and an unanswered offer expires.

**Architecture:**
- `ndopify-dto` gains the offer's new statuses, its buyer signature, the send/sign/refuse contracts, the public
  signature check and the error codes. It is released first.
- `ndopify-server` grows the `offer` domain: `V34_0` adds the send columns and the frozen snapshot to `T_OFFER` and a
  `T_OFFER_SIGNATURE` table (one row per answer, `role` BUYER now, OWNER in #516). The signature lives inside the
  offer, not a contract (PRD-001 decision 1); it reuses the contracts' evidence pattern (salted SHA-256), the QR
  library, the e-signature membership grant and the agent's Telegram-then-e-mail notification pattern.
- `ndopify-partner-central` adds *Envoyer au client* and *Retirer l'offre* (both server-rendered confirmations) and
  the new states on the offer page, the *Offres* thread and the accepted match card.
- `ndopify-esignature` adds the buyer's offer page under `/offers/{linkId}` (the contract page's e-mail → code steps,
  extracted once and shared) and the public check page `/verify/offers/{offerId}/{hash}`.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, MJML mail templates,
`qrcode-kotlin`, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/515 — the enriched story is the design artifact (AC-1 to
AC-21, *Decisions taken in grooming*, *Assumptions*). Approved prototype (2026-12-05, on the default branch with this
plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/` — `offer-a.html` (#515
states: `draft` with *Envoyer au client*, `send-confirm`, `send-confirm-sale`, `send-unpublished`, `send-match`,
`send-mandate`, `awaiting-buyer`, `signed-515`, `buyer-declined`, `buyer-expired`, `withdraw-form`,
`withdraw-form-signed`, `withdrawn`), `mandate-search.html` (`offers-sent`, `offers-signed`,
`offers-client-refused`, `offers-expired`, `offers-withdrawn`), `offer-customer.html` (the signed-out e-mail and code
steps, `not-yours`, `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-form`, `buyer-refuse-error`,
`buyer-signed`, `buyer-refused`, `buyer-withdrawn`, `buyer-expired`, the `content-changed` flash),
`verify-offer.html`, `assets/js/offer-sign.js`, `README.md` (the #515 record). PRD-001 §5.4/§6 still say a refusal
returns the offer editable: the story's decision 3 supersedes them (a refusal closes the offer).

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/` — `OfferStatus`, `OfferSignature`,
  `OfferSignatureDecision`, `SendOfferRequest`, `SignOfferRequest`, `RefuseOfferRequest`,
  `GetOfferSignatureResponse`, `Offer`/`OfferSummary` fields; `error/dto/ErrorCode.kt`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/` — `domain/OfferSignatureEntity.kt`,
  `dao/OfferSignatureRepository.kt`, `service/OfferSnapshot.kt`, `OfferHasher.kt`, `OfferSendService.kt`,
  `OfferAnswerService.kt`, `OfferAccessService.kt`, `OfferAnsweredNotifier.kt`; `event/`, `mail/`, `bot/`, `job/`;
  `resources/mail/offer/{sent,answered}.mjml`; `db/migration/common/V34_0__offer-signature.sql`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/` — the controller, rules, views
  and outcomes extended; `templates/offer/show.html`, `templates/fragments/mandate-offers.html`,
  `templates/mandate.html`; `src/main/html/v2/` (standing prototype).
- `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/` — `ui/signin/` (the shared e-mail →
  code steps), `ui/offer/` (`OfferSignController`, forms, views), `ui/verify/VerifyOfferController.kt`,
  `client/ndopify/NdOfferClient.kt`; `templates/offer.html`, `templates/verify-offer.html`,
  `public/assets/js/esignature.js`; `src/main/html/` (standing prototype).

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-2, AC-3 | Task 3 `SendOfferEndpointTest`; Task 6 `OfferControllerTest` (send), `OfferTemplateTest` |
| AC-4 | Task 3 `SendOfferEndpointTest` (`freezes the figures`), `GetOfferEndpointTest` (`a sent offer reads the snapshot`) |
| AC-5 | Task 3 `OfferSentMailetTest` |
| AC-6, AC-7, AC-10 | Task 4 `GetOfferLinkEndpointTest`; Task 7 `OfferSignControllerTest`, `OfferSignTemplateTest` |
| AC-8, AC-9, AC-19 | Task 4 `SignOfferEndpointTest`, `RefuseOfferEndpointTest`, `OfferHasherTest`; Task 7 controller tests |
| AC-11 | Task 4 `GetOfferSignatureEndpointTest`; Task 7 `VerifyOfferControllerTest`, `VerifyOfferTemplateTest` |
| AC-12, AC-13, AC-17 | Task 6 `OfferViewsTest`, `MatchOfferViewsTest`, `MandateOfferViewsTest`, `OfferTemplateTest`, `MandateTemplateTest` |
| AC-14 | Task 5 `WithdrawOfferEndpointTest`; Task 6 `OfferControllerTest` (withdraw) |
| AC-15 | Task 5 `OfferJobsTest`, `ExpireOfferTest`; Task 4 `GetOfferLinkEndpointTest` (`past the deadline is expired`) |
| AC-16 | Task 5 `OfferAnsweredNotifierTest`, `OfferAnsweredBotletTest`, `OfferAnsweredMailetTest` |
| AC-18, AC-20 | Tasks 3–5 access tests (no token, another agent, admin, a non-e-signature token, another party, another tenant); `GetOfferLinkEndpointTest` (`never carries`) |
| AC-21 | Tasks 6–7 template tests (no-JS forms, labels, errors, tenant formats, 390 px), Task 8 manual walk |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`,
  `modules/ndopify-esignature`. `ndopify-web` and `ndopify-web-core` are untouched; `DESIGN.md` is untouched (the
  `.signature-qr` block is the prototype's local reuse of the signed contract's QR-and-lines layout, kept in each
  app's own CSS).
- **Copy and tones fixed by the approved prototype:** *Attente client* `neutral`; *À transmettre* `warning`;
  *Refusée par votre client* `warning`; *Expirée* `warning`; *Retirée* `neutral`. The deadline is a **date only**
  (`TenantFormatter.date`); the send, signature, refusal and withdrawal show date and time. The consent label is
  « J'ai lu l'offre et j'accepte d'y répondre électroniquement. », its hint « Cochez la case pour pouvoir signer ou
  refuser. Nous enregistrons la date, l'heure et l'appareil utilisés. ». The buyer's pages never promise the final
  PDF (#521).
- **Decisions (story):** buyer first, then #516; no edit once sent (no back-to-draft); a refusal closes the offer;
  withdrawal from `AWAITING_BUYER` and `BUYER_SIGNED` only; the frozen snapshot at send; the deadline
  `ndopify.offer.buyer.ttl-days: 7` in `application.yml`, not per tenant; one **open** offer per mandate × listing
  (open = `DRAFT`, `AWAITING_BUYER`, `BUYER_SIGNED`); the public check page shows only the number, the signer, the
  date and time and the hash — never the terms.
- **API-1, API-2, API-3, API-4, API-5:** additive DTO change only; new fields have defaults; new statuses appended
  after `DRAFT`; error codes stable and grouped by entity, checked in the order each service KDoc lists. The DTO is
  merged, released and `<ndopify-dto.version>` bumped before the apps build against it (Task 2 is the gate).
- **DATA-1, DATA-2, DATA-3, DATA-4:** one new script `V34_0__offer-signature.sql` (the next free version at
  implementation; renumber if another lands first, never edit `V33_0`). Additive columns, nullable, no backfill:
  the previous release ignores them. `UNIQUE(link_id)`; index `(tenant_id, status, deadline)` for the expiry job.
- **TEN-1, TEN-2, TEN-5, TEN-6:** `OfferSignatureEntity` is `@TenantId`; the buyer's link and the public check
  resolve the offer through tenant-filtered repositories (the portal sends `X-Tenant-ID` / the JWT's tenant); every
  endpoint test runs a second tenant.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7, TRUST-1:** send and withdraw — the search mandate's agent only
  (`MandateAccessService.ensureIsAgent`; an admin is 403). Link read, sign and refuse — a JWT of
  `ApplicationCode.E_SIGNATURE` whose party (`CallerService.findPartyIdOrNull`) is the mandate customer's party,
  else 403 `OFFER_ACCESS_DENIED`; **no admin bypass, nobody signs or refuses on another's behalf** (CLAUDE.md
  *Contract signing* applies to offers too). The public check needs no token. The web apps act on no JWT claim; the
  server decides.
- **SEC-1, SEC-4, SEC-5:** validate at the edge: `ipAddress` IPv4/IPv6 (`InetAddressValidator`, ≤ 45), `userAgent`
  ≤ 1 024, `contentHash` required, `comment` ≤ 500, `version`; the link id is a random UUID, never the numeric id.
  Errors name a code and a parameter, never a value. No IP, user agent, salt, e-mail, link id, figure or comment in
  a log.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the snapshot keeps the projected `OfferDocument`s (type,
  title, fields, dates), never the file, page, path or URL. The signature's IP, user agent and salt are stored only,
  never in a DTO. The buyer's read and the public check carry no contact detail, no other mandate data, no listing
  agent or owner identity; the check page shows no terms. Fixtures synthetic. **BIND-1:** no data-classification or
  provider register exists; say so in the PR.
- **SOC-1, SOC-4; DRY-1, DRY-4:** the send / answer / withdraw / expire transitions live in the `offer` domain; the
  QR rendering moves once from `SignedContractRenderer.qrCode` to `platform/qrcode/QrCodes.png(url)` and both use
  it; the salt is `ContractHasher.newSalt()`; the e-signature membership grant is
  `ContractSignerService.grantAccess(partyId, email)` (made public, the contract path calls it); the portal's e-mail →
  code steps are extracted once into `ui/signin/` and used by the contract and the offer pages; the formats are the
  module's `TenantFormatter`.
- **KISS-1, YAGNI-1, YAGNI-2:** one `T_OFFER_SIGNATURE` row per answer; no buyer reminder, no e-mail to the buyer
  on withdrawal or expiry, no deadline extension, no *Envoyer à l'agent du bien* (#516), no PDF (#521).
- **TDD-1, TDD-2, TDD-3:** failing test first, through the endpoints, controllers (MockMvc), templates (real
  Thymeleaf), mailets/botlets and pure rules, with `kotlin.test` and mockito-kotlin.
- **DOC-2, DOC-3:** KDoc on the DTOs, the services (error order), `OfferHasher`, `OfferSnapshot`; the `dto`,
  `server`, `partner-central` and `esignature` `CLAUDE.md` files change in the same PR.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-5; DS-1..DS-6:** every page works without JavaScript (forms post and
  redirect with a flash); the consent gate on *Signer* / *Refuser* is a script enhancement (`aria-disabled`,
  focusable, a click focuses the box) and the server's missing-consent error is the fallback for both; every
  confirmation is server-rendered; one column at 390 px; port the approved markup, copy and CSS; any deviation is
  named in the PR.
- **OPS-1:** the new clients use the module's `RestClient.Builder` (existing timeouts); the expiry job follows
  `ContractJobs` (per tenant, each offer locked in its own transaction); the cron and TTL are `application.yml` keys.

## Review Focus

1. **The buyer, A and the job race on one offer.** Every transition loads the offer with
   `OfferRepository.findByIdForUpdate` / `findByLinkIdForUpdate` and re-checks status and deadline under the lock;
   the loser gets 409 and nothing is written or sent. Pinned by Task 4's `sign after a withdrawal is refused`,
   `refuse after a signature is refused`, Task 5's `withdraw after a signature by the buyer is still allowed`,
   `withdraw after expiry is refused`, `the job skips an offer signed meanwhile`.
2. **The deadline passed but the job has not run.** A read shows *Expirée*, a sign or refuse is 409
   `OFFER_EXPIRED`, a withdraw is 409 `OFFER_NOT_WITHDRAWABLE` — never a signature after the deadline. Pinned by
   Task 4's `past the deadline is expired` and `sign past the deadline is refused`.
3. **A document changes after the send.** The sent offer, the buyer's page and the hash keep the snapshot. Pinned by
   Task 3's `freezes the figures` and `a sent offer reads the snapshot`.
4. **Someone else holds the link.** Another customer, the agent, an admin, a partner-central token: 403
   `OFFER_ACCESS_DENIED` with no offer data; the portal's `not-yours` view. Pinned by Task 4's access tests and Task
   7's `another party sees not-yours`.
5. **The second tap.** A double submit of send, sign, refuse or withdraw writes once, sends one e-mail and one
   notification, and the page shows the outcome. Pinned by Task 3's `a second send is refused`, Task 4's
   `a second sign is refused`, Task 7's `a 409 shows the outcome`.

---

### Task 1: Port the approved delta into the standing prototypes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/mandate.html`,
  `v2/assets/css/offers.css`, `v2/assets/js/partner-central.js`, `v2/README.md`
- Create: `modules/ndopify-esignature/src/main/html/offer.html`, `src/main/html/verify-offer.html`; modify
  `src/main/html/assets/` (the `.signature-qr` rules and the consent gate in its script)

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/` pages listed in *Spec*; the standing prototypes'
  headers, menus and asset paths.
- Produces: the standing markup Tasks 6–7 port into the templates.

- [ ] **Step 1:** In `v2/offer/show.html`, add the #515 states from `offer-a.html` (send confirmation and its three
  refusals, `awaiting-buyer` with the date-only deadline, `signed-515` with the signature row and QR, `buyer-declined`
  closed with *Précisions*, `buyer-expired`, the two withdrawal confirmations, `withdrawn`). Keep the #514/#527 draft
  layout; the #516 `signed` sample is not ported.
- [ ] **Step 2:** In `v2/mandate.html` and `partner-central.js`, the thread rows and the accepted match card for open
  (*Attente client*, *À transmettre*: number + badge, no action) and closed offers (*Refusée par votre client*,
  *Retirée*, *Expirée*: number + badge and *Faire une offre*), tones as *Global Constraints*.
- [ ] **Step 3:** Create the e-signature `offer.html` (intro, code, `not-yours`, sign, sign error, refuse form,
  refuse error, signed, refused, withdrawn, expired, content changed) from `sign.html`'s shell and
  `offer-customer.html`'s buyer states; `verify-offer.html` from `verify.html` (valid, invalid). Port the consent gate
  of `assets/js/offer-sign.js` into the standing prototype's script.
- [ ] **Step 4:** Record the #515 port in `v2/README.md` and the e-signature prototype's notes; walk every state at
  390 px with JavaScript off.
- [ ] **Step 5:** Commit `docs(npc, esignature): port the buyer-signature prototype` (`Refs #515`).

### Task 2: DTO — statuses, signature, requests, error codes (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`, `Offer.kt`,
  `OfferSummary.kt`; `error/dto/ErrorCode.kt`
- Create: `offer/dto/OfferSignature.kt`, `OfferSignatureDecision.kt`, `OfferSignatureRole.kt`,
  `SendOfferRequest.kt`, `SignOfferRequest.kt`, `RefuseOfferRequest.kt`, `GetOfferSignatureResponse.kt`,
  `OfferSignatureCheck.kt`

**Interfaces:**
- Produces:
  - `enum class OfferStatus { UNKNOWN, DRAFT, AWAITING_BUYER, BUYER_SIGNED, BUYER_REFUSED, WITHDRAWN, EXPIRED }`.
  - `enum class OfferSignatureRole { UNKNOWN, BUYER }`; `enum class OfferSignatureDecision { UNKNOWN, SIGNED, REFUSED }`.
  - `data class OfferSignature(role: OfferSignatureRole = UNKNOWN, decision: OfferSignatureDecision = UNKNOWN,
    legalName: String = "", decidedAt: Date = Date(), signatureHash: String? = null, qrCodeUrl: String? = null,
    verifyUrl: String? = null, comment: String? = null)` — hash, QR and verify URL for a `SIGNED` one only; never the
    IP address, the user agent nor the salt.
  - `Offer` gains `sentAt: Date? = null`, `deadline: Date? = null`, `withdrawnAt: Date? = null`,
    `expiredAt: Date? = null`, `customerName: String = ""`, `contentHash: String? = null` (the buyer's read only),
    `signatures: List<OfferSignature> = emptyList()`. `OfferSummary` gains `deadline: Date? = null`.
  - `SendOfferRequest(version: Long = 0)`; `SignOfferRequest(contentHash: String = "", @Size(max = 45)
    ipAddress: String = "", @Size(max = 1024) userAgent: String? = null)`; `RefuseOfferRequest(contentHash: String =
    "", ipAddress: String = "", userAgent: String? = null, @Size(max = 500) comment: String? = null)`.
  - `OfferSignatureCheck(offerNumber: String = "", legalName: String = "", signedAt: Date = Date())`,
    `GetOfferSignatureResponse(signature: OfferSignatureCheck = OfferSignatureCheck())`.
  - Error codes: `OFFER_NOT_DRAFT` (`$PREFIX:offer:not-draft`), `OFFER_NOT_AWAITING_BUYER`, `OFFER_NOT_WITHDRAWABLE`,
    `OFFER_EXPIRED`, `OFFER_CONTENT_MISMATCH`, `OFFER_ACCESS_DENIED`, `OFFER_SIGNATURE_NOT_FOUND`.
- [ ] **Step 1:** Add the types with KDoc (on `Offer.contentHash`: « The hash of the frozen terms the buyer is shown;
  only the buyer's read carries it, and his sign or refuse sends it back. » On `OfferSignature`: « One customer's
  answer and its public proof; the evidence behind it never leaves the server. »).
- [ ] **Step 2:** `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS.
- [ ] **Step 3:** Commit `feat(dto): add the offer's buyer signature` (`Refs #515`); merge, let `ndopify-dto-main.yml`
  release it, bump `<ndopify-dto.version>` in the root `pom.xml`. Tasks 3–7 build against it.

### Task 3: Server — schema, the snapshot and the send

**Files:**
- Create: `db/migration/common/V34_0__offer-signature.sql`; `offer/server/domain/OfferSignatureEntity.kt`;
  `offer/server/dao/OfferSignatureRepository.kt`; `offer/server/service/OfferSnapshot.kt`, `OfferHasher.kt`,
  `OfferSendService.kt`; `offer/server/event/OfferSentEvent.kt`, `OfferEventListener.kt`;
  `offer/server/mail/OfferSentMailet.kt`; `resources/mail/offer/sent.mjml`
- Modify: `OfferEntity.kt`, `OfferRepository.kt`, `OfferService.kt` (open-offer rule, snapshot read), `OfferMapper.kt`,
  `OfferEndpoints.kt` (`POST /{id}/send`), `contract/server/service/ContractSignerService.kt`
  (`grantAccess(partyId, email)` public), `resources/application.yml`
- Test: `offer/server/endpoint/SendOfferEndpointTest.kt`, `GetOfferEndpointTest.kt`, `CreateOfferEndpointTest.kt`,
  `offer/server/service/OfferSnapshotTest.kt`, `OfferHasherTest.kt`, `offer/server/mail/OfferSentMailetTest.kt`

**Interfaces:**
- Consumes: Task 2's DTOs; #514's `OfferService` validations, `MandateService.findById(id, forUpdate = true)`,
  `MandateAccessService.ensureIsAgent`, `AgentMailContext`, `MandateConversationService`, `MailBodyResolver`,
  `ContractHasher`.
- Produces:
  - `V34_0`: `T_OFFER` + `link_id CHAR(36) UNIQUE NULL`, `sent_at`, `deadline`, `withdrawn_at`, `expired_at`
    (`DATETIME NULL`), `content_hash CHAR(64) NULL`, `snapshot TEXT NULL`; index `(tenant_id, status, deadline)`.
    `T_OFFER_SIGNATURE(id, tenant_id, offer_id FK, role, decision, party_id, legal_name, legal_email, decided_at,
    ip_address, user_agent, signature_salt, signature_hash, qr_code_url, comment, UNIQUE(offer_id, role))`.
  - `OfferRepository.findByIdForUpdate(id)`, `findByLinkId(linkId)`, `findByLinkIdForUpdate(linkId)` (pessimistic
    write), `existsByMandateIdAndListingIdAndStatusIn(mandateId, listingId, statuses)`;
    `OfferStatuses.OPEN = setOf(DRAFT, AWAITING_BUYER, BUYER_SIGNED)` (server-side, beside the entity).
  - `OfferSnapshot(documents: List<OfferDocument>)` serialised as JSON in `snapshot`; `OfferHasher.contentHash(offer:
    OfferEntity, documents: List<OfferDocument>): String` — SHA-256 of the newline-joined number, listing id, listing
    type, price, currency, periodicity, advance, deposit, lease term, earnest money, comment and each document's
    type, title, fields (`name=value`) and dates, in order; `OfferHasher.signatureHash(signature, offer): String` —
    the `ContractHasher.signatureHash` input order (salt, offer id, content hash, role, decision, party id, legal name,
    legal e-mail, `decidedAt` millis, IP, user agent).
  - `OfferSendService.send(id: Long, request: SendOfferRequest)`: order 404 `OFFER_NOT_FOUND`, 403
    `MANDATE_ACCESS_DENIED`, 409 `OFFER_NOT_DRAFT`, 409 `OFFER_VERSION_CONFLICT`, 409 `MANDATE_NOT_APPROVED`, 409
    `MATCH_NOT_ACCEPTED`, 409 `LISTING_NOT_PUBLISHED`, then #514's terms and document 400s. Under
    `findByIdForUpdate`: snapshot the live documents, set `AWAITING_BUYER`, `linkId = UUID`, `sentAt = now`,
    `deadline = now + ndopify.offer.buyer.ttl-days`, `contentHash`; `ContractSignerService.grantAccess(customer
    party id, customer e-mail)`; publish `OfferSentEvent(offerId)`.
  - `OfferEventListener.onSent` (after commit, async) → `OfferSentMailet.send(offer)`: the agent's voice
    (`AgentMailContext.from(agent)`, the mandate's conversation, no Reply-To, the WhatsApp reply URL), the property
    title, the number, the deadline (date), one button to `{eSignaturePortalUrl}/offers/{linkId}` (no button
    without a portal URL, as the contracts); no term, document, file or other side's identity.
  - `OfferService`: the create conflict uses `OPEN`; `find` maps the snapshot for any status other than `DRAFT`, the
    live documents for a `DRAFT`; `update`/`delete` of a non-DRAFT are 409 `OFFER_NOT_DRAFT` (delete stays DRAFT-only).
  - `POST /v1/offers/{id}/send` → 200, no body. `application.yml`: `ndopify.offer.buyer.ttl-days: 7`.
- [ ] **Step 1: Write the failing tests.**
  - `SendOfferEndpointTest`: `sends a draft` (status `AWAITING_BUYER`, `sentAt`, `deadline` = +7 days, a UUID
    `linkId`, the content hash, the snapshot, one e-mail captured); `freezes the figures` (re-read a document after
    the send; `GET` shows the old figure); `a second send is refused` (409 `OFFER_NOT_DRAFT`, one e-mail);
    `rejects a stale version`, `an unapproved mandate`, `a match no longer accepted`, `an unpublished listing` (each
    409 with its code, nothing changed, no e-mail); `refuses another agent and an admin` (403); `another tenant`
    (404); `no token` (401).
  - `GetOfferEndpointTest`: `a sent offer reads the snapshot`; `a sent offer can no longer be updated or deleted`
    (409 `OFFER_NOT_DRAFT`).
  - `CreateOfferEndpointTest`: `a withdrawn, refused or expired offer frees the listing` (200).
  - `OfferHasherTest`: same input → same hash; a changed figure, comment or price → another; the signature hash
    changes with the salt.
  - `OfferSnapshotTest`: round-trips the documents; never serialises an id, page, path or URL.
  - `OfferSentMailetTest`: sender is the agent, the conversation's subject and threading, the button URL with the link
    id, the date-only deadline through `TenantFormatter`, no term or figure in the body, no Reply-To.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='SendOfferEndpointTest,GetOfferEndpointTest,CreateOfferEndpointTest,OfferHasherTest,OfferSnapshotTest,OfferSentMailetTest'` → FAIL.
- [ ] **Step 3:** Implement the interfaces above; KDoc the send's error order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify` in `modules/ndopify-server`.
- [ ] **Step 5:** Commit `feat(server): send an offer to the buyer` (`Refs #515`).

### Task 4: Server — the buyer's link, sign, refuse and the public check

**Files:**
- Create: `offer/server/service/OfferAccessService.kt`, `OfferAnswerService.kt`; `platform/qrcode/QrCodes.kt`;
  `offer/server/event/OfferAnsweredEvent.kt`
- Modify: `OfferEndpoints.kt`, `OfferMapper.kt`, `contract/server/service/SignedContractRenderer.kt` (uses
  `QrCodes.png`), `security/server/servlet/PublicEndpoints.kt` (`GET /v1/offers/*/signatures/*`)
- Test: `offer/server/endpoint/GetOfferLinkEndpointTest.kt`, `SignOfferEndpointTest.kt`, `RefuseOfferEndpointTest.kt`,
  `GetOfferSignatureEndpointTest.kt`, `platform/qrcode/QrCodesTest.kt`

**Interfaces:**
- Consumes: Task 3's entity, repositories, hasher; `CallerService.getPrincipal` / `findPartyIdOrNull`,
  `StorageService.store`/`publicUrl`, `TenantService`, `Clock`.
- Produces:
  - `OfferAccessService.ensureIsBuyer(offer: OfferEntity)` — 403 `OFFER_ACCESS_DENIED` unless the JWT's application
    is `E_SIGNATURE` and its party is the mandate customer's party (no admin bypass).
  - `QrCodes.png(url: String): ByteArray` (the former `SignedContractRenderer.qrCode` settings).
  - `GET /v1/offers/links/{linkId}` → `GetOfferResponse`: 404 `OFFER_NOT_FOUND` (unknown link, a DRAFT, another
    tenant), 403; the offer with the snapshot, `customerName`, `contentHash`, `signatures`, and status `EXPIRED` when
    `AWAITING_BUYER` past `deadline`; no `documentIds`, no mandate data, no contact.
  - `POST /v1/offers/links/{linkId}/sign` (`SignOfferRequest`): 400 on `ipAddress`/`userAgent`/empty
    `contentHash`, 404, 403, then under `findByLinkIdForUpdate`: 409 `OFFER_NOT_AWAITING_BUYER`, 409 `OFFER_EXPIRED`
    (past the deadline), 409 `OFFER_CONTENT_MISMATCH` (case-insensitive). Saves a `BUYER`/`SIGNED`
    `OfferSignatureEntity` (party id, legal name and e-mail from the customer's party, `decidedAt`, IP, UA,
    `ContractHasher.newSalt()`, `OfferHasher.signatureHash`), stores the QR PNG of
    `{eSignaturePortalUrl}/verify/offers/{offerId}/{hash}` as `offer/{number}-{random token}-signature-buyer.png` and
    saves its URL, sets `BUYER_SIGNED`, publishes `OfferAnsweredEvent(offerId, SIGNED)`.
  - `POST /v1/offers/links/{linkId}/refuse` (`RefuseOfferRequest`): same order plus 400 on `comment` > 500; saves a
    `BUYER`/`REFUSED` row (no hash, no QR), sets `BUYER_REFUSED`, publishes `OfferAnsweredEvent(offerId, REFUSED)`.
  - `GET /v1/offers/{id}/signatures/{hash}` (public) → `GetOfferSignatureResponse` (number, legal name, `decidedAt`)
    for a `SIGNED` row with that hash, else 404 `OFFER_SIGNATURE_NOT_FOUND`.
  - `OfferMapper`: `OfferSignature` with `signatureHash`/`qrCodeUrl`/`verifyUrl` for `SIGNED` only and `comment` for
    `REFUSED`; for the agent's read too.
- [ ] **Step 1: Write the failing tests.**
  - `GetOfferLinkEndpointTest`: `returns the frozen offer to its buyer`; `past the deadline is expired`;
    `never carries` (no `documentIds`, `email`, `phone`, `path`, `url` of a document, `ipAddress`, `userAgent`,
    `salt`); `refuses another party`, `the agent`, `an admin`, `a partner-central token` (403); `a draft link is not
    found`; `another tenant` (404).
  - `SignOfferEndpointTest`: `signs with the evidence` (row fields, hash = recomputed, QR URL stored, status, one
    event); `requires the content hash`, `rejects a mismatched hash`, `an invalid IP`, `a 1025-char user agent`;
    `sign past the deadline is refused` (409 `OFFER_EXPIRED`); `a second sign is refused`; `sign after a withdrawal
    is refused`; `nobody else signs` (the agent, an admin, another customer: 403, nothing written).
  - `RefuseOfferEndpointTest`: `refuses with the comment` (row, `BUYER_REFUSED`, event); `a 501-char comment`
    (400); `refuse after a signature is refused` (409); the same access tests.
  - `GetOfferSignatureEndpointTest`: `returns the check without a token`; `a refusal has no check`; `an unknown
    hash` (404 `OFFER_SIGNATURE_NOT_FOUND`); `another tenant` (404).
  - `QrCodesTest`: a PNG that decodes to the URL's size; `SignedContractRendererTest` stays green.
- [ ] **Step 2:** `mvn test -Dtest='GetOfferLinkEndpointTest,SignOfferEndpointTest,RefuseOfferEndpointTest,GetOfferSignatureEndpointTest,QrCodesTest,SignedContractRendererTest'` → FAIL.
- [ ] **Step 3:** Implement; KDoc each endpoint's error order.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): the buyer signs or refuses an offer` (`Refs #515`).

### Task 5: Server — withdraw, expire and tell the agent

**Files:**
- Create: `offer/server/job/OfferJobs.kt`; `offer/server/service/OfferAnsweredNotifier.kt`;
  `offer/server/bot/OfferAnsweredBotlet.kt`; `offer/server/mail/OfferAnsweredMailet.kt`;
  `resources/mail/offer/answered.mjml`
- Modify: `OfferSendService.kt` (or `OfferAnswerService.kt`: `withdraw`, `expire`), `OfferEndpoints.kt`
  (`POST /{id}/withdraw`), `OfferEventListener.kt` (`onAnswered`), `resources/application.yml`
  (`ndopify.offer.expire.cron: "0 0 * * * ?"`)
- Test: `offer/server/endpoint/WithdrawOfferEndpointTest.kt`, `offer/server/job/OfferJobsTest.kt`,
  `offer/server/service/ExpireOfferTest.kt`, `OfferAnsweredNotifierTest.kt`, `offer/server/bot/OfferAnsweredBotletTest.kt`,
  `offer/server/mail/OfferAnsweredMailetTest.kt`

**Interfaces:**
- Consumes: Tasks 3–4; `AgentTelegramService.chatId`, `TelegramClient`, `MailService`, the `ContractJobs.forEachTenant`
  pattern.
- Produces:
  - `POST /v1/offers/{id}/withdraw` → 200: 404, 403 `MANDATE_ACCESS_DENIED`, then under the lock 409
    `OFFER_NOT_WITHDRAWABLE` unless `AWAITING_BUYER` (and not past the deadline) or `BUYER_SIGNED`; sets `WITHDRAWN`,
    `withdrawnAt`. No e-mail to the buyer.
  - `expire(id)`: under the lock, an `AWAITING_BUYER` offer past `deadline` → `EXPIRED`, `expiredAt`, publishes
    `OfferAnsweredEvent(offerId, EXPIRED)`; anything else is skipped. `OfferJobs.expire` (`@Scheduled`
    `${ndopify.offer.expire.cron}`) runs it per tenant on `findByStatusAndDeadlineBefore(AWAITING_BUYER, now)`, each in
    its own transaction.
  - `OfferAnsweredEvent(offerId: Long, outcome: OfferAnswerOutcome)` with `enum class OfferAnswerOutcome { SIGNED,
    REFUSED, EXPIRED }` (server-side). `OfferAnsweredNotifier.send(offer, outcome)`: Telegram when the agent's chat is
    linked, else e-mail, and e-mail on any Telegram failure (logged with the offer id only) — the
    `MatchAnsweredNotifier` shape. Copy: the number, the property (`ListingTelegramLabels` line on Telegram), the
    outcome (« a signé l'offre », « a refusé l'offre », « n'a pas répondu à temps »), a link to
    `{partnerCentralUrl}/offers/{id}`; never a figure or a document; the buyer's comment is not in the message.
- [ ] **Step 1: Write the failing tests.**
  - `WithdrawOfferEndpointTest`: `withdraws an offer awaiting the buyer`; `withdraw after a signature by the buyer is
    still allowed`; `a draft is not withdrawable`; `withdraw after expiry is refused` (past the deadline, job not run);
    `a refused offer is not withdrawable`; `refuses another agent and an admin`; `another tenant`.
  - `ExpireOfferTest`: `expires a past-deadline offer`; `the job skips an offer signed meanwhile`; one event per
    expiry. `OfferJobsTest`: iterates tenants; one failure does not stop the others.
  - `OfferAnsweredNotifierTest`: Telegram when linked; e-mail when not; e-mail when Telegram throws.
    `OfferAnsweredBotletTest` / `OfferAnsweredMailetTest`: the three outcomes' copy, no figure, the link.
- [ ] **Step 2:** `mvn test -Dtest='WithdrawOfferEndpointTest,ExpireOfferTest,OfferJobsTest,OfferAnsweredNotifierTest,OfferAnsweredBotletTest,OfferAnsweredMailetTest'` → FAIL.
- [ ] **Step 3:** Implement; KDoc the withdrawal's order and the job.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(server): withdraw and expire an offer, tell its agent` (`Refs #515`).

### Task 6: Partner Central — send, withdraw and the new states

**Files:**
- Modify: `client/ndopify/NdOfferClient.kt` (`send`, `withdraw`), `ui/offer/OfferController.kt`, `OfferRules.kt`
  (`tag`), `OfferView.kt`, `OfferViews.kt`, `OfferOutcomes.kt`, `MatchOfferViews.kt`, `MatchOfferCardView.kt`,
  `MandateOfferViews.kt`; `templates/offer/show.html`, `templates/fragments/mandate-offers.html`,
  `templates/mandate.html`; `src/main/assets/css/offers.css` (`.signature-qr`); `CLAUDE.md`
- Test: `NdOfferClientTest`, `OfferRulesTest`, `OfferViewsTest`, `OfferOutcomesTest`, `MatchOfferViewsTest`,
  `MandateOfferViewsTest`, `OfferControllerTest`, `OfferTemplateTest`, `MandateTemplateTest`

**Interfaces:**
- Consumes: Task 2's DTOs; Tasks 3/5's endpoints; Task 1's standing markup.
- Produces:
  - `NdOfferClient.send(id: Long, version: Long)`, `withdraw(id: Long)`.
  - `OfferRules.tag`: `AWAITING_BUYER` → `Tag("Attente client", "neutral")`, `BUYER_SIGNED` → `Tag("À transmettre",
    "warning")`, `BUYER_REFUSED` → `Tag("Refusée par votre client", "warning")`, `WITHDRAWN` → `Tag("Retirée",
    "neutral")`, `EXPIRED` → `Tag("Expirée", "warning")`; `OfferRules.open(status): Boolean`.
  - `OfferView` gains `sentAt`, `deadline` (date only), `withdrawnAt`, `buyerSignature: SignatureView?`
    (`decidedAt` date and time, `hash`, `qrCodeUrl`, `verifyUrl`), `refusal: RefusalView?` (`decidedAt`, `comment`),
    `sendable` (DRAFT), `withdrawable` (`AWAITING_BUYER` not past the deadline, `BUYER_SIGNED`), `reofferUrl`
    (closed: `/mandates/{id}/offers/new?match={matchId}`); `editable`/`deletable` only for DRAFT.
  - `MatchOfferViews.byMatch`: per `matchId`, the newest offer; `MatchOfferCardView.open` — a closed one keeps its
    number and badge and the card shows *Faire une offre* again.
  - Routes: `GET /offers/{id}?send=1` (the confirmation in the panel); `POST /offers/{id}/send` (`version`) →
    `/offers/{id}?outcome=sent`; 409 `OFFER_VERSION_CONFLICT` → `?outcome=send-changed`; 409 `OFFER_NOT_DRAFT` →
    `?outcome=already-sent`; 409 `LISTING_NOT_PUBLISHED` / `MATCH_NOT_ACCEPTED` / `MANDATE_NOT_APPROVED` → the
    `send-unpublished` / `send-match` / `send-mandate` views. `GET /offers/{id}?withdraw=1#withdraw-title`;
    `POST /offers/{id}/withdraw` → `?outcome=withdrawn`; 409 `OFFER_NOT_WITHDRAWABLE` → `?outcome=changed`.
  - `OfferOutcomes`: `sent` « Offre envoyée à votre client. », `withdrawn` « Offre retirée. », `send-changed`,
    `already-sent` — the approved copy.
- [ ] **Step 1: Write the failing tests.** `OfferRulesTest` (the five tags); `OfferViewsTest` (deadline date only,
  the signature row, the refusal's *Précisions*, `sendable`/`withdrawable`/`reofferUrl` per status, a past-deadline
  awaiting offer not withdrawable); `MatchOfferViewsTest` (newest per match; a closed offer reopens the action);
  `MandateOfferViewsTest` (badges); `OfferControllerTest` (send confirmation, send posts the version, each 409
  mapping, withdraw confirmation and post, an admin's read shows no action); `OfferTemplateTest` (no *Modifier* /
  *Supprimer* / *Envoyer* once sent, *Retirer l'offre* in the danger zone, the QR `img` with an `alt`, the full
  amounts and the tenant's currency, no *Envoyer à l'agent du bien*, the send and withdraw confirmations are POST
  forms); `MandateTemplateTest` (open card has no action; closed card has *Faire une offre*); `NdOfferClientTest`.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='NdOfferClientTest,OfferRulesTest,OfferViewsTest,OfferOutcomesTest,MatchOfferViewsTest,MandateOfferViewsTest,OfferControllerTest,OfferTemplateTest,MandateTemplateTest'` → FAIL.
- [ ] **Step 3:** Implement and port the Task 1 markup and copy.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(npc): send, follow and withdraw an offer` (`Refs #515`).

### Task 7: E-signature — the buyer's offer page and the signature check

**Files:**
- Create: `ui/signin/SignInSteps.kt` (the e-mail → code steps extracted from `SignController`),
  `ui/signin/PendingSignIn.kt` (replaces `PendingSignature`: `linkKey`, `email`, `expiresAt`);
  `ui/offer/OfferSignController.kt`, `OfferSignForm.kt`, `OfferRefuseForm.kt`, `OfferSignView.kt`,
  `OfferSignViews.kt`; `ui/verify/VerifyOfferController.kt`, `VerifyOfferView.kt`;
  `client/ndopify/NdOfferClient.kt`; `templates/offer.html`, `templates/verify-offer.html`
- Modify: `ui/sign/SignController.kt` (uses `SignInSteps`), `config/SecurityConfiguration.kt` (permit
  `/offers/**`), `public/assets/js/esignature.js` (the consent gate), the CSS (`.signature-qr`), `CLAUDE.md`
- Test: `SignInStepsTest`, `SignControllerTest` (unchanged behaviour), `OfferSignControllerTest`,
  `OfferSignTemplateTest`, `OfferSignViewsTest`, `VerifyOfferControllerTest`, `VerifyOfferTemplateTest`,
  `NdOfferClientTest`

**Interfaces:**
- Consumes: Task 4's endpoints; `NdOtpClient`, `NdAuthClient`, `OtpLockMessage`, `AccessTokenService`,
  `TenantFormatter`.
- Produces:
  - `NdOfferClient.getByLink(linkId): Offer?` (null on 404), `sign(linkId, SignOfferRequest)`,
    `refuse(linkId, RefuseOfferRequest)`, `getSignature(offerId, hash): OfferSignatureCheck?` (null only on 404
    `OFFER_SIGNATURE_NOT_FOUND`).
  - `SignInSteps` — `otp`, `verify`, `logout` and the code-step guard for a given `linkKey`, the session attribute
    `nes.pending-sign-in`; the contract page passes `contractPartyId`, the offer page `offer:{linkId}`.
  - `/offers/{linkId}`: `GET` (signed out: intro; `?step=code` with a pending sign-in for this link; signed in:
    `getByLink`; a 403 → `not-yours`; a 404 → the 404 page; `OfferSignViews.build` picks `sign`, `signed`,
    `refused`, `withdrawn`, `expired`); `POST /otp`, `POST /verify`, `POST /logout`; `POST /` with
    `action=sign|refuse`, `consent`, `contentHash`: no `consent=yes` → the sign step with the box's error
    (`buyer-sign-error` / `buyer-refuse-error`), nothing sent; `sign` → `NdOfferClient.sign` with `remoteAddr`, the
    `User-Agent` and the hidden `contentHash` → `?step=done`; `refuse` → renders the refusal form (no server call);
    `POST /refuse` (`consent`, `contentHash`, `comment` ≤ 500) → `NdOfferClient.refuse` → `?step=done`. 409
    `OFFER_CONTENT_MISMATCH` → the sign step again with the `content-changed` message; any other 409 → `?step=done`,
    which shows the actual state. Warn logs carry the status and error code only.
  - `GET /verify/offers/{offerId}/{signatureHash}`: public, no session, no script, `noindex`, `no-referrer`, HTTP 200;
    a hash that is not 64 hex is invalid without a call; only `OFFER_SIGNATURE_NOT_FOUND` is invalid, anything else
    is thrown to the error page; shows number, signer, date and time, hash.
  - `esignature.js`: on the offer sign step, *Signer l'offre* and *Refuser l'offre* get `aria-disabled="true"` until
    the consent box is ticked; a click while inactive focuses the box; nothing changes without JavaScript.
- [ ] **Step 1: Write the failing tests.** `SignInStepsTest` (a pending sign-in opens only its own link's code step;
  lock / throttle / wrong-code messages); `SignControllerTest` stays green; `OfferSignControllerTest` (`signed out
  shows nothing of the offer`, `another party sees not-yours`, `signs with the evidence` (captor: IP, UA, hash),
  `refuse opens the form`, `refuses with the comment`, `no consent shows the error and sends nothing` for both
  actions, `content mismatch shows the offer again`, `a 409 shows the outcome`, `expired`, `withdrawn`);
  `OfferSignViewsTest` (step per status, deadline date only, full amounts); `OfferSignTemplateTest` (the property,
  terms, frozen figures, the negotiation-document sentence, the consent label and hint verbatim, both buttons are
  submits of one POST form, no PDF promise, no contact or other side's identity, no "vérifié", the QR on the signed
  step, `not-yours` has no offer data); `VerifyOfferControllerTest` (malformed hash not called, 404 → invalid, 500 →
  thrown); `VerifyOfferTemplateTest` (no terms, no link, no `<script>`, `noindex`); `NdOfferClientTest`.
- [ ] **Step 2:** `cd modules/ndopify-esignature && mvn test` → FAIL on the new tests.
- [ ] **Step 3:** Implement; port Task 1's `offer.html` / `verify-offer.html` markup and copy.
- [ ] **Step 4:** Re-run → PASS; `mvn verify`.
- [ ] **Step 5:** Commit `feat(esignature): the buyer signs or refuses an offer` (`Refs #515`).

### Task 8: Documentation and the whole-change verification

**Files:**
- Modify: `modules/ndopify-dto/CLAUDE.md`, `modules/ndopify-server/CLAUDE.md` (the `offer` bullet: send, snapshot,
  link, sign/refuse evidence, QR, public check, withdraw, expiry job, notifications, open-offer rule, error orders),
  `modules/ndopify-partner-central/CLAUDE.md`, `modules/ndopify-esignature/CLAUDE.md` (the `/offers/**` page, the
  shared sign-in, the offer verify page)

- [ ] **Step 1:** Update the four `CLAUDE.md` files with the rules this story adds (DOC-3); no DESIGN.md change.
- [ ] **Step 2:** From the root, `mvn install -Dheadless=true` → BUILD SUCCESS (local MySQL running).
- [ ] **Step 3: Walk the flows with JavaScript off at 390 px, then on.** As A: draft → *Envoyer au client* →
  confirmation → *Attente client* with the date-only deadline; Mailpit has the buyer's e-mail in the agent's voice.
  As the buyer: the link → e-mail → code → the offer → sign without the box (error) → with it (signed, QR) → open the
  QR URL (check page, no terms). Repeat with a refusal (closed, *Précisions* on A's page, card offers *Faire une
  offre*), a withdrawal (the link says withdrawn) and an expiry (set the deadline in the past, run the job). Check A's
  Telegram or e-mail notice for each answer. With JavaScript on, *Signer* and *Refuser* wait for the box.
- [ ] **Step 4:** The PR description: deploy order (DTO release, server, then Partner Central and the e-signature
  portal), the migration version, the new `application.yml` keys, the approved prototype and any deviation, the
  BIND-1 note, and the definition-of-done checklists with a `Deviation:` line for any MUST not followed.
