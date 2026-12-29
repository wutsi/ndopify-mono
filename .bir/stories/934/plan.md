# The Listing's Agent creates a Lease agreement from an accepted rental Offer: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-008
**Story:** [#934](https://github.com/wutsi/ndopify-mono/issues/934) (`UI: yes`)
**Base:** ea2608c419347ee598f3093a740a3d7022a0579b
**Builds on:** none
**Prototype (approved):** reused from PRD-008 — [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate.html`](../prd/008-lease-agreement/prototype/partner-central/mandate.html) (*Contrat de bail* section), [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html`](../prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html), [`.bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html`](../prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html), `assets/css/lease.css` and `assets/js/lease.js` beside them; delta: none

**Goal:** On a rental listing mandate that is Under offer with an accepted Offer, its listing Agent creates a Lease agreement numbered `BAIL-xxxx` from a prefilled form, saves it as a draft (even incomplete), reopens and edits it, and reads the agreement's page — the parties, their contact details and proofs of identity, and the terms — without any contract-text preview.

**Architecture:** `ndopify-dto` adds the Contract's link to a listing mandate and an Offer, the Lease agreement fields, its source facts and four error codes. `ndopify-server` stores the lease fields in a new `T_LEASE_AGREEMENT` table keyed by the Contract (contract domain), and validates them once in `LeaseAgreementRules`; the offer domain resolves the listing mandate's current accepted Offer, builds the source facts (Owner, Renter, Agent, rent, advance, deposit, lease term, Offer number), enforces the listing Agent access and the deal eligibility, and serves four routes: `GET`/`POST /v1/mandates/{id}/lease-agreement` and `GET`/`POST /v1/lease-agreements/{id}`. `ndopify-partner-central` adds the mandate page's *Contrat de bail* section, the form page and the agreement page (server-rendered, Tenant-formatted, works without JavaScript). `ndopify-sandbox` adds two rental listing mandates Under offer (empty and draft states) to the busy Agent's book and serves the same reads and draft update. No e-signature, contract document, e-mail, cancellation or expiry is built here (#935, #936).

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS; `kotlin.test`, `mockito-kotlin`, `MockRestServiceServer`, standalone `MockMvc`, jsoup, JUnit 5 (`@SpringBootTest` in the sandbox).

**Spec:** the enriched body of story #934 (AC1–AC9, Decisions of 2026-12-29, assumptions and out of scope) and the approved PRD-008 prototype. Paths are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/ContractPartyRole.kt` | Add `OWNER` and `RENTER` |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt` | Add optional `mandateId`, `offerId`, `leaseAgreement`; `ContractSummary` unchanged |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/LeaseAgreement.kt` | New: the entered lease fields |
| `.../contract/dto/ProofOfIdentityType.kt`, `LeaseChargeBearer.kt` | New enums (`UNKNOWN` first) |
| `.../contract/dto/LeaseParty.kt`, `LeaseAgreementSource.kt` | New: the read-only facts the pages show |
| `.../contract/dto/GetLeaseAgreementResponse.kt`, `CreateLeaseAgreementRequest.kt`, `UpdateLeaseAgreementRequest.kt`, `CreateLeaseAgreementResponse.kt` | New: the lease agreement API's request/response types |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` | Add `LEASE_AGREEMENT_NOT_FOUND`, `LEASE_AGREEMENT_ALREADY_EXISTS`, `LEASE_AGREEMENT_NOT_EDITABLE`, `LEASE_AGREEMENT_NOT_ALLOWED` |
| `modules/ndopify-server/src/main/resources/db/migration/common/V{next}__lease-agreement.sql` | New: `T_LEASE_AGREEMENT` (next free version, profile `conflicts.ordered`) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/LeaseAgreementEntity.kt` | New entity, tenant-scoped, one row per Contract |
| `.../contract/server/dao/LeaseAgreementRepository.kt` | New: by Contract, newest for an Offer, active Contract ids of an Offer |
| `.../contract/server/service/LeaseAgreementRules.kt` | New: normalize and validate the lease fields once for create and update |
| `.../contract/server/service/ContractService.kt` | `createLeaseAgreement`, `updateLeaseAgreement`, `findLeaseAgreement`, `leaseAgreementForOffer`, `hasActiveLeaseAgreementForOffer`, `toContract`; lease mapping |
| `.../contract/server/mapper/ContractMapper.kt` | Map `mandateId`, `offerId`, `leaseAgreement` from the lease row |
| `.../contract/server/endpoint/ContractEndpoints.kt` | `GET /v1/contracts/{id}` uses `service.toContract` with the lease row |
| `.../util/jpa/EnumConverters.kt` | Converters for `ProofOfIdentityType` and `LeaseChargeBearer`, both optional (null default) |
| `.../offer/server/dao/OfferRepository.kt` | Query the listing mandate's current accepted Offer |
| `.../offer/server/service/LeaseAgreementService.kt` | New: source facts, access, eligibility, locking, create/read/update orchestration |
| `.../offer/server/endpoint/LeaseAgreementEndpoints.kt` | New: the four lease agreement routes |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLeaseAgreementClient.kt` | New REST client |
| `.../npc/ui/mandate/LeaseAgreementForm.kt`, `LeaseAgreementRules.kt`, `LeaseAgreementViews.kt`, `LeaseAgreementView.kt` | New: form binding, validation/defaults, labels and view models |
| `.../npc/ui/mandate/LeaseAgreementController.kt` | New controller: create/edit form, agreement page |
| `.../npc/ui/mandate/MandateController.kt` | Secondary lease read for a rental listing mandate Under offer; `leaseSection` model attribute |
| `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` | *Contrat de bail* section |
| `.../resources/templates/mandate/lease-agreement-form.html`, `lease-agreement.html` | New pages |
| `modules/ndopify-partner-central/src/main/assets/css/lease.css`, `assets/js/lease.js`, `build-assets.mjs` | New ported assets, registered in the builds |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt`, `SandboxListings.kt`, `SandboxVisitsAndOffers.kt`, new `SandboxLeaseAgreements.kt` | The two Under-offer rental listing mandates, their published listings, accepted Offers, search mandates, signed contracts and the draft Lease agreement |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/LeaseAgreementEndpoints.kt` | Serve the lease agreement reads and the draft update, creation answering the fixture draft |
| `modules/ndopify-server/src/test/resources/openapi/routes.txt` | Refresh with `OpenApiRoutesTest` |
| `docs/prototype/partner-central/v2/mandate.html`, `mandate/lease-agreement-form.html`, `mandate/lease-agreement.html`, `assets/css/lease.css`, `assets/js/lease.js`, `README.md` | Fold only the #934 delta of the approved prototype |
| Tests | `LeaseAgreementRulesTest`, `GetContractLeaseAgreementEndpointTest`, `GetMandateLeaseAgreementEndpointTest`, `CreateLeaseAgreementEndpointTest`, `UpdateLeaseAgreementEndpointTest`, `GetLeaseAgreementEndpointTest`, `NdLeaseAgreementClientTest`, `LeaseAgreementRulesTest` (npc), `LeaseAgreementViewsTest`, `LeaseAgreementControllerTest`, `LeaseAgreementTemplateTest`, `MandateControllerTest`, `MandateTemplateTest`, `MandateEditTemplateTest`, `BundledAssetsTest`, `page-scripts.test.mjs`, `LeaseAgreementEndpointsTest` (sandbox), `SandboxMandatesTest`, `SandboxListingsTest`, `SandboxVisitsAndOffersTest`, `MandatePageReadsTest`, `ServerRouteParityTest`; server SQL fixtures and `clean.sql` |

## Global Constraints

- **API-3, API-4, API-5, API-8.** The DTO changes are additive and optional: `ContractPartyRole` gains `OWNER` and `RENTER`; `Contract` gains nullable `mandateId`, `offerId` and `leaseAgreement`; `ContractSummary` and the existing contract endpoints keep their shape. Each new error code has one meaning and is checked in the order the endpoint's KDoc states. The new routes are documented in the endpoints' KDoc and in `routes.txt`.
- **DATA-1, DATA-2, DATA-3, DATA-5, DATA-7, DATA-8.** One new forward migration under `db/migration/common/` (the next free version when implemented, profile `conflicts.ordered`); never edit an applied migration; the new table is additive (no existing row changes); it carries `tenant_id` and the indexes its queries need from its first migration (`TEN-8`); it is added to `clean.sql` before the tables it references; run the migration against the test database through the endpoint tests.
- **TEN-1, TEN-2, TEN-5, TEN-6.** The lease entity carries `@TenantId`; never a manual tenant predicate; an id of another Tenant answers 404 as if unknown; an endpoint test proves it.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7.** Server-side access on every route: the listing mandate's Agent only (never an admin, never another Agent); 404 before 403; `GET /v1/contracts/{id}` keeps its existing access (Contract parties and read-only admins); tests call the new routes without credentials (401), as another Agent, as an admin, and as another Tenant.
- **SEC-1, SEC-2, SEC-4, SEC-5.** Validate at the boundary: proof of identity number letters/digits/hyphens, max 100; each free-text field max 2 000; enums reject `UNKNOWN`; `401` → `404` → `403` → `409` → `400` order as documented. Proof of identity numbers and contact details never reach a log, an error message or a list; entities print by id only.
- **PRIV-1, PRIV-2, PRIV-6, PRIV-13, PRIV-19.** Proof of identity lives on the Lease agreement only, readable to its Contract parties and read-only admins through the Contract read, never in `ContractSummary`, logs or errors; party phone numbers are platform records (customer WhatsApp number, agent profile), never stored on the Contract; sandbox and test data are visibly fictitious (`@demo.invalid`, `(démo)`, `FICTIF-…`).
- **DEEP-5, KISS-1, KISS-5, DRY-1, SOC-1, SOC-4.** The contract domain owns the Contract and its lease fields; the offer domain owns the deal eligibility, the source facts and the endpoints (as `OfferAcceptanceService` and `OfferFallThroughService` already cross mandate and contract); the field rules live once in the contract domain's `LeaseAgreementRules`. No new port solely to wrap one query; no layer for a single implementation.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing test first; every criterion has an `AC<n>` test at its level; server rules through the endpoint tests, npc rendering and rules through standalone `MockMvc`/Thymeleaf/jsoup, sandbox through `@SpringBootTest`.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-5, DS-1, DS-2, DS-3, DS-4, DS-5.** The three pages are server-rendered and work without JavaScript; French copy from the approved prototype; dates, amounts and phone numbers through `TenantFormatter`; errors under their field with `aria-invalid` and the Agent's input kept; reuse the shipped `review`, `contract-preview`, `field`, `input`, `select`, `btn`, `alert`, `status-tag` and `page-toolbar` components; port the prototype, do not redesign it; add the error and unavailable states the deployment or the read can meet.
- **Exact copy:** *Contrat de bail*; *Créer le contrat de bail*; *Ouvrir le contrat de bail*; "Aucun contrat de bail." / "Créez le contrat de bail pour le faire signer au propriétaire et au locataire."; *Brouillon* / *Non envoyé*; *Le bien et les parties*; *Conditions de l'offre acceptée*; *Loyer mensuel*, *Avance sur loyer*, *Caution*, *Durée du bail*, *Offre acceptée* (`Offre n° <number>`); *Date de début du bail*; *Justificatif d'identité* (*Carte nationale d'identité*, *Passeport*), *Numéro du justificatif*; *Usage autorisé (facultatif)*; *Restrictions (facultatif)*; *Taxes et droits d'enregistrement*; *Entretien et modifications*; *Entretien courant et petites réparations*, *Gros travaux de structure*, *Transformations*, *Énergies et charges*; *Conditions particulières (facultatif)*; *Renouvellement automatique* (*Activé* / *Désactivé*); *Les parties*, *Conditions du bail*, *Propriétaire*, *Locataire*, *Agent*, *(ne signe pas)*; *Modifier*, *Annuler*, *Enregistrer*; "Brouillon enregistré.", "Modifications enregistrées."; *Contrat de bail indisponible* / "Le contrat de bail se crée depuis un mandat de mise en location sous offre, par son agent."; "Saisissez un numéro valide (lettres, chiffres et tirets)."; "Indiquez une date valide."; "Ce contrat de bail a été modifié entre-temps. Vos réponses sont conservées : vérifiez-les, puis enregistrez à nouveau." The Lease agreement is named by its number alone (`BAIL-xxxx`), never *Contrat de bail n° BAIL-xxxx*; the national identity card is never *CNI*.
- **Do not change:** the sending panel, awaiting/signed/expired/cancelled states, resend, signed copy or cancellation danger zone (#935/#936); the e-signature portal and its contract page; the `Contrat de bail` document template, contract e-mails or signed PDF; closing, fall-through and mandate cancellation behaviour; any existing busy-Agent persona state; the visit fee (off, #886); the glossary.

## Review Focus

- **Deal binding.** The Lease agreement is attached to the listing mandate and its *current accepted Offer* — the Offer the Owner approved (`OWNER_APPROVED`) whose `closedAt` is null on a listing of that mandate — derived on the server, never taken from the client. `UNDER_OFFER` on the listing mandate, a rental listing mandate, a lease term present on the Offer and the caller being that mandate's Agent all check before anything is written; the section and the pages exist only while Under offer. A sale listing mandate, a search mandate, an Offer of another listing or an Offer whose Deal ended are all refused, not guessed.
- **One active agreement.** `LEASE_AGREEMENT_ALREADY_EXISTS` when an active one (DRAFT, PENDING_SIGNATURE, SIGNED) exists for the accepted Offer; a CANCELLED or EXPIRED one does not block a new one. Lock order: create locks the Offer then the listing mandate; update locks the Contract then the mandate (a mandate/contract write locks the contract first); a concurrent create leaves exactly one row; a stale `version` is `CONTRACT_VERSION_CONFLICT`, never an overwrite.
- **Storage split.** `T_LEASE_AGREEMENT` is keyed by `contract_id` (PK, FK to `T_CONTRACT`), carries `tenant_id`, `mandate_id` and `offer_id` (both FKs, indexed with `tenant_id`); the Contract row itself gains no lease column. `ContractMapper` fills `mandateId`, `offerId` and `leaseAgreement` only when the Contract has a lease row; `ContractSummary` and `ContractEntity.toString()` never carry proof of identity.
- **Field rules once.** Blank proof numbers and blank free text normalize to null; null bearers become the defaults (taxes, upkeep, alterations, utilities `RENTER`; structure `OWNER`); a non-blank proof number matches `^[A-Za-z0-9-]+$` and is at most 100 characters; each free-text field is at most 2 000 characters; `UNKNOWN` enum values and out-of-range values answer 400 `HTTP_INVALID_PARAMETER` naming the field. Saving never requires the lease start date or proofs of identity.
- **Role direction.** The Owner has role `OWNER` and signs, the Renter has role `RENTER` and signs, the listing Agent has role `AGENT` and does not sign; `durationMonths` is the accepted Offer's `leaseTerm`; a Lease agreement has no commission rate (`commissionRate` null); `autoRenewal` is stored on the Contract and returned on its read.
- **Source facts and privacy.** `LeaseAgreementSource` gives the Owner's, Renter's and Agent's name, e-mail and phone number (customer WhatsApp number from the customer record; agent profile WhatsApp number), the rent (amount, currency, periodicity), advance rent, security deposit, lease term and Offer number. Only the listing Agent reads it; the Renter's contact is not exposed on the Offer or any other endpoint; the Contract read keeps its existing Contract-party/admin access.
- **Partner Central outcomes.** The mandate section is absent for a search mandate, a sale listing mandate, a mandate not Under offer and a failed lease read; the form shows the prototype's denied panel for ineligible/unknown/refused reads and an unavailable panel for 5xx/network; the agreement page shows the Contract's mandate in its back link; a stale edit re-renders with the Agent's answers, a refused create/update redirects to the mandate page with the existing *changed* warning, and a 5xx keeps the answers with a failure message. No send/resend/cancel/signed UI appears.
- **No blanks rendered.** On the agreement page, a blank optional field (start date, proof of identity, *Usage autorisé*, *Restrictions*, *Conditions particulières*) leaves its row or its proof text out; a null advance rent/deposit leaves its row out; the property/amenity labels reuse `MandateLabels` and `Amenity` wording, never the prototype's hand-written sample labels.
- **No-JavaScript baseline and script enhancement.** The form posts and re-renders its errors through the server with no script; `lease.js` only mirrors the proof-number format check and shows the busy panel when the form is valid; every page renders its content server-side.
- **Sandbox world.** The two new rental listing mandates (`3013` empty, `3014` with draft `ctr-3014`/lease `ctr-lease-3014`) belong to the busy Agent, with their published listings (`5113`, `5114`), accepted Offers (`9003`, `9004`) and the other Agent's search mandates (`3015`, `3016`) for the Renter; no existing persona state changes; the world still holds synthetic data and dates relative to `SandboxWorld`; the sandbox's routes stay a subset of `routes.txt`.

---

### Task 1: DTOs, enums and error codes (`ndopify-dto`)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/ContractPartyRole.kt`, `Contract.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/LeaseAgreement.kt`, `ProofOfIdentityType.kt`, `LeaseChargeBearer.kt`, `LeaseParty.kt`, `LeaseAgreementSource.kt`, `GetLeaseAgreementResponse.kt`, `CreateLeaseAgreementRequest.kt`, `UpdateLeaseAgreementRequest.kt`, `CreateLeaseAgreementResponse.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`

**Interfaces:**
- Produces `ContractPartyRole.OWNER`, `ContractPartyRole.RENTER`; `ProofOfIdentityType { UNKNOWN, NATIONAL_ID, PASSPORT }`; `LeaseChargeBearer { UNKNOWN, OWNER, RENTER }`.
- Produces `LeaseAgreement` with nullable fields `leaseStartDate: LocalDate?`, `ownerIdType: ProofOfIdentityType?`, `ownerIdNumber: String?`, `renterIdType: ProofOfIdentityType?`, `renterIdNumber: String?`, `permittedUse: String?`, `restrictions: String?`, `taxesBearer: LeaseChargeBearer?`, `upkeepBearer: LeaseChargeBearer?`, `structureBearer: LeaseChargeBearer?`, `alterationsBearer: LeaseChargeBearer?`, `utilitiesBearer: LeaseChargeBearer?`, `specialConditions: String?`.
- Produces `LeaseParty(name: String = "", email: String = "", phoneNumber: String? = null)` and `LeaseAgreementSource(mandateId: Long = -1, offerId: Long = -1, offerNumber: String = "", owner: LeaseParty = LeaseParty(), renter: LeaseParty = LeaseParty(), agent: LeaseParty = LeaseParty(), rent: Money = Money(), advanceRent: Int? = null, securityDeposit: Int? = null, leaseTerm: Int? = null)`.
- Produces `GetLeaseAgreementResponse(contract: Contract? = null, source: LeaseAgreementSource = LeaseAgreementSource())`, `CreateLeaseAgreementRequest` and `UpdateLeaseAgreementRequest` (the same fields as `LeaseAgreement` plus `autoRenewal: Boolean = false`; the update adds `version: Long = 0`), `CreateLeaseAgreementResponse(leaseAgreementId: String = "")`.
- Produces `Contract.mandateId: Long? = null`, `Contract.offerId: Long? = null`, `Contract.leaseAgreement: LeaseAgreement? = null`; `ContractSummary` unchanged.
- Produces the four `ErrorCode` constants: `LEASE_AGREEMENT_NOT_FOUND = "$PREFIX:lease-agreement:not-found"`, `LEASE_AGREEMENT_ALREADY_EXISTS = "$PREFIX:lease-agreement:already-exists"`, `LEASE_AGREEMENT_NOT_EDITABLE = "$PREFIX:lease-agreement:not-editable"`, `LEASE_AGREEMENT_NOT_ALLOWED = "$PREFIX:lease-agreement:not-allowed"`.

**Steps:**
- [ ] **Step 1:** Add `OWNER` and `RENTER` to `ContractPartyRole`; add the three optional link/lease fields to `Contract` with a KDoc saying they are null for any Contract that is not a Lease agreement. Do not touch `ContractSummary`.
- [ ] **Step 2:** Create the new DTO files with KDoc on each: `LeaseAgreement` is the fields the listing Agent enters, null when not yet entered; `LeaseParty.phoneNumber` is the platform's WhatsApp number (customer record or agent profile), never entered; `LeaseAgreementSource` is the read-only facts the form and the agreement page show; the request types carry the same fields as the API's create and update bodies.
- [ ] **Step 3:** Add the four `LEASE_AGREEMENT_*` error codes in `ErrorCode.kt` near the other domain groups, with a one-line KDoc each: not found (404), an active Lease agreement exists for the accepted Offer (409), the Lease agreement is not a draft (409), the listing mandate or its accepted Offer cannot carry a Lease agreement — a sale or an Offer without a lease term (409).
- [ ] **Step 4:** Run `python3 ~/.bir/kit/scripts/verify.py compile dto` from the repository root. Expected: it compiles (no test exists in `ndopify-dto`).

---

### Task 2: Lease agreement storage, rules and Contract read (`ndopify-server`, contract domain)

**Files:**
- Create: the next free migration `modules/ndopify-server/src/main/resources/db/migration/common/V{next}__lease-agreement.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/LeaseAgreementEntity.kt`, `.../contract/server/dao/LeaseAgreementRepository.kt`, `.../contract/server/service/LeaseAgreementRules.kt`
- Modify: `.../contract/server/service/ContractService.kt`, `.../contract/server/mapper/ContractMapper.kt`, `.../contract/server/endpoint/ContractEndpoints.kt`, `.../util/jpa/EnumConverters.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/LeaseAgreementRulesTest.kt`, `.../contract/server/endpoint/GetContractLeaseAgreementEndpointTest.kt`, fixture `modules/ndopify-server/src/test/resources/db/test/contract/GetContractLeaseAgreementEndpointTest.sql`, and `modules/ndopify-server/src/test/resources/db/test/clean.sql`

**Interfaces:**
- Produces `LeaseAgreementEntity(contractId, tenantId, mandateId, offerId, leaseStartDate, ownerIdType, ownerIdNumber, renterIdType, renterIdNumber, permittedUse, restrictions, taxesBearer, upkeepBearer, structureBearer, alterationsBearer, utilitiesBearer, specialConditions)`; `toString()` prints the contract id only.
- Produces `LeaseAgreementRepository.findByContractId(contractId)`, `findByOfferIdNewestFirst(offerId)` (joins `ContractEntity` to order by `createdAt DESC, id DESC`), `findContractIdsByOfferIdAndStatusIn(offerId, statuses)`.
- Produces `LeaseAgreementRules.normalize(agreement: LeaseAgreement): LeaseAgreement` (trim; blank → null; defaults for null bearers; validate).
- Produces `ContractService.createLeaseAgreement(mandateId, offerId, durationMonths, autoRenewal, parties, agreement): ContractEntity`, `updateLeaseAgreement(contractId, version, agreement, autoRenewal): ContractEntity`, `findLeaseAgreement(contractId): LeaseAgreementEntity?`, `leaseAgreementForOffer(offerId): ContractEntity?`, `hasActiveLeaseAgreementForOffer(offerId): Boolean`, `toContract(contract, redactEvidence = false): Contract`.
- Consumes the existing `ContractService.create`, `findByIdForUpdate`, `findParties`, `findRenewals`, `isRenewalEnded`, `ContractMapper`.

**Steps:**
- [ ] **Step 1: Write `LeaseAgreementRulesTest` first.** Cover: blank strings normalize to null; omitted bearers take the defaults (`taxes`, `upkeep`, `alterations`, `utilities` → `RENTER`, `structure` → `OWNER`); an explicit bearer is kept; an `UNKNOWN` bearer or proof type answers 400 `HTTP_INVALID_PARAMETER` naming the field; proof numbers with letters, digits and hyphens pass (both types), a space, punctuation or more than 100 characters fail with the field's name (`ownerIdNumber`, `renterIdNumber`); free text over 2 000 characters fails with the field's name (`permittedUse`, `restrictions`, `specialConditions`); a missing start date, missing proof type or number is valid. Use `kotlin.test` and `assertFailsWith<BadRequestException>`.
- [ ] **Step 2: Add the migration.** Create `T_LEASE_AGREEMENT` with `contract_id VARCHAR(36) NOT NULL` (PK, FK `T_CONTRACT(id)`), `tenant_id BIGINT NOT NULL` (FK `T_TENANT(id)`), `mandate_id BIGINT NOT NULL` (FK `T_MANDATE(id)`), `offer_id BIGINT NOT NULL` (FK `T_OFFER(id)`), `lease_start_date DATE NULL`, `owner_identity_type VARCHAR(30) NULL`, `owner_identity_number VARCHAR(100) NULL`, `renter_identity_type VARCHAR(30) NULL`, `renter_identity_number VARCHAR(100) NULL`, `permitted_use TEXT NULL`, `restrictions TEXT NULL`, `taxes_bearer VARCHAR(30) NULL`, `upkeep_bearer VARCHAR(30) NULL`, `structure_bearer VARCHAR(30) NULL`, `alterations_bearer VARCHAR(30) NULL`, `utilities_bearer VARCHAR(30) NULL`, `special_conditions TEXT NULL`, engine InnoDB; indexes `I_LEASE_AGREEMENT_offer ON (tenant_id, offer_id)` and `I_LEASE_AGREEMENT_mandate ON (tenant_id, mandate_id)`. Use the next free `V<major>_<minor>__lease-agreement.sql` under `common/` (the profile's ordered list; never reuse a number).
- [ ] **Step 3:** Add the entity, repository, converters (`ProofOfIdentityTypeConverter` and `LeaseChargeBearerConverter`, default `null` because the columns are nullable), and `LeaseAgreementRules`.
- [ ] **Step 4: Add the contract-domain storage methods.** `createLeaseAgreement` normalizes the fields, creates the `LEASE_AGREEMENT` Contract through the existing creation path (type `LEASE_AGREEMENT`, no commission rate, duration `durationMonths`, `autoRenewal`, the given parties) and saves the lease row with the links in the same transaction. `updateLeaseAgreement` locks the Contract (`findByIdForUpdate`), answers 404 `LEASE_AGREEMENT_NOT_FOUND` when the Contract is not of type `LEASE_AGREEMENT`, 409 `LEASE_AGREEMENT_NOT_EDITABLE` unless its status is `DRAFT`, 409 `CONTRACT_VERSION_CONFLICT` when `version` differs from the Contract's version, then normalizes, saves the fields and the Contract's `autoRenewal`. `leaseAgreementForOffer` returns the newest Contract of the Offer; `hasActiveLeaseAgreementForOffer` is true for a Lease agreement of that Offer whose Contract status is `DRAFT`, `PENDING_SIGNATURE` or `SIGNED`. `toContract` delegates to `ContractMapper.toContract` with the parties, renewals, renewal-ended flag and the lease row.
- [ ] **Step 5: Map the Contract read.** `ContractMapper.toContract` takes the optional `LeaseAgreementEntity` and sets `mandateId`, `offerId` and `leaseAgreement` from it; `ContractEndpoints.toResponse` passes `service.findLeaseAgreement(contract.id)` only for a `LEASE_AGREEMENT` Contract.
- [ ] **Step 6: Write `GetContractLeaseAgreementEndpointTest`** with its SQL fixture: a rental listing mandate `3014`, its Offer `9004`, a `LEASE_AGREEMENT` Contract `ctr-lease-3014` in `DRAFT`, its lease row with proof numbers, and parties `OWNER`, `RENTER` (signing) and `AGENT` (not signing). Assert: a Contract party (`RENTER`'s party) and a read-only admin read the Contract with `mandateId`, `offerId`, the number `BAIL-…`, duration, auto-renewal, and every lease field including the proof numbers; another Tenant's user and an unrelated party get 404 `CONTRACT_NOT_FOUND`; the admin read keeps its evidence redaction; `GET /v1/contracts?id=<id>` returns a `ContractSummary` with no lease field, no mandate/offer link and no proof number; a mandate Contract has `mandateId`, `offerId` and `leaseAgreement` null.
- [ ] **Step 7: Add `DELETE FROM T_LEASE_AGREEMENT;`** at the top of `clean.sql` (before `T_OFFER`, `T_MANDATE` and `T_CONTRACT`).
- [ ] **Step 8: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='LeaseAgreementRulesTest'` (unit, no MySQL), then `mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='GetContractLeaseAgreementEndpointTest'` with the local MySQL and SMTP (`AGENTS.md` *Environment Setup*). Expected: green.

---

### Task 3: Serve the lease source and the mandate's Lease agreement (`ndopify-server`, offer domain, reads)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Create: `.../offer/server/service/LeaseAgreementService.kt`, `.../offer/server/endpoint/LeaseAgreementEndpoints.kt`
- Test: `.../offer/server/endpoint/GetMandateLeaseAgreementEndpointTest.kt`, `.../offer/server/endpoint/GetLeaseAgreementEndpointTest.kt`, fixtures `modules/ndopify-server/src/test/resources/db/test/offer/GetMandateLeaseAgreementEndpointTest.sql`, `GetLeaseAgreementEndpointTest.sql`

**Interfaces:**
- Produces on `OfferRepository`: the current accepted Offer of a listing mandate — approved by the Owner (`OWNER_APPROVED`), `closedAt` null, on a listing whose mandate is that mandate, newest first; and its locked read through the existing `findByIdForUpdate`.
- Produces `LeaseAgreementService.getForMandate(mandateId): GetLeaseAgreementResponse` and `get(leaseId): GetLeaseAgreementResponse`.
- Produces `LeaseAgreementEndpoints`: `GET /v1/mandates/{id}/lease-agreement` and `GET /v1/lease-agreements/{id}`.

**Steps:**
- [ ] **Step 1: Write the endpoint tests first** (both classes, with SQL fixtures holding tenants 1 and 2, the listing Agent's party and agent, another Agent, an admin user, an Owner and Renter customer, an accepted rental Offer, a second rental listing mandate without an Offer, a sale listing mandate, a search mandate and a `DRAFT` lease Contract with its lease row):
  - `GetMandateLeaseAgreementEndpointTest`: as the listing Agent on a rental listing mandate `UNDER_OFFER` with an accepted Offer and no Lease agreement: 200, `contract` null, `source` with `mandateId`, `offerId`, `offerNumber`, Owner/Renter/Agent names, e-mails and phone numbers (the customer WhatsApp numbers and the agent's profile number), rent (`Money` with periodicity), `advanceRent`, `securityDeposit`, `leaseTerm`; with the draft Lease agreement: 200, `contract` is the draft (`BAIL-…`, `DRAFT`, `durationMonths`, `autoRenewal`, link, lease fields) and the same source; 401 without a token; 404 `MANDATE_NOT_FOUND` for an unknown id and for another Tenant's mandate; 403 `MANDATE_ACCESS_DENIED` for another Agent, for the admin, and for the mandate's Customer; 400 `MANDATE_NOT_LISTING` for a search mandate; 409 `LEASE_AGREEMENT_NOT_ALLOWED` for a sale listing mandate and for an accepted Offer without a lease term; 409 `MANDATE_NOT_UNDER_OFFER` when the mandate is Approved, Closed or Cancelled, or when the Under-offer mandate has no unclosed accepted Offer. Also assert no proof of identity number is in any response except the draft Contract's lease fields (a source never carries one).
  - `GetLeaseAgreementEndpointTest`: as the listing Agent, 200 with the draft Contract and its source; 404 `LEASE_AGREEMENT_NOT_FOUND` for an unknown id, another Tenant's Lease agreement, a non-lease Contract id and a Lease agreement whose lease row is missing; 403 `MANDATE_ACCESS_DENIED` for another Agent, an admin, the Owner and the Renter; 400 `MANDATE_NOT_LISTING` for a search mandate; 409 `LEASE_AGREEMENT_NOT_ALLOWED` for a sale listing mandate; 409 `MANDATE_NOT_UNDER_OFFER` once the listing mandate left Under-offer and when the Contract's Offer is closed or is no longer the mandate's current accepted Offer. The source lists the Owner, Renter and Agent contacts and the rent, advance, deposit, lease term and Offer number.
- [ ] **Step 2: Add the Offer query.** In `OfferRepository`, add the accepted-Offer query of the listing mandate (explicit JPQL: `o.listing.mandate.id = :mandateId AND o.status = :status AND o.closedAt IS NULL ORDER BY o.id DESC`, or a `Pageable`/first result). Never derive the Offer from the client.
- [ ] **Step 3: Implement `LeaseAgreementService` reads.** Share one private eligibility step: load the mandate (404 `MANDATE_NOT_FOUND`), `MandateAccessService.ensureIsAgent(mandate)` (403 `MANDATE_ACCESS_DENIED` — never an admin), check `mandateType == LISTING` (400 `MANDATE_NOT_LISTING`), `listingType == RENTAL` (409 `LEASE_AGREEMENT_NOT_ALLOWED`), `status == UNDER_OFFER` (409 `MANDATE_NOT_UNDER_OFFER`), find the mandate's current accepted Offer (409 `MANDATE_NOT_UNDER_OFFER` when none), and `leaseTerm` present and at least 1 (409 `LEASE_AGREEMENT_NOT_ALLOWED`). Build the source: Owner from the mandate's Customer (`party.fullName()`, `party.email`, `whatsappNumber`), Renter from the accepted Offer's search mandate Customer (the same fields; no search-agent identity is exposed), Agent from the mandate's Agent (`party.fullName()`, `party.email`, `whatsappNumber`), rent as `Money(offer.price, offer.currencyCode, offer.pricePeriodicityType)`, `advanceRent`, `securityDeposit`, `leaseTerm`, `offerNumber`, `mandateId`, `offerId`. For `getForMandate`, return the source plus `contractService.leaseAgreementForOffer(offer.id)` mapped with `contractService.toContract` when present. For `get(leaseId)`, load the Contract (404 `LEASE_AGREEMENT_NOT_FOUND` unless it is a `LEASE_AGREEMENT` with a lease row), load its mandate and run the same Agent access check (403), check the mandate is a rental listing mandate still `UNDER_OFFER` (400/409), require the Contract's Offer to be the mandate's current accepted Offer (409 `MANDATE_NOT_UNDER_OFFER`), and return the source built from that Offer and the Contract.
- [ ] **Step 4: Add the read endpoints** in `LeaseAgreementEndpoints` with KDoc listing the error codes in check order; `GET /v1/mandates/{id}/lease-agreement` and `GET /v1/lease-agreements/{id}`.
- [ ] **Step 5:** Run the two endpoint test classes with MySQL and SMTP (`mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='GetMandateLeaseAgreementEndpointTest,GetLeaseAgreementEndpointTest'`). Expected: green.

---

### Task 4: Create and update the Lease agreement (`ndopify-server`, offer domain, writes)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/LeaseAgreementService.kt`, `.../offer/server/endpoint/LeaseAgreementEndpoints.kt`
- Modify: `.../offer/server/dao/OfferRepository.kt` only if the locked accepted Offer needs a helper
- Test: `.../offer/server/endpoint/CreateLeaseAgreementEndpointTest.kt`, `.../offer/server/endpoint/UpdateLeaseAgreementEndpointTest.kt`, fixtures `modules/ndopify-server/src/test/resources/db/test/offer/CreateLeaseAgreementEndpointTest.sql`, `UpdateLeaseAgreementEndpointTest.sql`
- Refresh: `modules/ndopify-server/src/test/resources/openapi/routes.txt`

**Interfaces:**
- Produces `LeaseAgreementService.create(mandateId, request): CreateLeaseAgreementResponse` and `update(leaseId, request): Unit`.
- Produces the routes `POST /v1/mandates/{id}/lease-agreement` and `POST /v1/lease-agreements/{id}`.

**Steps:**
- [ ] **Step 1: Write the two endpoint tests first.**
  - `CreateLeaseAgreementEndpointTest`: as the listing Agent on the rental listing mandate Under offer with a rental accepted Offer (lease term 12), POST with every field empty (and `autoRenewal` false): 200 with a `leaseAgreementId`; reload `T_CONTRACT` and `T_LEASE_AGREEMENT`: type `LEASE_AGREEMENT`, status `DRAFT`, number `BAIL-<year>-000001`, duration 12, `autoRenewal` false, `commissionRate` null, parties `OWNER` and `RENTER` signing (`partyId`s of the Owner and Renter customers, names and e-mails) and `AGENT` not signing (the listing Agent's party), `mandate_id` and `offer_id` set, the default bearers stored (`RENTER`, `RENTER`, `OWNER`, `RENTER`, `RENTER`), the nullable fields null. POST with the Agent's values (start date, `NATIONAL_ID`/`PASSPORT`, proof numbers with hyphens, *Usage autorisé*, *Restrictions*, a bearer switched to `OWNER`, *Conditions particulières*, `autoRenewal` true): the row holds each normalized value and the Contract's `autoRenewal` is true. A second create for the same accepted Offer: 409 `LEASE_AGREEMENT_ALREADY_EXISTS`, one lease row; with a cancelled (or expired) Lease agreement fixture for the Offer, create succeeds. Invalid fields: 400 `HTTP_INVALID_PARAMETER` on `ownerIdNumber`, `renterIdNumber`, `permittedUse`, `restrictions`, `specialConditions`, `ownerIdType`, `renterIdType`, a bearer — nothing written. Access and eligibility in order: 401; 404 `MANDATE_NOT_FOUND` (unknown/other Tenant); 403 `MANDATE_ACCESS_DENIED` (another Agent, the admin, the Customer); 400 `MANDATE_NOT_LISTING` (search mandate); 409 `LEASE_AGREEMENT_NOT_ALLOWED` (sale listing mandate, Offer without lease term); 409 `MANDATE_NOT_UNDER_OFFER` (approved/closed/cancelled mandate, no accepted Offer).
  - `UpdateLeaseAgreementEndpointTest`: as the listing Agent, POST on the draft with its `version`: 200; the lease row holds the new values and the Contract's `autoRenewal` changed, the number and type unchanged; a blank optional field clears the column; a stale `version`: 409 `CONTRACT_VERSION_CONFLICT` and nothing changed; a `PENDING_SIGNATURE` (or `SIGNED`) Lease agreement: 409 `LEASE_AGREEMENT_NOT_EDITABLE`; 404 `LEASE_AGREEMENT_NOT_FOUND` (unknown/other Tenant/non-lease Contract); 403 for another Agent, the admin, the Owner and the Renter; 409 `MANDATE_NOT_UNDER_OFFER` once the mandate left Under offer or the Offer is no longer its current accepted Offer; 400 `HTTP_INVALID_PARAMETER` on each invalid field, nothing written.
- [ ] **Step 2: Implement `create`.** In one `@Transactional` method: resolve the accepted Offer's id (read); lock the Offer (`findByIdForUpdate`) and re-check it is still `OWNER_APPROVED` with `closedAt` null; lock the listing mandate (`MandateService.findById(id, forUpdate = true)`) and re-check access (listing Agent) and eligibility (rental listing mandate, `UNDER_OFFER`, `leaseTerm` present); check `contractService.hasActiveLeaseAgreementForOffer(offerId)` → 409 `LEASE_AGREEMENT_ALREADY_EXISTS`; build the three `CreateContractParty` (Owner `OWNER` signing, Renter `RENTER` signing, Agent `AGENT` not signing) from the loaded entities; call `contractService.createLeaseAgreement(mandateId, offerId, offer.leaseTerm!!, request.autoRenewal, parties, agreementFrom(request))`; return `CreateLeaseAgreementResponse(leaseAgreementId = contract.id)`. Lock order: Offer, then mandate (the order `OfferCloseService` and `OfferFallThroughService` take); nothing is written on a refusal.
- [ ] **Step 3: Implement `update`.** In one `@Transactional` method: load the Lease agreement by id (404 `LEASE_AGREEMENT_NOT_FOUND`); load its mandate and check the caller is its listing Agent (403 `MANDATE_ACCESS_DENIED`); lock the Contract (`ContractService.findByIdForUpdate(contractId)`), then lock the mandate (`MandateService.findById(id, forUpdate = true)`) — the contract-before-mandate order the server rules state — re-check the mandate is a rental listing mandate `UNDER_OFFER` (400/409), that the Contract's Offer is the mandate's current accepted Offer (409 `MANDATE_NOT_UNDER_OFFER`), and call `contractService.updateLeaseAgreement(contractId, request.version, agreementFrom(request), request.autoRenewal)` (which re-checks type, `DRAFT` and version). On a refusal nothing is written.
- [ ] **Step 4: Add the two POST routes** in `LeaseAgreementEndpoints` with KDoc in check order.
- [ ] **Step 5: Refresh the server routes list:** run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false` and commit the updated `modules/ndopify-server/src/test/resources/openapi/routes.txt`.
- [ ] **Step 6:** Run `mvn -Pfast -pl modules/ndopify-server -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='CreateLeaseAgreementEndpointTest,UpdateLeaseAgreementEndpointTest,GetMandateLeaseAgreementEndpointTest,GetLeaseAgreementEndpointTest,GetContractLeaseAgreementEndpointTest,LeaseAgreementRulesTest'`. Expected: green.

---

### Task 5: Partner Central client, lease view models and the mandate page section — and fold the approved prototype delta into the standing prototype

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLeaseAgreementClient.kt`
- Create: `.../npc/ui/mandate/LeaseAgreementViews.kt`, `LeaseAgreementView.kt`; the label maps live in `LeaseAgreementViews` (shared with Task 6)
- Modify: `.../npc/ui/mandate/MandateController.kt`, `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Fold: `docs/prototype/partner-central/v2/mandate.html`, `docs/prototype/partner-central/v2/mandate/lease-agreement-form.html`, `docs/prototype/partner-central/v2/mandate/lease-agreement.html`, `docs/prototype/partner-central/v2/assets/css/lease.css`, `docs/prototype/partner-central/v2/assets/js/lease.js`, `docs/prototype/partner-central/v2/README.md`
- Tests: `.../npc/client/ndopify/NdLeaseAgreementClientTest.kt`, `.../npc/ui/mandate/LeaseAgreementViewsTest.kt`, `.../npc/ui/mandate/MandateControllerTest.kt`, `.../npc/ui/mandate/MandateTemplateTest.kt`, `.../npc/ui/mandate/MandateEditTemplateTest.kt`

**Interfaces:**
- `NdLeaseAgreementClient` calls: `getForMandate(mandateId): GetLeaseAgreementResponse` (`GET /v1/mandates/{id}/lease-agreement`), `get(leaseId): GetLeaseAgreementResponse` (`GET /v1/lease-agreements/{id}`), `create(mandateId, request): String` (`POST /v1/mandates/{id}/lease-agreement`, returns `leaseAgreementId`), `update(leaseId, request)` (`POST /v1/lease-agreements/{id}`).
- `LeaseAgreementViews.section(mandate, response, formatter)` returns `LeaseSectionView?` — null unless the mandate is a `LISTING`, `RENTAL`, `UNDER_OFFER`, and the read succeeded; otherwise `id` (the Contract id or null), `createUrl` (`/mandates/{id}/lease-agreement/new`), `openUrl` (`/mandates/{id}/lease-agreement/{contractId}`), `tag` (*Brouillon*), `number`, Owner and Renter names and their *Non envoyé* tags.
- `MandateController` gets `NdLeaseAgreementClient`, starts `leaseClient.getForMandate(mandate.id)` as a secondary read in `parallel.async` only for a rental listing mandate `UNDER_OFFER`, joins it at the end (failure → `leaseSection` null), and adds the model attribute `leaseSection`.
- `LeaseAgreementViews` property/party/offer rows built from `Mandate`, `LeaseAgreementSource`, `locations` and `TenantFormatter` (used by Task 6): `propertyRow` (*Bien*: `MandateLabels.propertyType`, `ROOM_LABELS`, area, `FURNITURE_TYPE_LABELS`; parts filtered and joined by " · "), `locationRow` (neighbourhood names then city, comma-separated; omitted if none), `amenitiesRow` (*Équipements*: `Amenity.of(mandate)` labels joined by ", "; omitted if empty), `offerTermRows` (*Loyer mensuel* full `formatter.money` + " / mois" when `rent.periodicity == MONTHLY`, *Avance sur loyer* / *Caution* / *Durée du bail* as "<n> mois", *Offre acceptée* as "Offre n° <offerNumber>").
- Labels live once: status tag, party tags, proof of identity labels (*Carte nationale d'identité*, *Passeport*), bearer labels (*Propriétaire*, *Locataire*), renewal labels (*Activé*, *Désactivé*), field error copy.

**Steps:**
- [ ] **Step 1: Write `NdLeaseAgreementClientTest`** with `MockRestServiceServer`: each of the four calls' URL, method, JSON body (request fields, `version` on update) and response parsing (`GetLeaseAgreementResponse`, `CreateLeaseAgreementResponse`).
- [ ] **Step 2: Write `LeaseAgreementViewsTest` and the new `MandateControllerTest`/`MandateTemplateTest` cases first**:
  - `LeaseAgreementViewsTest`: the section is null for a sale listing mandate, a search mandate, an Approved/Closed/Cancelled listing mandate, and a null read; empty state has the create action and no open action; draft state has *Brouillon*, the `BAIL-…` number, Owner and Renter names with *Non envoyé*, open action; the property/location/amenity/offer rows produce the labels of `MandateLabels`/`Amenity` and tenant-formatted amounts ("295 000 FCFA / mois" style from `TenantFormatter.money`, "2 mois", "Offre n° OFF-…").
  - `MandateControllerTest`: a rental listing mandate `UNDER_OFFER` reads the lease source once and adds `leaseSection`; another status/type never calls the lease client; a failed lease read leaves `leaseSection` null and the page's other reads unaffected; a mandate `CLOSED` after a fall-through calls nothing.
  - `MandateTemplateTest`: AC1 — on an `UNDER_OFFER` rental listing mandate, the *Contrat de bail* section shows the empty copy and *Créer le contrat de bail* linking `/mandates/{id}/lease-agreement/new`, or the draft number alone, *Brouillon*, *Non envoyé* tags and *Ouvrir le contrat de bail* linking the agreement page; absent on a sale listing mandate, a search mandate and an Approved/Closed/Cancelled rental listing mandate; absent when the read failed; the section sits after the progress section, before *Suivi des correspondances*; the rest of the page unchanged.
  - Update the `MandateController(...)` constructors in `MandateControllerTest`, `MandateTemplateTest` and `MandateEditTemplateTest` with the new mocked `NdLeaseAgreementClient` (stubbed only where the mandate qualifies).
- [ ] **Step 3: Implement the client, views and controller change**, then the `mandate.html` section markup with the prototype's classes (`section`, `section-head lease-head`, `lease-head__title`, `lease-head__actions`, `status-tag`, `section-empty`, `review review--reference`, `lease-party`, `nowrap`) and the exact copy; add the template comments as Thymeleaf parser-level comments (`<!--/* … */-->`).
- [ ] **Step 4: Fold the approved prototype's #934 delta into the standing prototype** in `docs/prototype/partner-central/v2/`:
  - From `git show origin/bir:.bir/prd/008-lease-agreement/prototype/partner-central/...` bring **only the #934 delta**: `mandate.html`'s `[data-lease-section]` block for the **empty and draft states only** (not the awaiting/awaiting-one/signed/cancelled/expired states), the new `mandate/lease-agreement-form.html` (its create, edit-draft, invalid, saving and denied states; not the `edit-awaiting` or `errors`-from-send states), the new `mandate/lease-agreement.html` (its **draft** state only, with *Modifier* in the page toolbar and no send panel, awaiting/signed panels, signed section or cancel danger zone), the new `assets/css/lease.css` (without a second `.field__hint` rule: the baseline's `partner-central.css` already defines it) and `assets/js/lease.js` (only the state wiring and rules those pages use). Do not fold the PRD prototype's `esignature/` changes, `README.html` or `index.html`.
  - `docs/prototype/partner-central/v2/README.md`: add one row to the changes table for #934 (the *Contrat de bail* section and the Lease agreement form and page, draft only) and a `## To review #934` section listing the review URLs for the empty/draft section, the form's create/edit/invalid/denied states and the draft agreement page (mark the send/awaiting/cancelled states as later stories, not in this prototype).
- [ ] **Step 5:** Run `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='NdLeaseAgreementClientTest,LeaseAgreementViewsTest,MandateControllerTest,MandateTemplateTest,MandateEditTemplateTest'`. Expected: green.

---

### Task 6: Port the Lease agreement form and page (`ndopify-partner-central`)

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementController.kt` (with the form binding, rules, views completed from Task 5)
- Create: `modules/ndopify-partner-central/src/main/resources/templates/mandate/lease-agreement-form.html`, `.../templates/mandate/lease-agreement.html`
- Create: `modules/ndopify-partner-central/src/main/assets/css/lease.css`, `.../src/main/assets/js/lease.js`
- Modify: `modules/ndopify-partner-central/build-assets.mjs` (append `lease` to the CSS list and to the JS list)
- Tests: `.../npc/ui/mandate/LeaseAgreementRulesTest.kt`, `.../npc/ui/mandate/LeaseAgreementControllerTest.kt`, `.../npc/ui/mandate/LeaseAgreementTemplateTest.kt`, `.../npc/BundledAssetsTest.kt`, `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`

**Interfaces:**
- Routes: `GET /mandates/{id}/lease-agreement/new`, `POST /mandates/{id}/lease-agreement`, `GET /mandates/{id}/lease-agreement/{leaseId}/edit`, `POST /mandates/{id}/lease-agreement/{leaseId}`, `GET /mandates/{id}/lease-agreement/{leaseId}`.
- `LeaseAgreementForm`: `leaseStartDate`, `ownerIdType`, `ownerIdNumber`, `renterIdType`, `renterIdNumber`, `permittedUse`, `restrictions`, `taxesBearer`, `upkeepBearer`, `structureBearer`, `alterationsBearer`, `utilitiesBearer`, `specialConditions`, `autoRenewal`, `version` — all Strings (booleans for `autoRenewal`), so a hand-edited value is a field error, never a 400.
- `LeaseAgreementRules`: `errors(form): Map<String, String>` (ISO date parse, proof type/bearer values, proof-number regex/length, text length), `createRequest(form)` and `updateRequest(form)` (trim, blank → null, parsed enums, defaults when a bearer is blank), `form(contract: Contract?)` (prefill from the saved Contract for edit), and the label maps.
- `LeaseAgreementView` / `LeaseAgreementViews`: the form view (create/edit title, back link, facts `LeasePropertyFacts`, `offerTerms`, options, values, errors, form-level error) and the agreement view (tag, number, Offer number, party rows with name/phone/identity/proof/signature tag/Agent contact, *Conditions du bail* rows, renewal tag); `LeaseAgreementViews.agreementView(mandate, contract, source, locations, formatter)` and `formView(...)`.

**Steps:**
- [ ] **Step 1: Write `LeaseAgreementRulesTest` first.** Cover: `errors` for a bad ISO date (`Indiquez une date valide.`), an out-of-range or forged proof type, a forged bearer (`Choisissez une option valide.`), an invalid proof number (`Saisissez un numéro valide (lettres, chiffres et tirets).`), a number over 100 characters, a free text over 2 000 characters; blank start date, blank proofs and blank optional texts are valid; a blank bearer defaults to its allocation (taxes/upkeep/alterations/utilities `RENTER`, structure `OWNER`); `form` prefills from a Contract's lease fields and defaults; blank strings become null in the request; `autoRenewal` passes through.
- [ ] **Step 2: Write `LeaseAgreementControllerTest` and `LeaseAgreementTemplateTest` first.**
  - `LeaseAgreementControllerTest`: `GET /mandates/{id}/lease-agreement/new` loads the mandate and `getForMandate`, renders the create form with the facts and defaults; when `getForMandate` returns an existing Contract, redirects to its agreement page; on 403/404/409/400 renders the denied view (`← Accueil` to `/index.html#mandates-title`); on 5xx/network renders the unavailable view; `POST /mandates/{id}/lease-agreement` with valid answers calls `create` with the mapped request and redirects to `/mandates/{id}/lease-agreement/{leaseId}` with flash `saved`; with invalid answers re-renders the form with the answers and field errors, calling no client; on 403/404/409 flashes the *changed* outcome to `/mandates/{id}`; on 5xx re-renders with the answers and the failure message; `GET /mandates/{id}/lease-agreement/{leaseId}` and `/edit` load `get(leaseId)` and the mandate by the Contract's `mandateId`, render the draft page/form, and map 403/409 to denied, 404 to unknown, 5xx to unavailable; `POST .../{leaseId}` calls `update` with the draft's version and redirects to the agreement page with flash `updated`; on 409 `CONTRACT_VERSION_CONFLICT` re-reads the Lease agreement, re-renders the form with the answers, the warning copy and the newer version; on 409 `LEASE_AGREEMENT_NOT_EDITABLE` / `MANDATE_NOT_UNDER_OFFER` / 404 / 403 flashes *changed* to the mandate page; on 5xx re-renders with the answers and the failure message.
  - `LeaseAgreementTemplateTest` (real Thymeleaf engine, jsoup): **AC2** — the create form carries the title *Créer le contrat de bail*, the back link `← Mandat` to `/mandates/{id}`, *Le bien et les parties* (Bien, Localisation, Équipements, Propriétaire, Locataire, Agent with phone and e-mail), *Conditions de l'offre acceptée* (Loyer mensuel, Avance sur loyer, Caution, Durée du bail, Offre acceptée), every field name/label/option/default (`LeaseAgreementForm` values, *Renouvellement automatique* unchecked and its hint), only *Annuler* and *Enregistrer*, and **no contract-text preview**; the edit form is prefilled, reads *Modifier le contrat de bail*, back `← Contrat de bail`, posts to the edit route with a hidden `version`, and keeps the Agent's answers on a field error (`aria-invalid` and error `<p>` under the field); the denied state shows *Contrat de bail indisponible* and its copy with `← Accueil`; the unavailable state shows its warning; **AC3/AC4** — the agreement page renders the draft: back `← Mandat` to `/mandates/{mandateId}`, title *Contrat de bail*, *Brouillon* tag, `BAIL-…` and `Offre n° OFF-…` alone, *Modifier* linking the edit page, *Les parties* (Owner and Renter names, `tel:` links built from the formatted numbers, proof type label and number as entered, *Non envoyé* tags; Agent name, *(ne signe pas)*, phone and e-mail), *Conditions du bail* (Bien, Localisation, Équipements, Loyer mensuel, Avance sur loyer, Caution, Durée du bail, Date de début du bail, Taxes et droits d'enregistrement, the four *Entretien et modifications* lines, *Renouvellement automatique* tag), the flashes for `saved` and `updated`, no send/resend/signed/cancel section; blank optional values and a missing proof leave their rows/text out; *Renouvellement automatique* reads *Activé* when on; the page loads `app.min.js`, its `data-page` is `lease-agreement`; the form's `data-page` is `lease-agreement-form`; `ScriptFixtures.write` saves the form create/edit/error fixtures for the page-script test.
  - `BundledAssetsTest`: assert the ported CSS ships the non-obvious declarations: `.lease-head__actions` is `flex-basis:100%` under 640 px; `.lease-actions` stacks (`flex-direction:column-reverse`) on a phone and turns row at 640 px with full-width buttons; `.lease-fieldset__legend` uses the heading font; `[data-lease-form]` keeps its section rhythm; and the bundle contains no `.field__hint` duplicate (the existing rule counts once).
  - `page-scripts.test.mjs`: on the form fixtures, an invalid proof number blocks submit and shows the error text (no navigation), a valid submit shows the busy panel; the agreement page fixture loads with no script error.
- [ ] **Step 3: Implement the controller, binding, rules and views.** `LeaseAgreementController` follows the repository's post-redirect-get and secondary-read patterns: `GET` pages catch `HttpClientErrorException` 403/404/409/400 → denied (form) or denied/unknown (agreement), `RestClientException`/5xx → unavailable; `POST` follows the outcomes above; validate locally before calling the client; log only the status and error code, never the values (proof numbers and contact details are personal data); `ProfileRules.header(agent, model)` on every render; `id`/`leaseId` parsed defensively (`toLongOrNull()`, non-blank) redirecting `/` when unusable.
- [ ] **Step 4: Write the two templates** from the approved prototype using the shipped fragments and classes: `head` fragment, `site-header`, `back-link`, `page-intro` with `lease-page-head`, the existing `review` fragment for plain fact rows and hand-written `review__item` markup only where a row carries a link, a tag or a hint (the fragment's own KDoc allows that), `form`, `field`, `input`, `select`, `textarea`, `choice`, `field__error`, `field__hint`, `btn btn--outline` / `btn btn--primary`, `alert`, `status-tag`, `lease-*` classes, `nowrap`; Thymeleaf parser-level comments only; French text from the exact-copy list; dates via `formatter.date(LocalDate)`, amounts via `formatter.money`, phone numbers via `formatter.phone`.
- [ ] **Step 5: Add the production CSS and script.** Create `src/main/assets/css/lease.css` with the `.lease-*` declarations and `.nowrap` (no duplicate `.field__hint`, no prototype-only `[data-lease-tag][hidden]` if unused); create `src/main/assets/js/lease.js` as an IIFE gated on `body[data-page="lease-agreement-form"]`: on submit, mirror the proof-number format check (prevent submit and mark the cell when invalid) and show the prototype's busy panel (`Enregistrement en cours…`) when valid; append `"lease"` to the CSS and JS arrays in `build-assets.mjs` (append, never reorder).
- [ ] **Step 6:** Run `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='LeaseAgreementRulesTest,LeaseAgreementControllerTest,LeaseAgreementTemplateTest,LeaseAgreementViewsTest,BundledAssetsTest'` and then `npm test` from `modules/ndopify-partner-central` after the Kotlin tests have written the fixtures. Expected: green.

---

### Task 7: Sandbox world and lease agreement routes (`ndopify-sandbox`)

**Files:**
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt`, `SandboxListings.kt`, `SandboxVisitsAndOffers.kt`
- Create: `.../sandbox/world/SandboxLeaseAgreements.kt`, `.../sandbox/endpoint/LeaseAgreementEndpoints.kt`
- Tests: `.../sandbox/endpoint/LeaseAgreementEndpointsTest.kt`, update `.../sandbox/world/SandboxMandatesTest.kt`, `SandboxListingsTest.kt`, `SandboxVisitsAndOffersTest.kt`, `.../sandbox/endpoint/MandatePageReadsTest.kt`, `.../sandbox/endpoint/OfferEndpointsTest.kt` (the listing mandates' received Offers) and any other count/list assertion the new entities touch; `ServerRouteParityTest` covers the routes.

**Interfaces:**
- World fixtures (the busy Agent's book, appended without changing any existing state):
  - Listing mandate `3013`: rental listing, `UNDER_OFFER`, agent busy Agent, customer `LANDLORD_CUSTOMER` (2004), approved days ago, signed mandate Contract `ctr-3013`, accepted assignment `4013`; published Listing `5113` (`RENTAL`, agent busy Agent, mandate `3013`, rent `295_000`/month, 12-month lease term); accepted Offer `9003` (`OWNER_APPROVED`, `closedAt` null, listing `5113`, search mandate `3015`, price 295 000/month, advance 2, deposit 3, lease term 12) — no Lease agreement.
  - Listing mandate `3014`: the same shape with mandate Contract `ctr-3014`, assignment `4014`, published Listing `5114`, accepted Offer `9004`, search mandate `3016`, and the draft Lease agreement Contract `ctr-lease-3014`: `LEASE_AGREEMENT`, number `BAIL-<year>-000001`, `DRAFT`, `durationMonths` 12, `autoRenewal` false, `mandateId` 3014, `offerId` 9004, parties Owner (`OWNER`, signing, `LANDLORD_CUSTOMER`'s party), Renter (`RENTER`, signing, `TENANT_CUSTOMER` = `Personas.CONTRACT_PARTY`'s party), Agent (`AGENT`, not signing, busy Agent's party); lease fields with visibly fake values (`FICTIF-000001` / `FICTIF-000002`, start date 30 days after the start in the sandbox's time zone as a `LocalDate`, *Habitation principale*, *Aucun commerce ni activité professionnelle dans le bien.*, allocation defaults, a sample *Conditions particulières*, `autoRenewal` false).
  - Search mandates `3015` and `3016`: rental searches `UNDER_OFFER`, customer `TENANT_CUSTOMER` (2003, Marc `(démo)`, the contract-party persona), agent `OTHER_AGENT_ID` (1004, data only) — so the Accepted Offers are received on the busy Agent's listings and the Renter is the contract-party persona.
- `SandboxLeaseAgreements`: holds the source facts builder and the lookup by mandate id and by lease Contract id, and the lease Contract ids; no write changes the world.
- `LeaseAgreementEndpoints`: `GET /v1/mandates/{id}/lease-agreement`, `GET /v1/lease-agreements/{id}`, `POST /v1/lease-agreements/{id}` (the draft update answers 200 and changes nothing after the same access/state checks), `POST /v1/mandates/{id}/lease-agreement` (returns `CreateLeaseAgreementResponse(leaseAgreementId = ctr-lease-3014)` after the same eligibility/access checks, changing nothing — the create demo lands on the fixture draft). Serve the same refusals as the server's `LeaseAgreementService` (401 without a token through the sandbox filter; 404 unknown/other Tenant; 403 `MANDATE_ACCESS_DENIED` for another persona or the contract-party persona; 400 `MANDATE_NOT_LISTING`; 409 `LEASE_AGREEMENT_NOT_ALLOWED`; 409 `MANDATE_NOT_UNDER_OFFER`; 409 `LEASE_AGREEMENT_ALREADY_EXISTS`).

**Steps:**
- [ ] **Step 1: Write the sandbox tests first:**
  - `LeaseAgreementEndpointsTest` (`@SpringBootTest(RANDOM_PORT)` through `SandboxTest`): as `busy-agent`, `GET /v1/mandates/3013/lease-agreement` returns 200 with `contract` null and the source (Owner `LANDLORD_CUSTOMER` name/email/phone, Renter Marc's, Agent busy's, rent/advance/deposit/lease term and `OFF-…` number); `GET /v1/mandates/3014/lease-agreement` returns the draft Contract `ctr-lease-3014` with `Brouillon`, `BAIL-…`, `mandateId` 3014, `offerId` 9004, parties `OWNER`/`RENTER`/`AGENT`, lease fields and `autoRenewal` false; `GET /v1/lease-agreements/ctr-lease-3014` returns the same with its source; `GET /v1/lease-agreements/ctr-unknown` 404 `LEASE_AGREEMENT_NOT_FOUND`; as `contract-party` (the Renter) and as `new-agent` 403 `MANDATE_ACCESS_DENIED`; a sale listing mandate, a search mandate and an Approved mandate answer the server's codes; `POST /v1/lease-agreements/ctr-lease-3014` as `busy-agent` answers 200 and the world is unchanged; `POST /v1/mandates/3013/lease-agreement` answers 200 with `ctr-lease-3014` and changes nothing; `GET /v1/contracts/ctr-lease-3014` as `busy-agent` returns the Contract with its `leaseAgreement` and links.
  - World tests: the new fixtures are synthetic, dated from the start, and every existing busy-Agent state/count the touched lists assert stays as before (update only the lists that now also contain the new ids: approved/published lists, home active mandates, received offers on the new listings).
- [ ] **Step 2: Add the world fixtures** in `SandboxMandates` (mandates, their signed Contracts, assignments; the draft Lease Contract with `leaseAgreement`, `mandateId` and `offerId`), `SandboxListings` (the two published rental listings `5113`, `5114` and their images as the other published listings have), `SandboxVisitsAndOffers` (the accepted Offers `9003`, `9004` and their summaries; `searchByListingMandate` returns the offers of the listing mandate's listing whose status is received, so `3013`/`3014` get their accepted Offer and the existing listing mandates stay unchanged), and the new `SandboxLeaseAgreements` for the source facts.
- [ ] **Step 3: Add `LeaseAgreementEndpoints`** with the routes above; check the sandbox's token/application rules (`SandboxAuthenticationFilter` needs no public entry; all routes are authenticated), and keep the parity test's rule: every served route is a server route (`routes.txt` was refreshed in Task 4).
- [ ] **Step 4: Update the page-read tests** for `/mandates/3013` and `/mandates/3014` so their page routes include the new `/v1/mandates/{id}/lease-agreement` read (and the existing `OfferEndpointsTest`/`MandatePageReadsTest` assertions for the lists that include the new fixtures).
- [ ] **Step 5:** Run `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dsurefire.failIfNoSpecifiedTests=false -Dtest='LeaseAgreementEndpointsTest,SandboxMandatesTest,SandboxListingsTest,SandboxVisitsAndOffersTest,MandatePageReadsTest,OfferEndpointsTest,ServerRouteParityTest'`. Expected: green.

---

### Task 8: Verify the touched modules

- [ ] **Step 1:** From the repository root run `python3 ~/.bir/kit/scripts/verify.py format dto server partner-central sandbox` (or the modules' formatter) and `python3 ~/.bir/kit/scripts/verify.py compile dto`, `... compile server`, `... compile partner-central`, `... compile sandbox`.
- [ ] **Step 2:** Run `python3 ~/.bir/kit/scripts/verify.py fast server --tests 'LeaseAgreementRulesTest,GetContractLeaseAgreementEndpointTest,GetMandateLeaseAgreementEndpointTest,GetLeaseAgreementEndpointTest,CreateLeaseAgreementEndpointTest,UpdateLeaseAgreementEndpointTest'` (with the local MySQL and SMTP), `python3 ~/.bir/kit/scripts/verify.py full partner-central`, `python3 ~/.bir/kit/scripts/verify.py full sandbox`, and `python3 ~/.bir/kit/scripts/verify.py full dto` where the profile provides it. Expected: the module suites, ktlint and the coverage gate pass, plus `npm test` in `partner-central` after the Kotlin tests.
- [ ] **Step 3:** Confirm the tree has no leftover `.bir/` record, no glossary change and no production code for #935/#936; the developer adds `MEMORY.md` only if this story taught a lesson with no other home.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "The Contrat de bail section on the mandate page"
  as: busy-agent
  start: "partner-central: /mandates/3013"
  steps:
    - Sign in as the busy agent and open /mandates/3013 (rental listing mandate Under offer with an accepted Offer, no Lease agreement)
    - Read the Contrat de bail section
    - Open /mandates/3014 (rental listing mandate Under offer with a draft Lease agreement ctr-lease-3014) and read its section
    - Open an approved rental listing mandate and a sale listing mandate and check the section is absent
  expect:
    - On /mandates/3013 the section titled Contrat de bail shows "Aucun contrat de bail." and "Créez le contrat de bail pour le faire signer au propriétaire et au locataire." with the Créer le contrat de bail action
    - On /mandates/3014 the section shows the Brouillon tag, the number BAIL-<year>-000001 alone, Propriétaire and Locataire tagged Non envoyé, and Ouvrir le contrat de bail
    - No Contrat de bail section appears on the approved rental listing mandate or the sale listing mandate
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate.html
  note: The sandbox serves the two new Under-offer rental listing mandates to the busy agent; MandateTemplateTest and MandateControllerTest pin the states and the absent cases.
- ac: AC2
  type: manual
  title: "The create form is prefilled and locked with the lease defaults"
  as: busy-agent
  start: "partner-central: /mandates/3013/lease-agreement/new"
  steps:
    - Open /mandates/3013/lease-agreement/new as the busy agent
    - Read Le bien et les parties and Conditions de l'offre acceptée
    - Check every form field, its default and the actions
  expect:
    - Le bien et les parties shows Bien, Localisation, Équipements, Propriétaire, Locataire and Agent with the agent's phone number and e-mail
    - Conditions de l'offre acceptée shows Loyer mensuel, Avance sur loyer, Caution, Durée du bail and Offre n° <number> in the tenant's formats
    - Date de début du bail and the proofs of identity are blank; Usage autorisé, Restrictions and Conditions particulières are blank and optional
    - Taxes et droits d'enregistrement and Entretien courant et petites réparations, Transformations, Énergies et charges default to Locataire; Gros travaux de structure defaults to Propriétaire; Renouvellement automatique is unticked
    - Only Annuler and Enregistrer are offered and no contract-text preview is shown
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html
  note: The sandbox serves the source facts for /mandates/3013; LeaseAgreementTemplateTest pins the labels, defaults and actions.
- ac: AC3
  type: manual
  title: "Saving creates a draft Lease agreement and opens its page"
  as: busy-agent
  start: "partner-central: /mandates/3013/lease-agreement/new"
  steps:
    - Open /mandates/3013/lease-agreement/new as the busy agent
    - Click Enregistrer leaving the start date and the proofs of identity blank
    - Read the page that opens
  expect:
    - The browser lands on a Lease agreement page with the success flash "Brouillon enregistré."
    - The page shows the Contrat de bail title, the Brouillon tag, the number BAIL-<year>-000001 alone (never Contrat de bail n° BAIL-…), and Offre n° <number>
    - Les parties shows the Propriétaire and Locataire names, phone numbers and Non envoyé tags, and the Agent's name with (ne signe pas), phone and e-mail
    - Conditions du bail shows the property, location, amenities, rent, advance rent, security deposit, lease term, taxes and allocations and Renouvellement automatique Désactivé, with no contract-text preview
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The sandbox answers the create with the draft fixture ctr-lease-3014 and keeps nothing; on TEST a new draft of this mandate is created. CreateLeaseAgreementEndpointTest and LeaseAgreementTemplateTest pin the created fields, number, duration and page.
- ac: AC4
  type: manual
  title: "The draft can be reopened and edited until it is sent"
  as: busy-agent
  start: "partner-central: /mandates/3014/lease-agreement/ctr-lease-3014"
  steps:
    - Open /mandates/3014/lease-agreement/ctr-lease-3014 as the busy agent
    - Click Modifier, change the lease start date, a proof number and Renouvellement automatique, then click Enregistrer
    - Read the page that returns
  expect:
    - Modifier opens the form prefilled with the saved values, with Contrat de bail as the back link and Annuler
    - Saving returns to the same agreement page with the success flash "Modifications enregistrées." and the same BAIL number
    - Renouvellement automatique reads Activé when on and Désactivé when off
    - A blank optional value is left out of Les parties or Conditions du bail rather than shown empty
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement-form.html
  note: The sandbox answers the update and keeps the fixture values; UpdateLeaseAgreementEndpointTest and LeaseAgreementTemplateTest pin the changed fields and the omitted blanks.
- ac: AC5
  type: covered
  title: "Invalid fields and stale saves are refused without losing the Agent's input"
  note: LeaseAgreementRulesTest (in ndopify-server and ndopify-partner-central) pins the proof number, length and filter rules, the defaults and the 400 HTTP_INVALID_PARAMETER names; LeaseAgreementControllerTest and LeaseAgreementTemplateTest pin the field errors with the answers kept, the stale-version warning with the newer version, and nothing saved on a refusal; UpdateLeaseAgreementEndpointTest pins the server refusals and the version conflict.
- ac: AC6
  type: covered
  title: "Only the listing Agent of a rental listing mandate Under offer has the lease pages"
  note: The server endpoint tests pin 401, 404, 403 MANDATE_ACCESS_DENIED (another Agent, an admin, the Customer), 400 MANDATE_NOT_LISTING, 409 LEASE_AGREEMENT_NOT_ALLOWED, 409 MANDATE_NOT_UNDER_OFFER and the other Tenant's 404; LeaseAgreementControllerTest and LeaseAgreementTemplateTest pin the denied alert, the unavailable state and the agreement page no longer shown once the mandate leaves Under offer.
- ac: AC7
  type: covered
  title: "One active Lease agreement per accepted offer, linked on the Contract and private to its parties"
  note: CreateLeaseAgreementEndpointTest pins one active agreement per accepted Offer, a cancelled/expired one not blocking a new one, the Contract links, roles OWNER/RENTER/AGENT, signature requirements, duration and renewal; GetContractLeaseAgreementEndpointTest pins the proof fields on the Contract read for its parties and read-only admins and their absence from ContractSummary.
- ac: AC8
  type: covered
  title: "The sandbox demonstrates the empty and draft Lease agreement states"
  note: LeaseAgreementEndpointsTest, SandboxMandatesTest, SandboxListingsTest, SandboxVisitsAndOffersTest, MandatePageReadsTest and ServerRouteParityTest pin the busy agent's two Under-offer rental listing mandates /mandates/3013 and /mandates/3014, their source facts, the draft Lease agreement ctr-lease-3014, the refusals for the other personas and the routes.
- ac: AC9
  type: manual
  title: "The lease pages work without JavaScript on a phone"
  as: busy-agent
  start: "partner-central: /mandates/3014"
  viewports: [mobile, desktop]
  steps:
    - On a 390 px viewport with JavaScript disabled, open /mandates/3014 and follow Ouvrir le contrat de bail
    - Open the form at /mandates/3013/lease-agreement/new and submit an invalid proof number
    - Open the draft agreement page at /mandates/3014/lease-agreement/ctr-lease-3014 and repeat the check at 1440 px
  expect:
    - The section, the form and the agreement page render completely without script; submitting the invalid proof number returns the form with the field error and the answers kept
    - On the phone the fields and actions stack, Annuler and Enregistrer are full width, and no horizontal scroll appears
    - At 1440 px the pages follow the approved prototype
  prototype: .bir/prd/008-lease-agreement/prototype/partner-central/mandate/lease-agreement.html
  note: The sandbox answers the create with the draft fixture; the page-script test and BundledAssetsTest pin the no-JavaScript baseline and the ported layout.
```
