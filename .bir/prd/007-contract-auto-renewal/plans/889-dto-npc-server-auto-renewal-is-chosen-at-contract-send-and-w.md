# #889 Auto-renewal is chosen at contract send and written in the contract: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#889](https://github.com/wutsi/ndopify-mono/issues/889) (`UI: yes`)
**Base:** 6f74afce9286c7bb2e4759012b65a2c02c89e97f
**Builds on:** #886 ([its plan](../../../plans/886-npc-web-hide-the-visit-fee-from-the-agent-and-public-pages.md)) — it removes the visit fee and its comments from the send page's files (`MandateContractRules.kt`, `MandateContractController.kt`, `templates/mandate/contract.html`, `home.css`); this plan starts from that code and plans none of #886's steps.
**Prototype (approved):** [`.bir/prd/007-contract-auto-renewal/prototype/`](../prototype/README.md) — reused, `delta: none`.
Every criterion maps to a page and state the approved PRD-007 prototype already shows: the send page
(`../prototype/partner-central/mandate/contract.html`: new off, resent with on, validation error keeps the answer) and
the contract document (`../prototype/esignature/contract-document.html`, `../prototype/esignature/sign.html`: with
and without the clause). No designer is dispatched and no PRD §9 delta row is added.

**Goal:** The mandate contract send page offers *Renouvellement automatique* off by default, shows the duration clause
in *Ce que le client signera*, stores the option on the contract's terms until signature, and the contract document
states the renewal clause only when the option is on. Existing contracts keep their content and auto-renewal off.

**Architecture:** `ndopify-dto` adds an optional `autoRenewal` to `Contract`, `CreateContractRequest` and
`RequestMandateApprovalRequest`. `ndopify-server` adds one expand migration and column on `T_CONTRACT`, maps it in
`ContractMapper`, stores it in `ContractService.create` / `setTerms` and passes it through
`MandateContractService.requestApproval`; `MandateContractGenerator` passes it to the four MJML templates, which append
the tacit-renewal sentence to the existing duration sentence only when it is on. `ndopify-partner-central` adds the
checkbox to the send form, prefills and sends it, and renders the preview's duration clause driven by CSS `:has()` (no
page script change). `ndopify-esignature` and the signed-PDF renderer already display the stored contract content
unchanged.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA/Hibernate, Flyway on MySQL, Thymeleaf, MJML + Mustache, CSS;
tests use `kotlin.test`, `mockito-kotlin`, `TestRestTemplate` (server), standalone `MockMvc` (Partner Central), jsoup
and the page-scripts fixtures.

**Spec:** the story body of #889 (AC1–AC5, *Assumptions*, *Out of scope*) and PRD-007 §5.1, §5.2 and §6
(*Contract send page*, *Contract document*).

Paths below are relative to the repository root unless a task says otherwise: `dto/` is `modules/ndopify-dto/src/`,
`server/` is `modules/ndopify-server/src/`, `npc/` is `modules/ndopify-partner-central/src/` (`main/` and `test/`
under them).

## File Structure

| File | Change |
| --- | --- |
| `dto/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt` | Add `autoRenewal: Boolean = false` |
| `dto/main/kotlin/com/wutsi/ndopify/contract/dto/CreateContractRequest.kt` | Add `autoRenewal: Boolean = false` |
| `dto/main/kotlin/com/wutsi/ndopify/mandate/dto/RequestMandateApprovalRequest.kt` | Add `autoRenewal: Boolean? = null`; KDoc |
| `server/main/resources/db/migration/common/V<n>_0__contract-auto-renewal.sql` | New: add `auto_renewal BOOLEAN NOT NULL DEFAULT false` to `T_CONTRACT` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt` | Add `autoRenewal: Boolean = false` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt` | Map `autoRenewal` in `toContract` (not `ContractSummary`) |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` | Store it in `create`; add `autoRenewal: Boolean? = null` to `setTerms`; KDoc |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractService.kt` | Pass it through `createContract`, `withTerms`, `completeApproval`; KDoc |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGenerator.kt` | Pass `auto_renewal` to the templates |
| `server/main/resources/mandate/contract/{search,listing,search_sale,listing_sale}.mjml` | Append the tacit-renewal sentence when `auto_renewal` is on |
| `server/test/kotlin/.../contract/server/service/ContractServiceTest.kt` | AC3, AC5 create/setTerms tests |
| `server/test/kotlin/.../contract/server/endpoint/CreateContractEndpointTest.kt` | AC3 create stores it; default off |
| `server/test/kotlin/.../contract/server/endpoint/GetContractEndpointTest.kt`, `server/test/resources/db/test/contract/GetContractEndpoint.sql` | AC5 off on an existing row; AC3 mapped on (`c-2`) |
| `server/test/kotlin/.../mandate/server/endpoint/RequestMandateApprovalEndpointTest.kt` | AC3 pass-through on new, reused and omitted option; update `setTerms` verifies to four args |
| `server/test/kotlin/.../mandate/server/service/MandateContractGeneratorTest.kt` | AC4 clause on/off across the four templates |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractForm.kt` | Add `autoRenewal: Boolean = false` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRules.kt` | Prefill, errors-doc and `request` carry `autoRenewal` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt` | KDoc only (keep #886's no-visit-fee wording) |
| `npc/main/resources/templates/mandate/contract.html` | Checkbox + helper, preview duration clause, header comment |
| `npc/main/assets/css/home.css` | CSS-driven month value and renewal sentence `:has()` rules |
| `npc/test/kotlin/.../ui/mandate/MandateContractRulesTest.kt` | AC3 prefill/request tests; update the AC7 expected request |
| `npc/test/kotlin/.../ui/mandate/MandateContractControllerTest.kt` | AC3 send/prefill tests; update expected requests to four args |
| `npc/test/kotlin/.../ui/mandate/MandateContractTemplateTest.kt` | AC1, AC2, AC3 template tests; update preview terms list |
| `npc/test/kotlin/.../npc/BundledAssetsTest.kt` | AC2 CSS rules bundled |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, YAGNI-2.** Scope is `ndopify-dto`, `ndopify-server` and
  `ndopify-partner-central` only. No `ndopify-esignature`, `ndopify-demo`, `ndopify-web`, `ndopify-cli`, `docs/prototype/`,
  PRD, `PRODUCT.md` or `GLOSSARY.md` edit. No new endpoint, error code, notification, job or script. No new page
  component, token or CSS file: reuse `.choice`, `.review`, `.field__hint`, `.contract-preview` and the existing tokens.
- **DRY-2, KISS-5.** The renewal sentence belongs to each contract template's own text, as every section of the four
  settled templates already does; no shared MJML partial is added for one sentence. The clause is a plain sentence in
  the four templates (Mustache boolean section); no client-side interpolation. Partner Central's preview restates the
  clause in `contract.html`, as it already restates the terms; the template comment and tests keep both sides in step.
- **API-1, API-3, API-5, API-8.** The DTO stays wire-compatible: `Contract.autoRenewal` and
  `CreateContractRequest.autoRenewal` are additive with default `false`; `RequestMandateApprovalRequest.autoRenewal` is
  nullable and default `null` (keeps the contract's current option, off for a new contract). Every DTO field carries
  its KDoc. Old clients omitting the field keep today's behavior; an old server omitting the response field reads as
  `false`. Do not add `autoRenewal` to `ContractSummary` yet (no page reads it from a summary).
- **DATA-1, DATA-2, DATA-3.** Add the next free `V<n>_0__contract-auto-renewal.sql` on `main` when implemented
  (`V59_0` is the highest at this base; name it `contract-auto-renewal`). The column is expand-only:
  `BOOLEAN NOT NULL DEFAULT false`. Never edit an applied migration. Existing rows read false; their stored content URL
  and hash are untouched.
- **TEN-1, TEN-2, TEN-3.** The column stays on the tenant-scoped `T_CONTRACT` and is read/written through the existing
  tenant-filtered entity and service; no manual predicate and no new access path. Every contract write keeps
  `ensureNotClosed` under the contract lock, so the option changes only while DRAFT or PENDING_SIGNATURE.
- **AUTH-2, AUTH-3, SEC-2, SEC-5.** The server enforces who may send/change terms as today (`MandateAccessService`,
  contract lock); no new surface. The checkbox is a Boolean with no user text in the contract; the clause is static
  French text escaped by Mustache/MJML. No personal data or secret is added to a log, error or DTO.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-5, DS-1, DS-2, DS-3, DS-5, DS-6.** Port the approved prototype, do not
  redesign it. The send page stays server-rendered and works without JavaScript: the clause follows `:has()` on the
  duration select and checkbox. The checkbox has a visible label, its helper is wired with `aria-describedby`, and a
  validation error re-renders the page with the answers kept (native checkbox binding, POST-redirect-GET on success).
  UI copy is French through the existing template wording; dates/amounts unchanged. No new colour, spacing, radius or
  token; use the `.choice` row and `.field__hint` already in the design system. The duration row keeps the on-state
  height so toggling does not shift the form (approved prototype owner review fix).
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named `AC<n> - <intent>` at its
  level: server endpoint/service tests for what the API stores and answers, generator/template tests for the contract
  text, standalone `MockMvc`/jsoup and `BundledAssetsTest` for Partner Central plus the page-scripts fixture.
  `kotlin.test`, `mockito-kotlin`, `TestRestTemplate`, `MockMvc`, jsoup only.
- **DOC-2, DOC-3.** Update the KDoc, template comments and test comments that name the terms or preview, without
  restating the code; keep #886's no-visit-fee wording. No `AGENTS.md` edit.
- **Exact approved copy (PRD-007 §6, approved prototype):** checkbox label `Renouvellement automatique`; helper `Le
  mandat sera renouvelé automatiquement pour la même durée à chaque échéance. Vous ou le client pourrez arrêter le
  renouvellement avant l'échéance.`; preview row label `Durée du mandat`; fixed sentence `Le présent mandat est conclu
  pour une durée de <N> mois, à compter de la date de sa signature.`; renewal sentence `Il est renouvelé tacitement
  pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance.` The
  renewal sentence follows the fixed one after one space, in the preview and in the contract document.
- **Do not change:** `ContractSummary`, the e-signature portal, the signed-PDF renderer, the demo world and mock,
  the visit fee or its page, the mandate page's *Termes du contrat* (renewal state and history arrive in #890/#891),
  renewal/stop/reminder e-mails, the lease agreement flow and template, or existing stored contract content.

## Review Focus

- **The option cannot be edited after signature.** `setTerms` still calls `ensureNotClosed` first, so a SIGNED,
  CANCELLED or EXPIRED contract answers 409 (`CONTRACT_ALREADY_SIGNED`, `CONTRACT_CANCELLED`, `CONTRACT_EXPIRED`)
  for `autoRenewal` too. The send page only opens for ASSIGNED / PENDING_APPROVAL mandates. Tests pin the new field on
  both sides.
- **Signed content and terms move together.** `MandateContractService` generates content from `.withTerms` (which
  now carries `autoRenewal`) and persists with `setTerms(..., request?.autoRenewal)` plus `setContent` in the same
  transaction step 3. A request that omits `autoRenewal` must keep the reused contract's current option in both the
  content and the row; a new contract with it omitted gets `false`. Check the three passthrough cases in
  `RequestMandateApprovalEndpointTest`.
- **The four template clauses.** All four files (`search.mjml`, `listing.mjml`, `search_sale.mjml`,
  `listing_sale.mjml`) must keep today's sentence character-for-character when off, including its comma
  (`mois, à compter`). With `auto_renewal` true each renders exactly one renewal sentence after `signature.`:
  `MandateContractGeneratorTest` renders all four with true and false. Check no clause appears in the signed template
  when off and no clause is duplicated.
- **Preview without JavaScript.** The checkbox is `name="autoRenewal" value="true"` with `th:checked="${form.autoRenewal}"`;
  the preview renders all `${months}` values as spans in one grid cell, and `home.css` toggles the selected month and
  the renewal sentence through `body:has(...)`. Keep the `option:last-child` rule for an API-set duration outside
  1–12; the template test pins the 24-month span. No `mandate.js` change, and a validation error keeps both the
  selected duration and the checkbox checked while the preview matches.
- **No dead or duplicated copy.** The preview row's renewal copy is in `contract.html` only; the contract sentence is
  in each MJML template only. Do not add it to `ContractSummary`, a message bundle, the e-signature templates or a
  script. Do not remove or alter the visit-fee closing comment from #886.
- **Build gates.** `mvn -Pfast -pl modules/ndopify-partner-central -am test` runs the page-scripts suite, which needs
  every template test's fixture; run the whole module suite, not a filtered `-Dtest=...` alone. `BundledAssetsTest`
  asserts the minified CSS selector text (attribute quotes stripped or kept as the bundler emits); update its exact
  strings only if the bundler's output changes.
- **Existing rows and migration.** The new migration adds a `NOT NULL DEFAULT false` column; fixture inserts that
  omit it keep working. Do not backfill content or touch `content_url` / `content_hash`; existing contracts keep their
  stored content. The test SQL `GetContractEndpoint.sql` sets `c-2`'s `auto_renewal` true; `c-1` keeps the default.

---

### Task 1: DTO and server contract terms (AC3, AC5)

**Files:** `dto/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt`,
`dto/main/kotlin/com/wutsi/ndopify/contract/dto/CreateContractRequest.kt`,
`dto/main/kotlin/com/wutsi/ndopify/mandate/dto/RequestMandateApprovalRequest.kt`;
`server/main/resources/db/migration/common/V<n>_0__contract-auto-renewal.sql` (new);
`server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt`,
`server/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt`,
`server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`,
`server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractService.kt`.
Tests: `ContractServiceTest`, `CreateContractEndpointTest`, `GetContractEndpointTest` (+
`GetContractEndpoint.sql`), `RequestMandateApprovalEndpointTest`.

- [ ] **Step 1: Failing tests first.** Add the tests below; they fail until Steps 2–3 add the field and pass-through.
  In `ContractServiceTest` add `assertFalse`/`assertTrue` imports and:

  ```kotlin
  @Test
  fun `AC5 - create stores auto-renewal, off by default`() {
      assertFalse(service.create(request(ContractType.SEARCH, commissionRate = 8.33)).autoRenewal)
      assertTrue(service.create(request(ContractType.SEARCH, commissionRate = 8.33).copy(autoRenewal = true)).autoRenewal)
  }

  @Test
  fun `AC3 - auto-renewal is saved, a null keeps it and a signed contract refuses it`() {
      val draft = ContractEntity(id = "c-1", status = ContractStatus.PENDING_SIGNATURE, autoRenewal = false)
      doReturn(draft).whenever(dao).findByIdForUpdate("c-1")
      doReturn(draft.copy(autoRenewal = true)).whenever(dao).save(any())

      assertTrue(service.setTerms("c-1", autoRenewal = true).autoRenewal)

      val on = ContractEntity(id = "c-2", status = ContractStatus.DRAFT, autoRenewal = true)
      doReturn(on).whenever(dao).findByIdForUpdate("c-2")
      assertTrue(service.setTerms("c-2").autoRenewal)

      doReturn(ContractEntity(id = "c-3", status = ContractStatus.SIGNED, autoRenewal = false))
          .whenever(dao).findByIdForUpdate("c-3")
      assertFailsWith<ConflictException> { service.setTerms("c-3", autoRenewal = true) }
  }
  ```

  In `CreateContractEndpointTest`, add `assertFalse(contract.autoRenewal)` to `create` next to
  `assertEquals(6, contract.durationMonths)`, and add:

  ```kotlin
  @Test
  fun `AC3 - create stores auto-renewal`() {
      val response = rest.postForEntity(
          "/v1/contracts",
          request.copy(autoRenewal = true),
          CreateContractResponse::class.java,
      )

      assertEquals(HttpStatus.OK, response.statusCode)
      assertTrue(dao.findById(response.body!!.contractId).get().autoRenewal)
  }
  ```

  In `GetContractEndpointTest`, add `assertFalse(contract.autoRenewal)` next to `assertEquals(6, contract.durationMonths)`
  in `get`, and `assertTrue(response.body!!.contract.autoRenewal)` in `get - a sale contract's rate`. In
  `server/test/resources/db/test/contract/GetContractEndpoint.sql` add `auto_renewal` to the `c-2` insert with value
  `true`:

  ```sql
  -- A sale contract: its commission is stored in % of the sale price, with auto-renewal on
  INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, created_at, commission_rate, commission_rate_percent) VALUES
      ('c-2', 1, 'MNDT-2024-000002', 'SALE_SEARCH', 'PENDING_SIGNATURE', 6, true, '2024-05-20 00:00:00', 7, null);
  ```

  In `RequestMandateApprovalEndpointTest`, update the four existing `setTerms` verifies to pass the fourth argument
  (`null` for now): `setTerms("c-4", 3, 8.33, null)`, `setTerms("c-7", 12, 7.0, null)`,
  `setTerms("c-1", null, 7.5, null)`, `setTerms("c-1", null, 8.33, null)`. Add:

  ```kotlin
  @Test
  fun `AC3 - request approval stores auto-renewal on a new contract and its content`() {
      val response = rest.postForEntity(
          "/v1/mandates/1/request-approval",
          RequestMandateApprovalRequest(autoRenewal = true),
          Any::class.java,
      )

      assertEquals(HttpStatus.OK, response.statusCode)
      val created = argumentCaptor<CreateContractRequest>()
      verify(contractService).create(created.capture())
      assertTrue(created.firstValue.autoRenewal)
      val generated = argumentCaptor<ContractEntity>()
      verify(contractGenerator).generate(any(), generated.capture())
      assertTrue(generated.firstValue.autoRenewal)
      verify(contractService).setTerms("c-1", null, 8.33, true)
  }

  @Test
  fun `AC3 - request approval changes auto-renewal on a reused contract`() {
      val response = rest.postForEntity(
          "/v1/mandates/4/request-approval",
          RequestMandateApprovalRequest(autoRenewal = true),
          Any::class.java,
      )

      assertEquals(HttpStatus.OK, response.statusCode)
      val generated = argumentCaptor<ContractEntity>()
      verify(contractGenerator).generate(any(), generated.capture())
      assertTrue(generated.firstValue.autoRenewal)
      verify(contractService).setTerms("c-4", null, 8.33, true)
  }

  @Test
  fun `AC3 - request approval omitting auto-renewal keeps the contract's current option`() {
      val on = ContractEntity(id = "c-4", autoRenewal = true)
      doReturn(on).whenever(contractService).findById("c-4")
      doReturn(on).whenever(contractService).findByIdForUpdate("c-4")

      val response = rest.postForEntity("/v1/mandates/4/request-approval", null, Any::class.java)

      assertEquals(HttpStatus.OK, response.statusCode)
      val generated = argumentCaptor<ContractEntity>()
      verify(contractGenerator).generate(any(), generated.capture())
      assertTrue(generated.firstValue.autoRenewal)
      verify(contractService).setTerms("c-4", null, 8.33, null)
  }
  ```

  Compile the tests: `mvn -Pfast -pl modules/ndopify-server -am test-compile`. The endpoint tests need the local
  MySQL of the module (`mvn -pl modules/ndopify-server -am verify`); run that at the end of Task 1.

- [ ] **Step 2: DTO and migration.** In `Contract.kt` add after `durationMonths`:

  ```kotlin
  // The auto-renewal option chosen at send, off by default (PRD-007)
  val autoRenewal: Boolean = false,
  ```

  In `CreateContractRequest.kt` add after `durationMonths`:

  ```kotlin
  // The auto-renewal option, off by default; chosen on the mandate contract send page
  val autoRenewal: Boolean = false,
  ```

  In `RequestMandateApprovalRequest.kt` add the field and update its KDoc to name auto-renewal:

  ```kotlin
  data class RequestMandateApprovalRequest(
      val durationMonths: Int? = null,
      val visitFee: Money? = null,
      val commissionRate: Double? = null,
      val autoRenewal: Boolean? = null,
  )
  ```

  Its KDoc says a null value keeps the contract's current terms (or the tenant default for a new one; auto-renewal off
  for a new contract) and leaves the mandate's fee as it is. Create the migration at the next free
  `V<n>_0__contract-auto-renewal.sql` (`V60_0` at this base; never edit an applied one):

  ```sql
  ALTER TABLE T_CONTRACT
      ADD COLUMN auto_renewal BOOLEAN NOT NULL DEFAULT false;
  ```

- [ ] **Step 3: Server storage and pass-through.** In `ContractEntity.kt` add `val autoRenewal: Boolean = false` after
  `durationMonths` with the comment `// Chosen at contract send; off by default (PRD-007)`. In `ContractMapper.kt`
  `toContract` add `autoRenewal = entity.autoRenewal,` after `durationMonths = entity.durationMonths,` (leave
  `toContractSummary` unchanged). In `ContractService.kt` `create`, add `autoRenewal = request.autoRenewal,` to the
  `ContractEntity` constructor after `durationMonths`. In `ContractService.kt` `setTerms`, add the fourth parameter
  `autoRenewal: Boolean? = null` and, before the return:

  ```kotlin
  if (autoRenewal != null) {
      updated = updated.copy(autoRenewal = autoRenewal)
  }
  ```

  Update `setTerms`'s KDoc to say auto-renewal may be turned on or off until the contract is signed. In
  `MandateContractService.kt`: in `createContract` add `autoRenewal = request?.autoRenewal ?: false,` next to
  `durationMonths`; in `withTerms` add `autoRenewal = request?.autoRenewal ?: autoRenewal,`; in `completeApproval` pass
  `request?.autoRenewal` as the fourth argument of `contractService.setTerms`; update the `requestApproval` KDoc to
  name the auto-renewal option and that a new contract defaults it off.

- [ ] **Step 4: Verify the server.** Run
  `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite through MySQL, the coverage gate) and report
  red → green. Commit `feat(server): store auto-renewal on the contract terms` (`Refs #889`).

---

### Task 2: Contract templates and generator (AC4)

**Files:** `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGenerator.kt`;
`server/main/resources/mandate/contract/search.mjml`, `listing.mjml`, `search_sale.mjml`, `listing_sale.mjml`.
Tests: `MandateContractGeneratorTest` (the four real templates are rendered through `MailBodyResolver`).

- [ ] **Step 1: Failing AC4 test.** Add to `MandateContractGeneratorTest`:

  ```kotlin
  @Test
  fun `AC4 - every mandate contract states the renewal clause only with auto-renewal on`() {
      val listing = mandate.copy(mandateType = MandateType.LISTING)
      val saleSearch = mandate.copy(
          listingType = ListingType.SALE,
          pricePeriodicityType = PeriodicityType.UNKNOWN,
      )
      val saleListing = listing.copy(
          listingType = ListingType.SALE,
          pricePeriodicityType = PeriodicityType.UNKNOWN,
      )
      val fixed = "Le présent mandat est conclu pour une durée de 6 mois, à compter de la date de sa signature."
      val clause = "Il est renouvelé tacitement pour cette même durée à chaque échéance, " +
          "sauf opposition de l'une des parties notifiée avant l'échéance."
      for (mandate_ in listOf(mandate, listing, saleSearch, saleListing)) {
          val on = generator.generate(
              mandate_,
              contract.copy(autoRenewal = true, commissionRatePercent = BigDecimal("7")),
          )
          assertTrue(on.contains("$fixed $clause"), on)

          val off = generator.generate(
              mandate_,
              contract.copy(autoRenewal = false, commissionRatePercent = BigDecimal("7")),
          )
          assertTrue(off.contains(fixed), off)
          assertFalse(off.contains(clause), off)
      }
  }
  ```

  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractGeneratorTest' -Dsurefire.failIfNoSpecifiedTests=false` and report red → green.

- [ ] **Step 2: Pass the option to the templates.** In `MandateContractGenerator.context` add
  `"auto_renewal" to contract.autoRenewal,` next to `"duration_months" to contract.durationMonths,`. In each of the four
  templates, after the existing duration sentence ending `... à compter de la date de sa` / `signature.`, append the
  renewal section on the same line:

  ```html
  signature.{{#auto_renewal}} Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance.{{/auto_renewal}}
  ```

  The existing fixed sentence stays character-for-character, including its comma. The rendered output is
  `... de 6 mois, à compter de la date de sa signature. Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance.` when on, and the fixed sentence alone when off.

- [ ] **Step 3: Verify the server.** Run `mvn -Pfast -pl modules/ndopify-server -am test` (or the generator/template
  tests) and then `mvn -pl modules/ndopify-server -am verify`; report red → green. Commit
  `feat(server): write auto-renewal in the mandate contract clause` (`Refs #889`).

---

### Task 3: Partner Central send page (AC1, AC2, AC3 front)

**Files:** `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractForm.kt`,
`MandateContractRules.kt`, `MandateContractController.kt` (KDoc only);
`npc/main/resources/templates/mandate/contract.html`; `npc/main/assets/css/home.css`.
Tests: `MandateContractRulesTest`, `MandateContractControllerTest`, `MandateContractTemplateTest`,
`BundledAssetsTest`.

- [ ] **Step 1: Failing tests first.**
  - In `MandateContractRulesTest`, update `AC7 - the contract request sends no visit fee`'s expected request to
    `RequestMandateApprovalRequest(3, null, 8.33, false)` and add:

    ```kotlin
    @Test
    fun `AC3 - prefill and request carry auto-renewal, off by default`() {
        assertEquals(
            MandateContractForm("3", "5", autoRenewal = true),
            MandateContractRules.prefill(Contract(durationMonths = 3, autoRenewal = true), ",", sale = true),
        )
        assertEquals(false, MandateContractRules.prefill(null, ",", sale = true).autoRenewal)
        assertEquals(true, MandateContractRules.request(MandateContractForm("3", "5", autoRenewal = true)).autoRenewal)
        assertEquals(false, MandateContractRules.request(MandateContractForm("3", "5")).autoRenewal)
    }
    ```

  - In `MandateContractControllerTest`, change the four expected `requestApproval` requests to the fourth argument
    `false` (`RequestMandateApprovalRequest(6, null, 7.0, false)`, `(3, null, 8.33, false)`,
    `(24, null, 8.33, false)`), and add:

    ```kotlin
    @Test
    fun `AC3 - send posts auto-renewal when the box is ticked`() {
        val result = mvc.perform(form("durationMonths" to "3", "commissionRate" to "8,33", "autoRenewal" to "true"))
            .andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        verify(mandateClient).requestApproval(201, RequestMandateApprovalRequest(3, null, 8.33, true))
    }

    @Test
    fun `AC3 - a reopened send page pre-fills the contract's auto-renewal`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 3, autoRenewal = true)).whenever(contractClient).get("c-201")

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals(MandateContractForm("3", "8,33", autoRenewal = true), model(result)["form"])
    }
    ```

  - In `MandateContractTemplateTest`, update `the preview sits above the form`'s expected term list to
    `listOf("Loyer maximum", "Durée du bail", "Emménagement souhaité", "Durée du mandat")` and add:

    ```kotlin
    @Test
    fun `AC1 - the send page offers auto-renewal off by default with its helper and the duration clause`() {
        val page = render("/mandates/201/contract")

        val checkbox = page.selectFirst("input[type=checkbox][name=autoRenewal]")!!
        assertEquals("autoRenewal", checkbox.id())
        assertEquals("true", checkbox.attr("value"))
        assertFalse(checkbox.hasAttr("checked"))
        assertEquals("Renouvellement automatique", page.selectFirst("label.choice span")?.text())
        assertEquals(
            "Le mandat sera renouvelé automatiquement pour la même durée à chaque échéance. " +
                "Vous ou le client pourrez arrêter le renouvellement avant l'échéance.",
            text(page.selectFirst("#autoRenewal-hint")),
        )
        assertEquals("autoRenewal-hint", checkbox.attr("aria-describedby"))
        val clause = page.selectFirst("[data-preview-duration] [data-preview-clause]")!!
        assertEquals("Durée du mandat", page.selectFirst("[data-preview-duration] dt")?.text())
        assertEquals(
            (1..12).map { "$it mois," },
            clause.select(".preview-clause__months > span").map { it.text() },
        )
        assertEquals(
            "Il est renouvelé tacitement pour cette même durée à chaque échéance, " +
                "sauf opposition de l'une des parties notifiée avant l'échéance.",
            clause.selectFirst("[data-renewal=on]")?.text()?.trim(),
        )
    }

    @Test
    fun `AC2 - a validation error keeps the duration and auto-renewal answers in the preview`() {
        val page = render(
            post("/mandates/201/contract")
                .param("durationMonths", "3")
                .param("commissionRate", "25")
                .param("autoRenewal", "true"),
        )

        assertTrue(page.selectFirst("input[name=autoRenewal]")!!.hasAttr("checked"))
        assertEquals("3", page.selectFirst("select[name=durationMonths] option[selected]")?.attr("value"))
        assertEquals(
            "3 mois,",
            page.selectFirst("[data-preview-clause] .preview-clause__months > span[data-duration=3]")?.text(),
        )
    }

    @Test
    fun `AC3 - a reopened send page checks the contract's saved auto-renewal`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 3, autoRenewal = true)).whenever(contractClient).get("c-201")

        val page = render("/mandates/201/contract")

        assertTrue(page.selectFirst("input[name=autoRenewal]")!!.hasAttr("checked"))
    }

    @Test
    fun `an API-set duration also has its month value in the preview clause`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 24)).whenever(contractClient).get("c-201")

        val page = render("/mandates/201/contract")

        assertEquals(
            "24 mois,",
            page.selectFirst("[data-preview-clause] .preview-clause__months > span[data-duration=24]")?.text(),
        )
    }
    ```

  - In `BundledAssetsTest`, add:

    ```kotlin
    @Test
    fun `AC2 - the contract preview duration clause and auto-renewal follow the form in CSS`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(css.contains(".preview-clause__months{display:inline-grid"), "the month values stack in one cell")
        assertTrue(
            css.contains("body:has(#autoRenewal:checked) [data-preview-clause] [data-renewal=on]{visibility:visible}"),
            "ticking auto-renewal reveals the renewal sentence without script",
        )
        assertTrue(
            css.contains("body:has(#contractDuration option[value=\"12\"]:checked) [data-preview-clause] [data-duration=\"12\"]"),
            "the selected duration shows its month value",
        )
    }
    ```

  Run the Partner Central module's whole suite (its page-scripts goal needs every template test's fixture):
  `mvn -Pfast -pl modules/ndopify-partner-central -am test`; report red → green. (A filtered `-Dtest=...` run still
  fires `page-script-tests` and fails on the missing fixtures of the tests not run.)

- [ ] **Step 2: Form and rules.** In `MandateContractForm.kt` add `val autoRenewal: Boolean = false` as the third field
  and update its KDoc to name auto-renewal. In `MandateContractRules.kt`: add `autoRenewal = contract?.autoRenewal ?: false,`
  to `prefill`, add `autoRenewal = form.autoRenewal,` to `request`, and update the object KDoc to say the option is off
  by default and reopens on the contract's saved value. In `MandateContractController.kt`, update the class KDoc to
  name the auto-renewal option in the terms the agent confirms (keep #886's wording that the visit fee lives on the
  mandate and is edited on the visit-fee page). No controller logic changes: the form already binds and re-renders.

- [ ] **Step 3: Template and CSS.** In `npc/main/resources/templates/mandate/contract.html`:
  - Update the header comment to name auto-renewal in the terms and the CSS-driven duration clause in
    *Ce que le client signera* (keep #886's no-visit-fee sentences).
  - After the first `<dl ... data-preview-terms>` block and before `<p class="contract-preview__edit">`, add the
    duration row:

    ```html
    <dl class="review review--reference" data-preview-duration>
        <div class="review__item">
            <dt class="review__term">Durée du mandat</dt>
            <dd class="review__value" data-preview-clause>
                <span>Le présent mandat est conclu pour une durée de <span class="preview-clause__months"><span th:each="month : ${months}" th:attr="data-duration=${month}" th:text="|${month} mois,|">6 mois,</span></span> à compter de la date de sa signature.<span data-renewal="on"> Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance.</span></span>
            </dd>
        </div>
    </dl>
    ```

  - In the form, after the duration field's closing `</div>` and before the commission comment, add:

    ```html
    <div class="field">
        <label class="choice">
            <input type="checkbox" id="autoRenewal" name="autoRenewal" value="true"
                   th:checked="${form.autoRenewal}"
                   aria-describedby="autoRenewal-hint" data-auto-renewal>
            <span>Renouvellement automatique</span>
        </label>
        <p class="field__hint" id="autoRenewal-hint">Le mandat sera renouvelé automatiquement pour la
            même durée à chaque échéance. Vous ou le client pourrez arrêter le renouvellement avant
            l'échéance.</p>
    </div>
    ```

  - In `npc/main/assets/css/home.css`, after `.contract-preview__hint` and before `.contract-preview__edit`, add the
    clause rules ported from the approved prototype, plus the `option:last-child` rule for an API-set duration:

    ```css
    /* #889: the duration clause of "Ce que le client signera" follows the form's duration and auto-renewal
       controls without script. Every month value shares one grid cell, so the row always holds the on-state
       clause's height. */
    #autoRenewal-hint,
    [data-preview-clause] {
        text-wrap: pretty;
    }

    .preview-clause__months {
        display: inline-grid;
        vertical-align: baseline;
    }

    .preview-clause__months > span {
        grid-area: 1 / 1;
        visibility: hidden;
    }

    [data-preview-clause] [data-renewal="on"] {
        visibility: hidden;
    }

    body:has(#autoRenewal:checked) [data-preview-clause] [data-renewal="on"] {
        visibility: visible;
    }

    body:has(#contractDuration option[value="1"]:checked) [data-preview-clause] [data-duration="1"],
    body:has(#contractDuration option[value="2"]:checked) [data-preview-clause] [data-duration="2"],
    body:has(#contractDuration option[value="3"]:checked) [data-preview-clause] [data-duration="3"],
    body:has(#contractDuration option[value="4"]:checked) [data-preview-clause] [data-duration="4"],
    body:has(#contractDuration option[value="5"]:checked) [data-preview-clause] [data-duration="5"],
    body:has(#contractDuration option[value="6"]:checked) [data-preview-clause] [data-duration="6"],
    body:has(#contractDuration option[value="7"]:checked) [data-preview-clause] [data-duration="7"],
    body:has(#contractDuration option[value="8"]:checked) [data-preview-clause] [data-duration="8"],
    body:has(#contractDuration option[value="9"]:checked) [data-preview-clause] [data-duration="9"],
    body:has(#contractDuration option[value="10"]:checked) [data-preview-clause] [data-duration="10"],
    body:has(#contractDuration option[value="11"]:checked) [data-preview-clause] [data-duration="11"],
    body:has(#contractDuration option[value="12"]:checked) [data-preview-clause] [data-duration="12"],
    body:has(#contractDuration option:last-child:checked) [data-preview-clause] .preview-clause__months > span:last-child {
        visibility: visible;
    }
    ```

  No `mandate.js` or `build-assets.mjs` change: the page still posts without JavaScript and the existing fixture
  covers the new markup.

- [ ] **Step 4: Verify Partner Central.** Run `mvn -Pfast -pl modules/ndopify-partner-central -am test` (the module's
  whole suite; page-scripts needs every fixture), then `mvn -pl modules/ndopify-partner-central -am verify` (ktlint,
  whole suite, coverage gate, page scripts) and report red → green. Commit
  `feat(npc): choose auto-renewal on the contract send page` (`Refs #889`).

---

### Task 4: DTO, server and Partner Central together (AC1–AC5)

- [ ] **Step 1: Final scope and diff checks.** Run
  `git diff --name-only origin/main...HEAD` and confirm it lists only the paths of `dto`, `server` and `npc` (no
  `modules/ndopify-esignature`, `modules/ndopify-demo`, `modules/ndopify-web`, `modules/ndopify-cli`,
  `docs/prototype/`, `docs/prd/`, `GLOSSARY.md`, `PRODUCT.md`). Run the root reactor check
  `mvn -pl modules/ndopify-dto,modules/ndopify-server,modules/ndopify-partner-central -am verify` (or the whole
  `mvn verify -Dheadless=true`) and confirm it passes. Commit any remaining test/fixture update as
  `test(npc,server): pin auto-renewal on the send page and contract` (`Refs #889`).

## QA

```yaml
- ac: AC1
  type: manual
  title: The send page offers auto-renewal, off by default
  as: busy-agent
  start: "partner-central: /mandates/<an ASSIGNED or PENDING_APPROVAL mandate of the agent>/contract"
  steps:
    - Open the mandate page of a mandate whose contract can be sent, then click "Envoyer au client" (or "Renvoyer")
    - Read the duration field, the checkbox below it and the block "Ce que le client signera"
  expect:
    - A "Renouvellement automatique" checkbox sits next to the duration, unchecked, with the helper text "Le mandat sera renouvelé automatiquement pour la même durée à chaque échéance. Vous ou le client pourrez arrêter le renouvellement avant l'échéance."
    - "Ce que le client signera" has a "Durée du mandat" row reading "Le présent mandat est conclu pour une durée de 6 mois, à compter de la date de sa signature." with no "Il est renouvelé tacitement..." sentence
    - The same at 390 px and 1440 px
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate/contract.html
  note: The demo mock serves the busy agent's send page for the mandate awaiting signature; no send is needed for this check.
- ac: AC2
  type: manual
  title: Ce que le client signera follows the duration and the option
  as: busy-agent
  start: "partner-central: /mandates/<an ASSIGNED or PENDING_APPROVAL mandate>/contract"
  steps:
    - Disable JavaScript, open the send page and read the "Durée du mandat" row in "Ce que le client signera"
    - Change "Durée du mandat" to "3 mois" and read the row again
    - Tick "Renouvellement automatique" and read the row again
    - Untick it and read the row again
    - Tick it again, set "Commission" to "25" and click "Envoyer au client"
  expect:
    - With 6 mois and the box unticked the row reads "Le présent mandat est conclu pour une durée de 6 mois, à compter de la date de sa signature." and carries no "Il est renouvelé tacitement..." sentence
    - With 3 mois the row reads "durée de 3 mois, à compter de la date de sa signature."
    - Ticked, the row adds "Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance."; unticked, the sentence disappears
    - After the invalid commission the page shows the commission error under its field, keeps "3 mois" and the ticked box, and the row still shows the 3-month renewal clause
    - The row does not move the fields below it when the duration changes or the box is ticked or unticked
    - The same at 390 px and 1440 px
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate/contract.html
  note: The demo mock serves the send page and its validation error locally; it does not serve the approval request.
- ac: AC3
  type: manual
  title: The option is saved with the contract and reopens on the send page
  as: busy-agent
  start: "partner-central: /mandates/<an ASSIGNED mandate of the agent>/contract"
  steps:
    - Open the send page, tick "Renouvellement automatique", keep the commission valid and click "Envoyer au client"
    - On the mandate page click "Renvoyer" and read the checkbox and "Ce que le client signera"
    - Untick "Renouvellement automatique", click "Renvoyer", then click "Renvoyer" again and read the checkbox and the clause
  expect:
    - After the first send, reopening the send page shows "Renouvellement automatique" checked and the clause with the renewal sentence
    - After unticking and resending, reopening shows the box unchecked and the clause with no renewal sentence
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate/contract.html
  note: Run on TEST; the demo mock does not serve POST /v1/mandates/{id}/request-approval. The signed-contract refusal is pinned by ContractServiceTest's AC3 test.
- ac: AC4
  type: covered
  title: The contract document states the option for every mandate contract type
  note: MandateContractGeneratorTest's AC4 test renders all four MJML templates with auto-renewal on and off, asserting the renewal clause follows today's duration sentence when on and never appears when off; the signing page and the signed PDF render the stored server content unchanged.
- ac: AC5
  type: covered
  title: Existing contracts keep auto-renewal off and their content
  note: GetContractEndpointTest reads a contract written before the option with auto-renewal off and one with it on; CreateContractEndpointTest and ContractServiceTest assert a contract created without the option is off; the migration only adds a default-false column, leaving stored content URLs and hashes untouched.
```
