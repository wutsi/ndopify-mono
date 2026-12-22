# Remove e-mail threading and give every e-mail its own subject — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #856 · **Epic:** none · **Blocked by:** none
**Base:** 08c1dd5d11fd7f59e806cf4f68d30b0f9641b388
**Builds on:** none

**Goal:** Remove the e-mail conversation/threading machinery from `ndopify-server` and give every mandate e-mail its
own standalone, event-specific French subject that names its mandate: each of the 26 mailets that used a conversation
builds its own subject ending with ` · mandat <id>` (or ` · mandats <id>, <id>` for a digest covering several
mandates), a recurring event adds its visit date, listing title or offer number, the standalone mandate e-mails of
#855 include the mandate number(s) covered, and no e-mail carries `In-Reply-To`, `References` or `Thread-Topic` or a
pinned `Message-ID`.

**Architecture:** `Email` loses its threading fields and `MailService` stops setting thread headers, pinning the
`Message-ID` and capturing the relay id; `ServerMessageIdParser`, `MandateConversationService`,
`AgentConversationService`, `AgentConversationEntity`, `AgentConversationRepository` and the conversation fields and
queries of the mandate domain are deleted. A single `MandateMailLabels.mandateSuffix`/`mandateSubject` helper
formats the suffix. Each mailet builds its event subject from the pre-threading copy in git history, extended with
the distinguishing detail for recurring events and the mandate suffix. Contract mailets reach their mandate's agent and
suffix through the existing `MandateMailProvider` port (`MandateMail.agent`, `MandateMail.subjectSuffix`), so
`contract` still never imports `mandate`. The existing Flyway migrations are untouched and the legacy
`conversation_subject` / `conversation_message_id` columns and `T_AGENT_CONVERSATION` table stay unmapped until a
later drop story.

**Tech Stack:** Kotlin, Spring Boot 4, Jakarta Mail / JavaMail (`MimeMessage`, `JavaMailSenderImpl`), JPA + MySQL,
JUnit 5 + `kotlin.test`, mockito-kotlin, `TestRestTemplate` + GreenMail, Maven (ktlint + JaCoCo).

**Spec:** [story #856](https://github.com/wutsi/ndopify-mono/issues/856) — its enriched body (`UI: no`, the Subject
copy, AC1–AC6, assumptions and out of scope) is the design artifact. `UI: no` (server-only; no prototype, page,
endpoint, DTO or schema change). Glossary terms used: **Mandate** (*Mandat*), **Assignment** (*Attribution*; an
e-mail *propose* an assignment, never an Offer), **Proposal** (*Proposition*), **Listing** (*Annonce*), **Property**
(*Bien*), **Visit** (*Visite*), **Offer** (*Offre*), **Customer** (*Client*), **Owner** (*Propriétaire*), **Agent**
(*Agent*), **Contract** (*Contrat*), **Lease agreement** (*Contrat de bail*). `modules/ndopify-server/AGENTS.md` is
updated in Task 8 (DOC-3 applies to the removed feature's stale rules).

## File Structure

**Main sources (`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `platform/mail/Email.kt` — drops `messageId`, `inReplyTo`, `references`.
- `platform/mail/MailService.kt` — drops `fromDomain`, the thread headers, `PinnedMimeMessage`, the `prepare`
  Message-ID restore, the relay-id capture and the `send` return value; `createMessage` uses `createMimeMessage()`.
- `platform/mail/ServerMessageIdParser.kt` — **delete**.
- `mandate/server/service/MandateConversationService.kt`, `AgentConversationService.kt`,
  `mandate/server/domain/AgentConversationEntity.kt`, `mandate/server/dao/AgentConversationRepository.kt` —
  **delete**.
- `mandate/server/domain/MandateEntity.kt` — drop `conversationSubject`, `conversationMessageId`.
- `mandate/server/dao/MandateRepository.kt` — drop the four conversation queries and the `Modifying`/`Transactional`
  imports they alone used.
- `mandate/server/mail/MandateMailLabels.kt` — drop `conversationSubject` and `agentConversationSubject`; add
  `mandateSuffix` and `mandateSubject`.
- `contract/server/service/MandateMailProvider.kt` — `MandateMail(agent, subjectSuffix)`, drop `ContractConversation`
  and `recordRoot`.
- `mandate/server/service/MandateContractMailProvider.kt` — drop the conversation service; build the agent and the
  suffix from the mandate.
- Contract mailets: `contract/server/mail/ContractSignatureMailet.kt`, `ContractSignedMailet.kt`.
- Listing mailets: `listing/server/mail/ListingPublishedMailet.kt`, `ListingSentBackMailet.kt`.
- Mandate mailets: `mandate/server/mail/MandateAssignedMailet.kt`, `MandateApprovedMailet.kt`,
  `MandateOfferMailet.kt`, `MandateConfirmationMailet.kt`.
- Match mailets: `match/server/mail/MatchProposedMailet.kt`, `MatchAnsweredMailet.kt`, `MatchAutoProposedMailet.kt`,
  `MatchInterestMailet.kt`, `MatchVisitAgentNudgeMailet.kt`, `MatchVisitReminderMailet.kt`,
  `MatchNotificationMailet.kt`, `CoBrokerageMatchMailet.kt`.
- Offer mailets: `offer/server/mail/OfferSentMailet.kt`, `OfferTransmittedMailet.kt`, `OfferForwardedMailet.kt`,
  `OfferAnsweredMailet.kt`.
- Visit mailets: `visit/server/mail/CoBrokerageVisitMailet.kt`, `VisitConfirmedMailet.kt`, `VisitReminderMailet.kt`,
  `VisitCancelledMailet.kt`, `VisitCompletedMailet.kt`, `VisitExpiredMailet.kt`, `VisitFeedbackMailet.kt`,
  `VisitNoShowMailet.kt`, `VisitRequestedMailet.kt`.
- `match/server/service/MatchProposalService.kt` — KDocs only (drop the conversation `REQUIRES_NEW` rationale; no
  transaction change).
- `modules/ndopify-server/AGENTS.md` — § *E-mail conversations and voice* rewritten to *E-mail subjects and voice*.

**Tests (`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- Delete: `platform/mail/ServerMessageIdParserTest.kt`,
  `mandate/server/service/MandateConversationServiceTest.kt`, `MandateConversationServiceCommitTest.kt`,
  `AgentConversationServiceTest.kt`, `AgentConversationServiceCommitTest.kt`,
  `mandate/server/dao/AgentConversationRepositoryTest.kt`.
- Mailet tests updated for the new subjects, constructor and removed threading assertions:
  `platform/mail/MailServiceTest.kt`, `mandate/server/mail/MandateMailLabelsTest.kt`,
  `mandate/server/mail/MandateAssignedMailetTest.kt`, `MandateApprovedMailetTest.kt`, `MandateOfferMailetTest.kt`,
  `MandateConfirmationMailetTest.kt`, `mandate/server/service/MandateContractMailProviderTest.kt`,
  `contract/server/mail/ContractSignatureMailetTest.kt`, `ContractSignedMailetTest.kt`,
  `listing/server/mail/ListingPublishedMailetTest.kt`, `ListingSentBackMailetTest.kt`,
  `match/server/mail/CoBrokerageMatchMailetTest.kt`, `MatchAnsweredMailetTest.kt`, `MatchAutoProposedMailetTest.kt`,
  `MatchInterestMailetTest.kt`, `MatchNotificationMailetTest.kt`, `MatchProposedMailetTest.kt`,
  `MatchVisitAgentNudgeMailetTest.kt`, `MatchVisitReminderMailetTest.kt`,
  `offer/server/mail/OfferAnsweredMailetTest.kt`, `OfferForwardedMailetTest.kt`, `OfferSentMailetTest.kt`,
  `OfferTransmittedMailetTest.kt`, `visit/server/mail/CoBrokerageVisitMailetTest.kt`, `VisitCancelledMailetTest.kt`,
  `VisitCompletedMailetTest.kt`, `VisitConfirmedMailetTest.kt`, `VisitExpiredMailetTest.kt`,
  `VisitFeedbackMailetTest.kt`, `VisitNoShowMailetTest.kt`, `VisitReminderMailetTest.kt`,
  `VisitRequestedMailetTest.kt`.
- Repository test: `mandate/server/dao/MandateRepositoryTest.kt` (drop the six conversation tests).
- Endpoint / job / event tests whose subject or threading assertions change:
  `mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`, `DispatchMandateEndpointTest.kt`,
  `CancelMandateVisitsEndpointTest.kt`, `contract/server/endpoint/SignContractEndpointTest.kt`,
  `listing/server/job/PublishListingsJobTest.kt`, `SentBackListingsJobTest.kt`,
  `match/server/endpoint/ProposeMatchEndpointTest.kt`, `ProposeMatchesEndpointTest.kt`,
  `match/server/job/NudgeAcceptedMatchesJobTest.kt`, `InterestNudgeJobTest.kt`,
  `RemindAcceptedMatchesJobTest.kt`, `AutoProposeMatchesJobTest.kt`, `NotifyMatchesJobMailTest.kt`,
  `match/server/event/AutoProposeOnMatchEventTest.kt`, `visit/server/endpoint/ScheduleVisitEndpointTest.kt`,
  `CreateVisitEndpointTest.kt`, `CreateMatchVisitEndpointTest.kt`, `CheckOutVisitEndpointTest.kt`,
  `NoShowVisitEndpointTest.kt`, `visit/server/job/VisitJobsTest.kt`, `RemindVisitsJobTest.kt`; the grep in Task 8
  names any other.
- **Untouched:** `ndopify-dto`, `ndopify-web-core`, `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`,
  `ndopify-cli`, `ndopify-demo`; every existing Flyway migration; `OfferFinalMailet`, `OfferWithdrawnMailet`,
  `AgentTelegramLinkMailet`, `WelcomeMailet`, `KycMailet`, `OtpMailet` and their templates/tests; the e-mail
  templates and bodies; the onboarding Telegram conversation (`onboarding` domain); `GLOSSARY.md`.

## Subject copy

Every subject is French and built by its own mailet. `+M` means `MandateMailLabels.mandateSubject(subject, mandateId)`
— the event subject followed by ` · mandat <id>`, or ` · mandats <id>, <id>` for a digest covering several mandates
(ids deduplicated and sorted ascending). The mandate suffix is always the last part of the subject.

**Customer e-mails, in the agent's voice (no tenant prefix):**

- `MandateAssignedMailet`: `Je prends en charge votre mandat à {{place}}` +M
- `ContractSignatureMailet`, mandate contract: `Votre contrat {{contract_number}} est prêt à être signé` + the mail
  context's `subjectSuffix`
- `ContractSignedMailet`, mandate contract signing party: `Votre contrat {{contract_number}} signé` + the mail
  context's `subjectSuffix`
- `MatchProposedMailet`: one `Je vous propose le bien « {{listing_title}} » à {{place}}`; several
  `Je vous propose {{count}} biens à {{place}}, dont « {{listing_title}} »` +M
- `MatchVisitReminderMailet`: `N'oubliez pas de demander votre visite pour « {{listing_title}} »` +M
- `OfferSentMailet`: `Offre n° {{offer_number}} : à signer ou refuser` +M
- `OfferTransmittedMailet`: `Une offre n° {{offer_number}} vous a été transmise` +M
- `VisitConfirmedMailet` (customer): `Votre visite du {{visit_date}} est confirmée` +M
- `VisitCancelledMailet` (customer): `Je dois annuler notre visite` + (` du {{visit_date}}` when the visit has a
  scheduled date) +M
- `VisitCompletedMailet`: `Alors, ce bien visité le {{visit_date}} vous intéresse ?` +M
- `VisitExpiredMailet` (customer): `Je n'ai pas pu confirmer votre visite du {{requested_date}}` +M
- `VisitNoShowMailet` (customer): `Notre visite du {{visit_date}} n'a pas eu lieu` +M
- `VisitReminderMailet` (customer): `Votre visite du {{visit_date}}, c'est demain` +M

**Agent e-mails, from the platform (tenant prefix):**

- `CoBrokerageVisitMailet`: confirmed `{{tenant_name}}: visite de votre bien confirmée le {{visit_date}}`; reminder
  `{{tenant_name}}: rappel de la visite de votre bien le {{visit_date}}`; cancelled
  `{{tenant_name}}: la visite de votre bien` + (` du {{visit_date}}` when scheduled) + ` est annulée`; no-show
  `{{tenant_name}}: la visite de votre bien` + (` du {{visit_date}}` when scheduled) + ` n'a pas eu lieu` +M
- `ListingPublishedMailet`: `{{tenant_name}}: Votre annonce à {{city}} est publiée` +M
- `ListingSentBackMailet`: `{{tenant_name}}: Votre annonce a été renvoyée pour correction`
  (`ListingSentBackCopy.SUBJECT`) +M
- `MandateApprovedMailet`: `{{tenant_name}}: Votre mandat à {{city}} est approuvé` +M
- `MandateOfferMailet`: `{{tenant_name}}: Un nouveau mandat vous est proposé à {{place}}` +M
- `MatchAnsweredMailet`: accepted `{{tenant_name}}: {{customer_name}} a accepté la proposition pour
  « {{listing_title}} »`; rejected `{{tenant_name}}: {{customer_name}} a refusé la proposition pour
  « {{listing_title}} »` +M
- `MatchAutoProposedMailet`: one `{{tenant_name}}: Votre bien « {{listing_title}} » a été proposé à
  {{customer_name}}`; several `{{tenant_name}}: {{count}} de vos biens ont été proposés à {{customer_name}}, dont
  « {{listing_title}} »` +M
- `MatchInterestMailet`: `{{tenant_name}}: {{customer_name}} s'intéresse à {{asset}} : « {{listing_title}} »` +M
- `MatchVisitAgentNudgeMailet`: `{{tenant_name}}: {{customer_name}} attend une visite pour « {{listing_title}} »` +M
- `OfferAnsweredMailet`: signed `{{tenant_name}}: {{customer_name}} a signé l'offre n° {{offer_number}}`; refused
  `{{tenant_name}}: {{customer_name}} a refusé l'offre n° {{offer_number}}`; expired
  `{{tenant_name}}: {{customer_name}} n'a pas répondu à temps à l'offre n° {{offer_number}}`; owner outcomes
  `{{tenant_name}}: {{owner}} a accepté|refusé|n'a pas répondu à temps à l'offre n° {{offer_number}}` where
  `{{owner}}` is `Votre client` on the listing side and `Le propriétaire` on the search side +M
- `OfferForwardedMailet`: `{{tenant_name}}: l'offre n° {{offer_number}} a été signée` +M
- `VisitConfirmedMailet` (agent): `{{tenant_name}}: visite confirmée avec {{customer_name}} le {{visit_date}}` +M
- `VisitCancelledMailet` (agent): `{{tenant_name}}: la visite` + (` du {{visit_date}}` when scheduled) +
  ` a été annulée` +M
- `VisitExpiredMailet` (agent): `{{tenant_name}}: demande de visite du {{requested_date}} expirée avec
  {{customer_name}}` +M
- `VisitFeedbackMailet`: `{{tenant_name}}: l'avis de {{customer_name}} sur la visite du {{visit_date}}` +M
- `VisitNoShowMailet` (agent): `{{tenant_name}}: visite du {{visit_date}} manquée avec {{customer_name}}` +M
- `VisitReminderMailet` (agent): `{{tenant_name}}: rappel de la visite avec {{customer_name}} le {{visit_date}}` +M
- `VisitRequestedMailet`: `{{tenant_name}}: {{customer_name}} demande une visite le {{requested_date}}` +M

**Contract e-mails outside a mandate (a lease agreement, no mandate linked):**

- `ContractSignatureMailet`: `{{tenant_name}}: Votre contrat {{contract_number}} est prêt à être signé` (no mandate
  suffix)
- `ContractSignedMailet`: `{{tenant_name}}: Votre contrat {{contract_number}} signé` (no mandate suffix)

**Standalone mandate e-mails:**

- `MandateConfirmationMailet`: `Confirmez votre adresse e-mail — {{tenant_name}}` +M
- `MatchNotificationMailet`: `SUBJECT_ONE` / `SUBJECT_MANY` today, followed by ` · mandat <id>` when its matches
  cover one mandate or ` · mandats <id>, <id>` when they cover several (every mandate covered is named)
- `CoBrokerageMatchMailet`: `SUBJECT_ONE` / `SUBJECT_MANY` today, followed by the same mandate suffix of every
  mandate its matches cover

**Unchanged:** account e-mails (welcome, KYC, OTP, Telegram link), `OfferFinalMailet` and `OfferWithdrawnMailet`.

**Placeholder rules:**

- `{{visit_date}}` = `TenantFormatter(tenant).date(visit.scheduledAt!!)`; `{{requested_date}}` =
  `TenantFormatter(tenant).date(visit.requestedAt)`. Where the mailet's template tolerates a null `scheduledAt`
  (`VisitCancelledMailet`, `CoBrokerageVisitMailet` cancelled/no-show), the ` du {{visit_date}}` clause is added only
  when `visit.scheduledAt != null`.
- `{{listing_title}}` = `listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"` (the existing fallback). For a
  multi-listing e-mail it is the first listing shown: `matches.first().listing` (after the existing ordering) and
  `MatchProposedMailet`'s listing order as passed.
- `{{place}}` = `MandateMailLabels.place(mandate, city, locationService)`; `{{city}}` = `locationService.findByIdOrNull(mandate.cityId)?.name ?: ""`;
  `{{asset}}` = the existing `asset` variable of `MatchInterestMailet`.
- `{{owner}}` in `OfferAnsweredMailet`: `if (listingSide) "Votre client" else "Le propriétaire"`.
- In the contract mailets the suffix comes from `MandateMail.subjectSuffix` (built by `MandateMailLabels.mandateSuffix`);
  a lease agreement (no mandate linked) has no `MandateMail` and no suffix.

## Global Constraints

- **Scope and data compatibility** (YAGNI-1, API-3, DATA-2, DATA-3, DATA-6, BIND-1): `ndopify-server` only; no
  DTO, endpoint, route, error code, job, event payload or UI change. Existing Flyway migrations are immutable and no
  migration is added: the legacy `conversation_subject` / `conversation_message_id` columns and
  `T_AGENT_CONVERSATION` table stay in place, unmapped and untouched by the code; dropping them is a later,
  destructive story of its own.
- **One subject rule** (DRY-1, KISS-1): only `MandateMailLabels.mandateSuffix` formats ` · mandat <id>` /
  ` · mandats <id>, <id>`; every mailet composes its own event subject from the table above and ends it with that
  suffix; no stored subject or conversation is read or written. Dates use `TenantFormatter`, never a hard-coded
  pattern.
- **No threading, no pinned id** (KISS-1, YAGNI-2): `Email` carries no threading fields; `MailService` sets no
  `In-Reply-To`, `References` or `Thread-Topic`, pins no `Message-ID` and captures no relay id (`send` returns
  `Unit`); `ServerMessageIdParser` is deleted; JavaMail keeps generating the domain-level `Message-ID`.
- **Domain boundary** (SOC-1, SOC-3, DEEP-1): `contract` never imports `mandate`; the existing `MandateMailProvider`
  port returns `MandateMail(agent, subjectSuffix)`; `DomainDependencyTest` stays green. No new module or seam.
- **Voice and privacy** (PRIV-13, SEC-2, DOC-4): a mandate's customer e-mails keep the agent as sender in the
  agent's voice with no Reply-To; a contract's mandate signing party keeps the agent's voice when the mandate has an
  agent; the customer's name stays in the mandate's own agent's subjects (the approved `PRIV-13` deviation of
  2026-11-29 — recipient is the mandate's agent), no other personal data enters a subject (the buyer's name is not
  added to the listing agent's subjects). E-mails, subjects and copy are French; code, comments and docs English.
- **Docs and tests** (DOC-2, DOC-3, DOC-7, TDD-1, TDD-2, TDD-3, TDD-7, TDD-8): update every KDoc/comment that still
  claims a conversation or thread; rewrite `modules/ndopify-server/AGENTS.md` § *E-mail conversations and voice* and
  keep the file within its 16,000 B budget; keep `kotlin.test`, mockito-kotlin, the existing fixtures and Maven;
  each `AC<n>` has a test named `AC<n> - …` (no `:` in backtick names) at its level; the regression covers two
  mandates of the same event and the absence of threading headers.
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<TestClass>' -Dsurefire.failIfNoSpecifiedTests=false`; final
  `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need the local MySQL and
  SMTP of `modules/ndopify-server/AGENTS.md`); docs `bash .github/scripts/check-agent-docs.sh`.

## Review Focus

1. **A subject is wrong, shared or missing its detail.** Each of the 26 conversation mailets and the 3 standalone
   mandate mailets produces the exact subject of *Subject copy*; the suffix is ` · mandat <id>` (or
   ` · mandats <id>, <id>` for several mandates, deduplicated and sorted); two mandates of the same event differ;
   two visits of one mandate differ by the formatted visit date, two match e-mails by the listing title, two offers
   by the offer number; no mailet reads or stores a conversation subject.
2. **A thread header or pinned `Message-ID` survives.** `Email` has no `messageId`/`inReplyTo`/`references`;
   `MailService.send` returns `Unit`, sets no `In-Reply-To`/`References`/`Thread-Topic`, uses
   `mail.createMimeMessage()` (no `PinnedMimeMessage`), keeps only the sent date and `saveChanges`; no
   `ServerMessageIdParser`, `fromDomain` or relay capture; `MailServiceTest` (AC3) and the endpoint tests assert the
   headers are absent and the `Message-ID` is a generated one.
3. **Conversation state survives or a migration changes.** `MandateConversationService`, `AgentConversationService`,
   `AgentConversationEntity`, `AgentConversationRepository` and their tests are deleted; `MandateEntity` has neither
   conversation field; `MandateRepository` has no conversation query; `T_AGENT_CONVERSATION` gets no row and the
   legacy mandatory columns stay null after a flow (AC4); no migration file is edited or added.
4. **The contract boundary breaks or lease/agent-party copy changes.** `MandateMailProvider` exposes only
   `of(contractId): MandateMail?` (`agent`, `subjectSuffix`); `MandateContractMailProvider` drops the conversation
   service; a mandate contract's signing party gets the agent voice and `Votre contrat <number> … · mandat <id>`; a
   lease agreement's parties keep `{tenant}: Votre contrat <number> …` with no suffix; the agent party of a mandate
   contract keeps the platform voice with the suffix; `DomainDependencyTest` passes.
5. **Stale docs, tests or scope.** No KDoc or `AGENTS.md` line claims conversations/threading; `AGENTS.md` fits its
   budget; the account mailets, `OfferFinalMailet`, `OfferWithdrawnMailet`, the templates/bodies/sender/Reply-To
   rules, the DTO and the endpoints are unchanged; no dead code (YAGNI-2).

---

### Task 1: Add the mandate subject helper (AC1, AC6)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabelsTest.kt`

**Interfaces:**
- Produces:
  `MandateMailLabels.mandateSuffix(mandateId: Long): String`,
  `MandateMailLabels.mandateSuffix(mandateIds: Collection<Long>): String`,
  `MandateMailLabels.mandateSubject(subject: String, mandateId: Long): String`,
  `MandateMailLabels.mandateSubject(subject: String, mandateIds: Collection<Long>): String`.
- Consumes: nothing new; the object stays `internal` in `com.wutsi.ndopify.mandate.server.mail`, which every domain
  of the module may import except `contract` (it uses `MandateMail.subjectSuffix` instead).
- Keep `conversationSubject` and `agentConversationSubject` until Task 7 deletes the services that call them.

- [ ] **Step 1: Add the helper**

In `MandateMailLabels.kt`, add the functions beside `place`/`conversationSubject`:

```kotlin
    // The suffix every mandate e-mail subject ends with: " · mandat 12", or " · mandats 12, 16" for a digest covering
    // several mandates (ids deduplicated and sorted ascending).
    fun mandateSuffix(mandateId: Long): String = mandateSuffix(listOf(mandateId))

    fun mandateSuffix(mandateIds: Collection<Long>): String {
        val ids = mandateIds.distinct().sorted()
        val label = if (ids.size == 1) "mandat ${ids.single()}" else "mandats ${ids.joinToString(", ")}"
        return " · $label"
    }

    // A mandate e-mail's event-specific subject followed by its mandate number(s).
    fun mandateSubject(subject: String, mandateId: Long): String = subject + mandateSuffix(mandateId)

    fun mandateSubject(subject: String, mandateIds: Collection<Long>): String = subject + mandateSuffix(mandateIds)
```

- [ ] **Step 2: Pin the helper in `MandateMailLabelsTest`**

Add two tests to `MandateMailLabelsTest` (alongside `coBrokerage`):

```kotlin
    @Test
    fun `AC1 - a mandate subject ends with its mandate number`() {
        assertEquals(
            "Votre visite du 12/01/2027 est confirmée · mandat 12",
            MandateMailLabels.mandateSubject("Votre visite du 12/01/2027 est confirmée", 12L),
        )
    }

    @Test
    fun `AC6 - a digest subject lists every distinct mandate number once in ascending order`() {
        assertEquals(
            "Ndopify: 2 nouveaux biens correspondent à vos recherches · mandats 12, 16",
            MandateMailLabels.mandateSubject(
                "Ndopify: 2 nouveaux biens correspondent à vos recherches",
                listOf(16L, 12L, 16L),
            ),
        )
        assertEquals(
            "Ndopify: 1 nouveau bien correspond à vos recherches · mandat 12",
            MandateMailLabels.mandateSubject(
                "Ndopify: 1 nouveau bien correspond à vos recherches",
                listOf(12L),
            ),
        )
    }
```

- [ ] **Step 3: Run the helper tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateMailLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — both new tests green.

---

### Task 2: Contract mail port and contract mailets (AC5)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateMailProvider.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProvider.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt`,
  `ContractSignedMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProviderTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailetTest.kt`,
  `ContractSignedMailetTest.kt`

**Interfaces:**
- Produces: `MandateMailProvider.of(contractId: String): MandateMail?`; `data class MandateMail(val agent:
  AgentEntity?, val subjectSuffix: String)`; `ContractSignatureMailet.SUBJECT_CUSTOMER` and
  `ContractSignedMailet.SUBJECT_CUSTOMER` (pre-threading customer copy, no tenant prefix).
- Consumes: `MandateRepository.findByContractId`, `AgentService.findByIdOrNull`, `MandateMailLabels.mandateSuffix`,
  `AgentMailContext`.
- No `mandate` import in the `contract` package (`DomainDependencyTest`).

- [ ] **Step 1: Rewrite the port and its mandate implementation**

In `MandateMailProvider.kt`, replace the interface and data classes:

```kotlin
/**
 * What a contract's e-mails need from the mandate that owns it. Declared by the contract domain and implemented by the
 * mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractMailProvider]), so that the contract never
 * depends on the mandate. A contract with no mandate — a lease agreement — has no context.
 */
interface MandateMailProvider {
    /**
     * The e-mail context of [contractId]'s mandate, or null when no mandate is linked to the contract: the agent in
     * whose voice a mandate contract's customer e-mail is written (when the mandate has one) and the suffix the
     * contract's subject ends with (` · mandat <id>`).
     */
    fun of(contractId: String): MandateMail?
}

/** A mandate contract's e-mail context: the agent whose voice it takes, and the mandat suffix of its subject. */
data class MandateMail(
    val agent: AgentEntity?,
    /** ` · mandat <id>`, built by the mandate domain; a lease agreement has no context and no suffix. */
    val subjectSuffix: String,
)
```

Remove `recordRoot` and `ContractConversation` completely.

In `MandateContractMailProvider.kt`, drop `conversationService` from the constructor and implement:

```kotlin
@Service
class MandateContractMailProvider(
    private val dao: MandateRepository,
    private val agentService: AgentService,
) : MandateMailProvider {
    override fun of(contractId: String): MandateMail? {
        val mandate = dao.findByContractId(contractId) ?: return null
        return MandateMail(
            agent = mandate.agentId?.let { agentService.findByIdOrNull(it) },
            subjectSuffix = MandateMailLabels.mandateSuffix(mandate.id!!),
        )
    }
}
```

Update its KDoc: the agent in whose voice a mandate contract's customer e-mails are written and the mandate subject
suffix; no conversation. Remove the `recordRoot` method and the `ContractConversation`/`MandateConversationService`
imports; import `com.wutsi.ndopify.mandate.server.mail.MandateMailLabels`.

- [ ] **Step 2: Rewrite the contract mailets**

`ContractSignatureMailet.kt`:
- Restore `SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} est prêt à être signé"` beside `SUBJECT`.
- Drop `conversation` and `sentMessageId`; `val mail = mailProvider.of(contractId)`; `val agent = mail?.agent`.
- Build the subject:
```kotlin
val subject = if (mail != null) {
    SUBJECT_CUSTOMER.replace("{{contract_number}}", contract.number) + mail.subjectSuffix
} else {
    SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number)
}
```
- Pass `subject = subject` to `Email` and remove the `messageId`, `inReplyTo`, `references` arguments and the
  `recordRoot` call. Keep the `Email` sender/recipient/body and the agent context as they are. Update the KDoc: a
  mandate contract's signing party gets the agent voice and the mandate-suffixed customer subject; a lease keeps the
  platform subject and carries no thread header.

`ContractSignedMailet.kt`:
- Restore `SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} signé"`.
- Drop `conversation` and `sentMessageId`. Call `val mail = mailProvider.of(contractId)` for every recipient;
  `val agent = if (contractParty.signatureRequired) mail?.agent else null` (the agent party keeps the platform voice).
- Build the subject:
```kotlin
val subject = if (contractParty.signatureRequired && mail != null) {
    SUBJECT_CUSTOMER.replace("{{contract_number}}", contract.number) + mail.subjectSuffix
} else {
    SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number) +
        (mail?.subjectSuffix ?: "")
}
```
- Remove the `messageId`, `inReplyTo`, `references` arguments and the `recordRoot` call; keep the attachment, sender
  (`agent`) and body. Update the KDoc.

- [ ] **Step 3: Update the three tests (AC5)**

`MandateContractMailProviderTest`: remove the conversation fixture and `recordRoot` tests; keep:
- `a contract without mandate has no context`: `dao.findByContractId("c-1")` null → `of` null, `agentService` never
  called.
- `a mandate contract carries its agent and its subject suffix`: mandate 7, agent 20 → `agent == agent`,
  `subjectSuffix == " · mandat 7"`.
- `a mandate without agent keeps its subject suffix`: mandate 7 without agent → `agent == null`,
  `subjectSuffix == " · mandat 7"`, `agentService` never called.

`ContractSignatureMailetTest`:
- Replace the conversation fixture with `MandateMail(agent, " · mandat 7")`; remove the `messageId`/`inReplyTo`/
  `references` assertions and the `recordRoot` test.
- Keep the lease test (`mailProvider.of` returns null): subject
  `"Ndopify: Votre contrat MNDT-2026-000001 est prêt à être signé"`, no sender.
- Add `AC5 - a mandate contract's signature request keeps the agent voice and the mandate subject`: mocking
  `MandateMail(agent, " · mandat 7")`, assert subject
  `"Votre contrat MNDT-2026-000001 est prêt à être signé · mandat 7"` and sender display name `"Kim Possible"`.
- Add `AC5 - a mandate contract without an agent keeps the customer subject without a sender`: mocking
  `MandateMail(null, " · mandat 7")`, assert the subject ends with ` · mandat 7` and `sender` is null.

`ContractSignedMailetTest`:
- Replace `ContractConversation` with `MandateMail(agent, " · mandat 7")`; remove threading-argument assertions and
  the `recordRoot` test.
- Keep the lease/platform subject test (`Ndopify: Votre contrat MNDT-2026-000001 signé`, no suffix, no sender).
- Rename/add `AC5 - a mandate contract's signed copy keeps the agent voice and the mandate subject`: subject
  `"Votre contrat MNDT-2026-000001 signé · mandat 7"`, sender `"Kim Possible"`, attachment kept.
- Rename/add `AC5 - the agent party of a mandate contract keeps the platform voice and the mandate suffix`:
  `signatureRequired = false` with `MandateMail(agent, " · mandat 7")` → subject
  `"Ndopify: Votre contrat MNDT-2026-000001 signé · mandat 7"`, sender null.

- [ ] **Step 4: Run the contract tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractMailProviderTest,ContractSignatureMailetTest,ContractSignedMailetTest,DomainDependencyTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 3: Mandate, listing and standalone mailets (AC1, AC6)

**Files:**
- Modify: `mandate/server/mail/MandateAssignedMailet.kt`, `MandateApprovedMailet.kt`, `MandateOfferMailet.kt`,
  `MandateConfirmationMailet.kt`
- Modify: `listing/server/mail/ListingPublishedMailet.kt`, `ListingSentBackMailet.kt`
- Modify: `match/server/mail/MatchNotificationMailet.kt`, `CoBrokerageMatchMailet.kt`
- Tests: `mandate/server/mail/MandateAssignedMailetTest.kt`, `MandateApprovedMailetTest.kt`,
  `MandateOfferMailetTest.kt`, `MandateConfirmationMailetTest.kt`,
  `listing/server/mail/ListingPublishedMailetTest.kt`, `ListingSentBackMailetTest.kt`,
  `match/server/mail/MatchNotificationMailetTest.kt`, `CoBrokerageMatchMailetTest.kt`;
  `mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`, `DispatchMandateEndpointTest.kt`,
  `contract/server/endpoint/SignContractEndpointTest.kt`, `listing/server/job/PublishListingsJobTest.kt`,
  `SentBackListingsJobTest.kt`

**Interfaces:**
- Consumes: `MandateMailLabels.mandateSubject` / `mandateSuffix` (Task 1).
- Produces: each mailet's subject constants from *Subject copy*; the conversation service, `of()`, `recordRoot()` and
  the `messageId`/`inReplyTo`/`references` `Email` arguments are gone from these mailets (their constructors lose the
  conversation service parameter).

- [ ] **Step 1: Update the mandate mailets**

Each drops its conversation service and uses the table subject; keeps its sender/context/body/recipient:
- `MandateAssignedMailet`: restore `SUBJECT = "Je prends en charge votre mandat à {{place}}"`; `subject =
  MandateMailLabels.mandateSubject(SUBJECT.replace("{{place}}", place), mandate.id!!)`.
- `MandateApprovedMailet`: restore `SUBJECT = "{{tenant_name}}: Votre mandat à {{city}} est approuvé"`; `subject =
  MandateMailLabels.mandateSubject(SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{city}}", city),
  mandate.id!!)`.
- `MandateOfferMailet`: restore `SUBJECT = "{{tenant_name}}: Un nouveau mandat vous est proposé à {{place}}"`; add
  `val place = MandateMailLabels.place(mandate, city, locationService)`; `subject =
  MandateMailLabels.mandateSubject(SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{place}}", place),
  mandate.id!!)`.
- `MandateConfirmationMailet`: add `SUBJECT = "Confirmez votre adresse e-mail — {{tenant_name}}"`; `subject =
  MandateMailLabels.mandateSubject(SUBJECT.replace("{{tenant_name}}", tenant.name), mandateId)`.

- [ ] **Step 2: Update the listing and standalone digest mailets**

- `ListingPublishedMailet`: restore `SUBJECT_AGENT = "{{tenant_name}}: Votre annonce à {{city}} est publiée"`; the
  private `send(...)` takes the subject or builds it from `SUBJECT_AGENT` and `listing.mandate.id!!`; subject =
  `MandateMailLabels.mandateSubject(SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name).replace("{{city}}", city),
  listing.mandate.id!!)`; drop `conversationService`, `AgentConversation` and the root recording.
- `ListingSentBackMailet`: restore `SUBJECT_AGENT = ListingSentBackCopy.SUBJECT`; subject =
  `MandateMailLabels.mandateSubject(SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name), listing.mandate.id!!)`;
  drop the conversation service/root.
- `MatchNotificationMailet`: keep `SUBJECT_ONE`/`SUBJECT_MANY` and their replacements; after
  `subject.replace("{{tenant_name}}", tenant.name)`, append the suffix of every mandate covered:
  `MandateMailLabels.mandateSubject(base, matches.map { it.mandate.id!! })`.
- `CoBrokerageMatchMailet`: same change using its own `SUBJECT_ONE`/`SUBJECT_MANY`.

- [ ] **Step 3: Update the mailet tests and add AC1/AC6 cases**

In each mailet test remove the conversation service mock/import, the `MandateConversation`/`AgentConversation`
stubbing, the `messageId`/`inReplyTo`/`references` assertions and the `doReturn("…").whenever(mailService).send(any())`
stubs; assert the new subject and remove deleted constructor arguments. Exact expectations:
- `MandateAssignedMailetTest`: subject `Je prends en charge votre mandat à Bastos, Mvan (Yaounde) · mandat 1`. Add
  `AC1 - two mandates of the same event get different subjects`: send for mandates 1 and 2 (same customer/agent/place),
  capture both `Email`s and assert `"... · mandat 1"` != `"... · mandat 2"` (the two-mandate regression).
- `MandateApprovedMailetTest`: `Ndopify: Votre mandat à Yaounde est approuvé · mandat 1`.
- `MandateOfferMailetTest`: `Ndopify: Un nouveau mandat vous est proposé à Bastos, Mvan (Yaounde) · mandat 1`.
- `MandateConfirmationMailetTest`: `Confirmez votre adresse e-mail — Ndopify · mandat 1`; add
  `AC6 - the confirmation subject includes the mandate number`.
- `ListingPublishedMailetTest`: `Ndopify: Votre annonce à Yaounde est publiée · mandat 11` (fixture listing/mandate).
- `ListingSentBackMailetTest`: `Ndopify: Votre annonce a été renvoyée pour correction · mandat 11`.
- `MatchNotificationMailetTest`: keep its subject assertions updated to the suffix; add
  `AC6 - the digest subject lists every mandate the matches cover` for one mandate (`· mandat 1`) and for matches of
  two mandates (`· mandats 1, 2`).
- `CoBrokerageMatchMailetTest`: same, with its own subject copy (`1 bien d'un autre agent…`).

- [ ] **Step 4: Update the endpoint/job tests that assert these subjects**

- `AcceptAssignmentEndpointTest`: expected subject `Je prends en charge votre mandat à Yaounde · mandat 1`; drop
  the conversation-column and conversation-DAO assertions (Task 7 adds the AC4 database test) and the thread-header
  assertions.
- `DispatchMandateEndpointTest`: remove `AgentConversationRepository` injection/import and its assertions; expected
  subject `Ndopify: Un nouveau mandat vous est proposé à Yaounde · mandat 3`; drop `Message-ID`/`In-Reply-To`/
  `Thread-Topic` assertions (Task 7 turns them into absence assertions).
- `SignContractEndpointTest`: the approval e-mail (mandate 2 at Yaounde) becomes
  `Ndopify: Votre mandat à Yaounde est approuvé · mandat 2`.
- `PublishListingsJobTest`, `SentBackListingsJobTest`: expected subjects per the table with the fixture's city and
  listing mandate id.

- [ ] **Step 5: Run the targeted tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateAssignedMailetTest,MandateApprovedMailetTest,MandateOfferMailetTest,MandateConfirmationMailetTest,ListingPublishedMailetTest,ListingSentBackMailetTest,MatchNotificationMailetTest,CoBrokerageMatchMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS. (The endpoint/job tests of Step 4 need MySQL and SMTP; run them in Task 8's full verify.)

---

### Task 4: Match mailets (AC1, AC2)

**Files:**
- Modify: `match/server/mail/MatchProposedMailet.kt`, `MatchAnsweredMailet.kt`, `MatchAutoProposedMailet.kt`,
  `MatchInterestMailet.kt`, `MatchVisitAgentNudgeMailet.kt`, `MatchVisitReminderMailet.kt`
- Tests: `match/server/mail/MatchProposedMailetTest.kt`, `MatchAnsweredMailetTest.kt`, `MatchAutoProposedMailetTest.kt`,
  `MatchInterestMailetTest.kt`, `MatchVisitAgentNudgeMailetTest.kt`, `MatchVisitReminderMailetTest.kt`;
  `match/server/endpoint/ProposeMatchEndpointTest.kt`, `ProposeMatchesEndpointTest.kt`,
  `match/server/job/NudgeAcceptedMatchesJobTest.kt`, `InterestNudgeJobTest.kt`, `RemindAcceptedMatchesJobTest.kt`,
  `AutoProposeMatchesJobTest.kt`, `match/server/event/AutoProposeOnMatchEventTest.kt`;
  `visit/server/endpoint/CreateMatchVisitEndpointTest.kt`

**Interfaces:**
- Consumes: `MandateMailLabels.mandateSubject` and `MandateMailLabels.place`; the existing `listingTitle` fallback.
- Produces: the six subjects from *Subject copy*, each ending with ` · mandat <id>`; the conversation service parameter
  and the threading `Email` arguments are removed.

- [ ] **Step 1: Update the six mailets**

- `MatchProposedMailet`: add `val place = MandateMailLabels.place(mandate, city, locationService)` and
  `val listingTitle = matches.first().listing.title?.ifBlank { null } ?: "Bien n° ${matches.first().listing.id}"`;
  restore `SUBJECT_ONE = "Je vous propose le bien « {{listing_title}} » à {{place}}"` and
  `SUBJECT_MANY = "Je vous propose {{count}} biens à {{place}}, dont « {{listing_title}} »"`; fill `{{count}}`,
  `{{listing_title}}`, `{{place}}` and append the suffix with `mandate.id!!`. Update the KDoc (standalone e-mail with
  its own subject, listing title).
- `MatchAnsweredMailet`: restore `SUBJECT_ACCEPTED`/`SUBJECT_REJECTED` with `pour « {{listing_title}} »`; compute the
  listing title fallback once and reuse it in the context and the subject; fill `{{tenant_name}}`, `{{customer_name}}`,
  `{{listing_title}}`; suffix `mandate.id!!`.
- `MatchAutoProposedMailet`: add `SUBJECT_ONE`/`SUBJECT_MANY` as in *Subject copy*; use `matches.first()`'s listing
  title, `customer.party.fullName()`, `matches.size`; suffix `matches.first().mandate.id!!`.
- `MatchInterestMailet`: restore `SUBJECT = "{{tenant_name}}: {{customer_name}} s'intéresse à {{asset}} : « {{listing_title}} »"`;
  listing title = `matches.first().listing.title?.ifBlank { null } ?: "Bien n° ${matches.first().listing.id}"`; fill
  and suffix `mandate.id!!`.
- `MatchVisitAgentNudgeMailet`: restore `SUBJECT = "{{tenant_name}}: {{customer_name}} attend une visite pour « {{listing_title}} »"`;
  fill with the listing fallback and `match.mandate.id!!`.
- `MatchVisitReminderMailet`: restore `SUBJECT = "N'oubliez pas de demander votre visite pour « {{listing_title}} »"`;
  reuse its private `listingTitle(listing)` in the subject and the context; suffix `match.mandate.id!!`.

- [ ] **Step 2: Update the mailet tests and add AC2 cases**

Remove the conversation mock/stubs, the threading assertions and the unused `sentMessageId` stubs. Pin:
- `MatchProposedMailetTest`: one match subject `Je vous propose le bien « Nice apartment » à Bastos (Yaounde) · mandat 1`
  (fixture); many subjects use `dont « <first listing title> »`; add
  `AC2 - two proposals of one mandate get subjects differing by the listing title` sending twice with two listings of
  mandate 1 and asserting the two subjects differ.
- `MatchAnsweredMailetTest`: accepted/rejected subjects with `pour « <listing title> » · mandat <id>`.
- `MatchAutoProposedMailetTest`: one/match-many subjects with the first title and `· mandat <id>`.
- `MatchInterestMailetTest`: subject with the customer name, `asset`, first title and suffix.
- `MatchVisitAgentNudgeMailetTest`: subject with the customer name, listing title and suffix.
- `MatchVisitReminderMailetTest`: subject with the listing title and suffix.

- [ ] **Step 3: Update the endpoint/job/event tests**

- `ProposeMatchEndpointTest`: remove the `@Sql(statements = ...)` conversation-subject update, the
  `a captured SES id is the root of the later e-mails` test, the `mandateDao` injection/import and the
  `In-Reply-To`/`References`/`Message-ID` assertions; expect
  `Je vous propose le bien « Nice apartment » à Bastos (Yaounde) · mandat 1` and assert no threading header.
- `ProposeMatchesEndpointTest`, `CreateMatchVisitEndpointTest`, `NudgeAcceptedMatchesJobTest`,
  `InterestNudgeJobTest`, `RemindAcceptedMatchesJobTest`, `AutoProposeMatchesJobTest`,
  `AutoProposeOnMatchEventTest`: replace every old conversation subject with the matching new subject from *Subject
  copy* (and update any `startsWith("Ndopify: Votre mandat")` selectors to the new agent subjects).

- [ ] **Step 4: Run the targeted tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchProposedMailetTest,MatchAnsweredMailetTest,MatchAutoProposedMailetTest,MatchInterestMailetTest,MatchVisitAgentNudgeMailetTest,MatchVisitReminderMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 5: Offer mailets (AC1, AC2)

**Files:**
- Modify: `offer/server/mail/OfferSentMailet.kt`, `OfferTransmittedMailet.kt`, `OfferForwardedMailet.kt`,
  `OfferAnsweredMailet.kt`
- Tests: `offer/server/mail/OfferSentMailetTest.kt`, `OfferTransmittedMailetTest.kt`, `OfferForwardedMailetTest.kt`,
  `OfferAnsweredMailetTest.kt`; grep the offer endpoint/job tests for any old subject/thread assertion.

**Interfaces:**
- Consumes: `MandateMailLabels.mandateSubject`; the existing listing/offer fixtures.
- Produces: the four offer subjects of *Subject copy* (offer number + ` · mandat <id>`); no conversation service
  parameter, no threading `Email` arguments.

- [ ] **Step 1: Update the four mailets**

- `OfferSentMailet`: add `SUBJECT = "Offre n° {{offer_number}} : à signer ou refuser"`; subject =
  `MandateMailLabels.mandateSubject(SUBJECT.replace("{{offer_number}}", offer.number), offer.mandate.id!!)`.
- `OfferTransmittedMailet`: add `SUBJECT = "Une offre n° {{offer_number}} vous a été transmise"`; subject =
  `MandateMailLabels.mandateSubject(SUBJECT.replace("{{offer_number}}", offer.number), listingMandate.id!!)`.
- `OfferForwardedMailet`: add `SUBJECT = "{{tenant_name}}: l'offre n° {{offer_number}} a été signée"`; subject =
  `MandateMailLabels.mandateSubject(SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{offer_number}}", offer.number), listingMandateId)`.
- `OfferAnsweredMailet`: add the outcome subjects from *Subject copy* and build the subject in a private helper:
  - `OfferAnswerOutcome.SIGNED` / `REFUSED` / `EXPIRED`: `{{tenant_name}}: {{customer_name}} a signé|a refusé|n'a pas
    répondu à temps à l'offre n° {{offer_number}}`;
  - `OfferOwnerOutcome.OWNER_APPROVED` / `OWNER_REFUSED` / `OWNER_EXPIRED`: `{{tenant_name}}: {{owner}} a accepté|a
    refusé|n'a pas répondu à temps à l'offre n° {{offer_number}}` with `owner = if (listingSide) "Votre client" else
    "Le propriétaire"`;
  - fill `{{tenant_name}}`, `{{customer_name}}` (= `customer.party.fullName()`), `{{offer_number}}` and append
    `MandateMailLabels.mandateSubject(subject, mandateId)` (`mandateId` = the answered agent's mandate as today).
  Remove the conversation service, threading arguments, `sentMessageId` and `recordRoot`; update the KDocs of all
  four.

- [ ] **Step 2: Update the tests and add AC2**

Remove conversation mocks/stubs and threading assertions; pin the new subjects:
- `OfferSentMailetTest`: `Offre n° OFF-2026-000100 : à signer ou refuser · mandat 1` (fixture); add
  `AC2 - two offers of one mandate get subjects differing by the offer number` (send offers 6001/6002 or two offer
  numbers of mandate 1, assert the two subjects differ by their number).
- `OfferTransmittedMailetTest`: `Une offre n° <number> vous a été transmise · mandat 20` (listing mandate).
- `OfferForwardedMailetTest`: `Ndopify: l'offre n° <number> a été signée · mandat 20`.
- `OfferAnsweredMailetTest`: each outcome test asserts its new subject (for A and B sides, owner wording `Votre client`
  / `Le propriétaire`) and removes `messageId`/`inReplyTo`/`references`/`recordRoot` assertions.
- Grep the offer endpoint/job tests for `subject`/`In-Reply-To`/`Thread-Topic` (`SendOfferEndpointTest`,
  `SignOfferEndpointTest`, `TransmitOfferEndpointTest`, `ForwardOfferEndpointTest`, `ExpireOfferTest`,
  `WithdrawOfferEndpointTest`) and update any that assert an old conversation subject or header; where a test asserts
  none, leave it (Task 7 checks the header commands).

- [ ] **Step 3: Run the targeted tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferSentMailetTest,OfferTransmittedMailetTest,OfferForwardedMailetTest,OfferAnsweredMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 6: Visit mailets (AC1, AC2)

**Files:**
- Modify: `visit/server/mail/CoBrokerageVisitMailet.kt`, `VisitConfirmedMailet.kt`, `VisitReminderMailet.kt`,
  `VisitCancelledMailet.kt`, `VisitCompletedMailet.kt`, `VisitExpiredMailet.kt`, `VisitFeedbackMailet.kt`,
  `VisitNoShowMailet.kt`, `VisitRequestedMailet.kt`
- Tests: `visit/server/mail/CoBrokerageVisitMailetTest.kt`, `VisitConfirmedMailetTest.kt`, `VisitReminderMailetTest.kt`,
  `VisitCancelledMailetTest.kt`, `VisitCompletedMailetTest.kt`, `VisitExpiredMailetTest.kt`,
  `VisitFeedbackMailetTest.kt`, `VisitNoShowMailetTest.kt`, `VisitRequestedMailetTest.kt`;
  `visit/server/endpoint/ScheduleVisitEndpointTest.kt`, `CreateVisitEndpointTest.kt`,
  `CheckOutVisitEndpointTest.kt`, `NoShowVisitEndpointTest.kt`, `mandate/server/endpoint/CancelMandateVisitsEndpointTest.kt`,
  `visit/server/job/VisitJobsTest.kt`, `RemindVisitsJobTest.kt`

**Interfaces:**
- Consumes: `MandateMailLabels.mandateSubject`; `TenantFormatter`.
- Produces: the visit subjects of *Subject copy* with the tenant-formatted visit/requested date and ` · mandat <id>`;
  the conversation services, `of()`, `recordRoot()` and threading `Email` arguments removed from these mailets.

- [ ] **Step 1: Update the nine mailets**

- `CoBrokerageVisitMailet`: restore `SUBJECT_CONFIRMED`, `SUBJECT_REMINDER`, `SUBJECT_CANCELLED`, `SUBJECT_NO_SHOW` as
  in *Subject copy*; the private `send(...)` takes the subject base and fills `{{tenant_name}}` and the date (only when
  `scheduledAt != null` for cancelled/no-show), then appends
  `MandateMailLabels.mandateSubject(subject, listing.mandate.id!!)`. Drop `conversationService`/root.
- `VisitConfirmedMailet`: restore `SUBJECT_CUSTOMER = "Votre visite du {{visit_date}} est confirmée"` and
  `SUBJECT_AGENT = "{{tenant_name}}: visite confirmée avec {{customer_name}} le {{visit_date}}"`; fill with
  `formatter.date(visit.scheduledAt!!)`, `tenant.name`, `customer.party.fullName()`; suffix `visit.mandateId`. Both
  sends drop the conversation service/threading fields/root.
- `VisitReminderMailet`: restore customer `"Votre visite du {{visit_date}}, c'est demain"` and agent
  `"{{tenant_name}}: rappel de la visite avec {{customer_name}} le {{visit_date}}"`; fill and suffix both.
- `VisitCancelledMailet`: restore customer `"Je dois annuler notre visite"` + optional date clause and agent
  `"{{tenant_name}}: la visite"` + optional date clause + `" a été annulée"`; the private `send` takes `subject` and
  drops the conversation/agentConversation parameters; suffix `visit.mandateId`.
- `VisitCompletedMailet`: restore `SUBJECT = "Alors, ce bien visité le {{visit_date}} vous intéresse ?"`; fill
  `formatter.date(visit.scheduledAt!!)`; suffix `visit.mandateId`.
- `VisitExpiredMailet`: restore customer `"Je n'ai pas pu confirmer votre visite du {{requested_date}}"` and agent
  `"{{tenant_name}}: demande de visite du {{requested_date}} expirée avec {{customer_name}}"`; add
  `val formatter = TenantFormatter(tenant)`; fill `formatter.date(visit.requestedAt)`, `tenant.name`,
  `customer.party.fullName()`; suffix `visit.mandateId`; drop both conversation sends' threading fields/roots.
- `VisitFeedbackMailet`: restore `SUBJECT = "{{tenant_name}}: l'avis de {{customer_name}} sur la visite du {{visit_date}}"`;
  use the existing `at = visit.scheduledAt ?: visit.requestedAt` with `formatter.date(at)`; suffix `visit.mandateId`.
- `VisitNoShowMailet`: restore customer `"Notre visite du {{visit_date}} n'a pas eu lieu"` and agent
  `"{{tenant_name}}: visite du {{visit_date}} manquée avec {{customer_name}}"`; fill
  `formatter.date(visit.scheduledAt!!)`; suffix `visit.mandateId`.
- `VisitRequestedMailet`: restore `SUBJECT = "{{tenant_name}}: {{customer_name}} demande une visite le {{requested_date}}"`;
  fill `tenant.name`, `customer.party.fullName()`, `formatter.date(visit.requestedAt)` (add `TenantFormatter` if not
  already there); suffix `visit.mandateId`.

- [ ] **Step 2: Update the mailet tests and add AC2**

Remove the conversation mock/stubs, threading assertions and `sentMessageId`; update each test's expected subjects
from *Subject copy*. Add `AC2 - two visits of one mandate get subjects differing by the visit date` to
`VisitConfirmedMailetTest` (two visits of one mandate with two `scheduledAt` dates, assert the customer subjects
differ and contain `formatter.date(...)`), and pin the date in at least one agent subject. Keep the existing
`VisitCancelled`/`VisitNoShow`/`VisitExpired`/`VisitCompleted`/`VisitFeedback`/`VisitReminder`/`VisitRequested`/
`CoBrokerageVisit` behaviour (bodies, recipients, senders) byte-for-byte apart from the subject.

- [ ] **Step 3: Update the endpoint/job tests**

Replace the old conversation subjects with the new ones in `ScheduleVisitEndpointTest` (customer and agent),
`CreateVisitEndpointTest`, `CheckOutVisitEndpointTest`, `NoShowVisitEndpointTest`,
`CancelMandateVisitsEndpointTest`, `VisitJobsTest`, `RemindVisitsJobTest` (and any visit test the Task 8 grep finds);
drop `Message-ID`/`In-Reply-To`/`Thread-Topic` assertions here (Task 7 adds the absence checks).

- [ ] **Step 4: Run the targeted tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CoBrokerageVisitMailetTest,VisitConfirmedMailetTest,VisitReminderMailetTest,VisitCancelledMailetTest,VisitCompletedMailetTest,VisitExpiredMailetTest,VisitFeedbackMailetTest,VisitNoShowMailetTest,VisitRequestedMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 7: Remove platform threading and conversation state (AC3, AC4)

**Files:**
- Modify: `platform/mail/Email.kt`, `platform/mail/MailService.kt`
- Delete: `platform/mail/ServerMessageIdParser.kt`, `platform/mail/ServerMessageIdParserTest.kt`,
  `mandate/server/service/MandateConversationService.kt`, `AgentConversationService.kt`,
  `mandate/server/domain/AgentConversationEntity.kt`, `mandate/server/dao/AgentConversationRepository.kt`,
  `mandate/server/service/MandateConversationServiceTest.kt`, `MandateConversationServiceCommitTest.kt`,
  `AgentConversationServiceTest.kt`, `AgentConversationServiceCommitTest.kt`,
  `mandate/server/dao/AgentConversationRepositoryTest.kt`
- Modify: `mandate/server/domain/MandateEntity.kt`, `mandate/server/dao/MandateRepository.kt`,
  `mandate/server/mail/MandateMailLabels.kt` (remove the two conversation-subject functions)
- Tests: `platform/mail/MailServiceTest.kt`, `mandate/server/dao/MandateRepositoryTest.kt`,
  `mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`, `match/server/endpoint/ProposeMatchEndpointTest.kt`,
  and any remaining endpoint/job test asserting a thread header or a pinned `Message-ID`

**Interfaces:**
- `Email` ends at `attachments: List<EmailAttachment> = emptyList()`.
- `MailService.send(email: Email): Unit`; `prepare(msg)` sets `sentDate` when null and calls `msg.saveChanges()`;
  `createMessage` uses `(mail as JavaMailSenderImpl).createMimeMessage()`; no `fromDomain`, no `PinnedMimeMessage`,
  no `ServerMessageIdParser`, no `In-Reply-To`/`References`/`Thread-Topic`.
- `MandateEntity` has no `conversationSubject`/`conversationMessageId`; `MandateRepository` has none of
  `findConversationSubjectById`, `markConversationSubject`, `findConversationMessageIdById`,
  `markConversationMessageId`; `MandateMailLabels` has only the new `mandateSuffix`/`mandateSubject` helpers (no
  `conversationSubject`/`agentConversationSubject`).

- [ ] **Step 1: Remove threading from `Email` and `MailService`**

- In `Email.kt` delete the three trailing properties and their KDoc lines.
- In `MailService.kt`:
  - delete `fromDomain`;
  - make `send` return `Unit`: call `prepare(msg)`, `transport.sendMessage(msg, msg.allRecipients)`, close in
    `finally`; remove the `ServerMessageIdParser.parse(...)` return and its `SMTPTransport` cast;
  - in `prepare(msg)` keep only `if (msg.sentDate == null) { msg.sentDate = Date() }` and `msg.saveChanges()`;
  - delete `PinnedMimeMessage` and `newMessage`; start `createMessage` with `val msg = mail.createMimeMessage()`;
  - delete the conversation header block (`inReplyTo`, `references`, the `messageId != null` `Thread-Topic`);
  - remove the unused imports (`org.eclipse.angus.mail.smtp.SMTPTransport`, `jakarta.mail.Session`);
  - update the `send` KDoc: sends through the configured transport; JavaMail generates the `Message-ID`.
- Delete `ServerMessageIdParser.kt` and `ServerMessageIdParserTest.kt`.

- [ ] **Step 2: Delete the conversation machinery, its mapping and its tests**

- Delete the four main files and the five test files listed in **Files**.
- In `MandateEntity.kt` delete `conversationSubject` and `conversationMessageId` with their KDocs.
- In `MandateRepository.kt` delete `findConversationSubjectById`, `markConversationSubject`,
  `findConversationMessageIdById`, `markConversationMessageId` and the now-unused imports `Modifying` and
  `Transactional` (keep `Param`, used by other queries; keep `findIdByContractId`, used by `MandateService`).
- In `MandateMailLabels.kt` delete `conversationSubject` and `agentConversationSubject`.
- In `MandateRepositoryTest.kt` delete the six conversation tests (`the conversation subject is written once`,
  `writing the conversation subject does not bump the version`, `never another tenant's mandate` — rename/keep the
  tenant tests only if a remaining query needs them; otherwise delete the three subject/message-id tests and their
  message-id duplicates). Keep `count by agent ids and status`, `find by id for update` and their tenant variants.
- No migration file is touched or added; `clean.sql`'s `DELETE FROM T_AGENT_CONVERSATION` stays (the table still
  exists).

- [ ] **Step 3: Update the remaining tests (AC3, AC4)**

- `MailServiceTest`: delete `a pinned Message-ID survives the send`, `several references are one space-separated
  header` and `a relay that names no message id captures none`; replace `no conversation headers without a message
  id` with:
```kotlin
    @Test
    fun `AC3 - a sent e-mail carries no threading headers`() {
        service.send(message)

        val headers = smtp.receivedMessages[0].allHeaders.toList().associate { it.name to it.value }
        assertNull(headers["In-Reply-To"])
        assertNull(headers["References"])
        assertNull(headers["Thread-Topic"])
        assertTrue(headers["Message-ID"].orEmpty().startsWith("<"), "JavaMail generates the Message-ID")
        assertFalse(headers["Message-ID"].orEmpty().contains("mandate-"))
        assertFalse(headers["Message-ID"].orEmpty().contains("agent-"))
    }
```
- `AcceptAssignmentEndpointTest`: add `JdbcTemplate` (`@Autowired private lateinit var jdbc: JdbcTemplate`) and:
```kotlin
    @Test
    fun `AC4 - accepting an assignment stores no conversation state`() {
        val response = rest.postForEntity("/v1/assignments/1/accept", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM T_AGENT_CONVERSATION", Int::class.java))
        val row = jdbc.queryForMap("SELECT conversation_subject, conversation_message_id FROM T_MANDATE WHERE id = 1")
        assertNull(row["conversation_subject"])
        assertNull(row["conversation_message_id"])
    }
```
  The `accept` test already asserts the new subject (Task 3) and no thread headers (assert `getHeader("In-Reply-To")`,
  `References`, `Thread-Topic` are null).
- `ProposeMatchEndpointTest`: remove the `@Sql(statements = ...)` conversation update, `mandateDao` and the
  `a captured SES id is the root of the later e-mails` test (done in Task 4 if not already).
- Grep for leftover threading assertions and fix each:
  `grep -rn 'getHeader("In-Reply-To"\|getHeader("References"\|getHeader("Thread-Topic"\|<mandate-\|<agent-\|conversation_subject\|AgentConversationRepository\|MandateConversationService\|AgentConversationService' modules/ndopify-server/src/test modules/ndopify-server/src/main`
  Expected: no hits (except `clean.sql` if you grep resources for `T_AGENT_CONVERSATION`, which is fine).

- [ ] **Step 4: Run the platform and endpoint tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailServiceTest,MandateRepositoryTest,DomainDependencyTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (the repository test needs MySQL).
Then run the endpoint tests touching the change: `AcceptAssignmentEndpointTest`, `DispatchMandateEndpointTest`,
`ProposeMatchEndpointTest`, `ScheduleVisitEndpointTest`, `TransmitOfferEndpointTest`, `SignContractEndpointTest`.
Expected: PASS.

---

### Task 8: KDocs, `AGENTS.md`, checks and module verification

**Files:**
- Modify: `modules/ndopify-server/AGENTS.md`
- Modify: the mailets and `MatchProposalService.kt` KDocs that still name a conversation/thread
- Tests: none new (existing suite)

**Interfaces:** none.

- [ ] **Step 1: Update stale KDocs and comments**

Grep `conversation|threads|threading|recordRoot|of\(` in the touched main packages and rewrite each sentence that
describes the removed mechanism, without changing behaviour:
- the affected mailets' KDocs (`MatchInterestMailet` "threads into…", `MatchProposedMailet` "joins the mandate's
  conversation…", `OfferAnsweredMailet` "on the agent's conversation…", `OfferForwardedMailet`, `OfferSentMailet`,
  `OfferTransmittedMailet`, `ListingPublishedMailet`, `ListingSentBackMailet`, `MandateAssignedMailet`,
  `MandateApprovedMailet`, `MandateOfferMailet`, the contract mailets, visit mailets);
- `match/server/service/MatchProposalService.kt` (`sendAnsweredNotification`, `sendAutoProposedNotification`,
  `sendProposedEmail`): drop the sentence that justifies the transaction shape by "the mailet's conversation opens its
  own `REQUIRES_NEW` one"; keep the transaction annotations and the fan-out/per-mandate rationale that remains true
  (`MatchLinkTokenService.create` still opens its own short transaction).

Check: `grep -rn "conversation\|conversationService\|recordRoot\|In-Reply-To\|Thread-Topic\|References" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/{contract,listing,match,offer,visit,platform/mail} modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/{mail,service,domain,dao}`
Expected: only unrelated hits, if any (none in these packages; the onboarding conversation and the Telegram message
text in `agent/server/telegram/AgentTelegramStartCommand.kt` are out of these paths and stay).

- [ ] **Step 2: Rewrite `modules/ndopify-server/AGENTS.md` § *E-mail conversations and voice***

Replace the section with (keep the file within its 16,000 B budget):

```markdown
### E-mail subjects and voice

- A mandate's customer e-mails come from its agent, in the agent's voice, with no Reply-To.
- Every e-mail is standalone: no threading headers (`In-Reply-To`, `References`, `Thread-Topic`) and no stored
  conversation subject or pinned `Message-ID`. Each mailet builds its own event-specific French subject; a mandate
  e-mail ends with ` · mandat <id>` (a digest ` · mandats <ids>`), and a recurring event adds its visit date, listing
  title or offer number so two sends of one mandate never share a subject.
- Account e-mails, contracts and the already-numbered standalone e-mails keep their own subjects.
```

Run: `bash .github/scripts/check-agent-docs.sh`
Expected: `ok   modules/ndopify-server/AGENTS.md: <bytes> / 16000 B` and the other files unchanged.

- [ ] **Step 3: Run the final greps and module verification**

Run:
```bash
grep -rn "MandateConversation\|AgentConversation\|conversationSubject\|conversationMessageId\|recordRoot\|fromDomain\|PinnedMimeMessage\|ServerMessageIdParser\|conversationService\|Thread-Topic\|In-Reply-To" modules/ndopify-server/src
mvn -pl modules/ndopify-server -am verify
```
Expected: the grep prints nothing; `mvn verify` ends `BUILD SUCCESS` — ktlint clean, all unit/endpoint/job tests
green (MySQL and SMTP as described in `modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): give every mandate e-mail its own subject" -m "Refs #856"
```
(The commit carries the branch attribution trailer; no record, PRD or prototype is committed.)

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `MandateMailLabelsTest`: `AC1 - a mandate subject ends with its mandate number`; `MandateAssignedMailetTest`: `AC1 - two mandates of the same event get different subjects` (plus the exact-subject assertions in every affected mailet test of Tasks 2–6) |
| AC2 | `VisitConfirmedMailetTest`: `AC2 - two visits of one mandate get subjects differing by the visit date`; `MatchProposedMailetTest`: `AC2 - two proposals of one mandate get subjects differing by the listing title`; `OfferSentMailetTest`: `AC2 - two offers of one mandate get subjects differing by the offer number`; the visit-date/listing-title/offer-number subjects in the other mailet tests |
| AC3 | `MailServiceTest`: `AC3 - a sent e-mail carries no threading headers`; the absence assertions in `AcceptAssignmentEndpointTest`, `ProposeMatchEndpointTest` and `ScheduleVisitEndpointTest`; `ServerMessageIdParser.kt` deleted |
| AC4 | `AcceptAssignmentEndpointTest`: `AC4 - accepting an assignment stores no conversation state`; the deleted conversation services/entity/repository and their tests; `MandateRepositoryTest` without the conversation tests; `DomainDependencyTest` green; no migration changed |
| AC5 | `ContractSignatureMailetTest`, `ContractSignedMailetTest`: the `AC5 - …` tests (mandate contract agent voice and suffix, lease platform subject, agent party platform voice + suffix); `MandateContractMailProviderTest` for the agent and suffix context |
| AC6 | `MandateConfirmationMailetTest`: `AC6 - the confirmation subject includes the mandate number`; `MatchNotificationMailetTest`, `CoBrokerageMatchMailetTest`: `AC6 - the digest subject lists every mandate the matches cover`; `MandateMailLabelsTest`: `AC6 - a digest subject lists every distinct mandate number once in ascending order`; the unchanged account and offer-numbered mailet tests |

## QA

The profile configures no `qa` block (`qa.ui`/`qa.api` are off), so no runner checks TEST. The delivered e-mail subject,
the SES-generated `Message-ID` and Gmail/Outlook's conversation grouping exist only on TEST; the other criteria are
pure in-process logic that the repository's tests pin.

```yaml
- ac: AC1
  type: manual
  title: Mandate e-mails carry their own event subject ending with the mandate number
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account whose mailbox you can read, open a mandate with an accepted match and schedule two visits on two different dates; open a second mandate with an accepted match and schedule a visit.
    - Read the agent's confirmation e-mails for these visits and open each message's original (raw) source.
    - Read one more mandate e-mail you can trigger (for example a listing published or a visit cancellation) and its raw source.
  expect:
    - Each confirmation e-mail's subject names its event and ends with ` · mandat <id>` using that e-mail's mandate number.
    - The two mandates' subjects differ; the two visits of the same mandate differ by the tenant-formatted visit date.
    - Gmail or Outlook shows the two mandates' e-mails as separate conversations, not grouped under one subject.
  note: "delivered e-mail and mail-client grouping exist only on TEST; the AC1/AC2 mailet tests pin every subject copy."

- ac: AC2
  type: covered
  title: Recurring events of one mandate carry their distinguishing detail
  note: "The visit date, listing title and offer number are composed in Kotlin by the mailet from the entity and TenantFormatter; VisitConfirmedMailetTest, MatchProposedMailetTest and OfferSentMailetTest pin the exact subjects for two sends of one mandate, and the AC1 TEST script also compares two visits of one mandate."

- ac: AC3
  type: manual
  title: Delivered e-mails carry no threading header and a generated Message-ID
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - On TEST, trigger an e-mail you can read (for example schedule a visit on an accepted match) and open its raw source in the mailbox (for example Gmail's Show original).
    - Look for the In-Reply-To, References and Thread-Topic headers and read the Message-ID.
  expect:
    - No In-Reply-To, References or Thread-Topic header appears on the message.
    - The Message-ID is a mail-client/relay id, not a pinned `mandate-…` or `agent-…` id.
  note: "SES replaces the Message-ID and real delivery exists only on TEST; MailServiceTest pins the header absence and the generated id with GreenMail."

- ac: AC4
  type: covered
  title: The server stores and reads no conversation state and adds no migration
  note: "AcceptAssignmentEndpointTest's AC4 test asserts no T_AGENT_CONVERSATION row and the legacy columns stay null; the removed fields, services and queries are deleted and fail to compile otherwise, the repository tests drop the conversation cases and no migration is edited or added."

- ac: AC5
  type: covered
  title: Contract e-mails keep the mandate agent voice and their own mandate subject
  note: "ContractSignatureMailetTest and ContractSignedMailetTest pin the mandate agent-voice and platform subjects, the lease subject without suffix and the agent party copy; the contract domain reads them through MandateMailProvider, and the deployed environment cannot change that in-process copy."

- ac: AC6
  type: covered
  title: Standalone mandate e-mails name every mandate they cover; account and numbered e-mails keep their subjects
  note: "MandateConfirmationMailetTest, MatchNotificationMailetTest and CoBrokerageMatchMailetTest pin the mandate suffix of one and several mandates, and the account mailet tests plus OfferFinal/OfferWithdrawn tests stay unchanged; a check on TEST adds nothing."
```
