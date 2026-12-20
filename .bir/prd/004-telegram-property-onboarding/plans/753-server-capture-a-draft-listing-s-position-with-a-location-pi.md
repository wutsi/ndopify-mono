# Server capture a draft listing's position with a location pin from the chat (#753) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #753 · **Epic:** #748 (PRD-004) · **Blocked by:** #749, #750, #751, #752

**Goal:** A linked, KYC-verified agent opens *Capturer la position d'un bien* or sends `/position` in Telegram: the bot
lists every DRAFT listing of the agent — whatever its origin and whether or not it already has a position — named
by type, neighbourhood, mandate number, owner, compact price and position status; the agent picks one and sends a
Telegram location pin that saves (or replaces) that draft listing's GPS coordinates, with delivery confirmation;
unselected pins, outside-neighbourhood positions, save failures, `/annuler`/Annuler/expiry and pin-less channels
are handled per PRD-004, and the onboarding handoff reminds the agent of the later capture.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain and thin Telegram
adapter delivered by `#749`–`#752`. A new tenant/agent-scoped `T_POSITION_SELECTION` row holds the one pending
listing selection per agent; `PositionCaptureService` owns the chooser, selection, pin save/replace, cancel, expiry
and channel-capability rules and returns `ChatReply` values with no Telegram type. `ListingService` gains one
system-facing, transactionally re-checked GPS write for an agent's own DRAFT listing; `ListingVerifierGeoLocalization`
shares its neighbourhood rule with the capture notice; `platform/telegram` gains location-message parsing, `/position`
handling and the second bot-menu command; `OnboardingCopy` gains the verbatim approved position copy and the handoff
reminder. No DTO, REST endpoint, web app, Partner Central page or contract change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #753](https://github.com/wutsi/ndopify-mono/issues/753) — its enriched body (acceptance criteria
AC1–AC12, dependencies, risks, assumptions and prototype mapping) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). The approved prototype is
[`docs/prd/004-telegram-property-onboarding/prototype/position.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/position.html)
with its design note
[`docs/prd/004-telegram-property-onboarding/prototype/README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md);
the onboarding handoff reminder and the shared access-gating states are in
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html).
Every criterion maps to states the approved prototype shows (AC1 `position.html` `menu`/`entry` and `onboarding.html`
`unlinked`/`unverified`/`group`; AC2 `entry`; AC3 `one-listing`/`no-eligible`; AC4 `entry`/`one-listing`/`pin-request*`;
AC5 `pin-request*`/`saved*`/`replaced`; AC6 `saved-outside`; AC7 `unsolicited-pin`/`save-failed`; AC8 `cancelled`/
`expired` and *Annuler*; AC9 `unsupported`/`unsupported-menu`; AC10 `onboarding.html` `handoff`/`handoff-sale` and
`position.html` `no-eligible`; AC11/AC12 no screen): **prototype delta: none**, no designer dispatch. Follow the
prototype's French strings verbatim. The previous slices' plans are the baseline for all existing interfaces:
[749 plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md),
[750 plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md),
[751 plan](751-server-attach-optional-photos-during-the-chat-onboarding.md),
[752 plan](752-server-resume-cancel-or-expire-an-onboarding-draft.md).
The standing prototype mirror `docs/prototype/server/telegram-onboarding/` (created by `#750`, verified by `#751`)
was removed from `main` by commit `46133897c` ("remove unused files", which also dropped `docs/prd/`); the approved
PRD-004 prototype remains on `bir` at `.bir/prd/004-telegram-property-onboarding/prototype/`. Task 1 recreates the
mirror from that approved `bir` prototype; never edit the PRD prototype on `bir` or `docs/prototype/server/mail/`.

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only — the `onboarding` domain, one `ListingService` system write, the shared
  `ListingVerifierGeoLocalization` rule, `platform/telegram`, one forward migration, `clean.sql`, tests — and
  recreating the standing prototype mirror `docs/prototype/server/telegram-onboarding/` from the approved `bir`
  prototype; no `ndopify-dto`, REST endpoint, web app, e-mail template, PRD
  `README.md`/index, `AGENTS.md`, `pom.xml` or CLI change; never narrate the feature in `AGENTS.md`. Follow
  [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests
  mirror the main package. The Telegram flow crosses no REST contract boundary, so no new `ErrorCode`/`WutsiException`
  is invented for it.
- **Approved prototype and copy truth (DS-4, DS-5, DRY-1, KISS-5, PRIV-22):** the approved prototype is the baseline;
  no screen is redesigned and no new state is invented. Use the prototype's exact French strings for the position
  chooser, pin request/replacement, saved/replaced/outside confirmation, unsolicited pin, save failure, cancelled,
  expired, no-eligible, unsupported and menu/button labels; the handoff gains the approved later-capture reminder.
  All user-visible copy lives in the central `OnboardingCopy` (never in the adapter or templates); amounts go through
  `TenantFormatter.compactMoney`, never a hard-coded currency symbol, pattern or full-digit price in chat. Never
  promise a scheduled reminder (`#748` out of scope) or behaviour this slice does not implement.
- **Channel-neutral core and thin adapter (SOC-1, SOC-3, KISS-1, DRY-1):** package
  `com.wutsi.ndopify.onboarding.server` (`domain`, `dao`, `conversation`, `service`, `job`) must not import
  `com.wutsi.ndopify.platform.telegram.*`; only `onboarding.server.telegram` does. The core accepts semantic action
  strings, channel-neutral `ChatCapabilities`/`ChatMenuCommand` and neutral `ChatReply` values; the adapter owns the
  `onb:` callback prefix, `/position` and location-message parsing, Telegram mapping and menu registration.
- **Selection, expiry and draft-only semantics (TDD-1, TDD-2, TDD-8, YAGNI-1, API-6, DATA-3):** one forward,
  expand-only migration `V50_0__position-capture-selection.sql` (the next version after `common/`'s head
  `V48_0__property-onboarding-photos.sql`; `#752` shipped no migration and `TenantEntity` has no TTL field, so
  `V50_0` is the next version with Flyway out-of-order off) adds only the new tenant-scoped
  `T_POSITION_SELECTION` table with a unique `(tenant_id, agent_id)`, tenant key and indexes from its first
  migration; no existing migration edited. One active pending
  selection per agent, replaced when another listing is chosen. The selection uses the same system-wide
  `OnboardingDraftPolicy` window (`ndopify.onboarding.draft.ttl-hours`, 48 h default in `application.yml`) and strict
  cutoff as onboarding drafts; expiry wins over
  input processing and cancellation on the next interaction, and expired selections are discarded lazily on that
  interaction (no background job, so the expired reply is still delivered). A position is written only for the
  linked agent's own listing still in `DRAFT`; a listing that left `DRAFT` is neither offered nor written. Every
  acceptance criterion has a unit or webhook integration test named `AC<n> - …` at its level.
- **Position write, outside-neighbourhood rule and data integrity (DATA-1, DATA-2, DATA-3, DRY-1, TDD-8):** the GPS
  write is one transactional `ListingService.updatePositionForAgent(listingId, agentId, latitude, longitude)` call
  that re-loads the listing under the tenant filter, checks ownership and `DRAFT`, validates latitude/longitude
  ranges, updates only `latitude`, `longitude`, `modifiedAt` (and the `@Version` bump), and returns null for an
  ineligible listing. `ListingVerifierGeoLocalization` exposes one shared neighbourhood-rule helper used by both
  verification and the bot's outside notice — the `MAX_DISTANCE_KM`/`SLACK_KM` thresholds and nearest-neighbourhood
  comparison are never duplicated. An outside position is stored as sent and never rejected at capture. No event,
  notification, e-mail or assignment is emitted by a position write.
- **Tenant context, isolation, privacy and exact location (TEN-1, TEN-2, TEN-3, TEN-4, TEN-5, TEN-6, TEN-8, AUTH-1,
  AUTH-2, TRUST-4, SEC-1, SEC-4, SEC-5, PRIV-1, PRIV-2, PRIV-3, PRIV-4, PRIV-13, PRIV-19):** every webhook action
  resolves the linked chat to tenant/agent, sets `TenantContext`, calls `TenantSessionScope.reopen()` before
  touching tenant data and clears the context in `finally`. Selections, listing lookups and writes are scoped to
  the linked tenant+agent; stale/forged callbacks and another chat's listing id change nothing. Exact coordinates,
  owner names, e-mails, WhatsApp numbers, message text, answer text and chat ids never enter logs or error messages
  (log ids/steps/outcomes only); tests capture logs over pins, save failures, expiry and listing actions. Exact
  coordinates stay limited to an admin or the listing's own agent in existing API/Partner Central views; no new
  DTO, public page, notification or log exposes them. Fixtures use synthetic `.test` people and placeholder
  coordinates.
- **Operations and configuration (OPS-4, OPS-7, OPS-14, OPS-18, OPS-19):** reuse `TelegramClient` and its configured
  timeouts; no new network call, dependency, configuration key or background job. A failed position save keeps the
  selection and returns the approved retry copy (logging ids/outcome only); a failed interaction/command returns the
  existing `unavailable` reply from `#749`; no stack trace, repository payload or coordinate reaches the answer.
- **Regression discipline (TDD-1, TDD-2, TDD-8, KISS-5):** update existing `#749`–`#752` tests where the handoff now
  includes the reminder, the Telegram menu now carries `/position`, `/annuler` also clears a pending selection, and
  webhook flows walk the phase surfaces; never weaken existing assertions. The user-visible location pin is parsed
  at the Telegram edge into neutral latitude/longitude values (API-9).
- **Verification:** focused
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail on localhost:1025, lock `db`). Format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **A pin attaches to the wrong listing, or writes a foreign/non-draft listing.** Every chooser button, pin request
   and confirmation must name type, neighbourhood, mandate number, owner, compact price (rental `/ mois`) and position
   status; a pin writes only the listing bound to that agent's pending selection and only while it is still `DRAFT`.
   A pin with no selection, a forged listing id, another tenant's or agent's id, or a listing that left `DRAFT` after
   selection must write nothing; tests pin each case, including two similar apartments in the same neighbourhood.
2. **The selection is lost on a save failure, or expiry drifts from the draft window.** A failed GPS write must keep
   the same pending selection and return the retry copy so the next pin succeeds once; the selection must use
   `OnboardingDraftPolicy`'s system-wide window (`ndopify.onboarding.draft.ttl-hours`) and strict boundary, expiry must
   win over cancel/input on the next interaction, and an expired selection must be discarded lazily with the expired
   copy (not turned into an unsolicited pin, not deleted by a job that hides it). Tests pin exact boundary,
   configured-window changes and retry.
3. **Exact coordinates or owner/chat data leak through logs, errors, replies or DTOs.** Logs and error responses must
   carry ids/outcomes only — never latitude/longitude, owner name/e-mail/WhatsApp, listing label, message text or chat
   id; the confirmation stays inside the agent's private chat and no new API/notification/public field exposes the
   coordinates; expired/forged actions from another tenant/chat change nothing. Tests capture logs over capture,
   outside, save-failure and expiry flows, and run a two-tenant webhook isolation case.
4. **The outside-neighbourhood notice drifts from verification or refuses the pin.** Capture must store the pin as
   sent and only add the outside notice when the shared rule says outside; the rule must be the same thresholds and
   nearest-neighbourhood comparison `ListingVerifierGeoLocalization` uses, with uncheckable/coordinate-less
   neighbourhoods left without a notice (verification stays authority). Tests pin inside, outside, uncheckable and
   verifier behaviour unchanged.
5. **Copy/state drift from the approved prototype or promises the slice does not keep.** Exact French strings must
   match every `position.html` state and the two `onboarding.html` handoff states; the handoff reminder must appear
   for both Location and Vente; no scheduled reminder, no position capture inside the onboarding conversation, no
   `/position` button when a tenant has no `partnerCentralUrl`; unsupported-channel menu omission and copy must be
   driven by the channel capability flag, not a Telegram type in the core.
6. **Existing `#749`–`#752` onboarding and Telegram flows regress.** Adding the reminder, `/position`, the second
   menu command, location-message handling and combined `/annuler` must keep Location/Vente onboarding, draft
   resume/cancel/expiry, photos, edit/confirm handoff, Telegram assignment/offer callbacks and the webhook default
   `OK` behaviour working; update their tests to the new approved copy/menu rather than weakening them.

---

## File Structure

**Standing prototype (recreated from the approved `bir` prototype):**

- `docs/prototype/server/telegram-onboarding/` — the server's standing prototype mirror (`index.html`,
  `onboarding.html`, `position.html`, `README.md`, `assets/`), restored from
  `.bir/prd/004-telegram-property-onboarding/prototype/` (absent on `main` since `46133897c`); never served,
  `docs/prototype/server/mail/` untouched.

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/conversation/ChatModels.kt` — adds `ChatCapabilities`, `ChatMenuCommand`.
- `onboarding/server/conversation/OnboardingActions.kt` — adds `POSITION`, `POSITION_CANCEL`,
  `positionListing(listingId)` and safe parsing.
- `onboarding/server/conversation/OnboardingCopy.kt` — the verbatim position-capture copy, listing-label helper, menu
  labels and the handoff later-capture reminder.
- `onboarding/server/conversation/OnboardingMenu.kt` — channel-neutral bot-menu commands for a capability set.
- `onboarding/server/conversation/PositionListingLabel.kt` — pure identity/label/confirmation formatting from
  resolved fragments (omits missing fragments, never null/ids).
- `onboarding/server/domain/PositionSelectionEntity.kt` — tenant/agent-scoped pending selection row.
- `onboarding/server/dao/PositionSelectionRepository.kt` — `findByAgentId` (tenant-filtered) and delete support.
- `onboarding/server/domain/OnboardingDraftPolicy.kt` — shared `isExpired(modifiedAt, now)` overload used by
  position selections.
- `onboarding/server/service/PositionCaptureService.kt` — channel-neutral chooser, selection, pin save/replace,
  cancel, expiry, capability and fallback flow.
- `onboarding/server/service/OnboardingConversationService.kt` — handoff includes the position reminder.
- `listing/server/service/ListingService.kt` — `updatePositionForAgent` system-facing transactional GPS write.
- `listing/server/service/verifier/ListingVerifierGeoLocalization.kt` — shared neighbourhood-rule helper used by
  verification and capture.
- `platform/telegram/model/TelegramModels.kt` — `TelegramLocation` and `TelegramMessage.location`.
- `onboarding/server/telegram/OnboardingTelegramCommand.kt` — handles `/position` and location messages with the
  existing chat/KYC/tenant gate; `/annuler` also clears a pending selection.
- `onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` — routes position actions
  (`onb:position`, `onb:position-listing:<id>`, `onb:position-cancel`) through the neutral service.
- `onboarding/server/telegram/TelegramOnboardingMapping.kt` — unchanged prefix/button mapping (verify action sizes).
- `config/platform/TelegramConfiguration.kt` — registers the bot menu from `OnboardingMenu.commands` for Telegram's
  pin-capable capabilities (both `/ajouter` and `/position`).
- `src/main/resources/db/migration/common/V50_0__position-capture-selection.sql` — new selection table.
- `src/test/resources/db/test/clean.sql` — deletes `T_POSITION_SELECTION` before `T_LISTING`/`T_AGENT`/`T_TENANT`.

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/conversation/`: extend `OnboardingCopyTest.kt`; add
  `OnboardingMenuTest.kt`, `PositionListingLabelTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/domain/`: extend `OnboardingDraftPolicyTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/dao/`: add `PositionSelectionRepositoryTest.kt` with fixture
  `resources/db/test/onboarding/PositionSelectionRepository.sql`.
- `kotlin/com/wutsi/ndopify/listing/server/service/`: extend `ListingServiceTest.kt`, add/extend
  `verifier/ListingVerifierGeoLocalizationTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/`: add `PositionCaptureServiceTest.kt`; update `#749`–`#752`
  handoff/conversation tests for the reminder.
- `kotlin/com/wutsi/ndopify/onboarding/server/telegram/`: update `OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`; add location-message cases.
- `kotlin/com/wutsi/ndopify/platform/telegram/`: update `TelegramWebhookRegistrationTest.kt`,
  `TelegramWebhookTransportTest.kt`, `TelegramPollingTransportTest.kt`, `TelegramClientTest.kt` if menu expectations
  change.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`: update existing onboarding endpoint helpers/tests for the
  handoff reminder; add `TelegramPositionCaptureEndpointTest.kt`,
  `TelegramPositionCaptureErrorEndpointTest.kt`, `TelegramPositionCaptureIsolationEndpointTest.kt` and fixture
  `resources/db/test/onboarding/OnboardingPositionEndpoint.sql`.

---

### Task 1: Port the approved position copy, actions, capability/menu values and handoff reminder

**Files:**
- Create (restore): `docs/prototype/server/telegram-onboarding/` from the approved PRD-004 prototype on `bir`
  (`.bir/prd/004-telegram-property-onboarding/prototype/`: `index.html`, `onboarding.html`, `position.html`,
  `README.md` and `assets/`), since `main` commit `46133897c` removed the mirror and `docs/prd/`; never edit the PRD
  prototype on `bir` or `docs/prototype/server/mail/`.
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/PositionListingLabel.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Create/Modify tests:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`,
  `OnboardingMenuTest.kt`, `PositionListingLabelTest.kt`,
  and the `#749`–`#752` handoff verdict assertions in the existing conversation/edit/confirm tests.

**Interfaces:**
- Consumes: the `#749`–`#752` `ChatModels`/`OnboardingCopy`/`OnboardingActions`/`OnboardingConversationService` and
  `TenantFormatter`; the approved PRD-004 prototype strings; `#752`'s `OnboardingDraftSummary` formatting style.
- Produces:
  - `ChatModels.kt`:
    ```kotlin
    data class ChatCapabilities(val supportsLocationPin: Boolean)
    data class ChatMenuCommand(val command: String, val description: String)
    ```
    (channel-neutral; no Telegram type).
  - `OnboardingActions` additions:
    ```kotlin
    const val POSITION = "position"
    const val POSITION_CANCEL = "position-cancel"
    fun positionListing(listingId: Long): String = "position-listing:$listingId"
    fun parsePositionListing(action: String?): Long? =
        action?.removePrefix("position-listing:")?.takeIf { it != action }?.toLongOrNull()
    ```
    (`POSITION` is the chooser/restart action; `POSITION_CANCEL` is the *Annuler* action on position states; never
    reuse onboarding `CANCEL`).
  - `OnboardingCopy` constants/functions with the exact approved prototype strings:
    ```kotlin
    const val CAPTURER_POSITION = "Capturer la position d'un bien"
    const val OUVRIR_PARTNER_CENTRAL = "Ouvrir Partner Central"
    const val POSITION_LIST_PROMPT = "Choisissez le bien parmi tous vos biens en brouillon :"
    const val POSITION_SOLE_TITLE = "Choisissez le bien :"
    const val POSITION_PIN_META = "Envoyer la position du bien"
    const val POSITION_PIN_REQUEST = "Envoyez la position du bien : pièce jointe › Position."
    const val POSITION_REPLACE_REQUEST = "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée."
    const val POSITION_OUTSIDE =
        "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification."
    const val POSITION_UNSOLICITED =
        "Aucune position n'a été enregistrée. Sélectionnez d'abord un bien avec Capturer la position d'un bien."
    const val POSITION_SAVE_FAILED =
        "La position n'a pas pu être enregistrée. Renvoyez la position du bien pour réessayer."
    const val POSITION_CANCELLED =
        "Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour recommencer."
    const val POSITION_EXPIRED =
        "La sélection du bien a expiré. Aucune position n'a été modifiée. Envoyez /position pour recommencer."
    const val POSITION_EMPTY =
        "Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans Partner Central."
    const val POSITION_UNSUPPORTED =
        "La capture de position n'est pas disponible sur ce canal. Relevez la position GPS dans Partner Central."
    const val POSITION_REMINDER =
        "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central."

    fun positionStatus(hasPosition: Boolean): String =
        if (hasPosition) "position enregistrée" else "position non enregistrée"
    fun positionChooserMessage(): String = "$CAPTURER_POSITION\n\n$POSITION_LIST_PROMPT"
    fun positionSoleMessage(identity: String, hasPosition: Boolean): String =
        "$CAPTURER_POSITION\n\n$POSITION_SOLE_TITLE\n\nUn seul bien en brouillon — $identity (${positionStatus(hasPosition)})."
    fun positionPinRequest(identity: String, hasPosition: Boolean): String =
        "$POSITION_PIN_META\n\n$identity (${positionStatus(hasPosition)}).\n\n" +
            if (hasPosition) POSITION_REPLACE_REQUEST else POSITION_PIN_REQUEST
    fun positionSavedConfirmation(identity: String, replaced: Boolean, outside: Boolean): String =
        (if (replaced) "Position du bien remplacée pour $identity." else "Position du bien enregistrée pour $identity.") +
            if (outside) "\n\n$POSITION_OUTSIDE" else ""
    ```
    `OnboardingCopy` handoff builder includes `POSITION_REMINDER` as a paragraph after the active/owner/draft line and
    before the buttons for both Location and Vente handoffs; keep all existing `#752` strings unchanged. No
    scheduled-reminder copy.
  - `OnboardingMenu` (`object`, `onboarding.server.conversation`):
    ```kotlin
    fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
        add(ChatMenuCommand("ajouter", OnboardingCopy.AJOUTER_UN_BIEN))
        if (capabilities.supportsLocationPin) {
            add(ChatMenuCommand("position", OnboardingCopy.CAPTURER_POSITION))
        }
    }
    ```
    (uses the existing *Ajouter un bien* label constant; `/position` only when pin-capable).
  - `PositionListingLabel` (`object`, pure formatting, no repository):
    ```kotlin
    fun identity(typeLabel: String?, neighbourhood: String?, mandateId: Long, ownerName: String?, price: String?): String
    fun choiceLabel(identity: String, hasPosition: Boolean): String =
        "$identity — ${OnboardingCopy.positionStatus(hasPosition)}"
    ```
    `identity` builds `"{type}, {neighbourhood} · mandat n° {mandateId} · {ownerName} · {price}"`, skipping absent
    type/neighbourhood/owner/price fragments (join non-empty parts with `" · "`, type/neighbourhood with `", "` when
    both present), always keeping `mandat n° {mandateId}`; the caller supplies the formatted price
    (`formatter.compactMoney(listing.price, listing.currencyCode)` plus `" / mois"` only when
    `listing.pricePeriodicityType == PeriodicityType.MONTHLY`).
  - Tests:
    - `OnboardingCopyTest`: `AC2 - position chooser labels and menu strings match the approved prototype`
      (`CAPTURER_POSITION`, `POSITION_LIST_PROMPT`, status words); `AC3 - sole and empty chooser copy match the
      prototype`; `AC4 - pin request and replacement copy match the prototype`; `AC5 - saved and replaced
      confirmations name the listing`; `AC6 - outside-neighbourhood confirmation adds the verification notice`;
      `AC7 - unsolicited pin and save-failed copy match the prototype`; `AC8 - cancelled and expired copy match the
      prototype`; `AC9 - unsupported channel copy matches the prototype`; `AC10 - handoff reminder string is exact`.
    - `OnboardingMenuTest`: `AC9 - a pin-capable channel lists Ajouter un bien and Capturer la position d'un bien;
      a pin-less channel omits /position`.
    - `PositionListingLabelTest`: `AC2 - identity renders type, neighbourhood, mandate number, owner and compact price
      and omits missing fragments without null or ids`; `AC5 - choice labels carry the written position status`.
    - Update `#749`–`#752` conversation/confirm test assertions that previously asserted `/position` was absent to
      assert the reminder is present in both Location and Vente handoffs; remove only the obsolete `/position`
      absence check.

- [ ] **Step 1: Recreate the standing prototype mirror.** `main` commit `46133897c` ("remove unused files") deleted
  both `docs/prd/` and `docs/prototype/`, so `docs/prototype/server/telegram-onboarding/` is absent on `main` while
  the approved PRD-004 prototype remains on `bir` at `.bir/prd/004-telegram-property-onboarding/prototype/`. Restore
  the mirror from that approved `bir` prototype into `docs/prototype/server/telegram-onboarding/` — the same files
  (`index.html`, `onboarding.html`, `position.html`, `README.md` and `assets/`) copied verbatim (e.g. `git fetch
  origin bir`, extract `.bir/prd/004-telegram-property-onboarding/prototype/` and copy it there; `record.py fetch`
  then a copy works too). Never edit the PRD prototype on `bir` or `docs/prototype/server/mail/` (if present), and
  record that the mirror was recreated with no PRD prototype change and no new prototype state.
- [ ] **Step 2: Write the failing copy/menu/label tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingMenuTest,PositionListingLabelTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — helpers/constants/classes absent.
- [ ] **Step 3: Implement the copy, actions, menu, label helper and handoff reminder** as in Interfaces; keep the
  `#752` copy and `#749`–`#751` prompts unchanged; no Telegram import in this package.
- [ ] **Step 4: Run the tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the conversation files/tests and the recreated
  `docs/prototype/server/telegram-onboarding/` mirror; commit
  `feat(server): port the approved position capture copy and handoff reminder`.

---

### Task 2: Pending-selection storage and shared expiry policy

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V50_0__position-capture-selection.sql`
  (the next version after `common/`'s head `V48_0__property-onboarding-photos.sql`: `#752` shipped no migration, its
  TTL being system-wide in `application.yml`, so `V50_0` is the next version with Flyway out-of-order off; confirm
  `common/` still ends at `V48_0` before creating it, never a lower version)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/PositionSelectionEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/dao/PositionSelectionRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftPolicy.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Create: `modules/ndopify-server/src/test/resources/db/test/onboarding/PositionSelectionRepository.sql`
- Create/Modify tests:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/PositionSelectionRepositoryTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftPolicyTest.kt`

**Interfaces:**
- Consumes: `#752`'s system-wide `OnboardingDraftPolicy` (`ndopify.onboarding.draft.ttl-hours`, 48 h default in
  `application.yml`; no `TenantEntity` TTL field), `@TenantId`, `TenantContext`, existing `T_AGENT`, `T_LISTING`,
  `T_TENANT` fixtures.
- Produces:
  - Migration `V50_0__position-capture-selection.sql`:
    ```sql
    CREATE TABLE T_POSITION_SELECTION (
        id BIGINT NOT NULL AUTO_INCREMENT,
        tenant_id BIGINT NOT NULL,
        agent_id BIGINT NOT NULL,
        listing_id BIGINT NOT NULL,
        version BIGINT NOT NULL DEFAULT 0,
        created_at DATETIME NOT NULL DEFAULT NOW(),
        modified_at DATETIME NOT NULL DEFAULT NOW(),
        UNIQUE (tenant_id, agent_id),
        CONSTRAINT FK_POSITION_SELECTION_tenant FOREIGN KEY (tenant_id) REFERENCES T_TENANT(id),
        CONSTRAINT FK_POSITION_SELECTION_agent FOREIGN KEY (agent_id) REFERENCES T_AGENT(id),
        CONSTRAINT FK_POSITION_SELECTION_listing FOREIGN KEY (listing_id) REFERENCES T_LISTING(id),
        PRIMARY KEY (id)
    ) ENGINE = InnoDB;
    CREATE INDEX I_POSITION_SELECTION_tenant_modified ON T_POSITION_SELECTION(tenant_id, modified_at);
    ```
    (expand-only; no existing migration edited).
  - `PositionSelectionEntity` (`@Entity @Table(name = "T_POSITION_SELECTION")`): `id: Long? = null`,
    `@TenantId tenantId: Long? = null`, `agentId: Long = -1`, `listingId: Long = -1`, `createdAt: Date = Date()`,
    `modifiedAt: Date = Date()`, `@Version version: Long? = null`; KDoc: one pending position-capture selection per
    tenant+agent, temporary, discarded on save/cancel/expiry.
  - `PositionSelectionRepository : CrudRepository<PositionSelectionEntity, Long>`:
    `fun findByAgentId(agentId: Long): PositionSelectionEntity?` (tenant-filtered by `@TenantId`; no manual tenant
    predicate).
  - `OnboardingDraftPolicy` adds `fun isExpired(modifiedAt: Date, now: Date): Boolean =
    modifiedAt.before(cutoff(now))`; its draft overload `isExpired(draft: OnboardingDraftEntity, now: Date)` delegates
    to it, keeping the configured system-wide window and strict boundary (exactly at cutoff is active, older
    expired).
  - `clean.sql` adds `DELETE FROM T_POSITION_SELECTION;` before `DELETE FROM T_LISTING;` (and therefore before
    `T_AGENT`/`T_TENANT`).
  - Tests:
    - `PositionSelectionRepositoryTest`: `AC8 - a pending selection round-trips for its tenant and agent and only one
      row is allowed per agent` (save/read by `findByAgentId`, unique `(tenant_id, agent_id)` violation);
      `AC12 - another tenant's selection is never visible under tenant 1`.
    - `OnboardingDraftPolicyTest`: `AC8 - the shared expiry policy uses the configured system-wide window and treats
      exactly the cutoff as active for both drafts and position selections` (configured 48/24/72, one millisecond
      boundary).

- [ ] **Step 1: Write the failing repository/policy tests and fixture** (tenant 1/2, verified agents, DRAFT listings,
  existing draft/listings fixtures reused; synthetic data only). Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PositionSelectionRepositoryTest,OnboardingDraftPolicyTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — table/entity/repository/overload absent.
- [ ] **Step 2: Add the migration, entity, repository, `clean.sql` entry and policy overload.** Keep the migration
  expand-only and the draft overload behaviour identical.
- [ ] **Step 3: Run the focused tests and expect PASS**, then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 4: Commit.** `git add` the migration, entity, repository, policy, `clean.sql`, fixture and tests; commit
  `feat(server): persist pending position selections with the shared expiry policy`.

---

### Task 3: Transactional position write and shared neighbourhood rule

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/verifier/ListingVerifierGeoLocalization.kt`
- Modify tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingServiceTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/verifier/ListingVerifierGeoLocalizationTest.kt`

**Interfaces:**
- Consumes: existing `ListingRepository`, `ListingEntity.latitude/longitude/status/agent`, `clock`,
  `LocationService.findNearest/findByIdOrNull`, `LocationType`, `ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD`, existing
  tests.
- Produces:
  - `ListingService.updatePositionForAgent(listingId: Long, agentId: Long, latitude: Double, longitude: Double):
    ListingEntity?` (`@Transactional`):
    - validates `latitude in -90.0..90.0` and `longitude in -180.0..180.0` (throws `IllegalArgumentException` when out
      of range, before any write);
    - loads `listing = dao.findById(listingId).orElse(null) ?: return null` under the tenant filter;
    - returns null when `listing.agent.id != agentId` or `listing.status != ListingStatus.DRAFT`;
    - saves `listing.copy(latitude = latitude, longitude = longitude, modifiedAt = Date(clock.millis()))`, touching
      only those fields (and the `@Version` bump); publishes no event and calls no notifier, access, photo, verifier
      or publication service.
    - KDoc states it is the system-facing chat position-capture write, draft-only and agent-scoped, and returns null
      for an ineligible listing.
  - `ListingVerifierGeoLocalization.isOutsideNeighborhood(cityId: Long, neighborhoodId: Long?, latitude: Double,
    longitude: Double): Boolean` (public): true only when the neighbourhood exists, is a `NEIGHBORHOOD` of
    `cityId`, has coordinates, and the point fails the existing rule (`distance > MAX_DISTANCE_KM || distance >
    nearestDistance + SLACK_KM`); false when it passes or cannot be checked (missing/foreign/coordinate-less
    neighbourhood), leaving verification the authority. Refactor `verify` to use the same calculation/helper for its
    `LISTING_OUTSIDE_NEIGHBORHOOD` check while preserving its error-code order and messages; no new threshold
    constant.
  - Tests:
    - `ListingServiceTest`: `AC5 - updatePositionForAgent saves latitude and longitude on the agent's own DRAFT listing
      and leaves other fields untouched` (status DRAFT, other fields equal, modifiedAt updated, no event/notification
      interactions); `AC5 - updatePositionForAgent refuses another agent's, another tenant's or non-draft listing
      without saving`; `AC5 - updatePositionForAgent refuses out-of-range coordinates`; `AC5 - updatePositionForAgent
      replaces existing coordinates on a positioned draft`.
    - `ListingVerifierGeoLocalizationTest`: existing cases preserved plus `AC6 - the shared neighbourhood rule marks a
      point outside only when the verifier would reject it and treats uncheckable neighbourhoods as not outside`
      (inside, outside, nearest-neighbour slack, coordinate-less/missing/foreign neighbourhood).

- [ ] **Step 1: Write the failing service/geo tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingServiceTest,ListingVerifierGeoLocalizationTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — method/helper absent.
- [ ] **Step 2: Implement `updatePositionForAgent` and the shared `isOutsideNeighborhood` helper** and refactor
  `verify` to use it without changing error-code order or existing responses.
- [ ] **Step 3: Run the tests and expect PASS** (same command).
- [ ] **Step 4: Commit.** `git add` the two production files and tests; commit
  `feat(server): add the draft listing position write and shared neighbourhood rule`.

---

### Task 4: Channel-neutral position capture service

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureService.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt`

**Interfaces:**
- Consumes: `PositionSelectionRepository`, `OnboardingDraftPolicy`, `OnboardingCopy`,
  `PositionListingLabel`, `OnboardingActions`, `ChatModels`/`ChatCapabilities`, `ListingRepository`
  (`findByAgentIdAndStatus` from existing code, sorted by listing id), `ListingService.updatePositionForAgent`,
  `AgentService.findWithNeighborhoodsById`/`findById`, `TenantService.findById` (tenant id from
  `TenantContext.get()`), `LocationService.findByIdOrNull`, `CustomerService.findByIdOrNull`/
  `party.fullName()`, `ListingVerifierGeoLocalization.isOutsideNeighborhood`, `TenantFormatter`, `KycStatus`,
  `ListingStatus.DRAFT`, `PeriodicityType.MONTHLY`, `Clock`.
- Produces:
  - `PositionCaptureService`:
    ```kotlin
    @Service
    class PositionCaptureService(
        private val selectionDao: PositionSelectionRepository,
        private val listingDao: ListingRepository,
        private val listingService: ListingService,
        private val agentService: AgentService,
        private val tenantService: TenantService,
        private val locationService: LocationService,
        private val customerService: CustomerService,
        private val geoLocalization: ListingVerifierGeoLocalization,
        private val clock: Clock,
    ) {
        fun start(agentId: Long, capabilities: ChatCapabilities): ChatReply
        fun onAction(agentId: Long, action: String, capabilities: ChatCapabilities): ChatReply?
        fun onPin(agentId: Long, latitude: Double, longitude: Double, capabilities: ChatCapabilities): ChatReply?
        fun cancelCommand(agentId: Long): ChatReply?
    }
    ```
    Behaviour:
    - `start` (used by `/position` and `POSITION`): load agent+tenant (`TenantContext.get()`); if the agent's party
      KYC is not `VERIFIED` return the existing unverified copy + `Vérifier mon identité`
      `{partnerCentralUrl}/kyc` button only when URL configured (no selection); if `!capabilities.supportsLocationPin`
      return `POSITION_UNSUPPORTED` + `Ouvrir Partner Central` button only when URL configured; if the agent's pending
      selection is expired by `OnboardingDraftPolicy` discard it and return expired reply
      (`POSITION_EXPIRED` + `CAPTURER_POSITION` action `POSITION`); otherwise load the agent's
      `findByAgentIdAndStatus(agentId, DRAFT)` listings sorted by id. Empty → `POSITION_EMPTY` + optional Partner
      Central button (`{partnerCentralUrl}/listing/position`); one → `positionSoleMessage(identity, hasPosition)` with
      that listing's choice button (`PositionListingLabel.choiceLabel`, action `positionListing(id)`) and an *Annuler*
      button (action `POSITION_CANCEL`); many → `positionChooserMessage()` with one choice button per listing plus
      *Annuler*. No listing position changes and no selection is created by `start`.
    - `onAction`: resolve agent/tenant; if the action is a position action and the agent is not verified return null
      (no change). Load the pending selection first; if it is expired, discard it and return expired reply for any
      position action (expiry wins). `POSITION` → `start`; `POSITION_CANCEL` → discard active selection if any, save
      nothing to any listing, return cancelled reply (`POSITION_CANCELLED` + `CAPTURER_POSITION` action `POSITION`)
      even when no selection existed; `position-listing:<id>` (`OnboardingActions.parsePositionListing`) → load the
      listing under the tenant filter; only when it exists, belongs to `agentId`, and is `DRAFT` save/replace the
      agent's selection (`listingId = id`, `modifiedAt = Date(clock.millis())`, `createdAt` preserved on update) and
      return `positionPinRequest(identity, hasPosition)` + *Annuler* button (`POSITION_CANCEL`); any unknown, forged,
      foreign or non-draft listing action returns null and changes nothing. Identity is built through
      `PositionListingLabel.identity` with type from `OnboardingRules.typeLabel(listing.propertyType)`,
      neighbourhood name from `LocationService.findByIdOrNull(listing.neighborhoodId)?.name`, owner from
      `CustomerService.findByIdOrNull(listing.mandate.customerId)?.party?.fullName()`, and price
      `formatter.compactMoney(listing.price, listing.currencyCode)` plus `" / mois"` only when
      `listing.pricePeriodicityType == PeriodicityType.MONTHLY`; missing fragments are omitted.
    - `onPin`: resolve agent/tenant; if unverified return unverified copy (no write); if `!capabilities.supportsLocationPin`
      return unsupported reply (no write); load selection: none → `POSITION_UNSOLICITED` + `CAPTURER_POSITION` action
      `POSITION`; expired → discard + expired reply; active → load the selected listing; if missing, not the agent's,
      or not `DRAFT`, discard selection and return expired reply (no write). Otherwise determine
      `replaced = listing.latitude != null && listing.longitude != null` and `outside =
      geoLocalization.isOutsideNeighborhood(listing.cityId, listing.neighborhoodId, latitude, longitude)`. Call
      `listingService.updatePositionForAgent(listingId, agentId, latitude, longitude)` inside try/catch:
      - `IllegalArgumentException` or any exception: log `listing_id`/agent id/outcome only (never coordinates or
        owner/chat data), keep the selection (touch `modifiedAt` if active), return `POSITION_SAVE_FAILED` + *Annuler*
        button (`POSITION_CANCEL`);
      - null result (listing changed eligibility in the race): discard selection and return expired reply;
      - success: delete the selection, return `positionSavedConfirmation(identity, replaced, outside)` (no buttons).
      `identity` uses the same resolved label as `onAction`.
    - `cancelCommand` (used by `/annuler`): load the agent's selection; none → null; expired → discard and return
      expired reply; active → discard and return cancelled reply (`POSITION_CANCELLED` + `CAPTURER_POSITION` action
      `POSITION`). (The adapter combines it with `OnboardingConversationService.cancel`.)
    - Every handled active selection interaction refreshes `modifiedAt` (including failed save retry and
      cancel/selection replacement); discarded selections delete their row; no listing is modified except by
      `updatePositionForAgent`.
  - Tests `PositionCaptureServiceTest` (mocked repositories/services/clock, sample tenant XAF/FCFA, Yaoundé/Bastos,
  two similar apartments 203/208 and positioned house 197, verified agent, synthetic owners):
    - `AC2 - lists all the agent's draft listings labelled with type, neighbourhood, mandate number, owner, compact
      price and position status` (positioned included, non-draft excluded, sale price without `/ mois`, rental with
      `/ mois`, id order, no selection created).
    - `AC3 - a sole draft is offered directly and no draft listing returns the Partner Central fallback` (button only
      with tenant URL; none → empty copy and zero choice buttons).
    - `AC4 - selecting a listing saves the pending selection and asks for the pin or replacement` (positioned vs
      unpositioned copy, Annuler button, reselection replaces listing and preserves createdAt).
    - `AC4 - a forged, foreign or non-draft listing choice selects nothing` (returns null, no save, no mutation).
    - `AC5 - a pin saves the position of the selected draft listing, clears the selection and confirms saved or
      replaced` (first vs already positioned; only updatePositionForAgent called; no event/notification; other
      records untouched).
    - `AC6 - an outside-neighbourhood pin is stored as sent with the verification notice and an inside pin has none`.
    - `AC7 - an unsolicited pin attaches to nothing and returns the guidance and chooser button`.
    - `AC7 - a save failure keeps the selection retryable and a second pin saves once` (throw once then real/return
      listing; selection still present after failure; deleted after retry; log contains no coordinates/owner/chat).
    - `AC8 - cancel discards an active selection without touching the listing and returns the cancelled copy`;
      `AC8 - cancel with no selection returns no message`.
    - `AC8 - an expired selection is discarded with the expired copy on pin, action, start and cancel`; `AC8 - a
      selection inside the configured window stays active and saves normally`; `AC8 - expiry uses the configured
      system-wide window and the same boundary for every tenant`.
    - `AC9 - a pin-less channel returns the unsupported explanation and optional Partner Central button and writes
      nothing`.
    - `AC12 - a selected listing that left draft is not written and the selection clears with the expired copy`;
      `AC12 - selections are read and written only for the calling agent's tenant` (verify repository calls scoped to
      tenant context; other agent selection not exposed).

- [ ] **Step 1: Write the failing unit tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PositionCaptureServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — service/methods absent.
- [ ] **Step 2: Implement `PositionCaptureService`** with private helpers for presentation resolution, selection
  touch/save/delete, verification/tenant gating and reply builders; keep the package free of Telegram imports; never
  create/modify a listing outside `ListingService.updatePositionForAgent`; never log coordinates/owner/label/chat id.
- [ ] **Step 3: Run the focused tests and expect PASS** (same command).
- [ ] **Step 4: Commit.** `git add` the service and test; commit
  `feat(server): add the channel-neutral position capture flow`.

---

### Task 5: Telegram location input, `/position` command, callbacks, `/annuler` and bot menu

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/model/TelegramModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt`
- Verify/Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMapping.kt`
- Modify/Create tests:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramWebhookRegistrationTest.kt`,
  `TelegramWebhookTransportTest.kt`, `TelegramPollingTransportTest.kt`, `TelegramClientTest.kt`,
  `TelegramUpdateHandlerTest.kt`.

**Interfaces:**
- Consumes: `#749`–`#752` `TelegramCommand`/`TelegramCallbackHandler`/`TelegramUpdateHandler`/`TelegramClient`,
  `AgentTelegramService.findByChatId`, `TenantSessionScope.reopen`, `TenantContext`, `TelegramOnboardingMapping`,
  `OnboardingConversationService.cancel`, and Task 4 `PositionCaptureService`.
- Produces:
  - `TelegramModels.kt`:
    ```kotlin
    data class TelegramLocation(
        @get:JsonProperty("latitude") val latitude: Double = 0.0,
        @get:JsonProperty("longitude") val longitude: Double = 0.0,
    )
    ```
    add `@get:JsonProperty("location") val location: TelegramLocation? = null` to `TelegramMessage` (defaults keep
    existing updates/tests unchanged).
  - `TelegramChannelCapabilities`: a constant `val TELEGRAM_CAPABILITIES = ChatCapabilities(supportsLocationPin = true)`
    in `onboarding.server.telegram` (Telegram supports location pins; no Telegram type leaks into core).
  - `OnboardingTelegramCommand`:
    - parses command heads as in `#749`/`#752`; add `/position` beside `/ajouter` and `/annuler`: non-private chat →
      existing group refusal + *Ouvrir la discussion privée* `https://t.me/$botUsername`; private unlinked chat →
      existing linking instructions (no tenant URL); private linked chat → run in `TenantContext` +
      `TenantSessionScope.reopen()`, call `positionService.start(link.agentId, TELEGRAM_CAPABILITIES)`, map reply;
      exception → log ids/action/outcome only and return `conversation.unavailable()` mapped; always clear
      `TenantContext` in `finally`;
    - location message branch (`message.location != null`), before text/photo handling: private linked chat → in tenant
      context/reopen call `positionService.onPin(link.agentId, latitude, longitude, TELEGRAM_CAPABILITIES)` and map
      reply (a null reply stays null/default `OK`); a location in a group or unlinked chat returns null and stores
      nothing; exception → log ids/outcome only (no coordinates/chat id) and return `unavailable`; always clear
      `TenantContext`;
    - `/annuler` branch: keep the existing chat gate; in the linked private chat run both
      `conversation.cancel(link.agentId)` (draft, `#752`) and `positionService.cancelCommand(link.agentId)` and
      concatenate their non-empty messages in that order (position selection reply first, then draft reply) into one
      `TelegramReply`; if both are empty return an empty `TelegramReply` (no message/default `OK`); exception →
      `unavailable`, clear context in `finally`;
    - other slash commands and non-location media branches keep their `#749`/`#751` behavior.
  - `OnboardingTelegramCallbackHandler`: `handles(data) = data?.startsWith("onb:") == true` stays; in `handle` route
    `POSITION`, `POSITION_CANCEL` and `position-listing:<id>` actions to `positionService.onAction(link.agentId,
    action, TELEGRAM_CAPABILITIES)` (after the same private-chat/unlinked/tenant-context gate; no draft is required),
    answer the callback and remove the tapped keyboard as in `#749`, send mapped replies; a null result changes nothing
    and sends no message; exceptions clear context and return/map `unavailable` with no coordinate/listing/chat data
    logged; draft actions (`#749`–`#752`) keep routing to `conversation.onAction` unchanged.
  - `TelegramConfiguration`: `MENU_COMMANDS` derived from
    `OnboardingMenu.commands(TELEGRAM_CAPABILITIES)` mapped to `TelegramBotCommand` — Telegram registers `/ajouter` =
    *Ajouter un bien* and `/position` = *Capturer la position d'un bien* in order; transports still call
    `setMyCommands(MENU_COMMANDS)` with failure logged without crashing (existing `#749` behavior). A pin-less channel's
    menu omission is proved through `OnboardingMenu`; no new adapter is added.
  - `TelegramOnboardingMapping.toReply`: works unchanged; verify `onb:position-cancel` and
    `onb:position-listing:<id>` callback data are ≤ 64 UTF-8 bytes (long id safe; validate/guard action length).
  - Tests:
    - `OnboardingTelegramCommandTest`: `AC1 - /position in a linked private chat runs in its tenant context and clears
      it`; `AC1 - /position in a group or unlinked chat changes nothing`; `AC1 - a /position failure replies
      unavailable and logs no personal data`; `AC5 - a location message maps coordinates to onPin and maps the reply`;
      `AC7 - a location message in a group or unlinked chat is ignored and stores nothing`;
      `AC12 - a location failure replies unavailable and logs no coordinates or chat id`; `AC8 - /annuler clears both
      a pending selection and an onboarding draft, and sends no message when both are empty`; existing `/ajouter`/
      `/annuler`/text/photo tests kept passing.
    - `OnboardingTelegramCallbackHandlerTest`: `AC4 - onb:position-listing selects the listing, answers the callback
      and sends the pin request`; `AC8 - onb:position-cancel cancels the selection and sends the cancelled copy`;
      `AC4 - a forged/foreign listing action changes nothing and sends nothing`; `AC9 - onb:position starts the
      chooser with Telegram capabilities`; `AC12 - an exception in a position action answers once, logs no
      coordinates/chat id and clears TenantContext`; existing draft/photo/confirm callback tests preserved.
    - `TelegramOnboardingMappingTest`: `AC11 - position actions encode with the onb prefix within 64 bytes and empty
      replies map to no outgoing message`.
    - `TelegramWebhookRegistrationTest`/`TelegramWebhookTransportTest`/`TelegramPollingTransportTest`/`TelegramClientTest`:
      `AC1 - bot menu registers /ajouter as Ajouter un bien and /position as Capturer la position d'un bien` (menu
      call includes both in order; disabled transport makes none; a failing menu call does not fail start);
      `AC11 - a Telegram location update parses latitude and longitude` (update JSON mapping test in
      `TelegramUpdateHandlerTest` or model test).

- [ ] **Step 1: Write/update the failing adapter/model/menu tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest,TelegramOnboardingMappingTest,TelegramWebhookRegistrationTest,TelegramWebhookTransportTest,TelegramPollingTransportTest,TelegramClientTest,TelegramUpdateHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — location model, `/position`, position service wiring/menu absent.
- [ ] **Step 2: Implement the location model, command/callback routing, `/annuler` combination and menu
  registration**; keep the thin adapter boundary and log only ids/actions/outcomes.
- [ ] **Step 3: Run the focused tests and expect PASS** (same command).
- [ ] **Step 4: Commit.** `git add` the platform/telegram, onboarding telegram, config and test files; commit
  `feat(server): handle /position, location pins and the position menu in Telegram`.

---

### Task 6: End-to-end webhook tests, regression updates and final verification

**Files:**
- Create: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingPositionEndpoint.sql`
- Create:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPositionCaptureEndpointTest.kt`,
  `TelegramPositionCaptureErrorEndpointTest.kt`, `TelegramPositionCaptureIsolationEndpointTest.kt`.
- Modify existing onboarding endpoint tests/helpers under
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`:
  `AbstractTelegramOnboardingEndpointTest.kt` (add `sendLocation(chatId, latitude, longitude)` and position-update
  helpers), `TelegramOnboardingConfirmEndpointTest.kt`/`TelegramOnboardingSaleConfirmEndpointTest.kt`/
  `TelegramOnboardingPhotoConfirmEndpointTest.kt` (handoff now includes the reminder), and
  `TelegramOnboardingEntryEndpointTest.kt`/`TelegramOnboardingIsolationEndpointTest.kt`/draft lifecycle tests for the
  updated menu/handoff/`/annuler` expectations.

**Interfaces:**
- Consumes: `#749`–`#752` endpoint test base/helpers (`sendText`, `tap`, `sendPhotoMessage`, mocked `TelegramClient`,
  `@MockitoBean Clock`, MySQL repos, GreenMail, storage) and production code from Tasks 1–5.
- Produces:
  - Fixture `OnboardingPositionEndpoint.sql`: reuse tenants 1 (`partnerCentralUrl`) and 2 with the system-wide
    configured TTL (48 h by default — no per-tenant TTL column or value);
    verified agents 20 (tenant 1) and 90 (tenant 2), unverified linked agent, linked chats 1000/2000; locations
    Yaoundé with Bastos/Biyem-Assi/Nlongkak and Douala with Bonapriso; customers/parties Étienne Nkoulou (mandate 203,
    Appartement/Bastos, rental 150 000 XAF/month, DRAFT, no position), Chantal Mbarga (mandate 208, Appartement/Bastos,
    rental 175 000 XAF/month, DRAFT, no position), Mireille Ebongue (mandate 197, Maison/Bonapriso, sale 45 000 000
    XAF, DRAFT, existing latitude/longitude), a non-draft listing (PUBLISHED), and another agent's/tenant's draft
    listing; synthetic `.test` data and approximate coordinates.
  - Webhook tests:
    - `TelegramPositionCaptureEndpointTest`:
      `AC1 - /position from a linked verified agent lists drafts; unlinked, unverified and group chats get their guidance and change nothing`;
      `AC2 - all the agent's draft listings are listed with exact labels including a positioned listing and similar bastos apartments, excluding non-draft and foreign listings`;
      `AC3 - a sole draft is offered directly and no draft gives the Partner Central fallback (button only with tenant URL)`;
      `AC4 - tapping a listing saves the selection and sends the pin request or replacement warning; forged/foreign/non-draft choices select nothing`;
      `AC5 - sending a location pin saves the selected listing coordinates, clears the selection and sends the saved/replaced confirmation; a second pin replaces again`;
      `AC6 - an outside-neighbourhood pin is stored as sent with the outside notice and an inside pin has no notice`;
      `AC8 - /annuler, Annuler and an expired selection clear the selection with the cancelled/expired copy; a selection within the configured window saves; the system-wide window applies to both tenant 1 and tenant 2`;
      `AC10 - Location and Vente onboarding handoff messages include the later-position reminder`.
    - `TelegramPositionCaptureErrorEndpointTest`:
      `AC7 - an unselected pin attaches to nothing and returns the explanation and chooser button`;
      `AC7 - a save failure (mocked ListingService failure on updatePositionForAgent) keeps the selection, returns save-failed with Annuler, and a retry saves once`;
      `AC8 - /annuler in a group or unlinked chat follows the onboarding guidance, with no selection/draft changes`;
      `AC12 - a listing that left DRAFT after selection is not written, the selection clears and the expired copy is sent`.
    - `TelegramPositionCaptureIsolationEndpointTest`:
      `AC12 - tenant 2's chat never lists, selects, cancels or writes tenant 1's listings or selection, and forged callbacks change nothing`;
      `AC12 - captured onboarding/position logs over list, capture, outside, save-failure and expiry contain no coordinates, owner names, e-mails, WhatsApp, chat id or message text`;
      `AC9 - Telegram menu carries /position as Capturer la position d'un bien (verified through the transport/menu tests), while a pin-less capability omits it`.
    - Updated regression assertions: existing confirm/handoff tests for Location, Vente and photos assert the
      reminder paragraph; existing entry/menu tests expect both menu commands; existing `/annuler` draft tests keep
      passing with no pending selection; all `#749`–`#752` webhook flows still create/read the same records.
  - Tests use `@Sql` fixtures and `clean.sql` (which now clears `T_POSITION_SELECTION` before `T_LISTING`), fixed
    clock, mocked `TelegramClient` argument captor, MySQL repositories for stored `latitude`/`longitude`, selection
    and listing status, GreenMail for no new notifications, and a Logback `ListAppender` for privacy assertions.

- [ ] **Step 1: Add the fixture and write/update the endpoint tests** above; run the focused position endpoint tests
  against local MySQL and GreenMail and see the expected failures/missing wiring.
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion to make it pass); run
  the focused position endpoint tests plus the existing onboarding endpoint tests and expect PASS.
- [ ] **Step 3: Run the full server verification** `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server` and the recreated standing prototype mirror
  `docs/prototype/server/telegram-onboarding/`, the new migration and tests; no `ndopify-dto`, web app, `docs/prd`
  README/index, `AGENTS.md`, `pom.xml` or CLI change; `docs/prototype/server/mail/` (if present) and the PRD
  prototype on `bir` untouched. Grep that
  `onboarding/server/{domain,dao,conversation,service,job}` imports no `platform.telegram` class; grep copy for exact
  prototype strings and absence of scheduled-reminder copy; grep that logs/errors never include latitude/longitude,
  owner data, listing label, message text or chat id; confirm no hard-coded `FCFA`/date patterns in copy logic and no
  new background job/configuration key.
- [ ] **Step 5: Commit.** `git add` the fixture/tests (and any production fix from Step 2); commit
  `test(server): cover position capture from the chat end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: Bot menu and /position gate linked verified agents and refuse unlinked, unverified and group chats
  note: The Telegram bot menu entry and chat gating need a real bot chat; the ui/api runners are off in the profile (verify in TEST Telegram).
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC2
  type: manual
  title: All of the agent's draft listings are listed and labelled to tell similar properties apart
  note: Telegram inline listing buttons and their rendering cannot be driven by the ui/api runners (both off in the profile); verify in TEST Telegram.
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC3
  type: manual
  title: A sole draft is offered directly and an empty list points to Partner Central
  note: The sole-listing and empty-list bot screens need a real Telegram chat; the ui/api runners are off in the profile (verify in TEST Telegram).
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC4
  type: manual
  title: Choosing a listing binds the selection and asks for the location pin or replacement
  note: Tapping a Telegram inline listing choice and receiving the pin-request (or replacement) message needs a real bot chat; no runner is active in the profile.
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC5
  type: covered
  title: A location pin saves or replaces the chosen draft listing's position and confirms it
  note: Saving and replacing the listing latitude/longitude, clearing the selection and the confirmation copy are proved by AC5 unit and webhook integration tests against MySQL; TEST configuration adds nothing and no runner drives Telegram pins.
- ac: AC6
  type: covered
  title: A position outside the neighbourhood is kept as sent and left for verification to flag
  note: The shared neighbourhood rule, storing the pin unchanged and the outside notice are proved by AC6 geo/unit and webhook integration tests; no deployed dependency changes it.
- ac: AC7
  type: manual
  title: An unselected pin attaches to nothing and a save failure is explained and retryable
  note: Sending a location pin without a selection and retrying after a failed save need a real Telegram bot conversation; the ui/api runners are off in the profile.
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC8
  type: manual
  title: /annuler, Annuler or the expiry window clears an unfinished selection
  note: The Telegram /annuler command, Annuler buttons and the expired-selection reply need a real bot chat; the server-side expiry logic is covered by AC8 tests, no runner is active in the profile.
  prototype: docs/prototype/server/telegram-onboarding/position.html
- ac: AC9
  type: covered
  title: A channel without pin support omits the action or explains and points to Partner Central
  note: The capability flag, menu omission and unsupported explanation are proved by AC9 core/menu tests; TEST Telegram supports pins, so a deployed check adds nothing.
- ac: AC10
  type: manual
  title: The onboarding handoff reminds of the later capture and never-captured stays draft
  note: The handoff message with the later-capture reminder must be seen in a real Telegram onboarding confirmation; the ui/api runners are off in the profile.
  prototype: docs/prototype/server/telegram-onboarding/onboarding.html
- ac: AC11
  type: covered
  title: The position-capture core is channel-neutral and the Telegram adapter only translates
  note: Core tests without Telegram types and adapter mapping/location tests prove neutrality and translation; TEST adds no observable check.
- ac: AC12
  type: covered
  title: Selections and position writes stay tenant/agent isolated, draft-only, private and log-free
  note: Two-tenant isolation, forged actions, draft-only re-check, captured-log privacy and exact-location visibility are proved by AC12 webhook integration and log-capture tests; no deployed runner changes them.
```
