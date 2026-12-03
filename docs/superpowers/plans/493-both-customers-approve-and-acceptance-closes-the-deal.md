# Server: both customers approve, and acceptance closes the deal — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The buyer approves or declines an offer on the e-signature rail; the listing's agent forwards it to the owner, who approves (closing both mandates, the listing and the competing offers; the module's existing listener cancels the open visits) or declines; the offer expires after its deadline, and a mandate ending closes every offer still open on it.

**Architecture:** This story builds entirely on #485's merged plan: the `offer` tables (`V33_0`), `T_MANDATE.deal_offer_id` (`V33_1`), the released `com.wutsi.ndopify.offer.dto` package, `OfferEntity`/`OfferRepository`/`OfferService`/`OfferEndpoints`/`OfferAccessService`, `PartyPortalAccessService`, `OfferTermsHasher`, `OfferSheetMailet`, `OfferEventListener` and the `OFFER_*` codes already exist. `ndopify-server` gains the answer transitions (`buyerApprove`, `buyerDecline`, `forward`, `decline`, `ownerApprove`, `ownerDecline`), the approval-evidence hasher and rows, the answer mails and B's notification, `MandateService.closeDealStrict` + `MatchService.closeOnDeal`, the `CLOSED` sweep on `MandateClosedEvent`, and `OfferJobs.expire`. No DTO, no migration, no page.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring Data JPA, Flyway on MySQL 8, Spring events (`@Async`, `@TransactionalEventListener`), MJML (`jcputney`) + Mustache, the platform `MailService`, the Telegram bot pipeline, `kotlin.test`, Mockito-Kotlin, GreenMail. Run from `modules/ndopify-server`.

**Spec:** story [#493](https://github.com/wutsi/ndopify-mono/issues/493) — the enriched body is the design artifact (AC-1..AC-12 and the grooming record). The offer-management design of 2026-12-02 lives on the epic branch `feat/484-npc-offer-prototype`, not on the default branch; this plan restates every decision #493 needs. The baseline shapes are in `docs/superpowers/plans/485-server-the-offer-from-draft-to-the-buyer-s-approval.md`.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 buyer approves/declines, the approval row, B's notification | Task 3: `BuyerApproveOfferEndpointTest`, `BuyerDeclineOfferEndpointTest`, `OfferSubmittedMailetTest`, `OfferSubmittedBotletTest`, `OfferSubmittedNotifierTest`, `OfferEventListenerTest` |
| AC-2 forward, the owner grant, the snapshot, the deadline, the sheet mail, the 409s and the rollback | Task 4: `ForwardOfferEndpointTest`, `ForwardOfferFailureEndpointTest`, `OfferOwnerSheetMailetTest`, `OfferOwnerSheetTemplateTest` |
| AC-3 owner approves and the deal closes, the competing offers closed, the 409s | Task 6: `OwnerApproveOfferEndpointTest`, `OwnerApproveConcurrencyEndpointTest` |
| AC-4 owner declines, buyer declines, B relays | Task 7: `OwnerDeclineOfferEndpointTest`, `RelayOfferDeclineEndpointTest`; Task 3's `BuyerDeclineOfferEndpointTest` |
| AC-5 the hourly expiry and the clock | Task 9: `OfferJobsTest`, `ExpireOffersJobTest`; Task 6/7's `OFFER_EXPIRED` cases |
| AC-6 the shared grant | #485's `PartyPortalAccessServiceTest`; Task 4's `an existing member gets the access once` |
| AC-7 access | #485's `GetOfferEndpointTest`/`SearchOfferEndpointTest`; Task 2's `OfferAccessServiceTest`; every endpoint task's 403/401 cases |
| AC-8 the outcome mails | Task 8: `OfferAnsweredMailetTest`, `OfferAnsweredTemplateTest`, `OfferAnsweredFailureEndpointTest` |
| AC-9 locks and races | Task 6: `OwnerApproveConcurrencyEndpointTest`; Task 1's `MandateServiceCloseDealTest` lock-order case |
| AC-10 the sweep | Task 5: `OfferMandateEventListenerTest`, `OfferSweepEndpointTest`; Task 6's competing-offer cases |
| AC-11 only closure path, `dealOfferId` | Task 1: `MandateServiceCloseDealTest`, `MatchServiceTest`; Task 10's docs |
| AC-12 the electronic-signature evidence | Task 2: `OfferApprovalHasherTest`; Task 3/6/7's stored-row assertions |

## Global Constraints

- **Builds on #485, merged first.** Do not create `V33_0`/`V33_1`, the `offer.dto` package, `Mandate.dealOfferId`, the `offer` entities/repositories or #485's `OfferService`/`OfferEndpoints`/`OfferAccessService` from scratch. If the branch does not have them, stop: #485 has not merged. No migration and no `ndopify-dto` change: `Shared code: none`.
- **Modules:** `ndopify-server` only. No `ndopify-dto`, `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature` or `ndopify-web-core` change. The owner's page is #494, B's page #487, the buyer's block #488.
- **API-1, API-2, API-4, API-6:** the six answer routes are additive; the error codes keep their meaning and the check order is the one documented in each service KDoc; every transition is guarded by its source status; no entity, agent id, mandate id, e-mail, IP or user agent reaches a response.
- **DATA-1, DATA-2, DATA-3, DATA-4, DATA-9:** no migration in this story; `T_OFFER_APPROVAL` is #485's schema; the expiry and sweep reads are bounded and indexed by #485's `T_OFFER` indexes.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-6, AUTH-7:** every answer route needs a token; the buyer and owner act only through an `E_SIGNATURE` token whose party is theirs; B only its own listing's offers; an admin reads, never acts; each route has its 401/403 test, and a caller outside the deal gets 403 `OFFER_ACCESS_DENIED` (a read outside the visible state stays #485's 404).
- **TRUST-1, TRUST-2, TRUST-3, TRUST-4:** the party comes from the verified token through `CallerService`; no request field names an actor; the tenant comes from the JWT.
- **TEN-1, TEN-2, TEN-3, TEN-6:** `T_OFFER` stays `@TenantId`-filtered; the job sets `TenantContext` per tenant and removes it; the listener runs in the closing transaction's context; the fixtures prove a second tenant.
- **SEC-1, SEC-4, SEC-5:** validate `reason`, `comment`, `termsHash`, `consent`, `ipAddress`, `userAgent`; no e-mail, IP, user agent, terms hash or token in a log or an error message; error responses carry a code only.
- **PRIV-1, PRIV-2, PRIV-4, PRIV-13:** the approval evidence is the documented purpose (who agreed to what, when, from where); the IP/user agent/name/address are stored only in `T_OFFER_APPROVAL`, never in a DTO, a page, a log, a mail subject or the other side's response; the snapshotted `buyerEmail`/`ownerEmail` are delivery addresses, never returned.
- **SOC-1, SOC-2, SOC-4:** the endpoints map HTTP and run the access check; the service owns the state, the locks and the close; the pure rules (`OfferApprovalHasher`, the labels) are their own classes; the mails and Telegram messages live in `mail/` and `bot/`, the jobs in `job/`.
- **DRY-1, DRY-4, DRY-5:** one `OfferAccessService` matrix, one `OfferApprovalHasher`, one set of rejection labels, one `closeDealStrict`; the DTO is consumed from #485's release, never copied.
- **KISS-1, KISS-5:** mirror `visit` (`OfferJobs` ↔ `VisitJobs`, `OfferMandateEventListener` ↔ `VisitMandateEventListener`, `OfferSubmittedNotifier` ↔ `VisitRequestedNotifier`, `OfferAnsweredMailet` ↔ `MatchAnsweredMailet`); no new abstraction beyond the named ones.
- **YAGNI-1, YAGNI-2:** only the #493 transitions, mails and job; no receipt/PDF (#496), no page, no counter-offer, no resend, no admin action.
- **TDD-1, TDD-2, TDD-3, TDD-4:** each task's test is written and seen failing first; endpoint tests drive HTTP and assert the stored rows and the received e-mails; pure rules get unit tests; `kotlin.test` and mockito-kotlin only.
- **OPS-7, OPS-9, OPS-10, OPS-12, OPS-18, OPS-19:** the expiry is idempotent and bounded (oldest first, 100 per run, one save per offer); the job loops the active tenants with `TenantContext`; the two keys have documented defaults; an outcome mail failure is logged, never fails its transition; the send/forward mails are synchronous because they are the act (a failure rolls back and answers 5xx).
- **DOC-2, DOC-3:** each new service method's KDoc lists its error codes in check order, the lock order and why the mail is or is not in the transaction; `modules/ndopify-server/CLAUDE.md` changes in Task 10.
- **BIND-1:** use the existing `MandateService`/`MatchService`/`PartyPortalAccessService`/`MailService`/`AgentTelegramService`/`ControllerErrorHandler`; do not invent a new mail, Telegram or locking mechanism.
- **Deprecated close (out of scope):** `MatchService.close`, `MandateService.close` and their routes stay as they are until #495; this story adds no call to them and #486/#487 remove their actions from the pages. Only the offer path writes `dealOfferId`.
- **Lock order (module rule):** the answer transition locks the offer, then the mandates in ascending id order, then the competing offers through the sweep. A write that locks a mandate and its contract locks the contract first; this story never touches a contract.

## Review Focus

- **An owner approval that closes one side and not the other.** `closeDealStrict` locks both mandates, requires both `APPROVED`, and writes both or neither; a 409 rolls the accepted offer back and leaves it `PENDING_OWNER`. Task 6's `OwnerApproveOfferEndpointTest` asserts the 409 cases write nothing and the 200 writes both sides with the same price, `dealMatchId` and `dealOfferId`.
- **The accepted offer swept away, or a competing offer left open.** The owner's approval saves the offer `ACCEPTED` **before** `closeOnDeal`, so the sweep's open-status query cannot touch it; the sweep closes the other open offers of the search and of the listing. Task 6's two competing-offer cases and Task 5's sweep test pin both halves.
- **Evidence that does not match what the customer saw.** The service compares the posted `termsHash` with the offer's stored one and refuses a missing consent before any write; the approval row keeps the exact sign-in time (to the second), the IP, the user agent and the salted hash. `OfferApprovalHasherTest` pins the joined string, so #496 can recompute it.
- **A buyer or owner acting on another's offer, an admin acting, B reading too early.** `OfferAccessService` checks the `E_SIGNATURE` application and the party, and B's agent id; every endpoint task has each refusal. The read matrix stays #485's DAO predicates.
- **A forward whose grant or mail fails, leaving the offer `PENDING_OWNER` with no owner access.** The grant, the snapshot, the status and the synchronous sheet mail are one transaction: a mail failure rolls all of it back to `SUBMITTED` and answers 5xx. Task 4's `ForwardOfferFailureEndpointTest`.
- **An expiry job that runs twice, skips a tenant, or expires a just-answered offer.** The job loops the active tenants with `TenantContext`; `expireDue` takes the 100 oldest `PENDING_OWNER` offers with `expiresAt < now` and saves each in its own transaction, an optimistic conflict skipping it; an answer past the deadline is `OFFER_EXPIRED` before the job. Task 9's two tests and Task 6/7's expiry cases.
- **Two owner approvals on one listing both succeeding, or one deadlocking as a 500.** The lock order is offer → mandates → competing offers; `ControllerErrorHandler` maps a lock not acquired to 409 `HTTP_VERSION_CONFLICT`. `OwnerApproveConcurrencyEndpointTest` posts both and asserts exactly one 200 and one 409, the loser not `PENDING_OWNER`, and one accepted deal.
- **Personal data leaving its store.** No IP, user agent, e-mail, name or hash in a log, an error, a subject, a Telegram text or the other side's DTO; the mails name the buyer deliberately (PRIV-13, recorded by the design), never his contact details. Task 3/4/8's mailet and botlet tests assert the context and the absence of the forbidden fields.
- **The sweep failing the close, or silently skipping a row.** The listener is synchronous and does not catch: a failure fails the close (no closed mandate with a live offer). `OfferMandateEventListenerTest` asserts the exception propagates and the service is called in the closing tenant.

---

### Task 1: The strict close and the system close

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` (`closeDealStrict`, after `closeDeal`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` (`closeOnDeal`, after `close`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceCloseDealTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt`

**Interfaces:**
- Consumes: #485's `MandateEntity.dealOfferId`, `Mandate.dealOfferId`, `MandateRepository.findByIdForUpdate`, `MandateClosedEvent`, `MatchEntity.mandate`/`listing`, `ListingStatus.PUBLISHED`, `MatchStatus.ACCEPTED`.
- Produces:
  - `MandateService.closeDealStrict(searchMandateId: Long, counterpartMandateId: Long, matchId: Long, finalPrice: Money, offerId: Long): List<MandateEntity>`
  - `MatchService.closeOnDeal(matchId: Long, offerId: Long, finalPrice: Money): List<MandateEntity>`

- [ ] **Step 1: Write the failing tests**

In `MandateServiceCloseDealTest`, add:
- `strict close locks the mandates in ascending id order`: both `APPROVED`; assert `findByIdForUpdate(1)` then `(6)`, both saved `CLOSED`, `finalPrice`, `dealMatchId = 100`, `dealOfferId = 43`, `dealOutside = false`, and two `MandateClosedEvent`s.
- `strict close refuses an ended side`: mandate 1 `CLOSED`, 6 `APPROVED` → `ConflictException` `MANDATE_ALREADY_CLOSED`, no save, no event.
- `strict close refuses a side not approved`: mandate 1 `CANCELLED` → `MANDATE_ALREADY_CLOSED`; mandate 1 `PENDING_APPROVAL` → `MANDATE_NOT_APPROVED`, nothing written.
- `strict close needs both ids`: an unknown id → `NotFoundException(MANDATE_NOT_FOUND)` from the repository lookup.

In `MatchServiceTest`, make `mandateService` a field (`private val mandateService = mock<MandateService>()`) and add:
- `closeOnDeal closes both sides of an accepted published match`: match `ACCEPTED` with mandates 1/6 and listing `PUBLISHED`; stub `closeDealStrict(1, 6, 100, Money(140000, "XAF"), 43)`; assert it is called and its result returned.
- `closeOnDeal refuses a match not accepted` → `MATCH_NOT_ACCEPTED`, no call.
- `closeOnDeal refuses an unpublished listing` → `LISTING_NOT_PUBLISHED`, no call.
- `closeOnDeal refuses an unknown match` → `MATCH_NOT_FOUND`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MandateServiceCloseDealTest,MatchServiceTest'`
Expected: FAIL — `closeDealStrict` and `closeOnDeal` do not exist.

- [ ] **Step 3: Implement `closeDealStrict`**

In `MandateService`, next to `closeDeal`:

```kotlin
/**
 * Closes both sides of a deal on an accepted offer: all-or-nothing, unlike [closeDeal]. Locks both mandates in
 * ascending id order, then requires both APPROVED — a side already CLOSED/CANCELLED is 409 MANDATE_ALREADY_CLOSED,
 * a live side not APPROVED 409 MANDATE_NOT_APPROVED. Both become CLOSED with [finalPrice], the same [matchId] and
 * [offerId] (`dealOfferId`), no side closed alone; each publishes MandateClosedEvent. Internal: no endpoint, no agent
 * check.
 */
@Transactional
fun closeDealStrict(
    searchMandateId: Long,
    counterpartMandateId: Long,
    matchId: Long,
    finalPrice: Money,
    offerId: Long,
): List<MandateEntity> {
    val ids = listOf(searchMandateId, counterpartMandateId).distinct().sorted()
    val entities = ids.map { id ->
        dao.findByIdForUpdate(id) ?: throw NotFoundException(Error(ErrorCode.MANDATE_NOT_FOUND))
    }
    if (entities.any { it.status == MandateStatus.CLOSED || it.status == MandateStatus.CANCELLED }) {
        throw ConflictException(Error(ErrorCode.MANDATE_ALREADY_CLOSED))
    }
    if (entities.any { it.status != MandateStatus.APPROVED }) {
        throw ConflictException(Error(ErrorCode.MANDATE_NOT_APPROVED))
    }
    val now = Date(clock.millis())
    return entities.map { mandate ->
        dao.save(
            mandate.copy(
                status = MandateStatus.CLOSED,
                finalPrice = finalPrice.amount,
                dealMatchId = matchId,
                dealOfferId = offerId,
                dealOutside = false,
                closedAt = now,
                age = age(mandate.approvedAt ?: mandate.createdAt, now),
                modifiedAt = now,
            )
        ).also { closed ->
            eventPublisher.publishEvent(
                MandateClosedEvent(mandateId = closed.id!!, tenantId = TenantContext.get()!!)
            )
        }
    }
}
```

**Interfaces:** `closeDealStrict` returns the saved rows in ascending id order; both ids are distinct in every offer (search ≠ listing), the `.distinct()` keeps the lock order safe if a legacy row repeats one.

- [ ] **Step 4: Implement `MatchService.closeOnDeal`**

```kotlin
/**
 * Closes the deal of an ACCEPTED match on its offer, as the system: 404 MATCH_NOT_FOUND, 409 MATCH_NOT_ACCEPTED,
 * 409 LISTING_NOT_PUBLISHED, then MandateService.closeDealStrict's 409s. No agent check: the offer's owner approval
 * is the act, and [closeDealStrict] re-reads both sides under their locks.
 */
fun closeOnDeal(matchId: Long, offerId: Long, finalPrice: Money): List<MandateEntity> {
    val match = findById(matchId)
    if (match.status != MatchStatus.ACCEPTED) {
        throw ConflictException(Error(ErrorCode.MATCH_NOT_ACCEPTED))
    }
    if (match.listing.status != ListingStatus.PUBLISHED) {
        throw ConflictException(Error(ErrorCode.LISTING_NOT_PUBLISHED))
    }
    return mandateService.closeDealStrict(
        searchMandateId = match.mandate.id!!,
        counterpartMandateId = match.listing.mandate.id!!,
        matchId = matchId,
        finalPrice = finalPrice,
        offerId = offerId,
    )
}
```

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='MandateServiceCloseDealTest,MatchServiceTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — ktlint, tests and coverage gate (local MySQL required).

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceCloseDealTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt
git commit -m "feat(server): close both sides of a deal on an offer" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 2: The answerer's evidence and access

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferApprovalHasher.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessService.kt` (the four answer checks)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferApprovalHasherTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessServiceTest.kt` (extend #485's)

**Interfaces:**
- Consumes: #485's `OfferEntity`, `OfferApprovalEntity`, `OfferAccessService.reader()`, `CallerService`, `AgentService`, `CustomerService`, `MandateService`; `ApplicationCode.E_SIGNATURE`; `JwtPrincipal.getApplication()`.
- Produces:
  - `OfferApprovalHasher.newSalt(): String`
  - `OfferApprovalHasher.signatureHash(approval: OfferApprovalEntity): String`
  - `OfferAccessService.ensureCanAnswerAsBuyer(offer: OfferEntity)`
  - `OfferAccessService.ensureCanAnswerAsOwner(offer: OfferEntity)`
  - `OfferAccessService.ensureCanForward(offer: OfferEntity)`
  - `OfferAccessService.ensureCanRelay(offer: OfferEntity)`

- [ ] **Step 1: Write the failing tests**

`OfferApprovalHasherTest`:
- `the hash covers the stored row in a fixed order`: build `OfferApprovalEntity(offerId = 70, side = BUYER, partyId = 100, legalName = "Ray Sponsible", legalEmail = "ray.sponsible@gmail.com", decision = ACCEPTED, signedAt = Date(1_800_000_000_000), ipAddress = "41.202.219.10", userAgent = "Mozilla/5.0", termsHash = "a".repeat(64), signatureSalt = "b".repeat(32))`; assert `signatureHash(row)` equals `DigestUtils.sha256Hex("bbbb…\n70\naaaa…\nBUYER\n100\nRay Sponsible\nray.sponsible@gmail.com\nACCEPTED\n1800000000000\n41.202.219.10\nMozilla/5.0")` (the test builds the joined string in its own literal).
- `each input changes the hash`: one case per field (side, party, name, address, decision, time, IP, user agent, terms hash, salt, offer id).
- `a null ip and user agent hash as empty lines`: assert the same hash as an approval with `ipAddress = null`, `userAgent = null` and the corresponding empty lines.
- `salts differ`: two `newSalt()` calls are 32 lowercase hex characters and differ.

`OfferAccessServiceTest`, with `CallerService`/`AgentService`/`CustomerService`/`MandateService` mocked:
- `buyer answers its own offer`: `application = E_SIGNATURE`, party 100 on offer `customerId = 10` whose customer's party is 100 → returns.
- `another party cannot answer as the buyer`: party 200 → `ForbiddenException` `OFFER_ACCESS_DENIED`.
- `an admin-console token cannot answer as the buyer` → 403.
- `the owner answers its own listing mandate`: party 400 on offer `listingMandateId = 11`, the mandate's customer 11 whose party is 400 → returns; another party → 403; no `E_SIGNATURE` → 403.
- `B forwards and relays its listing's offer`: agent 30 == `counterpartAgentId` → returns; agent 20 (A) → 403 (unless `counterpartAgentId == 20`, the own-inventory case); admin → 403.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferApprovalHasherTest,OfferAccessServiceTest'`
Expected: FAIL — the hasher and the four methods do not exist.

- [ ] **Step 3: Implement the hasher**

`OfferApprovalHasher` is an `object` in `offer/server/service/`, mirroring `ContractHasher`:

```kotlin
object OfferApprovalHasher {
    private val RANDOM = SecureRandom()

    /** 16 random bytes, as lowercase hex (32 characters). */
    fun newSalt(): String = Hex.encodeHexString(ByteArray(16).also { bytes -> RANDOM.nextBytes(it) })

    /**
     * SHA-256 (lowercase hex, 64 characters) of the approval as stored: the salt, the offer, the terms hash, the side,
     * the party, the legal name and address, the decision, the sign-in instant (epoch millis), the IP and the user
     * agent, one per line with a null as an empty line. Changing the order invalidates every stored hash; #496
     * recomputes it from the row, never from a request.
     */
    fun signatureHash(approval: OfferApprovalEntity): String =
        DigestUtils.sha256Hex(
            listOf(
                approval.signatureSalt,
                approval.offerId.toString(),
                approval.termsHash,
                approval.side.name,
                approval.partyId.toString(),
                approval.legalName,
                approval.legalEmail,
                approval.decision.name,
                approval.signedAt.time.toString(),
                approval.ipAddress,
                approval.userAgent,
            ).joinToString("\n") { it ?: "" }
        )
}
```

The KDoc states: the salt makes a published hash unguessable; the hasher is written only at the answer, never recomputed on a request.

- [ ] **Step 4: Implement the four access checks**

Add to `OfferAccessService` (which already has `customerService` and `mandateService` from #485's Task 6):

```kotlin
/** The buyer answers only its own offer, through its own `E_SIGNATURE` token: 403 OFFER_ACCESS_DENIED otherwise. */
fun ensureCanAnswerAsBuyer(offer: OfferEntity) {
    val principal = callerService.getPrincipal()
    val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
    if (principal.getApplication() != ApplicationCode.E_SIGNATURE ||
        customerService.findById(offer.customerId).party.id != partyId
    ) {
        throw accessDenied()
    }
}

/** The owner answers only the offer of its own listing mandate, through its own `E_SIGNATURE` token. */
fun ensureCanAnswerAsOwner(offer: OfferEntity) {
    val principal = callerService.getPrincipal()
    val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
    val owner = customerService.findById(mandateService.findById(offer.listingMandateId).customerId)
    if (principal.getApplication() != ApplicationCode.E_SIGNATURE || owner.party.id != partyId) {
        throw accessDenied()
    }
}

/** B forwards or relays only the offers of its listing: no admin, A never acts as B (but A == B on own inventory). */
fun ensureCanForward(offer: OfferEntity) = ensureIsCounterpartAgent(offer)

/** B relays only from SUBMITTED/PENDING_OWNER; the state itself is the service's 409. */
fun ensureCanRelay(offer: OfferEntity) = ensureIsCounterpartAgent(offer)

private fun ensureIsCounterpartAgent(offer: OfferEntity) {
    val partyId = callerService.findPartyIdOrNull(callerService.getPrincipal()) ?: throw accessDenied()
    if (agentService.findByPartyIdOrNull(partyId)?.id != offer.counterpartAgentId) throw accessDenied()
}
```

`accessDenied()` is #485's private `ForbiddenException(Error(OFFER_ACCESS_DENIED))`. The KDoc of the class gains the answer rule: no admin on any transition; the buyer/owner are the customer's party on the `E_SIGNATURE` rail.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferApprovalHasherTest,OfferAccessServiceTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferApprovalHasher.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferApprovalHasherTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/access/OfferAccessServiceTest.kt
git commit -m "feat(server): add the offer approval evidence and answer access" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 3: The buyer answers, and B is told

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferSubmittedEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt` (`onSubmitted`)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSubmittedNotifier.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSubmittedMailet.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferSubmittedBotlet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/submitted.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`buyerApprove`, `buyerDecline`, `sendSubmittedNotification`, the approval writer)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/buyer-approve`, `POST /{id}/buyer-decline`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/BuyerApproveOfferEndpointTest.kt`, `BuyerDeclineOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferSubmittedNotifierTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSubmittedMailetTest.kt`, `OfferSubmittedTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferSubmittedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListenerTest.kt` (extend #485's `onWithdrawn` test)
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/BuyerApproveOfferEndpoint.sql`, `BuyerDeclineOfferEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's `OfferApprovalHasher` and `ensureCanAnswerAsBuyer`; #485's `ApproveOfferRequest`, `DeclineOfferRequest`, `OfferStatus`, `OfferAnswerer`, `OfferDecision`, `OfferApprovalEntity`, `OfferApprovalRepository`, `OfferEntity`, `OfferMailLabels`, `AgentConversationService`, `AgentMailContext`, `ListingTelegramSender`, `AgentTelegramService`, `DefaultKVLogger`/`KVLoggerThreadLocal`, `TenantContext`.
- Produces:
  - `OfferSubmittedEvent(offerId: Long, tenantId: Long)`
  - `OfferService.buyerApprove(id: Long, request: ApproveOfferRequest): OfferEntity`
  - `OfferService.buyerDecline(id: Long, request: DeclineOfferRequest): OfferEntity`
  - `OfferService.sendSubmittedNotification(offerId: Long)`
  - `OfferSubmittedNotifier.send(offer, buyer, agent, listing)`
  - `POST /v1/offers/{id}/buyer-approve` (200), `POST /v1/offers/{id}/buyer-decline` (200)

- [ ] **Step 1: Write the failing tests and the fixtures**

`BuyerApproveOfferEndpointTest` extends `AuthorizationAwareEndpointIntegrationTest`, `@Sql([clean, OfferFixtures, BuyerApproveOfferEndpoint])`. Seed offers 60 `PENDING_BUYER` on match 1 (terms, `buyerEmail = ray.sponsible@gmail.com`, `termsHash = "a".repeat(64)`, no approvals) and 61 `PENDING_BUYER` on match 2. The caller is `userId = 13`, `application = E_SIGNATURE` (override the open properties), tenant 1. Cases:
- `the buyer approves its offer`: `POST /v1/offers/60/buyer-approve` with `ApproveOfferRequest(termsHash = "a".repeat(64), consent = true, ipAddress = "41.202.219.10", userAgent = "Mozilla/5.0")` → 200; reload: `SUBMITTED`, `buyerApprovedAt != null`, `answeredAt == null`, `answeredBy == null`; one `T_OFFER_APPROVAL` row: side `BUYER`, party 100, legal name `Ray Sponsible`, legal email `ray.sponsible@gmail.com`, decision `ACCEPTED`, `signedAt.time % 1000 == 0`, IP, UA, terms hash, salt 32 chars, `signatureHash` equals `OfferApprovalHasher.signatureHash(row)`; `smtp.waitForIncomingEmail(5000, 1)` and the mail to `kim.possible@gmail.com` names the buyer, the rent and `https://partner.ndopify.com/offers/60`.
- `a missing consent writes nothing`: `consent = false` → 400 `OFFER_CONSENT_REQUIRED`; still `PENDING_BUYER`, no row, no mail.
- `a different terms hash writes nothing`: `"b".repeat(64)` → 409 `OFFER_TERMS_MISMATCH`; still `PENDING_BUYER`, no row.
- `a second answer is refused`: after the happy path, post again → 409 `OFFER_NOT_PENDING_BUYER`.
- `the owner cannot approve as the buyer`: `userId = 15`, `E_SIGNATURE` → 403 `OFFER_ACCESS_DENIED`.
- `B cannot approve as the buyer`: `userId = 11`, `PARTNER_CENTRAL` → 403.
- `an admin cannot approve`: `asAdmin` → 403.
- `anonymous` → 401; `another tenant` (`overrideTenantId = 2`, `userId = 90`) → 404 `OFFER_NOT_FOUND`.
- `an invalid IP or user agent is a 400`: over 45 / 1024 chars → 400 `HTTP_INVALID_PARAMETER`, nothing written.

`BuyerDeclineOfferEndpointTest` seeds offer 62 `PENDING_BUYER` on match 1 (buyer Ray), offer 63 on match 5 (co-brokerage, buyer Ray, B = John). Cases:
- `the buyer declines`: `DeclineOfferRequest(reason = PRICE, comment = "Trop cher pour moi", termsHash = "a".repeat(64), consent = true, ip, ua)` → 200; `REJECTED_BY_BUYER`, `answeredAt`, `answeredBy = BUYER`, rejection reason/comment; one approval row side `BUYER` decision `REJECTED`; no mail in this task (Task 8 adds A's refusal mail and its assertion).
- `B is told nothing`: offer 63 (match 5, B = John) declined by the buyer, then `assertFalse(smtp.waitForIncomingEmail(1000, 1))` and the received messages' recipients contain no `john.doe@gmail.com` — B never hears of a buyer's no.
- `an unknown reason is a 400`: `reason = UNKNOWN` → 400 `HTTP_INVALID_PARAMETER` on `reason`; nothing written.
- `a comment over 1000 characters is a 400`: `@Size` → 400 `HTTP_INVALID_PARAMETER` on `comment`.
- `a missing consent` → 400 `OFFER_CONSENT_REQUIRED`; `a different terms hash` → 409 `OFFER_TERMS_MISMATCH`.
- `a second answer` → 409 `OFFER_NOT_PENDING_BUYER`; `the owner`, `B`, an admin → 403; anonymous → 401; another tenant → 404.

`OfferSubmittedNotifierTest`: linked chat → the botlet is called, the mailet is not; linked chat and the botlet throws → the mailet is called and the exception swallowed; no link → the mailet is called.

`OfferSubmittedMailetTest` mirrors `MatchAnsweredMailetTest`: the recipient is B's party address (`john.doe@gmail.com`) with `displayName = John Doe`; the subject is the listing mandate's agent conversation; the context carries the buyer's name (`Ray Sponsible`), the property title, the formatted rent and terms, the documents, the comment, and `offer_url = https://partner.ndopify.com/offers/60`; `recordRoot` on the first message.

`OfferSubmittedTemplateTest` renders `/mail/offer/submitted.mjml` with the context and asserts: the buyer's name, the property, the rent and terms, each document title, the comment, the sentence `a approuvé l'offre`, and the button to `https://partner.ndopify.com/offers/60`; no button without `offer_url`.

`OfferSubmittedBotletTest` mirrors `MatchAnsweredBotletTest`: the text starts `📥 Offre à transmettre : Ray Sponsible`, carries the listing's one property line and the terms, and the single button `Transmettre au propriétaire` to `https://partner.ndopify.com/offers/60`; no `Contacter sur WhatsApp` (the buyer's contact is never shown to B).

`OfferEventListenerTest` (extend): `onSubmitted` sets `TenantContext`/`KVLoggerThreadLocal`, calls `service.sendSubmittedNotification(60)`, removes both, and catches a failure.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='BuyerApproveOfferEndpointTest,BuyerDeclineOfferEndpointTest,OfferSubmittedNotifierTest,OfferSubmittedMailetTest,OfferSubmittedTemplateTest,OfferSubmittedBotletTest,OfferEventListenerTest'`
Expected: FAIL — the routes, the event, the mailer and the botlet do not exist.

- [ ] **Step 3: Implement the evidence writer and the two buyer transitions**

Add to `OfferService` (with `@Transactional` on the transitions):

```kotlin
/**
 * Records one customer's answer: a fresh salt, the party and legal name, the snapshotted address, the decision, the
 * sign-in instant truncated to the second, the client's IP and User-Agent, the offer's terms hash, and the salted hash
 * of the row. One row per customer answer; a relay writes none.
 */
private fun saveApproval(
    offer: OfferEntity,
    customer: CustomerEntity,
    side: OfferAnswerer,
    decision: OfferDecision,
    legalEmail: String,
    signedAt: Date,
    ipAddress: String?,
    userAgent: String?,
): OfferApprovalEntity {
    val saved = approvalDao.save(
        OfferApprovalEntity(
            offerId = offer.id!!,
            side = side,
            partyId = customer.party.id!!,
            legalName = customer.party.fullName(),
            legalEmail = legalEmail,
            decision = decision,
            signedAt = signedAt,
            ipAddress = ipAddress?.trim()?.ifBlank { null },
            userAgent = userAgent?.trim()?.ifBlank { null },
            termsHash = offer.termsHash,
            signatureSalt = OfferApprovalHasher.newSalt(),
        )
    )
    return approvalDao.save(saved.copy(signatureHash = OfferApprovalHasher.signatureHash(saved)))
}

private fun verifyEvidence(offer: OfferEntity, termsHash: String?, consent: Boolean) {
    if (!consent) throw BadRequestException(Error(ErrorCode.OFFER_CONSENT_REQUIRED))
    if (termsHash != offer.termsHash) throw ConflictException(Error(ErrorCode.OFFER_TERMS_MISMATCH))
}

/**
 * PENDING_BUYER → SUBMITTED: 404 OFFER_NOT_FOUND, 409 OFFER_NOT_PENDING_BUYER, 400 OFFER_CONSENT_REQUIRED,
 * 409 OFFER_TERMS_MISMATCH. Records the buyer's signature, stamps buyerApprovedAt, publishes OfferSubmittedEvent so B
 * is told after commit. The buyer's address is the one the send snapshotted.
 */
@Transactional
fun buyerApprove(id: Long, request: ApproveOfferRequest): OfferEntity { ... }

/**
 * PENDING_BUYER → REJECTED_BY_BUYER: same 404/409/400/409 order, then a reason (#485's enum) other than UNKNOWN
 * (400 HTTP_INVALID_PARAMETER on reason) and the comment (bean-validated). Records the buyer's REJECTED signature;
 * B is never told. Task 8 adds the A-only answer event and mail.
 */
@Transactional
fun buyerDecline(id: Long, request: DeclineOfferRequest): OfferEntity { ... }
```

`buyerApprove` calls `findByIdForUpdate(id)`, `ensureStatus(offer, PENDING_BUYER, OFFER_NOT_PENDING_BUYER)`, `verifyEvidence`, `customerService.findById(offer.customerId)`, `legalEmail = offer.buyerEmail?.takeIf { it.isNotBlank() } ?: throw ConflictException(Error(OFFER_BUYER_EMAIL_MISSING))`, `signedAt = Date(clock.millis() / 1000 * 1000)`, `saveApproval(..., BUYER, ACCEPTED, legalEmail, signedAt, request.ipAddress, request.userAgent)`, `dao.save(offer.copy(status = SUBMITTED, buyerApprovedAt = signedAt, modifiedAt = Date(clock.millis())))`, `eventPublisher.publishEvent(OfferSubmittedEvent(id, offer.tenantId!!))`.

`buyerDecline` also sets `status = REJECTED_BY_BUYER`, `answeredAt = signedAt`, `answeredBy = BUYER`, `rejectionReason = request.reason`, `rejectionComment = request.comment?.trim()?.ifBlank { null }`. It publishes no event in this task: Task 8 adds `eventPublisher.publishEvent(OfferAnsweredEvent(...))` and its A-only mail.

A small `private fun ensureStatus(offer, expected, code)` throws `ConflictException(Error(code))` when `offer.status != expected`. The KDoc lists the codes in the check order.

- [ ] **Step 4: Implement B's notification and the two routes**

`OfferSubmittedEvent(offerId, tenantId)` is a data class with the #485 style KDoc (ids, not entities).

`OfferEventListener.onSubmitted` mirrors `onWithdrawn`: `@Async @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`, sets `DefaultKVLogger`/`KVLoggerThreadLocal`/`TenantContext`, logs `event`/`tenant_id`/`offer_id`/`success`, calls `service.sendSubmittedNotification(event.offerId)`, catches into the logger, removes the context in `finally`.

`OfferService.sendSubmittedNotification(offerId)` (transactional): load the offer (return if not `SUBMITTED`); `listingService.findById(offer.listingId)`, `agentService.findById(offer.counterpartAgentId)`, `customerService.findById(offer.customerId)`; `submittedNotifier.send(offer, buyer, agent, listing)`.

`OfferSubmittedNotifier` mirrors `VisitRequestedNotifier`: `chatId = telegramService.chatId(agent.id!!)`; null → `mailet.send(...)`; else `botlet.send(...)`, a failure logged (without the token/URL) and the mailet as fallback.

`OfferSubmittedMailet` mirrors `MatchProposedMailet`, with #485's `OfferDocumentRepository` for the document snapshot: tenant/formatter, the listing's cover through `MailImages`, `AgentConversationService.of(agent.id!!, offer.listingMandateId)`, `Email(recipient = agent.party, subject = conversation.subject, messageId/inReplyTo/references, body = mailBodyResolver.resolve(TEMPLATE, context))`, `recordRoot` on the first message. Context: `tenant_logo_url`, `tenant_name`, `recipient_name`, `customer_name`, `image_url`, `listing_title` (the #485 fallback `Bien n° {id}`), `price_label`, `price`, `advance_rent`, `security_deposit`, `lease_term`, `deposit_amount`, `comment`, `documents` (`title` + `MandateDocumentLabels.title(type)`), `offer_url = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { "$it/offers/${offer.id}" }`.

`submitted.mjml` follows `mail/offer/sheet.mjml`'s fragments: the logo/divider, the optional cover, "Bonjour **{{recipient_name}}**", "**{{customer_name}}** a approuvé l'offre suivante pour **{{listing_title}}** :", a `<ul>` with the price label/value and the non-null terms, the documents (type and title), the comment, "Transmettez-la au propriétaire pour qu'il l'approuve.", the `Transmettre au propriétaire` button to `{{offer_url}}` when present, the sign-off. No deadline (it does not exist yet).

`OfferSubmittedBotlet` mirrors `MatchAnsweredBotlet`/`VisitRequestedBotlet`: `ListingTelegramSender.send(chatId, listing, text, buttons)`, text `📥 Offre à transmettre : {customer_name}`, the listing's one property line (`labels.titleAndPrice(listing, formatter)`), then the terms (`Loyer/Prix : … · 2 mois d'avance · 2 mois de caution · 12 mois`), and one `TelegramButton("Transmettre au propriétaire", url = "$partnerCentralUrl/offers/{id}")` (none without the URL); never the buyer's contact.

`OfferEndpoints` adds:

```kotlin
@PostMapping("/{id}/buyer-approve")
fun buyerApprove(@PathVariable id: Long, @RequestBody @Valid request: ApproveOfferRequest) {
    access.ensureCanAnswerAsBuyer(service.findById(id))
    service.buyerApprove(id, request)
}

@PostMapping("/{id}/buyer-decline")
fun buyerDecline(@PathVariable id: Long, @RequestBody @Valid request: DeclineOfferRequest) {
    access.ensureCanAnswerAsBuyer(service.findById(id))
    service.buyerDecline(id, request)
}
```

KDoc: 401 without a token, 404 `OFFER_NOT_FOUND`, 403 `OFFER_ACCESS_DENIED`, then the service's 409/400.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='BuyerApproveOfferEndpointTest,BuyerDeclineOfferEndpointTest,OfferSubmittedNotifierTest,OfferSubmittedMailetTest,OfferSubmittedTemplateTest,OfferSubmittedBotletTest,OfferEventListenerTest'`
Expected: PASS. The endpoint test waits for the after-commit notification.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/resources/mail/offer/submitted.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/BuyerApproveOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/BuyerDeclineOfferEndpoint.sql
git commit -m "feat(server): let the buyer answer an offer and tell B" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 4: Forward the offer to the owner

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`forward`, `sendOwnerSheet` no separate service: the mailet is called last)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSheetMailet.kt` (`sendToOwner`, `TEMPLATE_OWNER`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/forward`)
- Create: `modules/ndopify-server/src/main/resources/mail/offer/owner_sheet.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/ForwardOfferEndpointTest.kt`, `ForwardOfferFailureEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferOwnerSheetMailetTest.kt`, `OfferOwnerSheetTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/ForwardOfferEndpoint.sql`, `ForwardOfferFailureEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's `ensureCanForward`; #485's `PartyPortalAccessService.grantAccess(partyId, email, conflictCode)`, `OfferSheetMailet`, `OfferMailLabels`, `MandateConversationService`, `AgentMailContext`; `ListingStatus.PUBLISHED`; `MandateService.findById`.
- Produces:
  - `OfferSheetMailet.sendToOwner(offer: OfferEntity, owner: CustomerEntity, buyer: CustomerEntity, agent: AgentEntity, listing: ListingEntity)`
  - `OfferService.forward(id: Long): OfferEntity`
  - `POST /v1/offers/{id}/forward` (200)
  - `ndopify.offer.ttl-hours` (48) read by `OfferService`

- [ ] **Step 1: Write the failing tests and the fixtures**

`ForwardOfferEndpointTest` (`@Sql([clean, OfferFixtures, ForwardOfferEndpoint])`) seeds offer 70 `SUBMITTED` on match 5 (co-brokerage: search 1 Ray, listing 102, listing mandate 12, owner Alice/user 15, B John/user 12), offer 71 `SUBMITTED` on match 1 (own inventory, owner Alice, A == B Kim), offer 72 `PENDING_BUYER` on match 3 (not forwardable), offer 73 `SUBMITTED` for a listing 105 that is `DRAFT` (listing not published). Cases:
- `B forwards to the owner`: `POST /v1/offers/70/forward` as `userId = 12` (`PARTNER_CENTRAL`) → 200; reload: `PENDING_OWNER`, `ownerEmail = alice@gmail.com`, `forwardedAt != null`, `expiresAt ≈ forwardedAt + 48 h`; Alice's membership (party 400, user 15) has one `T_USER_APPLICATION` `E_SIGNATURE`; `smtp.waitForIncomingEmail(5000, 1)` and the mail to `alice@gmail.com` names B, the buyer Ray, the property, the terms, the sentence `Vous présenterez ces documents.`, the deadline and `https://sign.ndopify.com/offers/70`.
- `an existing member gets the access once`: seed Alice's membership already has `E_SIGNATURE` (add the row in the fixture); the forward adds no duplicate, answers 200; a second forward is 409 `OFFER_NOT_SUBMITTED` (the grant happens once per transition).
- `a missing owner e-mail`: offer 74 `SUBMITTED` on a match whose listing mandate's customer is Bob (customer 12, blank e-mail): add listing mandate 18 (customer 12, agent 20, LISTING, APPROVED), listing 108 (PUBLISHED on 18) and match 20 (search 1, listing 108, ACCEPTED) to the fixture → 409 `OFFER_OWNER_EMAIL_MISSING`, still `SUBMITTED`, no access, no mail.
- `a membership conflict`: offer 75 on a match whose listing mandate's customer is Paula (customer 13, party 700, whose user 19 is a member as party 800 in #485's `OfferFixtures`): add listing mandate 19, listing 109 and match 21 → 409 `OFFER_PARTY_MEMBERSHIP_CONFLICT`, still `SUBMITTED`, no access, no mail.
- `an unpublished listing`: offer 73 → 409 `LISTING_NOT_PUBLISHED`, still `SUBMITTED`.
- `not submitted`: offer 72 → 409 `OFFER_NOT_SUBMITTED`.
- `A cannot forward for B`: offer 70 as `userId = 11` → 403 `OFFER_ACCESS_DENIED`; `an admin` → 403; `anonymous` → 401; `another tenant` (`userId = 90`) → 404.
- `own inventory forwards`: offer 71 as `userId = 11` (A == B) → 200, `PENDING_OWNER`.

`ForwardOfferFailureEndpointTest` (`@MockitoBean OfferSheetMailet` throwing `MailSendException`) seeds offer 76 `SUBMITTED`: `POST /forward` → 500; reload: still `SUBMITTED`, `ownerEmail`/`forwardedAt`/`expiresAt` null, the owner's membership has no `E_SIGNATURE` access, no mail.

`OfferOwnerSheetMailetTest` mirrors `OfferSheetMailetTest`: the recipient is `offer.ownerEmail` with Alice's display name; the sender is B's `AgentMailContext.from`; the subject is the listing mandate 12's conversation; the context carries the buyer name, the property, the rent and terms, the documents, the comment, `deadline` (`dd/MM/yyyy` + `HH:mm` from the tenant formatter) and `offer_url = https://sign.ndopify.com/offers/70`; `recordRoot` on the first message.

`OfferOwnerSheetTemplateTest`: renders `/mail/offer/owner_sheet.mjml` and asserts the `<B> vous transmet l'offre de <buyer>` sentence, the property, the rent/terms, each document title, the `Vous présenterez ces documents.` sentence, the comment, the deadline, the button to `https://sign.ndopify.com/offers/70`; no button without `offer_url`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='ForwardOfferEndpointTest,ForwardOfferFailureEndpointTest,OfferOwnerSheetMailetTest,OfferOwnerSheetTemplateTest'`
Expected: FAIL — the route, `sendToOwner` and the template do not exist.

- [ ] **Step 3: Implement `sendToOwner` and the template**

Add to `OfferSheetMailet` (keeping #485's `TEMPLATE` and `send` for the buyer untouched):

```kotlin
companion object {
    const val TEMPLATE = "/mail/offer/sheet.mjml"
    const val TEMPLATE_OWNER = "/mail/offer/owner_sheet.mjml"
}

/**
 * The owner's copy: the same sheet, sent by B (its agent) once B forwards, with the buyer's name, the documents the
 * buyer will present, the deadline and the e-signature link. The conversation is the listing mandate customer's.
 */
fun sendToOwner(offer, owner, buyer, agent, listing) { ... }
```

Context: `tenant_logo_url`, `tenant_name`, `recipient_name` (owner), `customer_name` (buyer), `agent_full_name` (B), `image_url`, `listing_title`, `price_label`, `price`, `advance_rent`, `security_deposit`, `lease_term`, `deposit_amount`, `comment`, `documents`, `deadline` (`"${formatter.date(offer.expiresAt)} à ${formatter.time(offer.expiresAt)}"`), `offer_url` (`eSignaturePortalUrl/offers/{id}`), plus `AgentMailContext.customer(agentB, formatter)`. `recordRoot` on the first message.

`owner_sheet.mjml`: the logo/divider, the optional cover, "Bonjour **{{recipient_name}}**", "**{{agent_full_name}}** vous transmet l'offre de **{{customer_name}}** pour **{{listing_title}}** :", the `<ul>` of price/terms, the documents (type and title), the comment, "Vous présenterez ces documents.", "Cette offre expire le **{{deadline}}**.", the `Voir l'offre` button to `{{offer_url}}` when present, the sign-off and `agent-footer.mjml`.

- [ ] **Step 4: Implement `forward`**

```kotlin
/**
 * SUBMITTED → PENDING_OWNER: 404 OFFER_NOT_FOUND, 409 OFFER_NOT_SUBMITTED, 409 LISTING_NOT_PUBLISHED,
 * 409 OFFER_OWNER_EMAIL_MISSING, 409 OFFER_PARTY_MEMBERSHIP_CONFLICT. Grants the owner's e-signature access, snapshots
 * ownerEmail, sets forwardedAt and expiresAt = now + ndopify.offer.ttl-hours, and mails the owner's sheet last in the
 * transaction: a delivery failure rolls the status, the snapshot and the grant back to SUBMITTED and answers 5xx.
 */
@Transactional
fun forward(id: Long): OfferEntity { ... }
```

The body: `findByIdForUpdate`; `ensureStatus(SUBMITTED, OFFER_NOT_SUBMITTED)`; `listing = listingService.findById(offer.listingId)`; `listing.status != PUBLISHED` → 409; `owner = customerService.findById(mandateService.findById(offer.listingMandateId).customerId)`; `ownerEmail = owner.party.email.trim()`; blank → 409 `OFFER_OWNER_EMAIL_MISSING`; `partyPortalAccess.grantAccess(owner.party.id!!, ownerEmail, ErrorCode.OFFER_PARTY_MEMBERSHIP_CONFLICT)`; `now = Date(clock.millis())`; `expiresAt = Date(now.time + ttlHours * 60L * 60_000)`; `saved = dao.save(offer.copy(status = PENDING_OWNER, ownerEmail = ownerEmail, forwardedAt = now, expiresAt = expiresAt, modifiedAt = now))`; `sheetMailet.sendToOwner(saved, owner, customerService.findById(offer.customerId), agentService.findById(offer.counterpartAgentId), listing)`; return `saved`.

Add `@param:Value("\${ndopify.offer.ttl-hours}") private val ttlHours: Int` to `OfferService`; add to `application.yml` under `ndopify`:

```yaml
    offer:
        ttl-hours: 48                  # The owner's deadline, from the forward
        expire:
            cron: "0 0 * * * ?"       # Every hour: PENDING_OWNER offers past their deadline
```

- [ ] **Step 5: Add the route**

```kotlin
@PostMapping("/{id}/forward")
fun forward(@PathVariable id: Long) {
    access.ensureCanForward(service.findById(id))
    service.forward(id)
}
```

KDoc: 401, 404 `OFFER_NOT_FOUND`, 403 `OFFER_ACCESS_DENIED` (B only), then the service's 409s and the 5xx of a failed delivery.

- [ ] **Step 6: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='ForwardOfferEndpointTest,ForwardOfferFailureEndpointTest,OfferOwnerSheetMailetTest,OfferOwnerSheetTemplateTest'`
Expected: PASS. The failure test proves the rollback of the status, the snapshot and the grant.

- [ ] **Step 7: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/resources/mail/offer/owner_sheet.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/ForwardOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/ForwardOfferFailureEndpoint.sql
git commit -m "feat(server): forward an offer to the owner" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 5: The sweep when a mandate ends

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferMandateEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` (`findOpenByMandateOrListingMandate`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`closeOpenForEndedMandate`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferMandateEventListenerTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferSweepEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OfferSweepEndpoint.sql`

**Interfaces:**
- Consumes: `MandateClosedEvent`, #485's `OfferEntity`, `OfferRepository`, `OPEN_STATUSES`, `OfferStatus.CLOSED`, `OfferAnswerer.SYSTEM`.
- Produces:
  - `OfferRepository.findOpenByMandateOrListingMandate(mandateId: Long, statuses: Collection<OfferStatus>): List<OfferEntity>`
  - `OfferService.closeOpenForEndedMandate(mandateId: Long): Int`
  - `OfferMandateEventListener.onMandateClosed(event: MandateClosedEvent)`

- [ ] **Step 1: Write the failing tests and the fixture**

`OfferMandateEventListenerTest`: mock `OfferService`; call `onMandateClosed(MandateClosedEvent(1, 1))`; verify `closeOpenForEndedMandate(1)`; a service exception propagates (no catch: the close must fail, not leave a closed mandate with a live offer); the listener is not `@Async` (it runs in the closing transaction).

`OfferSweepEndpointTest` (`@Sql([clean, OfferFixtures, OfferSweepEndpoint])`): seed offers 80 `PENDING_OWNER` on match 1 (search 1, listing 101, listing mandate 11), 81 `SUBMITTED` on match 3 (search 1, listing 104), 82 `PENDING_OWNER` on match 9 (search 5, listing 106), 83 `DRAFT` on match 5 (search 1, listing 102), 84 `ACCEPTED` on match 2 (search 2, listing 103, already accepted), 85 `PENDING_OWNER` on match 19 (tenant 2). Cases:
- `cancelling the search mandate closes its open offers`: as user 11 (agent 20), `POST /v1/mandates/1/cancel` with a body (`CancelMandateRequest(cancellationCode = OTHER)`) → 200; offers 80, 81, 83 `CLOSED` with `answeredBy = SYSTEM`, `answeredAt` non-null, no approval row; 82 (another search) and 84 (`ACCEPTED`) untouched; no mail.
- `cancelling the listing mandate closes every offer of its listing`: as user 11, `POST /v1/mandates/11/cancel` → 200; offer 80 (`listingMandateId = 11` and `listingId = 101`) `CLOSED`; an offer of another buyer on listing 101 (add offer 86 `PENDING_OWNER` on a match on listing 101) is also `CLOSED`; 82 untouched.
- `the second tenant is untouched`: the tenant-2 offer 85 stays `PENDING_OWNER` after cancelling tenant-1 mandates.
- `an already closed offer is not rewritten`: seed 87 `CLOSED`; its `modified_at` is unchanged after the sweep.
- `no notice`: `assertFalse(smtp.waitForIncomingEmail(1000, 1))`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferMandateEventListenerTest,OfferSweepEndpointTest'`
Expected: FAIL — the listener, the repository query and the service method do not exist.

- [ ] **Step 3: Add the repository query**

```kotlin
/**
 * The open offers tied to an ended mandate, or to its listing: the mandate's own search side, its own listing side,
 * and every offer of a listing whose mandate ended (another buyer's). Tenant-filtered by the entity's @TenantId.
 */
@Query(
    "SELECT o FROM OfferEntity o WHERE o.status IN :statuses AND (" +
        "o.searchMandateId = :mandateId OR o.listingMandateId = :mandateId OR " +
        "o.listingId IN (SELECT l.id FROM ListingEntity l WHERE l.mandate.id = :mandateId))"
)
fun findOpenByMandateOrListingMandate(
    mandateId: Long,
    statuses: Collection<OfferStatus>,
): List<OfferEntity>
```

Mirrors `VisitRepository.findOpenByMandateOrListingMandate` (the same OR-of-three shape, the listing through a subquery; the offer domain may name the listing entity in the JPQL, as the visit domain does).

- [ ] **Step 4: Implement the service and the listener**

```kotlin
/**
 * Closes every open offer the ended mandate makes moot, in the closing transaction: its search side, its listing
 * side, and every offer of its listing. No answer, no rejection, no approval row, no notice; the row says the system
 * ended it (answeredBy = SYSTEM). A failure propagates: a closed mandate must not leave a live offer.
 */
fun closeOpenForEndedMandate(mandateId: Long): Int {
    val now = Date(clock.millis())
    return dao.findOpenByMandateOrListingMandate(mandateId, OPEN_STATUSES).count { offer ->
        dao.save(
            offer.copy(
                status = OfferStatus.CLOSED,
                answeredAt = now,
                answeredBy = OfferAnswerer.SYSTEM,
                modifiedAt = now,
            )
        )
        true
    }
}
```

`OfferMandateEventListener` mirrors `ListingMandateEventListener`: `@Component`, a synchronous `@EventListener` on `MandateClosedEvent`, no tenant set (it runs in the closing transaction's thread), calls `service.closeOpenForEndedMandate(event.mandateId)`, no catch; KDoc: synchronous on purpose, so the sweep commits or rolls back with the close, and a failure fails it.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferMandateEventListenerTest,OfferSweepEndpointTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/OfferSweepEndpoint.sql
git commit -m "feat(server): close the open offers of an ended mandate" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 6: The owner approves, and the deal closes

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`ownerApprove`, `ownerCustomer` helper)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/owner-approve`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/OwnerApproveOfferEndpointTest.kt`, `OwnerApproveConcurrencyEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OwnerApproveOfferEndpoint.sql`, `OwnerApproveConcurrencyEndpoint.sql`

**Interfaces:**
- Consumes: Task 1's `MatchService.closeOnDeal`; Task 2's `ensureCanAnswerAsOwner` and the evidence writer; Task 5's sweep; #485's `OfferEntity`, `OfferApprovalEntity`, `MandateService`, `Money`.
- Produces:
  - `OfferService.ownerApprove(id: Long, request: ApproveOfferRequest): OfferEntity`
  - `POST /v1/offers/{id}/owner-approve` (200)

- [ ] **Step 1: Write the failing tests and the fixtures**

`OwnerApproveOfferEndpointTest` (`@Sql([clean, OfferFixtures, OwnerApproveOfferEndpoint])`): seed offer 90 `PENDING_OWNER` on match 1 (own inventory: search 1 Ray/party 100, listing 101, listing mandate 11 Alice/party 400, agent 20; price 145000, currency XAF, `termsHash = "a".repeat(64)`, `ownerEmail = alice@gmail.com`, `expiresAt` tomorrow), offer 91 `PENDING_OWNER` on match 3 (same search 1, listing 104; the competing same-search offer), offer 92 `PENDING_OWNER` on a match on listing 101 for another buyer (search 5 Bob, add match 20; the competing same-listing offer), offer 93 `PENDING_OWNER` on match 7 (`PROPOSED`), offer 94 `PENDING_OWNER` on match 4 (search 3 `PENDING_ASSIGNMENT`), offer 95 `PENDING_OWNER` on match 6 (listing 105 `DRAFT`), offer 96 `PENDING_OWNER` on match 1 with `expiresAt` yesterday, offer 97 `SUBMITTED` on match 6. The caller is `userId = 15`, `application = E_SIGNATURE` (Alice, the listing mandate's customer). Cases:
- `the owner approves and both mandates close`: `POST /v1/offers/90/owner-approve` with the evidence → 200; offer 90 `ACCEPTED`, `ownerApprovedAt != null`, `answeredAt`, `answeredBy = OWNER`; an approval row side `OWNER`, party 400, name `Alice Martin`, address `alice@gmail.com`, decision `ACCEPTED`, `signedAt.time % 1000 == 0`, IP/UA/terms/hash; mandates 1 and 11 `CLOSED` with `finalPrice = 145000`, `dealMatchId = 1`, `dealOfferId = 90`, `dealOutside = false`, same `closedAt`; listing 101 `RENTED`; offers 91 and 92 `CLOSED` with `answeredBy = SYSTEM`. Poll the open visits of mandates 1/11 for up to 5 s (the existing `VisitMandateEventListener` is after commit) and assert `CANCELLED` with `cancelledBy = SYSTEM`. No mail assertion here: Task 8 adds the accepted outcome mails to this test.
- `a sale closes at the offer's price`: offer 98 `PENDING_OWNER` on match 2 (sale 24 000 000, deposit 1 000 000) → the mandates close at 24 000 000; the listing 103 `SOLD`.
- `a match not accepted writes nothing`: offer 93 → 409 `MATCH_NOT_ACCEPTED`; still `PENDING_OWNER`, no approval row, mandates unchanged.
- `a mandate not approved writes nothing`: offer 94 → 409 `MANDATE_NOT_APPROVED`; still `PENDING_OWNER`.
- `an unpublished listing writes nothing`: offer 95 → 409 `LISTING_NOT_PUBLISHED`; still `PENDING_OWNER`.
- `an already closed side writes nothing`: close mandate 1 first (`dao`), then offer 90 → 409 `MANDATE_ALREADY_CLOSED`; offer 90 still `PENDING_OWNER`, no approval row, mandate 11 still `APPROVED`.
- `an expired offer is refused before the job`: offer 96 → 409 `OFFER_EXPIRED`; still `PENDING_OWNER`, nothing written.
- `a second approval is refused`: after the happy path, post 90 again → 409 `OFFER_NOT_PENDING_OWNER`.
- `a missing consent` → 400 `OFFER_CONSENT_REQUIRED`; `a different terms hash` → 409 `OFFER_TERMS_MISMATCH`.
- `the buyer cannot approve as the owner`: `userId = 13`, `E_SIGNATURE` → 403; `B cannot`: `userId = 11` → 403; `an admin` → 403; `anonymous` → 401; `another tenant` (`userId = 90`) → 404.
- `the JSON body carries no IP, user agent or e-mail` (the #485 read test already asserts the DTO; add the approvals' names/dates/hashes only).

`OwnerApproveConcurrencyEndpointTest` (`@Sql([clean, OfferFixtures, OwnerApproveConcurrencyEndpoint])`): two `PENDING_OWNER` offers 100 and 101 on two matches of the same listing 101 (searches 1 and 5) and their mandates `APPROVED`. Use a `CountDownLatch`/`ExecutorService` to post both `owner-approve` calls as Alice at the same time. Assert: exactly one `200` and one `409`; the 409's `ErrorResponse.error.code` is `OFFER_NOT_PENDING_OWNER` or `HTTP_VERSION_CONFLICT`; exactly one offer is `ACCEPTED`, the other `CLOSED`; both mandates of the winner are `CLOSED`; the listing 101 is `RENTED`; no `500`.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OwnerApproveOfferEndpointTest,OwnerApproveConcurrencyEndpointTest'`
Expected: FAIL — the route and `ownerApprove` do not exist.

- [ ] **Step 3: Implement `ownerApprove`**

```kotlin
/**
 * PENDING_OWNER → ACCEPTED, and the deal closes. Errors in order: 404 OFFER_NOT_FOUND, 409 OFFER_NOT_PENDING_OWNER,
 * 409 OFFER_EXPIRED (past expiresAt, even before the job), 400 OFFER_CONSENT_REQUIRED, 409 OFFER_TERMS_MISMATCH,
 * then MatchService.closeOnDeal's 409 MATCH_NOT_ACCEPTED / LISTING_NOT_PUBLISHED / MANDATE_ALREADY_CLOSED /
 * MANDATE_NOT_APPROVED. The offer is saved ACCEPTED before the close, so the sweep leaves it alone; any close failure
 * rolls the offer and its approval back, leaving it PENDING_OWNER. Records the owner's signature, then closes both
 * mandates (one transaction), then publishes OfferAnsweredEvent (Task 8).
 */
@Transactional
fun ownerApprove(id: Long, request: ApproveOfferRequest): OfferEntity { ... }
```

The body: `findByIdForUpdate`; `ensureStatus(PENDING_OWNER, OFFER_NOT_PENDING_OWNER)`; `ensureNotExpired(offer)`; `verifyEvidence(offer, request.termsHash, request.consent)`; `owner = customerService.findById(mandateService.findById(offer.listingMandateId).customerId)`; `legalEmail = offer.ownerEmail?.takeIf { it.isNotBlank() } ?: throw ConflictException(Error(OFFER_OWNER_EMAIL_MISSING))`; `signedAt = truncated`; `saveApproval(offer, owner, OWNER, ACCEPTED, legalEmail, signedAt, request)`; `accepted = dao.save(offer.copy(status = ACCEPTED, ownerApprovedAt = signedAt, answeredAt = signedAt, answeredBy = OWNER, modifiedAt = Date(clock.millis())))`; `matchService.closeOnDeal(offer.matchId, offer.id!!, Money(amount = offer.price, currency = offer.currencyCode))`; return `accepted`.

`ensureNotExpired(offer)`: `offer.expiresAt?.let { if (!it.after(Date(clock.millis()))) throw ConflictException(Error(OFFER_EXPIRED)) }`.

- [ ] **Step 4: Add the route**

```kotlin
@PostMapping("/{id}/owner-approve")
fun ownerApprove(@PathVariable id: Long, @RequestBody @Valid request: ApproveOfferRequest) {
    access.ensureCanAnswerAsOwner(service.findById(id))
    service.ownerApprove(id, request)
}
```

KDoc: 401, 404, 403 (owner only), then the service's 409/400 and the close's 409s.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OwnerApproveOfferEndpointTest,OwnerApproveConcurrencyEndpointTest'`
Expected: PASS. The concurrency test may take a few seconds; it asserts the observable one-200/one-409, not the absence of DB-level deadlock detection.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/OwnerApproveOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/OwnerApproveConcurrencyEndpoint.sql
git commit -m "feat(server): let the owner accept an offer and close the deal" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 7: The refusals

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`ownerDecline`, `relayDecline`, `validateDecline`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (`POST /{id}/owner-decline`, `POST /{id}/decline`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/OwnerDeclineOfferEndpointTest.kt`, `RelayOfferDeclineEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OwnerDeclineOfferEndpoint.sql`, `RelayOfferDeclineEndpoint.sql`

**Interfaces:**
- Consumes: Task 2's checks and evidence writer; Task 3's `buyerDecline` pattern; #485's `DeclineOfferRequest`, `OfferRejectionReason`, `OfferAnswerer.OWNER`/`OWNER_AGENT`.
- Produces:
  - `OfferService.ownerDecline(id: Long, request: DeclineOfferRequest): OfferEntity`
  - `OfferService.relayDecline(id: Long, request: DeclineOfferRequest): OfferEntity`
  - `POST /v1/offers/{id}/owner-decline` (200), `POST /v1/offers/{id}/decline` (200)

- [ ] **Step 1: Write the failing tests and the fixtures**

`OwnerDeclineOfferEndpointTest` (`@Sql([clean, OfferFixtures, OwnerDeclineOfferEndpoint])`): offer 110 `PENDING_OWNER` on match 1 (owner Alice), 111 `PENDING_OWNER` on match 3 with `expiresAt` yesterday, 112 `SUBMITTED`, 113 `PENDING_OWNER` on match 5 (owner Alice too). Cases:
- `the owner declines`: `POST /v1/offers/110/owner-decline` with `DeclineOfferRequest(reason = TERMS, comment = "Le bail est trop long", termsHash = "a".repeat(64), consent = true, ip, ua)` → 200; `REJECTED`, `answeredAt`, `answeredBy = OWNER`, reason/comment; one approval row side `OWNER` decision `REJECTED`; the mandates stay `APPROVED`, the listing stays `PUBLISHED`, the match stays `ACCEPTED`. No mail assertion here: Task 8 adds the declined outcome mails.
- `an expired offer is 409 OFFER_EXPIRED`: offer 111 → 409, still `PENDING_OWNER`, nothing written.
- `a state that is not PENDING_OWNER`: offer 112 → 409 `OFFER_NOT_PENDING_OWNER`.
- `an unknown reason` → 400 `HTTP_INVALID_PARAMETER` on `reason`; `a comment over 1000` → 400 on `comment`; `a missing consent` → 400 `OFFER_CONSENT_REQUIRED`; `a different terms hash` → 409 `OFFER_TERMS_MISMATCH`.
- `the buyer`, `B`, an admin → 403; anonymous → 401; another tenant → 404.

`RelayOfferDeclineEndpointTest` (`@Sql([clean, OfferFixtures, RelayOfferDeclineEndpoint])`): offer 120 `SUBMITTED` on match 5 (co-brokerage: A Kim, B John, buyer Ray), 121 `PENDING_OWNER` on match 5, 122 `DRAFT` on match 1, 123 `PENDING_OWNER` on match 5 with `expiresAt` yesterday, 124 `ACCEPTED` on match 2. The caller is B (`userId = 12`, `PARTNER_CENTRAL`). Cases:
- `B relays the owner's refusal from SUBMITTED`: `POST /v1/offers/120/decline` with `DeclineOfferRequest(reason = PRICE, comment = "Le propriétaire veut plus")` → 200; `REJECTED`, `answeredBy = OWNER_AGENT`, reason/comment; **no** `T_OFFER_APPROVAL` row. No mail assertion here: Task 8 adds A, B and the buyer's declined mails.
- `B relays from PENDING_OWNER`: offer 121 → 200, `REJECTED`, `OWNER_AGENT`.
- `an expired PENDING_OWNER is 409 OFFER_EXPIRED`: offer 123 → 409, still `PENDING_OWNER`.
- `a DRAFT is 409 OFFER_NOT_OPEN`: offer 122 → 409, still `DRAFT`.
- `an accepted offer is 409 OFFER_NOT_OPEN`: offer 124 → 409.
- `an unknown reason` → 400; `a comment over 1000` → 400.
- `A cannot relay`: `userId = 11` → 403; `the buyer` (`userId = 13`, `E_SIGNATURE`) → 403; an admin → 403; anonymous → 401; another tenant → 404.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OwnerDeclineOfferEndpointTest,RelayOfferDeclineEndpointTest'`
Expected: FAIL — the routes and the methods do not exist.

- [ ] **Step 3: Implement the two refusals**

`validateDecline(request)`: `if (request.reason == OfferRejectionReason.UNKNOWN) throw BadRequestException(Error(HTTP_INVALID_PARAMETER, Parameter(name = "reason", type = PARAMETER_TYPE_PAYLOAD)))`. The comment is bean-validated by `@Valid`; the service trims and blanks to null.

```kotlin
/**
 * PENDING_OWNER → REJECTED: 404 OFFER_NOT_FOUND, 409 OFFER_NOT_PENDING_OWNER, 409 OFFER_EXPIRED, 400
 * HTTP_INVALID_PARAMETER (reason UNKNOWN), 400 OFFER_CONSENT_REQUIRED, 409 OFFER_TERMS_MISMATCH. Records the owner's
 * REJECTED signature, stores the reason and comment; nothing closes. Task 8 adds the answer event and mails.
 */
@Transactional
fun ownerDecline(id: Long, request: DeclineOfferRequest): OfferEntity { ... }

/**
 * B relays the owner's refusal: SUBMITTED or PENDING_OWNER → REJECTED with answeredBy = OWNER_AGENT. Errors in order:
 * 404 OFFER_NOT_FOUND, 409 OFFER_NOT_OPEN (other states), 409 OFFER_EXPIRED (from PENDING_OWNER past the deadline),
 * 400 HTTP_INVALID_PARAMETER (reason UNKNOWN). No consent, no terms hash, no approval row: the owner did not sign.
 */
@Transactional
fun relayDecline(id: Long, request: DeclineOfferRequest): OfferEntity { ... }
```

`ownerDecline`: lock; status; expiry; `validateDecline`; evidence; owner; save approval `OWNER`/`REJECTED`; save `REJECTED` with `answeredBy = OWNER`, `answeredAt`, reason/comment. It publishes no event in this task: Task 8 adds the `OfferAnsweredEvent` publication and the mails.
`relayDecline`: lock; `status !in setOf(SUBMITTED, PENDING_OWNER)` → 409 `OFFER_NOT_OPEN`; if `PENDING_OWNER`, expiry; `validateDecline`; save `REJECTED` with `answeredBy = OWNER_AGENT`, `answeredAt`, reason/comment; no approval row and no `termsHash`/consent use. Task 8 adds its `OfferAnsweredEvent`.

- [ ] **Step 4: Add the routes**

```kotlin
@PostMapping("/{id}/owner-decline")
fun ownerDecline(@PathVariable id: Long, @RequestBody @Valid request: DeclineOfferRequest) {
    access.ensureCanAnswerAsOwner(service.findById(id))
    service.ownerDecline(id, request)
}

@PostMapping("/{id}/decline")
fun decline(@PathVariable id: Long, @RequestBody @Valid request: DeclineOfferRequest) {
    access.ensureCanRelay(service.findById(id))
    service.relayDecline(id, request)
}
```

KDoc: 401, 404, 403, then the service's 409/400.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OwnerDeclineOfferEndpointTest,RelayOfferDeclineEndpointTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/OwnerDeclineOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/RelayOfferDeclineEndpoint.sql
git commit -m "feat(server): record the offer refusals and B's relay" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 8: The outcome mails

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferAnsweredEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt` (`onAnswered`)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferAnsweredMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferMailLabels.kt` (`rejectionReason`)
- Create: `modules/ndopify-server/src/main/resources/mail/offer/accepted.mjml`, `declined.mjml`, `buyer_refused.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`sendAnsweredNotification`, and the `OfferAnsweredEvent` publication in `buyerDecline`/`ownerApprove`/`ownerDecline`/`relayDecline`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferAnsweredMailetTest.kt`, `OfferAnsweredTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferAnsweredFailureEndpointTest.kt`
- Test: extend `OwnerApproveOfferEndpointTest` (Task 6), `OwnerDeclineOfferEndpointTest` and `RelayOfferDeclineEndpointTest` (Task 7), `BuyerDeclineOfferEndpointTest` (Task 3) with their outcome-mail assertions
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListenerTest.kt` (`onAnswered`)
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/OfferAnsweredFailureEndpoint.sql`

**Interfaces:**
- Consumes: Task 3/6/7's transitions; #485's `OfferMailLabels`, `AgentConversationService`, `MandateConversationService`, `AgentMailContext`; `OfferStatus.ACCEPTED`/`REJECTED`/`REJECTED_BY_BUYER`; `OfferAnswerer.OWNER_AGENT`.
- Produces:
  - `OfferAnsweredEvent(offerId: Long, tenantId: Long)`
  - `OfferService.sendAnsweredNotification(offerId: Long)`
  - `OfferAnsweredMailet.sendToAgent(offer, agent, mandateId)` and `sendToBuyer(offer)`
  - `OfferMailLabels.rejectionReason(reason: OfferRejectionReason): String?`

- [ ] **Step 1: Write the failing tests**

`OfferAnsweredMailetTest` mirrors `MatchAnsweredMailetTest`:
- `accepted to an agent`: the recipient is the agent's party, the subject the agent conversation's, the context `accepted = true`, the property and price, `mandate_url = https://partner.ndopify.com/mandates/1`.
- `accepted to the buyer`: the recipient is Ray, the sender is A's `AgentMailContext`, the subject the search mandate conversation's, the context `accepted = true`, `agent_customer_email = true`, no `mandate_url`, no B, no buyer contact beyond the name.
- `declined to an agent`: `accepted = false`, the reason label `Conditions` and the comment `Le bail est trop long`.
- `the buyer's refusal to A`: `buyer_refused = true`, the sentence `Votre client Ray Sponsible a refusé l'offre`, the reason and comment; no mail to B or the buyer (the service selects).
- `recordRoot` on the first message of each conversation.

`OfferAnsweredTemplateTest`: render `accepted.mjml`, `declined.mjml`, `buyer_refused.mjml`; assert the French copy, the property/price/the reason/comment, the button on `mandate_url` when present and none without it.

`OfferAnsweredFailureEndpointTest` (`@MockitoBean OfferAnsweredMailet` throwing `MailSendException`) seeds offer 130 `PENDING_OWNER` on match 1: `POST /owner-approve` → 200; the offer is `ACCEPTED`, both mandates `CLOSED`, the listing `RENTED`; the failure is logged and no exception surfaces (the after-commit listener catches).

The endpoint-test extensions in this task:
- `OwnerApproveOfferEndpointTest`'s happy path: `smtp.waitForIncomingEmail(5000, 2)` — one agent mail (A == B Kim) and one buyer mail (Ray), both saying the deal is closed; the `a sale` case adds the same.
- `OwnerDeclineOfferEndpointTest`'s happy path: 2 mails (A == B Kim, buyer Ray) with the reason and comment.
- `RelayOfferDeclineEndpointTest`'s SUBMITTED relay: 3 mails (A Kim, B John, buyer Ray), the buyer's copy carrying the reason and comment; no owner mail.
- `BuyerDeclineOfferEndpointTest`: A's refusal mail to `kim.possible@gmail.com`, one only, naming the buyer and the reason; B (`john.doe@gmail.com`) gets none.

`OfferEventListenerTest`: `onAnswered` sets `TenantContext`/`KVLoggerThreadLocal`, calls `sendAnsweredNotification(130)`, removes both, catches a failure.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferAnsweredMailetTest,OfferAnsweredTemplateTest,OfferAnsweredFailureEndpointTest,OfferEventListenerTest,OwnerApproveOfferEndpointTest,OwnerDeclineOfferEndpointTest,RelayOfferDeclineEndpointTest,BuyerDeclineOfferEndpointTest'`
Expected: FAIL — the event, the mailet, the labels and the templates do not exist, and the extended endpoint tests see no mail.

- [ ] **Step 3: Implement the labels, the mailet and the templates**

`OfferMailLabels` gains:

```kotlin
fun rejectionReason(reason: OfferRejectionReason): String? = when (reason) {
    OfferRejectionReason.PRICE -> "Prix"
    OfferRejectionReason.TERMS -> "Conditions"
    OfferRejectionReason.PROPERTY_UNAVAILABLE -> "Bien indisponible"
    OfferRejectionReason.OTHER -> "Autre"
    else -> null
}
```

`OfferAnsweredMailet` (`@Service` in `offer/server/mail/`) with `tenantService`, `mailService`, `mailBodyResolver`, `agentConversationService`, `conversationService`, `customerService`, `agentService`, `listingService`, `imageService`, `listingImageService`:

```kotlin
/**
 * The deal's answer to its parties: accepted or declined to A, B and the buyer; a buyer's refusal to A only. Each
 * copy picks its template by the offer's status and names only the property, the terms, the answer and (for an agent)
 * its mandate link. A failure is logged by the caller, never fatal.
 */
@Service
class OfferAnsweredMailet(...) {
    fun sendToAgent(offer: OfferEntity, agent: AgentEntity, mandateId: Long) { ... }
    fun sendToBuyer(offer: OfferEntity) { ... }

    private fun template(offer) = when (offer.status) {
        OfferStatus.ACCEPTED -> "/mail/offer/accepted.mjml"
        OfferStatus.REJECTED_BY_BUYER -> "/mail/offer/buyer_refused.mjml"
        else -> "/mail/offer/declined.mjml"
    }
}
```

`sendToAgent` uses `AgentConversationService.of(agent.id!!, mandateId)`, recipient `agent.party`, no agent footer, `mandate_url = tenant.partnerCentralUrl/.../mandates/{mandateId}`; `sendToBuyer` uses `MandateConversationService.of(offer.searchMandateId)`, recipient the search mandate customer's party, sender `AgentMailContext.from(A)`, `AgentMailContext.customer(A, formatter)` footer, no `mandate_url`.

Context shared: `tenant_logo_url`, `tenant_name`, `recipient_name`, `listing_title`, `image_url` (cover through `MailImages`), `price_label`, `price`, `advance_rent`, `security_deposit`, `lease_term`, `deposit_amount`, `rejection_reason` (`OfferMailLabels.rejectionReason`), `comment`, `accepted` (status `ACCEPTED`), `buyer_refused` (status `REJECTED_BY_BUYER`), `mandate_url`.

Templates (all French, following `mail/offer/sheet.mjml`'s fragments):
- `accepted.mjml`: "**L'offre pour {{listing_title}} est acceptée.**", the price, "Les mandats sont clôturés et l'annonce retirée.", the `Voir le mandat` button on `mandate_url`.
- `declined.mjml`: "**L'offre pour {{listing_title}} est refusée.**", the reason `Motif : {{rejection_reason}}` and `« {{comment}} »` when present, the `Voir le mandat` button.
- `buyer_refused.mjml`: "**Votre client {{customer_name}} a refusé l'offre pour {{listing_title}}.**", the reason and comment, the `Voir le mandat` button.

- [ ] **Step 4: Implement the event and the notification**

`OfferAnsweredEvent(offerId, tenantId)` is a data class with the #485 style KDoc.

`OfferEventListener.onAnswered` mirrors `onSubmitted`; `OfferService.sendAnsweredNotification(offerId)` (transactional):

```kotlin
fun sendAnsweredNotification(offerId: Long) {
    val offer = dao.findById(offerId).orElse(null) ?: return
    when (offer.status) {
        OfferStatus.ACCEPTED, OfferStatus.REJECTED -> {
            val agentA = agentService.findById(offer.agentId)
            answeredMailet.sendToAgent(offer, agentA, offer.searchMandateId)
            if (offer.counterpartAgentId != offer.agentId) {
                answeredMailet.sendToAgent(offer, agentService.findById(offer.counterpartAgentId), offer.listingMandateId)
            }
            answeredMailet.sendToBuyer(offer)
        }
        OfferStatus.REJECTED_BY_BUYER ->
            answeredMailet.sendToAgent(offer, agentService.findById(offer.agentId), offer.searchMandateId)
        else -> return
    }
}
```

Add `eventPublisher.publishEvent(OfferAnsweredEvent(id, offer.tenantId!!))` to `buyerDecline`, `ownerApprove`, `ownerDecline` and `relayDecline`, each inside its transaction (after the save, before the close for `ownerApprove`). This is the one line Tasks 3, 6 and 7 deliberately left out.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferAnsweredMailetTest,OfferAnsweredTemplateTest,OfferAnsweredFailureEndpointTest,OfferEventListenerTest,OwnerApproveOfferEndpointTest,OwnerDeclineOfferEndpointTest,RelayOfferDeclineEndpointTest,BuyerDeclineOfferEndpointTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/main/resources/mail/offer/accepted.mjml \
  modules/ndopify-server/src/main/resources/mail/offer/declined.mjml \
  modules/ndopify-server/src/main/resources/mail/offer/buyer_refused.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/resources/db/test/offer/OfferAnsweredFailureEndpoint.sql
git commit -m "feat(server): mail the offer's answer to its parties" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 9: The expiry job

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` (`findByStatusAndExpiresAtBeforeOrderByExpiresAt`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (`expireDue`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobsTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job/ExpireOffersJobTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/offer/ExpireOffersJob.sql`

**Interfaces:**
- Consumes: #485's `OfferRepository`, `OfferStatus.PENDING_OWNER`/`EXPIRED`, `TenantService.search(true)`, `TenantContext`, `ObjectOptimisticLockingFailureException`.
- Produces:
  - `OfferRepository.findByStatusAndExpiresAtBeforeOrderByExpiresAt(status: OfferStatus, before: Date, page: Pageable): List<OfferEntity>`
  - `OfferService.expireDue(limit: Int = 100): Int`
  - `OfferJobs.expire()`

- [ ] **Step 1: Write the failing tests and the fixture**

`OfferJobsTest` mirrors `MatchJobsTest`: `expire()` runs for tenants 1 and 2 with `TenantContext` set and removed; a failing tenant does not stop the next; `TenantContext` is null after the run.

`ExpireOffersJobTest` extends `BaseEndpointIntegrationTest`, `@Sql([clean, OfferFixtures, ExpireOffersJob])`, injects `OfferJobs` and reads statuses with SQL. Seed `PENDING_OWNER` offers: 140 `expiresAt` yesterday (expires), 141 `expiresAt` tomorrow (stays), 142 `SUBMITTED` with `expiresAt` yesterday (stays: only `PENDING_OWNER`), 143 `PENDING_OWNER` `expiresAt` yesterday on tenant 2 (untouched), and 101 `PENDING_OWNER` offers with `expiresAt` yesterday (oldest first, only 100 per run). Cases:
- `expire`: `jobs.expire()`; 140 `EXPIRED` with `answeredBy = SYSTEM`, `answeredAt` non-null, no approval row; 141 `PENDING_OWNER`; 142 `SUBMITTED`; 143 tenant 2 `PENDING_OWNER`; exactly 100 of the 101 due offers expired (the oldest 100); no mail.
- `nothing left on the next run`: a second `expire()` expires the 101st and leaves `modified_at` of the first 100 unchanged.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferJobsTest,ExpireOffersJobTest'`
Expected: FAIL — the job and the query do not exist.

- [ ] **Step 3: Add the query and `expireDue`**

```kotlin
// The offers to expire: PENDING_OWNER past their deadline, oldest first (OfferService.expireDue)
fun findByStatusAndExpiresAtBeforeOrderByExpiresAt(
    status: OfferStatus,
    before: Date,
    page: Pageable,
): List<OfferEntity>
```

```kotlin
/**
 * Expires the PENDING_OWNER offers whose deadline has passed, oldest first, at most [limit] per run, each save in its
 * own transaction: a concurrent answer fails the save on its @Version and is skipped. No notification. Returns how many
 * were expired.
 */
fun expireDue(limit: Int = 100): Int {
    val now = Date(clock.millis())
    return dao.findByStatusAndExpiresAtBeforeOrderByExpiresAt(
        status = OfferStatus.PENDING_OWNER,
        before = now,
        page = PageRequest.of(0, limit),
    ).count { offer ->
        try {
            dao.save(offer.copy(status = OfferStatus.EXPIRED, answeredAt = now, answeredBy = OfferAnswerer.SYSTEM, modifiedAt = now))
            true
        } catch (ex: ObjectOptimisticLockingFailureException) {
            LOGGER.info("Offer#${offer.id} - Answered while expiring, left as is")
            false
        } catch (ex: Exception) {
            LOGGER.warn("Offer#${offer.id} - Unable to expire", ex)
            false
        }
    }
}
```

`OfferService` needs a `LOGGER` (`LoggerFactory.getLogger(OfferService::class.java)`), the `clock` it already has, and `dao.save` (Spring Data's own transaction per save; the method is not `@Transactional`).

- [ ] **Step 4: Implement the job**

`OfferJobs` mirrors `VisitJobs`:

```kotlin
@Service
class OfferJobs(
    private val service: OfferService,
    private val tenantService: TenantService,
) {
    companion object { private val LOGGER = LoggerFactory.getLogger(OfferJobs::class.java) }

    /** Expires the owner's offers past their deadline, per active tenant. */
    @Scheduled(cron = "\${ndopify.offer.expire.cron}")
    fun expire() {
        tenantService.search(true).forEach { tenant ->
            val tenantId = tenant.id!!
            try {
                TenantContext.set(tenantId)
                val count = service.expireDue()
                LOGGER.info("Tenant#$tenantId - OfferJobs.expire() completed: $count offer(s)")
            } catch (ex: Exception) {
                LOGGER.warn("Tenant#$tenantId - OfferJobs.expire() failed", ex)
            } finally {
                TenantContext.remove()
            }
        }
    }
}
```

The KDoc states the cadence, the batch and that no notification is sent.

- [ ] **Step 5: Run them and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='OfferJobsTest,ExpireOffersJobTest'`
Expected: PASS.

- [ ] **Step 6: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/job \
  modules/ndopify-server/src/test/resources/db/test/offer/ExpireOffersJob.sql
git commit -m "feat(server): expire the owner's unanswered offers" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 10: Document the answer flow

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the `offer` bullet #485 added; the scheduled-jobs list; the asynchronous-e-mails list; the lock-order paragraph)

**Interfaces:**
- Consumes: the behaviour of Tasks 1–9.
- Produces: the module instructions describe the answers, the strict close, the sweep, the expiry and the config keys.

- [ ] **Step 1: Extend the `offer` bullet**

Under #485's `offer` bullet, replace the sentence "… #493 adds the buyer/owner answers and the close; #494 the page." with:
- `POST /{id}/buyer-approve` and `/{id}/buyer-decline` (the buyer, an `E_SIGNATURE` token whose party is the search mandate's customer; `PENDING_BUYER` only; the evidence `termsHash`/`consent`/IP/user agent; a 409/400 order; the approval row).
- `POST /{id}/forward` (B: the owner's grant, `ownerEmail`, `forwardedAt`, `expiresAt = now + ndopify.offer.ttl-hours`, `PENDING_OWNER`, the owner sheet mail last in the transaction; a delivery failure rolls back and answers 5xx).
- `POST /{id}/owner-approve` (the owner, an `E_SIGNATURE` token whose party is the listing mandate's customer; `PENDING_OWNER` and not expired; the owner's approval row; then `MatchService.closeOnDeal` → `MandateService.closeDealStrict`, both mandates `CLOSED` with the same price/`dealMatchId`/`dealOfferId`, the listing `SOLD`/`RENTED`, the open visits cancelled, the competing offers closed by the sweep).
- `POST /{id}/owner-decline` and `/{id}/decline` (the owner's own refusal, or B's relay `OWNER_AGENT` with no approval row).
- The strict close's 409 order (`MATCH_NOT_ACCEPTED`, `LISTING_NOT_PUBLISHED`, `MANDATE_ALREADY_CLOSED`, `MANDATE_NOT_APPROVED`), the lock order (offer → mandates ascending → competing offers), and the sweep (`OfferMandateEventListener`, synchronous, open offers of a mandate or its listing `CLOSED` with `answeredBy = SYSTEM`, no notice).
- `OfferJobs.expire` (hourly, `ndopify.offer.expire.cron`, oldest first, 100 per run, one transaction per offer, no notification); `OFFER_EXPIRED` before the job on approve/decline.
- The answer mails (accepted/declined to A, B, buyer; a buyer's refusal to A only; after commit, never fatal) and B's notification (Telegram or e-mail, a forward link).
- The evidence: `OfferApprovalHasher`, the row's fields, the salt, and that #496 recomputes it.

- [ ] **Step 2: Extend the jobs and e-mails lists**

- In the scheduled-jobs paragraph, add `OfferJobs` (offer: `expire` hourly, see *offer*).
- In the asynchronous-e-mails paragraph, add the offer answer mails to the list, and state the send/forward mails are synchronous (the act), the outcome mails after commit.

- [ ] **Step 3: Extend the lock-order paragraph**

Add: "an offer's answer locks the offer, then its mandates in ascending id order, then the competing offers through the `MandateClosedEvent` sweep; a failed close rolls the accepted offer back to `PENDING_OWNER`."

- [ ] **Step 4: Check the paragraphs against the code**

Run: `cd modules/ndopify-server && grep -n "offer" -A60 CLAUDE.md | head -120`
Expected: every class, route, status set, config key and method the text names exists in the diff.

- [ ] **Step 5: Run the module's verification and commit**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS.

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): document the offer answer flow" -m "Refs #493" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

## Self-review

- **Spec coverage:** AC-1..AC-12 each map to a task and a test in the table: the buyer's answers and B's notification (Task 3), the forward/grant/snapshot/deadline/mail/rollback (Task 4), the owner's acceptance and the strict close (Tasks 1 and 6), the refusals and the relay (Task 7), the expiry (Task 9), the shared grant (#485 + Task 4), the access (Task 2 + each endpoint), the mails (Task 8), the locks/races (Task 1 + Task 6), the sweep (Task 5), the only-closure-path/`dealOfferId` (Task 1 + Task 10), the evidence (Task 2 + the stored-row assertions).
- **Type consistency:** `OfferEntity`/`OfferApprovalEntity` field names are #485's; `ensureStatus`/`verifyEvidence`/`saveApproval` are used unchanged by all transitions; `OfferAnsweredEvent` and `OfferSubmittedEvent` carry `(offerId, tenantId)`; `OfferJobs.expire()` calls `expireDue()` with its default limit; `MatchService.closeOnDeal` and `MandateService.closeDealStrict` take the same `Money`/ids.
- **Review Focus:** each of the nine conditions has a task whose tests pin the observable half; the DB-level deadlock detection is the one condition only the concurrency test and the lock-order review can prove.
- **Proportion:** the body is the state machine, the error codes and the tests; no production method body is transcribed beyond the hasher's joined string, the close's lock order and the sweep's query, which the tests cannot determine.
