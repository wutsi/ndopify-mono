# Server: the offer, from draft to the buyer's approval — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Agent A records an offer on an accepted match, keeps it as a `DRAFT`, edits or discards it, sends it to its own customer with an e-signature link, and withdraws it; the offer's reads obey the design's role matrix, and the contract (`ndopify-dto`) is released once for the whole epic.

**Architecture:** `ndopify-dto` gains `com.wutsi.ndopify.offer.dto`, `Mandate.dealOfferId` and the `OFFER_*` error codes, released first. `ndopify-server` gains a new `offer` domain shaped like `visit`: `V33_0` creates `T_OFFER`, `T_OFFER_DOCUMENT` and `T_OFFER_APPROVAL`; `V33_1` adds `T_MANDATE.deal_offer_id`. `OfferService` owns the draft lifecycle, the open-offer count under the match's lock, the synchronous send, the withdraw outcome event and the reads; `OfferAccessService` owns the role matrix; `OfferTermsValidator`, `OfferDocuments`, `OfferTermsHasher`, `OfferMapper`, `OfferSheetMailet`, `OfferWithdrawnMailet` and `OfferEventListener` carry the separate concerns. `PartyPortalAccessService` is extracted from `ContractSignerService` and grants the buyer's `e-signature` access at send. No buyer/owner answer, no close, no page: those are #493/#494/#496.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring Data JPA, Flyway on MySQL 8, Spring events (`@Async`, `@TransactionalEventListener`), MJML (`jcputney`) + Mustache, the platform `MailService`, `kotlin.test`, Mockito-Kotlin, GreenMail. Run from `modules/ndopify-server` (and `modules/ndopify-dto` for Task 1).

**Spec:** story [#485](https://github.com/wutsi/ndopify-mono/issues/485) — the enriched body is the design artifact (AC-1..AC-12 and the grooming record). The offer-management design of 2026-12-02 lives on the epic branch `feat/484-npc-offer-prototype`, not on the default branch; this plan restates every decision #485 needs and does not require that file.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 create, the four 409s, stored type/currency/no deadline | Task 2: `CreateOfferEndpointTest` (happy rental, sale, co-brokerage; `match not found`, `match not accepted`, `mandate not approved`, `listing not published`) |
| AC-2 terms | Task 2: `OfferTermsValidatorTest` and `CreateOfferEndpointTest` (`rejects each invalid term set`) |
| AC-3 documents | Task 2: `OfferDocumentsTest` and `CreateOfferEndpointTest` (`snapshots the documents`, `rejects another mandate's document`, `rejects a sixth document`) |
| AC-4 draft edit/discard, immutability | Task 3: `UpdateOfferEndpointTest`, `DiscardOfferEndpointTest` |
| AC-5 send, e-signature access, mail, errors, rollback | Task 4: `SendOfferEndpointTest`, `SendOfferFailureEndpointTest`, `PartyPortalAccessServiceTest` |
| AC-6 withdraw, draft deletion, buyer notice | Task 5: `WithdrawOfferEndpointTest`, `OfferWithdrawnMailetTest`, `OfferWithdrawnTemplateTest`, `OfferEventListenerTest` |
| AC-7 one open offer | Task 2: `CreateOfferEndpointTest` (`a second open offer is refused`, `a closed offer never blocks`) |
| AC-8 the enum / only A's transitions | Task 1 (DTO enum); Task 6: `GetOfferEndpointTest` seeded statuses; no #493 transition is exposed |
| AC-9 the read matrix and the DTO surface | Task 6: `GetOfferEndpointTest`, `SearchOfferEndpointTest`, `OfferAccessServiceTest`, `OfferMapperTest` |
| AC-10 tenancy, version, lock | Task 2 (tenant fixture), Task 3 (`OFFER_VERSION_CONFLICT`), Task 6 (`offer of another tenant is not found`), Task 7 (`ControllerErrorHandlerTest`) |
| AC-11 the DTO release | Task 1 (release gate) |
| AC-12 terms hash | Task 4: `OfferTermsHasherTest`, `SendOfferEndpointTest` (`stores the hash of the sheet`) |

## Global Constraints

- **Modules:** `ndopify-dto` (Task 1, release gate) and `ndopify-server` (Tasks 2–7). No `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature` or `ndopify-web-core` change: the buyer's page is #494, the agents' pages #486/#487, the match block #488.
- **API-3, API-4, API-5:** the DTO change is additive (a new package, a new optional `Mandate.dealOfferId`, new codes); error codes keep one meaning and a documented check order; the DTO is released and `<ndopify-dto.version>` bumped before the server tasks build. `CloseMatchRequest` is untouched.
- **API-1, API-2:** the wire types are `offer.dto` only; no entity, internal id (match, search/listing mandate, agent, customer), e-mail, IP or user agent reaches a response.
- **API-6:** create is guarded by the match lock and the open-offer count; every action is guarded by its source status; the draft edit is guarded by `version`.
- **DATA-1, DATA-2, DATA-3, DATA-4:** new `V33_0__offer.sql` and `V33_1__mandate-deal-offer.sql`, forward-only; `T_OFFER` carries `tenant_id` and the indexes its queries need; the two child tables are read through their offer. Never edit an applied script.
- **TEN-1, TEN-2:** `OfferEntity` is `@TenantId`; the child entities are not, and are only reached through their offer. No manual tenant predicate.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-6, AUTH-7:** every offer route needs a token; A (the match's agent) creates, edits, deletes, sends and withdraws; B, the buyer, the owner and an admin read per the matrix; an admin never acts; a refusal test exists for each new route.
- **TRUST-4:** the tenant comes from the JWT; the `X-Tenant-ID` header is not read on these authenticated routes.
- **SEC-4, SEC-5:** no buyer/owner e-mail, terms hash, IP, user agent or document content in a log or an error; error codes carry no PII.
- **PRIV-1, PRIV-2, PRIV-4, PRIV-13:** `buyerEmail` is snapshotted for the send/link and is never returned; `T_OFFER_APPROVAL` is the evidence record #493 writes (party, name, address, IP, user agent, hashes) and is read only through the offer; no personal data in a log, an e-mail subject or another party's response.
- **SOC-1, SOC-2, SOC-4:** `offer/server/{endpoint,service,access,dao,domain,mapper,event,mail}`; the endpoint maps HTTP and runs the access check, the service owns the rules and the locks, the pure rules are their own classes; the `bot`/`job` classes arrive with their story.
- **DRY-1, DRY-4:** one `OfferTermsValidator`, one `OfferTermsHasher`, one `OfferAccessService` matrix, one `MandateMailLabels` for amounts; the DTO is a released module, never copied.
- **KISS-1, KISS-5:** mirror `visit` (`OfferService` ↔ `VisitService`, `OfferAccessService` ↔ `VisitAccessService`, `OfferSheetMailet` ↔ `MatchProposedMailet`, `OfferEventListener` ↔ `MatchEventListener`); no new abstraction beyond the named ones.
- **YAGNI-1, YAGNI-2:** only the #485 transitions and routes; the whole DTO package and schema are AC-11's explicit scope, but no #493 endpoint, job, receipt renderer or empty package ships here.
- **TDD-1, TDD-2, TDD-3, TDD-4:** each task's test is written and seen failing first; endpoint tests drive HTTP and assert the stored row and the received e-mail; pure rules get unit tests; `kotlin.test` and mockito-kotlin only.
- **OPS-7, OPS-11:** the withdraw notice is an after-commit event whose failure is logged and never undoes the withdrawal; the send is synchronous because it is the act (AC-5), through the existing `MailService` — no new network client.
- **DOC-2, DOC-3:** every service method's KDoc lists its error codes in check order; the send/hash/read-matrix rules say why; `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-dto/CLAUDE.md` change in Task 7.
- **BIND-1:** the existing `MailService`/`MailBodyResolver`/MJML fragments, `MatchRepository.findByIdForUpdate`, `MandateConversationService`, `AgentMailContext`, `ContractHasher`'s shape and `ControllerErrorHandler` are used as they are.
- **Deviation to record in the PR:** the draft's `PUT /v1/offers/{id}` and `DELETE /v1/offers/{id}` are the story's and design's contract; the module's write convention prefers `POST` and reserves `DELETE` for a child.

## Review Focus

- **A create that writes while the match is no longer acceptable.** The match row is locked before the status, mandate, listing and open-offer checks, and the insert follows them; an unknown match is 404, a non-ACCEPTED one 409, a dead mandate/listing 409, nothing written. Task 2's `CreateOfferEndpointTest` asserts each 409 and `dao.count()` unchanged.
- **Two creates on one match, or a stale draft overwriting a sent one.** The count and insert run under `MatchRepository.findByIdForUpdate`; the draft is `@Version`-ed and `UpdateOfferRequest.version` is checked before the save. Task 2's `a second open offer is refused`, Task 3's `a stale version is refused`, and Task 7's `ControllerErrorHandlerTest` pin the observable half; the lock order is the reviewable half.
- **A draft whose mandate document is renamed or deleted.** The offer keeps its `T_OFFER_DOCUMENT` snapshot; editing replaces the snapshot; a document of another mandate or an unknown id is 400 and writes nothing. Task 2's `OfferDocumentsTest` and `CreateOfferEndpointTest`.
- **A DRAFT or PENDING_BUYER offer reaching B or the owner.** The read matrix lives in `OfferAccessService`'s status sets and in `OfferService`'s Specification, and `GET` applies the same check; B never sees `DRAFT`/`PENDING_BUYER`/`REJECTED_BY_BUYER`, the owner nothing before `PENDING_OWNER`; a direct `GET` is 404 for a state not yet visible and 403 only for a caller not on the deal. Task 6's `GetOfferEndpointTest`/`SearchOfferEndpointTest` per role and status, plus `OfferAccessServiceTest`.
- **A send that grants access or snapshots an e-mail and then rolls back short of the draft.** The mail is last in the transaction; a delivery failure rolls back the status, the snapshot, the terms hash and the e-signature access. Task 4's `SendOfferFailureEndpointTest`.
- **The terms hash covering the listing's editable copy, or omitting a document.** `OfferTermsHasher` takes only the offer's terms, `listingId`, buyer's name and ordered document snapshot; Task 4's `OfferTermsHasherTest` pins the exact joined string and the change cases.
- **The DTO leaking the other side.** No `matchId`, `searchMandateId`, `listingMandateId`, `agentId`, `customerId`, `buyerEmail`, `ownerEmail`, IP or user agent in `Offer`/`OfferSummary`; Task 6's `OfferMapperTest` and `GetOfferEndpointTest` assert the JSON has none of those keys.
- **A withdrawal that deletes a sent offer or notifies nobody.** A `DRAFT` is deleted (documents cascade), an open sent offer becomes `WITHDRAWN` and mails the buyer; a failed mail is logged, the status stands. Task 5's `WithdrawOfferEndpointTest` and `OfferEventListenerTest`.
- **Another tenant's offer.** The `@TenantId` filter makes its `GET`/search return nothing/404 and its create 404; Task 6's `offer of another tenant is not found` and the `OfferFixtures.sql` tenant 2.

---

### Task 1: DTO — the offer contracts, `Mandate.dealOfferId`, the error codes (release gate)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`, `OfferRejectionReason.kt`, `OfferAnswerer.kt`, `OfferDecision.kt`, `OfferDocument.kt`, `OfferApproval.kt`, `Offer.kt`, `OfferSummary.kt`, `CreateOfferRequest.kt`, `UpdateOfferRequest.kt`, `CreateOfferResponse.kt`, `GetOfferResponse.kt`, `SearchOfferRequest.kt`, `SearchOfferResponse.kt`, `ApproveOfferRequest.kt`, `DeclineOfferRequest.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/Mandate.kt` (`dealOfferId` after `dealMatchId`)
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` (the `OFFER_*` block, alphabetically between `MATCH_*` and `PARTY_*`)

**Interfaces:**
- Produces: the whole `com.wutsi.ndopify.offer.dto` package, `Mandate.dealOfferId: Long? = null`, and the `OFFER_*` codes. #493/#494/#496 consume them; this is the epic's one DTO release.

- [ ] **Step 1: Write the enums**

`OfferStatus` starts with `UNKNOWN` (the DTO convention) then `DRAFT`, `PENDING_BUYER`, `SUBMITTED`, `PENDING_OWNER`, `ACCEPTED`, `REJECTED_BY_BUYER`, `REJECTED`, `WITHDRAWN`, `EXPIRED`, `CLOSED`. `OfferRejectionReason` is `UNKNOWN`, `PRICE`, `TERMS`, `PROPERTY_UNAVAILABLE`, `OTHER`. `OfferAnswerer` is `UNKNOWN`, `BUYER`, `OWNER`, `OWNER_AGENT`, `SYSTEM`. `OfferDecision` is `UNKNOWN`, `ACCEPTED`, `REJECTED`.

- [ ] **Step 2: Write the DTOs with every field defaulted**

```kotlin
// OfferDocument — the snapshot of a mandate document as the sheet shows it
data class OfferDocument(
    val type: DocumentType = DocumentType.UNKNOWN,
    val title: String = "",
    val position: Int = 0,
)

// OfferApproval — one customer's recorded answer; side is BUYER or OWNER
data class OfferApproval(
    val side: OfferAnswerer = OfferAnswerer.UNKNOWN,
    val legalName: String = "",
    val decision: OfferDecision = OfferDecision.UNKNOWN,
    val signedAt: Date? = null,
    val signatureHash: String? = null,
    val receiptUrl: String? = null, // The PDF copy of what he validated (#496); null until it is generated
)
```

`OfferApproval.receiptUrl` ships now even though only #496 writes it (the `receipt_url` column is #485's too): the epic releases one DTO, and #496 adds no second one. #485 stores it null and maps it as it is; no page builds a receipt link itself.

`Offer` carries, in this order: `id`, `listingId`, `listingType: ListingType`, `currencyCode`, `price`, `advanceRent: Int?`, `securityDeposit: Int?`, `leaseTerm: Int?`, `depositAmount: Long?`, `comment: String?`, `status: OfferStatus`, `submittedAt: Date?`, `buyerApprovedAt: Date?`, `forwardedAt: Date?`, `ownerApprovedAt: Date?`, `answeredAt: Date?`, `answeredBy: OfferAnswerer?`, `rejectionReason: OfferRejectionReason?`, `rejectionComment: String?`, `withdrawnAt: Date?`, `expiresAt: Date?`, `termsHash: String?`, `customerName: String`, `documents: List<OfferDocument>`, `approvals: List<OfferApproval>`, `createdAt: Date`, `version: Long?` — every one with a default (`-1`, `ListingType.UNKNOWN`, `""`, `Date()`, `null`, `emptyList()`). It has **no** `matchId`, agent id, search/listing mandate id, customer id, e-mail, IP or user agent. `submittedAt` is the send to the buyer, `forwardedAt` the forward to the owner and `withdrawnAt` the withdrawal; #487 shows them, and the one DTO release ships them (the later story names the need before it is built — the #496 lesson).

`OfferSummary` carries: `id`, `listingId`, `listingType`, `currencyCode`, `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `status`, `submittedAt`, `buyerApprovedAt`, `forwardedAt`, `expiresAt`, `answeredAt`, `rejectionReason`, `customerName`, `createdAt`, `version` — same defaults, no documents/approvals and none of the internal ids. A list's row shows `buyerApprovedAt` for a submitted offer, `expiresAt` for a forwarded one and `answeredAt` for an answered one (#486's and #487's *Offres* section).

`CreateOfferRequest`: `matchId: Long = -1`, the terms `price: Long = -1`, `advanceRent: Int? = null`, `securityDeposit: Int? = null`, `leaseTerm: Int? = null`, `depositAmount: Long? = null`, `@get:Size(max = 1000) comment: String? = null`, `documentIds: List<Long> = emptyList()`.

`UpdateOfferRequest`: `version: Long? = null` first, then the same terms and `documentIds` (no `matchId`: the offer fixes its match).

`CreateOfferResponse(offerId: Long = -1)`, `GetOfferResponse(offer: Offer = Offer())`, `SearchOfferResponse(offers: List<OfferSummary> = emptyList())`.

`SearchOfferRequest`: `@param:BindParam("match-id") matchIds: List<Long> = emptyList()`, `@param:BindParam("listing-id") listingIds: List<Long> = emptyList()`, `@param:BindParam("status") statuses: List<OfferStatus> = emptyList()`, `limit: Int = 20`, `offset: Int = 0`.

`ApproveOfferRequest`: `termsHash: String = ""`, `@get:Size(max = 45) ipAddress: String? = null`, `@get:Size(max = 1024) userAgent: String? = null`, `consent: Boolean = false`.

`DeclineOfferRequest`: `reason: OfferRejectionReason = OfferRejectionReason.UNKNOWN`, `@get:Size(max = 1000) comment: String? = null`, then the same `termsHash`, `ipAddress`, `userAgent`, `consent` as `ApproveOfferRequest`.

KDoc each field whose meaning is not obvious (`termsHash`: the hash of the terms the customer was shown; `advanceRent`/`securityDeposit` in months; `leaseTerm` in months; `depositAmount` the sale's arrhes; `version` null means not checked; `answeredBy` null until answered).

- [ ] **Step 3: Add `Mandate.dealOfferId` and the error codes**

In `Mandate.kt`, after `dealMatchId`: `val dealOfferId: Long? = null, // The offer the mandate was closed on, when a deal was recorded`.

In `ErrorCode.kt`, add the block in alphabetical order:

```kotlin
val OFFER_ACCESS_DENIED = "$PREFIX:offer:access-denied"
val OFFER_ALREADY_OPEN = "$PREFIX:offer:already-open"
val OFFER_BUYER_EMAIL_MISSING = "$PREFIX:offer:buyer-email-missing"
val OFFER_CONSENT_REQUIRED = "$PREFIX:offer:consent-required"
val OFFER_EXPIRED = "$PREFIX:offer:expired"
val OFFER_NOT_EDITABLE = "$PREFIX:offer:not-editable"
val OFFER_NOT_FOUND = "$PREFIX:offer:not-found"
val OFFER_NOT_OPEN = "$PREFIX:offer:not-open"
val OFFER_NOT_PENDING_BUYER = "$PREFIX:offer:not-pending-buyer"
val OFFER_NOT_PENDING_OWNER = "$PREFIX:offer:not-pending-owner"
val OFFER_NOT_SUBMITTED = "$PREFIX:offer:not-submitted"
val OFFER_OWNER_EMAIL_MISSING = "$PREFIX:offer:owner-email-missing"
val OFFER_PARTY_MEMBERSHIP_CONFLICT = "$PREFIX:offer:party-membership-conflict"
val OFFER_TERMS_MISMATCH = "$PREFIX:offer:terms-mismatch"
val OFFER_VERSION_CONFLICT = "$PREFIX:offer:version-conflict"
```

- [ ] **Step 4: Build the DTO module**

Run: `cd modules/ndopify-dto && mvn install`
Expected: `BUILD SUCCESS` (the DTO has no tests; the build proves the declarations compile).

- [ ] **Step 5: Commit and release (gate)**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/Mandate.kt \
  modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt
git commit -m "feat(dto): add the offer contracts and Mandate.dealOfferId" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

Release it through the repository's shared-module procedure (`developer` §4 *Libraries*): cherry-pick the commit onto a fresh worktree from `origin/main`, push, wait for `ndopify-dto-main.yml` to release and tag it. Then, on the story branch from the latest `origin/main`, bump `<ndopify-dto.version>` in the root `pom.xml` to the released version and commit `fix dependencies: ndopify-dto <version>`. While Tasks 2–7 are developed before the release, build against `0.0.125-SNAPSHOT` with a **local, uncommitted** version override after `mvn install` of the DTO; never commit the snapshot.

---

### Task 2: Create a draft, under the match's lock

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V33_0__offer.sql`, `V33_1__mandate-deal-offer.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt`, `OfferDocumentEntity.kt`, `OfferApprovalEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`, `OfferDocumentRepository.kt`, `OfferApprovalRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferTermsValidator.kt`, `OfferDocuments.kt`, `OfferService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt` (`OfferAnswerer`, `OfferDecision`, `OfferRejectionReason`, `OfferStatus`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandler.kt` (`OfferEntity` → `OFFER_VERSION_CONFLICT`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt` (`dealOfferId`), `mandate/server/mapper/MandateMapper.kt` (`dealOfferId`)
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql` (the three tables, children first)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/CreateOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferTermsValidatorTest.kt`, `OfferDocumentsTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapperTest.kt` (the `dealOfferId` case), `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandlerTest.kt` (`OfferEntity`)
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OfferFixtures.sql`, `CreateOfferEndpoint.sql`

**Interfaces:**
- Consumes: Task 1's `CreateOfferRequest`, `CreateOfferResponse`, `OfferStatus`, `DocumentType`; `MatchRepository.findByIdForUpdate`, `MandateDocumentRepository`, `TenantService.findById`, `TenantContext.get()`.
- Produces:
  - `OfferEntity`, `OfferDocumentEntity`, `OfferApprovalEntity`; `OfferRepository.countByMatchIdAndStatusIn(matchId, statuses)` and `findByIdForUpdate(id)`.
  - `OfferTermsValidator.validate(listingType: ListingType, price: Long, advanceRent: Int?, securityDeposit: Int?, leaseTerm: Int?, depositAmount: Long?, comment: String?)`.
  - `OfferDocuments.resolve(searchMandateId: Long, ids: List<Long>): List<OfferDocumentEntity>` with `offerId = -1` (the service copies the saved id).
  - `OfferService.create(request: CreateOfferRequest): OfferEntity` and `findById(id: Long): OfferEntity`.
  - `OfferAccessService.ensureCanCreate(match: MatchEntity)` and `ensureCanManage(offer: OfferEntity)`.
  - `POST /v1/offers` → `CreateOfferResponse`.

- [ ] **Step 1: Write the failing tests and the fixtures first**

Create `OfferFixtures.sql` with the world (no offers; the per-test SQL adds them):

```sql
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, time_zone, date_format, time_format, logo_url,
                     partner_central_url, public_portal_url, e_signature_portal_url) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'Africa/Douala', 'dd/MM/yyyy', 'HH:mm',
     'https://cdn.ndopify.com/logo.png', 'https://partner.ndopify.com', 'https://www.ndopify.com', 'https://sign.ndopify.com'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'Africa/Douala', 'dd/MM/yyyy', 'HH:mm', NULL, NULL, NULL, NULL);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (1001, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos');

-- 100 Ray (buyer, user 13)     200 Kim (agent A, user 11)   300 John (agent B, user 12)
-- 400 Alice (owner, user 15)   500 Bob (no e-mail, no user) 600 No Role (user 17)
-- 700 Paula (user 19, a member as party 800: the conflict)  800 Paula's other party  900 other tenant (user 90)
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
    (400, 1, 'alice@gmail.com', 'Alice', 'Martin'),
    (500, 1, '', 'Bob', 'Durand'),
    (600, 1, 'no.role@gmail.com', 'No', 'Role'),
    (700, 1, 'paula@gmail.com', 'Paula', 'Postor'),
    (800, 1, 'member@example.com', 'Member', 'Postor'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_USER(id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@gmail.com', false, '2024-06-10 00:00:00'),
    (13, 'ray.sponsible@gmail.com', false, '2024-06-10 00:00:00'),
    (15, 'alice@gmail.com', false, '2024-06-10 00:00:00'),
    (17, 'no.role@gmail.com', false, '2024-06-10 00:00:00'),
    (19, 'paula@gmail.com', false, '2024-06-10 00:00:00'),
    (90, 'other.tenant@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false),
    (13, 1, 13, 100, false),
    (15, 1, 15, 400, false),
    (17, 1, 17, 600, false),
    (19, 1, 19, 800, false),  -- Paula's user is a member as party 800: the send conflict
    (90, 2, 90, 900, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (10, 1, 100, '+237600000001'),
    (11, 1, 400, '+237600000002'),
    (12, 1, 500, NULL),
    (13, 1, 700, NULL),
    (90, 2, 900, '+237600000009');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, whatsapp_number) VALUES
    (20, 1, 200, 2370201, '+237699000001'),
    (30, 1, 300, 2370201, '+237699000002'),
    (90, 2, 900, 2370201, '+237699000009');

-- Searches: 1 (RENTAL), 2 (SALE), 3 (PENDING_ASSIGNMENT), 5 (Bob), 6 (Paula), 7/8/10 (the second listing's searches), 9 (other tenant)
-- Listing mandates: 11..17 (11 has a blank currency: the tenant's XAF is the fallback), 99 (other tenant)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code
) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (2, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, NULL, 'XAF'),
    (3, 1, 10, 20, 'PENDING_ASSIGNMENT', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (5, 1, 12, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (6, 1, 13, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (11, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', ''),
    (12, 1, 11, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (13, 1, 11, 20, 'APPROVED', 'LISTING', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, NULL, 'XAF'),
    (14, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', ''),
    (15, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (16, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (17, 1, 11, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (7, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (8, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (10, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (9, 2, 90, 90, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (99, 2, 90, 90, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF');

-- 101/103/104/105/106: agent 20; 102/107: agent 30; 105 is DRAFT (LISTING_NOT_PUBLISHED); 901: other tenant
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, rooms, price, currency_code, price_periodicity_type, title
) VALUES
    (101, 1, 11, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Nice apartment'),
    (102, 1, 12, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Co-brokerage apartment'),
    (103, 1, 13, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 25000000, 'XAF', NULL, 'Sale apartment'),
    (104, 1, 14, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Fourth apartment'),
    (105, 1, 15, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Draft apartment'),
    (106, 1, 16, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Sixth apartment'),
    (107, 1, 17, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Agent 30 apartment'),
    (901, 2, 99, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other tenant apartment');

-- 1 rental accepted, 2 sale accepted, 3 accepted, 4 search not approved, 5 co-brokerage accepted,
-- 6 listing still DRAFT, 7 not accepted, 9 Bob, 10 Paula, 11..14 B's listings, 19 other tenant
INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, co_brokerage, status, score, listing_price) VALUES
    (1, 1, 1, 101, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (2, 1, 2, 103, 20, FALSE, 'ACCEPTED', 0.9, 25000000),
    (3, 1, 1, 104, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (4, 1, 3, 104, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (5, 1, 1, 102, 20, TRUE, 'ACCEPTED', 0.9, 150000),
    (6, 1, 1, 105, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (7, 1, 1, 106, 20, FALSE, 'PROPOSED', 0.9, 150000),
    (9, 1, 5, 106, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (10, 1, 6, 106, 20, FALSE, 'ACCEPTED', 0.9, 150000),
    (11, 1, 1, 107, 20, TRUE, 'ACCEPTED', 0.9, 150000),
    (12, 1, 7, 107, 20, TRUE, 'ACCEPTED', 0.9, 150000),
    (13, 1, 8, 107, 20, TRUE, 'ACCEPTED', 0.9, 150000),
    (14, 1, 10, 107, 20, TRUE, 'ACCEPTED', 0.9, 150000),
    (19, 2, 9, 901, 90, FALSE, 'ACCEPTED', 0.9, 150000);

-- The search mandate's documents the offer snapshots: 1/2 on mandate 1, 3 on mandate 2, 4 on a listing mandate
INSERT INTO T_MANDATE_DOCUMENT(id, tenant_id, mandate_id, type, title, status) VALUES
    (1, 1, 1, 'NATIONAL_ID', 'Carte d''identité', 'UPLOADED'),
    (2, 1, 1, 'PAY_SLIP', 'Bulletin de paie', 'UPLOADED'),
    (3, 1, 2, 'PROOF_OF_FUNDS', 'Relevé bancaire', 'UPLOADED'),
    (4, 1, 11, 'LAND_TITLE', 'Titre foncier', 'UPLOADED');
```

The per-test `CreateOfferEndpoint.sql` adds:

```sql
-- 50: an open offer on match 1; 51: a closed one on match 2 (never blocks); 52: a closed one on match 3
INSERT INTO T_OFFER(id, tenant_id, match_id, search_mandate_id, listing_id, listing_mandate_id, agent_id,
                    counterpart_agent_id, customer_id, listing_type, currency_code, price, advance_rent,
                    security_deposit, lease_term, status, created_at, modified_at) VALUES
    (50, 1, 1, 1, 101, 11, 20, 20, 10, 'RENTAL', 'XAF', 150000, 2, 2, 12, 'DRAFT', '2026-11-01 10:00:00', '2026-11-01 10:00:00'),
    (51, 1, 2, 2, 103, 13, 20, 20, 10, 'SALE', 'XAF', 25000000, NULL, NULL, NULL, 'WITHDRAWN', '2026-11-01 10:00:00', '2026-11-01 10:00:00'),
    (52, 1, 3, 1, 104, 14, 20, 20, 10, 'RENTAL', 'XAF', 150000, 2, 2, 12, 'CLOSED', '2026-11-01 10:00:00', '2026-11-01 10:00:00');
```

Write `OfferTermsValidatorTest`: each invalid case (price ≤ 0; rental missing/out-of-range `advanceRent`, `securityDeposit`, `leaseTerm`; rental with `depositAmount`; sale with each rental field; sale `depositAmount` negative or > price; comment over 1000; `UNKNOWN` validated as rental) asserts a `BadRequestException` whose `error.code` is `HTTP_INVALID_PARAMETER` and whose parameter name is the field; each valid rental/sale/unknown set passes.

Write `OfferDocumentsTest` (mock `MandateDocumentRepository`): resolves ids in request order to `type`/`title`/`position` 1..n; rejects an unknown id, another mandate's id, a sixth id, a duplicate id — each `400 HTTP_INVALID_PARAMETER` on `documentIds`; resolves nothing for no ids.

Write `CreateOfferEndpointTest` (extends `AuthorizationAwareEndpointIntegrationTest`, `@Sql([clean, OfferFixtures, CreateOfferEndpoint])`), with these cases:
- `creates a rental draft`: `POST /v1/offers` as user 11 (agent 20) with match 3, price 145000, advance 2, deposit 2, lease 12, comment, `documentIds [1, 2]`; 200; reload `dao.findById` and assert `matchId 3`, `searchMandateId 1`, `listingId 104`, `listingMandateId 14`, `agentId 20`, `counterpartAgentId 20`, `customerId 10`, `listingType RENTAL`, `currencyCode XAF`, `price 145000`, the terms, `status DRAFT`, `termsHash null`, `expiresAt null`, `tenantId 1`; the two `T_OFFER_DOCUMENT` rows with types/titles/positions 1,2.
- `creates a sale draft`: match 2 (its 51 is closed), price 24000000, `depositAmount 1000000`, no rental fields, `documentIds [3]`; 200; `listingType SALE`, currency `XAF`, the deposit, `advanceRent/securityDeposit/leaseTerm null`.
- `creates a co-brokerage draft`: match 5, rental terms; 200; `counterpartAgentId 30`, `listingId 102`, `listingMandateId 12`, currency `XAF`.
- `falls back to the tenant's currency`: the happy path on match 3 (listing 104, whose listing mandate 14 has a blank `currency_code`) asserts `XAF` from the tenant; the sale (match 2, mandate 13) and co-brokerage (match 5, mandate 12) cases assert an explicit `XAF`.
- `match not found`: match 999 → 404 `MATCH_NOT_FOUND`.
- `match not accepted`: match 7 → 409 `MATCH_NOT_ACCEPTED`.
- `mandate not approved`: match 4 (search 3 PENDING_ASSIGNMENT) → 409 `MANDATE_NOT_APPROVED`.
- `listing not published`: match 6 (listing 105 DRAFT) → 409 `LISTING_NOT_PUBLISHED`.
- `a second open offer is refused`: match 1 (50 DRAFT) → 409 `OFFER_ALREADY_OPEN`; count unchanged.
- `a closed offer never blocks`: match 2 (51 WITHDRAWN) or match 3 (52 CLOSED) → 200.
- `rejects each invalid term set`: one case per validator rule on match 3, each 400 `HTTP_INVALID_PARAMETER` with the field parameter, nothing written.
- `rejects another mandate's document`: match 3 with `documentIds [4]` → 400; nothing written.
- `rejects unknown, duplicate and over-five documents`: `[999]`, `[1, 1]`, `[1,2,3,4,4,2]` (six) → 400.
- `as another agent`: user 12 (agent 30) on match 1 → 403 `OFFER_ACCESS_DENIED`.
- `as an admin`: `asAdmin` on match 1 → 403 `OFFER_ACCESS_DENIED` (an admin reads, never creates).
- `anonymous`: `anonymousUser = true` → 401.
- `another tenant's match is not found`: `overrideTenantId = 2`, `userId = 90`, match 1 → 404 `MATCH_NOT_FOUND`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='CreateOfferEndpointTest,OfferTermsValidatorTest,OfferDocumentsTest'`
Expected: FAIL — the classes and tables do not exist; the app's Flyway cannot start or the endpoint is absent.

- [ ] **Step 3: Write `V33_0` and `V33_1`**

`V33_0__offer.sql`:

```sql
CREATE TABLE T_OFFER(
    id                      BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id               BIGINT NOT NULL DEFAULT 1,

    match_id                BIGINT NOT NULL,
    search_mandate_id       BIGINT NOT NULL,
    listing_id              BIGINT NOT NULL,
    listing_mandate_id      BIGINT NOT NULL,
    agent_id                BIGINT NOT NULL,
    counterpart_agent_id    BIGINT NOT NULL,
    customer_id             BIGINT NOT NULL,

    listing_type            VARCHAR(30) DEFAULT NULL,
    currency_code           VARCHAR(3) NOT NULL DEFAULT '',
    price                   BIGINT NOT NULL DEFAULT -1,
    advance_rent            INT DEFAULT NULL,
    security_deposit        INT DEFAULT NULL,
    lease_term              INT DEFAULT NULL,
    deposit_amount          BIGINT DEFAULT NULL,
    comment                 TEXT DEFAULT NULL,

    status                  VARCHAR(30) DEFAULT NULL,
    terms_hash              CHAR(64) DEFAULT NULL,
    buyer_email             VARCHAR(255) DEFAULT NULL,
    submitted_at            DATETIME DEFAULT NULL,
    buyer_approved_at       DATETIME DEFAULT NULL,
    forwarded_at            DATETIME DEFAULT NULL,
    owner_email             VARCHAR(255) DEFAULT NULL,
    owner_approved_at       DATETIME DEFAULT NULL,
    answered_at             DATETIME DEFAULT NULL,
    answered_by             VARCHAR(30) DEFAULT NULL,
    rejection_reason        VARCHAR(30) DEFAULT NULL,
    rejection_comment       TEXT DEFAULT NULL,
    withdrawn_at            DATETIME DEFAULT NULL,
    expires_at              DATETIME DEFAULT NULL,

    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              DATETIME NOT NULL DEFAULT NOW(),
    modified_at             DATETIME NOT NULL DEFAULT now() ON UPDATE now(),

    INDEX IDX_OFFER_tenant_status (tenant_id, status),
    INDEX IDX_OFFER_match_status (match_id, status),
    INDEX IDX_OFFER_listing_status (listing_id, status),
    INDEX IDX_OFFER_search_mandate (search_mandate_id),
    INDEX IDX_OFFER_listing_mandate (listing_mandate_id),
    INDEX IDX_OFFER_customer (customer_id),

    CONSTRAINT FK_OFFER_match FOREIGN KEY(match_id) REFERENCES T_MATCH(id),
    CONSTRAINT FK_OFFER_search_mandate FOREIGN KEY(search_mandate_id) REFERENCES T_MANDATE(id),
    CONSTRAINT FK_OFFER_listing FOREIGN KEY(listing_id) REFERENCES T_LISTING(id),
    CONSTRAINT FK_OFFER_listing_mandate FOREIGN KEY(listing_mandate_id) REFERENCES T_MANDATE(id),
    CONSTRAINT FK_OFFER_agent FOREIGN KEY(agent_id) REFERENCES T_AGENT(id),
    CONSTRAINT FK_OFFER_counterpart_agent FOREIGN KEY(counterpart_agent_id) REFERENCES T_AGENT(id),
    CONSTRAINT FK_OFFER_customer FOREIGN KEY(customer_id) REFERENCES T_CUSTOMER(id),
    CONSTRAINT FK_OFFER_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
    PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE TABLE T_OFFER_DOCUMENT(
    id                      BIGINT NOT NULL AUTO_INCREMENT,
    offer_id                BIGINT NOT NULL,
    type                    VARCHAR(30) DEFAULT NULL,
    title                   VARCHAR(255) NOT NULL DEFAULT '',
    position                INT NOT NULL DEFAULT 0,

    INDEX IDX_OFFER_DOCUMENT_offer (offer_id, position),
    CONSTRAINT FK_OFFER_DOCUMENT_offer FOREIGN KEY(offer_id) REFERENCES T_OFFER(id) ON DELETE CASCADE,
    PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE TABLE T_OFFER_APPROVAL(
    id                      BIGINT NOT NULL AUTO_INCREMENT,
    offer_id                BIGINT NOT NULL,
    side                    VARCHAR(30) DEFAULT NULL,
    party_id                BIGINT NOT NULL,
    legal_name              VARCHAR(255) NOT NULL DEFAULT '',
    legal_email             VARCHAR(255) NOT NULL DEFAULT '',
    decision                VARCHAR(30) DEFAULT NULL,
    signed_at               DATETIME NOT NULL,
    ip_address              VARCHAR(45) DEFAULT NULL,
    user_agent              VARCHAR(1024) DEFAULT NULL,
    terms_hash              CHAR(64) DEFAULT NULL,
    signature_salt          CHAR(32) DEFAULT NULL,
    signature_hash          CHAR(64) DEFAULT NULL,
    receipt_url             VARCHAR(1000) DEFAULT NULL,
    receipt_hash            CHAR(64) DEFAULT NULL,

    INDEX IDX_OFFER_APPROVAL_offer (offer_id),
    CONSTRAINT FK_OFFER_APPROVAL_offer FOREIGN KEY(offer_id) REFERENCES T_OFFER(id) ON DELETE CASCADE,
    PRIMARY KEY(id)
) ENGINE = InnoDB;
```

`V33_1__mandate-deal-offer.sql`:

```sql
ALTER TABLE T_MANDATE
    ADD COLUMN deal_offer_id BIGINT NULL;
```

In `clean.sql`, before `DELETE FROM T_VISIT;` add `DELETE FROM T_OFFER_APPROVAL; DELETE FROM T_OFFER_DOCUMENT; DELETE FROM T_OFFER;` (children first).

- [ ] **Step 4: Write the entities, converters, repositories and the mandate field**

`OfferEntity` mirrors `VisitEntity`: `@Entity @Table(name = "T_OFFER")`, an `id`, an `@TenantId tenantId: Long? = null` with the "left unset on construction" comment, the scalar fields in the SQL order (`matchId`, `searchMandateId`, `listingId`, `listingMandateId`, `agentId`, `counterpartAgentId`, `customerId`, `listingType`, `currencyCode`, `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `comment`, `status`, `termsHash`, `buyerEmail`, `submittedAt`, `buyerApprovedAt`, `forwardedAt`, `ownerEmail`, `ownerApprovedAt`, `answeredAt`, `answeredBy: OfferAnswerer?`, `rejectionReason: OfferRejectionReason?`, `rejectionComment`, `withdrawnAt`, `expiresAt`, `createdAt = Date()`, `modifiedAt = Date()`), and `@Version version: Long? = null`. Its KDoc: the negotiation record of one match; the ids are snapshotted; terms are frozen at send; `buyerEmail`/`ownerEmail` are never in a DTO.

`OfferDocumentEntity` (`T_OFFER_DOCUMENT`, no `@TenantId`, read through its offer): `id`, `offerId`, `type: DocumentType`, `title`, `position`. `OfferApprovalEntity` (`T_OFFER_APPROVAL`, no `@TenantId`): `id`, `offerId`, `side: OfferAnswerer`, `partyId`, `legalName`, `legalEmail`, `decision: OfferDecision`, `signedAt: Date = Date()`, `ipAddress`, `userAgent`, `termsHash`, `signatureSalt`, `signatureHash`, `receiptUrl`, `receiptHash`.

In `EnumConverters.kt`, add under a `// offer` comment: `OfferAnswererConverter` (default `UNKNOWN`; the entity's nullable `answeredBy` uses the null default?), `OfferDecisionConverter` (`UNKNOWN`), `OfferRejectionReasonConverter` (null), `OfferStatusConverter` (`UNKNOWN`). `OfferAnswerer` is used both non-null (`side`) and nullable (`answeredBy`); use `EnumConverter<OfferAnswerer>(OfferAnswerer::class.java, null)` for the nullable field and a `BUYER`/`UNKNOWN` default for `side`? A single converter's default applies to both; use `OfferAnswerer.UNKNOWN` (a non-null `side` never gets null; the nullable `answeredBy` reads `UNKNOWN` instead of null — the DTO mapper maps `UNKNOWN` to `null`). Cleaner: `OfferAnswererConverter` default `UNKNOWN`, and `OfferMapper` maps `if (answeredBy == OfferAnswerer.UNKNOWN) null else answeredBy`. The `OfferApprovalEntity.side` is never UNKNOWN in practice.

`OfferRepository` extends `CrudRepository<OfferEntity, Long>, JpaSpecificationExecutor<OfferEntity>` with `countByMatchIdAndStatusIn(matchId: Long, statuses: Collection<OfferStatus>): Long` and a `@Lock(PESSIMISTIC_WRITE) @Query("SELECT o FROM OfferEntity o WHERE o.id = :id") findByIdForUpdate(id: Long): OfferEntity?`. `OfferDocumentRepository` has `findByOfferIdOrderByPosition(offerId)` and `deleteByOfferId(offerId)`. `OfferApprovalRepository` has `findByOfferIdOrderBySignedAtAsc(offerId)`.

In `MandateEntity`, after `dealMatchId`: `val dealOfferId: Long? = null`. In `MandateMapper.toMandate`, copy `dealOfferId = entity.dealOfferId`. In `MandateMapperTest`'s `maps the deal...`, set `dealOfferId = 43L` and assert it.

In `ControllerErrorHandler`, import `OfferEntity` and add `OfferEntity::class.java.name -> ErrorCode.OFFER_VERSION_CONFLICT` to the `when`. In `ControllerErrorHandlerTest`, add `OfferEntity::class.java to ErrorCode.OFFER_VERSION_CONFLICT` to the map and import it.

- [ ] **Step 5: Write the terms validator and the document resolver**

`OfferTermsValidator` is an `object` named `offer/server/service/OfferTermsValidator.kt`; `validate(...)` throws `BadRequestException(Error(code = HTTP_INVALID_PARAMETER, parameter = Parameter(name = field, type = PAYLOAD)))` in this order:
1. `price < 1` → `price`.
2. `comment != null && comment.length > 1000` → `comment`.
3. Rental (`listingType != SALE`, so `RENTAL` and `UNKNOWN`): `advanceRent == null || advanceRent !in 0..12` → `advanceRent`; `securityDeposit == null || securityDeposit !in 0..12` → `securityDeposit`; `leaseTerm == null || leaseTerm !in 1..36` → `leaseTerm`; `depositAmount != null` → `depositAmount`.
4. Sale: `advanceRent != null` → `advanceRent`; `securityDeposit != null` → `securityDeposit`; `leaseTerm != null` → `leaseTerm`; `depositAmount != null && (depositAmount < 0 || depositAmount > price)` → `depositAmount`.

`OfferDocuments` is a `@Service` with `MandateDocumentRepository`. `resolve(searchMandateId, ids)`: `ids.size > 5` → 400 on `documentIds`; `ids.distinct().size != ids.size` → 400 on `documentIds`; for each id in order, `dao.findById(id).orElse(null)?.takeIf { it.mandateId == searchMandateId } ?: throw 400 on documentIds`; return `OfferDocumentEntity(offerId = -1, type = doc.type, title = doc.title, position = index + 1)`.

- [ ] **Step 6: Write `OfferAccessService` and `OfferService.create`**

`OfferAccessService` (`offer/server/access/OfferAccessService.kt`) takes `CallerService` and `AgentService`. `ensureCanCreate(match)`: `callerService.findPartyIdOrNull(callerService.getPrincipal())?.let { agentService.findByPartyIdOrNull(it) }?.id == match.agentId`, else 403 `OFFER_ACCESS_DENIED`. `ensureCanManage(offer)`: same against `offer.agentId`. No admin bypass. KDoc says A only, 401 without a token.

`OfferService` (Task 2 constructor: `dao`, `documentDao`, `matchDao`, `tenantService`, `documents: OfferDocuments`, `clock`). `create`:
1. `matchDao.findByIdForUpdate(request.matchId) ?: throw NotFoundException(error = Error(code = ErrorCode.MATCH_NOT_FOUND))`.
2. `match.status != ACCEPTED` → 409 `MATCH_NOT_ACCEPTED`.
3. `match.mandate.status != APPROVED || match.listing.mandate.status != APPROVED` → 409 `MANDATE_NOT_APPROVED`.
4. `match.listing.status != PUBLISHED` → 409 `LISTING_NOT_PUBLISHED`.
5. `dao.countByMatchIdAndStatusIn(match.id!!, OPEN_STATUSES) > 0` → 409 `OFFER_ALREADY_OPEN`.
6. `OfferTermsValidator.validate(...)`; `val snapshots = documents.resolve(match.mandate.id!!, request.documentIds)`.
7. `tenant = tenantService.findById(TenantContext.get()!!)`; `now = Date(clock.millis())`; save `OfferEntity(matchId = ..., searchMandateId = match.mandate.id!!, listingId = match.listing.id!!, listingMandateId = match.listing.mandate.id!!, agentId = match.agentId, counterpartAgentId = match.listing.agent.id!!, customerId = match.mandate.customerId, listingType = match.listing.listingType, currencyCode = match.listing.mandate.currencyCode.ifBlank { tenant.currencyCode }, the terms with `comment?.trim()?.ifBlank { null }`, status = DRAFT, createdAt/modifiedAt = now)`.
8. `documentDao.saveAll(snapshots.map { it.copy(offerId = saved.id!!) })`; return the saved offer.

`findById(id)` throws `NotFoundException(OFFER_NOT_FOUND)`; `findByIdForUpdate(id)` uses the repository's lock and the same 404. `OPEN_STATUSES = setOf(DRAFT, PENDING_BUYER, SUBMITTED, PENDING_OWNER)`.

- [ ] **Step 7: Write the endpoint**

`OfferEndpoints` (`@RestController @RequestMapping("/v1/offers")`) takes `service`, `access`, `matchService`. `@PostMapping fun create(@RequestBody @Valid request: CreateOfferRequest): CreateOfferResponse` loads `matchService.findById(request.matchId)`, `access.ensureCanCreate(match)`, returns `CreateOfferResponse(service.create(request).id!!)`. KDoc: 401 without a token, 404 `MATCH_NOT_FOUND`, 403 `OFFER_ACCESS_DENIED`, then the service's 409s and 400.

- [ ] **Step 8: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='CreateOfferEndpointTest,OfferTermsValidatorTest,OfferDocumentsTest,MandateMapperTest,ControllerErrorHandlerTest'`
Expected: PASS. The endpoint test's stored assertions prove the schema, the tenant fallback, the snapshot and the open-offer gate.

- [ ] **Step 9: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — ktlint, tests and coverage gate (local MySQL required for the endpoint tests).

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V33_0__offer.sql \
  modules/ndopify-server/src/main/resources/db/migration/common/V33_1__mandate-deal-offer.sql \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandler.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapper.kt \
  modules/ndopify-server/src/test/resources/db/test/clean.sql \
  modules/ndopify-server/src/test/resources/db/test/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapperTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandlerTest.kt
git commit -m "feat(server): create an offer draft on an accepted match" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Edit or discard a draft

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`update`, `delete`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`@PutMapping`, `@DeleteMapping`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/UpdateOfferEndpointTest.kt`, `DiscardOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/UpdateOfferEndpoint.sql`, `DiscardOfferEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's `OfferService.findById`, `findByIdForUpdate`, `OfferTermsValidator`, `OfferDocuments`; Task 1's `UpdateOfferRequest`.
- Produces: `PUT /v1/offers/{id}` (204), `DELETE /v1/offers/{id}` (204); `OfferService.update(id, request): OfferEntity`, `delete(id)`.

- [ ] **Step 1: Write the failing tests**

`UpdateOfferEndpointTest` (`@Sql([clean, OfferFixtures, UpdateOfferEndpoint])`) seeds offer 60 DRAFT on match 1 with documents 1/2 (snapshot rows) and an offer 61 PENDING_BUYER on match 2. Cases:
- `replaces a draft`: as user 11, `PUT /v1/offers/60` with `version = 0`, new rental terms, `documentIds [2]`; 204; reload: terms changed, `T_OFFER_DOCUMENT` rows replaced (one row, type `PAY_SLIP`, position 1), `termsHash` still null, `modifiedAt` bumped.
- `a stale version is refused`: `version = 99` → 409 `OFFER_VERSION_CONFLICT`; nothing changed.
- `a sent offer is immutable`: offer 61 → 409 `OFFER_NOT_EDITABLE`.
- `invalid terms`: each validator case → 400, nothing changed.
- `another mandate's document`: `[4]` → 400, the old snapshot intact.
- `as another agent`: user 12 → 403 `OFFER_ACCESS_DENIED`.
- `as an admin`: `asAdmin` → 403.
- `another tenant`: `overrideTenantId = 2`, user 90 → 404.
- `anonymous` → 401.

`DiscardOfferEndpointTest` seeds offer 62 DRAFT with two document rows and offer 63 WITHDRAWN. Cases:
- `deletes a draft and its documents`: `DELETE /v1/offers/62` → 204; `dao.findById(62)` empty; `documentDao.findByOfferIdOrderByPosition(62)` empty.
- `a sent offer cannot be deleted`: 63 → 409 `OFFER_NOT_EDITABLE`; still there.
- `as another agent` → 403; `anonymous` → 401; `another tenant` → 404.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='UpdateOfferEndpointTest,DiscardOfferEndpointTest'`
Expected: FAIL — 405 Method Not Allowed / the service methods are missing.

- [ ] **Step 3: Implement `update` and `delete`**

`update(id, request)` (transactional): `findByIdForUpdate(id)`; `status != DRAFT` → 409 `OFFER_NOT_EDITABLE`; `request.version != null && request.version != offer.version` → 409 `OFFER_VERSION_CONFLICT`; `OfferTermsValidator.validate(offer.listingType, ...)`; `snapshots = documents.resolve(offer.searchMandateId, request.documentIds)`; `documentDao.deleteByOfferId(id)`; save `offer.copy(price = ..., advanceRent = ..., securityDeposit = ..., leaseTerm = ..., depositAmount = ..., comment = request.comment?.trim()?.ifBlank { null }, modifiedAt = now)`; `documentDao.saveAll(snapshots.map { it.copy(offerId = id) })`; return the saved offer. The KDoc lists 404, 403 (endpoint), 409 `OFFER_NOT_EDITABLE` then `OFFER_VERSION_CONFLICT`, 400.

`delete(id)` (transactional): `findByIdForUpdate(id)`; `status != DRAFT` → 409 `OFFER_NOT_EDITABLE`; `dao.delete(offer)` (the FKs cascade the documents/approvals).

- [ ] **Step 4: Add the endpoint mappings**

```kotlin
@PutMapping("/{id}")
fun update(@PathVariable id: Long, @RequestBody @Valid request: UpdateOfferRequest) {
    access.ensureCanManage(service.findById(id))
    service.update(id, request)
}

@DeleteMapping("/{id}")
fun delete(@PathVariable id: Long) {
    access.ensureCanManage(service.findById(id))
    service.delete(id)
}
```

Return 204 with `ResponseEntity.noContent().build()` so the test asserts it. KDoc: 404 `OFFER_NOT_FOUND`, 403 `OFFER_ACCESS_DENIED`, 409 `OFFER_NOT_EDITABLE`/`OFFER_VERSION_CONFLICT`, 400.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='UpdateOfferEndpointTest,DiscardOfferEndpointTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/UpdateOfferEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/DiscardOfferEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/offer/UpdateOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/DiscardOfferEndpoint.sql
git commit -m "feat(server): edit and discard an offer draft" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 4: Send the offer to the buyer

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PartyPortalAccessService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractSignerService.kt` (delegate)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferTermsHasher.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferMailLabels.kt`, `OfferSheetMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/sheet.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`send`), `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/send`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/PartyPortalAccessServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferTermsHasherTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSheetMailetTest.kt`, `OfferSheetTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SendOfferEndpointTest.kt`, `SendOfferFailureEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/SendOfferEndpoint.sql`, `SendOfferFailureEndpoint.sql`

**Interfaces:**
- Consumes: Task 1's DTOs; `CustomerService.findById`, `AgentService.findById`, `ListingService.findById`, `TenantService.findById`, `ListingImageService.cover`, `ImageService`, `MailImages`, `MailService`, `MailBodyResolver`, `MandateConversationService`, `AgentMailContext`, `ApplicationCode.E_SIGNATURE`.
- Produces:
  - `PartyPortalAccessService.grantAccess(partyId: Long, email: String, conflictCode: String): MembershipEntity` (find-or-create the user/membership, 409 with `conflictCode` on a party mismatch, grant `E_SIGNATURE`); `ContractSignerService` passes `CONTRACT_PARTY_MEMBERSHIP_CONFLICT`, the offer `OFFER_PARTY_MEMBERSHIP_CONFLICT`.
  - `OfferTermsHasher.hash(offer: OfferEntity, customerName: String, documents: List<OfferDocumentEntity>): String`.
  - `OfferSheetMailet.send(offer, customer, agent, listing)` and `TEMPLATE = "/mail/offer/sheet.mjml"`.
  - `OfferService.send(id: Long): OfferEntity`; `POST /v1/offers/{id}/send`.

- [ ] **Step 1: Write the failing tests and the fixtures**

`PartyPortalAccessServiceTest`: (a) an existing membership by party gets `E_SIGNATURE` and no user is created; (b) no membership creates the user from the e-mail and the membership as the party, then grants; (c) a membership whose party differs is a `ConflictException` carrying the passed code and no grant.

`OfferTermsHasherTest` pins the exact joined string (below), and asserts a different hash for each changed term (price, advance, deposit, lease, deposit amount, comment, customer name, a document title, a document position) and that the documents are hashed in `position` order.

`OfferSheetMailetTest` (mirror `MatchProposedMailetTest`): stub the tenant, a conversation (`subject`, `messageId`, null `inReplyTo`), a cover; assert the `Email.recipient` is `offer.buyerEmail` with the buyer's display name, the subject is the conversation's, the context carries the property title, the price label/value, the terms, the documents, the comment, `offer_url = https://sign.ndopify.com/offers/10`, and the agent's customer context; assert `recordRoot` for the first message.

`OfferSheetTemplateTest` renders `/mail/offer/sheet.mjml` with a context and asserts: the buyer's name, the property title, the formatted rent and terms, each document title, the comment, the "Le propriétaire sera consulté après votre accord." sentence, and the button to `https://sign.ndopify.com/offers/10`; a context without `offer_url` renders no button.

`SendOfferEndpointTest` (`@Sql([clean, OfferFixtures, SendOfferEndpoint])`, offers 10 (rental, docs 1/2, comment), 11 (sale), 12 (Bob, no email), 13 (Paula, conflict)): (a) `sends`: `POST /v1/offers/10/send` as user 11 → 200; reload: `PENDING_BUYER`, `buyerEmail ray.sponsible@gmail.com`, `termsHash` non-null equal to `OfferTermsHasher.hash(...)`, `submittedAt` set, `buyerApprovedAt/forwardedAt/withdrawnAt` null; the buyer's membership has one `E_SIGNATURE` `T_USER_APPLICATION`; `smtp.waitForIncomingEmail(5000, 1)`; the mail to Ray has the subject conversation, the property, the terms, the documents, the comment and the link. (b) `a sale's sheet`: offer 11 → the sale price and the arrhes, no rental terms. (c) `a missing buyer e-mail`: offer 12 → 409 `OFFER_BUYER_EMAIL_MISSING`, still DRAFT, no mail. (d) `a membership conflict`: offer 13 → 409 `OFFER_PARTY_MEMBERSHIP_CONFLICT`, still DRAFT, no mail, no E_SIGNATURE access. (e) `a sent offer cannot be resent`: an offer 14 `PENDING_BUYER` (add to the SQL) → 409 `OFFER_NOT_EDITABLE`. (f) as another agent → 403; anonymous → 401; another tenant → 404.

`SendOfferFailureEndpointTest` (`@MockitoBean OfferSheetMailet` throwing `MailSendException`): offer 15 DRAFT; `POST /send` → 500; reload: still DRAFT, `buyerEmail`/`termsHash`/`submittedAt` null, the buyer's membership has no `E_SIGNATURE` access, no mail.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='PartyPortalAccessServiceTest,OfferTermsHasherTest,OfferSheetMailetTest,OfferSheetTemplateTest,SendOfferEndpointTest,SendOfferFailureEndpointTest'`
Expected: FAIL — the classes, the template and the endpoint do not exist.

- [ ] **Step 3: Extract `PartyPortalAccessService`**

Move `ContractSignerService`'s private grant logic into `security/server/service/PartyPortalAccessService.kt`:

```kotlin
@Service
class PartyPortalAccessService(
    private val userService: UserService,
    private val membershipService: MembershipService,
    private val partyService: PartyService,
) {
    fun grantAccess(partyId: Long, email: String, conflictCode: String): MembershipEntity {
        val membership = membershipService.findByPartyIdOrNull(partyId)
            ?: membershipService.findOrCreate(
                user = userService.findByEmailOrCreate(email),
                party = partyService.findById(partyId),
            )
        if (membership.party?.id != partyId) {
            throw ConflictException(Error(code = conflictCode, message = "$email is a member as another party"))
        }
        membershipService.grantAccess(membership, ApplicationCode.E_SIGNATURE)
        return membership
    }
}
```

`ContractSignerService` keeps its public `grantAccess(parties)` filter and delegates each party:

```kotlin
partyPortalAccess.grantAccess(party.partyId, party.legalEmail, ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT)
```

The class KDoc stays true (it now says the grant is delegated). Run `mvn test -Dtest=RequestContractSignatureEndpointTest` → PASS, proving the contract flow is unchanged.

- [ ] **Step 4: Implement the terms hash, the labels and the sheet mail**

`OfferTermsHasher` (object) builds one line per field and SHA-256 (lowercase hex via `DigestUtils`), exactly:

```text
listingId
listingType.name
currencyCode
price
advanceRent (empty when null)
securityDeposit (empty when null)
leaseTerm (empty when null)
depositAmount (empty when null)
comment (empty when null)
customerName
{position}|{type.name}|{title}   (one line per document, sorted by position)
```

The test pins `DigestUtils.sha256Hex("101\nRENTAL\nXAF\n150000\n2\n2\n12\n\nBon état\nRay Sponsible\n1|NATIONAL_ID|Carte d'identité\n2|PAY_SLIP|Bulletin de paie")`. The KDoc says the listing's editable copy is not an input and changing the order invalidates every stored hash; #493 compares the posted value to the stored one.

`OfferMailLabels` (internal object): `priceLabel(offer)` = "Loyer" for a rental (`listingType != SALE`) else "Prix"; `price(offer, formatter)` = `MandateMailLabels.price(offer.price, offer.currencyCode, if (rental) PeriodicityType.MONTHLY else null, formatter)`; `advanceRent/securityDeposit/leaseTerm` = `"$n mois"`; `depositAmount` = `formatter.money(...)`.

`OfferSheetMailet` mirrors `MatchProposedMailet`/`VisitRequestedMailet`: tenant, formatter, buyer name (`customer.party.fullName()`), cover (`MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER)`), `offerUrl = tenant.eSignaturePortalUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { "$it/offers/${offer.id}" }`, conversation `mandateConversationService.of(offer.searchMandateId)`, `Email(sender = AgentMailContext.from(agent), recipient = Receipient(email = offer.buyerEmail!!, displayName = buyerName), subject = conversation.subject, messageId/inReplyTo/references, body = mailBodyResolver.resolve(TEMPLATE, context))`, then `recordRoot` when `inReplyTo == null`. The context: `tenant_logo_url`, `tenant_name`, `recipient_name`, `customer_name`, `image_url`, `listing_title` (`listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"`), `price_label`, `price`, `advance_rent`, `security_deposit`, `lease_term`, `deposit_amount`, `comment`, `documents` (`listOf(mapOf("title" to it.title, "type" to MandateDocumentLabels.title(it.type)))`), `offer_url`, plus `AgentMailContext.customer(agent, formatter)`.

`sheet.mjml` follows the existing templates: `mail/fragments/styles.mjml`, the logo/divider, the optional cover, "Bonjour **{{recipient_name}}**", "**{{agent_full_name}}** vous propose l'offre suivante pour **{{listing_title}}** :", a `<ul>` with the price label/value and the non-null terms, the documents (type and title), the comment, the sentence "Le propriétaire sera consulté après votre accord.", the `Voir l'offre` button to `{{offer_url}}` when present, the sign-off and `agent-footer.mjml`. All copy in French.

- [ ] **Step 5: Implement `send`**

`OfferService` gains `partyPortalAccess`, `customerService`, `agentService`, `listingService`, `sheetMailet`, `documentDao` (already). `send(id)` (transactional): `findByIdForUpdate(id)`; `status != DRAFT` → 409 `OFFER_NOT_EDITABLE`; `customer = customerService.findById(offer.customerId)`; `buyerEmail = customer.party.email.trim()`; blank → 409 `OFFER_BUYER_EMAIL_MISSING`; `partyPortalAccess.grantAccess(customer.party.id!!, buyerEmail, ErrorCode.OFFER_PARTY_MEMBERSHIP_CONFLICT)`; `documents = documentDao.findByOfferIdOrderByPosition(id)`; `hash = OfferTermsHasher.hash(offer, customer.party.fullName(), documents)`; `saved = dao.save(offer.copy(status = PENDING_BUYER, buyerEmail = buyerEmail, submittedAt = now, termsHash = hash, modifiedAt = now))`; `sheetMailet.send(saved, customer, agentService.findById(saved.agentId), listingService.findById(saved.listingId))` last; return `saved`. KDoc: 404, 403 (endpoint), 409 `OFFER_NOT_EDITABLE` then `OFFER_BUYER_EMAIL_MISSING` then `OFFER_PARTY_MEMBERSHIP_CONFLICT`; a mail failure propagates (5xx) and rolls the transaction back to the draft.

`OfferEndpoints`: `@PostMapping("/{id}/send") fun send(@PathVariable id: Long) { access.ensureCanManage(service.findById(id)); service.send(id) }`.

- [ ] **Step 6: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='PartyPortalAccessServiceTest,OfferTermsHasherTest,OfferSheetMailetTest,OfferSheetTemplateTest,SendOfferEndpointTest,SendOfferFailureEndpointTest,RequestContractSignatureEndpointTest'`
Expected: PASS. The failure test proves the rollback of the status, the snapshot, the hash and the access.

- [ ] **Step 7: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/PartyPortalAccessService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractSignerService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/resources/mail/offer/sheet.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/PartyPortalAccessServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/SendOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/SendOfferFailureEndpoint.sql
git commit -m "feat(server): send an offer draft to the buyer" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 5: Withdraw, and tell the buyer

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferWithdrawnEvent.kt`, `OfferEventListener.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferWithdrawnMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/withdrawn.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`withdraw`, `sendWithdrawnNotification`), `offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/withdraw`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/WithdrawOfferEndpointTest.kt`, `WithdrawOfferNotificationFailureEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferWithdrawnMailetTest.kt`, `OfferWithdrawnTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListenerTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/WithdrawOfferEndpoint.sql`, `WithdrawOfferNotificationFailureEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's entity/repo; Task 4's `OfferMailLabels`, `MandateConversationService`, `AgentMailContext`; `DefaultKVLogger`, `KVLoggerThreadLocal`, `TenantContext`, `ApplicationEventPublisher`.
- Produces: `OfferWithdrawnEvent(offerId: Long, tenantId: Long)`, `OfferEventListener.onWithdrawn`, `OfferWithdrawnMailet.send(offer, customer, agent, listing)`, `OfferService.withdraw(id)`, `sendWithdrawnNotification(offerId)`, `POST /v1/offers/{id}/withdraw`.

- [ ] **Step 1: Write the failing tests and the fixtures**

`WithdrawOfferEndpointTest` (`@Sql([clean, OfferFixtures, WithdrawOfferEndpoint])`, offers 20 PENDING_BUYER on match 1, 21 DRAFT with two document rows on match 2, 22 ACCEPTED on match 3, 23 SUBMITTED on match 11 (counterpart 30), 24 EXPIRED on match 6, 29 DRAFT tenant 2):
- `deletes a draft`: `POST /v1/offers/21/withdraw` as user 11 → 200; the offer and its document rows are gone; no mail.
- `withdraws a sent offer and tells the buyer`: offer 20 → `WITHDRAWN`, `withdrawnAt` set; `smtp.waitForIncomingEmail(5000, 1)`; the mail to `ray.sponsible@gmail.com` names the property and says the offer was withdrawn.
- `withdraws a submitted offer`: offer 23 → `WITHDRAWN`; the buyer mail.
- `a closed offer is not open`: offer 22 → 409 `OFFER_NOT_OPEN`; still ACCEPTED; no mail.
- `as another agent`: user 12 → 403; `as an admin` → 403; `anonymous` → 401; `another tenant` → 404.
`WithdrawOfferNotificationFailureEndpointTest` (`@MockitoBean OfferWithdrawnMailet` throwing): offer 25 PENDING_BUYER → 200, status `WITHDRAWN`, no 5xx (the after-commit listener logs).
`OfferEventListenerTest`: the listener sets `TenantContext` and the `KVLoggerThreadLocal`, calls the service, and removes both; a failing service is caught.
`OfferWithdrawnMailetTest`/`OfferWithdrawnTemplateTest`: the recipient is `offer.buyerEmail`, the subject the conversation's, the body names the property and the withdrawal, and no link is rendered without `eSignaturePortalUrl`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='WithdrawOfferEndpointTest,WithdrawOfferNotificationFailureEndpointTest,OfferWithdrawnMailetTest,OfferWithdrawnTemplateTest,OfferEventListenerTest'`
Expected: FAIL — the classes, the template and the endpoint do not exist.

- [ ] **Step 3: Implement the event, the listener, the mailet and the withdrawal**

`OfferWithdrawnEvent(offerId, tenantId)` is a data class with a KDoc (ids, not entities).

`OfferService.withdraw(id)` (transactional): `findByIdForUpdate(id)`; if `DRAFT`, `dao.delete(offer)` and return; if `status !in OPEN_STATUSES` → 409 `OFFER_NOT_OPEN`; save `WITHDRAWN`/`withdrawnAt = now`/`modifiedAt`; `eventPublisher.publishEvent(OfferWithdrawnEvent(id, offer.tenantId!!))`. The service gains `eventPublisher` and `withdrawnMailet`.

`OfferService.sendWithdrawnNotification(offerId)` (transactional): load the offer; return unless `status == WITHDRAWN` and `!buyerEmail.isNullOrBlank()`; `withdrawnMailet.send(offer, customerService.findById(offer.customerId), agentService.findById(offer.agentId), listingService.findById(offer.listingId))`.

`OfferEventListener` mirrors `MatchEventListener`: `@Async @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true) fun onWithdrawn(event)` sets `DefaultKVLogger`/`KVLoggerThreadLocal`/`TenantContext`, logs the event and `offer_id`, calls the service, catches exceptions into the logger, and removes the context/logger in `finally`.

`OfferWithdrawnMailet` mirrors `OfferSheetMailet` without the image: tenant, conversation, recipient `offer.buyerEmail`, subject, template `/mail/offer/withdrawn.mjml`, context `listing_title`, `offer_url`, `AgentMailContext.customer(...)`; `recordRoot` on the first message. The template: "Bonjour **{{recipient_name}}**", "**{{agent_full_name}}** a retiré l'offre pour **{{listing_title}}**. Elle n'est plus valable.", the `Voir l'offre` button when `offer_url`, the sign-off/footer.

`OfferEndpoints`: `@PostMapping("/{id}/withdraw") fun withdraw(@PathVariable id: Long) { access.ensureCanManage(service.findById(id)); service.withdraw(id) }`.

- [ ] **Step 4: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='WithdrawOfferEndpointTest,WithdrawOfferNotificationFailureEndpointTest,OfferWithdrawnMailetTest,OfferWithdrawnTemplateTest,OfferEventListenerTest'`
Expected: PASS.

- [ ] **Step 5: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/resources/mail/offer/withdrawn.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/WithdrawOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/WithdrawOfferNotificationFailureEndpoint.sql
git commit -m "feat(server): withdraw an offer and tell the buyer" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 6: Read the offer through the role matrix

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mapper/OfferMapper.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/access/OfferReader.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessService.kt` (`reader`, `ensureCanRead`, the status sets)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`toOffer`, `search`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`GET /{id}`, `GET`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt`, `SearchOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mapper/OfferMapperTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/GetOfferEndpoint.sql`, `SearchOfferEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's entities/repositories; `CallerService`, `AgentService`, `CustomerService`, `MandateService`; Task 1's `Offer`, `OfferSummary`, `SearchOfferRequest`, `SearchOfferResponse`, `GetOfferResponse`.
- Produces:
  - `data class OfferReader(val admin: Boolean, val agentId: Long?, val customerId: Long?)`.
  - `OfferAccessService.reader(): OfferReader`, `ensureCanRead(offer: OfferEntity)`.
  - `OfferMapper.toOffer(entity, customerName, documents, approvals): Offer`, `toSummary(entity, customerName): OfferSummary`.
  - `OfferService.toOffer(offer): Offer`, `search(request, reader): List<OfferSummary>`.
  - `GET /v1/offers/{id}`, `GET /v1/offers`.

- [ ] **Step 1: Write the failing tests and the fixtures**

`GetOfferEndpoint.sql` seeds offers 30–44: 30 (DRAFT), 31 (PENDING_BUYER), 32 (SUBMITTED), 33 (PENDING_OWNER), 34 (ACCEPTED), 35 (REJECTED_BY_BUYER), 36 (REJECTED), 37 (WITHDRAWN), 38 (EXPIRED), 39 (CLOSED), 41 (SUBMITTED on match 11), and 42 (DRAFT on match 12), 43 (PENDING_BUYER on match 13), 44 (REJECTED_BY_BUYER on match 14) — B's second listing, one open offer per match; 40 is tenant 2. It carries two document rows on 30 and two approval rows on 34. `SearchOfferEndpoint.sql` reuses the same rows (the same file content is acceptable; name it for the test).

`GetOfferEndpointTest`:
- `A reads its draft`: user 11, offer 30 → 200; the DTO's `id`, `listingId 101`, `listingType RENTAL`, terms, `customerName "Ray Sponsible"`, two `documents` in position order, `status DRAFT`, `version`; the JSON body does not contain `agentId`, `searchMandateId`, `listingMandateId`, `customerId`, `buyerEmail`, `ray.sponsible@gmail.com`.
- `B reads from SUBMITTED`: user 12, offer 41 (SUBMITTED on its listing 107) → 200 and offer 33 (PENDING_OWNER on its listing 102) → 200; offers 42 (DRAFT on match 12), 43 (PENDING_BUYER on match 13) and 44 (REJECTED_BY_BUYER on match 14) on its listing 107 → 404 `OFFER_NOT_FOUND` (not visible to B yet); offer 30 (A's own inventory, not B's listing) → 403 `OFFER_ACCESS_DENIED`.
- `the buyer reads his own`: user 13 with `application = E_SIGNATURE`, offer 31 → 200; on 30 (DRAFT) → 404 `OFFER_NOT_FOUND`; the buyer's contact and the listing's mandate are absent.
- `the owner reads from PENDING_OWNER`: user 15 with `application = E_SIGNATURE`, offer 33 (listing 102, mandate 12, customer 11) → 200; on 41 (SUBMITTED on its listing 107) → 404 `OFFER_NOT_FOUND`.
- `an admin reads everything`: `asAdmin`, offer 30 and 33 → 200.
- `another agent`: user 17 (no role) → 403; `anonymous` → 401.
- `another tenant's offer is not found`: offer 40 → 404 `OFFER_NOT_FOUND`.
- `an accepted offer carries its approvals`: offer 34 → 200; `approvals` has the two sides, names, decisions, dates and hashes, and each `receiptUrl` is null (none generated yet); no IP/user agent in the body.

`SearchOfferEndpointTest`:
- `A's search`: `GET /v1/offers?match-id=1` → 30 and 36, newest first (36 then 30) — the DRAFT and the REJECTED, no other match.
- `B's search`: `?listing-id=102` as user 12 → 33 (PENDING_OWNER) and 39 (CLOSED), never the SUBMITTED offer on its other listing? It is a different listing; assert `?listing-id=107` returns 41.
- `the buyer's search`: no filter as user 13/E_SIGNATURE → every customer-10 offer except the DRAFT ones (30, 42); `?match-id=1` → 36 only.
- `the owner's search`: `?listing-id=102` as user 15/E_SIGNATURE → 33 and 39; no 41 (SUBMITTED).
- `an admin's search`: no filter → all tenant-1 offers; offer 40 never.
- `an agent asking for another's match`: user 12 with `?match-id=1` → an empty list (the DAO matrix), not another agent's rows.
- `another tenant's offers`: `overrideTenantId = 2`, user 90 → only tenant-2 offers (or empty), never tenant 1's.
- `newest first and the limit`: the order by id desc; `limit=1` returns the first.

`OfferAccessServiceTest`: unit tests for `ensureCanCreate` (A yes, B no, admin no), `ensureCanManage` (A yes, B no, admin no), and `ensureCanRead` over the matrix (A all; B only `B_READ_STATUSES` and 404 outside it; the buyer only `BUYER_READ_STATUSES` and 404 on `DRAFT`; the owner only `OWNER_READ_STATUSES` and 404 before `PENDING_OWNER`; admin all; a party with neither agent nor customer → 403). Mock `CallerService`, `AgentService`, `CustomerService`, `MandateService`.

`OfferMapperTest`: maps every `Offer` field from an entity, documents and approvals, including each approval's `receiptUrl` (null in the fixture, and a set one is copied through), the summary, the new `submittedAt`/`forwardedAt`/`withdrawnAt` (a set date copied through, a null left null), the summary's `submittedAt`/`buyerApprovedAt`/`forwardedAt`; `answeredBy = UNKNOWN` becomes null; no field outside the DTO.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='GetOfferEndpointTest,SearchOfferEndpointTest,OfferAccessServiceTest,OfferMapperTest'`
Expected: FAIL — the mapper, the reader and the endpoints do not exist.

- [ ] **Step 3: Implement the reader and the access matrix**

`OfferReader(admin, agentId, customerId)`.

`OfferAccessService` gains `CustomerService` and `MandateService`. The status sets (one place, used by `ensureCanRead` and the service's Specification):

```kotlin
val BUYER_READ_STATUSES = OfferStatus.values().toSet() - OfferStatus.DRAFT
val B_READ_STATUSES = setOf(
    OfferStatus.SUBMITTED, OfferStatus.PENDING_OWNER, OfferStatus.ACCEPTED,
    OfferStatus.REJECTED, OfferStatus.WITHDRAWN, OfferStatus.EXPIRED, OfferStatus.CLOSED,
)
val OWNER_READ_STATUSES = setOf(
    OfferStatus.PENDING_OWNER, OfferStatus.ACCEPTED, OfferStatus.REJECTED,
    OfferStatus.WITHDRAWN, OfferStatus.EXPIRED, OfferStatus.CLOSED,
)
```

`reader()`: `principal = callerService.getPrincipal()`; admin → `OfferReader(true, null, null)`; `partyId = findPartyIdOrNull(principal) ?: throw 403`; `agentId = agentService.findByPartyIdOrNull(partyId)?.id`; `customerId = customerService.findByPartyIdOrNull(partyId)?.id`; neither → 403; return. `ensureCanRead(offer)` uses the reader and the offer:
- admin → return;
- `agentId == offer.agentId` → return (A all states);
- track `onDeal = false`: `agentId == offer.counterpartAgentId` sets it and returns when `status in B_READ_STATUSES`; `customerId == offer.customerId` sets it and returns when `status in BUYER_READ_STATUSES`; `customerId != null && customerId == mandateService.findById(offer.listingMandateId).customerId` sets it and returns when `status in OWNER_READ_STATUSES`;
- `onDeal` → 404 `OFFER_NOT_FOUND` (the offer is not visible to this role yet, so it does not exist for it);
- else → 403 `OFFER_ACCESS_DENIED`.

The KDoc states the two refusals: 404 for an on-the-deal caller whose state is not yet visible (a buyer on a `DRAFT`, B before `SUBMITTED`, the owner before `PENDING_OWNER`), 403 for a caller who is not on the deal at all. `ensureCanCreate`/`ensureCanManage` still answer 403 only (A acts; an admin does not).

- [ ] **Step 4: Implement the mapper and the reads**

`OfferMapper` (`@Component`): `toOffer` copies every `Offer` field (`submittedAt`, `forwardedAt` and `withdrawnAt` included; map `answeredBy == UNKNOWN` to null), `documents = documents.sortedBy { it.position }.map(::toDocument)`, `approvals = approvals.sortedBy { it.signedAt }.map(::toApproval)`; `toApproval` copies `side`, `legalName`, `decision`, `signedAt`, `signatureHash` and `receiptUrl` (null until #496 generates the copy); `toSummary` copies the summary fields (`submittedAt`, `buyerApprovedAt` and `forwardedAt` included). No extra field.

`OfferService` gains `approvalDao`, `mapper`. `toOffer(offer)`: `customer = customerService.findById(offer.customerId)`; `mapper.toOffer(offer, customer.party.fullName(), documentDao.findByOfferIdOrderByPosition(offer.id!!), approvalDao.findByOfferIdOrderBySignedAtAsc(offer.id!!))`. `search(request, reader)`: build a `Specification<OfferEntity>`:
- if not `reader.admin`: `cb.or(...)` over the role predicates:
  - `reader.agentId != null`: `cb.or(cb.equal(root.get<Long>("agentId"), agentId), cb.and(cb.equal(root.get<Long>("counterpartAgentId"), agentId), root.get<OfferStatus>("status").in(B_READ_STATUSES)))`.
  - `reader.customerId != null`: the buyer predicate `cb.and(cb.equal(root.get<Long>("customerId"), customerId), root.get<OfferStatus>("status").in(BUYER_READ_STATUSES))`, and the owner predicate `cb.and(root.get<Long>("listingMandateId").`in`(the listing mandate ids of the customer), root.get<OfferStatus>("status").in(OWNER_READ_STATUSES))`. The listing mandate ids: `mandateService` has no `findByCustomerId`; use a JPQL subquery in the Specification: `val sub = query.subquery(Long::class.java); val m = sub.from(MandateEntity::class.java); sub.select(m.get("id")).where(cb.equal(m.get("customerId"), customerId)); cb.in(root.get<Long>("listingMandateId")).value(sub)`. (The `MandateEntity` is tenant-filtered too.)
- add the `matchIds`, `listingIds` and `statuses` filters when non-empty.
- `dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, Sort.by(Sort.Order.desc("id"))))`.
- map: load each distinct `customerId` once (`associateWith { customerService.findById(it).party.fullName() }`) and `mapper.toSummary(offer, names[offer.customerId] ?: "")`.
KDoc: the matrix, newest first, 403 when the caller is neither an agent nor a customer.

`OfferEndpoints`: `@GetMapping("/{id:\\d+}") fun get(@PathVariable id: Long): GetOfferResponse { val offer = service.findById(id); access.ensureCanRead(offer); return GetOfferResponse(service.toOffer(offer)) }`; `@GetMapping fun search(@ModelAttribute request: SearchOfferRequest): SearchOfferResponse { val reader = access.reader(); return SearchOfferResponse(service.search(request.copy(limit = OffsetLimitPageRequest.limit(request.limit)), reader)) }`.

- [ ] **Step 5: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='GetOfferEndpointTest,SearchOfferEndpointTest,OfferAccessServiceTest,OfferMapperTest'`
Expected: PASS, every role/status and the tenant filter.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/GetOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/SearchOfferEndpoint.sql
git commit -m "feat(server): read offers through the role matrix" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 7: Document the offer domain

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the domains list: a new `offer` bullet)
- Modify: `modules/ndopify-dto/CLAUDE.md` (the package list: `offer`)

**Interfaces:**
- Consumes: the behaviour of Tasks 1–6.
- Produces: the module instructions describe the offer domain, its schema, endpoints, access matrix, terms/documents, send/withdraw, terms hash and the one DTO release.

- [ ] **Step 1: Write the `offer` bullet**

After the `match` or `visit` bullet, add a `- **offer** — ...` bullet that states:
- `T_OFFER` (`V33_0`), `T_OFFER_DOCUMENT`, `T_OFFER_APPROVAL`, `T_MANDATE.deal_offer_id` (`V33_1`); `@TenantId` on the offer, `@Version` on the offer; the child tables have no tenant key and are read through their offer.
- The endpoints and who may call them: `POST /v1/offers` (A), `PUT`/`DELETE` a `DRAFT` (A), `POST /{id}/send` (A: grant the buyer's `e-signature` access, snapshot `buyerEmail`, `DRAFT → PENDING_BUYER`, synchronous sheet mail; a failure rolls back and answers 5xx), `POST /{id}/withdraw` (A: a `DRAFT` is deleted; an open sent offer becomes `WITHDRAWN` and the buyer is e-mailed after commit), `GET /{id}` and `GET /v1/offers` (the matrix). #493 adds the buyer/owner answers and the close; #494 the page.
- The terms validator (rental/sale/UNKNOWN, ranges, price > 0), the document snapshot (search mandate, max 5, ordered, no path in the DTO), the match lock and the open-offer set (`DRAFT`, `PENDING_BUYER`, `SUBMITTED`, `PENDING_OWNER`), the read sets (`B` from `SUBMITTED`; the buyer all but `DRAFT`; the owner from `PENDING_OWNER`; an admin reads, never acts).
- `OfferTermsHasher`'s inputs and that the send stores the hash; #493 compares the posted value.
- `PartyPortalAccessService` is the extracted `ContractSignerService` grant; the contract flow is unchanged.
- The DTO release: the whole `offer.dto`, `Mandate.dealOfferId` and the `OFFER_*` codes, one release for the epic.

- [ ] **Step 2: Check the paragraphs against the code**

Run: `cd modules/ndopify-server && grep -n "offer" -A40 CLAUDE.md | head -80` and `cd modules/ndopify-dto && grep -n "offer" CLAUDE.md`
Expected: every class, table, endpoint, status set and config the text names exists in the diff; the DTO list names `offer`.

- [ ] **Step 3: Run both modules' verification**

Run: `cd modules/ndopify-dto && mvn install` → `BUILD SUCCESS`.
Run: `cd modules/ndopify-server && mvn verify` → PASS.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-dto/CLAUDE.md
git commit -m "docs(server): document the offer domain" -m "Refs #485" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

## Self-review

- **Spec coverage:** AC-1..AC-12 each map to a task and a test in the table above; the DTO release (Task 1), the create checks and lock (Task 2), the draft verbs (Task 3), the send/grant/mail/hash (Task 4), the withdraw notice (Task 5), the matrix and DTO surface (Task 6), the docs (Task 7). The #493/#494/#496 work is out of scope and the plan does not build it.
- **Type consistency:** `OfferEntity`'s field names are used unchanged in `OfferTermsHasher`, `OfferMapper`, the fixtures and the tests; `OfferDocuments.resolve` returns entities with `offerId = -1` and the service copies the saved id; `OfferReader` is the one type the access service and the search share.
- **Review Focus:** each of the nine conditions has a task whose tests pin it; the concurrency lock is the one condition only a review can prove, and Task 2's code step fixes its order.
- **Proportion:** the body is the database contract, the lifecycle rules and the tests; no production method body is transcribed beyond the algorithm the tests cannot determine (the hash line order).
