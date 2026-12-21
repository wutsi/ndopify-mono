# #835 Move the visit fee from the contract to the mandate: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#835](https://github.com/wutsi/ndopify-mono/issues/835) (`UI: yes`)
**Base:** c071ed55f236b1b76be1640bbbcdb6eda585d497
**Builds on:** none
**Prototype (approved):** [`.bir/stories/835/prototype/`](../stories/835/prototype/index.html)

**Goal:** The visit fee lives on the mandate (editable by its agent until a Listing mandate's listing is published, or
while a Search mandate is not closed), each Visit stores the fee it was created with, and the contract no longer reads
or writes a fee.

**Architecture:** One expand migration adds the fee to `T_MANDATE` and `T_VISIT`, and a separate idempotent script
backfills them from `T_CONTRACT`. The contract's columns stay in the table, unmapped, until a later story drops them
(DATA-3). A new mandate action, `POST /v1/mandates/{id}/visit-fee`, is modelled on `updateCoBrokerage`. Partner Central
gets a visit-fee page modelled on the co-brokerage page, and the contract form loses its field.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA/Hibernate, Flyway on MySQL, Thymeleaf; tests use `kotlin.test`,
`mockito-kotlin`, `TestRestTemplate` (server) and standalone `MockMvc` (Partner Central).

**Spec:** the story body of #835 (acceptance criteria AC1–AC9, *Decisions*, *Assumptions*) and the approved prototype.

## Global Constraints

- **DATA-1, DATA-2, DATA-3.** Two new forward migrations in
  [`db/migration/common/`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/resources/db/migration/common).
  Each takes the next free `V<n>_0__` when implemented (the highest version on `main` then; `V53_0` is the highest at
  this base). Name them `mandate-visit-fee` (the expand) and then `mandate-visit-fee-backfill`.
  - They are expand-only: nothing is dropped, renamed or constrained.
  - `V13_0__contract-visit-fee.sql` is never edited.
  - `T_CONTRACT.visit_fee_amount` and `visit_fee_currency` stay in the table, `NOT NULL DEFAULT`, so inserts that no
    longer name them still work.
- **API-1, API-3.** The DTO stays wire-compatible:
  - `Mandate.visitFee` and `Visit.visitFee` keep their shape.
  - `Contract.visitFee` and `CreateContractRequest.visitFee` stay, marked `@Deprecated` in KDoc. The server always
    answers `Contract.visitFee = Money()` and ignores the request's.
  - `RequestMandateApprovalRequest.visitFee` stays, and now writes to the mandate.
  - The new request is additive.
- **TEN-1, TEN-2, TEN-5.** The new action reads the mandate through `MandateService`'s tenant-scoped
  `findByIdForUpdate`, with no hand-written tenant predicate. The backfill joins mandate→contract and mandate→tenant on
  the same `tenant_id`.
- **AUTH-2, AUTH-3.** The server enforces who may write: `access.ensureCanUpdate(mandate)` (the mandate's agent or an
  admin). The Partner Central check only hides the link.
- **SOC-1, DRY-1.** Fee validation lives in one place, `VisitFees.normalize` (Task 1), used by the new action and by
  the approval path. Partner Central's "is the listing published" lookup lives in one component (Task 4), used by both
  edit pages. The amount parser of the contract form moves to the visit-fee rules, not into a copy.
- **TDD-2, TDD-8.** Each criterion has a test named `AC<n> - <intent>` at its level: an endpoint test for what the API
  answers, a unit or `MockMvc` test for Partner Central.
- **KISS-1, YAGNI-1.** The new action answers `200` with no body. There is no fee history and no per-visit override.
- **WEB-1, WEB-5, A11Y-2, A11Y-5.** The visit-fee page posts without script. Its French copy is exactly the
  prototype's. The field keeps its label, its `inputmode="numeric"` and its error next to it.
- **DOC-3.** KDoc states the error order of the new action and why a Search mandate never locks. The glossary term is
  proposed to the user, never written: `GLOSSARY.md` is the user's file, written by no agent and never changed in a
  PR (Task 2). No module `AGENTS.md` changes.
- **Formatting.** Amounts shown through `TenantFormatter.compactMoney` ("5K FCFA"), never a hard-coded pattern.

### Approved copy (from the prototype)

| Where | Text |
| --- | --- |
| mandate page, section heading | `Frais de visite` |
| mandate page, row term | `Par visite` |
| mandate page, value | the compact amount (`5K FCFA`), or `Aucun frais de visite` for 0 |
| mandate page, link | `Modifier`, `aria-label="Modifier les frais de visite du mandat n° {id}"` |
| visit-fee page, back link | `← Mandat` |
| visit-fee page, title | `Modifier les frais de visite` |
| visit-fee page, field label / unit / hint | `Frais de visite` / the tenant currency / `0 = aucun frais` |
| visit-fee page, actions | `Annuler` (outline), `Enregistrer` (primary) |
| field error | `Indiquez un montant en chiffres, ou 0 pour aucun frais de visite.` |
| flash, saved (success) | `Frais de visite enregistrés.` |
| flash, changed (warning) | `Ce mandat a changé entre-temps : vérifiez son état avant de recommencer.` |
| flash, failed (error) | `Les frais de visite n'ont pas pu être modifiés.` |

The visit-fee section has no section note and the visit-fee page has no `.hint` block (the user removed both). A
published or closed mandate shows the fee without `Modifier` and without an explanation.

## Review Focus

- **A Search mandate must never lock.** `listingPublication.isPublished(mandateId)` is false for a mandate without a
  listing. Add no `ensureIsListing` and no type check that would make a Search mandate answer 400 or 409. The test
  `AC1 - a search mandate's fee is saved whatever the listings it was matched with` pins this.
- **The unchanged-amount save after publication is refused (AC3).** The lock check comes before any comparison with
  the stored amount; there is no "same value, so OK" shortcut.
- **The backfill never overwrites a fee set after go-live.** It writes only rows whose `visit_fee_currency = ''`, and
  every write of the new action stores the tenant's currency, even for 0. `AC8 - running the backfill twice changes
  nothing` pins it.
- **The approval path.** `request-approval` with `visitFee` now writes to the mandate, inside the same `dao.save` as the
  status change, so the optimistic `version` checked in `completeApproval` still holds. Without `visitFee` the fee is
  left as it is: the contract form now sends `null`.
- **Glossary drift.** The code uses `visitFee`, the term proposed to the user for the glossary; the PR proposes it, it
  never edits `GLOSSARY.md`. Add no synonym (`charge`, `cost`) in new names.

---

## File Structure

**server** (`modules/ndopify-server/src/main/...`)
- `resources/db/migration/common/V<n>_0__mandate-visit-fee.sql`: adds `visit_fee_amount BIGINT NOT NULL DEFAULT 0`
  and `visit_fee_currency VARCHAR(3) NOT NULL DEFAULT ''` to `T_MANDATE` and `T_VISIT`.
- `resources/db/migration/common/V<n+1>_0__mandate-visit-fee-backfill.sql`: the idempotent copy from the contract to
  the mandate, then from the mandate to its visits.
- `kotlin/.../mandate/server/domain/MandateEntity.kt`: `visitFeeAmount: Long = 0`, `visitFeeCurrency: String = ""`
  (next to `coBrokerageRate`; #834's own fields are elsewhere in the class).
- `kotlin/.../mandate/server/service/VisitFees.kt` (new): `object VisitFees`, the shared validation.
- `kotlin/.../mandate/server/service/MandateService.kt`: `visitFee(mandate)` reads the mandate; new `updateVisitFee`.
- `kotlin/.../mandate/server/service/MandateContractService.kt`: the fee leaves `createContract`, `withTerms` and the
  `setTerms` call; `completeApproval` writes it to the mandate.
- `kotlin/.../mandate/server/endpoint/MandateEndpoints.kt`: `POST /{id}/visit-fee`.
- `kotlin/.../contract/server/domain/ContractEntity.kt`, `mapper/ContractMapper.kt`, `service/ContractService.kt`: the
  fee fields, `normalizeVisitFee` and `setTerms`'s `visitFee` parameter go.
- `kotlin/.../visit/server/domain/VisitEntity.kt`, `service/VisitService.kt`, `mapper/VisitMapper.kt`,
  `endpoint/VisitEndpoints.kt`: the Visit stores and returns its own fee.
- `src/test/resources/openapi/routes.txt`: refreshed (the demo's route parity).

**dto** (`modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/...`)
- `mandate/dto/UpdateMandateVisitFeeRequest.kt` (new); `error/dto/ErrorCode.kt` adds `MANDATE_VISIT_FEE_LOCKED`.
- KDoc only: `mandate/dto/Mandate.kt`, `visit/dto/Visit.kt`, `contract/dto/Contract.kt`,
  `contract/dto/CreateContractRequest.kt`, `mandate/dto/RequestMandateApprovalRequest.kt`.

**partner-central** (`modules/ndopify-partner-central/src/main/...`)
- `kotlin/.../npc/ui/mandate/MandateVisitFeeController.kt`, `MandateVisitFeeForm.kt`, `MandateVisitFeeRules.kt`,
  `ListingPublicationLookup.kt` (all new); `MandateCoBrokerageController.kt` uses the lookup.
- `kotlin/.../npc/client/ndopify/NdMandateClient.kt`: `updateVisitFee`.
- `kotlin/.../npc/ui/mandate/MandateController.kt`, `MandateViews.kt`, `MandateView.kt`: the section, its flash and
  its view.
- `kotlin/.../npc/ui/mandate/MandateContractForm.kt`, `MandateContractRules.kt`: the field goes.
- `resources/templates/mandate.html`, `templates/mandate/visit-fee.html` (new), `templates/mandate/contract.html`.
- `docs/prototype/partner-central/` (repository root): this story's delta.

**demo** (`modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/...`)
- `endpoint/MandateEndpoints.kt`: `POST /v1/mandates/{id}/visit-fee`; `world/`: contracts carry no fee.

---

### Task 1: The fee moves to the mandate (server, migration, approval path)

Covers AC7 (server side) and AC8.

**Files:**
- Create: the two migrations above; `mandate/server/service/VisitFees.kt`
- Modify: `MandateEntity.kt`, `MandateService.kt` (`visitFee`), `MandateContractService.kt`, `ContractEntity.kt`,
  `ContractMapper.kt`, `ContractService.kt`, the KDoc of the five DTOs above
- Modify the fixtures that insert the dropped mapping: `src/test/resources/db/test/contract/GetContractEndpoint.sql`,
  `db/test/mandate/GetMandateEndpoint.sql` and `db/test/visit/GetVisitEndpoint.sql` (the fee moves to the
  `T_MANDATE` insert)
- Test: `mandate/server/migration/MandateVisitFeeBackfillTest.kt` (new, with
  `db/test/mandate/MandateVisitFeeBackfill.sql`), `RequestMandateApprovalEndpointTest.kt`, `GetMandateEndpointTest.kt`,
  `GetContractEndpointTest.kt`, `ContractServiceTest.kt`, `CreateContractEndpointTest.kt`, `MandateServiceTest.kt`,
  `MandateContractGeneratorTest.kt`

**Interfaces:**
- Produces:
  - `MandateEntity.visitFeeAmount: Long` and `visitFeeCurrency: String`.
  - `object VisitFees { fun normalize(fee: Money, tenantCurrency: String): Money }`. It throws `BadRequestException`
    `HTTP_INVALID_PARAMETER`, on `visitFee.amount` (< 0) or `visitFee.currency` (neither blank nor the tenant's). It
    returns `Money(amount, tenantCurrency)`.
  - `MandateService.visitFee(mandate: MandateEntity): Money`, which returns `Money()` when `visitFeeCurrency` is blank.
  - `ContractService.setTerms(id, durationMonths, commissionRate)`, without `visitFee`.

- [ ] **Step 1: Write the failing tests**
  - `MandateVisitFeeBackfillTest`. Its fixture has, in tenant 1:
    - a contract with `5000`/`''` and its mandate;
    - a contract with `3000`/`'XAF'` and its mandate;
    - a contract with `0`/`''` and its mandate;
    - a mandate without a contract;
    - a mandate whose fee is already `7000`/`'XAF'`, with a contract of `5000`;
    - a visit of the first mandate.

    The test runs the backfill script with
    `ResourceDatabasePopulator(ClassPathResource("db/migration/common/<the backfill script>")).execute(dataSource)`.
    - `AC8 - a contract's fee is copied to its mandate, a blank currency becoming the tenant's`: the first two
      mandates read `5000 XAF` and `3000 XAF`.
    - `AC8 - a mandate without a contract fee keeps no fee`: the zero and no-contract mandates keep `0`/`''`.
    - `AC8 - an existing visit takes its mandate's fee`: the visit reads `5000 XAF`.
    - `AC8 - running the backfill twice changes nothing`: run the script again and assert the same values; the
      `7000` mandate stays `7000`.
  - `GetMandateEndpointTest`: `AC8 - the mandate answers its own fee, not its contract's`. The fixture's mandate holds
    `5000 XAF` and its contract none; `GET /v1/mandates/{id}` answers `visitFee = Money(5000, "XAF")`.
  - `GetContractEndpointTest`: `AC7 - a contract answers no visit fee` (`visitFee == Money()`).
  - `RequestMandateApprovalEndpointTest`:
    - `AC7 - sending the contract without a fee leaves the mandate's fee as it was`;
    - `AC7 - a visit fee sent with the approval is stored on the mandate` (an older client; amount `2000`, blank
      currency, stored with the tenant's);
    - `AC7 - a negative visit fee sent with the approval answers 400` (`HTTP_INVALID_PARAMETER`, `visitFee.amount`,
      nothing saved).

    Replace the existing assertions on `contract.visitFeeAmount`.
  - `MandateContractGeneratorTest`: the existing "no Frais de visite" test now builds its contract without the fee
    fields. Its assertion stays.

- [ ] **Step 2: Run them to see them fail**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateVisitFeeBackfillTest,GetMandateEndpointTest,GetContractEndpointTest,RequestMandateApprovalEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: compilation fails on the missing script and entity fields.

- [ ] **Step 3: Write the expand migration and map the mandate's fields**

  The expand script adds the two columns to `T_MANDATE` and to `T_VISIT` (the Visit's are read in Task 3). Add the
  fields to `MandateEntity`.

- [ ] **Step 4: Write the backfill script**

  First mandate, then visit:

  ```sql
  UPDATE T_MANDATE m
      JOIN T_CONTRACT c ON c.id = m.contract_id AND c.tenant_id = m.tenant_id
      JOIN T_TENANT t ON t.id = m.tenant_id
  SET m.visit_fee_amount = c.visit_fee_amount,
      m.visit_fee_currency = IF(c.visit_fee_currency = '', t.currency_code, c.visit_fee_currency)
  WHERE m.visit_fee_currency = '' AND c.visit_fee_amount > 0;

  UPDATE T_VISIT v
      JOIN T_MANDATE m ON m.id = v.mandate_id AND m.tenant_id = v.tenant_id
  SET v.visit_fee_amount = m.visit_fee_amount, v.visit_fee_currency = m.visit_fee_currency
  WHERE v.visit_fee_currency = '' AND m.visit_fee_currency <> '';
  ```

  A header comment says why it is re-runnable: it fills only fees never set, and every write of the new action stores
  a currency.

- [ ] **Step 5: Move the fee off the contract**
  - Remove `visitFeeAmount` and `visitFeeCurrency` from `ContractEntity`. Hibernate ignores the unmapped columns, and
    their `DEFAULT` keeps inserts valid.
  - `ContractMapper` sets `visitFee = Money()`.
  - `ContractService` drops `normalizeVisitFee`, the fee of `create` (it ignores `CreateContractRequest.visitFee`) and
    `setTerms`'s `visitFee` parameter.
  - Move `normalizeVisitFee`'s rule into `VisitFees.normalize`, with the same parameter names, so the error names stay
    `visitFee.amount` and `visitFee.currency`.
  - `MandateService.visitFee` reads `mandate.visitFeeAmount` and `visitFeeCurrency`.
  - `MandateContractService` changes three things:
    - `createContract` and `withTerms` no longer pass a fee;
    - `completeApproval` calls `setTerms` without it;
    - when `request?.visitFee != null`, `completeApproval` saves `VisitFees.normalize(...)` into the same
      `mandate.copy(status = PENDING_APPROVAL, …)`, so the version check above still guards one write.
  - Update the five DTO KDocs: `Mandate.visitFee` becomes "the mandate's own fee, paid to its agent at each visit; 0 =
    none", and the deprecations say "ignored since #835, removed in a later PR".

- [ ] **Step 6: Run the tests to see them pass**

  Run: the Step 2 command, plus `ContractServiceTest,CreateContractEndpointTest,MandateServiceTest,MandateContractGeneratorTest,GetVisitEndpointTest`.
  Expected: PASS.

- [ ] **Step 7: Commit**: `feat(server): store the visit fee on the mandate`

### Task 2: The mandate's visit-fee action (dto, server)

Covers AC1–AC6 on the API.

**Files:**
- Create: `ndopify-dto/.../mandate/dto/UpdateMandateVisitFeeRequest.kt`;
  `ndopify-server/src/test/kotlin/.../mandate/server/endpoint/UpdateMandateVisitFeeEndpointTest.kt` with
  `db/test/mandate/UpdateMandateVisitFeeEndpoint.sql`
- Modify: `ErrorCode.kt`, `MandateService.kt`, `MandateEndpoints.kt`, `src/test/resources/openapi/routes.txt`

**Interfaces:**
- Consumes: `VisitFees.normalize` and `MandateEntity.visitFee*` (Task 1).
- Produces:
  - `data class UpdateMandateVisitFeeRequest(val visitFee: Money = Money(), val version: Long? = null)`;
  - `ErrorCode.MANDATE_VISIT_FEE_LOCKED = "$PREFIX:mandate:visit-fee-locked"`;
  - `MandateService.updateVisitFee(id: Long, request: UpdateMandateVisitFeeRequest): MandateEntity`;
  - `POST /v1/mandates/{id}/visit-fee`, which answers `200` with no body.

- [ ] **Step 1: Write the failing endpoint tests**

  The fixture has, in tenant 1:
  - an APPROVED Search mandate of the signed-in agent;
  - an APPROVED Listing mandate with a DRAFT listing;
  - an APPROVED Listing mandate with a published listing and fee `5000 XAF`;
  - a Listing mandate without a listing;
  - a CLOSED and a CANCELLED mandate;
  - another agent's mandate.

  Tests:
  - `AC1 - a search mandate's fee is saved whatever the listings it was matched with`: `5000`, stored `5000 XAF`, and
    `GET` answers it.
  - `AC2 - a listing mandate whose listing is not published saves its fee`, and the same for the mandate with no
    listing.
  - `AC3 - a published listing's mandate refuses a new fee` (409 `MANDATE_VISIT_FEE_LOCKED`, stored fee unchanged).
  - `AC3 - a published listing's mandate refuses even its current fee` (`5000 XAF` again → 409).
  - `AC4 - a closed or cancelled mandate answers 409 MANDATE_ALREADY_CLOSED`.
  - `AC4 - another agent's mandate answers 403 MANDATE_ACCESS_DENIED`.
  - `AC4 - an unknown mandate answers 404 MANDATE_NOT_FOUND`.
  - `AC5 - a negative amount answers 400 on the visit fee amount`.
  - `AC5 - a foreign currency answers 400 on the visit fee currency`.
  - `AC5 - zero removes the fee`: stored `0` with the tenant's currency; `GET` answers `visitFee.amount == 0`.
  - `AC6 - a stale version answers 409 MANDATE_VERSION_CONFLICT and saves nothing`.

  Make the error-order cases distinguishable: a CLOSED mandate with a negative amount answers `MANDATE_ALREADY_CLOSED`,
  and the published one with a negative amount answers `MANDATE_VISIT_FEE_LOCKED`.

- [ ] **Step 2: Run them to see them fail**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='UpdateMandateVisitFeeEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: compilation fails on the missing request.

- [ ] **Step 3: Implement `MandateService.updateVisitFee`**

  It runs in `updateCoBrokerage`'s order, but without `ensureIsListing`:
  1. `findByIdForUpdate` (404);
  2. `access.ensureCanUpdate` (403);
  3. `ensureNotClosed` (409);
  4. `listingPublication.isPublished(mandate.id!!)` → 409 `MANDATE_VISIT_FEE_LOCKED`;
  5. `VisitFees.normalize(request.visitFee, tenant currency)` (400);
  6. the version check (409);
  7. save with `modifiedAt`.

  The KDoc states that order, that a Search mandate has no listing and so never locks, and that the contract is
  untouched. Add the endpoint next to `updateCoBrokerage`, with the same KDoc pointer.

- [ ] **Step 4: Propose the glossary term to the user**

  Never create or edit `GLOSSARY.md`: it is the user's file, written by no agent and never changed in a PR
  (`~/.bir/kit/references/README.md`, *The glossary*). Propose the term in the PR's notes for the user to add under
  *Visit and Offer*:

  ```markdown
  **Visit fee** · *Frais de visite*:
  What the Buyer pays the Agent directly for each Visit, set on the Mandate. A Visit keeps the fee it was requested with.
  ```

- [ ] **Step 5: Refresh the route list and run the tests**

  Run: `mvn -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false`,
  then the Step 2 command.
  Expected: `routes.txt` gains `POST /v1/mandates/{id}/visit-fee`, and the tests pass.

- [ ] **Step 6: Commit**: `feat(server): let the agent set a mandate's visit fee`

### Task 3: A Visit keeps the fee it was created with (server)

Covers AC9.

**Files:**
- Modify: `visit/server/domain/VisitEntity.kt`, `visit/server/service/VisitService.kt` (`create`, `createForAgent`),
  `visit/server/mapper/VisitMapper.kt`, `visit/server/endpoint/VisitEndpoints.kt`
- Test: `CreateVisitEndpointTest.kt`, `CreateMatchVisitEndpointTest.kt`, `GetVisitEndpointTest.kt` and their fixtures
  (the search mandate gets `visit_fee_amount`/`visit_fee_currency`)

**Interfaces:**
- Consumes: the `T_VISIT` columns (Task 1), `MandateEntity.visitFee*`.
- Produces:
  - `VisitEntity.visitFeeAmount: Long = 0` and `visitFeeCurrency: String = ""`;
  - `VisitMapper.toVisit(visit, listing, showCode)`, whose `visitFee` now comes from the entity (`Money()` when the
    currency is blank). The `visitFee` parameter is removed.

- [ ] **Step 1: Write the failing tests**
  - `CreateVisitEndpointTest`: `AC9 - a requested visit stores its mandate's fee` (the mandate's `5000 XAF` is on the
    saved `VisitEntity`).
  - `CreateMatchVisitEndpointTest`: `AC9 - a visit the agent books stores its mandate's fee`.
  - `GetVisitEndpointTest`:
    - `AC9 - a visit answers the fee it was created with, not the mandate's current one` (the fixture's visit has
      `5000 XAF`, its mandate now `8000 XAF`; the answer is `5000`);
    - `AC9 - a visit without a fee answers none`.

- [ ] **Step 2: Run them to see them fail**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateVisitEndpointTest,CreateMatchVisitEndpointTest,GetVisitEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL (no fields, or the mandate's current fee answered).

- [ ] **Step 3: Implement**
  - Both `VisitEntity(...)` constructions in `VisitService` copy `match.mandate.visitFeeAmount` and
    `visitFeeCurrency`.
  - `VisitEndpoints.get` stops looking up the mandate for the fee.
  - Update the entity's KDoc: the fee is frozen at creation, like the ids.

- [ ] **Step 4: Run the tests to see them pass** (the Step 2 command). Expected: PASS.

- [ ] **Step 5: Commit**: `feat(server): a visit keeps the fee it was requested with`

### Task 4: Partner Central: the visit-fee section and page; the contract form loses its field

Covers AC1–AC7 in the UI. This task ports the approved prototype.

**Files:**
- Create: `npc/ui/mandate/ListingPublicationLookup.kt`, `MandateVisitFeeController.kt`, `MandateVisitFeeForm.kt`,
  `MandateVisitFeeRules.kt`; `templates/mandate/visit-fee.html`
- Modify:
  - `NdMandateClient.kt`;
  - `MandateCoBrokerageController.kt` (uses the lookup);
  - `MandateController.kt`;
  - `MandateViews.kt`, `MandateView.kt`;
  - `MandateContractForm.kt`, `MandateContractRules.kt`;
  - `templates/mandate.html`, `templates/mandate/contract.html`.
- Test:
  - new: `MandateVisitFeeControllerTest.kt`, `MandateVisitFeeRulesTest.kt`, `MandateVisitFeeTemplateTest.kt`,
    `ListingPublicationLookupTest.kt`;
  - existing: `MandateViewsTest.kt`, `MandateTemplateTest.kt`, `MandateControllerTest.kt`,
    `MandateContractRulesTest.kt`, `MandateContractControllerTest.kt`, `MandateContractTemplateTest.kt`,
    `MandateCoBrokerageControllerTest.kt`, `NdMandateClientTest.kt`.

**Interfaces:**
- Consumes: `POST /v1/mandates/{id}/visit-fee` and `UpdateMandateVisitFeeRequest` (Task 2); `Mandate.visitFee`.
- Produces:
  - `NdMandateClient.updateVisitFee(id: Long, request: UpdateMandateVisitFeeRequest)`.
  - `@Component class ListingPublicationLookup(listingClient: NdListingClient)` with
    `fun published(mandate: Mandate, agentId: Long): Boolean?`. It is the body of `MandateCoBrokerageController.published`,
    moved: false without a listing, and null when a read fails.
  - `data class MandateVisitFeeForm(val visitFee: String = "", val version: Long? = null)`.
  - `object MandateVisitFeeRules` with:
    - `prefill(mandate: Mandate, formatter: TenantFormatter): MandateVisitFeeForm`, the amount in full with the
      tenant's grouping ("5 000"), or "0";
    - `amount(text: String): Long?`, moved from `MandateContractRules`; spaces are ignored and only digits ≥ 0 are
      accepted;
    - `errors(form): Map<String, String>`;
    - `request(form, currency): UpdateMandateVisitFeeRequest`.
  - `MandateController` constants `VISIT_FEE_OUTCOME = "visitFee"` and `VISIT_FEE_SAVED = "visit-fee-saved"`.
  - `MandateView.visitFee: VisitFeeView`, with `data class VisitFeeView(val amount: String?, val editable: Boolean)`.

- [ ] **Step 1: Write the failing tests**
  - `MandateVisitFeeRulesTest`:
    - `AC5 - a negative or non-numeric amount is a field error` (`"-1"`, `"abc"`, `""` give the approved error on
      `visitFee`);
    - `AC5 - zero is a valid amount`;
    - `AC1 - the request carries the amount in the tenant's currency and the page's version`.
  - `MandateVisitFeeControllerTest`, with standalone `MockMvc` and mocked clients:
    - `AC1 - GET prefills the form for an active search mandate`;
    - `AC1 - POST saves and comes back with the saved flash`
      (`redirect:/mandates/{id}`, flash `VISIT_FEE_OUTCOME = VISIT_FEE_SAVED`, `updateVisitFee` called with the
      form's `version`);
    - `AC2 - an active listing mandate whose listing is not published shows the form`;
    - `AC3 - a published listing's mandate redirects GET and POST to its page without a write`;
    - `AC4 - a mandate that is not active redirects to its page`;
    - `AC5 - an invalid amount re-renders the form with its error and no write`;
    - `AC6 - a 409 from the server comes back with the changed flash` (also 403 and 404; any other error → the failed
      flash).

    Unlike co-brokerage, a Search mandate is not sent back.
  - `MandateVisitFeeTemplateTest`:
    - `AC1 - the page shows the approved title, field, unit, hint and actions`;
    - `AC5 - the error shows next to the field with aria-invalid`.
  - `MandateViewsTest`:
    - `AC1 - the fee is the mandate's, compact` (`Money(5000, "XAF")` → `"5K FCFA"`, from the mandate even when the
      contract has none);
    - `AC5 - a zero fee has no amount`;
    - `AC3 - a published listing's mandate is not editable`;
    - `AC4 - a closed mandate is not editable`;
    - `AC1 - an active search mandate is editable`.
  - `MandateTemplateTest`:
    - `AC1 - the visit-fee section shows the amount and Modifier with its aria-label`;
    - `AC5 - no fee reads Aucun frais de visite`;
    - `AC3 - a locked fee shows no Modifier and no note`;
    - `AC7 - Termes du contrat no longer lists Frais de visite`.
  - `MandateControllerTest`: `AC1 - the saved flash reads Frais de visite enregistrés` (success), and the changed and
    failed texts from *Approved copy*.
  - `MandateContractTemplateTest`: `AC7 - the contract page has no visit-fee field`.
  - `MandateContractRulesTest`: `AC7 - the contract request sends no visit fee` (`request(...).visitFee == null`).
  - `ListingPublicationLookupTest`: the three outcomes (no listing → false, published → true, read failure → null).
  - `NdMandateClientTest`: `updateVisitFee` posts to `/v1/mandates/{id}/visit-fee`.

- [ ] **Step 2: Run them to see them fail**

  Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateVisitFee*Test,ListingPublicationLookupTest,MandateViewsTest,MandateTemplateTest,MandateControllerTest,MandateContract*Test,NdMandateClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: compilation fails on the missing classes.

- [ ] **Step 3: Implement the client, the lookup, the rules and the controller**

  `MandateVisitFeeController` (`/mandates/{id}/visit-fee`) follows `MandateCoBrokerageController` step for step:
  sign-in, load, `MandateRules.ACTIVE`, `ListingPublicationLookup.published`, render or act. Its outcome codes are
  `CHANGED_STATUSES = 403, 404, 409`. Differences:
  - it has no mandate-type check;
  - it reads no offer;
  - its POST takes the version from the form, not from the reloaded mandate, so AC6's stale page is caught.

  `MandateCoBrokerageController` drops its private `published` for the lookup; its tests keep passing unchanged.

- [ ] **Step 4: Port the prototype's markup**
  - `mandate.html`: delete the "Frais de visite" row of *Termes du contrat*. Add the section from
    `stories/835/prototype/mandate-search.html` (`data-visit-fee`, `data-visit-fee-edit`, `data-visit-fee-value`)
    right after the co-brokerage section, or after *Termes* when there is none. It shows on every status the page
    shows.
  - `mandate/visit-fee.html`: from `prototype/mandate/visit-fee.html` and `visit-fee-error.html`, Thymeleaf-bound with
    a hidden `version`.
  - `mandate/contract.html`: delete the field.
  - `MandateViews` builds `VisitFeeView` from `mandate.visitFee` (`compactMoney`). `editable` is
    `status in MandateRules.ACTIVE && !listingPublished`, the flag `MandateController` already passes.
  - `MandateController` renders `VISIT_FEE_OUTCOME` the way it renders `coBrokerageOutcome`.
  - `MandateContractForm` and `MandateContractRules` lose `visitFee`; `request` sends `visitFee = null`.

- [ ] **Step 5: Bring this story's delta into the standing prototype**

  In `docs/prototype/partner-central/`, bring in only what #835 changes:
  - add `mandate/visit-fee.html` (the default state);
  - remove the visit-fee field from `mandate/contract.html`;
  - in `v2/mandate.html` (and its sample data, where it renders the terms), move "Frais de visite" out of the terms
    into its own section, as on `prototype/mandate-search.html`.

  Copy no other story page wholesale. Never delete a baseline page.

- [ ] **Step 6: Run the tests to see them pass** (the Step 2 command, then
  `mvn -pl modules/ndopify-partner-central -am verify`). Expected: PASS, ktlint clean, coverage gate met.

- [ ] **Step 7: Commit**: `feat(npc): edit the visit fee on the mandate page`

### Task 5: The demo mock serves the new write

Lets `story demo` replay the UI scripts.

**Files:**
- Modify: `ndopify-demo/.../endpoint/MandateEndpoints.kt`, and the `world/` contract builders that set
  `Contract.visitFee` (`DemoMandates.kt`)
- Test: the demo's existing `MandateEndpointsTest` (or the module's endpoint test for mandates), and
  `ServerRouteParityTest`

**Interfaces:**
- Consumes: `UpdateMandateVisitFeeRequest` (Task 2); `routes.txt` (Task 2).

- [ ] **Step 1: Write the failing test**
  - `AC1 - the demo accepts a visit fee for the persona's own mandate` (200, the world unchanged);
  - another persona's mandate answers 403, as on the server.

- [ ] **Step 2: Implement**
  - `@PostMapping("/{id}/visit-fee")` answers 200 after `access.ownMandate(id)`. It has no listing check: a Search
    mandate is accepted.
  - The world's contracts drop their `visitFee`, since the server answers `Money()`.
  - The mandates keep the `visitFee` they already carry.
  - Update the class KDoc.

- [ ] **Step 3: Run** `mvn -pl modules/ndopify-demo -am verify`. Expected: PASS, `ServerRouteParityTest` included.

- [ ] **Step 4: Commit**: `feat(demo): accept a mandate's visit fee`

---

## QA

```yaml
- ac: AC1
  type: manual
  title: An agent sets the visit fee of a search mandate from its page
  as: busy-agent
  start: "partner-central: /mandates/<one of your Search mandates (Trouver un bien) that is not closed>"
  steps:
    - In the "Frais de visite" section, click "Modifier"
    - Type 5000 in "Frais de visite"
    - Click "Enregistrer"
    - Click "Modifier" again, type the amount the mandate had before, and click "Enregistrer"
  expect:
    - After the first save, the mandate page shows "Frais de visite enregistrés."
    - The "Frais de visite" section reads "Par visite" 5K FCFA
    - After the second save, the section shows the previous amount again (or "Aucun frais de visite" for 0)
    - "Termes du contrat" has no "Frais de visite" row
  prototype: .bir/stories/835/prototype/mandate-search-saved.html
  note: The last steps put the mandate back as it was, so the script can be run again.
- ac: AC2
  type: covered
  title: A listing mandate whose listing is not published saves its fee
  note: The same request and page as AC1; only the server's lock check and Partner Central's lookup differ, both decided in one module and tested there.
- ac: AC3
  type: manual
  title: A listing mandate whose listing is published shows its fee locked
  as: busy-agent
  start: "partner-central: /mandates/<one of your Listing mandates whose listing is published>"
  steps:
    - Look at the "Frais de visite" section
    - Open /mandates/<the same id>/visit-fee in the address bar
  expect:
    - The section shows the fee (or "Aucun frais de visite") and has no "Modifier"
    - Opening the visit-fee page lands back on the mandate page, with no form
  prototype: .bir/stories/835/prototype/mandate-listing-published.html
  note: TEST's listing reads decide the lock; that a save then answers 409 MANDATE_VISIT_FEE_LOCKED, even unchanged, is the AC3 endpoint tests'.
- ac: AC4
  type: covered
  title: A closed mandate, another agent's or an unknown one cannot change its fee
  note: Access, status and 404 checks decided in MandateService; endpoint and controller tests named AC4.
- ac: AC5
  type: covered
  title: An invalid amount is refused; 0 removes the fee
  note: Validation decided by VisitFees and MandateVisitFeeRules, tested at both levels.
- ac: AC6
  type: covered
  title: A save from a stale page is refused with the "mandate changed" message
  note: The optimistic version check and the flash mapping are each one module's logic.
- ac: AC7
  type: covered
  title: The contract page has no visit-fee field and sending a contract keeps the mandate's fee
  note: Template and request-approval endpoint tests named AC7.
- ac: AC8
  type: manual
  title: After the deployment, every mandate has the fee its contract had
  as: an operator with read access to TEST's database
  start: "server: TEST database, read-only session"
  steps:
    - Run SELECT m.id, m.visit_fee_amount, c.visit_fee_amount, m.modified_at FROM T_MANDATE m JOIN T_CONTRACT c ON c.id = m.contract_id WHERE c.visit_fee_amount > 0 AND m.visit_fee_amount <> c.visit_fee_amount;
    - Run SELECT COUNT(*) FROM T_VISIT v JOIN T_MANDATE m ON m.id = v.mandate_id JOIN T_CONTRACT c ON c.id = m.contract_id WHERE c.visit_fee_amount > 0 AND v.visit_fee_amount <> c.visit_fee_amount AND v.created_at < '<the deployment's time>';
    - In Partner Central, as busy-agent, open a mandate the first query does not list whose contract had a visit fee
  expect:
    - Every row the first query lists has a modified_at after the deployment (its fee was changed since); none before it
    - The second query answers 0
    - The mandate page's "Frais de visite" section shows its contract's fee
  note: Real data only exists on TEST; the backfill's own rules are the AC8 tests'. The contract's columns are no longer written, so they keep the fee each mandate had before the deployment. Read-only, so it can be run again. A fee set on a contract during the deployment may differ (see Risks).
- ac: AC9
  type: covered
  title: A visit keeps the fee it was created with
  note: Decided when VisitService creates the visit; endpoint tests named AC9.
```
