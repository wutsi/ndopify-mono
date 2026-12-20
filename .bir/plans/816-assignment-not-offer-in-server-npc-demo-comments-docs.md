# Say assignment, not offer, for a mandate's dispatch in comments and docs — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #816 · **Epic:** none · **Blocked by:** none
**Base:** 88fc2f25cc1d28546b5d19d64b5ee5e50bf81eca
**Builds on:** none

**Goal:** Every comment, KDoc, doc and test name in `ndopify-server`, `ndopify-partner-central` and
`ndopify-demo` that describes a Mandate's dispatch calls it an **Assignment** (glossary: *Attribution*), never
an "offer" (an **Offer** is a Buyer's signed proposal on a published Property). Identifiers, wire names, log
messages/keys, config keys, UI copy, real Offer text and the #815 agent-stats model stay unchanged, and every
existing `AC<n>` test label survives its test's rename.

**Architecture:** A wording-only sweep across three modules and 75 files: 54 files carry comment, KDoc,
documentation, template-comment, asset-comment, YAML-comment, SQL-comment and fixture-comment edits (Tasks 1–3;
7 of them also carry test-name renames), and 28 test files carry test-name renames (Tasks 4–6). Three new small
`AssignmentWordingTest` classes, one per
module, read the changed files as text and pin every `before → after` pair; no production behaviour, signature,
contract, template output, CSS output or test assertion changes. The first pass in #814's history is the reference
for the audited phrases; the sweep extends it to every assignment-context "offer" in the three components after the
user's gate answer. `modules/ndopify-partner-central/AGENTS.md` is not edited: on the default branch it already
reads "Before an agent accepts an Assignment…".

**Tech Stack:** Kotlin, Maven, JUnit 5 + `kotlin.test`, `java.io.File` source scans in unit tests. No new
dependency, no Spring context, no MySQL, no network.

**Spec:** [story #816](https://github.com/wutsi/ndopify-mono/issues/816) — its enriched body (acceptance criteria
AC1–AC4, dependencies, risks, assumptions, out of scope) is the design artifact. `UI: no`: no prototype, no page,
no endpoint, no UI copy and no DTO change.

## File Structure

- **Server — wording (comments, KDoc, docs, config/fixture comments):**
  - `modules/ndopify-server/README.md`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AssignmentEntity.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentAcceptedEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateEventListener.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchHours.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/endpoint/OpsEndpoint.kt`
  - `modules/ndopify-server/src/main/resources/application-prod.yml`
  - `modules/ndopify-server/src/main/resources/application.yml`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateOwnershipEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`
  - `modules/ndopify-server/src/test/resources/application-qa.yml`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/CancelMandateEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/SearchMandateEndpoint.sql`
- **Server — test-name renames (Task 4):**
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/customer/server/endpoint/GetCustomerEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt`
- **Partner Central — wording (Tasks 2, and the `AssignmentViewsTest` KDoc comment):**
  - `modules/ndopify-partner-central/src/main/assets/css/home.css`
  - `modules/ndopify-partner-central/src/main/assets/js/home.js`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`
  - `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-kind.html`
  - `modules/ndopify-partner-central/src/main/resources/templates/index.html`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt`
- **Partner Central — test-name renames (Task 5; `AssignmentViewsTest.kt` and `HomeTemplateTest.kt` already carry #813's merged copy edits):**
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentControllerTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- **Demo — wording (Task 3):**
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpoints.kt`
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoMandates.kt`
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/Personas.kt`
- **Demo — test-name renames (Task 6):**
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/CustomerEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandateEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandatePageReadsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/world/DemoMandatesTest.kt`
- **New tests:**
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt` (Tasks 1, 4)
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/AssignmentWordingTest.kt` (Tasks 2, 5)
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/AssignmentWordingTest.kt` (Tasks 3, 6)
- **Untouched:** `ndopify-dto`, `ndopify-web`, `ndopify-web-core`, `ndopify-esignature`, `ndopify-cli`;
  `AgentStats.kt`, `AgentStatsPeriod.kt`, `AgentStatsService.kt`, `AgentStatsOfferCount` and
  `countByAgentIdAndStatusInSince` KDoc in `AssignmentRepository.kt`, Partner Central's `PerformanceRules`,
  `PerformanceViews`, `AgentStatsSummaryViews` and `PerformanceRulesTest` (#815); the offer domain
  (`offer/server/**`, `ui/offer/**`, `offer/*.mjml`, `Offer*` DTO/entity/test names); `UNDER_OFFER` and
  `Under offer` wording; French UI copy; `GLOSSARY.md`; `PRODUCT.md`; `modules/ndopify-partner-central/AGENTS.md`;
  prototypes; every identifier, wire name, log message/key, config key and test assertion.

## Global Constraints

- The glossary calls one dispatch of a Mandate to one Agent an **Assignment** (*Attribution*) and a Buyer's signed
  proposal on a published Property an **Offer** (*Offre*). A comment, KDoc, doc or test name that describes a
  mandate's dispatch says assignment, never an offer; verb uses (`offers a mandate`, `is offered to`, `re-offered`,
  `nothing offered`, `offered again`) and the `offered-to` parameter stay as they are (DOC-3, DOC-4).
- Wording only (KISS-1, YAGNI-1): no identifier, wire name, log message or log key, config key, model attribute,
  route, UI string, fixture value or test assertion changes. Concretely, these stay as they are: `MandateOfferBotlet`,
  `MandateOfferMailet`, `AssignmentOfferNotifier`, `TelegramOfferCallback`, `sendOfferNotification`,
  `OfferSource`, `offered-to`/`offeredTo`, `OFFER_SENT`, `NO_OFFER`, the `offers` KV field and the
  `"No offers for agent …"`/`"Offer $id …"` log messages, `max-reoffers`, `ndopify.offer.*`, `offerCount`,
  `urgentOfferCount`, `liveOfferCount`, the `offers` model attribute, `[offers]` KDoc links and the private
  `offers()`/`offered()` helpers (API-3, YAGNI-1).
- The agent-stats read model is #815's, not this story's: leave `AgentStats*`, `AgentStatsOfferCount`'s KDoc and
  `countByAgentIdAndStatusInSince`'s KDoc, Partner Central's `Performance*` files and `PerformanceRulesTest`
  untouched (YAGNI-1). Real Offer text (§every `Offer*` class, `ui/offer/**`, `offer/*.mjml`, buyer/owner offer
  pages, `UNDER_OFFER`) stays untouched too.
- Only comments, KDoc, docs, template/JS/CSS comments, YAML/SQL comments and test function names change. Renamed
  test functions keep their annotations, parameters and bodies; no name collides with another test in its class;
  existing `AC<n>` labels (AC1, AC2, AC3, AC7, AC8) keep their numbers (TDD-7).
- Each acceptance criterion has a test named after its label in the repository's unit tests, using `kotlin.test`
  and reading the source files as text (TDD-2, TDD-3, TDD-8). The wording tests are in-process source checks; they
  need no fake or seam (DEEP-5).
- Every module gate passes: `mvn -pl modules/<module> -am verify` (the server's endpoint tests need the local MySQL
  and SMTP described in `modules/ndopify-server/AGENTS.md`). README edits are targeted so its CI badge block stays
  intact. `modules/ndopify-partner-central/AGENTS.md` is not edited.

## Review Focus

- **An assignment-context "offer" the audit missed**: the wording tests pin the exact listed pairs only; grep the
  three modules for `offer` in comments/KDoc/docs/test names and confirm every remaining hit is a verb use
  (`offered to`, `nothing offered`, `re-offered`), an identifier/wire/log/config/UI string, real Offer wording, or
  the #815 stats model.
- **An identifier, wire name, log message/key or config key renamed by accident** — especially `MandateOfferBotlet`,
  `AssignmentOfferNotifier`, `sendOfferNotification`, `offered-to`, `OfferSource`, `OFFER_SENT`, `NO_OFFER`,
  `max-reoffers`, `offerCount`/`urgentOfferCount`/`liveOfferCount`, the `offers` model attribute or an Assertion
  string (`"Offered"` fixture comment values); only prose and `fun` test names move.
- **A renamed test breaks selection or duplicates a name** — keep the `@Test` annotation and body, keep the exact
  new name from the table, and keep the existing `AC<n>` prefixes on `MandateOfferBotletTest`,
  `AssignmentEndpointsTest`, `DemoMandatesTest`, `CustomerEndpointsTest`, `MandateEndpointsTest` and
  `MandatePageReadsTest`.
- **#813 merged on the default branch**: #813 is closed (merged in PR #825 at `88fc2f25c`); its copy assertions are
  already in `AssignmentViewsTest.kt` (`Propriétaire` at line 116) and `HomeTemplateTest.kt` (`Propriétaire · Maison`
  at line 523), and it renamed no test function. Apply Tasks 2 and 5 on top of the default branch as it is now, do
  not undo its copy edits; every quoted line number and phrase was re-verified against `88fc2f25c` (none shifted).
- **Real Offer / stats boundary**: `AgentStats*`, `AssignmentRepository.AgentStatsOfferCount` and
  `countByAgentIdAndStatusInSince` KDoc, `PerformanceRulesTest`, every `Offer*` class/template/mail/bot and
  `ui/offer/**` stay byte-for-byte untouched; do not change `GLOSSARY.md` or `PRODUCT.md`.
- **Test scanning itself**: `AssignmentWordingTest` resolves paths with `File("../..", path)` from the module
  directory (surefire's working directory), reads only the files the task lists, and must fail before that task's
  edits and pass after. Do not add a generic repo-wide "offer" regex: real Offers and verb uses legitimately
  contain the word.

---

### Task 1: Server wording and the AC1 test

**Files:**
- Modify (comments/KDoc/docs/config/fixture comments):
  - `modules/ndopify-server/README.md`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AssignmentEntity.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentAcceptedEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateEventListener.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchHours.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/endpoint/OpsEndpoint.kt`
  - `modules/ndopify-server/src/main/resources/application-prod.yml`
  - `modules/ndopify-server/src/main/resources/application.yml`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateOwnershipEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`
  - `modules/ndopify-server/src/test/resources/application-qa.yml`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/CancelMandateEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql`
  - `modules/ndopify-server/src/test/resources/db/test/mandate/SearchMandateEndpoint.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt`

**Interfaces:**
- No production interface changes: comments, KDoc, resource comments and fixture comments only. The new
  `AssignmentWordingTest` reads source files as text through `java.io.File` (in-process, no fake needed, DEEP-5);
  it produces no production API.

- [ ] **Step 1: Write the failing `AssignmentWordingTest` (AC1)**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt`:

```kotlin
package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the wording of a mandate's dispatch: the glossary's **Assignment**, never an "offer" (an Offer is a buyer's
 * proposal on a property). Reads the repository's own comments, KDoc, docs, configuration comments, fixture
 * comments and test names; none of these is deployed, so nothing on TEST can check them.
 */
class AssignmentWordingTest {
    private data class Wording(val file: String, val before: String, val after: String)

    private fun assertWording(cases: List<Wording>) {
        cases.forEach { case ->
            val text = File("../..", case.file).readText()
            assertFalse(text.contains(case.before), "${case.file} still says: ${case.before}")
            assertTrue(text.contains(case.after), "${case.file} does not say: ${case.after}")
        }
    }

    @Test
    fun `AC1 - server comments, KDoc, config comments and docs use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table, paths repo-root relative
            ),
        )
    }
}
```

Encode every `old ==> new` row of the Step 3 table as a `Wording(path, old, new)` entry in the AC1 test, with the
full repo-root-relative path from each `# <path>` header (escape Kotlin string quotes as needed). A row whose
`old` occurs twice in its file must still leave no occurrence behind.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `modules/ndopify-server/README.md still says: re-dispatches offers.` (the first old phrase is still
in the source).

- [ ] **Step 3: Apply the server wording changes**

Replace each `old` with its `new` in the file above it (the `L…` prefix is the line number on `main` at `88fc2f25c`,
verified for every row; match by the quoted text if lines moved). Change nothing outside the quoted text.

```text
# modules/ndopify-server/README.md
L26  re-dispatches offers.  ==>  re-dispatches assignments.
L83  KYC status, mandate offers  ==>  KYC status, mandate
L84  and assignments, contracts to sign  ==>  assignments, contracts to sign

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt
L16  offer's expiry. The offer stays short on purpose  ==>  assignment's expiry. The assignment stays short on purpose
L18  which answer the offer, then a  ==>  which answer the assignment, then a
L19  to the offer's card on Partner Central's home page  ==>  to the assignment's card on Partner Central's home page

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt
L21  Answers an offer from the chat: the tap  ==>  Answers an assignment from the chat: the tap
L22  then edits the offer's message with the outcome.  ==>  then edits the assignment's message with the outcome.
L25  only ever answers the offer of that agent  ==>  only ever answers the assignment of that agent
L26  an unknown assignment or another agent's offer changes nothing  ==>  an unknown assignment or another agent's assignment changes nothing
L88  mandate cancelled: the offer's buttons go  ==>  mandate cancelled: the assignment's buttons go

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt
L4  The `callback_data` of an offer's buttons  ==>  The `callback_data` of an assignment's buttons

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt
L15  /** Number of offers of an agent in a given status. */  ==>  /** Number of assignments of an agent in a given status. */
L44  /** The offer's rank among its mandate's offers: 1 for the first. */  ==>  /** The assignment's rank among its mandate's assignments: 1 for the first. */

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt
L144  without an offer in [assignmentStatus] (ex: waiting for an agent, without a PENDING offer:  ==>  without an assignment in [assignmentStatus] (ex: waiting for an agent, without a PENDING assignment:

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AssignmentEntity.kt
L38  2 concurrent transitions of the same offer  ==>  2 concurrent transitions of the same assignment

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AssignmentEndpoints.kt
L25  // Ex: an agent's pending offers: GET /v1/assignments?agent-id=12&status=PENDING  ==>  // Ex: an agent's pending assignments: GET /v1/assignments?agent-id=12&status=PENDING
L52  // Expires the offer now, even before its TTL; the mandate goes to the next agent after commit  ==>  // Expires the assignment now, even before its TTL; the mandate goes to the next agent after commit

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt
L116  // The assigned agent or an admin; never the customer nor the offered agent  ==>  // The assigned agent or an admin; never the customer nor the pending assignment's agent
L151  // it already has a PENDING offer  ==>  // it already has a PENDING assignment

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentAcceptedEvent.kt
L4  once the agent accepted the offer and the mandate is  ==>  once the agent accepted the assignment and the mandate is

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt
L6  when a PENDING offer is DECLINED (or EXPIRED)  ==>  when a PENDING assignment is DECLINED (or EXPIRED)
L9  offer's new status, DECLINED or EXPIRED  ==>  assignment's new status, DECLINED or EXPIRED

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt
L19  Offers the mandate of a declined or expired offer to the next agent, once the offer is committed  ==>  Offers the mandate of a declined or expired assignment to the next agent, once the assignment is committed
L53  once the offer is committed, so nothing goes  ==>  once the assignment is committed, so nothing goes

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateEventListener.kt
L19  The offer runs on an executor thread once the mandate is committed  ==>  The dispatch runs on an executor thread once the mandate is committed

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt
L21  Its offers expired `manual-after-expirations` times  ==>  Its assignments expired `manual-after-expirations` times

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/job/MandateJobs.kt
L27  /** Expires the offers past their TTL; their mandates go to the next agent. */  ==>  /** Expires the assignments past their TTL; their mandates go to the next agent. */
L31  /** Offers the mandates waiting without an offer: came at night (first run after it), or had no candidate yet. */  ==>  /** Offers the mandates waiting without an assignment: came at night (first run after it), or had no candidate yet. */

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt
L4  Where an agent answered an offer from  ==>  Where an agent answered an assignment from
L4  a tap on the Telegram offer's buttons  ==>  a tap on the Telegram assignment's buttons

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessService.kt
L13  Who may read an assignment (a mandate's offer to an agent), which is the offer's agent or an admin  ==>  Who may read an assignment, which is the assignment's agent or an admin
L24  is the offer's, with a null party id  ==>  is the assignment's, with a null party id
L55  restricted to its own offers (`agent-id` forced)  ==>  restricted to its own assignments (`agent-id` forced)

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt
L11  Writes the lines of an offer's life after the dispatch  ==>  Writes the lines of an assignment's life after the dispatch
L38  (a batch job's offers)  ==>  (a batch job's assignments)

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt
L15,43  an offer is never lost  ==>  an assignment is never lost
L16  the offer's own deadline and re-dispatch  ==>  the assignment's own deadline and re-dispatch

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt
L57  an agent's inbox shows its latest offers on top  ==>  an agent's inbox shows its latest assignments on top
L89  Accepts an offer on behalf of its agent.  ==>  Accepts an assignment on behalf of its agent.
L92  for another agent's offer → 409  ==>  for another agent's assignment → 409
L97  nothing about the offer. Once saved  ==>  nothing about the assignment. Once saved
L98  how many offers it took  ==>  how many assignments it took
L154  Declines an offer on behalf of its agent  ==>  Declines an assignment on behalf of its agent
L163  Expires a PENDING offer now, even before its TTL  ==>  Expires a PENDING assignment now, even before its TTL
L171  Expires the PENDING offers past their TTL  ==>  Expires the PENDING assignments past their TTL
L172  so one failing offer doesn't roll back the others. Each offer logs its own  ==>  so one failing assignment doesn't roll back the others. Each assignment logs its own
L194  waiting for an agent without a PENDING offer  ==>  waiting for an agent without a PENDING assignment
L282  counts this offer too  ==>  counts this assignment too
L318  someone else's offer is refused  ==>  someone else's assignment is refused

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchHours.kt
L12  no offer is made at night, and an offer's TTL only runs during the day  ==>  no assignment is made at night, and an assignment's TTL only runs during the day

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt
L6  Why [MandateDispatcher.dispatch] made no offer.  ==>  Why [MandateDispatcher.dispatch] made no assignment.
L22  let an offer on the mandate expire  ==>  let an assignment on the mandate expire
L36  found the offered agent: the ranking  ==>  found the assignment's agent: the ranking
L37  whose offer on the mandate expired  ==>  whose assignment on the mandate expired
L78  The PENDING offer, or null when nothing was offered.  ==>  The PENDING assignment, or null when nothing was offered.

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt
L117  restricted to its own mandates, or to those offered  ==>  restricted to its own mandates, or to those
L118  to it (`offered-to`, PENDING offers: the ones [ensureCanRead] lets it see). 403 if it asks for another agent's.  ==>  dispatched to it (`offered-to`, PENDING assignments: the ones [ensureCanRead] lets it see). 403 if it asks for another agent's.

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt
L57  source=fallback_expired offers and their acceptance  ==>  source=fallback_expired assignments and their acceptance
L98  already has a pending offer, is moved to MANUAL_ASSIGNMENT  ==>  already has a pending assignment, is moved to MANUAL_ASSIGNMENT
L99  expired offers), it's night, or it has no candidate left (nobody new, and nobody whose offer expired at most  ==>  expired assignments), it's night, or it has no candidate left (nobody new, and nobody whose assignment expired at most
L106  instead of only the offer. Called by  ==>  instead of only the assignment. Called by
L134  Offers that keep expiring (all agents together)  ==>  Assignments that keep expiring (all agents together)
L135  never while an offer is pending (ALREADY_PENDING above)  ==>  never while an assignment is pending (ALREADY_PENDING above)
L150  No offer at night, in the tenant's time zone  ==>  No assignment at night, in the tenant's time zone
L162  An expired offer isn't a refusal  ==>  An expired assignment isn't a refusal
L175  whose offer expired most recently  ==>  whose assignment expired most recently
L176  Each re-offer that expires counts toward manual-after-expirations  ==>  Each re-assignment that expires counts toward manual-after-expirations
L231  On offer, not on accept: an agent who ignores offers still moves down the rotation  ==>  On assignment, not on accept: an agent who ignores assignments still moves down the rotation
L362  at capacity or too many offers, it's dropped  ==>  at capacity or too many assignments, it's dropped
L366  The fallback's candidate: the agents whose offer on the mandate expired  ==>  The fallback's candidate: the agents whose assignment on the mandate expired
L433  Offers still unanswered: not flooded with more  ==>  Assignments still unanswered: not flooded with more
L490  0 right after an offer, back to 1 after FAIRNESS_WINDOW_HOURS  ==>  0 right after an assignment, back to 1 after FAIRNESS_WINDOW_HOURS
L504  PENDING offers aren't answered yet  ==>  PENDING assignments aren't answered yet

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt
L130  whatever its other offers  ==>  whatever its other assignments
L732  Its PENDING offer, if any, is expired  ==>  Its PENDING assignment, if any, is expired

# modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/endpoint/OpsEndpoint.kt
L4  expiring an offer by hand  ==>  expiring an assignment by hand

# modules/ndopify-server/src/main/resources/application-prod.yml
L84  # Every hour: offers past their TTL go to the next agent  ==>  # Every hour: assignments past their TTL go to the next agent

# modules/ndopify-server/src/main/resources/application.yml
L356  to accept an offer  ==>  to accept its assignment
L358  An agent with 3 offers unanswered  ==>  An agent with 3 assignments unanswered
L362  After 3 expired offers (any agents)  ==>  After 3 expired assignments (any agents)
L363  whose offer expired most recently  ==>  whose assignment expired most recently
L366  # No offer, and the TTL is paused  ==>  # No assignment, and the TTL is paused
L370  cron: "0 */15 * * * ?"     # Every 15 minutes: offers past their TTL go to the next agent  ==>  cron: "0 */15 * * * ?"     # Every 15 minutes: assignments past their TTL go to the next agent

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepositoryTest.kt
L45  // PENDING offer  ==>  // PENDING assignment
L46  // DECLINED offer only  ==>  // DECLINED assignment only
L61  // Agent 20: offers 1, 4 PENDING, 3 ACCEPTED. Agent 30: offer 2 PENDING, 5 DECLINED  ==>  // Agent 20: assignments 1, 4 PENDING, 3 ACCEPTED. Agent 30: assignment 2 PENDING, 5 DECLINED

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt
L112,162  // no new PENDING offer  ==>  // no new PENDING assignment
L189  // the offer e-mail runs on another thread  ==>  // the assignment e-mail runs on another thread

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt
L61  agent 30, whose offer just expired, is offered it again  ==>  agent 30, whose assignment just expired, is offered it again

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt
L104  Agent 30, only offered mandate 3  ==>  Agent 30, only pending assignment on mandate 3

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateOwnershipEndpointTest.kt
L21  never the customer nor the offered agent.  ==>  never the customer nor the pending assignment's agent.

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt
L30  // Admin, but for user 16: agent 30, offered mandate 1  ==>  // Admin, but for user 16: agent 30, pending assignment on mandate 1

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt
L102  // --- Created: offer notification  ==>  // --- Created: assignment notification

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt
L83  its 2nd offer, after a decline  ==>  its 2nd assignment, after a decline
L188  // Counted after the save, so the offer just expired is included  ==>  // Counted after the save, so the assignment just expired is included

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt
L68  // Agent 30, PENDING offer: may read the mandate  ==>  // Agent 30, PENDING assignment: may read the mandate

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
L720  // --- The offer  ==>  // --- The assignment
L899  // --- Manual assignment after expired offers  ==>  // --- Manual assignment after expired assignments
L1100  // --- Fallback: offered again to the agents whose offer expired  ==>  // --- Fallback: offered again to the agents whose assignment expired

# modules/ndopify-server/src/test/resources/application-qa.yml
L99                  cron: "-" # Never on its own: a run mid-suite would expire the fixtures' offers. Tests call MandateJobs  ==>                  cron: "-" # Never on its own: a run mid-suite would expire the fixtures' assignments. Tests call MandateJobs

# modules/ndopify-server/src/test/resources/db/test/mandate/CancelMandateEndpoint.sql
L30  -- 1: waiting for an agent, with a PENDING offer   2: approved  ==>  -- 1: waiting for an agent, with a PENDING assignment   2: approved

# modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql
L25  -- 11: 3 expired offers   12: 2 expired offers and 1 declined, under the limit  ==>  -- 11: 3 expired assignments   12: 2 expired assignments and 1 declined, under the limit

# modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql
L36  -- 4, 5: expired offers of mandate 4   6: its 3rd offer, pending  ==>  -- 4, 5: expired assignments of mandate 4   6: its 3rd assignment, pending
L37  -- 51: agent 20 declined mandate 5   52: its offer to agent 30, the only agent left (agent 20 has 3 PENDING offers)  ==>  -- 51: agent 20 declined mandate 5   52: its assignment to agent 30, the only agent left (agent 20 has 3 PENDING assignments)

# modules/ndopify-server/src/test/resources/db/test/mandate/SearchMandateEndpoint.sql
L57  -- User 16: agent 30, offered mandate 1 (PENDING), whose customer is French (tenant: CM)  ==>  -- User 16: agent 30, pending assignment on mandate 1, whose customer is French (tenant: CM)
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — `BUILD SUCCESS`, one test run, no failures.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server
git commit -m "docs(server): call a mandate's dispatch an assignment in comments and docs" -m "Refs #816"
```

---

### Task 2: Partner Central wording and the AC2 test

**Files:**
- Modify (comments/KDoc/template/assets comments, including the `AssignmentViewsTest` KDoc comment):
  - `modules/ndopify-partner-central/src/main/assets/css/home.css`
  - `modules/ndopify-partner-central/src/main/assets/js/home.js`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt`
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`
  - `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-kind.html`
  - `modules/ndopify-partner-central/src/main/resources/templates/index.html`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/AssignmentWordingTest.kt`

**Interfaces:**
- No production interface changes: comments, KDoc, template/JS/CSS comments only. The new
  `AssignmentWordingTest` reads source files as text through `java.io.File` (in-process, no fake needed, DEEP-5).

- [ ] **Step 1: Write the failing `AssignmentWordingTest` (AC2)**

Create `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/AssignmentWordingTest.kt` with package
`com.wutsi.ndopify.npc`, the same `Wording` data class and `assertWording` helper as Task 1 (using
`File("../..", case.file)`), and:

```kotlin
    @Test
    fun `AC2 - partner central comments, KDoc, templates, assets and docs use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table
            ),
        )
    }
```

Encode every row of the Step 3 table as a `Wording` entry (repo-root-relative paths from the `# <path>` headers).
`AssignmentViewsTest.kt` and `HomeTemplateTest.kt` already carry #813's merged copy edits on the default branch (#813
renamed no test function); this task changes only the `AssignmentViewsTest` KDoc comment quoted in the table, leaving
#813's `Propriétaire` assertions intact.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the first old phrase is still present. (A clean build's `generate-resources` runs `npm ci` and
needs network, as `modules/ndopify-partner-central/AGENTS.md` says.)

- [ ] **Step 3: Apply the Partner Central wording changes**

Replace each `old` with its `new` in the file above it:

```text
# modules/ndopify-partner-central/src/main/assets/css/home.css
L306  #448: the offer's CTA row.  ==>  #448: the assignment's CTA row.
L456  On an offer card the badge sits on the title's line  ==>  On an assignment card the badge sits on the title's line
L468  offer card's CTA row, never in the mandate header  ==>  assignment card's CTA row, never in the mandate header

# modules/ndopify-partner-central/src/main/assets/js/home.js
L4  the time left of each offer counts down  ==>  the time left of each assignment counts down
L5  so a stale offer can't be posted;  ==>  so a stale assignment can't be posted;

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt
L14  the offers of a mandate to an agent.  ==>  the assignments of a mandate to an agent.
L15  Accept and decline are only for the offer's agent  ==>  Accept and decline are only for the assignment's agent
L27  The agent's open offers, newest first.  ==>  The agent's open assignments, newest first.
L37  The offer, for its mandate id.  ==>  The assignment, for its mandate id.
L37  answers it only to the offer's agent  ==>  answers it only to the assignment's agent
L56  The mandate's accepted offer, if it was assigned through one.  ==>  The mandate's accepted assignment, if it was assigned through one.

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt
L129  The mandates offered to the agent (a PENDING offer), in one call.  ==>  The mandates offered to the agent (a PENDING assignment), in one call.

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt
L15  Accepting or declining an offer of the Espace agent.  ==>  Accepting or declining an assignment of the Espace agent.
L17  Accepting reads the offer first for its mandate id  ==>  Accepting reads the assignment first for its mandate id
L18  must not consume the offer — a failed  ==>  must not consume the assignment — a failed
L20  [FAILED]) on the offers, `MandateController.OUTCOME`  ==>  [FAILED]) on the assignments, `MandateController.OUTCOME`
L22  only lets the offer's agent (from the token) act on it  ==>  only lets the assignment's agent (from the token) act on it
L23  * offer that's no longer open (expired  ==>  * assignment that's no longer open (expired
L74  The outcome for a call that failed on offer [id]: [CLOSED] when the offer is no longer open  ==>  The outcome for a call that failed on assignment [id]: [CLOSED] when the assignment is no longer open
L86  The outcome shows at the top of the offers, below the profile  ==>  The outcome shows at the top of the assignments, below the profile

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentView.kt
L6  An offer, as its card on the Espace agent shows it.  ==>  An assignment, as its card on the Espace agent shows it.

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViews.kt
L13  Builds the offers' cards of the Espace agent  ==>  Builds the assignments' cards of the Espace agent

# modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt
L193  for one of the listed offers only. A String,  ==>  for one of the listed assignments only. A String,
L265  The agent's PENDING offers still open, soonest expiry first  ==>  The agent's PENDING assignments still open, soonest expiry first
L277  The mandates of [open] offers (one search for all of them)  ==>  The mandates of [open] assignments (one search for all of them)
L278  An offer whose mandate isn't returned  ==>  An assignment whose mandate isn't returned

# modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-kind.html
L5  the Espace agent's offer and mandate cards  ==>  the Espace agent's assignment and mandate cards

# modules/ndopify-partner-central/src/main/resources/templates/index.html
L8  no section without any offer, nor an outcome  ==>  no section without any assignment, nor an outcome
L11  "assignments" are the offers (AssignmentView)  ==>  "assignments" are the assignments (AssignmentView)
L12  the id of the offer whose decline confirmation  ==>  the id of the assignment whose decline confirmation

# modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt
L34  /** An offer of [MANDATE] to the agent of ProfileFixtures  ==>  /** An assignment of [MANDATE] to the agent of ProfileFixtures
```

- [ ] **Step 4: Run the test to verify it passes**

Run the same command as Step 2. Expected: PASS — `BUILD SUCCESS`, one test run, no failures.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central
git commit -m "docs(npc): call a mandate's dispatch an assignment in comments and docs" -m "Refs #816"
```

---

### Task 3: Demo wording and the AC3 test

**Files:**
- Modify (comments/KDoc):
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpoints.kt`
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoMandates.kt`
  - `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/Personas.kt`
- Create: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/AssignmentWordingTest.kt`

**Interfaces:**
- No production interface changes: comments/KDoc only. The new `AssignmentWordingTest` reads source files as text
  through `java.io.File` (in-process, no fake needed, DEEP-5).

- [ ] **Step 1: Write the failing `AssignmentWordingTest` (AC3)**

Create `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/AssignmentWordingTest.kt` with package
`com.wutsi.ndopify.demo`, the same `Wording` data class and `assertWording` helper (using
`File("../..", case.file)`), and:

```kotlin
    @Test
    fun `AC3 - demo comments and KDoc use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table
            ),
        )
    }
```

Encode every row of the Step 3 table as a `Wording` entry.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the first old phrase is still present.

- [ ] **Step 3: Apply the demo wording changes**

Replace each `old` with its `new` in the file above it:

```text
# modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpoints.kt
L15  The offers of a mandate to an agent (`/v1/assignments`)  ==>  The assignments of a mandate to an agent (`/v1/assignments`)
L20  the offer stays pending, and a restart brings back the same world  ==>  the assignment stays pending, and a restart brings back the same world

# modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoMandates.kt
L39  its customers, its mandates, their offers to agents (assignments),  ==>  its customers, its mandates, their assignments to agents,
L64  * offer pending. Who may read what is decided by the endpoints  ==>  * assignment pending. Who may read what is decided by the endpoints
L128  /** The offer's life: it expires within a day of the start  ==>  /** The assignment's life: it expires within a day of the start
L545  /** The offer the mandate was assigned through, accepted the day after it was made. */  ==>  /** The assignment the mandate was assigned through, accepted the day after it was made. */

# modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/Personas.kt
L20  whose offer, mandates and contracts are in [DemoMandates]  ==>  whose assignment, mandates and contracts are in [DemoMandates]
```

- [ ] **Step 4: Run the test to verify it passes**

Run the same command as Step 2. Expected: PASS — `BUILD SUCCESS`, one test run, no failures.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-demo
git commit -m "docs(demo): call a mandate's dispatch an assignment in comments and docs" -m "Refs #816"
```

---

### Task 4: Server test names and the server AC4 test

**Files:**
- Modify (test function names only):
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/customer/server/endpoint/GetCustomerEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt`

**Interfaces:**
- No interface changes: test function names only. The AC4 test reuses `Wording`/`assertWording` from Task 1.

- [ ] **Step 1: Add the failing server AC4 test**

Append to `AssignmentWordingTest` in `ndopify-server`:

```kotlin
    @Test
    fun `AC4 - server test names use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table
            ),
        )
    }
```

Encode every row of the Step 3 table as a `Wording` entry (repo-root-relative `# <path>` headers).

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the AC4 test reports the first old test name still present.

- [ ] **Step 3: Rename the server test functions**

Replace each `old` with its `new` in the file above it; change nothing else in the test bodies, annotations or
fixtures:

```text
# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/customer/server/endpoint/GetCustomerEndpointTest.kt
L52  fun `offered agent - forbidden`()  ==>  fun `pending assignment's agent - forbidden`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt
L55  fun `AC3 - a mandate offer sends the event line, the mandate line, the purchase detail and the expiry`()  ==>  fun `AC3 - a mandate's assignment sends the event line, the mandate line, the purchase detail and the expiry`()
L80  fun `AC1 - the mandate offer stays a plain text message with its callback rows`()  ==>  fun `AC1 - a mandate's assignment stays a plain text message with its callback rows`()
L97  fun `the offer's third button opens its card on Partner Central`()  ==>  fun `the assignment's third button opens its card on Partner Central`()
L114  fun `a land purchase offer carries its financing and its documents`()  ==>  fun `a land purchase assignment carries its financing and its documents`()
L184  fun `a listing offer is short - no details line and no ownership documents`()  ==>  fun `a listing assignment is short - no details line and no ownership documents`()
L213  fun `a building sale offer is short too`()  ==>  fun `a building sale assignment is short too`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt
L115  fun `accept answers the offer and edits it with the mandate link`()  ==>  fun `accept answers the assignment and edits it with the mandate link`()
L142  fun `decline answers the offer and edits the message, without a button`()  ==>  fun `decline answers the assignment and edits the message, without a button`()
L153  fun `an offer that is no longer pending says so and drops the buttons`()  ==>  fun `an assignment that is no longer pending says so and drops the buttons`()
L168  fun `another agent's offer changes nothing and reveals nothing`()  ==>  fun `another agent's assignment changes nothing and reveals nothing`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt
L98  fun `offer of another agent`()  ==>  fun `assignment of another agent`()
L108  fun `offer of another agent no longer pending is forbidden, not conflict`()  ==>  fun `assignment of another agent no longer pending is forbidden, not conflict`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateEndpointTest.kt
L100  fun `the pending offer is expired`()  ==>  fun `the pending assignment is expired`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DeclineAssignmentEndpointTest.kt
L97  fun `offer of another agent`()  ==>  fun `assignment of another agent`()
L106  fun `offer of another agent no longer pending is forbidden, not conflict`()  ==>  fun `assignment of another agent no longer pending is forbidden, not conflict`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt
L60  fun `the agent is e-mailed the offer`()  ==>  fun `the agent is e-mailed the assignment`()
L107  fun `too many expired offers - moved to manual assignment`()  ==>  fun `too many expired assignments - moved to manual assignment`()
L119  fun `expired and declined offers under the limit - offered`()  ==>  fun `expired and declined assignments under the limit - offered`()
L135  fun `nobody new left - offered again to the agent whose offer expired`()  ==>  fun `nobody new left - offered again to the agent whose assignment expired`()
L157  fun `re-offers used up - nothing offered`()  ==>  fun `re-assignments used up - nothing offered`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt
L71  fun `the third expired offer - moved to manual assignment`()  ==>  fun `the third expired assignment - moved to manual assignment`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt
L103  fun `hides the nationality from the offered agent`()  ==>  fun `hides the nationality from the pending assignment's agent`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt
L38  fun `agent gets the mandate offered to it`()  ==>  fun `agent gets the mandate of its pending assignment`()
L97  fun `agent searches the mandates offered to it`()  ==>  fun `agent searches the mandates of its pending assignments`()
L104  fun `agent can't search the mandates offered to another agent`()  ==>  fun `agent can't search the mandates of another agent's pending assignments`()
L110  fun `admin searches the mandates offered to an agent`()  ==>  fun `admin searches the mandates of an agent's pending assignments`()
L143  fun `agent can't update the mandate offered to it`()  ==>  fun `agent can't update the mandate of its pending assignment`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt
L141  fun `a used link - 409, and no second offer`()  ==>  fun `a used link - 409, and no second assignment`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt
L63  fun `closed - a declined offer's re-dispatch logs closed_status next to new_assignment_id`()  ==>  fun `closed - a declined assignment's re-dispatch logs closed_status next to new_assignment_id`()
L77  fun `closed - an expired offer's re-dispatch logs closed_status=EXPIRED`()  ==>  fun `closed - an expired assignment's re-dispatch logs closed_status=EXPIRED`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt
L59  fun offer()  ==>  fun assignment()
L70  fun `offer of a sale - the owner wants to sell`()  ==>  fun `assignment of a sale - the owner wants to sell`()
L79  fun `offer without area nor availability`()  ==>  fun `assignment without area nor availability`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt
L108  fun `send the offer to the agent`()  ==>  fun `send the assignment to the agent`()
L150  fun `the offer opens the agent's conversation`()  ==>  fun `the assignment opens the agent's conversation`()
L163  fun `a later offer e-mail continues the conversation`()  ==>  fun `a later assignment e-mail continues the conversation`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt
L81  fun `an offer without ownership documents has no document line`()  ==>  fun `an assignment without ownership documents has no document line`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentAccessServiceTest.kt
L42  fun `the offer's agent may read it`()  ==>  fun `the assignment's agent may read it`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt
L131  fun `expireDue - the offers past their TTL are expired, and their mandate re-dispatched`()  ==>  fun `expireDue - the assignments past their TTL are expired, and their mandate re-dispatched`()
L146  fun `expireDue - a failing offer doesn't stop the others`()  ==>  fun `expireDue - a failing assignment doesn't stop the others`()
L171  fun `expireDue - logs EXPIRED per offer with overdue_minutes and agent_expired_on_mandate`()  ==>  fun `expireDue - logs EXPIRED per assignment with overdue_minutes and agent_expired_on_mandate`()
L248  fun `sendOfferNotification - a pending offer goes to the notifier`()  ==>  fun `sendOfferNotification - a pending assignment goes to the notifier`()
L260  fun `sendOfferNotification - a closed offer is not notified`()  ==>  fun `sendOfferNotification - a closed assignment is not notified`()
L269  fun `sendOfferNotification - a non-pending offer logs NOTIFY_SKIPPED at DEBUG`()  ==>  fun `sendOfferNotification - a non-pending assignment logs NOTIFY_SKIPPED at DEBUG`()
L281  fun `sendAssignedEmail - a non-accepted offer logs NOTIFY_SKIPPED at DEBUG`()  ==>  fun `sendAssignedEmail - a non-accepted assignment logs NOTIFY_SKIPPED at DEBUG`()
L293  fun `acceptForAgent - accepts the offer of that agent`()  ==>  fun `acceptForAgent - accepts the assignment of that agent`()
L303  fun `acceptForAgent - another agent's offer is forbidden, before the status`()  ==>  fun `acceptForAgent - another agent's assignment is forbidden, before the status`()
L313  fun `acceptForAgent - an offer past its TTL is not pending`()  ==>  fun `acceptForAgent - an assignment past its TTL is not pending`()
L322  fun `declineForAgent - declines the offer of that agent`()  ==>  fun `declineForAgent - declines the assignment of that agent`()
L347  fun `acceptForAgent - logs ASSIGNED with the mandate's offer counts`()  ==>  fun `acceptForAgent - logs ASSIGNED with the mandate's assignment counts`()
L392  fun `an answer to a declined offer logs reason=ALREADY_DECLINED, even past the TTL`()  ==>  fun `an answer to a declined assignment logs reason=ALREADY_DECLINED, even past the TTL`()
L407  fun `accepting an offer whose mandate is cancelled logs reason=MANDATE_CANCELLED`()  ==>  fun `accepting an assignment whose mandate is cancelled logs reason=MANDATE_CANCELLED`()
L423  fun `another agent's offer logs no ANSWER_REFUSED and no assignment field`()  ==>  fun `another agent's assignment logs no ANSWER_REFUSED and no assignment field`()
L437  fun `a forced expiry of a non-pending offer logs no ANSWER_REFUSED`()  ==>  fun `a forced expiry of a non-pending assignment logs no ANSWER_REFUSED`()
L449  fun `dispatchPending - the mandates waiting without an offer are dispatched`()  ==>  fun `dispatchPending - the mandates waiting without an assignment are dispatched`()
L476  fun `dispatchPending - the mandates without an offer are not counted`()  ==>  fun `dispatchPending - the mandates without an assignment are not counted`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
L434  fun `candidates - an agent with too many offers unanswered is excluded`()  ==>  fun `candidates - an agent with too many assignments unanswered is excluded`()
L442  fun `candidates - one offer below the max unanswered - still a candidate`()  ==>  fun `candidates - one assignment below the max unanswered - still a candidate`()
L450  fun `candidates - only the unanswered offers count, not the answered nor ignored ones`()  ==>  fun `candidates - only the unanswered assignments count, not the answered nor ignored ones`()
L458  fun `candidates - every agent with too many offers unanswered - nothing offered`()  ==>  fun `candidates - every agent with too many assignments unanswered - nothing offered`()
L649  fun `responsiveness - ignored offers count as unanswered ones`()  ==>  fun `responsiveness - ignored assignments count as unanswered ones`()
L657  fun `responsiveness - pending offers are not answered yet`()  ==>  fun `responsiveness - pending assignments are not answered yet`()
L723  fun `offer - the best scoring agent gets a PENDING offer for the TTL`()  ==>  fun `assignment - the best scoring agent gets a PENDING assignment for the TTL`()
L744  fun `offer - the agent moves down the rotation`()  ==>  fun `assignment - the agent moves down the rotation`()
L754  fun `offer - the agent is notified after commit`()  ==>  fun `assignment - the agent is notified after commit`()
L763  fun `offer - the mandate itself is not changed`()  ==>  fun `assignment - the mandate itself is not changed`()
L772  fun `offer - the TTL only runs during the day`()  ==>  fun `assignment - the TTL only runs during the day`()
L891  fun `manual - a pending offer is never interrupted`()  ==>  fun `manual - a pending assignment is never interrupted`()
L961  fun `max expirations - a pending offer is never interrupted`()  ==>  fun `max expirations - a pending assignment is never interrupted`()
L982  fun `dispatch result - too many expired offers`()  ==>  fun `dispatch result - too many expired assignments`()
L1012  fun `dispatch result - the mandate already has a pending offer`()  ==>  fun `dispatch result - the mandate already has a pending assignment`()
L1042  fun `dispatch result - an offer reports the excluded candidates`()  ==>  fun `dispatch result - an assignment reports the excluded candidates`()
L1078  fun `dispatch result - a declined agent with an expired offer is reported as DECLINED`()  ==>  fun `dispatch result - a declined agent with an expired assignment is reported as DECLINED`()
L1089  fun `dispatch result - capacity is reported before the pending offers`()  ==>  fun `dispatch result - capacity is reported before the pending assignments`()
L1196  fun `fallback - re-offers used up, the next expiry is offered`()  ==>  fun `fallback - re-assignments used up, the next expiry is offered`()
L1226  fun `fallback - the most recent expiry with too many offers unanswered is skipped`()  ==>  fun `fallback - the most recent expiry with too many assignments unanswered is skipped`()
L1278  fun `fallback - disabled, an agent past its re-offers is still reported as EXPIRED`()  ==>  fun `fallback - disabled, an agent past its re-assignments is still reported as EXPIRED`()
L1331  fun `fallback - a re-offer is logged with source=fallback_expired`()  ==>  fun `fallback - a re-assignment is logged with source=fallback_expired`()
L1346  fun `fallback - a first-pass offer is logged with source=primary`()  ==>  fun `fallback - a first-pass assignment is logged with source=primary`()

# modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramAssignmentCallbackEndpointTest.kt
L57  fun `accept answers the offer`()  ==>  fun `accept answers the assignment`()
L74  fun `a tap from another tenant's chat answers that tenant's offer`()  ==>  fun `a tap from another tenant's chat answers that tenant's assignment`()
L88  fun `a tap on an expired offer changes nothing`()  ==>  fun `a tap on an expired assignment changes nothing`()
```

- [ ] **Step 4: Run the server tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — AC1 and AC4 green. Then run the module gate:
`mvn -pl modules/ndopify-server -am verify`
Expected: PASS (endpoint tests need the local MySQL and SMTP described in `modules/ndopify-server/AGENTS.md`).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server
git commit -m "test(server): name assignments assignments in test names" -m "Refs #816"
```

---

### Task 5: Partner Central test names and the partner AC4 test

**Files:**
- Modify (test function names only):
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentControllerTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/AssignmentWordingTest.kt`

**Interfaces:**
- No interface changes: test function names only. The AC4 test reuses `Wording`/`assertWording` from Task 2.

- [ ] **Step 1: Add the failing partner AC4 test**

Append to `AssignmentWordingTest` in `ndopify-partner-central`:

```kotlin
    @Test
    fun `AC4 - partner central test names use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table
            ),
        )
    }
```

Encode every row of the Step 3 table as a `Wording` entry.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the AC4 test reports the first old test name still present.

- [ ] **Step 3: Rename the Partner Central test functions**

Replace each `old` with its `new` in the file above it. `AssignmentViewsTest.kt` and `HomeTemplateTest.kt` already
carry #813's merged copy assertions on the default branch; apply these renames on top of them, matching by the quoted
name (every line number was re-verified against `88fc2f25c`):

```text
# modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentControllerTest.kt
L61  fun `accept - a read that says the offer is gone does not accept it`()  ==>  fun `accept - a read that says the assignment is gone does not accept it`()
L74  fun `accept - an unreadable offer is an error and is not accepted`()  ==>  fun `accept - an unreadable assignment is an error and is not accepted`()
L111  fun `accept - unknown offer`()  ==>  fun `accept - unknown assignment`()

# modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt
L85  fun `a sale search's offer words the buyer`()  ==>  fun `a sale search's assignment words the buyer`()
L102  fun `a sale listing's offer words the seller`()  ==>  fun `a sale listing's assignment words the seller`()
L198  fun `a sale offer asks no furniture and no rooms for land`()  ==>  fun `a sale assignment asks no furniture and no rooms for land`()
L221  fun `an expat customer's offer`()  ==>  fun `an expat customer's assignment`()
L232  fun `the offer never carries the nationality`()  ==>  fun `the assignment never carries the nationality`()
L254  fun `expired offers are left out`()  ==>  fun `expired assignments are left out`()

# modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt
L342  fun `offers shown`()  ==>  fun `assignments shown`()
L360  fun `offers are sorted by expiry`()  ==>  fun `assignments are sorted by expiry`()
L395  fun `no offer`()  ==>  fun `no assignment`()
L403  fun `expired offer left out`()  ==>  fun `expired assignment left out`()
L414  fun `mandate not returned - the other offers still show`()  ==>  fun `mandate not returned - the other assignments still show`()
L425  fun `offers unavailable - page still shown`()  ==>  fun `assignments unavailable - page still shown`()
L436  fun `offered mandates unavailable - page still shown`()  ==>  fun `pending assignments' mandates unavailable - page still shown`()
L448  fun `location names unavailable - offers still shown`()  ==>  fun `location names unavailable - assignments still shown`()
L459  fun `not verified - no offers section`()  ==>  fun `not verified - no assignments section`()
L479  fun `decline confirmation - unknown offer ignored`()  ==>  fun `decline confirmation - unknown assignment ignored`()
L611  fun `location names fetched once for offers and mandates`()  ==>  fun `location names fetched once for assignments and mandates`()

# modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
L255  fun offer()  ==>  fun assignment()
L285  fun `offer card shows only the Expat badge`()  ==>  fun `assignment card shows only the Expat badge`()
L331  fun `offer card has no badge for a non-expat`()  ==>  fun `assignment card has no badge for a non-expat`()
L350  fun `urgent offer is marked and counted`()  ==>  fun `urgent assignment is marked and counted`()
L361  fun `offers are ordered by expiry`()  ==>  fun `assignments are ordered by expiry`()
L415  fun `no offer`()  ==>  fun `no assignment`()
L425  fun `no offer left - the outcome only`()  ==>  fun `no assignment left - the outcome only`()
L436  fun `offers unavailable`()  ==>  fun `assignments unavailable`()
L469  fun `an accepted outcome renders nothing on the offers`()  ==>  fun `an accepted outcome renders nothing on the assignments`()
```

- [ ] **Step 4: Run the Partner Central tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — AC2 and AC4 green. Then run the module gate:
`mvn -pl modules/ndopify-partner-central -am verify`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central
git commit -m "test(npc): name assignments assignments in test names" -m "Refs #816"
```

---

### Task 6: Demo test names, the demo AC4 test and the final gates

**Files:**
- Modify (test function names only):
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/CustomerEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandateEndpointsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandatePageReadsTest.kt`
  - `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/world/DemoMandatesTest.kt`
- Modify: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/AssignmentWordingTest.kt`

**Interfaces:**
- No interface changes: test function names only. The AC4 test reuses `Wording`/`assertWording` from Task 3.

- [ ] **Step 1: Add the failing demo AC4 test**

Append to `AssignmentWordingTest` in `ndopify-demo`:

```kotlin
    @Test
    fun `AC4 - demo test names use Assignment, not offer, for a mandate's dispatch`() {
        assertWording(
            listOf(
                // one Wording(file, before, after) per row of the Step 3 table
            ),
        )
    }
```

Encode every row of the Step 3 table as a `Wording` entry.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the AC4 test reports the first old test name still present.

- [ ] **Step 3: Rename the demo test functions**

Replace each `old` with its `new` in the file above it:

```text
# modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/AssignmentEndpointsTest.kt
L20  fun `AC2 - the busy agent's pending offer`()  ==>  fun `AC2 - the busy agent's pending assignment`()
L103  fun `AC7 - the empty personas still have no offer`()  ==>  fun `AC7 - the empty personas still have no assignment`()

# modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/CustomerEndpointsTest.kt
L24  fun `AC7 - the offered mandate's customer is not the busy agent's to read`()  ==>  fun `AC7 - the customer of a mandate with a pending assignment is not the busy agent's to read`()

# modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandateEndpointsTest.kt
L62  fun `AC2 - the offered mandate`()  ==>  fun `AC2 - the mandate with a pending assignment`()

# modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandatePageReadsTest.kt
L126  fun `AC3 - the offered mandate's page answers after an accept`()  ==>  fun `AC3 - the pending assignment's mandate page answers after an accept`()

# modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/world/DemoMandatesTest.kt
L101  fun `AC8 - the offered mandate has no agent and one pending assignment to the busy agent`()  ==>  fun `AC8 - the mandate waiting for an agent has no agent and one pending assignment to the busy agent`()
```

- [ ] **Step 4: Run the demo tests and all three module gates**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — AC3 and AC4 green. Then run the three gates:
`mvn -pl modules/ndopify-server -am verify && mvn -pl modules/ndopify-partner-central -am verify && mvn -pl modules/ndopify-demo -am verify`
Expected: PASS for all three (server endpoint tests need local MySQL and SMTP per `modules/ndopify-server/AGENTS.md`;
Partner Central's `generate-resources` needs network for `npm ci` on a clean run).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-demo
git commit -m "test(demo): name assignments assignments in test names" -m "Refs #816"
```

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `AssignmentWordingTest` in `ndopify-server`, test `AC1 - server comments, KDoc, config comments and docs use Assignment, not offer, for a mandate's dispatch` (Task 1) |
| AC2 | `AssignmentWordingTest` in `ndopify-partner-central`, test `AC2 - partner central comments, KDoc, templates, assets and docs use Assignment, not offer, for a mandate's dispatch` (Task 2) |
| AC3 | `AssignmentWordingTest` in `ndopify-demo`, test `AC3 - demo comments and KDoc use Assignment, not offer, for a mandate's dispatch` (Task 3) |
| AC4 | `AssignmentWordingTest` in each module: `AC4 - server test names…` (Task 4), `AC4 - partner central test names…` (Task 5), `AC4 - demo test names…` (Task 6) |

## QA

```yaml
- ac: AC1
  type: covered
  title: "Server comments, KDoc, config comments and docs use Assignment, not offer, for a mandate's dispatch"
  note: "Source wording is not deployed; the AC1 test in ndopify-server's AssignmentWordingTest pins every changed phrase, so a check on TEST adds nothing."
- ac: AC2
  type: covered
  title: "Partner Central comments, KDoc, templates, assets and docs use Assignment, not offer, for a mandate's dispatch"
  note: "Source wording is not deployed; the AC2 test in ndopify-partner-central's AssignmentWordingTest pins every changed phrase, so a check on TEST adds nothing."
- ac: AC3
  type: covered
  title: "Demo comments and KDoc use Assignment, not offer, for a mandate's dispatch"
  note: "Source wording is not deployed; the AC3 test in ndopify-demo's AssignmentWordingTest pins every changed phrase, so a check on TEST adds nothing."
- ac: AC4
  type: covered
  title: "Test names use Assignment, not offer, for a mandate's dispatch, keeping their AC labels"
  note: "Renamed tests run in the module suites; the AC4 test in each module's AssignmentWordingTest pins every renamed name and keeps the verb/offered-to names, so a check on TEST adds nothing."
```
