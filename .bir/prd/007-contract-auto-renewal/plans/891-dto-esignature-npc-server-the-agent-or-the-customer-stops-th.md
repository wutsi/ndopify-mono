# #891 The agent or the customer stops the next renewal before the end date: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#891](https://github.com/wutsi/ndopify-mono/issues/891) (`UI: yes`)
**Base:** ce125de7b410001f4d91b30741036bc0a252428a
**Builds on:** none
**Starts from:** #890, #889 and #886, all merged on `main` (their code is the ground below; this plan plans none of their steps). On `main`: `Contract.autoRenewal`, `ContractEntity.autoRenewal` and `T_CONTRACT.auto_renewal` (V60_0, #889); `Contract.renewalHistory`/`renewalEnded`, `MandateStatusProvider.isEnded`/`mandateId`, `T_CONTRACT_RENEWAL` (V61_0), `ContractService.renewDue`/`sendRenewalEmails`/`findRenewals`/`isRenewalEnded`, `ContractJobs.renew`, `ContractRenewalMailet` and the two renewal templates, the mandate page's renewal state, history and ended note (`MandateViews`, `mandate.html`), and the e-signature signed contract page `/contracts/{contractPartyId}` (`ContractController`, `ContractViews`, `ContractView`, `ContractTypeLabels`, `contract.html`) (#890); the mandate page keeps fee-free (#886). #890 merged off its plan: `ContractRenewalMailet.sendToAgent` takes a non-null `mandateId`, and `ContractService.sendRenewalEmails` sends no agent copy to a contract without a mandate (review F1); this plan's stop and reminder e-mails follow that.
**Prototype (approved):** [`.bir/prd/007-contract-auto-renewal/prototype/`](../prototype/README.md) — reused, `delta: none`.
Every criterion maps to a screen, state or e-mail the approved PRD-007 prototype already shows: the mandate page's stop action
and confirmation (`../prototype/partner-central/mandate.html`: link, confirm, cancel, failed, result), the e-signature
contract page's stop action and confirmation (`../prototype/esignature/contract.html`: link, confirm, cancel, failed,
result), and the four e-mails (`../prototype/emails/reminder-customer.html`, `reminder-agent.html`,
`stop-by-agent-customer.html`, `stop-by-customer-agent.html`). No designer is dispatched and no PRD §9 delta row is added.
As in #889 and #890, the standing prototypes under `docs/prototype/` are left as they are (the story body's *Out of
scope*); the production templates are ported from the approved prototype.

**Goal:** Before a contract's end date, the mandate's agent on the mandate page or the customer on the e-signature
contract page stops the next renewal after a confirmation naming the end date and that the decision is final: the state
becomes *Désactivé*, the current term, its end date and the signed document stay unchanged, and the other side is
e-mailed. A reminder reaches the customer and the agent 30 days before each end date — at the term's start when the term
is shorter than 30 days — with the renewal date and how to stop it; a stopped or off contract gets no reminder and
expires as today.

**Architecture:** `ndopify-dto` adds only the stop refusal code (`ErrorCode.CONTRACT_NOT_RENEWABLE`).
`ndopify-server`: `ContractService.stopRenewal` turns `autoRenewal` off on a SIGNED contract before its end date, under
the contract lock, publishing `ContractRenewalStoppedEvent` and refusing what cannot stop renewing; a new
`POST /v1/contracts/{id}/stop-renewal` authorizes the mandate's agent (Partner Central, through the extended
`MandateStatusProvider.isAgent`) or a signing party (e-signature) and returns no body; `ContractStopMailet` e-mails the
other side after commit. `ContractEntity.renewalReminderFor` records the end date a reminder was sent for;
`ContractJobs.remind` → `ContractService.remindDue` reminds each signed auto-renewal contract once per term once due, and
`ContractReminderMailet` e-mails the customer and the agent. `ndopify-partner-central` renders the stop block and its
confirmation on the mandate page and posts the stop with a flash outcome; `ndopify-esignature` renders the stop section
and confirmation on the signed contract page and posts the stop. No new page script: both confirmations are plain forms
that post without JavaScript.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA/Hibernate, Flyway on MySQL, Thymeleaf, MJML + Mustache; tests use
`kotlin.test`, `mockito-kotlin`, `TestRestTemplate` (server), standalone `MockMvc` (Partner Central, e-signature), jsoup
and `@Sql` fixtures.

**Spec:** the story body of #891 (AC1–AC6, *Assumptions*, *Out of scope*) and PRD-007 §5.4–§5.6, §6 (*Mandate page —
Termes du contrat* stop action, *Stop confirmation*, *E-signature contract page* stop action, *Reminder e-mail*, *Stop
e-mail*).

Paths below are relative to the repository root unless a task says otherwise: `dto/` is `modules/ndopify-dto/src/`,
`server/` is `modules/ndopify-server/src/`, `npc/` is `modules/ndopify-partner-central/src/`, `esignature/` is
`modules/ndopify-esignature/src/` (`main/` and `test/` under them).

## File Structure

| File | Change |
| --- | --- |
| `dto/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` | Add `CONTRACT_NOT_RENEWABLE` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateStatusProvider.kt` | Add `isAgent(contractId, partyId)` |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractStatusProvider.kt` | Add `AgentService` and `isAgent` |
| `server/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt` | Add `findAgentIdByContractId` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt` | Add `reminderMailet`, `stopMailet`; `stopRenewal`, `remindDue`, `remind`, `sendRenewalStoppedEmails`, `sendRenewalReminderEmails`, `REMINDER_DAYS` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractAccessService.kt` | Add `mandateStatus`; `ensureCanStopRenewal` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/endpoint/ContractEndpoints.kt` | Add `POST /{id}/stop-renewal` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewalStoppedEvent.kt` | New: one stop |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewalReminderEvent.kt` | New: one reminder |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractEventListener.kt` | Add `onRenewalStopped`, `onRenewalReminder` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractStopMailet.kt` | New: the stop's customer and agent copies |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractReminderMailet.kt` | New: the reminder's customer and agent copies |
| `server/main/resources/mail/contract/stop_customer.mjml`, `stop_agent.mjml`, `reminder_customer.mjml`, `reminder_agent.mjml` | New: the four templates |
| `server/main/resources/db/migration/common/V<n>_0__contract-renewal-reminder.sql` | New: add `renewal_reminder_for` to `T_CONTRACT` (expand-only) |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt` | Add `renewalReminderFor` after #889's `autoRenewal` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRepository.kt` | Add `findIdsToRemind` |
| `server/main/kotlin/com/wutsi/ndopify/contract/server/job/ContractJobs.kt` | Add `remind()` |
| `server/main/resources/application.yml` | Add `ndopify.contract.reminder.cron` |
| `server/test/kotlin/.../contract/server/service/ContractServiceTest.kt` | AC1–AC5 unit tests; new constructor mocks |
| `server/test/kotlin/.../contract/server/endpoint/StopContractRenewalEndpointTest.kt`, `server/test/resources/db/test/contract/StopContractRenewalEndpoint.sql` | New: AC1–AC3 endpoint tests |
| `server/test/kotlin/.../contract/server/job/RemindContractsJobTest.kt`, `server/test/resources/db/test/contract/RemindContractsJob.sql` | New: AC5, AC6 integration tests |
| `server/test/kotlin/.../contract/server/job/ContractJobsTest.kt` | Add `remind` tests |
| `server/test/kotlin/.../contract/server/event/ContractEventListenerTest.kt` | Add `onRenewalStopped`, `onRenewalReminder` tests |
| `server/test/kotlin/.../contract/server/mail/ContractStopMailetTest.kt`, `ContractStopTemplateTest.kt` | New: AC4 tests |
| `server/test/kotlin/.../contract/server/mail/ContractReminderMailetTest.kt`, `ContractReminderTemplateTest.kt` | New: AC5 tests |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt` | Add `renewalStoppable` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | Compute `renewalStoppable` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` | Add `RENEWAL_STOPPED`, `RENEWAL_STOP_FAILED`; `stop` param, `stopOpen`, `POST /{id}/stop-renewal` |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomes.kt` | Word and style the two outcomes |
| `npc/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdContractClient.kt` | Add `stopRenewal` |
| `npc/main/resources/templates/mandate.html` | Add the stop block and its confirmation |
| `npc/main/assets/css/home.css` | Add the prototype's focus-outline and text-wrap rules for the confirmation |
| `npc/test/kotlin/.../ui/mandate/MandateViewsTest.kt`, `MandateControllerTest.kt`, `MandateTemplateTest.kt`, `MandateOutcomesTest.kt` | AC1, AC3 tests |
| `npc/test/kotlin/.../client/ndopify/NdContractClientTest.kt` | `stopRenewal` test |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractView.kt` | Add `stopAvailable`, `stop` and the `STOP_*` constants |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractViews.kt` | Add `Clock`; compute `stopAvailable` and normalize `stop` |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractController.kt` | Add `stop` param; `POST /{contractPartyId}/stop-renewal` |
| `esignature/main/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdContractClient.kt` | Add `stopRenewal` |
| `esignature/main/resources/templates/contract.html` | Add the success flash, the stop section, the confirmation and the failure copy |
| `esignature/main/resources/public/assets/css/esignature.css` | Focus-outline and text-wrap rules for the new blocks |
| `esignature/test/kotlin/.../esignature/ui/contract/ContractViewsTest.kt`, `ContractControllerTest.kt`, `ContractTemplateTest.kt` | AC2, AC3 tests |
| `esignature/test/kotlin/.../esignature/client/ndopify/NdContractClientTest.kt` | `stopRenewal` test |

## Global Constraints

- **SOC-1, SOC-2, SOC-4, KISS-1, KISS-5, YAGNI-1, YAGNI-2.** Scope is `ndopify-dto`, `ndopify-server`,
  `ndopify-partner-central` and `ndopify-esignature` only. No `ndopify-demo`, `ndopify-web`, `ndopify-cli`, signed PDF
  renderer, `docs/prototype/`, PRD, `PRODUCT.md` or `GLOSSARY.md` edit. No new page script: the stop confirmation is a
  plain `<form method="post">` on both pages and works without JavaScript. No new CSS component, variant or token: reuse
  `.stack`, `.alert` (`--success`, `--warning`, `--error`), `.form__actions`, `.btn--danger`, `.btn--outline`,
  `.review.review--reference`, `.section`, `.status-tag`.
- **DRY-1, DRY-2, KISS-5.** The contract-type label stays `ContractMailLabels` (server) and `ContractTypeLabels`
  (e-signature); no second mapping. Each e-mail has its own template and mailet, like the renewal copies; do not
  abstract the four templates into a framework. The failure copy is the approved sentence, repeated only where a
  page's two failure states need it (the confirmation and the stale standalone alert on the contract page).
- **API-1, API-3, API-5, API-8.** The only DTO change is the additive `ErrorCode.CONTRACT_NOT_RENEWABLE`; `Contract`
  and `ContractSummary` are unchanged (the pages derive whether the stop applies from `autoRenewal`, `renewalEnded` and
  `validUntil`). `POST /v1/contracts/{id}/stop-renewal` takes no body and answers an empty `200`; refusals keep the
  existing error envelope (`403 CONTRACT_ACCESS_DENIED`, `404 CONTRACT_NOT_FOUND`, `409 CONTRACT_NOT_RENEWABLE`). No
  new endpoint on ndopify-server's mandate side: the agent's stop calls the same contract route through Partner
  Central's BFF (`POST /mandates/{id}/stop-renewal` on the page controller only).
- **DATA-1, DATA-2, DATA-3, DATA-9.** Add the next free `V<n>_0__contract-renewal-reminder.sql` on `main` when
  implemented (`V61_0` is the highest on `main`: #889's `V60_0` and #890's `V61_0` landed, so this story takes `V62_0`
  unless another story takes it first; never edit an applied migration). The change is expand-only: `ALTER TABLE T_CONTRACT ADD COLUMN renewal_reminder_for DATETIME NULL;`
  — existing rows read null and are never touched. No new table, so `clean.sql` is unchanged.
- **TEN-1, TEN-2, TEN-3.** The stop and the reminder read and write the tenant-scoped `T_CONTRACT` through the filtered
  repository, never a manual predicate. The reminder job runs per active tenant with `TenantContext` set; each contract is
  reminded in its own transaction under the lock.
- **AUTH-2, AUTH-3, SEC-2, SEC-4, SEC-5.** Only the mandate's agent (from Partner Central) or a signing party of the
  contract (from the e-signature portal) may stop — no admin bypass; any other caller gets `403 CONTRACT_ACCESS_DENIED`.
  A signing party is matched on the caller's party id against a `signatureRequired` contract party, never a form field.
  Nothing of the contract is shown before sign-in on the contract page. No personal data, e-mail or link token in a log
  beyond ids; dates through `TenantFormatter`; the HTML is Thymeleaf-escaped.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-1, DS-2, DS-5, DS-6.** Port the approved prototype, do not
  redesign it. Both pages stay server-rendered: the confirmation opens on a GET (`?stop=1`) and posts to the stop route;
  a success is post-redirect-get with the result copy; a refusal shows the failure copy (top flash on Partner Central,
  the stop section's error alert on the e-signature page). UI copy is French through the existing templates; no new
  colour, spacing, radius or token.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named `AC<n> - <intent>` at its level:
  server unit/service tests for the stop and reminder rules, endpoint/job integration tests for access, rows and events,
  mailet and template tests for the e-mails, standalone `MockMvc`/jsoup for both pages. `kotlin.test`, `mockito-kotlin`,
  `TestRestTemplate`, `MockMvc`, jsoup only. A Kotlin test name takes no `:` or `;`.
- **DOC-2, DOC-3.** Update the KDoc, template header comments and test comments the change makes stale, without
  restating the code. No `AGENTS.md` edit.
- **Exact approved copy (PRD-007 §6, approved prototype):**
  - Stop action and button: `Arrêter le renouvellement`; cancel: `Annuler`; heading: `Arrêter le renouvellement`.
  - Stop confirmation: `Le renouvellement automatique sera arrêté. Le contrat prendra fin le <end date> et ne sera pas
    renouvelé. Cette décision ne peut pas être annulée.`
  - Result: `Le renouvellement automatique est arrêté.`
  - Failure: `Le renouvellement n'a pas pu être modifié. Réessayez.`
  - Reminder customer subject: `Votre contrat <number> arrive à échéance le <end date>`; body `Votre <type> n°
    <number> arrive à échéance le <end date>.`, `Il sera renouvelé automatiquement pour <N> mois, sauf si vous arrêtez
    le renouvellement avant cette date.`, `Pour arrêter le renouvellement, ouvrez votre contrat avec le bouton
    ci-dessous, connectez-vous avec cette adresse e-mail, puis cliquez sur Arrêter le renouvellement.`, button
    `Gérer mon contrat`.
  - Reminder agent subject: `<tenant name>: Renouvellement automatique du contrat <number> le <end date>`; body `Le
    <type> n° <number> de votre client <customer name> arrive à échéance le <end date>.`, the same renewal sentence,
    `Pour arrêter le renouvellement, ouvrez le mandat avec le bouton ci-dessous, puis cliquez sur Arrêter le
    renouvellement.`, button `Voir le mandat`.
  - Stop customer subject: `Renouvellement automatique arrêté pour votre contrat`; body `Votre agent, <agent name>, a
    arrêté le renouvellement automatique de votre <type> n° <number>.`, `Le contrat prendra fin le <end date> et ne
    sera pas renouvelé.`, button `Gérer mon contrat` (no agent linked: `Le renouvellement automatique de votre <type>
    n° <number> a été arrêté.`, platform voice).
  - Stop agent subject: `<tenant name>: Renouvellement automatique arrêté par votre client`; body `Votre client
    <customer name> a arrêté le renouvellement automatique du <type> n° <number>.`, `Le contrat prendra fin le <end
    date> et ne sera pas renouvelé.`, button `Voir le mandat`.
  - Customer subjects carry the mandate suffix of the other contract e-mails (` · mandat <id>` from
    `MandateMailProvider`) when a mandate is linked; agent subjects keep it too, no suffix for a lease agreement.
  - Dates go through `TenantFormatter`; the prototype's long French dates are sample content.
- **Contract type labels.** Both pages and the e-mails reuse the existing labels (`ContractMailLabels` on the server,
  `ContractTypeLabels` in e-signature: *Mandat de recherche*, *Mandat de mise en location*, *Mandat de recherche
  (achat)*, *Mandat de vente*, *Contrat de bail*), not the prototype's longer sample wording.
- **E-mail voices.** Customer copies (reminder to the customer, stop by the agent) are written in the mandate agent's
  voice with the agent's footer and WhatsApp reply, as the other contract customer e-mails (#890); agent copies use the
  platform voice with the tenant logo and `L'équipe <tenant>`. One customer copy per distinct signing-party address;
  one agent copy to the contract's non-signing `AGENT` party when the contract has a mandate (`mandateId != null`, as
  #890's merged renewal e-mail), and none for a lease agreement.
- **Do not change:** `Contract` and `ContractSummary` DTOs, the renewal rules (#890), the send page and contract clause
  (#889), `ContractSummary`, the sign page's signing flow, the e-signature offer and verify pages, the signed PDF
  renderer, the mandate page's other sections and actions, the visit fee, the demo world and mock, the renewal e-mails,
  or existing stored contract content.

## Review Focus

- **Only who may stop.** `ContractAccessService.ensureCanStopRenewal` checks the token's application: `PARTNER_CENTRAL`
  must be the mandate's agent (`MandateStatusProvider.isAgent`, resolved to the agent's party, never another agent of the
  Tenant); `E_SIGNATURE` must match a `signatureRequired` contract party; an admin, another party, another tenant's
  caller or an unknown caller gets `403 CONTRACT_ACCESS_DENIED`. `POST /v1/contracts/{id}/stop-renewal` loads the
  contract first (404 before 403 for an unknown id, like the other routes).
- **A stop never lies about what it can do.** `ContractService.stopRenewal` requires `SIGNED`, `autoRenewal` true,
  `!isRenewalEnded`, and `validUntil` strictly after now; anything else is `409 CONTRACT_NOT_RENEWABLE` and changes
  nothing. It turns `autoRenewal` off only: `validUntil`, `validFrom`, `status`, `signedContentUrl`, `contentUrl` and the
  history stay as they were. The contract is locked like a signature, so a stop, a renewal and an expiry serialise.
- **The reminder is due once per term.** `remind` marks `renewalReminderFor = validUntil` under the lock before
  publishing `ContractRenewalReminderEvent`; `findIdsToRemind` excludes the current end date already reminded and the
  horizon is a coarse prefilter (31 days), the exact due date — 30 days before the end date in the tenant's zone, or the
  term's start when the term is shorter than 30 days — is decided in `ContractService.remind`. A renewed contract has a
  new `validUntil`, so its next term is reminded again (at the new term's start for a short term); a stopped, off,
  cancelled or ended contract never is. A term whose end date has passed is left to the renewal and expiry jobs.
- **E-mails after commit.** Both events are `@Async` `@TransactionalEventListener(AFTER_COMMIT)` like `onRenewed`;
  `sendRenewalReminderEmails` sends nothing when the contract stopped, was cancelled or renewed since the reminder
  committed (`validUntil` differs). One party's failure is logged and does not stop the others. The customer link is the
  e-signature contract page `/contracts/<contractPartyId>` (*Gérer mon contrat*); the agent link is
  `/mandates/<id>#terms-title` (*Voir le mandat*); the agent copy is sent only when the contract has a mandate
  (`mandateId != null`, as #890's merged renewal e-mail) and a link is null (no button) without the tenant's portal URL.
- **The pages show the stop only when it applies.** `MandateViews.of` computes `renewalStoppable = renewalActive &&
  validUntil.after(now)`; `ContractViews.build` computes `stopAvailable = autoRenewal && !renewalEnded &&
  validUntil.after(clock.millis())`. No stop action on an off, stopped, ended or past contract. A `?stop=1` link on a
  non-stoppable contract shows no confirmation.
- **Refusals are visible, never silent.** Partner Central: `POST /mandates/{id}/stop-renewal` redirects to
  `/mandates/{id}` with the `RENEWAL_STOPPED` or `RENEWAL_STOP_FAILED` flash; `MandateOutcomes` words them with the
  approved copy and style (`success` / `error`). E-signature: `POST /contracts/{contractPartyId}/stop-renewal` redirects
  to `?stop=done` on success; a server refusal re-renders the page with `stop = failed` and the failure copy (inside the
  confirmation when the contract is still stoppable, as a standalone error alert otherwise). A signed-out POST redirects
  to the intro; an unavailable or unsigned contract shows `Contrat non disponible` and calls nothing.
- **The prototype's scope.** Only the stop section, its confirmation, the result and failure copies and the four e-mails
  are ported from the approved prototype; no other design change and no script. The stop confirmation's `n°` and
  typography follow the existing templates.
- **No JavaScript dependency.** Both confirmations are server-rendered forms posting to the stop route; esignature.js
  and mandate.js are not changed. `?stop=1` / `?stop=done` are plain GET parameters, and the cancel link returns to the
  page.

---

### Task 1: Server stop action, access and stop e-mails (AC1, AC2, AC3, AC4, AC6)

**Files:**
- Modify: `dto/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateStatusProvider.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractStatusProvider.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractAccessService.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/endpoint/ContractEndpoints.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewalStoppedEvent.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractEventListener.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractStopMailet.kt`
- Create: `server/main/resources/mail/contract/stop_customer.mjml`, `stop_agent.mjml`
- Test: `ContractServiceTest.kt`, `StopContractRenewalEndpointTest.kt` + `StopContractRenewalEndpoint.sql`,
  `ContractEventListenerTest.kt`, `ContractStopMailetTest.kt`, `ContractStopTemplateTest.kt`

**Interfaces:**
- Consumes: #890's `MandateStatusProvider` (`isEnded`, `mandateId`), `MandateContractStatusProvider`, `ContractService.findById` /
  `findByIdForUpdate` / `isRenewalEnded`, `MandateMailProvider.of`, `ContractMailLabels.type`; #889's
  `ContractEntity.autoRenewal`; `CallerService`, `ApplicationCode`, `AgentMailContext`, `TenantFormatter`, `MailService`,
  `MailBodyResolver`.
- Produces: `ErrorCode.CONTRACT_NOT_RENEWABLE`; `MandateStatusProvider.isAgent(contractId, partyId): Boolean`;
  `ContractService.stopRenewal(id, stoppedByContractPartyId: String? = null): ContractEntity`,
  `ContractService.sendRenewalStoppedEmails(contractId, stoppedByContractPartyId): Int`;
  `ContractRenewalStoppedEvent(contractId, tenantId, stoppedByContractPartyId: String? = null)`;
  `ContractAccessService.ensureCanStopRenewal(contract): String?`; `POST /v1/contracts/{id}/stop-renewal`;
  `ContractStopMailet.sendToCustomer(contract, contractParty)` and
  `sendToAgent(contract, agentParty, customerParty, mandateId: Long)`.

- [ ] **Step 1: Failing tests first (service unit).** In `ContractServiceTest` add `stopMailet = mock<ContractStopMailet>()`
  next to the constructor mocks #890 added, and pass `stopMailet = stopMailet` to `ContractService`. Using #890's
  `now`, `runsCallbacks()` and `signed(...)` helpers, add:

  ```kotlin
  @Test
  fun `AC1 AC2 - stopping turns auto-renewal off and leaves the term and dates untouched`() {
      val contract = signed(validUntil = "2027-03-28T00:00:00Z")
      doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")
      doReturn(now).whenever(clock).millis()
      doReturn(contract).whenever(dao).save(any())

      val stopped = service.stopRenewal("c-1")

      assertFalse(stopped.autoRenewal)
      assertEquals(contract.validUntil, stopped.validUntil)
      assertEquals(contract.validFrom, stopped.validFrom)
      assertEquals(contract.status, stopped.status)
      val event = argumentCaptor<Any>()
      verify(eventPublisher).publishEvent(event.capture())
      val stoppedEvent = event.firstValue as ContractRenewalStoppedEvent
      assertEquals("c-1", stoppedEvent.contractId)
      assertNull(stoppedEvent.stoppedByContractPartyId)
  }

  @Test
  fun `AC2 - a customer stop names the contract party that stopped it`() {
      val contract = signed(validUntil = "2027-03-28T00:00:00Z")
      doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")
      doReturn(now).whenever(clock).millis()
      doReturn(contract).whenever(dao).save(any())

      service.stopRenewal("c-1", "cp-1")

      val event = argumentCaptor<Any>()
      verify(eventPublisher).publishEvent(event.capture())
      assertEquals("cp-1", (event.firstValue as ContractRenewalStoppedEvent).stoppedByContractPartyId)
  }

  @Test
  fun `AC3 - a stop that cannot apply is refused and changes nothing`() {
      doReturn(now).whenever(clock).millis()
      val future = "2027-03-28T00:00:00Z"
      val refusals = listOf(
          signed(validUntil = future).copy(status = ContractStatus.PENDING_SIGNATURE),
          signed(validUntil = future, autoRenewal = false),
          signed(validUntil = future).copy(status = ContractStatus.CANCELLED),
          signed(validUntil = future).copy(status = ContractStatus.EXPIRED),
          signed(), // end date before now
      )
      for (contract in refusals) {
          doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
          val exception = assertFailsWith<ConflictException> { service.stopRenewal("c-1") }
          assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, exception.error.code)
      }

      val ended = signed(validUntil = future)
      doReturn(ended).whenever(dao).findByIdForUpdate("c-1")
      doReturn(true).whenever(mandateStatus).isEnded("c-1")
      val exception = assertFailsWith<ConflictException> { service.stopRenewal("c-1") }
      assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, exception.error.code)

      verify(dao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `AC4 - an agent stop confirms to the customer and a customer stop notifies the agent`() {
      val contract = signed(validUntil = "2027-03-28T00:00:00Z")
      val customer = ContractPartyEntity(id = "cp-1", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "ray.sponsible@gmail.com")
      val agent = ContractPartyEntity(id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
          signatureRequired = false, legalEmail = "kim.possible@gmail.com")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      doReturn(listOf(customer, agent)).whenever(partyDao).findByContract(contract)
      doReturn(7L).whenever(mandateStatus).mandateId("c-1")

      assertEquals(1, service.sendRenewalStoppedEmails("c-1", null))
      verify(stopMailet).sendToCustomer(contract, customer)

      assertEquals(1, service.sendRenewalStoppedEmails("c-1", "cp-1"))
      verify(stopMailet).sendToAgent(contract, agent, customer, 7L)
  }

  @Test
  fun `AC4 - one party's failure does not stop the other copies`() {
      val contract = signed(validUntil = "2027-03-28T00:00:00Z")
      val first = ContractPartyEntity(id = "cp-1", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "a@example.com")
      val second = ContractPartyEntity(id = "cp-2", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "b@example.com")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      doReturn(listOf(first, second)).whenever(partyDao).findByContract(contract)
      doThrow(IllegalStateException("smtp")).whenever(stopMailet).sendToCustomer(contract, first)

      assertEquals(1, service.sendRenewalStoppedEmails("c-1", null))

      verify(stopMailet).sendToCustomer(contract, second)
  }

  @Test
  fun `AC4 - a lease agreement without a mandate sends no agent copy`() {
      val contract = signed(validUntil = "2027-03-28T00:00:00Z")
      val customer = ContractPartyEntity(id = "cp-1", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "ray.sponsible@gmail.com")
      val agent = ContractPartyEntity(id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
          signatureRequired = false, legalEmail = "kim.possible@gmail.com")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      doReturn(listOf(customer, agent)).whenever(partyDao).findByContract(contract)
      doReturn(null).whenever(mandateStatus).mandateId("c-1")

      assertEquals(0, service.sendRenewalStoppedEmails("c-1", "cp-1"))

      verify(stopMailet, never()).sendToAgent(any(), any(), any(), any())
  }
  ```

  Compile the unit test with `mvn -Pfast -pl modules/ndopify-server -am test-compile` once Steps 2–4 are in place.

- [ ] **Step 2: DTO refusal code, provider and repository.** In `ErrorCode.kt` add after `CONTRACT_EXPIRED`:

  ```kotlin
  val CONTRACT_NOT_RENEWABLE = "$PREFIX:contract:not-renewable"
  ```

  In `MandateStatusProvider` add:

  ```kotlin
      /** True when [partyId] is the agent of the mandate linked to [contractId]; false when none is linked or another. */
      fun isAgent(contractId: String, partyId: Long): Boolean
  ```

  In `MandateContractStatusProvider` inject `AgentService` and implement it:

  ```kotlin
  @Service
  class MandateContractStatusProvider(
      private val dao: MandateRepository,
      private val agentService: AgentService,
  ) : MandateStatusProvider {
      override fun isEnded(contractId: String): Boolean =
          dao.findStatusByContractId(contractId) in setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

      override fun mandateId(contractId: String): Long? = dao.findIdByContractId(contractId)

      override fun isAgent(contractId: String, partyId: Long): Boolean {
          val agentId = dao.findAgentIdByContractId(contractId) ?: return false
          return agentService.findByIdOrNull(agentId)?.party?.id == partyId
      }
  }
  ```

  In `MandateRepository` add, next to `findStatusByContractId`:

  ```kotlin
      @Query("SELECT m.agentId FROM MandateEntity m WHERE m.contractId = :contractId")
      fun findAgentIdByContractId(contractId: String): Long?
  ```

- [ ] **Step 3: Service stop and event.** Create `ContractRenewalStoppedEvent.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.server.event

  /**
   * Published by `ContractService.stopRenewal`, inside its transaction, once the next renewal is stopped:
   * [stoppedByContractPartyId] is the signing contract party that stopped it, null when the mandate's agent did.
   */
  data class ContractRenewalStoppedEvent(
      val contractId: String,
      val tenantId: Long,
      val stoppedByContractPartyId: String? = null,
  )
  ```

  In `ContractService`, add `private val stopMailet: ContractStopMailet` after #890's `renewalMailet`, and:

  ```kotlin
      /**
       * Stops the next renewal of a SIGNED contract with auto-renewal on, at any time before its end date: auto-renewal
       * is turned off; the current term, its end date and the signed document stay unchanged. Refuses a contract that
       * cannot stop renewing — not signed, auto-renewal off or already stopped, cancelled, mandate ended, end date reached
       * — with 409 CONTRACT_NOT_RENEWABLE, changing nothing. Locked like a signature and publishes a
       * [ContractRenewalStoppedEvent] so the other side is e-mailed after commit. [stoppedByContractPartyId] is the
       * signing contract party that stopped it; null when the mandate's agent did.
       */
      @Transactional
      fun stopRenewal(id: String, stoppedByContractPartyId: String? = null): ContractEntity {
          val contract = findByIdForUpdate(id)
          val now = Date(clock.millis())
          if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal ||
              contract.validUntil?.after(now) != true || isRenewalEnded(contract)
          ) {
              throw ConflictException(error = Error(code = ErrorCode.CONTRACT_NOT_RENEWABLE))
          }

          val stopped = dao.save(contract.copy(autoRenewal = false))
          eventPublisher.publishEvent(
              ContractRenewalStoppedEvent(
                  contractId = stopped.id,
                  tenantId = TenantContext.get()!!,
                  stoppedByContractPartyId = stoppedByContractPartyId,
              )
          )
          return stopped
      }

      /**
       * E-mails the other side the stop that just committed: the customer (one copy per distinct signing-party address)
       * when the mandate's agent stopped it, or the contract's non-signing Agent party when a signing party did and the
       * contract has a mandate (`mandateId != null`; a lease agreement has no agent to tell). Returns how many e-mails
       * were sent; one party's failure is logged and doesn't stop the others. Called by `ContractEventListener` with
       * `TenantContext` set.
       */
      @Transactional
      fun sendRenewalStoppedEmails(contractId: String, stoppedByContractPartyId: String?): Int {
          val contract = findById(contractId)
          val parties = partyDao.findByContract(contract)
          if (stoppedByContractPartyId == null) {
              var sent = 0
              parties.filter { party -> party.signatureRequired && party.signed }
                  .distinctBy { party -> party.legalEmail.lowercase() }
                  .forEach { party ->
                      try {
                          stopMailet.sendToCustomer(contract, party)
                          sent++
                      } catch (ex: Exception) {
                          LOGGER.warn("Contract#$contractId - Unable to send the stop e-mail to party#${party.id}", ex)
                      }
                  }
              return sent
          }

          val stoppingParty = parties.find { party -> party.id == stoppedByContractPartyId } ?: return 0
          val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
              ?: return 0
          val mandateId = mandateStatus.mandateId(contractId) ?: return 0 // A lease agreement has no agent to tell
          return try {
              stopMailet.sendToAgent(contract, agentParty, stoppingParty, mandateId)
              1
          } catch (ex: Exception) {
              LOGGER.warn("Contract#$contractId - Unable to send the stop e-mail to party#${agentParty.id}", ex)
              0
          }
      }
  ```

  Add the import for `ContractRenewalStoppedEvent` and `ContractStopMailet` to `ContractService.kt`.

- [ ] **Step 4: Access, endpoint and listener.** In `ContractAccessService` add `private val mandateStatus:
  MandateStatusProvider` after `contractService` and:

  ```kotlin
      /**
       * Who may stop a contract's next renewal, whatever the admin role: the mandate's agent from Partner Central, or a
       * signing party of the contract from the e-signature portal. Returns the contract party id that stopped it, or
       * null for the mandate's agent. 403 CONTRACT_ACCESS_DENIED for anyone else.
       */
      fun ensureCanStopRenewal(contract: ContractEntity): String? {
          val principal = callerService.getPrincipal()
          val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
          return when (principal.getApplication()) {
              ApplicationCode.E_SIGNATURE -> contractService.findParties(contract)
                  .find { party -> party.partyId == partyId && party.signatureRequired }
                  ?.id
                  ?: throw accessDenied()

              ApplicationCode.PARTNER_CENTRAL ->
                  if (mandateStatus.isAgent(contract.id, partyId)) null else throw accessDenied()

              else -> throw accessDenied()
          }
      }
  ```

  In `ContractEndpoints` add:

  ```kotlin
      // The mandate's agent (Partner Central) or a signing party of the contract (e-signature) stops the next renewal
      @PostMapping("/{id}/stop-renewal")
      fun stopRenewal(@PathVariable id: String) {
          val contract = service.findById(id)
          val stoppedBy = access.ensureCanStopRenewal(contract)
          service.stopRenewal(id, stoppedBy)
      }
  ```

  In `ContractEventListener` add `onRenewalStopped` (same thread handling as #890's `onRenewed`):

  ```kotlin
      /**
       * E-mails the other side that a renewal was stopped: the customer when the mandate's agent stopped it, the agent
       * when a signing party did. Same thread handling as [onSignatureRequested]. A failure is only logged — the stop is
       * already recorded.
       */
      @Async
      @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
      fun onRenewalStopped(event: ContractRenewalStoppedEvent) {
          val logger = DefaultKVLogger()
          KVLoggerThreadLocal.set(logger)
          TenantContext.set(event.tenantId)
          try {
              logger.add("event", ContractRenewalStoppedEvent::class.java.simpleName)
              logger.add("tenant_id", event.tenantId)
              logger.add("contract_id", event.contractId)

              val sent = service.sendRenewalStoppedEmails(event.contractId, event.stoppedByContractPartyId)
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

- [ ] **Step 5: Stop mailet and templates.** Create `ContractStopMailet.kt`:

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

  /**
   * E-mails one stop of a contract's next renewal (PRD-007): the customer copy goes to a signing party when the
   * mandate's agent stopped it, naming the agent; the agent copy goes to the mandate's agent party when a signing party
   * stopped it, naming that customer. A contract without a mandate keeps the platform voice and no mandate suffix.
   */
  @Service
  class ContractStopMailet(
      private val tenantService: TenantService,
      private val mailService: MailService,
      private val mailBodyResolver: MailBodyResolver,
      private val mailProvider: MandateMailProvider,
  ) {
      companion object {
          const val SUBJECT_CUSTOMER = "Renouvellement automatique arrêté pour votre contrat"
          const val SUBJECT_AGENT = "{{tenant_name}}: Renouvellement automatique arrêté par votre client"
      }

      fun sendToCustomer(contract: ContractEntity, contractParty: ContractPartyEntity) {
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
          mailService.send(
              Email(
                  sender = agent?.let { AgentMailContext.from(it) },
                  recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                  subject = SUBJECT_CUSTOMER + (mail?.subjectSuffix ?: ""),
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/stop_customer.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to contractParty.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "valid_until" to contract.validUntil?.let { formatter.date(it) },
                          "contract_url" to contractUrl,
                      ) + agentContext,
                  ),
              )
          )
      }

      fun sendToAgent(
          contract: ContractEntity,
          agentParty: ContractPartyEntity,
          customerParty: ContractPartyEntity,
          mandateId: Long,
      ) {
          val tenant = tenantService.findById(contract.tenantId!!)
          val mail = mailProvider.of(contract.id)
          val formatter = TenantFormatter(tenant)
          val mandateUrl = tenant.partnerCentralUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
              ?.let { url -> "$url/mandates/$mandateId#terms-title" }
          val subject = SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name) + (mail?.subjectSuffix ?: "")
          mailService.send(
              Email(
                  sender = null,
                  recipient = Receipient(email = agentParty.legalEmail, displayName = agentParty.legalName),
                  subject = subject,
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/stop_agent.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to agentParty.legalName,
                          "customer_name" to customerParty.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "valid_until" to contract.validUntil?.let { formatter.date(it) },
                          "mandate_url" to mandateUrl,
                      ),
                  ),
              )
          )
      }
  }
  ```

  Create `server/main/resources/mail/contract/stop_customer.mjml`:

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Renouvellement automatique arrêté pour votre contrat</mj-preview>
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
                      {{#agent_full_name}}
                      <mj-text>
                          Votre agent, <strong>{{agent_full_name}}</strong>, a arrêté le renouvellement automatique de
                          votre <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong>.
                      </mj-text>
                      {{/agent_full_name}}
                      {{^agent_full_name}}
                      <mj-text>
                          Le renouvellement automatique de votre <strong>{{contract_type}}</strong> n°
                          <strong>{{contract_number}}</strong> a été arrêté.
                      </mj-text>
                      {{/agent_full_name}}
                      <mj-text font-weight="bold">
                          Le contrat prendra fin le {{valid_until}} et ne sera pas renouvelé.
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

  Create `server/main/resources/mail/contract/stop_agent.mjml`:

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Renouvellement automatique arrêté par votre client</mj-preview>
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
                          Votre client <strong>{{customer_name}}</strong> a arrêté le renouvellement automatique du
                          <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong>.
                      </mj-text>
                      <mj-text font-weight="bold">
                          Le contrat prendra fin le {{valid_until}} et ne sera pas renouvelé.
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

  Create `ContractStopMailetTest.kt` (mocks as in #890's `ContractRenewalMailetTest`; tenant
  `eSignaturePortalUrl = "https://sign.ndopify.com"`, `partnerCentralUrl = "https://app.ndopify.com"`) and assert:
  the customer copy's path `/mail/contract/stop_customer.mjml`, recipient `ray@example.com`, subject
  `Renouvellement automatique arrêté pour votre contrat · mandat 7`, agent sender display name, context (`contract_type`,
  `contract_number`, `valid_until`, `agent_full_name`, `contract_url = "https://sign.ndopify.com/contracts/cp-1"`); no
  mandate → subject without suffix, null sender, no agent keys; the agent copy's path `/mail/contract/stop_agent.mjml`,
  recipient the agent party, platform sender (null), subject
  `Ndopify: Renouvellement automatique arrêté par votre client · mandat 7`, context (`customer_name`, `contract_type`,
  `contract_number`, `valid_until`, `mandate_url = "https://app.ndopify.com/mandates/7#terms-title"`); a tenant without
  `partnerCentralUrl` → null `mandate_url` (the no-mandate case is `ContractServiceTest`'s: no agent copy at all).
  Create `ContractStopTemplateTest.kt` rendering both real templates with `MailBodyResolver` and
  asserting the *Exact approved copy*: the customer agent-voice copy (`Votre agent, Kim Possible, a arrêté le
  renouvellement automatique de votre Mandat de recherche n° MNDT-2026-000001.`, the end-date sentence, the `Gérer mon
  contrat` button with no tenant logo, the WhatsApp reply), the platform branch without agent keys (`Le renouvellement
  automatique de votre … a été arrêté.`, tenant logo, `Cordialement, L'équipe Ndopify`), and the agent copy (`Votre
  client Ray Sponsible a arrêté le renouvellement automatique du Mandat de recherche n° MNDT-2026-000001.`, the
  end-date sentence, the `Voir le mandat` button; no button without `mandate_url`).

- [ ] **Step 6: Endpoint and integration tests.** Create `StopContractRenewalEndpoint.sql` under
  `server/test/resources/db/test/contract/`:

  ```sql
  INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
      (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM');

  INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
      (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

  -- 11 is the mandate's agent (party 200), 12 the customer (party 100), 13 another agent (party 300),
  -- 14 a party on no contract (party 400)
  INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
      (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
      (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
      (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
      (400, 1, 'other@example.com', 'Other', 'Party');

  INSERT INTO T_USER (id, email, deleted, created_at) VALUES
      (11, 'kim.possible@gmail.com', false, '2024-05-20 00:00:00'),
      (12, 'ray.sponsible@gmail.com', false, '2024-05-20 00:00:00'),
      (13, 'john.doe@gmail.com', false, '2024-05-20 00:00:00'),
      (14, 'other@example.com', false, '2024-05-20 00:00:00');

  INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
      (11, 1, 11, 200, false),
      (12, 1, 12, 100, false),
      (13, 1, 13, 300, false),
      (14, 1, 14, 400, false);

  INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
      (10, 1, 100);

  INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
      (20, 1, 200, 2370201),
      (30, 1, 300, 2370201);

  -- c-1: signed, auto-renewal on, end date in the future, mandate APPROVED (stoppable)
  -- c-2: signed, auto-renewal on, end date past   c-3: signed, auto-renewal off
  -- c-4: PENDING_SIGNATURE, auto-renewal on       c-5: CANCELLED, auto-renewal on
  -- c-6: signed, auto-renewal on, mandate CLOSED  c-7: signed, auto-renewal on, mandate CANCELLED
  -- Every contract is the APPROVED mandate of agent 20 (user 11's party 200), so the PARTNER_CENTRAL caller passes the
  -- access check on c-1..c-5 and the 409 refusals come from the stop rules, not from CONTRACT_ACCESS_DENIED.
  INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, content_url, content_hash, signed_content_url, duration_months, auto_renewal, valid_from, valid_until, created_at, signed_at) VALUES
      ('c-1', 1, 'MNDT-2026-000001', 'SEARCH', 'SIGNED', 'https://cdn.ndopify.com/contracts/c-1.html', '1111111111111111111111111111111111111111111111111111111111111111', 'https://cdn.ndopify.com/contracts/c-1.pdf', 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
      ('c-2', 1, 'MNDT-2026-000002', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2020-01-01 00:00:00', '2020-06-01 00:00:00', '2020-01-01 00:00:00', '2020-01-01 00:00:00'),
      ('c-3', 1, 'MNDT-2026-000003', 'SEARCH', 'SIGNED', null, null, null, 6, false, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
      ('c-4', 1, 'MNDT-2026-000004', 'SEARCH', 'PENDING_SIGNATURE', null, null, null, 6, true, null, null, '2026-09-01 00:00:00', null),
      ('c-5', 1, 'MNDT-2026-000005', 'SEARCH', 'CANCELLED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
      ('c-6', 1, 'MNDT-2026-000006', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
      ('c-7', 1, 'MNDT-2026-000007', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00');

  INSERT INTO T_CONTRACT_PARTY(id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed) VALUES
      ('cp-1', 1, 'c-1', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
      ('cp-2', 1, 'c-1', 200, 'AGENT', 'Kim Possible', 'kim.possible@gmail.com', false, false),
      ('cp-3', 1, 'c-2', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
      ('cp-4', 1, 'c-3', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
      ('cp-5', 1, 'c-4', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, false),
      ('cp-6', 1, 'c-5', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
      ('cp-7', 1, 'c-6', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
      ('cp-8', 1, 'c-7', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true);

  INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
      (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
      (2, 1, 10, 20, 'c-2', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
      (3, 1, 10, 20, 'c-3', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
      (4, 1, 10, 20, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
      (5, 1, 10, 20, 'c-5', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
      (6, 1, 10, 20, 'c-6', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-12-01 00:00:00'),
      (7, 1, 10, 20, 'c-7', 'CANCELLED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-12-01 00:00:00');
  ```

  Create `StopContractRenewalEndpointTest` extending `AuthorizationAwareEndpointIntegrationTest`,
  `@Sql(value = ["/db/test/clean.sql", "/db/test/contract/StopContractRenewalEndpoint.sql"])`, with
  `@Autowired lateinit var dao: ContractRepository`, `private var app = ApplicationCode.ADMIN_CONSOLE`,
  `override val application: String get() = app`. Tests (each test starts from the fixture):
  - `AC1 - the mandate's agent stops the next renewal`: `app = PARTNER_CENTRAL`, user 11 (party 200); POST
    `/v1/contracts/c-1/stop-renewal` (null body) → 200; `dao.findById("c-1").get()` has `autoRenewal` false, the same
    `validUntil`, `validFrom`, `contentUrl` and `signedContentUrl` as the fixture values.
  - `AC2 - a signing party stops the next renewal from e-signature`: `app = E_SIGNATURE`, user 12 (party 100); POST
    `/v1/contracts/c-1/stop-renewal` → 200; `autoRenewal` false, `validUntil` unchanged.
  - `AC3 - another agent, another party and an admin cannot stop`: `app = PARTNER_CENTRAL`, user 13 (agent 30) → denied;
    `app = E_SIGNATURE`, user 14 (party on no contract) → denied; `app = E_SIGNATURE`, user 11 (the agent party, not a
    signing party) → denied; `asAdmin { rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java) }`
    → denied; anonymous → `assertUnauthorized`. Use `assertDenied(rest.postForEntity(url, null, ErrorResponse::class.java))`
    as in `ContractAccessEndpointTest`. Each leaves `auto_renewal` true.
  - `AC3 - a stop that cannot apply is refused and changes nothing`: user 11 (`PARTNER_CENTRAL`) POSTs each of `c-2`
    (end date past), `c-3` (off), `c-4` (not signed), `c-5` (cancelled), `c-6` (closed mandate), `c-7` (cancelled
    mandate) → `409` with `error.code == ErrorCode.CONTRACT_NOT_RENEWABLE`; the rows are unchanged (`c-2`, `c-6`, `c-7`
    still `auto_renewal = true`; `c-3` false).
  - `AC3 - an unknown contract is not found`: POST `/v1/contracts/c-99/stop-renewal` → 404 `CONTRACT_NOT_FOUND`.

  Add to `ContractEventListenerTest` (`onRenewalStopped`):
  `AC4 - renewal stopped - the other side is e-mailed, in its tenant` (`doAnswer { tenantId = TenantContext.get(); 1 }
  .whenever(service).sendRenewalStoppedEmails("c-1", "cp-1")`; `listener.onRenewalStopped(ContractRenewalStoppedEvent("c-1",
  7L, "cp-1"))` → verify the call, `tenantId == 7L`, `assertThreadCleaned()`) and `AC4 - renewal stopped - a failure is
  only logged`.

- [ ] **Step 7: Verify the server.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ContractServiceTest,StopContractRenewalEndpointTest,ContractAccessEndpointTest,ContractEventListenerTest,ContractStopMailetTest,ContractStopTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (MySQL up; red → green). Commit `feat(server): stop a contract's next renewal and e-mail the other side` (`Refs #891`).

---

### Task 2: Server renewal reminder job and reminder e-mails (AC5, AC6)

**Files:**
- Create: `server/main/resources/db/migration/common/V<n>_0__contract-renewal-reminder.sql`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/dao/ContractRepository.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractRenewalReminderEvent.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/event/ContractEventListener.kt`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- Create: `server/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractReminderMailet.kt`
- Create: `server/main/resources/mail/contract/reminder_customer.mjml`, `reminder_agent.mjml`
- Modify: `server/main/kotlin/com/wutsi/ndopify/contract/server/job/ContractJobs.kt`
- Modify: `server/main/resources/application.yml`
- Modify: `server/test/resources/application-qa.yml`
- Test: `ContractServiceTest.kt`, `RemindContractsJobTest.kt` + `RemindContractsJob.sql`, `ContractJobsTest.kt`,
  `ContractEventListenerTest.kt`, `ContractReminderMailetTest.kt`, `ContractReminderTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `ContractRenewalStoppedEvent` pattern and `ContractStopMailet`; #890's `ContractService.findRenewals`,
  `MandateStatusProvider.isEnded`/`mandateId`, `ContractRenewalEntity`, `ContractRenewalMailet` patterns;
  `MandateMailProvider.of`, `ContractMailLabels.type`, `AgentMailContext`.
- Produces: `ContractEntity.renewalReminderFor: Date?`; `ContractRepository.findIdsToRemind(signed, now, horizon, page)`;
  `ContractService.remindDue(): Int`, `sendRenewalReminderEmails(contractId, validUntil): Int`, `REMINDER_DAYS`;
  `ContractRenewalReminderEvent(contractId, tenantId, validUntil)`; `ContractJobs.remind()`;
  `ContractReminderMailet.sendToCustomer(contract, contractParty)` and
  `sendToAgent(contract, agentParty, customerParty, mandateId: Long)`.

- [ ] **Step 1: Failing tests first (service unit).** In `ContractServiceTest` add
  `reminderMailet = mock<ContractReminderMailet>()` next to `stopMailet` and pass `reminderMailet = reminderMailet` to
  `ContractService`. Add a helper for the reminder cases (using #890's `now = 2026-12-24T00:00:00Z`):

  ```kotlin
  private fun signedFrom(validFrom: String, validUntil: String) = ContractEntity(
      id = "c-1",
      status = ContractStatus.SIGNED,
      durationMonths = 6,
      autoRenewal = true,
      validFrom = Date.from(Instant.parse(validFrom)),
      validUntil = Date.from(Instant.parse(validUntil)),
  )

  @Test
  fun `AC5 - a reminder is due 30 days before the end date, once per term`() {
      runsCallbacks()
      val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
      doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
      doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")
      doReturn(emptyList<ContractRenewalEntity>()).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
      doReturn(contract).whenever(dao).save(any())

      assertEquals(1, service.remindDue())

      verify(dao).save(contract.copy(renewalReminderFor = contract.validUntil))
      val event = argumentCaptor<Any>()
      verify(eventPublisher).publishEvent(event.capture())
      val reminder = event.firstValue as ContractRenewalReminderEvent
      assertEquals("c-1", reminder.contractId)
      assertEquals(1L, reminder.tenantId)
      assertEquals(contract.validUntil, reminder.validUntil)

      doReturn(contract.copy(renewalReminderFor = contract.validUntil)).whenever(dao).findByIdForUpdate("c-1")
      assertEquals(0, service.remindDue())
  }

  @Test
  fun `AC5 - no reminder before the threshold`() {
      runsCallbacks()
      val contract = signedFrom("2026-08-15T00:00:00Z", "2027-02-15T00:00:00Z")
      doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
      doReturn(contract).whenever(dao).findByIdForUpdate("c-1")

      assertEquals(0, service.remindDue())

      verify(dao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }

  @Test
  fun `AC5 - a term shorter than 30 days reminds at the term start`() {
      runsCallbacks()
      val contract = signedFrom("2026-06-20T00:00:00Z", "2027-01-17T00:00:00Z")
      doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
      doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
      doReturn(false).whenever(mandateStatus).isEnded("c-1")
      doReturn(
          listOf(
              ContractRenewalEntity(
                  contractId = "c-1",
                  renewedAt = Date.from(Instant.parse("2026-12-20T00:00:00Z")),
                  validUntil = Date.from(Instant.parse("2027-01-17T00:00:00Z")),
              ),
          ),
      ).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
      doReturn(contract).whenever(dao).save(any())

      assertEquals(1, service.remindDue()) // Term started 2026-12-20, 28 days: due at the term start

      // A 28-day term that only starts later today: not due until its term start
      val later = signedFrom("2026-06-20T00:00:00Z", "2027-01-21T00:00:00Z")
      doReturn(later).whenever(dao).findByIdForUpdate("c-1")
      doReturn(
          listOf(
              ContractRenewalEntity(
                  contractId = "c-1",
                  renewedAt = Date.from(Instant.parse("2026-12-24T12:00:00Z")),
                  validUntil = Date.from(Instant.parse("2027-01-21T00:00:00Z")),
              ),
          ),
      ).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
      assertEquals(0, service.remindDue())
  }

  @Test
  fun `AC5 - a stopped, ended, cancelled or past contract gets no reminder`() {
      runsCallbacks()
      doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
      val future = "2027-01-15T00:00:00Z"
      val skipped = listOf(
          signedFrom("2026-06-24T00:00:00Z", future).copy(autoRenewal = false),
          signedFrom("2026-06-24T00:00:00Z", future).copy(status = ContractStatus.CANCELLED),
          signedFrom("2026-06-24T00:00:00Z", "2026-12-20T00:00:00Z"),
      )
      for (contract in skipped) {
          doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
          assertEquals(0, service.remindDue())
      }
      val ended = signedFrom("2026-06-24T00:00:00Z", future)
      doReturn(ended).whenever(dao).findByIdForUpdate("c-1")
      doReturn(true).whenever(mandateStatus).isEnded("c-1")
      assertEquals(0, service.remindDue())

      verify(dao, never()).save(any())
      verify(eventPublisher, never()).publishEvent(any<Any>())
  }
  ```

  Add the e-mail tests:

  ```kotlin
  @Test
  fun `AC5 - the reminder e-mails the customer and the agent once per party`() {
      val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
      val first = ContractPartyEntity(id = "cp-1", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "a@example.com")
      val same = ContractPartyEntity(id = "cp-2", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "A@example.com")
      val agent = ContractPartyEntity(id = "cp-3", contract = contract, role = ContractPartyRole.AGENT,
          signatureRequired = false, legalEmail = "kim@example.com")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      doReturn(listOf(first, same, agent)).whenever(partyDao).findByContract(contract)
      doReturn(7L).whenever(mandateStatus).mandateId("c-1")

      assertEquals(2, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))

      verify(reminderMailet).sendToCustomer(contract, first)
      verify(reminderMailet, never()).sendToCustomer(contract, same)
      verify(reminderMailet).sendToAgent(contract, agent, first, 7L)
  }

  @Test
  fun `AC5 - a contract stopped, renewed or cancelled since the reminder sends nothing`() {
      val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      // The end date moved since the reminder committed (a renewal ran meanwhile)
      assertEquals(0, service.sendRenewalReminderEmails("c-1", Date.from(Instant.parse("2027-02-15T00:00:00Z"))))
      // The contract was stopped since the reminder committed
      doReturn(Optional.of(contract.copy(autoRenewal = false))).whenever(dao).findById("c-1")
      assertEquals(0, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))
      verify(reminderMailet, never()).sendToCustomer(any(), any())
      verify(reminderMailet, never()).sendToAgent(any(), any(), any(), any())
  }

  @Test
  fun `AC5 - a lease agreement without a mandate sends no agent copy`() {
      val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
      val customer = ContractPartyEntity(id = "cp-1", contract = contract, signatureRequired = true, signed = true,
          legalEmail = "a@example.com")
      val agent = ContractPartyEntity(id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
          signatureRequired = false, legalEmail = "kim@example.com")
      doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
      doReturn(listOf(customer, agent)).whenever(partyDao).findByContract(contract)
      doReturn(null).whenever(mandateStatus).mandateId("c-1")

      assertEquals(1, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))

      verify(reminderMailet).sendToCustomer(contract, customer)
      verify(reminderMailet, never()).sendToAgent(any(), any(), any(), any())
  }
  ```

- [ ] **Step 2: Entity, migration and repository.** Create the migration at the next free
  `V<n>_0__contract-renewal-reminder.sql`: `V62_0` on `main` (`V60_0` is #889's auto-renewal column and `V61_0` is
  #890's `T_CONTRACT_RENEWAL`); take the next free one if another story lands first, and never edit an applied one:

  ```sql
  ALTER TABLE T_CONTRACT
      ADD COLUMN renewal_reminder_for DATETIME NULL;
  ```

  In `ContractEntity.kt`, after #889's `autoRenewal`:

  ```kotlin
      // The end date a renewal reminder was last sent for; the reminder job sends one per term (PRD-007)
      val renewalReminderFor: Date? = null,
  ```

  In `ContractRepository` add:

  ```kotlin
      // The signed contracts with auto-renewal on whose current end date is within the reminder horizon and not
      // reminded yet, nearest end date first (PRD-007)
      @Query(
          """
          SELECT c.id FROM ContractEntity c
          WHERE c.status = :signed AND c.autoRenewal = true
            AND c.validUntil IS NOT NULL AND c.validUntil > :now AND c.validUntil <= :horizon
            AND (c.renewalReminderFor IS NULL OR c.renewalReminderFor <> c.validUntil)
          ORDER BY c.validUntil, c.id
          """
      )
      fun findIdsToRemind(signed: ContractStatus, now: Date, horizon: Date, page: Pageable): List<String>
  ```

- [ ] **Step 3: Service reminder, event and listener.** Create `ContractRenewalReminderEvent.kt`:

  ```kotlin
  package com.wutsi.ndopify.contract.server.event

  import java.util.Date

  /**
   * Published by `ContractService.remind`, inside its transaction, once the reminder for [validUntil] (the contract's
   * current end date) is due and marked sent: listeners reload the contract and e-mail its customer and the agent.
   */
  data class ContractRenewalReminderEvent(
      val contractId: String,
      val tenantId: Long,
      val validUntil: Date,
  )
  ```

  In `ContractService`: add `const val REMINDER_DAYS = 30L` and
  `private const val REMINDER_HORIZON_MILLIS = 31L * 24 * 60 * 60 * 1000` to the companion; add
  `private val reminderMailet: ContractReminderMailet` after `stopMailet`; add:

  ```kotlin
      /**
       * Reminds the customer and the agent of the contracts with auto-renewal on whose next end date has a reminder due
       * — [REMINDER_DAYS] before the end date, or at the term's start when the term is shorter — and none was sent for
       * that end date yet. Each contract in its own transaction under the lock, publishing a
       * [ContractRenewalReminderEvent] once the end date is marked reminded. Returns how many contracts were reminded.
       */
      fun remindDue(): Int {
          val now = Date(clock.millis())
          val ids = dao.findIdsToRemind(
              signed = ContractStatus.SIGNED,
              now = now,
              horizon = Date(now.time + REMINDER_HORIZON_MILLIS),
              page = PageRequest.of(0, BATCH_SIZE),
          )
          return ids.count { id ->
              try {
                  tx.execute { remind(id) } == true
              } catch (ex: Exception) {
                  LOGGER.warn("Contract#$id - Unable to remind", ex)
                  false
              }
          }
      }

      /**
       * Reminds one contract's customer and agent for its current end date, locked like a signature. False when nothing
       * was sent: not signed, auto-renewal off, no end date or past it, mandate ended, already reminded for that end
       * date, or not due yet. Marks the end date reminded before publishing the event.
       */
      private fun remind(id: String): Boolean {
          val contract = dao.findByIdForUpdate(id) ?: return false
          val now = Date(clock.millis())
          if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal) {
              return false
          }
          val end = contract.validUntil ?: return false
          if (!end.after(now) || contract.renewalReminderFor == end || mandateStatus.isEnded(id)) {
              return false
          }

          val zone = ZoneId.of(tenantService.findById(TenantContext.get()!!).timeZone)
          val termStart = findRenewals(contract).lastOrNull()?.renewedAt ?: contract.validFrom ?: end
          val thirtyBefore = Date.from(end.toInstant().atZone(zone).minusDays(REMINDER_DAYS).toInstant())
          val due = if (termStart.after(thirtyBefore)) termStart else thirtyBefore
          if (now.before(due)) {
              return false
          }

          dao.save(contract.copy(renewalReminderFor = end))
          eventPublisher.publishEvent(
              ContractRenewalReminderEvent(
                  contractId = id,
                  tenantId = TenantContext.get()!!,
                  validUntil = end,
              )
          )
          return true
      }

      /**
       * E-mails the customer and the agent the reminder due for [validUntil]: one copy per distinct signing-party
       * address and one to the contract's non-signing Agent party when the contract has a mandate. Returns 0 without
       * sending when the contract stopped, was cancelled or renewed since the reminder committed. One party's failure
       * is logged and doesn't stop the others. Called by `ContractEventListener` with `TenantContext` set.
       */
      @Transactional
      fun sendRenewalReminderEmails(contractId: String, validUntil: Date): Int {
          val contract = findById(contractId)
          if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal || contract.validUntil != validUntil) {
              return 0 // Stopped, cancelled or renewed since the reminder committed
          }
          val parties = partyDao.findByContract(contract)
          val mandateId = mandateStatus.mandateId(contractId)
          val customerParty = parties.find { party -> party.signatureRequired && party.signed }
          var sent = 0
          parties.filter { party -> party.signatureRequired && party.signed }
              .distinctBy { party -> party.legalEmail.lowercase() }
              .forEach { party ->
                  try {
                      reminderMailet.sendToCustomer(contract, party)
                      sent++
                  } catch (ex: Exception) {
                      LOGGER.warn("Contract#$contractId - Unable to send the reminder e-mail to party#${party.id}", ex)
                  }
              }
          val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
          if (agentParty != null && mandateId != null) {
              try {
                  reminderMailet.sendToAgent(contract, agentParty, customerParty, mandateId)
                  sent++
              } catch (ex: Exception) {
                  LOGGER.warn("Contract#$contractId - Unable to send the reminder e-mail to party#${agentParty.id}", ex)
              }
          }
          return sent
      }
  ```

  Add the imports for `ContractRenewalReminderEvent` and `ContractReminderMailet`. In `ContractEventListener` add
  `onRenewalReminder` mirroring Task 1's `onRenewalStopped` (same thread handling; calls
  `service.sendRenewalReminderEmails(event.contractId, event.validUntil)`; logs `event`, `tenant_id`, `contract_id`,
  `email_count`, `success`).

- [ ] **Step 4: Job, config, mailet and templates.** In `ContractJobs` add:

  ```kotlin
      /** Reminds the customer and the agent of the contracts with auto-renewal on whose next end date is coming. */
      @Scheduled(cron = "\${ndopify.contract.reminder.cron}")
      fun remind() {
          forEachTenant("remind") { service.remindDue() }
      }
  ```

  In `application.yml`, under `ndopify.contract`, after #890's `renew:` block:

  ```yaml
          reminder:
              cron: "0 */15 * * * ?"         # Every 15 minutes: signed contracts with auto-renewal due for a reminder
  ```

  In `modules/ndopify-server/src/test/resources/application-qa.yml` under `contract:`, next to `renew:` and `expire:`,
  add so the scheduler never runs the reminder mid-suite (tests call `ContractJobs`):

  ```yaml
          reminder:
              cron: "-" # Never on its own: tests call ContractJobs
  ```

  Create `ContractReminderMailet.kt`:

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

  /**
   * E-mails the reminder due before a contract's end date (PRD-007): the customer copy goes to a signing party, in the
   * mandate agent's voice with a contract-page link; the agent copy goes to the mandate's agent party with the mandate's
   * terms link. A contract with no mandate has no agent copy and no mandate suffix.
   */
  @Service
  class ContractReminderMailet(
      private val tenantService: TenantService,
      private val mailService: MailService,
      private val mailBodyResolver: MailBodyResolver,
      private val mailProvider: MandateMailProvider,
  ) {
      companion object {
          const val SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} arrive à échéance le {{valid_until}}"
          const val SUBJECT_AGENT =
              "{{tenant_name}}: Renouvellement automatique du contrat {{contract_number}} le {{valid_until}}"
      }

      fun sendToCustomer(contract: ContractEntity, contractParty: ContractPartyEntity) {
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
          val validUntil = contract.validUntil?.let { formatter.date(it) }
          val subject = SUBJECT_CUSTOMER
              .replace("{{contract_number}}", contract.number)
              .replace("{{valid_until}}", validUntil ?: "") + (mail?.subjectSuffix ?: "")
          mailService.send(
              Email(
                  sender = agent?.let { AgentMailContext.from(it) },
                  recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                  subject = subject,
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/reminder_customer.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to contractParty.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "valid_until" to validUntil,
                          "duration" to "${contract.durationMonths} mois",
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
          mandateId: Long,
      ) {
          val tenant = tenantService.findById(contract.tenantId!!)
          val mail = mailProvider.of(contract.id)
          val formatter = TenantFormatter(tenant)
          val validUntil = contract.validUntil?.let { formatter.date(it) }
          val mandateUrl = tenant.partnerCentralUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
              ?.let { url -> "$url/mandates/$mandateId#terms-title" }
          val subject = SUBJECT_AGENT
              .replace("{{tenant_name}}", tenant.name)
              .replace("{{contract_number}}", contract.number)
              .replace("{{valid_until}}", validUntil ?: "") + (mail?.subjectSuffix ?: "")
          mailService.send(
              Email(
                  sender = null,
                  recipient = Receipient(email = agentParty.legalEmail, displayName = agentParty.legalName),
                  subject = subject,
                  body = mailBodyResolver.resolve(
                      path = "/mail/contract/reminder_agent.mjml",
                      context = mapOf(
                          "tenant_logo_url" to tenant.logoUrl,
                          "tenant_name" to tenant.name,
                          "recipient_name" to agentParty.legalName,
                          "customer_name" to customerParty?.legalName,
                          "contract_type" to ContractMailLabels.type(contract.type),
                          "contract_number" to contract.number,
                          "valid_until" to validUntil,
                          "duration" to "${contract.durationMonths} mois",
                          "mandate_url" to mandateUrl,
                      ),
                  ),
              )
          )
      }
  }
  ```

  Create `server/main/resources/mail/contract/reminder_customer.mjml`:

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Votre contrat {{contract_number}} arrive à échéance le {{valid_until}}</mj-preview>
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
                          Votre <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong> arrive à
                          échéance le <strong>{{valid_until}}</strong>.
                      </mj-text>
                      <mj-text font-weight="bold">
                          Il sera renouvelé automatiquement pour {{duration}}, sauf si vous arrêtez le renouvellement
                          avant cette date.
                      </mj-text>
                      <mj-text>
                          Pour arrêter le renouvellement, ouvrez votre contrat avec le bouton ci-dessous, connectez-vous
                          avec cette adresse e-mail, puis cliquez sur Arrêter le renouvellement.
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

  Create `server/main/resources/mail/contract/reminder_agent.mjml`:

  ```html
  <mjml>
      <mj-head>
          {{> mail/fragments/styles.mjml}}
          <mj-preview>Renouvellement automatique du contrat {{contract_number}} le {{valid_until}}</mj-preview>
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
                          votre client <strong>{{customer_name}}</strong>{{/customer_name}} arrive à échéance le
                          <strong>{{valid_until}}</strong>.
                      </mj-text>
                      <mj-text font-weight="bold">
                          Il sera renouvelé automatiquement pour {{duration}}, sauf si vous arrêtez le renouvellement
                          avant cette date.
                      </mj-text>
                      <mj-text>
                          Pour arrêter le renouvellement, ouvrez le mandat avec le bouton ci-dessous, puis cliquez sur
                          Arrêter le renouvellement.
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

  Create `ContractReminderMailetTest.kt` and `ContractReminderTemplateTest.kt` (as #890's renewal pair) asserting:
  customer subject `Votre contrat MNDT-2026-000302 arrive à échéance le 28/03/2027 · mandat 7`, agent sender voice,
  path `/mail/contract/reminder_customer.mjml`, the tenant's formatted date, `duration` (`6 mois`),
  `contract_url = "https://sign.ndopify.com/contracts/cp-1"`; agent subject
  `Ndopify: Renouvellement automatique du contrat MNDT-2026-000302 le 28/03/2027 · mandat 7`, platform sender, path
  `/mail/contract/reminder_agent.mjml`, `customer_name`, `mandate_url = "https://app.ndopify.com/mandates/302#terms-title"`;
  the customer copy without a mandate keeps the platform subject, null sender and no agent keys, and a tenant without
  portal URLs has null `contract_url`/`mandate_url` (no button) — as #890's merged `ContractRenewalMailetTest`; the
  no-mandate agent copy is `ContractServiceTest`'s. The template tests assert the approved copy in
  *Global Constraints*: `Votre Mandat de recherche n° MNDT-2026-000001 arrive à échéance le 28/03/2027.`, `Il sera
  renouvelé automatiquement pour 6 mois, sauf si vous arrêtez le renouvellement avant cette date.`, the customer stop
  paragraph with *votre contrat*, the *Gérer mon contrat* button and agent voice (no tenant logo, agent footer) or
  platform voice; the agent paragraph naming *de votre client Ray Sponsible*, the *le mandat* stop paragraph and the
  *Voir le mandat* button.

- [ ] **Step 5: Job integration tests and remaining unit tests.** Create `RemindContractsJob.sql`:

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

  -- To remind: c-1 (end in 20 days, 6-month term), c-7 (tenant 2, end in 20 days),
  --   c-8 (end in 23 days, 28-day term from 5 days ago: reminder at the term start)
  -- To skip: c-2 (end in 45 days: not due), c-3 (end in 20 days, already reminded),
  --   c-4 (auto-renewal off), c-5 (mandate CLOSED), c-6 (mandate CANCELLED)
  INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, valid_from, valid_until, renewal_reminder_for, created_at, signed_at) VALUES
      ('c-1', 1, 'MNDT-2025-000001', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-2', 1, 'MNDT-2025-000002', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 5 MONTH, UTC_TIMESTAMP() + INTERVAL 45 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 MONTH),
      ('c-3', 1, 'MNDT-2025-000003', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, UTC_TIMESTAMP() + INTERVAL 20 DAY, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-4', 1, 'MNDT-2025-000004', 'SEARCH', 'SIGNED', 6, false, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-5', 1, 'MNDT-2025-000005', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-6', 1, 'MNDT-2025-000006', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-7', 2, 'MNDT-2025-000007', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
      ('c-8', 1, 'MNDT-2025-000008', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 5 DAY, UTC_TIMESTAMP() + INTERVAL 23 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 DAY);

  INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
      (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
      (4, 1, 10, 20, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
      (5, 1, 10, 20, 'c-5', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
      (6, 1, 10, 20, 'c-6', 'CANCELLED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
      (7, 2, 90, 90, 'c-7', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
      (8, 1, 10, 20, 'c-8', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 DAY, null);
  ```

  Create `RemindContractsJobTest` extending `BaseEndpointIntegrationTest`, `@RecordApplicationEvents`,
  `@Sql(value = ["/db/test/clean.sql", "/db/test/contract/RemindContractsJob.sql"])`: `jobs.remind()` emits one
  `ContractRenewalReminderEvent` for each of `c-1`, `c-7` and `c-8` (3 events) and none for the others;
  `renewal_reminder_for` equals each reminded contract's `valid_until` for `c-1`, `c-7`, `c-8` and stays null for
  `c-2`, `c-4`, `c-5`, `c-6`; a second `jobs.remind()` emits 0 events and leaves the rows unchanged. Read with
  `JdbcTemplate` (never the tenant-filtered repository).

  Add to `ContractJobsTest`: `remind - each active tenant, with its tenant set` and
  `remind - a failing tenant doesn't stop the others` (as the existing `expire` tests). Add to
  `ContractEventListenerTest`: `AC5 - renewal reminder - the parties are e-mailed, in its tenant` and
  `AC5 - renewal reminder - a failure is only logged` (as `onRenewalStopped`, with
  `service.sendRenewalReminderEmails("c-1", date)`).

- [ ] **Step 6: Verify the server.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ContractServiceTest,RemindContractsJobTest,ContractJobsTest,ContractEventListenerTest,ContractReminderMailetTest,ContractReminderTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (MySQL up; red → green). Commit `feat(server): remind the customer and the agent before each end date` (`Refs #891`).

---

### Task 3: Partner Central mandate page stop action (AC1, AC3)

**Files:**
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomes.kt`
- Modify: `npc/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdContractClient.kt`
- Modify: `npc/main/resources/templates/mandate.html`
- Modify: `npc/main/assets/css/home.css`
- Test: `MandateViewsTest.kt`, `MandateControllerTest.kt`, `MandateTemplateTest.kt`, `MandateOutcomesTest.kt`,
  `NdContractClientTest.kt`

**Interfaces:**
- Consumes: #890's `Contract.autoRenewal`, `renewalEnded`, `MandateView.renewalActive`, `renewalEnded`,
  `renewalHistory`, `validUntil`; Task 1's `POST /v1/contracts/{id}/stop-renewal`; `MandateRules.ACTIVE`;
  `MandateController.OUTCOME`.
- Produces: `MandateView.renewalStoppable: Boolean`; `MandateController.RENEWAL_STOPPED = "renewal-stopped"`,
  `RENEWAL_STOP_FAILED = "renewal-stop-failed"`, `POST /mandates/{id}/stop-renewal`; `NdContractClient.stopRenewal(id)`.

- [ ] **Step 1: Failing tests.** In `MandateViewsTest` add (using `date(...)`, `NOW = 2026-10-18` and the `view(...)`
  helper #890 extended; import `ContractRenewal`):

  ```kotlin
  @Test
  fun `AC1 - a signed auto-renewal contract before its end date is stoppable`() {
      val view = view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z")))
      assertTrue(view.renewalStoppable)
  }

  @Test
  fun `AC3 - an off, ended or past contract is not stoppable`() {
      assertFalse(view(APPROVED, CONTRACT.copy(autoRenewal = false, validUntil = date("2027-03-28T10:00:00Z"))).renewalStoppable)
      assertFalse(view(APPROVED, CONTRACT.copy(autoRenewal = true, renewalEnded = true, validUntil = date("2027-03-28T10:00:00Z"))).renewalStoppable)
      assertFalse(view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2026-10-01T10:00:00Z"))).renewalStoppable)
      assertFalse(view(APPROVED.copy(status = MandateStatus.CLOSED), CONTRACT.copy(autoRenewal = true, renewalEnded = true, validUntil = date("2027-03-28T10:00:00Z"))).renewalStoppable)
      assertFalse(view(MANDATE, contract = null).renewalStoppable)
  }
  ```

  In `MandateOutcomesTest` add:

  ```kotlin
  @Test
  fun `renewal stop outcomes have the approved wording and tones`() {
      assertEquals(
          "Le renouvellement automatique est arrêté.",
          MandateOutcomes.text(MandateController.RENEWAL_STOPPED, client, client.to, false),
      )
      assertEquals(
          "Le renouvellement n'a pas pu être modifié. Réessayez.",
          MandateOutcomes.text(MandateController.RENEWAL_STOP_FAILED, client, client.to, false),
      )
      assertEquals("success", MandateOutcomes.style(MandateController.RENEWAL_STOPPED))
      assertEquals("error", MandateOutcomes.style(MandateController.RENEWAL_STOP_FAILED))
  }
  ```

  In `MandateControllerTest` add (the `mvc` and `outcome(result)` helper are the existing ones; `CONTRACT.validUntil` is
  `2027-03-28` and `NOW` is `2026-10-18` in `MandateCardsTest`):

  ```kotlin
  @Test
  fun `AC1 - the agent's stop posts the contract and redirects with the result`() {
      doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
      doReturn(APPROVED).whenever(mandateClient).get(201)

      val result = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()

      assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
      assertEquals(MandateController.RENEWAL_STOPPED, outcome(result))
      verify(contractClient).stopRenewal("c-201")
  }

  @Test
  fun `AC3 - a refused stop redirects with the failure copy`() {
      doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
      doReturn(APPROVED).whenever(mandateClient).get(201)
      doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(contractClient).stopRenewal("c-201")

      val result = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()

      assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
      assertEquals(MandateController.RENEWAL_STOP_FAILED, outcome(result))
  }

  @Test
  fun `AC3 - a mandate without a contract or no longer active calls nothing`() {
      doReturn(APPROVED.copy(contractId = null)).whenever(mandateClient).get(201)
      assertEquals(MandateController.RENEWAL_STOP_FAILED, outcome(mvc.perform(post("/mandates/201/stop-renewal")).andReturn()))

      doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)
      val closed = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()
      assertEquals(MandateController.CHANGED, outcome(closed))
      verify(contractClient, never()).stopRenewal(any())
  }

  @Test
  fun `AC1 - stop=1 opens the confirmation only when the renewal can be stopped`() {
      doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
      doReturn(APPROVED).whenever(mandateClient).get(201)
      assertEquals(true, model(mvc.perform(get("/mandates/201?stop=1")).andReturn())["stopOpen"])

      doReturn(CONTRACT.copy(autoRenewal = false)).whenever(contractClient).get("c-201")
      assertEquals(false, model(mvc.perform(get("/mandates/201?stop=1")).andReturn())["stopOpen"])
  }
  ```

  In `MandateTemplateTest` add (using `render(APPROVED, "/mandates/201")` and `render(APPROVED, "/mandates/201?stop=1")`;
  read `render(mandate, url)` to see the existing helper):

  ```kotlin
  @Test
  fun `AC1 - a signed auto-renewal contract before its end date shows the stop action`() {
      doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")

      val page = render(APPROVED, "/mandates/201")

      val link = page.selectFirst("[data-renewal-stop-link]")!!
      assertEquals("/mandates/201?stop=1#stop-title", link.attr("href"))
      assertEquals("Arrêter le renouvellement", link.text())
      assertNull(page.selectFirst("[data-renewal-stop-form]"))
  }

  @Test
  fun `AC1 - stop=1 shows the confirmation naming the end date and the finality`() {
      doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")

      val page = render(APPROVED, "/mandates/201?stop=1")

      assertNull(page.selectFirst("[data-renewal-stop-link]"))
      val form = page.selectFirst("[data-renewal-stop-form]")!!
      assertEquals("/mandates/201/stop-renewal", form.attr("action"))
      assertEquals("post", form.attr("method"))
      val text = plain(form)
      val end = FORMATTER.date(date("2027-03-28T10:00:00Z"))
      assertTrue(
          text!!.contains(
              "Le renouvellement automatique sera arrêté. Le contrat prendra fin le $end et ne sera pas renouvelé. " +
                  "Cette décision ne peut pas être annulée.",
          ),
          text,
      )
      assertEquals("Annuler", form.selectFirst("[data-renewal-stop-cancel]")?.text())
      assertEquals("Arrêter le renouvellement", form.selectFirst("[data-renewal-stop-submit]")?.text())
  }

  @Test
  fun `AC3 - an off, closed or past contract shows no stop action`() {
      doReturn(CONTRACT.copy(autoRenewal = false)).whenever(contractClient).get("c-201")
      assertNull(render(APPROVED, "/mandates/201").selectFirst("[data-renewal-stop]"))
      assertNull(render(APPROVED, "/mandates/201?stop=1").selectFirst("[data-renewal-stop-form]"))

      doReturn(CONTRACT.copy(autoRenewal = true, renewalEnded = true)).whenever(contractClient).get("c-201")
      assertNull(render(APPROVED.copy(status = MandateStatus.CLOSED), "/mandates/201").selectFirst("[data-renewal-stop]"))
  }
  ```

  (Use the existing `plain(element)` helper of `MandateTemplateTest` for the copy; if its name differs, read the
  helper at the test's bottom and use the existing text normalizer.)

  In `NdContractClientTest` add:

  ```kotlin
  @Test
  fun stopRenewal() {
      server.expect(requestTo("http://localhost:8080/v1/contracts/abc/stop-renewal"))
          .andExpect(method(HttpMethod.POST))
          .andRespond(withSuccess())

      client.stopRenewal("abc")

      server.verify()
  }
  ```

- [ ] **Step 2: View, views and client.** In `MandateView`, after #890's `renewalHistory`:

  ```kotlin
      /** The contract's auto-renewal can still be stopped now: active and its end date is in the future (PRD-007). */
      val renewalStoppable: Boolean,
  ```

  In `MandateViews.of`, after #890's `renewalHistory` computation:

  ```kotlin
          val renewalStoppable = renewalActive && contract?.validUntil?.after(Date(now)) == true
  ```

  and pass `renewalStoppable = renewalStoppable` after `renewalHistory = renewalHistory` in the `MandateView(...)`
  constructor call. In `NdContractClient` add:

  ```kotlin
      /** Stops the contract's next renewal; ndopify-server checks the caller is its mandate's agent. */
      fun stopRenewal(id: String) {
          rest.post()
              .uri("/v1/contracts/{id}/stop-renewal", id)
              .retrieve()
              .toBodilessEntity()
      }
  ```

- [ ] **Step 3: Controller and outcomes.** In `MandateController` companion add:

  ```kotlin
        const val RENEWAL_STOPPED = "renewal-stopped"
        const val RENEWAL_STOP_FAILED = "renewal-stop-failed"
  ```

  In `@GetMapping("/{id}") fun show` add `@RequestParam(required = false) stop: String?` (next to `visit`), pass it to
  `render(..., stop = stop)`; add `stop: String? = null` to `render(...)` and, after `model.addAttribute("mandate", view)`:

  ```kotlin
          model.addAttribute("stopOpen", stop == "1" && view.renewalStoppable)
  ```

  Add the action:

  ```kotlin
      /** Stops the mandate's contract's next renewal; a refusal lands back on the page with the failure copy. */
      @PostMapping("/{id}/stop-renewal")
      fun stopRenewal(@PathVariable id: Long, redirect: RedirectAttributes): String {
          currentAgent.get() ?: throw SignInRequiredException()
          val mandate = current(id, redirect) { it.status in MandateRules.ACTIVE } ?: return back(id)
          val contractId = mandate.contractId
          val result = if (contractId == null) {
              RENEWAL_STOP_FAILED
          } else {
              try {
                  contractClient.stopRenewal(contractId)
                  RENEWAL_STOPPED
              } catch (ex: HttpClientErrorException) {
                  LOGGER.warn("Renewal of mandate $id not stopped: ${ex.statusCode}")
                  RENEWAL_STOP_FAILED
              } catch (ex: RestClientException) {
                  LOGGER.error("Renewal of mandate $id not stopped", ex)
                  RENEWAL_STOP_FAILED
              }
          }
          redirect.addFlashAttribute(OUTCOME, result)
          return back(id)
      }
  ```

  In `MandateOutcomes` add to `text`:

  ```kotlin
              MandateController.RENEWAL_STOPPED -> "Le renouvellement automatique est arrêté."
              MandateController.RENEWAL_STOP_FAILED -> "Le renouvellement n'a pas pu être modifié. Réessayez."
  ```

  and to `style`:

  ```kotlin
              MandateController.RENEWAL_STOP_FAILED -> "error"
  ```

- [ ] **Step 4: Template.** In `npc/main/resources/templates/mandate.html`, in the terms section right after the
  `</dl>` (after #890's *Historique des renouvellements* row) and before the `Valeurs par défaut` note, add:

  ```html
  <!--/* #891: the mandate's agent stops the next renewal, after a confirmation naming the end date (PRD-007). */-->
  <div class="stack" th:if="${m.renewalStoppable}" data-renewal-stop>
      <h3 id="stop-title">Arrêter le renouvellement</h3>
      <p th:if="${!stopOpen}">
          <a class="btn btn--danger" th:href="@{|/mandates/${m.id}?stop=1#stop-title|}"
             data-renewal-stop-link>Arrêter le renouvellement</a>
      </p>
      <form class="alert alert--warning" method="post" th:if="${stopOpen}"
            th:action="@{/mandates/{id}/stop-renewal(id=${m.id})}" data-renewal-stop-form>
          <svg th:replace="~{fragments/icon :: warning}"></svg>
          <div>
              <p>Le renouvellement automatique sera arrêté. Le contrat prendra fin le
                  <strong th:text="${m.validUntil}">28 mars 2027</strong> et ne sera pas renouvelé. Cette décision
                  ne peut pas être annulée.</p>
              <div class="form__actions">
                  <a class="btn btn--outline" th:href="@{|/mandates/${m.id}#stop-title|}"
                     data-renewal-stop-cancel>Annuler</a>
                  <button type="submit" class="btn btn--danger"
                          data-renewal-stop-submit>Arrêter le renouvellement</button>
              </div>
          </div>
      </form>
  </div>
  ```

  Update the template header comment's *Termes du contrat* paragraph to name the stop action and its confirmation. No
  script change: the block reuses `.stack`, `.alert`, `.form__actions`, `.btn--danger`, `.btn--outline`. In
  `npc/main/assets/css/home.css` append the approved prototype's page-level rules for the confirmation:

  ```css
  /* #891: the flash and the stop confirmation's long sentence (approved prototype renewal.css) */
  .alert[tabindex="-1"]:focus {
      outline: none;
  }

  [data-renewal-stop-form] > div > p {
      text-wrap: pretty;
  }
  ```

  No `BundledAssetsTest` change: the rules are plain CSS and its existing assertions are unaffected.

- [ ] **Step 5: Verify Partner Central.** Run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateControllerTest,MandateTemplateTest,MandateOutcomesTest,NdContractClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (red → green; run the module's full suite in Task 5, its page-scripts goal needs every template fixture). Commit
  `feat(npc): stop the next renewal from the mandate page` (`Refs #891`).

---

### Task 4: E-signature contract page stop action (AC2, AC3)

**Files:**
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractView.kt`
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractViews.kt`
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/ui/contract/ContractController.kt`
- Modify: `esignature/main/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdContractClient.kt`
- Modify: `esignature/main/resources/templates/contract.html`
- Modify: `esignature/main/resources/public/assets/css/esignature.css`
- Test: `ContractViewsTest.kt`, `ContractControllerTest.kt`, `ContractTemplateTest.kt`, `NdContractClientTest.kt`
  (the four created by #890)

**Interfaces:**
- Consumes: #890's `ContractView`, `ContractViews.build(contract)`, `ContractController` (`STEP_CODE`, `findContract`,
  `render`), `contract.html` (`STEP_CONTRACT`, its local `warning-icon`/`error-icon` fragments), `SignInSteps`,
  `Contract.autoRenewal`, `renewalEnded`, `validUntil`; Task 1's `POST /v1/contracts/{id}/stop-renewal`.
- Produces: `ContractView.stopAvailable: Boolean`, `ContractView.stop: String?`, `ContractView.STOP_CONFIRM`,
  `STOP_DONE`, `STOP_FAILED`; `ContractController`'s `?stop=` GET parameter and `POST /contracts/{contractPartyId}/stop-renewal`;
  `NdContractClient.stopRenewal(id)`.

- [ ] **Step 1: Failing tests.** Update every test that builds `ContractViews` — `ContractViewsTest` and
  `ContractControllerTest` both do — to pass a `Clock`: `ContractViews(tenantContext, Clock.fixed(SignFixtures.NOW,
  ZoneOffset.UTC))` in `ContractViewsTest` (import `java.time.Clock` and `java.time.ZoneOffset`; `SignFixtures.NOW` is
  2026-10-18, before the fixture's `2027-03-24` `validUntil`), and `ContractViews(tenantContext, clock)` in
  `ContractControllerTest`, which already holds `Clock.fixed(NOW, ZoneOffset.UTC)`. In `ContractViewsTest` add:

  ```kotlin
  @Test
  fun `AC2 - a signed auto-renewal contract before its end date can stop`() {
      val contract = SignFixtures.signed().copy(
          status = ContractStatus.SIGNED,
          signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
          validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
          autoRenewal = true,
      )
      val view = views.build(contract)

      assertTrue(view.stopAvailable)
      assertNull(view.stop)
  }

  @Test
  fun `AC3 - an off, ended or past contract cannot stop`() {
      val signed = SignFixtures.signed().copy(
          status = ContractStatus.SIGNED,
          signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
          validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
          autoRenewal = true,
      )
      assertFalse(views.build(signed.copy(autoRenewal = false)).stopAvailable)
      assertFalse(views.build(signed.copy(renewalEnded = true)).stopAvailable)
      assertFalse(views.build(signed.copy(validUntil = Date.from(Instant.parse("2026-10-01T10:00:00Z")))).stopAvailable)
  }

  @Test
  fun `AC2 - the stop step is normalized and an unknown one ignored`() {
      val contract = SignFixtures.signed().copy(
          status = ContractStatus.SIGNED,
          signedAt = Date.from(Instant.parse("2026-09-24T10:00:00Z")),
          validUntil = Date.from(Instant.parse("2027-03-24T10:00:00Z")),
          autoRenewal = false,
      )
      assertEquals("done", views.build(contract, ContractView.STOP_DONE).stop)
      assertEquals("failed", views.build(contract, ContractView.STOP_FAILED).stop)
      assertNull(views.build(contract, "whatever").stop)
  }
  ```

  In `ContractControllerTest` (#890's; it has `path = "/contracts/$CONTRACT_PARTY_ID"` with `CONTRACT_PARTY_ID =
  "cp-customer"`, the `signed` fixture (`CONTRACT` id `contract-1`, `SIGNED`, `validUntil` 2027-03-24, `autoRenewal =
  true`), the helpers `signIn()` (the signed-in party setup), `givenContract(contract)` (stubs the search → one
  `ContractSummary` and `get`), `view(result)` and `model(result)`, and `mvc`) add:

  ```kotlin
  @Test
  fun `AC2 - stop=1 opens the confirmation on the signed contract`() {
      signIn()
      givenContract(signed)

      val result = mvc.perform(get(path).param("stop", "1")).andReturn()

      assertEquals("contract", result.modelAndView?.viewName)
      assertEquals(ContractView.STOP_CONFIRM, view(result).stop)
  }

  @Test
  fun `AC2 - the customer's stop posts the contract and redirects with the result`() {
      signIn()
      givenContract(signed)

      val result = mvc.perform(post("$path/stop-renewal")).andReturn()

      assertEquals("redirect:$path?stop=done", result.modelAndView?.viewName)
      verify(contractClient).stopRenewal("contract-1")
  }

  @Test
  fun `AC3 - a refused stop renders the failure copy over the page`() {
      signIn()
      givenContract(signed)
      doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(contractClient).stopRenewal("contract-1")

      val result = mvc.perform(post("$path/stop-renewal")).andReturn()

      assertEquals("contract", result.modelAndView?.viewName)
      assertEquals(ContractView.STOP_FAILED, view(result).stop)
  }

  @Test
  fun `AC3 - a signed-out stop redirects to the intro and an unavailable contract calls nothing`() {
      val refused = mvc.perform(post("$path/stop-renewal")).andReturn()
      assertEquals("redirect:$path", refused.modelAndView?.viewName)

      signIn()
      doReturn(emptyList<ContractSummary>()).whenever(contractClient).search(any())
      val unavailable = mvc.perform(post("$path/stop-renewal")).andReturn()
      assertEquals("contract", unavailable.modelAndView?.viewName)
      assertEquals(ContractView.STEP_UNAVAILABLE, view(unavailable).step)
      verify(contractClient, never()).stopRenewal(any())
  }
  ```

  (The `signed` fixture and `givenContract`/`view` helpers already exist in #890's test; keep its 401 test passing.)

  In `ContractTemplateTest` (#890's: a `FakeController` renders `contract.html` with a `ContractView`, like
  `SignTemplateTest`'s `render(view)`) add a `signedView(stopAvailable, stop)` helper building a
  `ContractView(step = ContractView.STEP_CONTRACT, contractType = "Mandat de recherche", contractNumber =
  "MNDT-2026-000042", signedAt = "24 septembre 2026", renewalActive = stopAvailable, validUntil = "28 mars 2027",
  stopAvailable = stopAvailable, stop = stop)`; it has no text-normalizing helper, so add `private fun plain(element:
  Element?): String? = element?.text()?.replace('\u00a0', ' ')` with the `org.jsoup.nodes.Element` import. Add:

  ```kotlin
  @Test
  fun `AC2 - the stop action and its confirmation name the end date and finality`() {
      val page = render(signedView(stopAvailable = true, stop = null))
      val link = page.selectFirst("[data-stop-link]")!!
      assertEquals("/contracts/cp-1?stop=1#stop-title", link.attr("href"))
      assertEquals("Arrêter le renouvellement", link.text())
      assertNull(page.selectFirst("[data-stop-form]"))

      val confirming = render(signedView(stopAvailable = true, stop = ContractView.STOP_CONFIRM))
      assertNull(confirming.selectFirst("[data-stop-link]"))
      val form = confirming.selectFirst("[data-stop-form]")!!
      assertEquals("/contracts/cp-1/stop-renewal", form.attr("action"))
      assertEquals("post", form.attr("method"))
      val text = plain(form)
      assertTrue(
          text!!.contains(
              "Le renouvellement automatique sera arrêté. Le contrat prendra fin le 28 mars 2027 et ne sera pas " +
                  "renouvelé. Cette décision ne peut pas être annulée.",
          ),
          text,
      )
      assertEquals("Annuler", form.selectFirst("[data-stop-cancel]")?.text())
      assertEquals("Arrêter le renouvellement", form.selectFirst("[data-stop-submit]")?.text())
  }

  @Test
  fun `AC2 - stop=done shows the result and the state is Disabled`() {
      val page = render(signedView(stopAvailable = false, stop = ContractView.STOP_DONE).copy(renewalActive = false))

      assertEquals("Le renouvellement automatique est arrêté.", plain(page.selectFirst("[data-stop-flash]")))
      assertNull(page.selectFirst("[data-stop-section]"))
      assertEquals("Désactivé", page.selectFirst("[data-renewal-badge]")?.text())
  }

  @Test
  fun `AC3 - a failed stop shows the failure copy and an off or ended contract has no stop`() {
      val failed = render(signedView(stopAvailable = true, stop = ContractView.STOP_FAILED))
      assertEquals(
          "Le renouvellement n'a pas pu être modifié. Réessayez.",
          plain(failed.selectFirst("[data-stop-form] [data-stop-error]")),
      )

      val stale = render(signedView(stopAvailable = false, stop = ContractView.STOP_FAILED))
      assertEquals(
          "Le renouvellement n'a pas pu être modifié. Réessayez.",
          plain(stale.selectFirst("[data-stop-section] + [data-stop-error]") ?: stale.selectFirst("[data-stop-error]")),
      )
      assertNull(render(signedView(stopAvailable = false, stop = null)).selectFirst("[data-stop-section]"))
  }
  ```

  (with the `plain` helper above; a stale failed stop on a contract that is no longer stoppable shows the standalone
  `[data-stop-error]` alert with the same copy.)

  In `NdContractClientTest` (e-signature's) add a `stopRenewal` POST test like Partner Central's, plus a 409 test:
  `doThrow`/`withStatus(HttpStatus.CONFLICT)` → `assertFailsWith<HttpClientErrorException> { client.stopRenewal("abc") }`.

- [ ] **Step 2: View and views.** In `ContractView` add after `renewalHistory`:

  ```kotlin
      val stopAvailable: Boolean = false,
      val stop: String? = null,
  ```

  and in its companion:

  ```kotlin
          const val STOP_CONFIRM = "confirm"
          const val STOP_DONE = "done"
          const val STOP_FAILED = "failed"
  ```

  In `ContractViews` inject `private val clock: Clock` (after `tenantContext`) and change `build`:

  ```kotlin
      fun build(contract: Contract?, stop: String? = null): ContractView {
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
              stopAvailable = contract.autoRenewal && !contract.renewalEnded &&
                  contract.validUntil?.after(Date(clock.millis())) == true,
              stop = stop?.takeIf { it in STOP_STATES },
          )
      }

      private companion object {
          val STOP_STATES = setOf(ContractView.STOP_CONFIRM, ContractView.STOP_DONE, ContractView.STOP_FAILED)
      }
  ```

  with the imports `java.time.Clock` and `java.util.Date`.

- [ ] **Step 3: Controller and client.** In `ContractController`:
  - `show` gains `@RequestParam(name = "stop", required = false) stop: String?`; when signed in:

    ```kotlin
        val stopState = when (stop) {
            "1", ContractView.STOP_CONFIRM -> ContractView.STOP_CONFIRM
            ContractView.STOP_DONE -> ContractView.STOP_DONE
            ContractView.STOP_FAILED -> ContractView.STOP_FAILED
            else -> null
        }
        return render(contractPartyId, views.build(findContract(contractPartyId), stopState), model)
    ```

  - add the action (with `private val LOGGER = LoggerFactory.getLogger(ContractController::class.java)` in the
    companion; imports `HttpClientErrorException`, `RestClientException`, `org.slf4j.LoggerFactory`):

    ```kotlin
    /** Stops the next renewal of the signed-in party's contract; a refusal re-renders the page with the failure copy. */
    @PostMapping("/stop-renewal")
    fun stopRenewal(@PathVariable contractPartyId: String, model: Model): String {
        if (!signIn.signedIn()) {
            return "redirect:/contracts/$contractPartyId"
        }
        val contract = findContract(contractPartyId)
        if (contract == null || contract.signedAt == null) {
            return render(contractPartyId, views.build(contract, null), model)
        }
        return try {
            contractClient.stopRenewal(contract.id)
            "redirect:/contracts/$contractPartyId?stop=${ContractView.STOP_DONE}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Contract $contractPartyId not stopped: ${ex.statusCode}")
            render(contractPartyId, views.build(contract, ContractView.STOP_FAILED), model)
        } catch (ex: RestClientException) {
            LOGGER.error("Contract $contractPartyId not stopped", ex)
            render(contractPartyId, views.build(contract, ContractView.STOP_FAILED), model)
        }
    }
    ```

  - in `NdContractClient` (e-signature) add:

    ```kotlin
        /** Stops the contract's next renewal; ndopify-server checks the caller is a signing party of the contract. */
        fun stopRenewal(id: String) {
            rest.post()
                .uri("/v1/contracts/{id}/stop-renewal", id)
                .retrieve()
                .toBodilessEntity()
        }
    ```

- [ ] **Step 4: Template and CSS.** In `esignature/main/resources/templates/contract.html` (created by #890), inside
  the signed-in `<section ... data-contract-content>` (`th:if="${view.step == 'contract'}"`):
  - as its first child, before the `<h2>Le contrat</h2>`, add the result flash:

    ```html
    <!--/* #891: the next renewal was stopped. */-->
    <div class="alert alert--success" role="status" tabindex="-1" th:if="${view.stop == 'done'}" data-stop-flash>
        <th:block th:replace="~{::success-icon}"></th:block>
        <p>Le renouvellement automatique est arrêté.</p>
    </div>
    ```

  - after the `dl.review` and its ended note, still inside `[data-contract-content]`, add the stop section and the
    stale-failure alert:

    ```html
    <!--/* #891: the customer stops the next renewal, after a confirmation naming the end date (PRD-007). */-->
    <section class="section" aria-labelledby="stop-title" th:if="${view.stopAvailable}" data-stop-section>
        <h2 id="stop-title">Arrêter le renouvellement</h2>
        <p th:if="${view.stop != 'confirm' and view.stop != 'failed'}">
            <a class="btn btn--danger" th:href="@{|/contracts/${contractPartyId}?stop=1#stop-title|}"
               data-stop-link>Arrêter le renouvellement</a>
        </p>
        <form class="alert alert--warning" method="post"
              th:if="${view.stop == 'confirm' or view.stop == 'failed'}"
              th:action="@{/contracts/{id}/stop-renewal(id=${contractPartyId})}" data-stop-form>
            <th:block th:replace="~{::warning-icon}"></th:block>
            <div>
                <div class="alert alert--error" role="alert" th:if="${view.stop == 'failed'}" data-stop-error>
                    <th:block th:replace="~{::error-icon}"></th:block>
                    <p>Le renouvellement n'a pas pu être modifié. Réessayez.</p>
                </div>
                <p>Le renouvellement automatique sera arrêté. Le contrat prendra fin le
                    <strong th:text="${view.validUntil}">28 mars 2027</strong> et ne sera pas renouvelé. Cette décision
                    ne peut pas être annulée.</p>
                <div class="form__actions">
                    <a class="btn btn--outline" th:href="@{|/contracts/${contractPartyId}#stop-title|}"
                       data-stop-cancel>Annuler</a>
                    <button type="submit" class="btn btn--danger"
                            data-stop-submit>Arrêter le renouvellement</button>
                </div>
            </div>
        </form>
    </section>
    <!--/* #891: a failed stop on a contract that can no longer stop (stopped meanwhile, end date passed). */-->
    <div class="alert alert--error" role="alert" th:if="${view.stop == 'failed' and !view.stopAvailable}"
         data-stop-error>
        <th:block th:replace="~{::error-icon}"></th:block>
        <p>Le renouvellement n'a pas pu être modifié. Réessayez.</p>
    </div>
    ```

  - at the bottom, next to #890's `warning-icon`/`error-icon` local fragments, add:

    ```html
    <th:block th:fragment="success-icon"><svg class="icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false"><circle cx="10" cy="10" r="8.25" fill="none" stroke="currentColor" stroke-width="1.5"/><path d="m6.5 10.5 2.5 2.5 4.5-5" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg></th:block>
    ```

  - update the template header comment to name the stop section, confirmation and failure copy.

  Append to `esignature/main/resources/public/assets/css/esignature.css`:

  ```css
  /* ---------- #891: the stop section and confirmation on the signed contract page ---------- */
  [data-page="contract"] .alert[tabindex="-1"]:focus {
      outline: none;
  }

  [data-stop-form] > div > p {
      text-wrap: pretty;
  }
  ```

  (The result alert's `tabindex="-1"` and the form's long sentence get the prototype's `renewal.css` rules; no new
  component, token or script.)

- [ ] **Step 5: Verify e-signature.** Run
  `mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='ContractViewsTest,ContractControllerTest,ContractTemplateTest,NdContractClientTest,SignViewsTest,SignControllerTest,SignTemplateTest,TemplateCommentsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (red → green). Commit `feat(esignature): stop the next renewal from the signed contract page` (`Refs #891`).

---

### Task 5: Whole-reactor verification and scope (AC6)

- [ ] **Step 1: Final scope and diff checks.** Run `git diff --name-only origin/main...HEAD` and confirm it lists only
  `modules/ndopify-dto`, `modules/ndopify-server`, `modules/ndopify-partner-central` and
  `modules/ndopify-esignature` paths (no `modules/ndopify-demo`, `modules/ndopify-web`, `modules/ndopify-cli`,
  `docs/prototype/`, `docs/prd/`, `GLOSSARY.md`, `PRODUCT.md`, `AGENTS.md`). Confirm the new migration is the next free
  version on `main` (`V62_0`, after #889's `V60_0` and #890's `V61_0`; never edit an applied one) and that
  `DomainDependencyTest`, `OpenApiRoutesTest` and the template-comment tests pass. Run
  `git diff origin/main -- packages-and-new-files`: confirm no `mandate.js`, `esignature.js` or new CSS file was added.
  Confirm `Contract.kt`, `ContractSummary.kt` and the existing `GET /v1/contracts/{id}` responses are unchanged (the pages
  derive the stop from `autoRenewal`, `renewalEnded`, `validUntil`).
- [ ] **Step 2: Full verify.** Run
  `mvn -pl modules/ndopify-dto,modules/ndopify-server,modules/ndopify-partner-central,modules/ndopify-esignature -am verify`
  (MySQL and the local SMTP up; ktlint, the whole suites including the Partner Central page scripts, the coverage gate)
  and report red → green. Commit any remaining test or fixture update as
  `test(esignature,npc,server): pin the stop action and the renewal reminders` (`Refs #891`).

## QA

The profile configures no `qa` runner (`qa.ui`/`qa.api` are off). The stop and reminder rules, the access refusals and
the four e-mails are pinned by the repository's tests; the two pages' stop action, confirmation, cancel, result and
refusal copy are checked on TEST, where a signed contract with auto-renewal on before its end date can be created and
signed. Manual scripts use the `busy-agent` and `contract-party` personas.

```yaml
- ac: AC1
  type: manual
  title: The mandate's agent stops the next renewal from the mandate page
  as: busy-agent
  start: "partner-central: /mandates/<a signed mandate of the agent whose contract has auto-renewal on and an end date in the future>"
  steps:
    - Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked, before its end date, and read the "Termes du contrat" section.
    - Click "Arrêter le renouvellement".
    - Click "Annuler".
    - Click "Arrêter le renouvellement" again, then confirm "Arrêter le renouvellement".
  expect:
    - "\"Termes du contrat\" shows \"Renouvellement automatique\" as \"Activé\", \"Valable jusqu'au\" with the end date, and the \"Arrêter le renouvellement\" button."
    - "Clicking it shows the confirmation \"Le renouvellement automatique sera arrêté. Le contrat prendra fin le <end date> et ne sera pas renouvelé. Cette décision ne peut pas être annulée.\" with \"Annuler\" and \"Arrêter le renouvellement\"."
    - "\"Annuler\" returns to the terms unchanged, still \"Activé\"."
    - "After confirming, the page shows \"Le renouvellement automatique est arrêté.\", \"Renouvellement automatique\" reads \"Désactivé\" without the green tag, \"Valable jusqu'au\" and the current term (Durée, Commission, Signé le, history) are unchanged, and no \"Arrêter le renouvellement\" remains."
    - The same at 390 px and 1440 px, without JavaScript.
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate.html
  note: Run on TEST; the demo mock carries no signed contract with auto-renewal on and serves no stop endpoint. The state change and the refusals are pinned by StopContractRenewalEndpointTest and ContractServiceTest.
- ac: AC2
  type: manual
  title: The customer stops the next renewal from the e-signature contract page
  as: contract-party
  start: "esignature: /contracts/<the contract party id of a signed contract with auto-renewal on and an end date in the future>"
  steps:
    - Open the "Gérer mon contrat" link of the reminder e-mail (or the contract link), enter the customer's e-mail address and receive the code.
    - Enter the 6-digit code and read the contract page.
    - Click "Arrêter le renouvellement", then "Annuler".
    - Click "Arrêter le renouvellement" again and confirm "Arrêter le renouvellement".
    - Open the link of another party's contract, signed in as this customer.
  expect:
    - "Signed in, the page shows \"Renouvellement automatique\" as \"Activé\", \"Valable jusqu'au\" with the end date, and an \"Arrêter le renouvellement\" section."
    - "Clicking it shows the confirmation \"Le renouvellement automatique sera arrêté. Le contrat prendra fin le <end date> et ne sera pas renouvelé. Cette décision ne peut pas être annulée.\" with \"Annuler\" and \"Arrêter le renouvellement\"."
    - "\"Annuler\" returns to the contract unchanged, still \"Activé\"."
    - "After confirming, the page shows \"Le renouvellement automatique est arrêté.\", \"Renouvellement automatique\" reads \"Désactivé\" without the green tag, \"Valable jusqu'au\" and the renewal history are unchanged, and the stop section is gone."
    - "Another party's link shows \"Contrat non disponible\" and no contract data."
    - The same at 390 px and 1440 px, without JavaScript.
  prototype: .bir/prd/007-contract-auto-renewal/prototype/esignature/contract.html
  note: Run on TEST; the demo mock carries no signed contract with auto-renewal on and serves no stop endpoint. The state change and the refusals are pinned by StopContractRenewalEndpointTest and ContractServiceTest.
- ac: AC3
  type: manual
  title: A stop that cannot apply is refused and a non-renewing contract offers no stop
  as: busy-agent
  start: "partner-central: /mandates/<a signed mandate of the agent whose contract has auto-renewal on and an end date in the future>"
  steps:
    - Open the mandate page and its stop confirmation in two tabs.
    - Confirm "Arrêter le renouvellement" in the first tab, then submit "Arrêter le renouvellement" in the second tab.
    - Open the mandate page of a signed mandate contract sent without "Renouvellement automatique" and read "Termes du contrat".
    - As the customer, open the contract page of the stopped contract and of the off contract.
  expect:
    - "The second tab's stop shows \"Le renouvellement n'a pas pu être modifié. Réessayez.\" and the contract stays \"Désactivé\" with the same end date."
    - "The off contract shows \"Renouvellement automatique\" as \"Désactivé\" and no \"Arrêter le renouvellement\" button on either page."
    - "The stopped contract shows no \"Arrêter le renouvellement\" on either page."
  prototype: .bir/prd/007-contract-auto-renewal/prototype/partner-central/mandate.html
  note: Another agent, another party and an admin are refused by the server; StopContractRenewalEndpointTest, ContractServiceTest and the page tests pin those refusals.
- ac: AC4
  type: manual
  title: A stop e-mails the other side
  as: busy-agent
  start: "partner-central: /mandates/<a signed mandate of the agent whose contract has auto-renewal on and an end date in the future>"
  steps:
    - Confirm "Arrêter le renouvellement" on a signed contract with auto-renewal on, then read the customer's mailbox.
    - As the customer (the contract-party account), stop the next renewal of another signed contract with auto-renewal on from its contract page, then read the agent's mailbox.
  expect:
    - "The customer receives an e-mail whose subject names \"Renouvellement automatique arrêté pour votre contrat\", naming the agent, the contract type and number, \"Le contrat prendra fin le <end date> et ne sera pas renouvelé.\" and a \"Gérer mon contrat\" button opening the contract page."
    - "The agent receives an e-mail whose subject names \"Renouvellement automatique arrêté par votre client\", naming the customer, the contract type and number, the same end-date sentence and a \"Voir le mandat\" button opening the mandate page's \"Termes du contrat\"."
  prototype: .bir/prd/007-contract-auto-renewal/prototype/emails/stop-by-agent-customer.html
  note: Run on TEST; the customer mailbox is the TEST customer account's (the contract-party persona). Subjects carry the tenant name and the " · mandat <id>" suffix of the other contract e-mails. The copy, recipients and links are pinned by ContractStopMailetTest and ContractStopTemplateTest; the demo mock sends no e-mail.
- ac: AC5
  type: covered
  title: Reminder e-mails reach the customer and the agent before each end date
  note: "ContractServiceTest's AC5 tests pin the 30-day threshold, the term-start case for a short term, once per term, the skipped stopped/ended/cancelled/past contracts and the per-party fan-out; RemindContractsJobTest runs the job over real rows and asserts one reminder per due term and none for the skipped contracts; ContractReminderMailetTest and ContractReminderTemplateTest pin both copies, recipients, voices, subjects, links and the mandate suffix. TEST cannot reach an end date on demand."
- ac: AC6
  type: covered
  title: Non-renewing and existing contracts keep today's behaviour
  note: "GetContractEndpointTest's AC8 test reads an existing contract with no history and not ended; StopContractRenewalEndpointTest, ContractServiceTest and RemindContractsJobTest pin that an off contract has no stop and takes no reminder; MandateTemplateTest and ContractTemplateTest pin no stop action on an off, ended or past contract; neither the stop nor the reminder writes the contract's content, signed PDF or signature fields, and the migration only adds a nullable column."
```
