# The Listing's Agent cancels an unsigned Lease agreement, and a fall-through cancels one: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-008
**Story:** [#936](https://github.com/wutsi/ndopify-mono/issues/936) (`UI: yes`)
**Base:** 4efdfc7114a8c4a7d322b537c283868cf5cd76ac
**Builds on:** none
**Stands on:** merged #934 and #935 (the Lease agreement's draft/edit and send/sign/expiry work, its pages and the sandbox fixtures), whose merged code and copy this plan builds on; no open blocker remains.
**Prototype (approved):** reused from PRD-008 — [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate.html`](../prd/008-lease-agreement/prototype/partner-central/mandate.html) (*Contrat de bail* section: cancelled; hidden outside Under offer), [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html`](../prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html) (cancelled state, cancellation confirmation, cancelled flash), [`.bir/prd/008-lease-agreement/prototype/esignature/sign.html`](../prd/008-lease-agreement/prototype/esignature/sign.html) (unavailable when cancelled); delta: none

**Goal:** The listing Agent cancels an unsigned Lease agreement from its page's danger zone after a server-rendered confirmation, sees the cancelled state on the agreement page and the mandate page's section, and can create a new agreement while the deal stays Under offer; a declared fall-through cancels an unsigned Lease agreement in the same transaction and leaves a signed one alone; Closing neither creates nor requires one; the parties' signature links show the e-signature portal's existing unavailable state.

**Architecture:** `ndopify-server` reuses the existing Contract `CANCELLED` status: `ContractService` gains the locked "cancel a lease agreement" transition and the ids of an Offer's unsigned (DRAFT/PENDING_SIGNATURE) lease contracts; `LeaseAgreementService` gains `cancel` with the listing Agent's existing eligibility/access checks and `LeaseAgreementEndpoints` the route `POST /v1/lease-agreements/{id}/cancel`; `OfferFallThroughService.fallThrough` cancels the accepted Offer's unsigned lease agreements in the same transaction, after locking the Offer and each unsigned lease contract before both mandates. `ndopify-partner-central` adds the client call, the `cancellable` rule, the cancelled section/page rendering and the danger zone with its `?cancel=1` confirmation. `ndopify-sandbox` adds a cancelled lease agreement fixture (`/mandates/3025`, `ctr-lease-3025`) and the cancel route, answered without changing the world. No `ndopify-dto` or `ndopify-esignature` change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS; `kotlin.test`, `mockito-kotlin`, `MockRestServiceServer`, standalone `MockMvc`, jsoup, JUnit 5 (`@SpringBootTest` in the sandbox).

**Spec:** the enriched body of story #936 (AC1–AC8, Decisions of 2026-12-29, assumptions and out of scope) and the approved PRD-008 prototype. Paths are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` | Add `cancelLeaseAgreement(contractId)` and `findUnsignedLeaseAgreementIdsForOffer(offerId)` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/LeaseAgreementService.kt` | Add `cancel(leaseId)` using the shared eligibility/access/lock checks |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/LeaseAgreementEndpoints.kt` | Add `POST /v1/lease-agreements/{id}/cancel` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFallThroughService.kt` | Inject `ContractService`; cancel the accepted Offer's unsigned lease agreements in `fallThrough` |
| `modules/ndopify-server/src/test/resources/openapi/routes.txt` | Refresh with `OpenApiRoutesTest` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/LeaseAgreementCancellationEndpointTest.kt` | New: AC1 and AC3, on the shared `LeaseAgreementEndpoint.sql` fixture |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/FallThroughOfferLeaseAgreementEndpointTest.kt` | New: AC4 |
| `modules/ndopify-server/src/test/resources/db/test/offer/FallThroughOfferLeaseAgreementEndpoint.sql` | New fixture |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/CloseOfferLeaseAgreementEndpointTest.kt` | New: AC5 |
| `modules/ndopify-server/src/test/resources/db/test/offer/CloseOfferLeaseAgreementEndpoint.sql` | New fixture |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLeaseAgreementClient.kt` | Add `cancel(leaseId)` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementRules.kt` | Add `cancellable(contract)` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementOutcomes.kt` | Add the `cancelled` outcome |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementViews.kt`, `LeaseAgreementView.kt` | Section `CANCELLED` state; agreement page `cancelled` panel, `cancellable`, `cancelOpen` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementController.kt` | `?cancel=1` on the agreement page and `POST .../{leaseId}/cancel` |
| `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` | Comment update: the *Contrat de bail* section renders the cancelled view through `LeaseSectionView`; no markup or action change |
| `modules/ndopify-partner-central/src/main/resources/templates/mandate/lease-agreement.html` | Cancelled flash, cancelled panel, danger zone and confirmation |
| `docs/prototype/partner-central/v2/mandate.html`, `mandate/lease-agreement.html`, `assets/js/lease.js`, `README.md` | Fold only the #936 delta of the approved prototype |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt`, `SandboxListings.kt`, `SandboxVisitsAndOffers.kt`, `SandboxLeaseAgreements.kt` | The cancelled fixture `/mandates/3025` with its listing, Offer, search mandate and lease Contract |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/LeaseAgreementEndpoints.kt` | Add `POST /v1/lease-agreements/{id}/cancel` |
| Tests | `LeaseAgreementCancellationEndpointTest`, `FallThroughOfferLeaseAgreementEndpointTest`, `CloseOfferLeaseAgreementEndpointTest`, `NdLeaseAgreementClientTest`, `LeaseAgreementRulesTest`, `LeaseAgreementViewsTest`, `LeaseAgreementControllerTest`, `LeaseAgreementTemplateTest`, `MandateControllerTest`, `MandateTemplateTest`, `page-scripts.test.mjs`, `LeaseAgreementEndpointsTest`, `ContractEndpointsTest`, `ESignaturePageReadsTest`, `MandatePageReadsTest`, `SandboxMandatesTest`, `SandboxListingsTest`, `SandboxVisitsAndOffersTest`, `ServerRouteParityTest` |

## Global Constraints

- **API-3, API-4, API-6, API-8.** No DTO or schema change: cancellation reuses `ContractStatus.CANCELLED` and the existing `LEASE_AGREEMENT_NOT_FOUND`, `CONTRACT_CANCELLED`, `CONTRACT_EXPIRED` and `CONTRACT_ALREADY_SIGNED` codes, each with its one meaning and documented check order. The new route `POST /v1/lease-agreements/{id}/cancel` is documented in its KDoc's check order and in `routes.txt`; a second cancel of an already cancelled agreement answers 409 `CONTRACT_CANCELLED` (a guarded state transition, never a second write).
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7.** Cancelling is the listing mandate's Agent only (never an admin, the Owner, the Renter or another Agent); 404 before 403; tests call the new route without credentials (401), as another Agent, an admin, the Owner, the Renter and from another Tenant.
- **SEC-1, SEC-2, SEC-4, SEC-5.** The cancel route takes no body and validates nothing from the client; a refusal names its error code, never internals or a value; proof of identity numbers and contact details never reach a log, an error message, an e-mail subject or body.
- **PRIV-1, PRIV-2, PRIV-6, PRIV-13, PRIV-19.** No new personal data: cancellation stores no new field; the Contract read keeps its Contract-party and read-only-admin access; sandbox fixtures are visibly fictitious (`FICTIF-…`, `@demo.invalid`, `(démo)`).
- **TEN-1, TEN-2, TEN-5, TEN-6.** All reads and writes stay tenant-scoped through the existing entities and repositories; another Tenant's lease agreement answers 404; an endpoint test proves it; the new fixture belongs to tenant 1.
- **DEEP-5, KISS-1, KISS-5, DRY-1, SOC-1, SOC-4.** The listing Agent gate and deal eligibility stay in `LeaseAgreementService`'s one shared check (reused by the reads, send and cancel); the contract status transition stays in `ContractService`; the fall-through and its lock order stay in `OfferFallThroughService`; the cancelled labels stay once in `LeaseAgreementViews`.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing test first; every criterion has an `AC<n>` test at its level: server rules through endpoint tests, Partner Central through standalone `MockMvc`/Thymeleaf/jsoup/rules tests, sandbox through `@SpringBootTest`.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, A11Y-5, DS-1, DS-2, DS-3, DS-4, DS-5, DS-6.** Every state and action is server-rendered and works without JavaScript; French copy from the approved prototype; dates and amounts through `TenantFormatter`; the danger zone keeps its heading and anchor, the confirmation is a warning block whose way back (`btn btn--outline`) comes first and whose submit is `btn btn--danger`, full width below 640 px (#628); reuse the shipped `section`, `mandate-panel__title`, `mandate-panel__actions`, `mandate-close__buttons`, `alert`, `status-tag`, `btn` and `lease-flash` classes — no new component, token or CSS.
- **Exact copy:** *Contrat de bail*; *Annuler le contrat de bail*; "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive."; "Le contrat de bail sera annulé et les parties ne pourront plus le signer."; *Retour*; *Confirmer l'annulation*; "Contrat de bail annulé"; "Les parties ne peuvent plus le signer."; "Contrat de bail annulé."; *Annulé*; *Non signé*; *Créer le contrat de bail*; *Ouvrir le contrat de bail*; *Brouillon*; *En attente de signature*; *Signé*; *Expiré*; the e-signature portal's existing *Contrat indisponible* / "Contrat annulé" / "Plus rien à signer." (unchanged); the Lease agreement is named by its number alone (`BAIL-xxxx`), never *Contrat de bail n° BAIL-xxxx*; *Carte nationale d'identité* in full, never *CNI*.
- **Do not change:** creating, filling, sending, signing, expiry and renewal of the Lease agreement (#934/#935); the *Contrat de bail* template and contract e-mails; the e-signature portal (`ndopify-esignature`) — its cancelled unavailable state already ships; closing (`OfferCloseService`) and its mandates/listing effects; the visit fee (off, #886); `GLOSSARY.md`; any existing busy-Agent persona state.

## Review Focus

- **Cancellable means unsigned, not unsigned-and-unmodified.** A `DRAFT` or `PENDING_SIGNATURE` Lease agreement is cancellable even with one party signed; `SIGNED`, `EXPIRED` and `CANCELLED` refuse with `CONTRACT_ALREADY_SIGNED`, `CONTRACT_EXPIRED` and `CONTRACT_CANCELLED`. The danger zone appears on all three unsigned states and never on signed, expired or cancelled. A signed agreement is never cancelled, by the route or by a fall-through.
- **Access and eligibility, locked.** `LeaseAgreementService.cancel` follows the reads'/send's order and shared check through the existing `loadEligible`, `targetOf` and `lockLease` helpers: 401; 404 `LEASE_AGREEMENT_NOT_FOUND` (unknown, another Tenant, non-lease Contract, missing lease row); 403 `MANDATE_ACCESS_DENIED` (another Agent, admin, Owner, Renter); 400 `MANDATE_NOT_LISTING`; 409 `LEASE_AGREEMENT_NOT_ALLOWED` (sale, Offer without lease term); 409 `MANDATE_NOT_UNDER_OFFER` (mandate left Under offer, Offer closed or no longer current accepted); then the closed-contract codes. `lockLease` locks the Contract then the mandate and re-checks before writing; nothing is written on a refusal. It never calls `ensureLeaseEditable`: an awaiting agreement with one party signed is cancellable.
- **Fall-through transaction and lock order.** `OfferFallThroughService.fallThrough` runs in one transaction: after locking the Offer and validating it, it locks and cancels each unsigned (`DRAFT`/`PENDING_SIGNATURE`) lease Contract of that Offer **before** locking both mandates ascending; the Offer → contract → mandates order matches the cancel route's contract → mandate order, so they cannot deadlock. It calls `ContractService.cancelLeaseAgreement`, never the existing mandate `ContractService.cancel(id)` which also cancels a `SIGNED` contract. A `returnToApproved` refusal rolls the lease cancellation back; a signed, expired or cancelled lease agreement is untouched; no e-mail or event.
- **Cancelled rendering and confirmation.** The mandate section shows *Annulé* (neutral), the number alone, *Non signé* tags, no signed rows, and both *Créer le contrat de bail* and *Ouvrir le contrat de bail* — never a cancel action. The agreement page shows *Annulé*, the cancelled panel, *Non signé*, no *Modifier*/send/resend/signed copy/cancel action, and ignores `?cancel=1` when not cancellable. The danger zone and confirmation post as plain forms: `GET ...?cancel=1#cancel-title` opens the warning block, `POST .../cancel` redirects to the agreement page with the success flash "Contrat de bail annulé.", a refusal (403/404/409) lands on the mandate page with the existing *changed* warning, a 5xx/network failure keeps the error outcome on the agreement page.
- **Signature link and privacy.** A cancelled agreement's parties reach the e-signature portal's existing `BLOCKED_CANCELLED` state (`Contrat annulé` / "Plus rien à signer."), never a 500 or a sign step, with no `ndopify-esignature` change. No proof of identity number or contact detail appears in a log, an error or an e-mail; the Contract read keeps its existing access.
- **Sandbox immutability and route parity.** New fixture `3025`/`5121`/`9009`/`3026`/`ctr-lease-3025` (`BAIL-<year>-000006`, `CANCELLED`) is synthetic, dated from the world start, appended to the busy Agent's book without changing existing persona states; `POST /v1/lease-agreements/{id}/cancel` answers the server's codes and 200 without changing the world; the contract party reads `ctr-lease-3025`; every route is in `routes.txt`.

---

### Task 1: Cancel an unsigned Lease agreement (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/LeaseAgreementService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/LeaseAgreementEndpoints.kt`
- Test: create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/LeaseAgreementCancellationEndpointTest.kt`, on the shared `modules/ndopify-server/src/test/resources/db/test/offer/LeaseAgreementEndpoint.sql` fixture (#934/#935)
- Refresh: `modules/ndopify-server/src/test/resources/openapi/routes.txt`

**Interfaces:**
- Produces `ContractService.cancelLeaseAgreement(contractId: String): ContractEntity`: under the contract lock (`findByIdForUpdate`), 404 `LEASE_AGREEMENT_NOT_FOUND` unless the Contract is a `LEASE_AGREEMENT` with a lease row (the type check and `leaseDao.findById` of `updateLeaseAgreement`, both throwing its private `leaseNotFound()`); `ensureNotClosed(contract)` (409 `CONTRACT_EXPIRED`, `CONTRACT_CANCELLED`, `CONTRACT_ALREADY_SIGNED`); saves and returns the Contract with `status = ContractStatus.CANCELLED`. No other field changes, no event, no e-mail. It is not the existing `cancel(id)` (the mandate cancellation, which also cancels a `SIGNED` contract).
- Produces `ContractService.findUnsignedLeaseAgreementIdsForOffer(offerId: Long): List<String>`: `leaseDao.findContractIdsByOfferIdAndStatusIn(offerId, listOf(ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE))` (the repository method #934 added).
- Produces `LeaseAgreementService.cancel(leaseId: String): ContractEntity`: `@Transactional`; `val ctx = loadEligible(leaseId)` (the #935 loader: 404 `LEASE_AGREEMENT_NOT_FOUND`, 403 `MANDATE_ACCESS_DENIED`, 400 `MANDATE_NOT_LISTING`, 409 `LEASE_AGREEMENT_NOT_ALLOWED`, 409 `MANDATE_NOT_UNDER_OFFER` including the Offer-is-current-accepted check); then `lockLease(targetOf(ctx))` (locks the Contract then the mandate, re-checks access/eligibility/current accepted Offer under the locks); then `contractService.cancelLeaseAgreement(leaseId)`. Logs only ids and statuses.
- Produces `LeaseAgreementEndpoints`: `@PostMapping("/v1/lease-agreements/{id}/cancel") fun cancel(@PathVariable id: String)` returning Unit (200), calling `service.cancel(id)`; KDoc lists the errors in the send's order: `401` → `404 LEASE_AGREEMENT_NOT_FOUND` → `403 MANDATE_ACCESS_DENIED` → `400 MANDATE_NOT_LISTING` → `409 LEASE_AGREEMENT_NOT_ALLOWED` (sale) → `409 MANDATE_NOT_UNDER_OFFER` → `409 LEASE_AGREEMENT_NOT_ALLOWED` (no lease term) → `409 CONTRACT_CANCELLED`/`CONTRACT_EXPIRED`/`CONTRACT_ALREADY_SIGNED`.
- Consumes #934/#935: `LeaseAgreementRepository.findContractIdsByOfferIdAndStatusIn`, `LeaseAgreementService.loadEligible` / `targetOf` / `lockLease`, `ContractService.findByIdForUpdate`, its private `ensureNotClosed` and `leaseNotFound`, `MandateService.findById(id, forUpdate = true)` through `lockLease`.

**Steps:**
- [ ] **Step 1: Write `LeaseAgreementCancellationEndpointTest` first** on the shared `LeaseAgreementEndpoint.sql` fixture (`@Sql` `clean.sql` and `LeaseAgreementEndpoint.sql`, as `GetLeaseAgreementEndpointTest` does). Its tenants 1 and 2, users 11 (listing Agent, agent 20), 12 (another Agent), 13 (Owner), 14 (Renter), admin, and contracts already cover every case: mandate `3014` Under offer (listing `5114`, accepted Offer `9004`) with `ctr-lease-3014` (`DRAFT`); mandate `3027` with `ctr-lease-3027` (`PENDING_SIGNATURE`, none signed); mandate `3030` with `ctr-lease-3030` (`PENDING_SIGNATURE`, Owner signed); mandate `3028` with `ctr-lease-3028` (`SIGNED`); mandate `3026` with `ctr-lease-3026` (`EXPIRED`); mandate `3041` with `ctr-lease-3041` (`CANCELLED`, Offer `9007`); the refusal ids `ctr-lease-empty` (lease row missing), `ctr-3014` (non-lease Contract), `ctr-lease-9` (tenant 2), `ctr-lease-3033` (search mandate), `ctr-lease-3034` (sale listing mandate), `ctr-lease-3019` (accepted Offer `9005` without a lease term), `ctr-lease-3035` (mandate `3016` `APPROVED`) and `ctr-lease-3036` (Offer not the mandate's current accepted one). Close an Offer or move a mandate in-test where needed, as `GetLeaseAgreementEndpointTest` does (`UPDATE T_OFFER SET closed_at = NOW() WHERE id = 9004`; `UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 3014`). Cover:
  - **AC1** — `POST /v1/lease-agreements/{id}/cancel` as the listing Agent returns 200 for `ctr-lease-3014`, `ctr-lease-3027` and `ctr-lease-3030`; each reloaded Contract is `CANCELLED` with its number, parties, fields, `contentUrl`, `contentHash`, `signatureDeadline` and `version` unchanged; GreenMail receives no e-mail; after cancelling, `POST /v1/lease-agreements/{id}` (update) and `POST /v1/lease-agreements/{id}/send` answer 409 `CONTRACT_CANCELLED` and nothing is written; `GET /v1/lease-agreements/{id}` returns the Contract in `CANCELLED`, and `GET /v1/contracts/{id}` as a Contract party returns `CANCELLED` (what the e-signature portal renders).
  - **AC1** — the closed states: `ctr-lease-3028` → 409 `CONTRACT_ALREADY_SIGNED`, `ctr-lease-3026` → 409 `CONTRACT_EXPIRED`, `ctr-lease-3041` → 409 `CONTRACT_CANCELLED`; each leaves the Contract's status and fields unchanged.
  - **AC1** — access and eligibility in order: 401 without a token; 404 `LEASE_AGREEMENT_NOT_FOUND` for an unknown id, another Tenant's lease Contract, a non-lease Contract id and a lease Contract whose lease row is missing; 403 `MANDATE_ACCESS_DENIED` for another Agent, the admin, the Owner and the Renter; 400 `MANDATE_NOT_LISTING` for a search mandate lease Contract; 409 `LEASE_AGREEMENT_NOT_ALLOWED` for a sale listing mandate or an accepted Offer without a lease term; 409 `MANDATE_NOT_UNDER_OFFER` when the mandate is `APPROVED`, `CLOSED` or `CANCELLED`, when the Offer is closed, or when the Offer is no longer the mandate's current accepted one; nothing is written on each refusal.
  - **AC3** — a new Lease agreement may follow a cancellation: for mandate `3041` (only a `CANCELLED` lease agreement on its accepted Offer), `POST /v1/mandates/3041/lease-agreement` as its listing Agent returns 200 with a new `leaseAgreementId`, and reloading shows a new `DRAFT` `LEASE_AGREEMENT` Contract with a new `BAIL-…` number for that Offer, now the section's agreement.
  - Name the tests with their `AC<n>` labels (`AC1 - …`, `AC3 - …`).
- [ ] **Step 2: Add `ContractService.cancelLeaseAgreement` and `findUnsignedLeaseAgreementIdsForOffer`** as in *Interfaces*. `cancelLeaseAgreement` calls `findByIdForUpdate`, refuses a non-`LEASE_AGREEMENT` or missing lease row with the private `leaseNotFound()`, calls the private `ensureNotClosed(contract)` and saves `status = ContractStatus.CANCELLED`. Never route it through the existing `cancel(id)`.
- [ ] **Step 3: Implement `LeaseAgreementService.cancel` and the route.** `@Transactional`: `loadEligible(leaseId)`, then `lockLease(targetOf(ctx))`, then `contractService.cancelLeaseAgreement(leaseId)`; do not call `ensureLeaseEditable` (a one-signed awaiting agreement is cancellable); add `POST /v1/lease-agreements/{id}/cancel` to `LeaseAgreementEndpoints` with its KDoc check order; refresh `routes.txt` with `mvn -Pfast -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false`.
- [ ] **Step 4:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='LeaseAgreementCancellationEndpointTest,CreateLeaseAgreementEndpointTest,UpdateLeaseAgreementEndpointTest,SendLeaseAgreementEndpointTest,GetLeaseAgreementEndpointTest,GetMandateLeaseAgreementEndpointTest'` with the local MySQL and SMTP. Expected: green.

---

### Task 2: Fall-through cancels an unsigned Lease agreement, Closing leaves it alone (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferFallThroughService.kt`
- Test: create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/FallThroughOfferLeaseAgreementEndpointTest.kt`, `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/CloseOfferLeaseAgreementEndpointTest.kt`, and their fixtures `modules/ndopify-server/src/test/resources/db/test/offer/FallThroughOfferLeaseAgreementEndpoint.sql`, `CloseOfferLeaseAgreementEndpoint.sql`

**Interfaces:**
- `OfferFallThroughService(private val dao: OfferRepository, private val mandateService: MandateService, private val access: OfferAccessService, private val contractService: ContractService, private val em: EntityManager, private val clock: Clock)`; in `fallThrough`, after the version/reason/comment validation and before the mandate lock loop:
  ```kotlin
  contractService.findUnsignedLeaseAgreementIdsForOffer(offer.id!!)
      .forEach { contractService.cancelLeaseAgreement(it) }
  ```
  The method stays one `@Transactional`: a refusal by `returnToApproved` rolls the cancellations back. `contractService.cancelLeaseAgreement` locks each unsigned Contract after the Offer and before the two mandates, which stay locked in ascending order. Update the method's KDoc: cancels the accepted Offer's unsigned (`DRAFT`/`PENDING_SIGNATURE`) Lease agreements in the same transaction; a `SIGNED`, `EXPIRED` or `CANCELLED` one is untouched. Never call the existing mandate `contractService.cancel(id)`: it also cancels a `SIGNED` contract.
- Consumes: `ContractService.findUnsignedLeaseAgreementIdsForOffer` and `ContractService.cancelLeaseAgreement(id)` (Task 1).
- No change to `OfferCloseService`: closing neither reads nor writes `T_LEASE_AGREEMENT`.

**Steps:**
- [ ] **Step 1: Write `FallThroughOfferLeaseAgreementEndpointTest` first** (extend `AbstractOwnerAnswerEndpointTest` as `FallThroughOfferEndpointTest` does, `@Sql` its full list — `clean.sql`, `OfferEndpoint.sql`, `AnswerOfferEndpoint.sql`, `HandoffOfferEndpoint.sql`, `OwnerAnswerEndpoint.sql`, `FallThroughOfferEndpoint.sql` — plus `FallThroughOfferLeaseAgreementEndpoint.sql`): the fixture adds a lease Contract `ctr-lease-6006` (`LEASE_AGREEMENT`, `PENDING_SIGNATURE`, Owner signed, Renter pending) with its lease row on accepted Offer `6006`, its Owner/Renter/Agent parties and its lease fields. Cover:
  - **AC4** — `declares` on `6006`: POST `/v1/offers/6006/fall-through` as the search Agent returns 200; `ctr-lease-6006` reloads `CANCELLED`; the Offer records `FALL_THROUGH`; mandates `1` and `20` return `APPROVED`.
  - **AC4** — a draft lease agreement (`UPDATE T_CONTRACT SET status = 'DRAFT'`, unsigned) is cancelled the same way.
  - **AC4** — a signed lease agreement (`UPDATE T_CONTRACT SET status = 'SIGNED', signed_at = …, valid_from = …, valid_until = …`): the fall-through returns 200 and the Contract stays `SIGNED` with its dates and signed copy unchanged.
  - **AC4** — an expired and an already cancelled lease agreement stay `EXPIRED` / `CANCELLED`.
  - **AC4** — a refused fall-through rolls the cancellation back: set the listing mandate `20` to `APPROVED`, call fall-through → 409 `MANDATE_NOT_UNDER_OFFER`, and `ctr-lease-6006` is still `PENDING_SIGNATURE`.
  - A `GET /v1/lease-agreements/ctr-lease-6006` after the fall-through reads 409 `MANDATE_NOT_UNDER_OFFER` as the listing Agent — user 12 / agent 30 (mandate `20`'s agent), already in the fixtures; the search Agent is user 11 / agent 20.
- [ ] **Step 2: Write `CloseOfferLeaseAgreementEndpointTest` first** (`AuthorizationAwareEndpointIntegrationTest` as `OfferCloseEndpointTest` does, `@Sql` `clean.sql`, `OfferEndpoint.sql`, `HandoffOfferEndpoint.sql`, `CloseOfferEndpoint.sql` plus `CloseOfferLeaseAgreementEndpoint.sql`): fixture adds a `SIGNED` lease Contract `ctr-lease-6300` with its parties, lease row and `signedContentUrl` on accepted Offer `6300`. Cover:
  - **AC5** — closing `6300` returns 200; both mandates are `CLOSED`, the listing is `RENTED`, and `ctr-lease-6300` stays `SIGNED` with its `signedContentUrl` unchanged; no `T_LEASE_AGREEMENT` row is added (`SELECT COUNT(*) FROM T_LEASE_AGREEMENT` before and after).
  - **AC5** — with no lease agreement (delete the fixture's lease rows and Contract in the test), closing `6300` still returns 200: no Lease agreement is required.
  - Name the tests with their `AC<n>` labels (`AC5 - …`).
- [ ] **Step 3: Implement the `OfferFallThroughService` change** as in *Interfaces*; update its class KDoc and `fallThrough` KDoc.
- [ ] **Step 4:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='FallThroughOfferEndpointTest,FallThroughOfferLeaseAgreementEndpointTest,OfferCloseEndpointTest,CloseOfferLeaseAgreementEndpointTest'` with the local MySQL and SMTP. Expected: green.

---

### Task 3: Partner Central cancelled state, danger zone and confirmation — and fold the #936 prototype delta (`ndopify-partner-central`)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLeaseAgreementClient.kt`
- Modify: `.../npc/ui/mandate/LeaseAgreementRules.kt`, `LeaseAgreementOutcomes.kt`, `LeaseAgreementViews.kt`, `LeaseAgreementView.kt`, `LeaseAgreementController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`, `templates/mandate/lease-agreement.html`
- Fold: `docs/prototype/partner-central/v2/mandate.html`, `mandate/lease-agreement.html`, `assets/js/lease.js`, `README.md`
- Tests: extend `.../npc/client/ndopify/NdLeaseAgreementClientTest.kt`, `.../npc/ui/mandate/LeaseAgreementRulesTest.kt`, `LeaseAgreementViewsTest.kt`, `LeaseAgreementControllerTest.kt`, `LeaseAgreementTemplateTest.kt`, `MandateControllerTest.kt`, `MandateTemplateTest.kt`, `src/test/js/page-scripts.test.mjs`

**Interfaces:**
- `NdLeaseAgreementClient.cancel(leaseId: String)`: `POST /v1/lease-agreements/{id}/cancel`, bodiless 200; a 4xx propagates `HttpClientErrorException` (as #935's `send`).
- `LeaseAgreementRules.cancellable(contract: Contract?): Boolean`: true when `contract?.status` is `ContractStatus.DRAFT` or `ContractStatus.PENDING_SIGNATURE` (regardless of a party's signature), false for `SIGNED`, `EXPIRED`, `CANCELLED`, `UNKNOWN` or null. KDoc says why it differs from #935's `editable` (which refuses a signature): the danger zone stays while the agreement is unsigned.
- `LeaseAgreementOutcomes`: add `const val CANCELLED = "cancelled"` and include it in `OUTCOMES` (so `show` picks up the redirect's flash attribute); `text(CANCELLED)` = "Contrat de bail annulé.", `style(CANCELLED)` = `"success"` (the `alert--success` flash of the prototype).
- `LeaseAgreementViews`: add `CANCELLED_TAG = LeaseTagView("Annulé", "neutral")` and `PANEL_CANCELLED = "cancelled"`; make `UNSIGNED_TAG = LeaseTagView("Non signé", "neutral")` so the cancelled (and expired) party tags carry the neutral tone AC3 names. `section(...)`: add `CANCELLED` to `SUPPORTED_STATUSES` and `statusTag`; for `CANCELLED` return `tag = CANCELLED_TAG`, the number alone, the Owner and Renter names with `UNSIGNED_TAG`, no *Signé le* row, `openUrl` set and `canCreate = true` (a cancelled or expired one allows a new agreement); `null` stays only for an unexpected or missing read. `DRAFT`/`PENDING_SIGNATURE`/`SIGNED`/`EXPIRED` states from #935 are unchanged.
- `LeaseAgreementViews.agreementView(..., outcome: String? = null, cancel: String? = null)` and `LeaseAgreementView`: status `CANCELLED` gives `tag = CANCELLED_TAG`, the `cancelled` panel and the parties tagged `UNSIGNED_TAG`; add `cancellable: Boolean` (`LeaseAgreementRules.cancellable(contract)`) and `cancelOpen: Boolean` (`cancel == "1" && cancellable`) to the view; `editable`/`sendable` stay false for `CANCELLED`. An `UNKNOWN` or missing status stays `PANEL_UNAVAILABLE`.
- `LeaseAgreementController`:
  - `GET /mandates/{id}/lease-agreement/{leaseId}` takes `@RequestParam(name = "cancel", required = false) cancel: String?` and passes `cancel` to `agreementView` (the flag is ignored unless `cancellable`); the existing flash lookup over `LeaseAgreementOutcomes.OUTCOMES` renders the `cancelled` flash.
  - `POST /mandates/{id}/lease-agreement/{leaseId}/cancel`: parse `id`/`leaseId` defensively as #934 (unusable → `redirect:/`); load `leaseClient.get(leaseId)`: 403/404/409 → `redirect:/mandates/{id}` with `MandateController.OUTCOME = MandateController.CHANGED`, 5xx/network → `redirect:/mandates/{id}/lease-agreement/{leaseId}` with outcome `error`; a null contract takes the send's `changed(mandateId, redirect)` to the mandate page; if `!LeaseAgreementRules.cancellable(contract)`, redirect the agreement page with flash outcome `changed` (no cancel call); otherwise call `leaseClient.cancel(leaseId)`: 200 → redirect the agreement page with flash outcome `cancelled`; 403/404/409 → `redirect:/mandates/{id}` with `MandateController.CHANGED`; 5xx/network → agreement page with outcome `error`. Log only statuses and error codes.
- Templates:
  - `mandate/lease-agreement.html`: the existing generic flash block already renders `LeaseAgreementOutcomes.CANCELLED` (`alert alert--success lease-flash`, `role="status"`, `tabindex="-1"`); add the `cancelled` panel (`mandate-panel`, title "Contrat de bail annulé", "Les parties ne peuvent plus le signer.") and the danger zone (bottom section, `th:if="${view.cancellable}"`) with heading `Annuler le contrat de bail` (`id="cancel-title" tabindex="-1"`), the warning "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive.", the action link *Annuler le contrat de bail* (`btn btn--danger`, to `?cancel=1#cancel-title`) when `!cancelOpen`, and when `cancelOpen` a `form.alert--warning` posting to `/mandates/{id}/lease-agreement/{leaseId}/cancel` with the warning icon, "Le contrat de bail sera annulé et les parties ne pourront plus le signer.", *Retour* (`btn btn--outline`, first, back to the agreement page) and *Confirmer l'annulation* (`btn btn--danger`, submit); no `alert__title` inside the danger zone heading (#628). The `Annulé` tag (neutral) and party tags come from the view; no *Modifier*, send/resend, signed copy or cancel action when `CANCELLED`. Update the template comment that says no cancellation action (#936).
  - `mandate.html`: no markup change beyond its comment: the *Contrat de bail* section already renders `lease.tag`, `lease.ownerTag`, `lease.renterTag`, `lease.canCreate`, `lease.openUrl` and the signed rows from `LeaseSectionView`, so the cancelled view shows *Annulé*, the number alone, Owner and Renter *Non signé*, no *Signé le* row, both *Créer le contrat de bail* (to `/mandates/{id}/lease-agreement/new`) and *Ouvrir le contrat de bail* (to the agreement page), and no cancel action; the section stays absent for a mandate not Under offer (including after a fall-through).
- Exact copy as in *Global Constraints*; no new CSS or JS state in production (`lease.js` and `lease.css` are unchanged; the shipped classes cover it).
- Fold the #936 prototype delta into `docs/prototype/partner-central/v2/` from `origin/bir`'s `.bir/prd/008-lease-agreement/prototype/partner-central/`: `assets/js/lease.js`'s `STATES.cancelled` entry, the `unsigned` cancel-visibility wiring and `canCreate` for cancelled or expired (keep the baseline's `page-toolbar [data-lease-edit]` toggle, which the PRD file lacks); `mandate/lease-agreement.html`'s cancelled panel, cancelled flash, danger zone, `cancel=1` confirmation and `data-lease-cancel*` hooks (keep the baseline's `page-toolbar` and `data-lease-edit`, update its comment); update the lease-section comment in `mandate.html` (`?lease=cancelled` renders through the existing `data-lease-*` hooks and `lease.js`; no markup change); do not copy the PRD `lease.css`. In `README.md`, add a changes row for #936, a `## To review #936` section with the review URLs (`mandate.html?id=203&offers=under-offer&lease=cancelled`, `mandate/lease-agreement.html?state=draft` for the danger zone, `?state=draft&cancel=1` for the confirmation, `?state=cancelled&flash=cancelled`, `?state=signed` for no danger zone), and update the #934/#935 notes that say the cancelled state belongs to #936 (the e-signature portal's sign page stays the PRD prototype's, not folded here). Do not fold the PRD prototype's `esignature/` changes, `README.html`, `index.html` or `lease-agreement-mobile.html`.

**Steps:**
- [ ] **Step 1: Write the failing tests first.**
  - `NdLeaseAgreementClientTest` (extend): `POST /v1/lease-agreements/ctr-lease-3014/cancel`, method and URL, bodiless 200; a 4xx propagates `HttpClientErrorException`.
  - `LeaseAgreementRulesTest` (extend): `cancellable` true for `DRAFT`, `PENDING_SIGNATURE` with no signature and `PENDING_SIGNATURE` with one signing party signed; false for `SIGNED`, `EXPIRED`, `CANCELLED`, `UNKNOWN`, null.
  - `LeaseAgreementViewsTest` (extend and update): **AC3** — replace `a cancelled agreement is not shown in the section` with the cancelled section (tag *Annulé* neutral, number, Owner and Renter *Non signé*, no signed rows, `canCreate` true, `openUrl` set); the agreement view for `CANCELLED` (tag, `panel = cancelled`, *Non signé* party tags, `cancellable` false, no action flags); **AC2** — `cancellable` and `cancelOpen` on each status (`cancelOpen` false when not cancellable); the `cancelled` outcome's text and style. Update `an unexpected agreement status renders the unavailable panel` to use `UNKNOWN` only (`CANCELLED` is no longer unexpected).
  - `LeaseAgreementControllerTest` (extend and update): update `GET show renders the unavailable state for an unexpected status` to use `ContractStatus.UNKNOWN`; **AC2** — `POST /mandates/3014/lease-agreement/ctr-lease-3014/cancel` on a cancellable agreement calls `cancel` once and redirects to the agreement page with flash outcome `cancelled`; a non-cancellable status redirects to the agreement page with `changed` and calls no cancel; a server 403/404/409 redirects `/mandates/3014` with `MandateController.CHANGED`; a 5xx/network redirects the agreement page with `error`; a 5xx/409 from the initial `get` follows the same outcome rules as the send; **AC3** — `GET /mandates/3014/lease-agreement/ctr-lease-3014?cancel=1` renders the confirmation only while cancellable, and the flag is ignored on signed, expired and cancelled agreements. The existing `GET show renders each outcome flash` loop covers `CANCELLED` through `OUTCOMES`.
  - `LeaseAgreementTemplateTest` (extend and update): update the draft-page test that asserts no cancellation surface — a `DRAFT` is cancellable, so it now shows the danger zone; **AC2** — the danger zone copy and *Annuler le contrat de bail* link to `?cancel=1#cancel-title` show on `DRAFT`, `PENDING_SIGNATURE` (awaiting) and one-signed; `?cancel=1` renders the warning block "Le contrat de bail sera annulé et les parties ne pourront plus le signer." with *Retour* (outline first) and *Confirmer l'annulation* (danger submit) in a POST form to `/mandates/{id}/lease-agreement/{leaseId}/cancel`; no danger zone on `SIGNED`, `EXPIRED` or `CANCELLED`, and `?cancel=1` shows no confirmation on them; **AC3** — the `CANCELLED` page renders tag *Annulé* (neutral), the cancelled panel copy, party tags *Non signé* (neutral), the cancelled flash "Contrat de bail annulé.", and no *Modifier*, send, resend, signed copy or cancel action; **AC8** — every action is a plain link or form and `data-page` stays `lease-agreement`; save the cancelled-page fixture with `ScriptFixtures.write("lease-agreement-cancelled", page)`.
  - `MandateTemplateTest` (extend and update): replace `AC5 - a cancelled agreement renders nothing in the Contrat de bail section` with **AC3** — on a rental listing mandate Under offer with a cancelled Lease agreement, the section shows *Annulé* (neutral), the number alone, Owner and Renter *Non signé*, no *Signé le* row, both *Créer le contrat de bail* and *Ouvrir le contrat de bail*, and no cancel action; on a rental listing mandate that left Under offer by a fall-through (`APPROVED`), no section appears. `MandateControllerTest` already asserts no lease read is made for another mandate type or status; confirm it covers a mandate back to `APPROVED` (extend if it does not).
  - `page-scripts.test.mjs`: add `"lease-agreement-cancelled"` to the fixture list and a test that it loads with no script error.
- [ ] **Step 2: Implement the client, rules, outcomes, views and controller** as in *Interfaces*; `ProfileRules.header(agent, model)` on every render; log only statuses and error codes.
- [ ] **Step 3: Update the two templates** from the approved prototype using the shipped classes and copy from *Global Constraints*; Thymeleaf parser-level comments only (`<!--/* … */-->`).
- [ ] **Step 4: Fold the #936 prototype delta** into `docs/prototype/partner-central/v2/` as in *Interfaces*.
- [ ] **Step 5:** Run `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='NdLeaseAgreementClientTest,LeaseAgreementRulesTest,LeaseAgreementViewsTest,LeaseAgreementControllerTest,LeaseAgreementTemplateTest,MandateTemplateTest,MandateControllerTest,MandateEditTemplateTest,BundledAssetsTest'` and then `npm test` from `modules/ndopify-partner-central` after the Kotlin tests have written the fixtures. Expected: green.

---

### Task 4: Sandbox cancelled fixture and cancel route (`ndopify-sandbox`)

**Files:**
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt`, `SandboxListings.kt`, `SandboxVisitsAndOffers.kt`, `SandboxLeaseAgreements.kt`
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/LeaseAgreementEndpoints.kt`
- Tests: extend `.../sandbox/endpoint/LeaseAgreementEndpointsTest.kt`, `ContractEndpointsTest.kt`, `ESignaturePageReadsTest.kt`, `MandatePageReadsTest.kt`, `world/SandboxMandatesTest.kt`, `world/SandboxListingsTest.kt`, `world/SandboxVisitsAndOffersTest.kt`; `ServerRouteParityTest` compares the routes

**Interfaces:**
- World fixtures (appended to the busy Agent's book without changing any existing state; `3013`/`3014` and `3017`–`3020` stay as they are):
  - Rental listing mandate `3025`: `UNDER_OFFER`, agent the busy Agent, customer `LANDLORD_CUSTOMER` (2004), approved days ago, signed mandate Contract `ctr-3025`, accepted assignment `4025`; published rental Listing `5121` (`RENTAL`, busy Agent, mandate `3025`, rent `295_000`/month, lease term 12); accepted Offer `9009` (`OWNER_APPROVED`, `closedAt` null, listing `5121`, search mandate `3026`, price 295 000/month, advance 2, deposit 3, lease term 12).
  - Search mandate `3026`: rental search `UNDER_OFFER`, customer `TENANT_CUSTOMER` (2003, the contract-party persona), agent `OTHER_AGENT_ID` (1004, data only).
  - Lease Contract `ctr-lease-3025`: `LEASE_AGREEMENT`, number `BAIL-<year>-000006`, status `CANCELLED`, duration 12, `autoRenewal` false, `mandateId` 3025, `offerId` 9009, parties `ctr-lease-3025-owner` (`OWNER`, signing, `LANDLORD_CUSTOMER`'s party), `ctr-lease-3025-renter` (`RENTER`, signing, `TENANT_CUSTOMER`'s party), `ctr-lease-3025-agent` (`AGENT`, not signing, the busy Agent's party); lease fields with visibly fake values (`FICTIF-000201` / `FICTIF-000202` proof numbers, start date 30 days after the world start as `LocalDate`, *Habitation principale*, restrictions, the allocation defaults, a sample *Conditions particulières*); `contentUrl` null (a cancelled link never fetches content). `SandboxLeaseAgreements` adds `ctr-lease-3025` to `LEASE_CONTRACT_IDS` (so `contract(id)` and `leaseContracts()` return it; `ACTIVE_STATUSES` stays DRAFT/PENDING_SIGNATURE/SIGNED, so the cancelled agreement no longer blocks a new one), holds the fixture's source facts and lookups by mandate 3025 and lease `ctr-lease-3025`.
- `LeaseAgreementEndpoints`: add `POST /v1/lease-agreements/{id}/cancel` answering the server's checks and 200 without changing the world: 401 through the filter; 404 `LEASE_AGREEMENT_NOT_FOUND` for an unknown id; 403 `MANDATE_ACCESS_DENIED` for another persona and the contract-party persona; 200 for `ctr-lease-3014` (`DRAFT`), `ctr-lease-3017` (`PENDING_SIGNATURE`, none signed) and `ctr-lease-3018` (`PENDING_SIGNATURE`, Owner signed); 409 `CONTRACT_ALREADY_SIGNED` for `ctr-lease-3019`, `CONTRACT_EXPIRED` for `ctr-lease-3020`, `CONTRACT_CANCELLED` for `ctr-lease-3025`. It finds the contract and the mandate's eligibility with the existing `leaseContractForAgent` (404/403/eligibility first) and checks the status itself — `DRAFT`/`PENDING_SIGNATURE` → 200, `SIGNED`/`EXPIRED`/`CANCELLED` → their code; never `ensureEditable`, which refuses a one-signed awaiting agreement as `LEASE_AGREEMENT_NOT_EDITABLE`.

**Steps:**
- [ ] **Step 1: Write the sandbox tests first** (extend `LeaseAgreementEndpointsTest` and the others):
  - **AC7** — as `busy-agent`, `GET /v1/mandates/3025/lease-agreement` and `GET /v1/lease-agreements/ctr-lease-3025` return 200 with the Contract (`CANCELLED`, number `BAIL-<year>-000006`, parties `OWNER`/`RENTER`/`AGENT`, lease fields, links 3025/9009) and its source; as `contract-party` and `new-agent` they answer 403 `MANDATE_ACCESS_DENIED`; `POST /v1/lease-agreements/ctr-lease-3014/cancel`, `…/3017/cancel`, `…/3018/cancel` answer 200 and the world is unchanged (the same reads still return their statuses); `POST /v1/lease-agreements/ctr-lease-3019/cancel` → 409 `CONTRACT_ALREADY_SIGNED`, `…/3020/cancel` → 409 `CONTRACT_EXPIRED`, `…/3025/cancel` → 409 `CONTRACT_CANCELLED`; `…/ctr-unknown/cancel` → 404 `LEASE_AGREEMENT_NOT_FOUND`; as `contract-party` and `new-agent` → 403 `MANDATE_ACCESS_DENIED`.
  - **AC6** — as `contract-party`, `GET /v1/contracts?contract-party-id=ctr-3025-renter&limit=1&offset=0` returns `ctr-lease-3025` and `GET /v1/contracts/ctr-lease-3025` returns it with `status = CANCELLED`, its parties and number (the reads `/sign/ctr-lease-3025-renter` makes); add those two paths to `ESignaturePageReadsTest` (`assertAnswered`).
  - World tests: the new fixtures are synthetic and dated from the world start; every existing busy-Agent state and count stays as before, updating only the lists that now include the new ids (approved/published listings, home active mandates, received offers on the new listing); `MandatePageReadsTest` covers `/mandates/3025`'s reads including `/v1/mandates/3025/lease-agreement`; `ServerRouteParityTest` passes.
- [ ] **Step 2: Add the world fixtures** in `SandboxMandates` (mandate 3025, search 3026, assignment 4025, mandate Contract `ctr-3025`, lease Contract `ctr-lease-3025` with its parties, lease fields and `mandateId`/`offerId`), `SandboxListings` (published listing `5121` and its images as the other published listings have), `SandboxVisitsAndOffers` (accepted Offer `9009` and its summary; `searchByListingMandate` returns it on listing `5121`), and `SandboxLeaseAgreements` (add `ctr-lease-3025` to `LEASE_CONTRACT_IDS`, the lease fixture, source facts and lookups).
- [ ] **Step 3: Add the cancel route** to `LeaseAgreementEndpoints` with the checks above; keep the sandbox's routes a subset of `routes.txt` (Task 1 refreshed it).
- [ ] **Step 4: Update the page-read and list/count tests** (`MandatePageReadsTest`, `ContractEndpointsTest`, `SandboxMandatesTest`, `SandboxListingsTest`, `SandboxVisitsAndOffersTest`, `OfferEndpointsTest` if its received lists include listing 5121).
- [ ] **Step 5:** Run `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='LeaseAgreementEndpointsTest,ContractEndpointsTest,ESignaturePageReadsTest,MandatePageReadsTest,OfferEndpointsTest,SandboxMandatesTest,SandboxListingsTest,SandboxVisitsAndOffersTest,ServerRouteParityTest'`. Expected: green.

---

### Task 5: Verify the touched modules

- [ ] **Step 1:** From the repository root run `python3 ~/.bir/kit/scripts/verify.py format server`, `... format partner-central`, `... format sandbox`, then `python3 ~/.bir/kit/scripts/verify.py compile server`, `... compile partner-central`, `... compile sandbox`.
- [ ] **Step 2:** Run `python3 ~/.bir/kit/scripts/verify.py fast server --tests 'LeaseAgreementCancellationEndpointTest,FallThroughOfferEndpointTest,FallThroughOfferLeaseAgreementEndpointTest,OfferCloseEndpointTest,CloseOfferLeaseAgreementEndpointTest,SendLeaseAgreementEndpointTest,UpdateLeaseAgreementEndpointTest,CreateLeaseAgreementEndpointTest,GetLeaseAgreementEndpointTest,GetMandateLeaseAgreementEndpointTest'` (with the local MySQL and SMTP), `python3 ~/.bir/kit/scripts/verify.py full partner-central` and then `npm test` in `modules/ndopify-partner-central` after the Kotlin tests, and `python3 ~/.bir/kit/scripts/verify.py full sandbox`. Expected: the module suites, ktlint and the coverage gate pass.
- [ ] **Step 3:** Confirm the tree has no leftover `.bir/` record, no glossary change, no `ndopify-dto` or `ndopify-esignature` change, and no signed-agreement cancellation (#934/#935 behaviour otherwise unchanged).

---

## QA

**Environment:** sandbox

```yaml
- ac: AC1
  type: covered
  title: "Only the listing Agent cancels an unsigned Lease agreement, and only while the mandate is Under offer"
  note: LeaseAgreementCancellationEndpointTest pins the 200 CANCELLED transitions (draft, awaiting, one signed), the 409 CONTRACT_ALREADY_SIGNED/CONTRACT_EXPIRED/CONTRACT_CANCELLED refusals, the 401/404/403/400/409 eligibility refusals, no e-mail, the later update/send refusals, the Contract-party read of CANCELLED and a new agreement after a cancellation; LeaseAgreementRulesTest (npc), LeaseAgreementControllerTest and LeaseAgreementTemplateTest pin cancellable on the draft and awaiting states regardless of a signature and never on signed, expired or cancelled.
- ac: AC2
  type: manual
  title: "Cancelling from the agreement page's danger zone, after a confirmation, cancels the Lease agreement"
  as: busy-agent
  start: "partner-central: /mandates/3018/lease-agreement/ctr-lease-3018"
  steps:
    - Open the agreement page of ctr-lease-3018 (awaiting signature, Owner signed, Renter pending) and read the danger zone at the bottom
    - Click Annuler le contrat de bail
    - Read the confirmation, then click Confirmer l'annulation
  expect:
    - The danger zone Annuler le contrat de bail shows "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive." and the danger action Annuler le contrat de bail
    - The confirmation shows "Le contrat de bail sera annulé et les parties ne pourront plus le signer." with Retour and Confirmer l'annulation
    - Confirming returns to the agreement page with the success flash "Contrat de bail annulé."
    - The agreement page still reads En attente de signature (the sandbox answers the cancel without changing its fixture)
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The scripts open the sandbox's own fixtures, so the story's QA is checked in the sandbox; the sandbox answers POST /v1/lease-agreements/{id}/cancel with 200 and changes nothing, and LeaseAgreementCancellationEndpointTest pins the saved CANCELLED status, no e-mail and the refusals while LeaseAgreementControllerTest and LeaseAgreementTemplateTest pin the confirmation, the flash and the refusals.
- ac: AC3
  type: manual
  title: "The cancelled Lease agreement page and the mandate section show the cancelled state, and a new Lease agreement can follow"
  as: busy-agent
  start: "partner-central: /mandates/3025"
  steps:
    - Open /mandates/3025 (rental listing mandate Under offer with a cancelled Lease agreement) and read the Contrat de bail section
    - Follow Ouvrir le contrat de bail and read the agreement page
    - Open /mandates/3025/lease-agreement/ctr-lease-3025?cancel=1 in the address bar
  expect:
    - The section shows the Annulé tag (neutral), the number BAIL-<year>-000006 alone, Propriétaire and Locataire tagged Non signé, no Signé le row, both Créer le contrat de bail and Ouvrir le contrat de bail, and no cancel action
    - The agreement page shows the Annulé tag, the BAIL number alone, Offre n° OFF-<number>, the panel Contrat de bail annulé with "Les parties ne peuvent plus le signer.", both parties tagged Non signé, Les parties and Conditions du bail, and no Modifier, Envoyer aux parties, Renvoyer aux parties, Télécharger le contrat signé or Annuler le contrat de bail action
    - ?cancel=1 on the cancelled agreement shows no confirmation form
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The sandbox serves /mandates/3025 and ctr-lease-3025 cancelled; LeaseAgreementCancellationEndpointTest pins that a new Lease agreement is created after a cancellation; LeaseAgreementTemplateTest and MandateTemplateTest pin the cancelled state and the new-agreement handoff.
- ac: AC4
  type: covered
  title: "A fall-through cancels an unsigned Lease agreement and leaves a signed one"
  note: FallThroughOfferLeaseAgreementEndpointTest pins the cancellation of a PENDING_SIGNATURE (one signed) and a DRAFT lease agreement, the signed, expired and cancelled ones unchanged, the rollback when a mandate refusal aborts the fall-through, and the subsequent 409 MANDATE_NOT_UNDER_OFFER read.
- ac: AC5
  type: covered
  title: "Closing neither creates nor requires a Lease agreement, and leaves a signed one untouched"
  note: CloseOfferLeaseAgreementEndpointTest pins that Closing succeeds with a signed lease agreement, leaves it SIGNED with its signed copy, adds no lease row, and still closes a deal with no lease agreement.
- ac: AC6
  type: manual
  title: "A cancelled Lease agreement's signature link shows the e-signature portal's unavailable state"
  as: contract-party
  start: "esignature: /sign/ctr-lease-3025-renter"
  steps:
    - Open /sign/ctr-lease-3025-renter on the e-signature portal
    - Enter marc.locataire@demo.invalid, ask for the code, then enter 123456
    - Read the page
  expect:
    - The page shows Contrat indisponible with the alert Contrat annulé and "Plus rien à signer." and the listing Agent's contact link, with no signature step
    - No contract text, signature action or signed copy is shown
  prototype: .bir/prd/008-lease-agreement/prototype/esignature/sign.html
  note: The sandbox serves ctr-lease-3025 to the contract party with status CANCELLED, and marc.locataire@demo.invalid with the code 123456 is the sandbox's contract-party sign-in; the existing e-signature portal renders its blocked cancelled state without any change (SignViewsTest and SignTemplateTest pin it; ContractEndpointsTest and ESignaturePageReadsTest pin the sandbox reads).
- ac: AC7
  type: covered
  title: "The sandbox demonstrates the cancelled Lease agreement state"
  note: LeaseAgreementEndpointsTest, ContractEndpointsTest, ESignaturePageReadsTest, MandatePageReadsTest, the world tests and ServerRouteParityTest pin the cancelled fixture /mandates/3025 and ctr-lease-3025, the contract party's reads, the cancel route's success answers and refusals per persona, the unchanged world and the routes.
- ac: AC8
  type: manual
  title: "The cancellation pages and actions work without JavaScript on a phone"
  as: busy-agent
  start: "partner-central: /mandates/3018/lease-agreement/ctr-lease-3018"
  viewports: [mobile, desktop]
  steps:
    - On a 390 px viewport with JavaScript disabled, open /mandates/3018/lease-agreement/ctr-lease-3018
    - Click Annuler le contrat de bail, read the confirmation, click Confirmer l'annulation, then return to the agreement page
    - Open /mandates/3018/lease-agreement/ctr-3018?cancel=1 again and click Retour
    - Open /mandates/3025 and its cancelled agreement page /mandates/3025/lease-agreement/ctr-lease-3025
    - Repeat at 1440 px
  expect:
    - The danger zone, its confirmation form and the Retour and Confirmer l'annulation actions render and work without any script
    - Confirming posts as a plain form and returns to the agreement page with the flash "Contrat de bail annulé."
    - On the phone the actions stack with full-width buttons and no horizontal scroll appears
    - At 1440 px the cancelled page and the confirmation follow the approved prototype
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The sandbox keeps its fixtures; LeaseAgreementTemplateTest and page-scripts.test.mjs pin the no-JavaScript baseline, and BundledAssetsTest pins the shipped classes.
```
