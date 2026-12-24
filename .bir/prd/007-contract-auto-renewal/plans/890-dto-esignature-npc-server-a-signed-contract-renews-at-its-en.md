# #890 A signed contract renews at its end date and shows its renewal history: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#890](https://github.com/wutsi/ndopify-mono/issues/890) (`UI: yes`)
**Base:** 6f74afce9286c7bb2e4759012b65a2c02c89e97f
**Builds on:** #889 ([its plan](889-dto-npc-server-auto-renewal-is-chosen-at-contract-send-and-w.md)) — it adds `Contract.autoRenewal`, `ContractEntity.autoRenewal`, the `T_CONTRACT.auto_renewal` column and the send page; this plan starts from that code and plans none of #889's steps. #886 ([its plan](../../../plans/886-npc-web-hide-the-visit-fee-from-the-agent-and-public-pages.md)) — it removes the visit-fee section and its comments from the mandate page's files (`MandateView.kt`, `MandateViews.kt`, `templates/mandate.html`); this plan starts from that code and keeps the mandate page fee-free.
**Prototype (approved):** [`.bir/prd/007-contract-auto-renewal/prototype/`](../prototype/README.md) — reused, `delta: none`.
Every criterion maps to a page and state the approved PRD-007 prototype already shows: the mandate page's *Termes du contrat*
(`../prototype/partner-central/mandate.html`: pending signature, signed on/off, renewed, closed mandate), the e-signature
contract page (`../prototype/esignature/contract.html`: signed on, off, renewed, ended, unavailable, sign-in steps) and the
renewal e-mails (`../prototype/emails/renewal-customer.html`, `renewal-agent.html`). The stop action and stop confirmation
on both pages belong to #891 and are not ported; no designer is dispatched and no PRD §9 delta row is added.

**Goal:** A signed contract with auto-renewal on renews at each end date for the same duration — same number, content and
signed PDF, no new signature — anchored on the previous end date, recording each renewal and e-mailing the customer and
the agent; a contract off, ended or cancelled expires as today. The mandate page and a new e-signature contract page show
the auto-renewal state, end date and renewal history.

**Architecture:** `ndopify-dto` adds `ContractRenewal` and two derived `Contract` fields (`renewalHistory`, `renewalEnded`).
`ndopify-server` adds the tenant-scoped `T_CONTRACT_RENEWAL` table and `ContractRenewalEntity`, a `ContractJobs.renew`
scheduled job calling `ContractService.renewDue` (each elapsed term anchored on the previous end date, under the contract
lock), an expiry guard that leaves renewable contracts to the renewal job, a `MandateStatusProvider` port implemented by
`MandateContractStatusProvider` (so the contract domain still never depends on the mandate), and `ContractRenewalMailet`
sent after commit per renewal. `GET /v1/contracts/{id}` exposes the history and `renewalEnded`. `ndopify-partner-central`
renders the renewal row, history and ended note in *Termes du contrat*. `ndopify-esignature` adds `/contracts/{contractPartyId}`
(`contract.html`), reusing `SignInSteps`.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA/Hibernate, Flyway on MySQL, Thymeleaf, MJML + Mustache, CSS;
tests use `kotlin.test`, `mockito-kotlin`, `TestRestTemplate` (server), standalone `MockMvc` (Partner Central, e-signature),
jsoup and `@Sql` fixtures.

**Spec:** the story body of #890 (AC1–AC8, *Assumptions*, *Out of scope*) and PRD-007 §5.3–§5.6, §6 (*Mandate page —
Termes du contrat*, *E-signature contract page*, *Renewal e-mail*).

Paths below are relative to the repository root unless a task says otherwise: `dto/` is `modules/ndopify-dto/src/`,
`server/` is `modules/ndopify-server/src/`, `npc/` is `modules/ndopify-partner-central/src/`, `esignature/` is
`modules/ndopify-esignature/src/` (`main/` and `test/` under them).

## File Structure

| File | Change |
| --- | --- |
| `dto/main/kotlin/com/wutsi/ndopify/contract/dto/ContractRenewal.kt` | New: one renewal (renewal date, new end date) |
| `dto/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt` | Add `renewalHistory` and `renewalEnded` after #889's `autoRenewal` |
| `server/main/resources/db/migration/common/V<n>_0__contract-renewal.sql` | New: tenant-scoped `T_CONTRACT_RENEWAL` table (expand-only) |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractRenewalEntity.kt` | New: the renewal row |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRenewalRepository.kt` | New: renewals of a contract, oldest first |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRepository.kt` | Add `findIdsToRenew` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateStatusProvider.kt` | New port (mandate ended? mandate id) |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractStatusProvider.kt` | New: mandate-domain implementation of the port |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt` | Add `findStatusByContractId` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewedEvent.kt` | New: one event per renewal |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractEventListener.kt` | Add `onRenewed` (async, after commit) |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/job/ContractJobs.kt` | Add `renew()` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` | Add `findRenewals`, `isRenewalEnded`, `renewDue`, `renew`, `sendRenewalEmails`; guard `expire` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractRenewalMailet.kt` | New: customer and agent renewal copies |
| `server/main/resources/mail/contract/renewal_customer.mjml`, `renewal_agent.mjml` | New: the two templates |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt` | Map `renewalHistory` and `renewalEnded` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/endpoint/ContractEndpoints.kt` | Pass renewals and ended to the mapper |
| `server/main/resources/application.yml` | Add `ndopify.contract.renew.cron` |
| `server/test/kotlin/.../contract/server/service/ContractServiceTest.kt` | AC1–AC4, AC6, AC7 unit tests; new constructor mocks |
| `server/test/kotlin/.../contract/server/job/RenewContractsJobTest.kt`, `server/test/resources/db/test/contract/RenewContractsJob.sql` | New: AC1–AC4 integration tests |
| `server/test/kotlin/.../contract/server/job/ContractJobsTest.kt`, `.../event/ContractEventListenerTest.kt` | `renew` / `onRenewed` tests |
| `server/test/kotlin/.../contract/server/mail/ContractRenewalMailetTest.kt`, `ContractRenewalTemplateTest.kt` | New: AC7 tests |
| `server/test/kotlin/.../contract/server/endpoint/GetContractEndpointTest.kt`, `server/test/resources/db/test/contract/GetContractEndpoint.sql` | AC5, AC6, AC8 read tests and fixture |
| `server/test/resources/db/test/clean.sql` | Delete `T_CONTRACT_RENEWAL` before `T_CONTRACT` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt` | Add `renewalActive`, `renewalEnded`, `renewalHistory` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | Compute them from the contract and mandate status |
| `npc/main/resources/templates/mandate.html` | Add renewal state row, history row and ended note |
| `npc/test/kotlin/.../ui/mandate/MandateViewsTest.kt`, `MandateTemplateTest.kt` | AC5 tests; update the preview terms list |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/ContractTypeLabels.kt` | New: the contract-type labels shared by sign and contract pages |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignViews.kt` | Use `ContractTypeLabels` |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractView.kt`, `ContractViews.kt`, `ContractController.kt` | New: the signed contract page |
| `esignature/main/resources/templates/contract.html` | New: the page |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/config/SecurityConfiguration.kt` | Permit `/contracts/**` |
| `esignature/main/resources/public/assets/css/esignature.css` | Success tag and contract-page rules |
| `esignature/test/kotlin/.../esignature/ui/contract/ContractViewsTest.kt`, `ContractControllerTest.kt`, `ContractTemplateTest.kt` | New: AC6 tests |

## Global Constraints

- **SOC-1, SOC-2, SOC-4, KISS-1, KISS-5, YAGNI-1, YAGNI-2.** Scope is `ndopify-dto`, `ndopify-server`,
  `ndopify-partner-central` and `ndopify-esignature` only. No `ndopify-demo`, `ndopify-web`, `ndopify-cli`, signed PDF
  renderer, `docs/prototype/`, PRD, `PRODUCT.md` or `GLOSSARY.md` edit. No new endpoint, no new error code, no new page
  script, no new design component or token: reuse `.review.review--reference`, `.review__multiline`, `.status-tag`
  (with the existing success tone), `.section-note`, `.field__hint`, `.alert`.
- **DRY-1, DRY-2, KISS-5.** One contract-type label set in e-signature (`ContractTypeLabels`), shared by `SignViews`
  and `ContractViews`; the server keeps `ContractMailLabels`. The renewal history line is formatted once per module. Do
  not abstract the renewal test fixtures into a framework.
- **API-1, API-3, API-5, API-8.** DTO changes are additive with defaults: `Contract.renewalHistory` defaults to empty,
  `Contract.renewalEnded` to false. `ContractSummary` is unchanged. Every DTO field carries its KDoc. No endpoint is
  added; `GET /v1/contracts/{id}` is the only read that exposes the new fields.
- **DATA-1, DATA-2, DATA-3, DATA-9.** Add the next free `V<n>_0__contract-renewal.sql` on `main` when implemented
  (`V59_0` is the highest at this base; #889 takes the next one when it lands first; never edit an applied migration).
  The new table carries `tenant_id` from its first migration with its index (TEN-8). The change is expand-only:
  existing `T_CONTRACT` rows are untouched.
- **TEN-1, TEN-2, TEN-3, TEN-6.** `T_CONTRACT_RENEWAL` carries `@TenantId`; reads and writes go through the filtered
  repositories, never a manual predicate. The renewal job runs per active tenant with `TenantContext` set; each
  contract renews in its own transaction.
- **AUTH-2, AUTH-3, SEC-2, SEC-4, SEC-5.** `GET /v1/contracts/{id}` keeps its existing access check; the e-signature
  contract page finds the contract by a `contract-party-id` search ndopify-server restricts to the caller's party,
  never by a form field; nothing of the contract is shown before sign-in. No personal data, URL token or e-mail in a
  log line beyond ids; dates and amounts through `TenantFormatter`; the HTML is Thymeleaf-escaped.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-1, DS-2, DS-5, DS-6.** Port the approved prototype, do not redesign
  it. Both pages are server-rendered and work without JavaScript; the contract page's e-mail/code steps reuse
  `data-intro-form` / `data-code-form` / `data-submit` so `esignature.js` enhances them unchanged. Use the existing
  `.status-tag` and success tone; add no colour, spacing, radius or token. UI copy is French through the existing
  templates.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named `AC<n> - <intent>` at its level:
  server unit/service tests for the renewal rules, endpoint/job integration tests for rows and events, mailet and
  template tests for e-mails, standalone `MockMvc`/jsoup for both pages. `kotlin.test`, `mockito-kotlin`,
  `TestRestTemplate`, `MockMvc`, jsoup only. A Kotlin test name takes no `:` or `;`.
- **DOC-2, DOC-3.** Update the KDoc, template comments and test comments the change makes stale, without restating the
  code. No `AGENTS.md` edit.
- **Exact approved copy (PRD-007 §6, approved prototype):** *Renouvellement automatique*; *Activé*; *Désactivé*;
  *Valable jusqu'au*; *Historique des renouvellements*; history line `Renouvelé le <renewal date> jusqu'au <new end
  date>`; ended note `Le mandat est terminé : le contrat ne sera pas renouvelé.`; contract page title *Gérer mon
  contrat*, sign-in intro *Retrouver mon contrat*, its paragraph `Pour accéder à votre contrat, saisissez l'adresse
  e-mail à laquelle vous avez reçu ce lien : nous allons vous y envoyer un code de vérification à 6 chiffres.`, button
  *Recevoir mon code*, code step *Saisissez votre code*, hint *Valable 5 minutes*, *Précédent* / *Suivant*,
  unavailable *Contrat non disponible* / `Utilisez le lien reçu par e-mail pour ouvrir votre contrat.`; customer
  renewal e-mail paragraphs `Votre <type> n° <number> a été renouvelé le <renewal date>.`, `Nouvelle échéance :
  <new end date>.`, `Pour arrêter le prochain renouvellement, ouvrez votre contrat avant le <new end date> et cliquez
  sur Arrêter le renouvellement.`, button *Gérer mon contrat*; agent renewal e-mail paragraphs `Le <type> n° <number>
  de votre client <customer name> a été renouvelé automatiquement le <renewal date>.`, the same *Nouvelle échéance* and
  stop sentences with *le mandat*, button *Voir le mandat*. Dates go through `TenantFormatter`; the prototype's long
  French dates are sample content.
- **Contract type labels.** Both pages and the renewal e-mails reuse the existing labels (`ContractMailLabels` on the
  server, `ContractTypeLabels` in e-signature: *Mandat de recherche*, *Mandat de mise en location*, *Mandat de
  recherche (achat)*, *Mandat de vente*, *Contrat de bail*), not the prototype's longer sample `Mandat exclusif de
  vente`.
- **Do not change:** `ContractSummary`, the sign page's signing flow, the e-signature offer and verify pages, the
  signed PDF renderer, the mandate page's other sections and actions, the visit fee, the demo world and mock, the
  reminder and stop e-mails, the stop action and confirmations (#891), or existing stored contract content.

## Review Focus

- **Expiry never races a renewal.** `ContractService.expire` treats a SIGNED contract with `autoRenewal` on whose
  mandate has not ended as not due (`!renews(contract)`), while `renew` skips a contract whose mandate ended and lets
  the expiry job expire it at its end date. Check both jobs on a closed mandate's signed contract and on an off one.
- **Catch-up and idempotency.** `renew` loops while `validUntil < now`, each term anchored on the previous end date in
  the tenant's time zone, and stops once the end date is in the future; a non-positive duration returns false before
  the loop (no infinite loop); a second or concurrent run under `findByIdForUpdate` finds `validUntil` not past and
  records nothing. `RenewContractsJobTest` runs the job twice.
- **The mandate port.** `contract` never imports `mandate` (`DomainDependencyTest`); `MandateStatusProvider` is declared
  in the contract domain and implemented by `MandateContractStatusProvider` (like `MandateMailProvider`). A contract
  with no mandate is never ended and has no mandate id.
- **Ended means two things.** `renewalEnded` is derived: the contract is CANCELLED, or its mandate is CLOSED/CANCELLED.
  A closed mandate's contract stays SIGNED until its end date and then expires; cancel a mandate and its contract is
  CANCELLED. Both pages read `Contract.renewalEnded`; the mandate page also marks a signed mandate that ended.
- **The renewal e-mail copies.** Each signing party gets its own customer copy (one per distinct address), in the
  agent's voice with the agent footer and WhatsApp reply as the other contract customer e-mails; the non-signing *Agent*
  party gets the platform-voice agent copy. A contract with no agent party or no mandate sends no agent copy; a failure
  on one copy is logged and does not stop the others. The approved copy's sentence naming *Arrêter le renouvellement*
  is kept verbatim; the action it names ships in #891.
- **No contract data before sign-in, no other party's data after.** The e-signature contract page shows only the intro
  or code step while signed out; an unknown contract, another party's link or an unsigned contract shows *Contrat non
  disponible* with no contract field; the link key is `contract:{contractPartyId}` so a sign-in started on the sign or
  offer page opens nothing here.
- **The prototype's scope.** No stop action or stop confirmation is ported (#891); no reminder or stop e-mail exists
  yet. The history row renders only when the contract has renewals; a preview before any contract reads *Désactivé*
  and never the ended note.

---

### Task 1: DTO and contract read — renewal history and ended state (AC5, AC6 data)

**Files:**
- Create: `dto/main/kotlin/com/wutsi/ndopify/contract/dto/ContractRenewal.kt`
- Modify: `dto/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt` (after #889's `autoRenewal`)
- Create: `server/main/resources/db/migration/common/V<n>_0__contract-renewal.sql` (next free version when implemented)
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractRenewalEntity.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRenewalRepository.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateStatusProvider.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractStatusProvider.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` (`findRenewals`, `isRenewalEnded`)
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/endpoint/ContractEndpoints.kt`
- Test: `GetContractEndpointTest.kt`, `GetContractEndpoint.sql`, `ContractServiceTest.kt`

**Interfaces:**
- Consumes: #889's `Contract.autoRenewal`, `ContractEntity.autoRenewal` and the `T_CONTRACT.auto_renewal` column.
- Produces: `ContractRenewal(renewedAt: Date, validUntil: Date)`; `Contract.renewalHistory: List<ContractRenewal>`,
  `Contract.renewalEnded: Boolean`; `ContractRenewalEntity`; `ContractRenewalRepository.findByContractIdOrderByRenewedAtAsc`;
  `MandateStatusProvider.isEnded(contractId): Boolean`, `mandateId(contractId): Long?`;
  `ContractService.findRenewals(contract)`, `ContractService.isRenewalEnded(contract)`.

- [ ] **Step 1: Failing tests first.** In `GetContractEndpointTest` add (and to `GetContractEndpoint.sql` append the
  two contracts and two renewals; `auto_renewal` is #889's column):

  ```kotlin
  @Test
  fun `AC5 - a renewed contract carries its renewals oldest first`() {
      val contract = rest.getForEntity("/v1/contracts/c-7", GetContractResponse::class.java).body!!.contract

      assertTrue(contract.autoRenewal)
      assertFalse(contract.renewalEnded)
      assertEquals(2, contract.renewalHistory.size)
      assertEquals(Date.from(Instant.parse("2026-05-29T00:00:00Z")), contract.renewalHistory[0].renewedAt)
      assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), contract.renewalHistory[0].validUntil)
      assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), contract.renewalHistory[1].renewedAt)
      assertEquals(Date.from(Instant.parse("2027-05-29T00:00:00Z")), contract.renewalHistory[1].validUntil)
  }

  @Test
  fun `AC4 AC6 - a cancelled contract reports renewalEnded`() {
      val contract = rest.getForEntity("/v1/contracts/c-8", GetContractResponse::class.java).body!!.contract

      assertTrue(contract.renewalEnded)
      assertTrue(contract.renewalHistory.isEmpty())
  }

  @Test
  fun `AC8 - an existing contract has no renewals and is not ended`() {
      val contract = rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java).body!!.contract

      assertFalse(contract.autoRenewal)
      assertTrue(contract.renewalHistory.isEmpty())
      assertFalse(contract.renewalEnded)
  }
  ```

  ```sql
  -- #890: c-7 renewed twice (auto-renewal on); c-8 cancelled
  INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, valid_from, valid_until, created_at, signed_at) VALUES
      ('c-7', 1, 'MNDT-2024-000007', 'SEARCH', 'SIGNED', 6, true, '2025-11-29 00:00:00', '2027-05-29 00:00:00', '2025-11-29 00:00:00', '2025-11-29 00:00:00'),
      ('c-8', 1, 'MNDT-2024-000008', 'SEARCH', 'CANCELLED', 6, true, '2025-11-29 00:00:00', '2026-05-29 00:00:00', '2025-11-29 00:00:00', '2025-11-29 00:00:00');

  INSERT INTO T_CONTRACT_RENEWAL(id, tenant_id, contract_id, renewed_at, valid_until) VALUES
      ('cr-2', 1, 'c-7', '2026-11-29 00:00:00', '2027-05-29 00:00:00'),
      ('cr-1', 1, 'c-7', '2026-05-29 00:00:00', '2026-11-29 00:00:00');
  ```

  In `ContractServiceTest` add (Task 2 adds the constructor mocks `renewalDao`, `mandateStatus`, `renewalMailet`, `tx`,
  `clock`, `eventPublisher` as fields):

  ```kotlin
  @Test
  fun `AC4 AC6 - renewalEnded is derived from the contract and its mandate`() {
      doReturn(true).whenever(mandateStatus).isEnded("c-1")
      assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.SIGNED)))
      assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.CANCELLED)))

      doReturn(false).whenever(mandateStatus).isEnded("c-1")
      assertFalse(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.SIGNED)))
      assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.CANCELLED)))
  }
  ```

- [ ] **Step 2: DTO.** Create `ContractRenewal.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.dto

  import java.util.Date

  /**
   * One past renewal of a contract (PRD-007): [renewedAt] is the previous end date the renewal anchored on, and
   * [validUntil] the new end date it reached.
   */
  data class ContractRenewal(
      val renewedAt: Date = Date(),
      val validUntil: Date = Date(),
  )
  ```

  In `Contract.kt`, after #889's `autoRenewal` field:

  ```kotlin
      // The past renewals, oldest first; empty until the contract renews at an end date (PRD-007)
      val renewalHistory: List<ContractRenewal> = emptyList(),

      // True when the contract can no longer renew: its mandate is closed or cancelled, or the contract is cancelled.
      // Derived by the server, never stored (PRD-007)
      val renewalEnded: Boolean = false,
  ```

- [ ] **Step 3: Migration and entities.** Create the migration at the next free
  `V<n>_0__contract-renewal.sql` (`V60_0` is #889's when it lands first; never edit an applied one):

  ```sql
  CREATE TABLE T_CONTRACT_RENEWAL(
    id          VARCHAR(36) NOT NULL,
    tenant_id   BIGINT NOT NULL DEFAULT 1,
    contract_id VARCHAR(36) NOT NULL,
    renewed_at  DATETIME NOT NULL,
    valid_until DATETIME NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT NOW(),

    CONSTRAINT FK_CONTRACT_RENEWAL_contract FOREIGN KEY(contract_id) REFERENCES T_CONTRACT(id),
    CONSTRAINT FK_CONTRACT_RENEWAL_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
    PRIMARY KEY(id)
  ) ENGINE = InnoDB;

  CREATE INDEX I_CONTRACT_RENEWAL_contract ON T_CONTRACT_RENEWAL(tenant_id, contract_id);
  ```

  Create `ContractRenewalEntity.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.server.domain

  import jakarta.persistence.Entity
  import jakarta.persistence.Id
  import jakarta.persistence.Table
  import org.hibernate.annotations.TenantId
  import java.util.Date
  import java.util.UUID

  /**
   * One past renewal of a contract (PRD-007): the end date it anchored on ([renewedAt]) and the new end date it reached
   * ([validUntil]). Prints and compares by `id` only, like [ContractEntity].
   */
  @Entity
  @Table(name = "T_CONTRACT_RENEWAL")
  data class ContractRenewalEntity(
      @Id
      val id: String = UUID.randomUUID().toString(),

      // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
      @TenantId
      val tenantId: Long? = null,

      val contractId: String = "",
      val renewedAt: Date = Date(),
      val validUntil: Date = Date(),
  ) {
      override fun toString(): String = "ContractRenewalEntity(id=$id)"

      override fun equals(other: Any?): Boolean = other is ContractRenewalEntity && other.id == id

      override fun hashCode(): Int = id.hashCode()
  }
  ```

  Create `ContractRenewalRepository.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.server.dao

  import com.wutsi.ndopify.contract.server.domain.ContractRenewalEntity
  import org.springframework.data.repository.CrudRepository
  import org.springframework.stereotype.Repository

  @Repository
  interface ContractRenewalRepository : CrudRepository<ContractRenewalEntity, String> {
      // Oldest first, the order the contract renewed
      fun findByContractIdOrderByRenewedAtAsc(contractId: String): List<ContractRenewalEntity>
  }
  ```

  Add `DELETE FROM T_CONTRACT_RENEWAL;` to `clean.sql` right before `DELETE FROM T_CONTRACT_PARTY;` (children before
  parents).

- [ ] **Step 4: Mandate port.** Create `MandateStatusProvider.kt` in the contract domain:

  ```kotlin
  package com.wutsi.ndopify.contract.server.service

  /**
   * What a contract's renewal needs from the mandate that owns it. Declared by the contract domain and implemented by
   * the mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractStatusProvider]), so that the contract
   * never depends on the mandate. A contract with no mandate — a lease agreement — has no mandate id and never ended.
   */
  interface MandateStatusProvider {
      /** True when the mandate linked to [contractId] is CLOSED or CANCELLED; false when none is linked. */
      fun isEnded(contractId: String): Boolean

      /** The id of the mandate linked to [contractId], or null when none is linked. */
      fun mandateId(contractId: String): Long?
  }
  ```

  Create `MandateContractStatusProvider.kt` in the mandate domain and the repository query:

  ```kotlin
  package com.wutsi.ndopify.mandate.server.service

  import com.wutsi.ndopify.contract.server.service.MandateStatusProvider
  import com.wutsi.ndopify.mandate.dto.MandateStatus
  import com.wutsi.ndopify.mandate.server.dao.MandateRepository
  import org.springframework.stereotype.Service

  /** The mandate domain's [MandateStatusProvider]: whether a contract's mandate ended, and its id. */
  @Service
  class MandateContractStatusProvider(
      private val dao: MandateRepository,
  ) : MandateStatusProvider {
      override fun isEnded(contractId: String): Boolean =
          dao.findStatusByContractId(contractId) in setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

      override fun mandateId(contractId: String): Long? = dao.findIdByContractId(contractId)
  }
  ```

  ```kotlin
      // A contract's renewal reads its mandate's status without depending on the mandate domain (MandateStatusProvider)
      @Query("SELECT m.status FROM MandateEntity m WHERE m.contractId = :contractId")
      fun findStatusByContractId(contractId: String): MandateStatus?
  ```

- [ ] **Step 5: Service, mapper and endpoint.** In `ContractService` add the constructor collaborators `renewalDao:
  ContractRenewalRepository`, `mandateStatus: MandateStatusProvider`, `renewalMailet: ContractRenewalMailet` (after
  `signedMailet`), and:

  ```kotlin
      // The contract's past renewals, oldest first
      fun findRenewals(contract: ContractEntity): List<ContractRenewalEntity> =
          renewalDao.findByContractIdOrderByRenewedAtAsc(contract.id)

      // A cancelled contract, or one whose mandate is closed or cancelled, never renews (PRD-007)
      fun isRenewalEnded(contract: ContractEntity): Boolean =
          contract.status == ContractStatus.CANCELLED || mandateStatus.isEnded(contract.id)
  ```

  In `ContractMapper.toContract` add parameters `renewalHistory: List<ContractRenewalEntity> = emptyList()` and
  `renewalEnded: Boolean = false`, and map them (with #889's `autoRenewal = entity.autoRenewal` already there):

  ```kotlin
              autoRenewal = entity.autoRenewal,
              renewalHistory = renewalHistory.map { renewal ->
                  ContractRenewal(renewedAt = renewal.renewedAt, validUntil = renewal.validUntil)
              },
              renewalEnded = renewalEnded,
  ```

  In `ContractEndpoints.toResponse` pass `renewalHistory = service.findRenewals(contract)` and
  `renewalEnded = service.isRenewalEnded(contract)`.

- [ ] **Step 6: Verify.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='GetContractEndpointTest,ContractServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (MySQL up; red → green). Commit `feat(server): expose the contract's renewal history and ended state` (`Refs #890`).

---

### Task 2: Renewal job, expiry guard and never-renew rules (AC1, AC2, AC3, AC4)

**Files:**
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRepository.kt` (`findIdsToRenew`)
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` (`renewDue`, `renew`,
  `renews`, `expire`, `sendRenewalEmails`)
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewedEvent.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractEventListener.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/job/ContractJobs.kt`
- Modify: `server/main/resources/application.yml`
- Test: `ContractServiceTest.kt`, `RenewContractsJobTest.kt` + `RenewContractsJob.sql`, `ContractJobsTest.kt`,
  `ContractEventListenerTest.kt`

**Interfaces:**
- Consumes: Task 1's `ContractRenewalRepository`, `ContractRenewalEntity`, `MandateStatusProvider`; #889's
  `ContractEntity.autoRenewal`; Task 3's `ContractRenewalMailet.sendToCustomer(contract, contractParty, renewedAt,
  validUntil)` and `sendToAgent(contract, agentParty, customerParty, renewedAt, validUntil, mandateId)`.
- Produces: `ContractJobs.renew()`, `ContractService.renewDue(): Int`, `ContractRenewedEvent(contractId, tenantId,
  renewedAt, validUntil)`, `ContractService.sendRenewalEmails(contractId, renewedAt, validUntil): Int`.

- [ ] **Step 1: Failing tests first (service unit).** In `ContractServiceTest` make `renewalMailet`, `renewalDao`,
  `mandateStatus`, `eventPublisher`, `clock` and `tx` fields and pass them to `ContractService` (plus `renewalMailet =
  renewalMailet`, `renewalDao = renewalDao`, `mandateStatus = mandateStatus`). Add helpers and tests:

  ```kotlin
  private val now = Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()

  private fun runsCallbacks() {
      doAnswer { invocation -> (invocation.arguments[0] as TransactionCallback<Boolean>).doInTransaction(mock()) }
          .whenever(tx).execute(any<TransactionCallback<Boolean>>())
      doReturn(now).whenever(clock).millis()
  }

  private fun signed(
      id: String = "c-1",
      validUntil: String = "2026-11-29T00:00:00Z",
      autoRenewal: Boolean = true,
      durationMonths: Int = 6,
  ) = ContractEntity(
      id = id,
      status = ContractStatus.SIGNED,
      durationMonths = durationMonths,
      autoRenewal = autoRenewal,
      validFrom = Date.from(Instant.parse("2026-05-29T00:00:00Z")),
      validUntil = Date.from(Instant.parse(validUntil)),
  )

  @Test
  fun `AC1 - a signed contract with auto-renewal on renews anchored on its end date`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
      doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")

      assertEquals(1, service.renewDue())

      val renewal = argumentCaptor<ContractRenewalEntity>()
      verify(renewalDao).save(renewal.capture())
      assertEquals("c-1", renewal.firstValue.contractId)
      assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), renewal.firstValue.renewedAt)
      assertEquals(Date.from(Instant.parse("2027-05-29T00:00:00Z")), renewal.firstValue.validUntil)
      val event = argumentCaptor<Any>()
      verify(eventPublisher).publishEvent(event.capture())
      val renewed = event.firstValue as ContractRenewedEvent
      assertEquals("c-1", renewed.contractId)
      assertEquals(renewal.firstValue.validUntil, renewed.validUntil)
  }

  @Test
  fun `AC2 - every elapsed term renews once, anchored on the previous end date`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
      doReturn(signed(validUntil = "2026-03-29T00:00:00Z")).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")

      assertEquals(1, service.renewDue())

      val renewals = argumentCaptor<ContractRenewalEntity>()
      verify(renewalDao, times(2)).save(renewals.capture())
      assertEquals(Date.from(Instant.parse("2026-03-29T00:00:00Z")), renewals.firstValue.renewedAt)
      assertEquals(Date.from(Instant.parse("2026-09-29T00:00:00Z")), renewals.firstValue.validUntil)
      assertEquals(Date.from(Instant.parse("2026-09-29T00:00:00Z")), renewals.secondValue.renewedAt)
      assertEquals(Date.from(Instant.parse("2027-03-29T00:00:00Z")), renewals.secondValue.validUntil)
      verify(eventPublisher, times(2)).publishEvent(any<Any>())
  }

  @Test
  fun `AC2 - a second run finds nothing left due`() {
      runsCallbacks()
      doReturn(emptyList<String>()).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())

      assertEquals(0, service.renewDue())

      verify(renewalDao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `AC3 - a contract with auto-renewal off or no positive duration never renews`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())

      doReturn(signed(autoRenewal = false)).whenever(dao).findByIdForUpdate("c-1")
      assertEquals(0, service.renewDue())

      doReturn(signed(durationMonths = 0)).whenever(dao).findByIdForUpdate("c-1")
      assertEquals(0, service.renewDue())

      verify(renewalDao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `AC4 - a closed or cancelled mandate never renews`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
      doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
      doReturn(true).whenever(mandateStatus).isEnded("c-1")

      assertEquals(0, service.renewDue())

      verify(renewalDao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `expireDue - a renewable contract is left to the renewal job`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToExpire(any(), any(), any(), any())
      doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")

      assertEquals(0, service.expireDue())

      verify(dao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `expireDue - a closed mandate's signed contract still expires at its end date`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToExpire(any(), any(), any(), any())
      doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
      doReturn(true).whenever(mandateStatus).isEnded("c-1")

      assertEquals(1, service.expireDue())

      verify(dao).save(signed().copy(status = ContractStatus.EXPIRED))
  }
  ```

- [ ] **Step 2: Repository query.** In `ContractRepository`:

  ```kotlin
      // The signed contracts to renew: auto-renewal on, end date past, oldest end date first (PRD-007)
      @Query(
          """
          SELECT c.id FROM ContractEntity c
          WHERE c.status = :signed AND c.autoRenewal = true AND c.validUntil < :now
          ORDER BY c.validUntil, c.id
          """
      )
      fun findIdsToRenew(signed: ContractStatus, now: Date, page: Pageable): List<String>
  ```

- [ ] **Step 3: Service renewal and expiry guard.** In `ContractService` add:

  ```kotlin
      /**
       * Renews the signed contracts with auto-renewal on whose end date is past: each elapsed term is anchored on the
       * previous end date and recorded once, under the contract lock, publishing a [ContractRenewedEvent] per renewal.
       * A contract whose mandate is closed or cancelled is skipped: the expiry job expires it at its end date. Each
       * contract in its own transaction, so one failing contract doesn't roll back the others. Returns how many
       * contracts renewed.
       */
      fun renewDue(): Int {
          val ids = dao.findIdsToRenew(
              signed = ContractStatus.SIGNED,
              now = Date(clock.millis()),
              page = PageRequest.of(0, BATCH_SIZE),
          )
          return ids.count { id ->
              try {
                  tx.execute { renew(id) } == true
              } catch (ex: Exception) {
                  LOGGER.warn("Contract#$id - Unable to renew", ex)
                  false
              }
          }
      }

      /**
       * Renews one SIGNED contract with auto-renewal on, locked like a signature so that a renewal, an expiry and a
       * cancellation never interleave. Each elapsed term is anchored on the previous end date (in the tenant's time
       * zone, like a signature), recorded once in the history and published as a [ContractRenewedEvent]. False when
       * nothing was renewed: not signed, auto-renewal off, not due, a non-positive duration, or a mandate that ended.
       */
      private fun renew(id: String): Boolean {
          val contract = dao.findByIdForUpdate(id) ?: return false
          val now = Date(clock.millis())
          if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal || contract.durationMonths < 1) {
              return false
          }
          if (contract.validUntil?.before(now) != true) {
              return false
          }
          if (mandateStatus.isEnded(id)) {
              return false // Ended mandate: never renews, the expiry job expires it at its end date
          }

          val zone = ZoneId.of(tenantService.findById(TenantContext.get()!!).timeZone)
          var current = contract
          var renewed = 0
          while (current.validUntil?.before(now) == true) {
              val previous = current.validUntil!!
              val next = Date.from(previous.toInstant().atZone(zone).plusMonths(current.durationMonths.toLong()).toInstant())
              renewalDao.save(ContractRenewalEntity(contractId = current.id, renewedAt = previous, validUntil = next))
              current = dao.save(current.copy(validUntil = next))
              eventPublisher.publishEvent(
                  ContractRenewedEvent(
                      contractId = current.id,
                      tenantId = TenantContext.get()!!,
                      renewedAt = previous,
                      validUntil = next,
                  )
              )
              renewed++
          }
          return renewed > 0
      }

      // A signed contract with auto-renewal on whose mandate has not ended: the renewal job renews it, expiry leaves it
      private fun renews(contract: ContractEntity): Boolean =
          contract.autoRenewal && !mandateStatus.isEnded(contract.id)

      /**
       * E-mails the customer and the agent the renewal that just committed: one copy per distinct signing-party address,
       * and one to the contract's non-signing Agent party when it has one. Returns how many e-mails were sent. One
       * party's failure is logged and doesn't stop the others. Called by `ContractEventListener` with `TenantContext`
       * set.
       */
      @Transactional
      fun sendRenewalEmails(contractId: String, renewedAt: Date, validUntil: Date): Int {
          val contract = findById(contractId)
          if (contract.status != ContractStatus.SIGNED) {
              return 0 // Cancelled or expired since the renewal committed
          }
          val parties = partyDao.findByContract(contract)
          val mandateId = mandateStatus.mandateId(contractId)
          val customerParty = parties.find { party -> party.signatureRequired && party.signed }
          var sent = 0
          parties.filter { party -> party.signatureRequired && party.signed }
              .distinctBy { party -> party.legalEmail.lowercase() }
              .forEach { party ->
                  try {
                      renewalMailet.sendToCustomer(contract, party, renewedAt, validUntil)
                      sent++
                  } catch (ex: Exception) {
                      LOGGER.warn("Contract#$contractId - Unable to send the renewal e-mail to party#${party.id}", ex)
                  }
              }
          val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
          if (agentParty != null) {
              try {
                  renewalMailet.sendToAgent(contract, agentParty, customerParty, renewedAt, validUntil, mandateId)
                  sent++
              } catch (ex: Exception) {
                  LOGGER.warn("Contract#$contractId - Unable to send the renewal e-mail to party#${agentParty.id}", ex)
              }
          }
          return sent
      }
  ```

  In `expire(id)` change the `due` line to:

  ```kotlin
          val due = isSignatureLate(contract, now) ||
              (contract.status == ContractStatus.SIGNED && contract.validUntil?.before(now) == true && !renews(contract))
  ```

  Add the imports for `ContractRenewalRepository`, `ContractRenewalEntity`, `ContractRenewedEvent` and
  `ContractRenewalMailet`.

- [ ] **Step 4: Event, listener, job and config.** Create `ContractRenewedEvent.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.server.event

  import java.util.Date

  /**
   * Published by `ContractService.renew`, inside its transaction, once per renewal of a contract: the renewal anchored on
   * [renewedAt] (the previous end date) and it reached [validUntil]. Carries ids and dates rather than the entity, so
   * listeners reload what they need.
   */
  data class ContractRenewedEvent(
      val contractId: String,
      val tenantId: Long,
      val renewedAt: Date,
      val validUntil: Date,
  )
  ```

  Add to `ContractEventListener` (same thread handling as `onSignatureRequested`):

  ```kotlin
      /**
       * E-mails the customer and the agent a renewal that just committed: one copy per party, same thread handling as
       * [onSignatureRequested]. A failure is only logged — the renewal is already recorded.
       */
      @Async
      @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
      fun onRenewed(event: ContractRenewedEvent) {
          val logger = DefaultKVLogger()
          KVLoggerThreadLocal.set(logger)
          TenantContext.set(event.tenantId)
          try {
              logger.add("event", ContractRenewedEvent::class.java.simpleName)
              logger.add("tenant_id", event.tenantId)
              logger.add("contract_id", event.contractId)

              val sent = service.sendRenewalEmails(event.contractId, event.renewedAt, event.validUntil)
              logger.add("email_count", sent)
              logger.add("success", true)
          } catch (ex: Exception) {
              logger.add("success", false)
              logger.setException(ex)
          } finally {
              logger.log()
              TenantContext.remove()
              KVLoggerThreadLocal.remove()
          }
      }
  ```

  In `ContractJobs`:

  ```kotlin
      /** Renews the signed contracts with auto-renewal on whose end date is past, one renewal per elapsed term. */
      @Scheduled(cron = "\${ndopify.contract.renew.cron}")
      fun renew() {
          forEachTenant("renew") { service.renewDue() }
      }
  ```

  In `application.yml` under `ndopify.contract`, after `signature:` and before `expire:`:

  ```yaml
          renew:
              cron: "0 */15 * * * ?"         # Every 15 minutes: signed contracts with auto-renewal past their end date
  ```

- [ ] **Step 5: Integration tests (job, tenant, expiry guard).** Create `RenewContractsJob.sql`:

  ```sql
  INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, active) VALUES
      (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', true),
      (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', true);

  INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
      (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

  INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
      (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
      (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
      (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

  INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
      (10, 1, 100),
      (90, 2, 900);

  INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
      (20, 1, 200, 2370201),
      (90, 2, 900, 2370201);

  -- To renew: c-1 (one 6-month term due, mandate APPROVED), c-2 (lease, no mandate, two 3-month terms due),
  --   c-4 (tenant 2, one 6-month term due)
  -- To skip: c-3 (auto-renewal off: the expiry job expires it), c-5 (mandate CLOSED: expires at its end date),
  --   c-6 (not due yet)
  INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, valid_from, valid_until, created_at, signed_at) VALUES
      ('c-1', 1, 'MNDT-2025-000001', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-2', 1, 'BAIL-2025-000002', 'LEASE_AGREEMENT', 'SIGNED', 3, true, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 4 MONTH, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
      ('c-3', 1, 'MNDT-2025-000003', 'SEARCH', 'SIGNED', 6, false, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
      ('c-4', 2, 'MNDT-2025-000004', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
      ('c-5', 1, 'MNDT-2025-000005', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
      ('c-6', 1, 'MNDT-2025-000006', 'SEARCH', 'SIGNED', 6, true, '2026-01-01 00:00:00', '2099-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

  INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
      (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null),
      (3, 1, 10, 20, 'c-3', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null),
      (5, 1, 10, 20, 'c-5', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
      (6, 1, 10, 20, 'c-6', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', null),
      (4, 2, 90, 90, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null);
  ```

  Create `RenewContractsJobTest` extending `BaseEndpointIntegrationTest`, `@RecordApplicationEvents`,
  `@Sql(value = ["/db/test/clean.sql", "/db/test/contract/RenewContractsJob.sql"])`: the two tests read rows through
  `JdbcTemplate` (never the tenant-filtered repository) and assert:
  - `AC1 AC2 AC4 - renews every due term once and leaves the other contracts alone`: `jobs.renew()` emits one
    `ContractRenewedEvent` per term — `mapOf("c-1" to 1, "c-2" to 2, "c-4" to 1)`; `T_CONTRACT_RENEWAL` counts 1, 2, 1,
    0, 0, 0 for c-1…c-6; `c-2`'s first `valid_until` equals the second `renewed_at`, the second `valid_until` equals
    `T_CONTRACT.valid_until` and is after now; every contract stays `SIGNED`; a second `jobs.renew()` emits 0 events
    and the total renewal count stays 4.
  - `AC3 AC4 - an off contract and a closed mandate's contract expire while a renewable one is left to the renewal job`:
    `jobs.expire()` yields `c-3` and `c-5` `EXPIRED`, `c-1`, `c-2`, `c-4`, `c-6` `SIGNED`, and 0 renewal rows.
  The test name must avoid `;` and `:`. Read a renewal with
  `jdbc.query(sql, { rs, _ -> Renewal(rs.getTimestamp("renewed_at"), rs.getTimestamp("valid_until")) }, contractId)`.

  Add to `ContractJobsTest` (constructor unchanged): `renew - each active tenant, with its tenant set` (mock
  `service.renewDue()` records `TenantContext.get()` for tenants 1L and 2L, removed afterwards) and `renew - a failing
  tenant doesn't stop the others` (tenant 1L throws, tenant 2L still called). Add to `ContractEventListenerTest`
  (`renewed - the parties are e-mailed, in its tenant`: `listener.onRenewed(ContractRenewedEvent("c-1", 7L, from, to))`
  calls `service.sendRenewalEmails("c-1", from, to)` with `TenantContext` 7L, thread cleaned; `renewed - a failure is
  only logged`: a throwing service is swallowed and the thread cleaned).

- [ ] **Step 6: Verify.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ContractServiceTest,RenewContractsJobTest,ExpireContractsJobTest,ContractJobsTest,ContractEventListenerTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (MySQL up; red → green). Commit `feat(server): renew signed contracts with auto-renewal at their end date`
  (`Refs #890`).

---

### Task 3: Renewal e-mails to the customer and the agent (AC7)

**Files:**
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractRenewalMailet.kt`
- Create: `server/main/resources/mail/contract/renewal_customer.mjml`
- Create: `server/main/resources/mail/contract/renewal_agent.mjml`
- Test: `ContractRenewalMailetTest.kt`, `ContractRenewalTemplateTest.kt`
- Test (added in Task 2's step 5): the `sendRenewalEmails` tests in `ContractServiceTest`

**Interfaces:**
- Consumes: `MandateMailProvider.of(contractId): MandateMail?` (`agent`, `subjectSuffix`), `ContractMailLabels.type`,
  `AgentMailContext.customer/from/replyUrl`, `MailBodyResolver`, `MailService`, `TenantService`.
- Produces: `ContractRenewalMailet.sendToCustomer(contract, contractParty, renewedAt, validUntil)` and
  `sendToAgent(contract, agentParty, customerParty, renewedAt, validUntil, mandateId)`.

- [ ] **Step 1: Failing tests.** `ContractRenewalMailetTest` (mocks as in `ContractSignatureMailetTest`; tenant with
  `eSignaturePortalUrl = "https://sign.ndopify.com"`, `partnerCentralUrl = "https://app.ndopify.com"`): assert the
  customer copy's path `/mail/contract/renewal_customer.mjml`, context keys (`contract_type`, `contract_number`,
  `renewed_at`, `valid_until`, `contract_url = "https://sign.ndopify.com/contracts/cp-1"`, `agent_full_name`), subject
  `Votre contrat MNDT-2026-000302 a été renouvelé · mandat 302` and the agent sender display name; no mandate → subject
  without suffix and null sender; a tenant without portal URLs → null `contract_url`; the agent copy's path
  `/mail/contract/renewal_agent.mjml`, context (`recipient_name` agent, `customer_name` customer, `renewed_at`,
  `valid_until`, `mandate_url = "https://app.ndopify.com/mandates/302#terms-title"`), subject
  `Ndopify: Le contrat MNDT-2026-000302 a été renouvelé · mandat 302`, platform sender, recipient the agent party; no
  mandate id → null `mandate_url` and `customer_name`; a `LEASE_AGREEMENT` names `Contrat de bail`.
  `ContractRenewalTemplateTest` renders both real templates with `MailBodyResolver` (as `ContractSignedTemplateTest`)
  and asserts the copy in *Global Constraints*: the customer paragraph, *Nouvelle échéance*, the stop sentence with
  *votre contrat* and the `https://sign.ndopify.com/contracts/cp-1` *Gérer mon contrat* button with the agent voice
  (no tenant logo, agent footer) or the platform voice without an agent; the agent paragraph naming *de votre client
  Carine Mbarga*, *le mandat* stop sentence and the `https://app.ndopify.com/mandates/302#terms-title` *Voir le
  mandat* button; no button without a link.

- [ ] **Step 2: Mailet.** Create `ContractRenewalMailet.kt` (validated against the templates):

  ```kotlin
  package com.wutsi.ndopify.contract.server.mail

  import com.wutsi.ndopify.agent.server.mail.AgentMailContext
  import com.wutsi.ndopify.contract.server.domain.ContractEntity
  import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
  import com.wutsi.ndopify.contract.server.service.MandateMailProvider
  import com.wutsi.ndopify.platform.mail.Email
  import com.wutsi.ndopify.platform.mail.MailBodyResolver
  import com.wutsi.ndopify.platform.mail.MailService
  import com.wutsi.ndopify.platform.mail.Receipient
  import com.wutsi.ndopify.refdata.server.service.TenantFormatter
  import com.wutsi.ndopify.refdata.server.service.TenantService
  import org.springframework.stereotype.Service
  import java.util.Date

  /**
   * E-mails one renewal of a contract (PRD-007): the customer copy goes to a signing party, in the mandate agent's voice
   * and with its own contract-page link; the agent copy goes to the mandate's agent party, with the mandate's terms
   * link. A contract without a mandate (a lease agreement) has no agent copy and no mandate suffix.
   */
  @Service
  class ContractRenewalMailet(
      private val tenantService: TenantService,
      private val mailService: MailService,
      private val mailBodyResolver: MailBodyResolver,
      private val mailProvider: MandateMailProvider,
  ) {
      companion object {
          const val SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} a été renouvelé"
          const val SUBJECT_AGENT = "{{tenant_name}}: Le contrat {{contract_number}} a été renouvelé"
      }

      fun sendToCustomer(
          contract: ContractEntity,
          contractParty: ContractPartyEntity,
          renewedAt: Date,
          validUntil: Date,
      ) {
          val tenant = tenantService.findById(contract.tenantId!!)
          val mail = mailProvider.of(contract.id)
          val agent = mail?.agent
          val formatter = TenantFormatter(tenant)
          val agentContext = agent?.let {
              AgentMailContext.customer(it, formatter) +
                  mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
          } ?: emptyMap()
          val contractUrl = tenant.eSignaturePortalUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
              ?.let { url -> "$url/contracts/${contractParty.id}" }
          val subject = SUBJECT_CUSTOMER.replace("{{contract_number}}", contract.number) + (mail?.subjectSuffix ?: "")
          mailService.send(
              Email(
                  sender = agent?.let { AgentMailContext.from(it) },
                  recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                  subject = subject,
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/renewal_customer.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to contractParty.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "renewed_at" to formatter.date(renewedAt),
                          "valid_until" to formatter.date(validUntil),
                          "contract_url" to contractUrl,
                      ) + agentContext,
                  ),
              )
          )
      }

      fun sendToAgent(
          contract: ContractEntity,
          agentParty: ContractPartyEntity,
          customerParty: ContractPartyEntity?,
          renewedAt: Date,
          validUntil: Date,
          mandateId: Long?,
      ) {
          val tenant = tenantService.findById(contract.tenantId!!)
          val mail = mailProvider.of(contract.id)
          val formatter = TenantFormatter(tenant)
          val mandateUrl = mandateId?.let { id ->
              tenant.partnerCentralUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
                  ?.let { url -> "$url/mandates/$id#terms-title" }
          }
          val subject = SUBJECT_AGENT
              .replace("{{tenant_name}}", tenant.name)
              .replace("{{contract_number}}", contract.number) + (mail?.subjectSuffix ?: "")
          mailService.send(
              Email(
                  sender = null,
                  recipient = Receipient(email = agentParty.legalEmail, displayName = agentParty.legalName),
                  subject = subject,
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/renewal_agent.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to agentParty.legalName,
                          "customer_name" to customerParty?.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "renewed_at" to formatter.date(renewedAt),
                          "valid_until" to formatter.date(validUntil),
                          "mandate_url" to mandateUrl,
                      ),
                  ),
              )
          )
      }
  }
  ```

- [ ] **Step 3: Templates.** Create `renewal_customer.mjml`, following `signed.mjml`'s wrapper, conditional logo,
  conditional sign-off and fragments (`whatsapp-reply`, `agent-footer`):

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Votre contrat {{contract_number}} a été renouvelé</mj-preview>
      </mj-head>
      <mj-body css-class="body">
          <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
              <mj-section padding="0">
                  <mj-column>
                      {{^agent_customer_email}}
                      <mj-image align="center" src="{{tenant_logo_url}}" alt="Logo" width="128" />
                      {{/agent_customer_email}}
                      <mj-divider css-class="divider"/>
                      <mj-text>
                          Bonjour <strong>{{recipient_name}}</strong>,
                      </mj-text>
                      <mj-text>
                          Votre <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong> a été renouvelé le
                          <strong>{{renewed_at}}</strong>.
                      </mj-text>
                      <mj-text font-weight="bold">
                          Nouvelle échéance : {{valid_until}}.
                      </mj-text>
                      <mj-text>
                          Pour arrêter le prochain renouvellement, ouvrez votre contrat avant le {{valid_until}} et
                          cliquez sur Arrêter le renouvellement.
                      </mj-text>
                      {{#contract_url}}
                      {{#agent_customer_email}}
                      <mj-button mj-class="button-primary" href="{{contract_url}}" css-class="nd-btn" align="center">
                          Gérer mon contrat
                      </mj-button>
                      {{/agent_customer_email}}
                      {{^agent_customer_email}}
                      <mj-spacer/>
                      <mj-button mj-class="button-primary" href="{{contract_url}}" align="center">
                          Gérer mon contrat
                      </mj-button>
                      <mj-spacer/>
                      {{/agent_customer_email}}
                      {{/contract_url}}
                      {{> mail/fragments/whatsapp-reply.mjml}}
                      {{#agent_customer_email}}
                      <mj-text>
                          Cordialement,
                      </mj-text>
                      {{/agent_customer_email}}
                      {{^agent_customer_email}}
                      <mj-spacer/>
                      <mj-text>
                          Cordialement,
                          <br/>
                          L'équipe {{tenant_name}}
                      </mj-text>
                      {{/agent_customer_email}}
                  </mj-column>
              </mj-section>
              {{> mail/fragments/agent-footer.mjml}}
          </mj-wrapper>
      </mj-body>
  </mjml>
  ```

  Create `renewal_agent.mjml`:

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Le contrat {{contract_number}} a été renouvelé</mj-preview>
      </mj-head>
      <mj-body css-class="body">
          <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
              <mj-section padding="0">
                  <mj-column>
                      <mj-image align="center" src="{{tenant_logo_url}}" alt="Logo" width="128" />
                      <mj-divider css-class="divider"/>
                      <mj-text>
                          Bonjour <strong>{{recipient_name}}</strong>,
                      </mj-text>
                      <mj-text>
                          Le <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong>{{#customer_name}} de
                          votre client <strong>{{customer_name}}</strong>{{/customer_name}} a été renouvelé
                          automatiquement le <strong>{{renewed_at}}</strong>.
                      </mj-text>
                      <mj-text font-weight="bold">
                          Nouvelle échéance : {{valid_until}}.
                      </mj-text>
                      <mj-text>
                          Pour arrêter le prochain renouvellement, ouvrez le mandat avant le {{valid_until}} et cliquez
                          sur Arrêter le renouvellement.
                      </mj-text>
                      {{#mandate_url}}
                      <mj-spacer/>
                      <mj-button mj-class="button-primary" href="{{mandate_url}}" align="center">
                          Voir le mandat
                      </mj-button>
                      <mj-spacer/>
                      {{/mandate_url}}
                      <mj-spacer/>
                      <mj-text>
                          Cordialement,
                          <br/>
                          L'équipe {{tenant_name}}
                      </mj-text>
                  </mj-column>
              </mj-section>
          </mj-wrapper>
      </mj-body>
  </mjml>
  ```

- [ ] **Step 4: Verify.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ContractRenewalMailetTest,ContractRenewalTemplateTest,ContractServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (red → green). Commit `feat(server): e-mail the customer and the agent each renewal` (`Refs #890`).

---

### Task 4: Partner Central mandate page (AC5)

**Files:**
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `npc/main/resources/templates/mandate.html`
- Test: `MandateViewsTest.kt`, `MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `Contract.autoRenewal`, `Contract.renewalHistory`, `Contract.renewalEnded` (Tasks 1 and #889),
  `MandateStatus`, `Mandate.approvedAt`, `TenantFormatter`.
- Produces: `MandateView.renewalActive: Boolean`, `MandateView.renewalEnded: Boolean`,
  `MandateView.renewalHistory: String?`.

- [ ] **Step 1: Failing tests.** In `MandateViewsTest` add (import `ContractRenewal`):

  ```kotlin
  @Test
  fun `AC5 - a signed contract with auto-renewal on is active with its end date`() {
      val view = view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z")))
      assertTrue(view.renewalActive)
      assertFalse(view.renewalEnded)
      assertNull(view.renewalHistory)
      assertEquals(FORMATTER.date(date("2027-03-28T10:00:00Z")), view.validUntil)
  }

  @Test
  fun `AC5 - auto-renewal off reads Disabled`() {
      val view = view(APPROVED, CONTRACT.copy(autoRenewal = false))
      assertFalse(view.renewalActive)
      assertFalse(view.renewalEnded)
  }

  @Test
  fun `AC5 - a renewed contract lists its history oldest first`() {
      val contract = CONTRACT.copy(
          autoRenewal = true,
          renewalHistory = listOf(
              ContractRenewal(date("2026-05-29T10:00:00Z"), date("2026-11-29T10:00:00Z")),
              ContractRenewal(date("2026-11-29T10:00:00Z"), date("2027-05-29T10:00:00Z")),
          ),
      )
      val view = view(APPROVED, contract)
      assertEquals(
          "Renouvelé le ${FORMATTER.date(date("2026-05-29T10:00:00Z"))} jusqu'au " +
              "${FORMATTER.date(date("2026-11-29T10:00:00Z"))}\n" +
              "Renouvelé le ${FORMATTER.date(date("2026-11-29T10:00:00Z"))} jusqu'au " +
              "${FORMATTER.date(date("2027-05-29T10:00:00Z"))}",
          view.renewalHistory,
      )
  }

  @Test
  fun `AC5 - a closed or cancelled mandate shows renewal off and ended`() {
      val closed = APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z"))
      val view = view(closed, CONTRACT.copy(autoRenewal = true, renewalEnded = true))
      assertFalse(view.renewalActive)
      assertTrue(view.renewalEnded)

      val cancelled = APPROVED.copy(status = MandateStatus.CANCELLED, closedAt = date("2026-12-22T10:00:00Z"))
      val cancelledView = view(cancelled, CONTRACT.copy(renewalEnded = true))
      assertFalse(cancelledView.renewalActive)
      assertTrue(cancelledView.renewalEnded)
  }

  @Test
  fun `AC5 - a preview before any contract is off`() {
      val view = view(MANDATE, contract = null)
      assertFalse(view.renewalActive)
      assertFalse(view.renewalEnded)
      assertNull(view.renewalHistory)
  }
  ```

  In `MandateTemplateTest` add:
  - `AC5 - a signed contract shows its renewal state and end date`: render `APPROVED` with
    `CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z"))` stubbed on `contractClient`; assert
    `[data-renewal-state] dt` is `Renouvellement automatique`, `[data-renewal-badge]` is `Activé` with class
    `status-tag--success`, the page text contains the formatted end date, no `[data-renewal-history]`, no
    `[data-renewal-ended-note]`.
  - `AC5 - a renewed contract shows its history oldest first`: stubbed contract with the two `ContractRenewal`s; the
    term is `Historique des renouvellements`; `[data-renewal-history-lines]` text equals the two lines joined by a space
    (jsoup collapses the newline).
  - `AC5 - a closed mandate shows Disabled and the ended note`: `APPROVED.copy(status = MandateStatus.CLOSED, ...)`
    with `CONTRACT.copy(autoRenewal = true, renewalEnded = true)`; badge `Désactivé` without the success class and the
    note `Le mandat est terminé : le contrat ne sera pas renouvelé.`.
  - `AC5 - the terms preview shows auto-renewal off`: render `MANDATE`; badge `Désactivé`, no ended note.
  - Update the existing `assigned - the terms preview the send page's defaults` expected `.review__term` list to
    `listOf("Durée", "Commission", "Renouvellement automatique")`.

- [ ] **Step 2: View and views.** In `MandateView` add after `contractDuration`:

  ```kotlin
      /** The contract's auto-renewal is on and can still renew: on the contract and its mandate not ended (PRD-007). */
      val renewalActive: Boolean,

      /** A signed mandate that closed or was cancelled: its contract will not renew (PRD-007). */
      val renewalEnded: Boolean,

      /** The renewal history lines ("Renouvelé le 1 mai 2026 jusqu'au 1 novembre 2026"), oldest first; null when none. */
      val renewalHistory: String?,
  ```

  In `MandateViews.of`, after `commissionRate`:

  ```kotlin
          // #890: a signed mandate that ended never renews; its contract's renewal state comes from the server
          val renewalEnded = mandate.approvedAt != null && ended
          val renewalActive = contract != null && contract.autoRenewal && !contract.renewalEnded && !ended
          val renewalHistory = contract?.renewalHistory
              ?.takeIf { renewals -> mandate.approvedAt != null && renewals.isNotEmpty() }
              ?.joinToString("\n") { renewal ->
                  "Renouvelé le ${formatter.date(renewal.renewedAt)} jusqu'au ${formatter.date(renewal.validUntil)}"
              }
  ```

  and pass `renewalActive = renewalActive`, `renewalEnded = renewalEnded`, `renewalHistory = renewalHistory` in the
  `MandateView(...)` call (after `contractDuration`).

- [ ] **Step 3: Template.** In `templates/mandate.html` inside the terms `dl`, after the *Commission* row and before
  *Envoyé le*, add the renewal state row:

  ```html
  <!--/* #890: the contract's auto-renewal state; off by default before a contract (the preview) and off once the mandate ended. */-->
  <div class="review__item" data-renewal-state>
      <dt class="review__term">Renouvellement automatique</dt>
      <dd class="review__value"><span class="status-tag" th:classappend="${m.renewalActive} ? 'status-tag--success'"
          data-renewal-badge th:text="${m.renewalActive} ? 'Activé' : 'Désactivé'">Désactivé</span></dd>
  </div>
  ```

  After the *Valable jusqu'au* row, add the history row:

  ```html
  <!--/* #890: one line per past renewal, oldest first ("Renouvelé le … jusqu'au …"). */-->
  <div class="review__item" th:if="${m.renewalHistory != null}" data-renewal-history>
      <dt class="review__term">Historique des renouvellements</dt>
      <dd class="review__value review__multiline" data-renewal-history-lines
          th:text="${m.renewalHistory}">Renouvelé le 29 mai 2026 jusqu'au 29 novembre 2026</dd>
  </div>
  ```

  After the *Le contrat n'a pas été envoyé.* note, add:

  ```html
  <p class="section-note" th:if="${m.renewalEnded}" data-renewal-ended-note>Le mandat est terminé : le
      contrat ne sera pas renouvelé.</p>
  ```

  Update the template header comment's terms paragraph to name the renewal row, history and ended note.

- [ ] **Step 4: Verify.** Run the two test classes:
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (red → green; the filtered run's `page-script-tests` goal fails on missing fixtures and is ignored — the full
  module `verify` run in Task 6 runs them). Commit `feat(npc): show auto-renewal state and history on the mandate page`
  (`Refs #890`).

---

### Task 5: E-signature signed contract page (AC6)

**Files:**
- Create: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/ContractTypeLabels.kt`
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/sign/SignViews.kt`
- Create: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractView.kt`
- Create: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractViews.kt`
- Create: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractController.kt`
- Create: `esignature/main/resources/templates/contract.html`
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/config/SecurityConfiguration.kt`
- Modify: `esignature/main/resources/public/assets/css/esignature.css`
- Test: `ContractViewsTest.kt`, `ContractControllerTest.kt`, `ContractTemplateTest.kt`

**Interfaces:**
- Consumes: `NdContractClient.search(SearchContractRequest(contractPartyIds, limit))`, `NdContractClient.get(id)`,
  `SignInSteps` (`signedIn`, `pending`, `requestCode`, `verify`), `SignViews.maskEmail`, `TenantContext.getTenant()`,
  `Contract.autoRenewal`, `renewalHistory`, `renewalEnded`, `signedAt`, `validUntil`, `type`, `number`.
- Produces: the `/contracts/{contractPartyId}` page (`ContractController.VIEW = "contract"`), `ContractView`,
  `ContractViews.build(contract?: Contract)`, `ContractTypeLabels.of(type)`.

- [ ] **Step 1: Failing tests.** Create `ContractViewsTest` (mock `TenantContext` as in `SignViewsTest`, use
  `TenantFixtures.TENANT` and `SignFixtures.CONTRACT`): intro and code step carry the masked address `ca•••@example.com`
  and no contract; a signed contract (`status = SIGNED`, `signedAt`, `validUntil`, `autoRenewal = true`, two
  `ContractRenewal`s) builds `STEP_CONTRACT` with the type `Mandat de recherche`, the number, the `FORMATTER.date(...)`
  dates, `renewalActive` true, `renewalEnded` false and the two history lines joined with `\n`; off and ended variants
  set `renewalActive` false and `renewalEnded` true; `build(null)` and `build(CONTRACT)` (pending) build
  `STEP_UNAVAILABLE` with no contract field.

  Create `ContractControllerTest` (like `SignControllerTest`, real `SignInSteps` with mocked `NdOtpClient`,
  `NdAuthClient`, `AccessTokenService`, and mocked `NdContractClient`; `Clock.fixed(SignFixtures.NOW, UTC)`): intro
  without token calls no `contractClient`; `?step=code` without pending (and with a pending keyed to another link)
  shows intro; a `contract:cp-customer` pending shows the code step with `ra•••@gmail.com` and `14:37`; `POST /otp`
  stores the pending under key `contract:cp-customer` and redirects to `/contracts/cp-customer?step=code`; an
  unknown address keeps the e-mail in `email` with an error; `POST /verify` sets the token and redirects to
  `/contracts/cp-customer`; a signed-in party (`SecurityContextHolder` with `JwtAuthentication`) sees `STEP_CONTRACT`
  after `search → [ContractSummary(id)] → get`; a signed-in party whose search returns empty, or whose contract has no
  `signedAt`, sees `STEP_UNAVAILABLE`.

  Create `ContractTemplateTest` (FakeController + real Thymeleaf engine as in `SignTemplateTest`): intro form has
  `action=/contracts/cp-1/otp`, the email value, label `Adresse e-mail`, heading `Retrouver mon contrat`, button
  `Recevoir mon code`, progress `Étape 1 sur 2`, no `MNDT-` and no `dl.review`; code step posts to
  `/contracts/cp-1/verify`, shows the masked address, progress `Étape 2 sur 2` and the error; `STEP_CONTRACT` shows
  `h1` `Gérer mon contrat`, rows *Contrat*, *Référence*, *Signé le*, *Renouvellement automatique* with badge `Activé`
  (`status-tag--success`) or `Désactivé`, *Valable jusqu'au*, history lines; ended shows the note
  `Le mandat est terminé : le contrat ne sera pas renouvelé.`; unavailable shows `Contrat non disponible` and
  `Utilisez le lien reçu par e-mail pour ouvrir votre contrat.` with no `dl.review`, no `[data-contract-number]` and no
  email input.

- [ ] **Step 2: Shared labels.** Create `ContractTypeLabels.kt`:

  ```kotlin
  package com.wutsi.ndopify.esignature.ui

  import com.wutsi.ndopify.contract.dto.ContractType

  /** The French label of a contract's type, as the contract e-mails name it; shared by the sign and contract pages. */
  object ContractTypeLabels {
      private val TYPES = mapOf(
          ContractType.SEARCH to "Mandat de recherche",
          ContractType.LISTING to "Mandat de mise en location",
          ContractType.SALE_SEARCH to "Mandat de recherche (achat)",
          ContractType.SALE_LISTING to "Mandat de vente",
          ContractType.LEASE_AGREEMENT to "Contrat de bail",
      )

      fun of(type: ContractType): String = TYPES[type] ?: "Contrat"
  }
  ```

  In `SignViews` delete its private `TYPES` map and use `ContractTypeLabels.of(contract.type)` in `type()`.

- [ ] **Step 3: View, views and controller.** Create `ContractView.kt`:

  ```kotlin
  package com.wutsi.ndopify.esignature.ui.contract

  /**
   * What `contract.html` shows (model attribute `view`), dates already in the tenant's format. The [STEP_UNAVAILABLE]
   * step carries nothing of the contract.
   */
  data class ContractView(
      val step: String,
      val contractType: String? = null,
      val contractNumber: String? = null,
      val signedAt: String? = null,
      val renewalActive: Boolean = false,
      val renewalEnded: Boolean = false,
      val validUntil: String? = null,
      val renewalHistory: String? = null,
      val maskedEmail: String? = null,
      val codeExpiresAt: String? = null,
  ) {
      companion object {
          const val STEP_INTRO = "intro"
          const val STEP_CODE = "code"
          const val STEP_CONTRACT = "contract"
          const val STEP_UNAVAILABLE = "unavailable"
      }
  }
  ```

  Create `ContractViews.kt`:

  ```kotlin
  package com.wutsi.ndopify.esignature.ui.contract

  import com.wutsi.ndopify.contract.dto.Contract
  import com.wutsi.ndopify.esignature.ui.ContractTypeLabels
  import com.wutsi.ndopify.esignature.ui.sign.SignViews
  import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
  import com.wutsi.ndopify.web.core.service.TenantContext
  import com.wutsi.ndopify.web.core.service.TenantFormatter
  import org.springframework.stereotype.Service
  import java.util.Date

  /** Builds the [ContractView] of a contract party's contract page: which step or unavailable state, and what it shows. */
  @Service
  class ContractViews(
      private val tenantContext: TenantContext,
  ) {
      fun intro(): ContractView = ContractView(step = ContractView.STEP_INTRO)

      fun code(pending: PendingSignIn): ContractView =
          ContractView(
              step = ContractView.STEP_CODE,
              maskedEmail = SignViews.maskEmail(pending.email),
              codeExpiresAt = formatter().time(Date(pending.expiresAt)),
          )

      /**
       * Signed in. [contract] is the one the link's contract party belongs to, as found by a search restricted to the
       * signer's party: null when the link is someone else's. A contract not yet signed has no contract page.
       */
      fun build(contract: Contract?): ContractView {
          contract ?: return ContractView(step = ContractView.STEP_UNAVAILABLE)
          if (contract.signedAt == null) {
              return ContractView(step = ContractView.STEP_UNAVAILABLE)
          }
          val formatter = formatter()
          return ContractView(
              step = ContractView.STEP_CONTRACT,
              contractType = ContractTypeLabels.of(contract.type),
              contractNumber = contract.number,
              signedAt = contract.signedAt?.let(formatter::date),
              renewalActive = contract.autoRenewal && !contract.renewalEnded,
              renewalEnded = contract.renewalEnded,
              validUntil = contract.validUntil?.let(formatter::date),
              renewalHistory = contract.renewalHistory.takeIf { renewals -> renewals.isNotEmpty() }?.joinToString("\n") { renewal ->
                  "Renouvelé le ${formatter.date(renewal.renewedAt)} jusqu'au ${formatter.date(renewal.validUntil)}"
              },
          )
      }

      private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())
  }
  ```

  Create `ContractController.kt` (mirrors `SignController` without signing; the link key is
  `contract:{contractPartyId}`):

  ```kotlin
  package com.wutsi.ndopify.esignature.ui.contract

  import com.wutsi.ndopify.contract.dto.Contract
  import com.wutsi.ndopify.contract.dto.SearchContractRequest
  import com.wutsi.ndopify.esignature.client.ndopify.NdContractClient
  import com.wutsi.ndopify.esignature.ui.signin.OtpForm
  import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
  import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
  import com.wutsi.ndopify.esignature.ui.signin.VerifyForm
  import jakarta.servlet.http.HttpServletRequest
  import jakarta.servlet.http.HttpSession
  import org.springframework.stereotype.Controller
  import org.springframework.ui.Model
  import org.springframework.web.bind.annotation.GetMapping
  import org.springframework.web.bind.annotation.ModelAttribute
  import org.springframework.web.bind.annotation.PathVariable
  import org.springframework.web.bind.annotation.PostMapping
  import org.springframework.web.bind.annotation.RequestMapping
  import org.springframework.web.bind.annotation.RequestParam
  import org.springframework.web.servlet.mvc.support.RedirectAttributes

  /**
   * The signed contract page, `/contracts/{contractPartyId}`, the *Gérer mon contrat* link of the renewal e-mail — the
   * same contract party link as the sign page, on one page (`contract.html`):
   * 1. Intro, signed out: the party types the e-mail its link was sent to; `POST /otp` sends a code and records a
   *    [PendingSignIn] for this link (`contract:{contractPartyId}`), shared with the sign page through [SignInSteps].
   * 2. Code: `GET ?step=code`, only while that pending sign-in is in the session; `POST /verify` exchanges the code for
   *    an `e-signature` access token, kept in the cookie.
   * 3. Signed in: the contract and its renewal state, end date and history ([ContractViews]); never another party's
   *    contract and nothing of it before sign-in.
   */
  @Controller
  @RequestMapping("/contracts/{contractPartyId}")
  class ContractController(
      private val signIn: SignInSteps,
      private val contractClient: NdContractClient,
      private val views: ContractViews,
  ) {
      companion object {
          const val VIEW = "contract"
          const val STEP_CODE = ContractView.STEP_CODE

          const val EMAIL_UNKNOWN =
              "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien."
      }

      @GetMapping
      fun show(
          @PathVariable contractPartyId: String,
          @RequestParam(name = "step", required = false) step: String?,
          session: HttpSession,
          model: Model,
      ): String {
          if (!signIn.signedIn()) {
              val pending = signIn.pending(session, linkKey(contractPartyId))
              return if (step == STEP_CODE && pending != null) {
                  codeStep(contractPartyId, pending, model)
              } else {
                  introStep(contractPartyId, null, model)
              }
          }
          return render(contractPartyId, views.build(findContract(contractPartyId)), model)
      }

      @PostMapping("/otp")
      fun otp(
          @PathVariable contractPartyId: String,
          @ModelAttribute form: OtpForm,
          session: HttpSession,
          model: Model,
          redirect: RedirectAttributes,
      ): String =
          when (val result = signIn.requestCode(session, linkKey(contractPartyId), form, EMAIL_UNKNOWN)) {
              is SignInSteps.CodeRequest.Sent -> {
                  redirect.addFlashAttribute("resent", result.resent)
                  "redirect:/contracts/$contractPartyId?step=$STEP_CODE"
              }
              is SignInSteps.CodeRequest.Refused -> {
                  model.addAttribute("error", result.error)
                  introStep(contractPartyId, result.email, model)
              }
              SignInSteps.CodeRequest.NoPending -> "redirect:/contracts/$contractPartyId"
          }

      @PostMapping("/verify")
      fun verify(
          @PathVariable contractPartyId: String,
          @ModelAttribute form: VerifyForm,
          request: HttpServletRequest,
          session: HttpSession,
          model: Model,
      ): String =
          when (val result = signIn.verify(request, session, linkKey(contractPartyId), form, EMAIL_UNKNOWN)) {
              SignInSteps.Verification.SignedIn -> "redirect:/contracts/$contractPartyId"
              is SignInSteps.Verification.Refused -> {
                  model.addAttribute("error", result.error)
                  model.addAttribute("code", result.code)
                  codeStep(contractPartyId, result.pending, model)
              }
              SignInSteps.Verification.NoPending -> "redirect:/contracts/$contractPartyId"
          }

      // Restricted by ndopify-server to the caller's party: another party's contract party finds nothing
      private fun findContract(contractPartyId: String): Contract? =
          contractClient.search(SearchContractRequest(contractPartyIds = listOf(contractPartyId), limit = 1))
              .firstOrNull()
              ?.let { summary -> contractClient.get(summary.id) }

      private fun linkKey(contractPartyId: String): String = "contract:$contractPartyId"

      private fun introStep(contractPartyId: String, email: String?, model: Model): String {
          model.addAttribute("email", email)
          return render(contractPartyId, views.intro(), model)
      }

      private fun codeStep(contractPartyId: String, pending: PendingSignIn, model: Model): String =
          render(contractPartyId, views.code(pending), model)

      private fun render(contractPartyId: String, view: ContractView, model: Model): String {
          model.addAttribute("contractPartyId", contractPartyId)
          model.addAttribute("view", view)
          return VIEW
      }
  }
  ```

- [ ] **Step 4: Template, security and CSS.** Create `templates/contract.html` with `data-page="contract"`, the
  `h1` *Gérer mon contrat*, the two-step progress (`Étape 1 sur 2` / `Étape 2 sur 2`), the intro form
  (`action=/contracts/{id}/otp`, `data-intro-form`, heading *Retrouver mon contrat*, e-mail field, button *Recevoir mon
  code*), the code form (`action=/contracts/{id}/verify`, `data-code-form`, heading *Saisissez votre code*, masked
  e-mail, code field with hint *Valable 5 minutes, jusqu'à …, the error, the resend button/form as on the sign page,
  *Précédent* to `/contracts/{id}` and *Suivant*), the unavailable alert (title `Contrat non disponible`, paragraph
  `Utilisez le lien reçu par e-mail pour ouvrir votre contrat.`), and for `STEP_CONTRACT` the section *Le contrat* with
  `dl.review.review--reference` rows *Contrat* / *Référence* / *Signé le* / *Renouvellement automatique*
  (`span.status-tag`, `status-tag--success` when `view.renewalActive`, text `Activé`/`Désactivé`) / *Valable jusqu'au*
  / *Historique des renouvellements* (`dd.review__multiline` when `view.renewalHistory != null`), then the
  `p.field__hint` ended note when `view.renewalEnded`. Define the `error-icon` and `warning-icon` local fragments at the
  bottom like `sign.html`; use only `<!--/* … */-->` comments (template comments never reach the browser).

  In `SecurityConfiguration` add before `/offers/**`:
  ```kotlin
  .requestMatchers("/contracts/**").permitAll() // The signed contract page: signs in like /sign
  ```

  Append to `esignature.css` (the success tone is not yet in this sheet):

  ```css
  /* ---------- #890: the signed contract page (Gérer mon contrat) ---------- */
  .status-tag--success {
      border-color: var(--color-success-border);
      background: var(--color-success-bg);
      color: var(--color-success-fg);
  }

  [data-page="contract"] .review__item:last-child {
      border-bottom: 0;
  }

  [data-page="contract"] .review__value,
  [data-page="contract"] .field__hint {
      text-wrap: pretty;
  }
  ```

- [ ] **Step 5: Verify.** Run
  `mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='ContractViewsTest,ContractControllerTest,ContractTemplateTest,SignViewsTest,SignControllerTest,SignTemplateTest,TemplateCommentsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (red → green). Commit `feat(esignature): show the signed contract renewal state and history` (`Refs #890`).

---

### Task 6: Whole-reactor verification and scope (AC8)

- [ ] **Step 1: Final scope and diff checks.** Run `git diff --name-only origin/main...HEAD` and confirm it lists only
  `modules/ndopify-dto`, `modules/ndopify-server`, `modules/ndopify-partner-central` and
  `modules/ndopify-esignature` paths (no `modules/ndopify-demo`, `modules/ndopify-web`, `modules/ndopify-cli`,
  `docs/prototype/`, `docs/prd/`, `GLOSSARY.md`, `PRODUCT.md`, `AGENTS.md`). Confirm the new migration is the next free
  version on `main` and that `DomainDependencyTest`, `OpenApiRoutesTest` and the template-comment tests pass.
- [ ] **Step 2: Full verify.** Run
  `mvn -pl modules/ndopify-dto,modules/ndopify-server,modules/ndopify-partner-central,modules/ndopify-esignature -am verify`
  (MySQL and the local SMTP up; ktlint, the whole suites including the Partner Central page scripts, the coverage gate)
  and report red → green. Commit any remaining test or fixture update as `test(esignature,npc,server): pin the renewal
  state and history` (`Refs #890`).

## QA

The profile configures no `qa` runner (`qa.ui`/`qa.api` are off). A renewal is a clock edge at the contract's end date
and no endpoint triggers it on demand, so the renewal rules, the history and the renewal e-mails are covered by the
repository's tests; the two pages' state, end date and ended note are checked on TEST, where a signed mandate contract
and a closed or cancelled mandate exist. Manual scripts use the `busy-agent` and `contract-party` personas.

```yaml
- ac: AC1
  type: covered
  title: A signed contract with auto-renewal on renews at its end date
  note: "ContractServiceTest's AC1 test pins the end date anchored on the previous one with the same duration and content untouched; RenewContractsJobTest's AC1 AC2 AC4 test runs the job over real rows and asserts the renewal rows, events, the unchanged number/content and the future end date. TEST cannot reach an end date on demand."
- ac: AC2
  type: covered
  title: Each elapsed term renews once, anchored on the previous end date
  note: "ContractServiceTest's AC2 tests pin two elapsed terms chained on their previous end dates and a second run adding nothing; RenewContractsJobTest runs the job twice and asserts one renewal and one event per term, no duplicate."
- ac: AC3
  type: covered
  title: A signed contract with auto-renewal off expires as today
  note: "ExpireContractsJobTest keeps expiring an off contract as today; RenewContractsJobTest asserts the renewal job leaves an off contract untouched and the expiry job expires it."
- ac: AC4
  type: covered
  title: A closed or cancelled mandate, or a cancelled contract, never renews
  note: "ContractServiceTest's AC4 tests pin a closed/cancelled mandate and a cancelled contract never renewing; RenewContractsJobTest expires a closed mandate's signed contract and leaves it unrenewed; GetContractEndpointTest asserts a cancelled contract reports renewalEnded."
- ac: AC5
  type: manual
  title: The mandate page shows the auto-renewal state, end date and renewal history
  as: busy-agent
  start: "partner-central: /mandates/<a signed mandate of the agent>"
  steps:
    - Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked and read the "Termes du contrat" section.
    - Open the mandate page of a signed mandate contract sent without it and read the same section.
    - Open the mandate page of a mandate that is closed or cancelled and whose contract was signed, and read the section.
  expect:
    - The first mandate shows "Renouvellement automatique" as "Activé" with a green tag, and "Valable jusqu'au" with the contract's end date.
    - The second shows "Renouvellement automatique" as "Désactivé" without the green tag, and no "Historique des renouvellements" row.
    - The ended mandate shows "Désactivé" and the note "Le mandat est terminé : le contrat ne sera pas renouvelé.".
    - The rest of the page (Durée, Commission, Signé le, actions) is unchanged, at 390 px and 1440 px.
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate.html
  note: A renewed contract's history lines and the renewal state's transitions are pinned by MandateTemplateTest and MandateViewsTest, since TEST can't reach an end date on demand.
- ac: AC6
  type: manual
  title: The customer sees the same on the signed contract page in the e-signature portal
  as: contract-party
  start: "esignature: /contracts/<the contract party id of a signed contract>"
  steps:
    - While signed out, open the contract link of a signed mandate contract (the "Gérer mon contrat" link the renewal e-mail carries), enter the customer's e-mail address and receive the code.
    - Enter the 6-digit code received in that mailbox and read the page.
    - Open the same page signed in with a link of another party's contract, and with a link of a contract still awaiting signature.
  expect:
    - Signed out, the page shows only "Retrouver mon contrat" then "Saisissez votre code" and nothing of the contract.
    - Signed in, the page shows "Le contrat" with the contract type, reference, "Signé le", "Renouvellement automatique" as "Activé" or "Désactivé" matching the mandate page, and "Valable jusqu'au" with the end date; a closed or cancelled mandate shows "Désactivé" and "Le mandat est terminé : le contrat ne sera pas renouvelé.".
    - Another party's link or an unsigned contract shows "Contrat non disponible" and "Utilisez le lien reçu par e-mail pour ouvrir votre contrat." with no contract data.
    - The page works at 390 px and 1440 px without JavaScript.
  prototype: .bir/prd/007-contract-auto-renewal/prototype/esignature/contract.html
  note: The renewal history lines and the renewed state are pinned by ContractViewsTest and ContractTemplateTest; TEST can't trigger a renewal on demand.
- ac: AC7
  type: covered
  title: The customer and the agent each receive a renewal e-mail at each renewal
  note: "ContractRenewalMailetTest and ContractRenewalTemplateTest pin both copies, recipients, voices, subjects, both links and the no-mandate/no-agent cases; ContractServiceTest pins one customer copy per distinct address and that one failure doesn't stop the others. A renewal can't be triggered on demand on TEST, and delivery uses the existing MailService path."
- ac: AC8
  type: covered
  title: Existing contracts and the rest of the flows are unchanged
  note: "GetContractEndpointTest's AC8 test reads an existing contract with no history and not ended; the sign, offer, verify and mandate tests stay green; a renewal never writes the contract's content, signed PDF or signature fields, and the migration is expand-only."
```
