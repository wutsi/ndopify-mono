# Rename the six Assignment identifiers and correct the Offer KDocs — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #925 · **Epic:** none · **Blocked by:** none
**Base:** 3c22b843e87dd987745c6491514b7012281962e7
**Builds on:** none

**Goal:** `ndopify-server` names a mandate's Assignment an **Assignment**, not an "offer", in the six identifiers the
audit found, and the Offer KDoc it contradicts states the real withdrawal and accepted-offer rules. Messages,
e-mails, Telegram callback data, logs, configuration keys and API responses stay unchanged.

**Architecture:** Two independent, behaviour-preserving changes in `ndopify-server` (`OfferStatus`'s KDoc lives in
`ndopify-dto`): three Offer KDocs are corrected against the code (Task 1), and six identifiers of the mandate domain —
`OfferSource`, `AssignmentOfferNotifier`, `MandateOfferBotlet`, `MandateOfferMailet`, `TelegramOfferCallback` and
`AssignmentService.sendOfferNotification`, plus the `offerNotifier` field — are renamed with their files, classes,
imports, tests and `AssignmentWordingTest` references (Task 2). Three new `kotlin.test` checks pin the criterion: two
new server test classes and one renamed test method.

**Tech Stack:** Kotlin, Maven, JUnit 5 + `kotlin.test`, `java.io.File` source scans in unit tests. No new dependency,
no Spring context, no MySQL, no network.

**Spec:** [story #925](https://github.com/wutsi/ndopify-mono/issues/925) — its enriched body (acceptance criteria
AC1–AC3, dependencies, risks, assumptions, out of scope) is the design artifact. `UI: no`: no prototype, no page, no
endpoint, no UI copy and no API contract change.

## File Structure

- **Offer comments (Task 1):**
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt`
  - `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt`
  - Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/OfferCommentsTest.kt`
- **Renamed production files (Task 2, with `git mv`):**
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt`
    → `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentNotifier.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt`
    → `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/AssignmentBotlet.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt`
    → `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallback.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailet.kt`
    → `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/AssignmentMailet.kt`
- **Modified production files (Task 2):**
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt`
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt`
- **Renamed test files (Task 2, with `git mv`):**
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifierTest.kt`
    → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentNotifierTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt`
    → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/AssignmentBotletTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallbackTest.kt`
    → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt`
    → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/AssignmentMailetTest.kt`
- **Modified test files (Task 2):**
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateListingTemplateTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentServiceTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListenerTest.kt`
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`
- **New test (Task 2):**
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentIdentifierTest.kt`
- **Untouched:** `ndopify-sandbox`, `ndopify-mail`, `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`,
  `ndopify-web-core`, `ndopify-cli`; the `Offer*` DTO fields and enum values, `OfferWithdrawnEvent`, `OfferRepository`,
  `OfferSendService`'s other text, `OfferEndpoints`' other methods; template resources `/mail/mandate/offer.mjml` and
  `/mail/mandate/offer_listing.mjml`, the `offer_url` template variable and the French e-mail copy; log lines, log
  keys (`OFFER_SENT`, `NO_OFFER`, `offer_source`, `NOTIFY_SKIPPED`, `Telegram offer failed …`), config keys
  (`max-reoffers`, `ndopify.mandate.assignment.expired-fallback.max-reoffers`), Telegram callback data
  (`accept:<id>`, `decline:<id>`); `DispatchResult.Offered`, `CandidateRuleOut.MAX_REOFFERS`, the verb "offer" and
  `offered-to`; the test class/file `MandateOfferTemplateTest`, the local test helpers `offer(...)` / `offered(...)`,
  and `MandateAssignedMailet`; `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, prototypes and every non-server module.

## Global Constraints

- `GLOSSARY.md` calls one Dispatch of a Mandate to one Agent an **Assignment** (*Attribution*) and a Buyer's signed
  proposal on a published Property an **Offer** (*Offre*): the renamed identifiers use Assignment, real Offers keep
  Offer. Never edit `GLOSSARY.md`; use its terms in new names, comments and test names (DOC-4, YAGNI-1).
- Scope is the six identifiers the story names plus the `offerNotifier` field. No wire name, resource path, DTO field,
  config key, log message/key, UI copy, API response or fixture value changes (API-3, KISS-1, YAGNI-1, OPS-14).
  Concretely, these stay: `accept:` / `decline:` callback data, `/mail/mandate/offer*.mjml`, `offer_url`, `OFFER_SENT`,
  `NO_OFFER`, `offer_source`, `NOTIFY_SKIPPED`, `max-reoffers`, `ndopify.mandate.assignment.expired-fallback.max-reoffers`,
  `Telegram offer failed for Assignment#…`, the `offers` KV field, `offered=true|false`, `DispatchResult.Offered`,
  `offered-to`/`offeredTo` and verb uses of "offer".
- The Offer KDocs must state the code's rule: withdrawable while `AWAITING_BUYER` before its deadline, `BUYER_SIGNED` or
  `WITH_AGENT` (until transmitted to the Owner); `OfferWithdrawnEvent` notifies the Listing's Agent when the Offer had
  already been forwarded (`WITH_AGENT`); `OWNER_APPROVED` is accepted, not closed, and its `closedAt` stays null until
  its Deal closes or falls through (DOC-1, DOC-2, DOC-3, API-1).
- Renames only: no test is deleted, no `@Test` body, assertion, fixture or AC label changes; renamed test functions
  keep their `@Test` and bodies. The only test-name changes are `round-trip` → the AC3 name in
  `TelegramAssignmentCallbackTest`, and the `sendOfferNotification` prefix → `sendAssignmentNotification` on three
  `AssignmentServiceTest` tests (TDD-6, TDD-7).
- Each acceptance criterion has a test named after its `AC<n>` label, written with `kotlin.test`; the source-scan
  tests use `File("../..", path)` from the server module like `AssignmentWordingTest`, in-process with no fake
  (TDD-2, TDD-3, TDD-8, DEEP-5).
- The server module gate passes: `mvn -pl modules/ndopify-server -am verify` (its endpoint tests need the local MySQL
  and SMTP of `modules/ndopify-server/AGENTS.md`). Use `mvn -Pfast` for the touched tests; ktlint stays active in the
  gate.

## Review Focus

- **A missed reference or a renamed wire/log/config name**: grep `OfferSource|AssignmentOfferNotifier|MandateOfferBotlet|MandateOfferMailet|TelegramOfferCallback|sendOfferNotification|offerNotifier`
  over `modules` after Task 2; the only hits allowed are `AssignmentIdentifierTest.kt`'s forbidden-name list and
  `AssignmentWordingTest.kt`'s `before` phrases (which do not contain these tokens after the replacements). Every
  replacement in the Task 2 table replaces *every* occurrence in its file and nothing outside the listed tokens.
- **`AssignmentMailet` versus `MandateAssignedMailet`**: both stay. `AssignmentMailet` (formerly `MandateOfferMailet`)
  e-mails the Agent the new Assignment; `MandateAssignedMailet` e-mails the Customer/owner once the Agent accepted the
  Mandate. Do not rename, merge or drop `MandateAssignedMailet`; `AssignmentService` keeps importing and injecting it.
- **`AssignmentWordingTest` paths and expectations**: its old file paths are the strings it reads; after the `git mv`
  they must point at the new files, and the three `sendOfferNotification` expectations must say
  `sendAssignmentNotification` in both their `before` and `after` strings. Its `before`/`after` wording pairs stay
  intact, and every renamed file still exists at the path it names.
- **An assertion, message or log changed by the sweep**: `AssignmentNotifierTest` still asserts `OFFER_SENT`, the
  `WARN` text `Telegram offer failed for Assignment#99, falling back to e-mail` and its `LoggerFactory.getLogger`
  class now `AssignmentNotifier`; `AssignmentBotletTest` still asserts the French text, `accept:<id>` / `decline:<id>`
  and the `Voir détails` link; `AssignmentMailetTest` still asserts its subject, template paths and context map.
- **Source-scan tests tripping over themselves**: `AssignmentIdentifierTest` must exclude its own file by name, and
  only test the seven exact tokens (not the words "offer", "offered", `DispatchResult.Offered`, `offer()`,
  `offered`, `offered-to` or the real Offer domain). `OfferCommentsTest` reads the three named files and must fail
  before its edits (`before` absent check) and pass after.

---

### Task 1: Correct the Offer KDocs and pin them (AC1)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt` (the
  `withdraw` KDoc above `fun withdraw`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` (the
  `withdraw` KDoc above `@PostMapping("/{id}/withdraw")`)
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt` (the class KDoc)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/OfferCommentsTest.kt`

**Interfaces:**
- No production signature changes: KDoc text only. `OfferCommentsTest` reads the three files as text through
  `java.io.File` with `File("../..", path)` (in-process, no fake needed, DEEP-5).

- [ ] **Step 1: Write the failing `OfferCommentsTest` (AC1)**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/OfferCommentsTest.kt`:

```kotlin
package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the Offer KDoc the code contradicted: a forwarded Offer is withdrawable until its transmission to the Owner,
 * with the Listing's Agent notified of its withdrawal, and an accepted Offer is not closed before its Deal ends.
 * KDoc is not deployed, so nothing on TEST can check it.
 */
class OfferCommentsTest {
    private data class Wording(val file: String, val before: String, val after: String)

    private fun assertWording(cases: List<Wording>) {
        cases.forEach { case ->
            val text = File("../..", case.file).readText()
            assertFalse(text.contains(case.before), "${case.file} still says: ${case.before}")
            assertTrue(text.contains(case.after), "${case.file} does not say: ${case.after}")
        }
    }

    @Test
    fun `AC1 - the Offer KDocs state the withdrawal and accepted-offer rules`() {
        assertWording(
            listOf(
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt",
                    "unless it is `AWAITING_BUYER` and not past its deadline, or",
                    "`BUYER_SIGNED` or `WITH_AGENT`, i.e. until it is",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt",
                    "Neither the buyer",
                    "The buyer is not notified; the listing's agent is, once",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt",
                    "unless it awaits the buyer before its deadline or the buyer signed it",
                    "unless it awaits the buyer before its deadline, the buyer signed it or it was",
                ),
                Wording(
                    "modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt",
                    "No e-mail to the buyer.",
                    "listing's agent is notified when it already had the offer; no e-mail to the buyer.",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "[WITHDRAWN], [EXPIRED], [OWNER_APPROVED], [OWNER_REFUSED] and",
                    "[WITHDRAWN], [EXPIRED], [OWNER_REFUSED] and",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "open offer per mandate and listing. [BUYER_REFUSED], [WITHDRAWN], [EXPIRED], [OWNER_APPROVED]",
                    "[OWNER_APPROVED] is accepted: its",
                ),
                Wording(
                    "modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt",
                    "are closed and final: only the open statuses can change. [OWNER_APPROVED] is accepted: its `closedAt`",
                    "`closedAt` stays null until the Deal closes or falls through.",
                ),
            ),
        )
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferCommentsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `OfferSendService.kt still says: unless it is \`AWAITING_BUYER\` and not past its deadline, or`.

- [ ] **Step 3: Correct the three Offer KDocs**

Replace the `withdraw` KDoc in `OfferSendService.kt` with exactly:

```kotlin
    /**
     * A withdraws the offer he sent: it becomes `WITHDRAWN` with its `withdrawnAt`, closed for good, which frees the
     * mandate × listing for a new offer. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another
     * tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin nor the buyer), then
     * under the lock 409 [ErrorCode.OFFER_NOT_WITHDRAWABLE] unless it is `AWAITING_BUYER` (not past its deadline),
     * `BUYER_SIGNED` or `WITH_AGENT`, i.e. until it is transmitted to the owner: a DRAFT is deleted, never withdrawn,
     * and a refused, withdrawn or expired offer — or one past its deadline the expiry job hasn't closed yet — is
     * already over. Nothing is written on a refusal. The buyer is not notified; the listing's agent is, once the
     * withdrawal commits, when the offer was already forwarded to them (`WITH_AGENT`, [OfferWithdrawnEvent]).
     *
     * The offer is locked first ([OfferRepository.findByIdForUpdate]), so a withdrawal racing the buyer's answer or the
     * expiry job ends in exactly one outcome.
     */
```

Replace the `withdraw` KDoc in `OfferEndpoints.kt` with exactly:

```kotlin
    /**
     * A withdraws the offer he sent; answers 200 with no body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin), then 409
     * [ErrorCode.OFFER_NOT_WITHDRAWABLE] unless it awaits the buyer before its deadline, the buyer signed it or it was
     * forwarded to the listing's agent before its transmission to the owner (see [OfferSendService.withdraw]). The
     * listing's agent is notified when it already had the offer; no e-mail to the buyer.
     */
```

Replace the class KDoc in `OfferStatus.kt` with exactly:

```kotlin
/**
 * The offer's stage. [DRAFT], [AWAITING_BUYER], [BUYER_SIGNED], [WITH_AGENT] and [WITH_OWNER] are open: at most one
 * open offer per mandate and listing. [BUYER_REFUSED], [WITHDRAWN], [EXPIRED], [OWNER_REFUSED] and
 * [CLOSED_BY_ACCEPTANCE] are closed and final: only the open statuses can change. [OWNER_APPROVED] is accepted: its
 * `closedAt` stays null until the Deal closes or falls through.
 */
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferCommentsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — `BUILD SUCCESS`, one test run, no failures.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt \
  modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/OfferStatus.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/OfferCommentsTest.kt
git commit -m "docs(offer): state the withdrawal and accepted-offer rules in the KDocs" -m "Refs #925"
```

---

### Task 2: Rename the six Assignment identifiers and pin the absence (AC2, AC3)

**Files:**
- Rename (production, `git mv`): `AssignmentOfferNotifier.kt` → `AssignmentNotifier.kt`, `MandateOfferBotlet.kt` →
  `AssignmentBotlet.kt`, `TelegramOfferCallback.kt` → `TelegramAssignmentCallback.kt`, `MandateOfferMailet.kt` →
  `AssignmentMailet.kt`
- Modify (production): `DispatchResult.kt`, `MandateDispatcher.kt`, `AssignmentService.kt`,
  `AssignmentEventListener.kt`, `TelegramAssignmentCallbackHandler.kt`, `MandateMailLabels.kt`
- Rename (test, `git mv`): `AssignmentOfferNotifierTest.kt` → `AssignmentNotifierTest.kt`,
  `MandateOfferBotletTest.kt` → `AssignmentBotletTest.kt`, `TelegramOfferCallbackTest.kt` →
  `TelegramAssignmentCallbackTest.kt`, `MandateOfferMailetTest.kt` → `AssignmentMailetTest.kt`
- Modify (test): `AssignmentWordingTest.kt`, `MandateOfferTemplateTest.kt`, `MandateListingTemplateTest.kt`,
  `AssignmentServiceTest.kt`, `AssignmentEventListenerTest.kt`, `MandateDispatcherTest.kt`
- Create (test): `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentIdentifierTest.kt`

**Interfaces:**
- `enum class AssignmentSource { PRIMARY, FALLBACK_EXPIRED }` in
  `com.wutsi.ndopify.mandate.server.service` (`DispatchResult.kt`), used by `DispatchResult.Offered.source`
  (`AssignmentSource = AssignmentSource.PRIMARY`) and `MandateDispatcher.kt`.
- `AssignmentNotifier(botlet: AssignmentBotlet, mailet: AssignmentMailet, telegramService: AgentTelegramService, log: AssignmentLog)`
  in `com.wutsi.ndopify.mandate.server.service`, with the same `send(assignment: AssignmentEntity, agent: AgentEntity)`
  signature and the same `OFFER_SENT` log and WARN message.
- `AssignmentBotlet(tenantService: TenantService, labels: MandateTelegramLabels, client: TelegramClient)` in
  `com.wutsi.ndopify.mandate.server.bot`, with the same `send(assignment, agent, chatId)`.
- `internal object TelegramAssignmentCallback` in `com.wutsi.ndopify.mandate.server.bot`, same `Action`, `Call`,
  `data(action, assignmentId): String` (`accept:<id>` / `decline:<id>`) and `parse(data: String?): Call?`.
- `AssignmentMailet(tenantService: TenantService, locationService: LocationService, mailService: MailService, mailBodyResolver: MailBodyResolver)`
  in `com.wutsi.ndopify.mandate.server.mail`, with the same `send(assignment, agent)`, `TEMPLATE`, `TEMPLATE_LISTING`
  and `SUBJECT`.
- `AssignmentService` constructor parameter `assignmentNotifier: AssignmentNotifier` and method
  `sendAssignmentNotification(id: Long)`; `AssignmentEventListener` calls `sendAssignmentNotification`.
- `AssignmentIdentifierTest` reads `modules/ndopify-server/src/main` and `src/test` as text with `java.io.File`
  (in-process, no fake needed, DEEP-5); it produces no production API.

- [ ] **Step 1: Write the failing `AssignmentIdentifierTest` (AC2)**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentIdentifierTest.kt`:

```kotlin
package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * Pins the glossary's **Assignment**: no identifier of `ndopify-server` calls a mandate's dispatch an "offer" any more.
 * Sources are not deployed, so nothing on TEST can check the names.
 */
class AssignmentIdentifierTest {
    @Test
    fun `AC2 - the six old assignment identifiers are gone from the server code`() {
        val oldNames = listOf(
            "OfferSource",
            "AssignmentOfferNotifier",
            "MandateOfferBotlet",
            "MandateOfferMailet",
            "TelegramOfferCallback",
            "sendOfferNotification",
            "offerNotifier",
        )
        val self = "AssignmentIdentifierTest.kt"
        val extensions = setOf("kt", "yml", "yaml", "sql", "mjml", "html", "properties", "txt", "xml")
        File("../..", "modules/ndopify-server/src").walkTopDown()
            .filter { it.isFile && it.name != self && it.extension.lowercase() in extensions }
            .forEach { file ->
                val text = file.readText()
                oldNames.forEach { name ->
                    assertFalse(text.contains(name), "${file.path} still names: $name")
                }
            }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentIdentifierTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the first scanned file still contains one of the seven names, with `<file> still names: <name>`.

- [ ] **Step 3: Rename the production files and replace the six identifiers**

```bash
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifier.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentNotifier.kt
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/AssignmentBotlet.kt
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallback.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallback.kt
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/AssignmentMailet.kt
```

In each file below, replace **every** occurrence of each `Find` token with its `With` token; change nothing else:

| File | Find | With |
|---|---|---|
| `.../mandate/server/service/DispatchResult.kt` | `OfferSource` | `AssignmentSource` |
| `.../mandate/server/service/MandateDispatcher.kt` | `OfferSource` | `AssignmentSource` |
| `.../mandate/server/service/AssignmentNotifier.kt` (renamed) | `AssignmentOfferNotifier` | `AssignmentNotifier` |
| `.../mandate/server/service/AssignmentNotifier.kt` (renamed) | `MandateOfferBotlet` | `AssignmentBotlet` |
| `.../mandate/server/service/AssignmentNotifier.kt` (renamed) | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/bot/AssignmentBotlet.kt` (renamed) | `MandateOfferBotlet` | `AssignmentBotlet` |
| `.../mandate/server/bot/AssignmentBotlet.kt` (renamed) | `TelegramOfferCallback` | `TelegramAssignmentCallback` |
| `.../mandate/server/bot/TelegramAssignmentCallback.kt` (renamed) | `TelegramOfferCallback` | `TelegramAssignmentCallback` |
| `.../mandate/server/bot/TelegramAssignmentCallbackHandler.kt` | `TelegramOfferCallback` | `TelegramAssignmentCallback` |
| `.../mandate/server/mail/AssignmentMailet.kt` (renamed) | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/mail/MandateMailLabels.kt` | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/service/AssignmentService.kt` | `AssignmentOfferNotifier` | `AssignmentNotifier` |
| `.../mandate/server/service/AssignmentService.kt` | `offerNotifier` | `assignmentNotifier` |
| `.../mandate/server/service/AssignmentService.kt` | `sendOfferNotification` | `sendAssignmentNotification` |
| `.../mandate/server/event/AssignmentEventListener.kt` | `sendOfferNotification` | `sendAssignmentNotification` |

(`.../mandate/server/...` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/...`.)

- [ ] **Step 4: Rename the test files and replace their references**

```bash
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentOfferNotifierTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentNotifierTest.kt
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/AssignmentBotletTest.kt
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramOfferCallbackTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackTest.kt
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/AssignmentMailetTest.kt
```

In each file below, replace **every** occurrence of each `Find` token with its `With` token; change nothing else:

| File | Find | With |
|---|---|---|
| `.../mandate/server/service/AssignmentNotifierTest.kt` (renamed) | `AssignmentOfferNotifier` | `AssignmentNotifier` |
| `.../mandate/server/service/AssignmentNotifierTest.kt` (renamed) | `MandateOfferBotlet` | `AssignmentBotlet` |
| `.../mandate/server/service/AssignmentNotifierTest.kt` (renamed) | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/bot/AssignmentBotletTest.kt` (renamed) | `MandateOfferBotlet` | `AssignmentBotlet` |
| `.../mandate/server/bot/TelegramAssignmentCallbackTest.kt` (renamed) | `TelegramOfferCallback` | `TelegramAssignmentCallback` |
| `.../mandate/server/mail/AssignmentMailetTest.kt` (renamed) | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/mail/MandateOfferTemplateTest.kt` | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/mail/MandateListingTemplateTest.kt` | `MandateOfferMailet` | `AssignmentMailet` |
| `.../mandate/server/service/AssignmentServiceTest.kt` | `AssignmentOfferNotifier` | `AssignmentNotifier` |
| `.../mandate/server/service/AssignmentServiceTest.kt` | `offerNotifier` | `assignmentNotifier` |
| `.../mandate/server/service/AssignmentServiceTest.kt` | `sendOfferNotification` | `sendAssignmentNotification` |
| `.../mandate/server/event/AssignmentEventListenerTest.kt` | `sendOfferNotification` | `sendAssignmentNotification` |
| `.../mandate/server/service/MandateDispatcherTest.kt` | `OfferSource` | `AssignmentSource` |
| `.../ndopify/AssignmentWordingTest.kt` | `MandateOfferBotlet` | `AssignmentBotlet` |
| `.../ndopify/AssignmentWordingTest.kt` | `TelegramOfferCallback` | `TelegramAssignmentCallback` |
| `.../ndopify/AssignmentWordingTest.kt` | `AssignmentOfferNotifier` | `AssignmentNotifier` |
| `.../ndopify/AssignmentWordingTest.kt` | `MandateOfferMailet` | `AssignmentMailet` |
| `.../ndopify/AssignmentWordingTest.kt` | `sendOfferNotification` | `sendAssignmentNotification` |

(`.../mandate/server/...` is `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/...`;
`.../ndopify/...` is `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/...`.)

Then, in `TelegramAssignmentCallbackTest.kt`, rename only the existing test function name (keep its body and
assertions):

```kotlin
    @Test
    fun `AC3 - a button on a message sent before the deployment still works`() {
```

This replaces `fun \`round-trip\`()`. Its `assert` lines still pin `accept:9`, `decline:9`,
`Call(ACCEPT, 9L)` and `Call(DECLINE, 9L)`; the `anything else is not a call` test stays unchanged.

- [ ] **Step 5: Run the touched tests**

Run:
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AssignmentIdentifierTest,AssignmentWordingTest,OfferCommentsTest,AssignmentNotifierTest,AssignmentBotletTest,TelegramAssignmentCallbackTest,AssignmentMailetTest,MandateOfferTemplateTest,MandateListingTemplateTest,AssignmentServiceTest,AssignmentEventListenerTest,MandateDispatcherTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — `BUILD SUCCESS`, every listed test class runs, no failures. `AssignmentIdentifierTest`'s AC2 test,
`OfferCommentsTest`'s AC1 test and `TelegramAssignmentCallbackTest`'s AC3 test are green.

- [ ] **Step 6: Run the server module gate**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: PASS — ktlint, tests and the JaCoCo coverage gate pass (endpoint tests need the local MySQL and SMTP
described in `modules/ndopify-server/AGENTS.md`).

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server
git commit -m "refactor(server): name the mandate dispatch identifiers Assignment, not offer" -m "Refs #925"
```

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `OfferCommentsTest` in `ndopify-server`, test `AC1 - the Offer KDocs state the withdrawal and accepted-offer rules` (Task 1) |
| AC2 | `AssignmentIdentifierTest` in `ndopify-server`, test `AC2 - the six old assignment identifiers are gone from the server code` (Task 2) |
| AC3 | `TelegramAssignmentCallbackTest` in `ndopify-server`, test `AC3 - a button on a message sent before the deployment still works` (Task 2), plus the unchanged message, e-mail, log and context assertions in `AssignmentBotletTest`, `AssignmentMailetTest`, `AssignmentNotifierTest` and the other renamed tests |

## QA

```yaml
- ac: AC1
  type: covered
  title: "Offer KDocs state the withdrawal and accepted-offer rules"
  note: "The three KDocs are source text and not deployed; OfferCommentsTest pins every corrected sentence, so a check on TEST adds nothing."
- ac: AC2
  type: covered
  title: "The six old Assignment identifiers are gone from the server's code"
  note: "Identifiers are source-only and not deployed; AssignmentIdentifierTest scans server main and test sources for the six old names and offerNotifier, so a check on TEST adds nothing."
- ac: AC3
  type: covered
  title: "Messages, e-mails, callback data, logs and API responses are unchanged"
  note: "Callback data, messages, e-mails, logs and API responses are pinned by the server unit tests (the AC3 test and the unchanged assertions in AssignmentBotletTest, AssignmentMailetTest and AssignmentNotifierTest); a check on TEST adds nothing."
```
