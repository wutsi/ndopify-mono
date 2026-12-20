# Server show a single acknowledgement per photo batch in chat onboarding (#819) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #819 · **Epic:** #748 (PRD-004) · **Prerequisites:** #749, #750, #751, #752, #753, #783, #786, #793 (merged)
**Base:** f7fc99bc62774985a6c947fdbe8e3fa82d21075f
**Builds on:** none

**Goal:** In the Telegram property onboarding conversation, a batch of photos sent at the optional photo step — a
Telegram album or consecutive photo messages — produces a single acknowledgement message in the chat, updated in place
as photos arrive to show the final count (`1 photo sur 20 enregistrée…` /
`N photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.`) with the *Continuer* button; reaching 20 photos
turns that message into the cap notice with *Continuer* instead of the count; invalid-photo refusals are still sent as
their own message; leaving the photo step ends the batch, so a later batch gets its own single acknowledgement.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` conversation and its
Telegram adapter delivered by `#749`–`#793`. The conversation core stores one channel-opaque acknowledgement reference
on the agent's draft (`T_ONBOARDING_DRAFT.photo_ack_message_id`, nullable, new expand-only migration) and returns a
`PhotoReply(reply, acknowledgement)` from `OnboardingConversationService.onPhoto`: the batch acknowledgement message
carries the stored reference (`PhotoAcknowledgement(previousMessageId)`) so the adapter updates it with
`TelegramClient.editMessageText`, or, on the first photo of a batch, sends it with `TelegramClient.sendMessage` (now
returning the sent message id) and records the id through
`OnboardingConversationService.recordPhotoAcknowledgement`. The reference is cleared when the agent leaves the photo
step (*Continuer*/*Passer*) and disappears with the draft (confirmation, restart, `/annuler`, expiry). An edit that
fails falls back to a new acknowledgement message and records its id; a failed acknowledgement delivery is contained
and never turned into "service unavailable" (the photo is already kept). No copy, prototype, DTO, REST endpoint, web
page, configuration key or dependency changes. **Design choice (batch delimitation):** the story delegates the choice
between Telegram `media_group_id` grouping with a debounce and updating one status message in place; this plan
chooses the **in-place update of one acknowledgement message per visit to the photo step** — no timer, no scheduler
job, deterministic when photos arrive slowly, a file is invalid or the cap is reached, and its end state is exactly
the approved prototype's `photos-attached` state. The core→adapter seam is a `PhotoReply` result plus an opaque
`Long?` draft field (weighed against a `ChatMessage` slot flag resolved by the adapter: the flag would leak into every
reply type and still need the persisted id, while the result type keeps `ChatMessage` generic and confines the id to
the photo turn — DEEP-7).

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JUnit 5 + `kotlin.test`, `mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`,
Maven with ktlint and JaCoCo, Flyway (MySQL).

**Spec:** [story #819](https://github.com/wutsi/ndopify-mono/issues/819) — its enriched body (acceptance criteria
AC1–AC6, prototype mapping, dependencies, risks, assumptions) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype is
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md)
and hub
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/index.html).
It already shows the target end state — the `photos-attached` state renders the prompt bubble, a two-photo album
bubble and one count bubble `2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.` with *Continuer* — so
there is **no prototype delta** and no designer dispatch: AC1 `photos-attached`, `photos`; AC2 `photos-invalid`; AC3
`photos-limit`; AC4 `photos`, `photos-skipped`, `recap`, `recap-sale`, `recap-modify`, `recap-modify-sale`; AC5 no
screen; AC6 `photos-attached`. The standing prototype mirror `docs/prototype/server/telegram-onboarding/` needs no
change for this story. The previous slices' plans are the baseline for every existing interface: [818
plan](818-server-show-a-national-whatsapp-example-and-unblock-numbers.md) (open, not merged; shares no path, flow or
signature with this plan), [793 plan](793-server-make-the-owner-s-whatsapp-country-code-optional-in-ch.md), [786
plan](786-server-ask-the-property-category-before-the-type-in-chat-onb.md), [783
plan](783-server-enter-key-facts-as-structured-questions-in-chat-onboa.md), [753
plan](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md), [752
plan](752-server-resume-cancel-or-expire-an-onboarding-draft.md), [751
plan](751-server-attach-optional-photos-during-the-chat-onboarding.md), [750
plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md), [749
plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only — the `onboarding` conversation domain (`OnboardingDraftEntity`, `ChatModels`,
  `OnboardingConversationService`), its Telegram adapter (`OnboardingTelegramCommand`, `TelegramClient`), one new
  Flyway migration and their tests. No `ndopify-dto`, REST endpoint, web app, e-mail template, copy change
  (`OnboardingCopy` untouched), prototype or `docs/prototype` change, `AGENTS.md`, `GLOSSARY.md`, `pom.xml`, CLI,
  PRD `README.md`/index or configuration key change; never narrate the feature in `AGENTS.md`. Follow [root
  `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is reused verbatim in French, code/KDoc/tests English; `kotlin.test` assertions and `mockito-kotlin` mocks;
  tests mirror the main package. No new dependency, no new network call, no new job or scheduler.
- **Batch delimitation and acknowledgement rule (KISS-1, KISS-3, KISS-5, DRY-1, YAGNI-1, YAGNI-6):** one
  acknowledgement message per visit to the photo step, updated in place: `OnboardingConversationService.onPhoto`
  returns `PhotoReply(reply, acknowledgement)`; the acknowledgement is the existing `photosCountPrompt(count)` or
  `photosLimitPrompt()` message (existing copy and *Continuer*) with `PhotoAcknowledgement(previousMessageId =
  draft.photoAckMessageId)`; the first photo of a batch has `previousMessageId = null` (send then record); the refusal
  `photosInvalidPrompt()` and every prompt/replay reply are not acknowledgements (sent as today). An extra photo at
  the cap (20 kept photos) stores nothing and posts no new acknowledgement: when the draft already holds a reference
  the reply is empty (the cap notice is already displayed), otherwise the cap notice is sent as the acknowledgement.
  The reference is cleared (`photoAckMessageId = null`) whenever the draft leaves `PHOTOS` for `RECAP`
  (*Continuer*/*Passer*). No debounce timer, no `media_group_id` buffering, no scheduled flush, no batching key on the
  photos.
- **Channel neutrality and seam (SOC-1, SOC-3, DEEP-1, DEEP-2, DEEP-5, DEEP-7):** the
  `onboarding.server.conversation`/`domain`/`service` packages still import no `platform.telegram` type;
  `PhotoReply`/`PhotoAcknowledgement` and the draft's `photoAckMessageId: Long?` are channel-neutral values (the id is
  opaque to the core: the core stores and hands it back, never interprets it).
  `OnboardingConversationService.recordPhotoAcknowledgement(agentId, messageId)` is the adapter's only write of the
  reference. Seam tests: the conversation service is in-process logic tested through its interface with in-memory
  draft/photo stubs (`OnboardingPhotoConversationTest`); the Telegram adapter and client are owned-remote ports
  mocked in unit and webhook tests (existing pattern); the draft reference is persisted through the real MySQL test
  database (`OnboardingDraftRepositoryTest`, endpoint tests).
- **Data, tenancy and privacy (TEN-1, TEN-2, TEN-6, TEN-8, DATA-1, DATA-2, DATA-3, SEC-1, SEC-4, SEC-5, PRIV-1,
  PRIV-2, PRIV-13, PRIV-19):** the only schema change is one nullable column on the existing tenant-scoped
  `T_ONBOARDING_DRAFT` — `ALTER TABLE T_ONBOARDING_DRAFT ADD COLUMN photo_ack_message_id BIGINT DEFAULT NULL;` — in a
  new expand-only migration file; the version is **the next free one when implemented** (main's head is
  `V51_0__property-onboarding-category.sql` at planning time; confirm `db/migration/common/` still ends there), never
  editing an existing migration, compatible with the previous release (old code ignores the column; existing rows
  read NULL). The column holds a channel message id only — no personal data, no content — and is dropped with the
  draft row (confirmation, restart, `/annuler`, expiry); the draft stays reachable only by its own tenant and agent
  (`@TenantId`). No chat id, message id, file id, file path or name, storage URL, image bytes, owner data or token in
  any log or error: logs keep `action=MEDIA outcome=…` only (`UNAVAILABLE`, `ACK_FAILED`). Test fixtures stay
  synthetic.
- **Telegram delivery reliability (OPS-1, OPS-4, API-4, SEC-4):** the existing bounded `TelegramClient` calls and
  configured timeouts are reused; no new retry loop. `TelegramClient.sendMessage` returns the sent message's id
  (`Long?`, from `TelegramMessageResponse.result.messageId`, null when the response carries no result) and still
  throws `TelegramException` on a failed answer. `OnboardingTelegramCommand.media` delivers the acknowledgement inside
  the chat link's tenant context: update `previousMessageId` when present; if the update fails (deleted message,
  Telegram refusal) fall back to sending a new acknowledgement and recording its id; if sending fails, contain the
  failure (`logOutcome(ACTION_MEDIA, "ACK_FAILED")`, no `unavailable` reply — the photo is already kept, the next
  photo retries with a new acknowledgement). The acknowledgement never turns a successful photo into the `unavailable`
  reply; photo download/validation/storage failures keep today's `UNAVAILABLE` + `unavailable` path.
- **Prototype and copy truth (DS-4, DS-5, WEB-5, PRIV-22):** no new or changed copy: `OnboardingCopy.photoCount`,
  `PHOTOS_LIMIT`, `PHOTOS_INVALID`, `PHOTOS_NONE`, `SKIP_LABEL`, `CONTINUE_LABEL` and the recap's `Photos : …` stay
  byte-for-byte; the end state matches the approved prototype's `photos-attached`/`photos-limit`/`photos-invalid`
  states (no prototype edit, no PRD §9 row).
- **Tests and verification (TDD-1, TDD-2, TDD-4, TDD-8, KISS-5):** every acceptance criterion AC1–AC6 has at least
  one unit, service or webhook integration test named `AC<n> - …`. Update the existing photo tests whose reply type
  changes (`OnboardingPhotoConversationTest`, `OnboardingDraftLifecycleConversationTest`, `OnboardingTelegramCommandTest`,
  `AbstractTelegramOnboardingEndpointTest`, `TelegramOnboardingPhotosEndpointTest`,
  `TelegramOnboardingDraftLifecycleEndpointTest`) without weakening an assertion. Focused command:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final
  `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL root/no
  password and GreenMail on 3025, lock `db`); format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains.

## Review Focus

1. **Two acknowledgement messages for one batch, or the wrong message edited.** Only the acknowledgement turn
   (`PhotoAcknowledgement` non-null) may update a message; the adapter updates `previousMessageId` in the update's own
   chat only, sends once then records the returned id, and never edits a prompt, refusal or recap message or another
   chat's message. The conversation returns `previousMessageId = null` on the first photo of a batch and the recorded
   id on every following one, and returns an empty reply (no acknowledgement) for an extra photo at the cap when a
   reference is already held. Pinned by the AC1/AC3 tests.
2. **A failed update or send turned into "service unavailable", or a duplicate at the cap.** A deleted acknowledgement
   message falls back to a new message and records its id; a failed send is contained and logged (`ACK_FAILED`)
   without the `unavailable` reply and without losing the kept photo; an extra photo at 20 never updates the message
   to the identical cap text (no Telegram "message is not modified" bounce) and never sends a second notice. Pinned by
   the AC3/AC6 tests.
3. **The reference outlives the batch or leaks across tenants/chats.** `photoAckMessageId` is set only by
   `recordPhotoAcknowledgement` on the agent's own draft at `PHOTOS`, cleared when `SKIP`/`CONTINUE` moves the draft to
   `RECAP`, and vanishes with the draft on confirmation, restart, `/annuler` and expiry; the stored id never appears
   in a log, an exception or another chat's `editMessageText`. Pinned by the AC4/AC5 tests.
4. **Channel leak into the core, or a copy/prototype drift.** The `onboarding` core imports no `platform.telegram`
   type; `ChatModels` values stay channel-neutral; `OnboardingCopy` and `docs/prototype/` are untouched; the migration
   is a new expand-only file at the next free version, with no `ndopify-dto`, REST, web or configuration change.
   Pinned by the review diff and the scope/copy sweep in Task 4.
5. **Regression of the existing photo and onboarding flows.** The photo prompt, refusal, cap, *Passer*/*Continuer*,
   recap count, *Modifier* → *Photos*, transaction change, confirmation with photos, draft lifecycle
   (resume/restart/cancel/expire) and cleanup keep their copy and behaviour for rental and sale; the updated
   command/endpoint tests keep every earlier assertion. Pinned by the AC4/AC5 service, command and webhook tests.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingDraftEntity.kt` — adds `photoAckMessageId: Long? = null` (the opaque channel id
  of the message acknowledging the current photo batch; written by the adapter, cleared when the photo step is left,
  never logged).
- `onboarding/server/conversation/ChatModels.kt` — adds `PhotoReply(reply: ChatReply, acknowledgement:
  PhotoAcknowledgement? = null)` and `PhotoAcknowledgement(previousMessageId: Long? = null)`.
- `onboarding/server/service/OnboardingConversationService.kt` — `onPhoto` returns `PhotoReply?` and marks count/cap
  replies as acknowledgements (empty reply for an extra photo at the cap with a held reference); adds
  `recordPhotoAcknowledgement(agentId, messageId)`; clears `photoAckMessageId` when leaving the photo step for the
  recap; KDocs updated.
- `platform/telegram/TelegramClient.kt` — `sendMessage` returns the sent message's id (`Long?`), KDoc updated;
  `sendMessageRows`, `editMessageText` unchanged.
- `onboarding/server/telegram/OnboardingTelegramCommand.kt` — the media path delivers acknowledgements in place
  (update or send + record) inside the tenant context, with update-failure fallback and contained delivery failure;
  KDoc updated.
- `src/main/resources/db/migration/common/V<next-free>_0__property-onboarding-photo-ack.sql` — the next free version
  when implemented (`V51_0` was main's head at planning time),
  `ALTER TABLE T_ONBOARDING_DRAFT ADD COLUMN photo_ack_message_id BIGINT DEFAULT NULL;` (expand-only).

**Tests (under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/dao/OnboardingDraftRepositoryTest.kt` — AC5: the acknowledgement reference round-trips on the
  draft, defaults to null and stays tenant-scoped.
- `onboarding/server/service/OnboardingPhotoConversationTest.kt` — updated for `PhotoReply`; new AC1–AC5 tests
  (acknowledgement references across a batch, clearing on *Continuer*/*Passer*, invalid no acknowledgement, cap with
  and without a reference, refusal/later batch, another agent/tenant isolation).
- `onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt` — the two `onPhoto` calls read
  `PhotoReply.reply`; add expiry clearing the reference.
- `onboarding/server/telegram/OnboardingTelegramCommandTest.kt` — updated for `PhotoReply`; new AC1–AC6 adapter tests
  (send + record, update in place, invalid sent as its own message, cap, update failure fallback, failed send
  contained, logs clean, tenant context).
- `platform/telegram/TelegramClientTest.kt` — AC1: `sendMessage` returns the sent message id and null without a
  result.
- `onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt` — stubs `sendMessage` to return increasing
  message ids per test and captures `editMessageText` calls for assertions (a small `EditedMessage` helper beside
  `SentMessage`).
- `onboarding/server/endpoint/TelegramOnboardingPhotosEndpointTest.kt` — updated existing photo assertions (now
  updates) plus AC1–AC4 and AC6 webhook tests.
- `onboarding/server/endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt` — updated consecutive-photo assertions
  (the second photo updates the acknowledgement) and the reference cleared on restart/cancel/expiry.
- `onboarding/server/endpoint/TelegramOnboardingPhotoConfirmEndpointTest.kt` — run unchanged (photos still attach and
  the confirmation deletes the draft holding the reference); no assertion loosened.
- No fixture or `clean.sql` change: the new column is nullable and existing SQL fixtures insert without it.

---

### Task 1: The draft acknowledgement reference and the channel-neutral photo turn

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt`
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V<next-free>_0__property-onboarding-photo-ack.sql`
- Modify test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`

**Interfaces:**
- Produces on `OnboardingDraftEntity`: `val photoAckMessageId: Long? = null` (add it at the end of the constructor),
  KDoc: the channel's opaque identifier of the message that acknowledges the current photo batch; written by the
  channel adapter after the first acknowledgement is sent, handed back on the next photo to update that message in
  place, cleared when the photo step is left and dropped with the draft; channel-opaque, never logged.
- Produces the migration, e.g. `V52_0__property-onboarding-photo-ack.sql` **only if that is the next free version
  when implemented** (confirm `common/` still ends at `V51_0`; never a lower version with Flyway out-of-order off):
  ```sql
  ALTER TABLE T_ONBOARDING_DRAFT
      ADD COLUMN photo_ack_message_id BIGINT DEFAULT NULL;
  ```
  (expand-only; no existing migration edited; existing rows read NULL.)
- Produces in `ChatModels.kt`:
  ```kotlin
  /**
   * One turn at the optional photo step: the [reply] to send, and the [acknowledgement] when the reply is the batch
   * acknowledgement (the count line or the cap notice with *Continuer*) that the channel updates in place for the
   * batch. An acknowledgement reply carries exactly one message; [PhotoAcknowledgement.previousMessageId] is the id
   * of the message already acknowledging this batch, or null for the first acknowledgement of a batch.
   */
  data class PhotoReply(val reply: ChatReply, val acknowledgement: PhotoAcknowledgement? = null)

  /**
   * How the channel delivers a photo batch acknowledgement: [previousMessageId] is the channel's opaque id of the
   * message already acknowledging the batch, to update in place (null starts a new acknowledgement whose id the
   * adapter records through
   * [com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService.recordPhotoAcknowledgement]). Never
   * logged.
   */
  data class PhotoAcknowledgement(val previousMessageId: Long? = null)
  ```
- Consumes nothing new; additive, no callers yet.

- [ ] **Step 1: Write the failing repository test.**
  In `OnboardingDraftRepositoryTest`, extend `every answer is saved and read back by agent` with
  `photoAckMessageId = 77L` saved and `assertEquals(77L, row?.photoAckMessageId)`, and add
  `AC5 - the acknowledgement reference is null by default and scoped to its tenant`: tenant 1 saves a draft at
  `OnboardingStep.PHOTOS` with `photoAckMessageId = 501L` for agent 20 and one without it for agent 30; assert agent
  20's row reads 501L and agent 30's is null; in tenant 2, `findByAgentId(20L)` is null (no reference leaks) and
  agent 90's own saved reference reads back. Reuse the ids/agents the existing fixture
  `/db/test/onboarding/OnboardingDraftRepository.sql` already provides.
- [ ] **Step 2: Run the test and see it fail**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftRepositoryTest' -Dsurefire.failIfNoSpecifiedTests=false`):
  `photoAckMessageId` is unknown / the column is missing.
- [ ] **Step 3: Add the entity field, the `ChatModels` types and the migration** at the next free version.
- [ ] **Step 4: Run the test and expect PASS** (same command); then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the entity, `ChatModels.kt`, the migration and the test; commit
  `feat(server): store the onboarding photo acknowledgement reference`.

---

### Task 2: The conversation service acknowledges a batch once and clears the reference when the step ends

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify tests:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt`

**Interfaces:**
- Produces `fun onPhoto(agentId: Long, photo: IncomingPhoto): PhotoReply?`:
  - no draft → `null` (unchanged); expired / unverified / not at `PHOTOS` → `PhotoReply(reply)` with
    `acknowledgement = null` (the same reply as today, still touching a non-photo-step draft as today);
  - at `PHOTOS`: `PhotoOutcome.Accepted(n)` → `save(current)` and `PhotoReply(ChatReply.one(acknowledgement message),
    PhotoAcknowledgement(current.photoAckMessageId))` where the message is `OnboardingCopy.photosLimitPrompt()`'s
    message when `n >= OnboardingRules.MAX_PHOTOS`, else `OnboardingCopy.photosCountPrompt(n)`'s message;
    `PhotoOutcome.Limit` → `touch(current)` and, when `current.photoAckMessageId != null`,
    `PhotoReply(ChatReply(emptyList()))` (the cap notice is already displayed; no new message), else
    `PhotoReply(OnboardingCopy.photosLimitPrompt(), PhotoAcknowledgement(null))`; `PhotoOutcome.Invalid` →
    `touch(current)` and `PhotoReply(OnboardingCopy.photosInvalidPrompt())` (`acknowledgement = null`; the refusal is
    its own message and leaves the batch acknowledgement untouched).
  - A storage failure from `photoService.accept` still propagates.
- Produces `fun recordPhotoAcknowledgement(agentId: Long, messageId: Long)`: loads the agent's draft in the caller's
  `TenantContext`; no-op when there is no draft or its step is not `PHOTOS`; otherwise saves
  `draft.copy(photoAckMessageId = messageId)` through `save` (refreshing `modifiedAt`). KDoc: the adapter's write of
  the channel's opaque acknowledgement message id, only while the photo step is active.
- Changes `onPhotosAction`: the `SKIP`/`CONTINUE` branch that moves to `RECAP` saves `draft.copy(step = RECAP,
  editing = false, changingTransaction = false, photoAckMessageId = null)`; every reply is unchanged.
- Updates the class KDoc (photos paragraph) and the `onPhoto`/`recordPhotoAcknowledgement` KDocs.
- Keeps the channel-neutral imports (no `platform.telegram`).

- [ ] **Step 1: Write the failing service tests** in `OnboardingPhotoConversationTest` (update existing
  `onPhoto(...)!!` reads that assert on the reply to `.reply`) and add:
  - `AC1 - a batch of accepted photos returns the same acknowledgement reference on each photo` — the first `onPhoto`
    returns `OnboardingCopy.photosCountPrompt(1)` with `PhotoAcknowledgement(previousMessageId = null)`; after
    `recordPhotoAcknowledgement(AGENT_ID, 501L)` and photo count 1, the second accepted photo returns
    `photosCountPrompt(2)` with `PhotoAcknowledgement(previousMessageId = 501L)`; the draft stays at `PHOTOS`, its
    `photoAckMessageId` is 501L and the photos are kept (count 2).
  - `AC2 - an invalid file is not an acknowledgement and leaves the batch reference untouched` — with
    `photoAckMessageId = 501L` and `PhotoOutcome.Invalid`, `onPhoto` returns `PhotoReply(OnboardingCopy.
    photosInvalidPrompt())` (acknowledgement null), keeps 501L and the photo count.
  - `AC3 - the 20th photo acknowledges with the cap notice and an extra photo at the cap replies nothing` —
    `Accepted(20)` returns `photosLimitPrompt()` as the acknowledgement with the held reference; `Limit` with the
    reference held returns `PhotoReply(ChatReply(emptyList()))` (no acknowledgement, no reply); `Limit` with no
    reference returns `photosLimitPrompt()` as the acknowledgement with `previousMessageId = null`; every case
    touches the draft and keeps 20 photos.
  - `AC4 - leaving the photo step clears the acknowledgement reference so a later batch starts a new one` — with
    `photoAckMessageId = 501L`, `onAction(SKIP)` and `onAction(CONTINUE)` (count ≥ 1) save the draft at `RECAP` with
    `photoAckMessageId = null` and the same recap replies as today; reopening via `Modifier` → `Photos` then a first
    accepted photo returns `PhotoAcknowledgement(previousMessageId = null)`; `recordPhotoAcknowledgement(AGENT_ID,
    777L)` records 777L; `recordPhotoAcknowledgement` at `RECAP` or with no draft changes nothing.
  - `AC5 - another agent's draft and a photo outside the photo step neither hold nor change a reference` —
    `recordPhotoAcknowledgement` for an agent with no draft is a no-op; an expired draft's `onPhoto` returns the
    expired reply with no acknowledgement; `onPhoto` at `RECAP` returns the recap with no acknowledgement; an
    unverified agent gets the unverified reply with no acknowledgement and stores nothing.
  - Update the existing AC2/AC3/AC4 tests to the new `PhotoReply` shape without weakening their assertions (singular
    copy, recap counts, 20-photo flow, transaction change, edit reopen).
  In `OnboardingDraftLifecycleConversationTest` update the two `service.onPhoto(...)!!` reads to `.reply` and add
  `AC5 - an expired draft drops its acknowledgement reference` (store a draft at `PHOTOS` with `photoAckMessageId =
  501L`, expire it, `onPhoto` returns the expired reply with no acknowledgement and the draft is discarded).
- [ ] **Step 2: Run the focused conversation tests and see them fail**
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingPhotoConversationTest,OnboardingDraftLifecycleConversationTest' -Dsurefire.failIfNoSpecifiedTests=false`.
- [ ] **Step 3: Implement the `PhotoReply` return, the acknowledgement branches, `recordPhotoAcknowledgement` and the
  clearing on leaving the photo step.**
- [ ] **Step 4: Run the tests and expect PASS** (same command).
- [ ] **Step 5: Commit.** `git add` the service and tests; commit
  `feat(server): acknowledge a photo batch once in the onboarding conversation`.

---

### Task 3: The Telegram client returns the sent message id and the adapter updates the acknowledgement in place

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt`
- Modify tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt`

**Interfaces:**
- `TelegramClient.sendMessage(chatId: Long, text: String, buttons: List<TelegramButton> = emptyList()): Long?` — same
  payload and `check()`, returns `response.result?.messageId` (null when Telegram's answer has no result); KDoc says
  the id is the sent message's id, opaque and never logged. Existing callers ignore the return value;
  `sendMessageRows` and `editMessageText` keep their signatures.
- `OnboardingTelegramCommand` keeps `replyTo(message)` and the private-chat/link gate; `media(message)` changes:
  - inside `inTenant(link)`: select and download as today (download exceptions still propagate to the outer
    `UNAVAILABLE` catch), call `conversation.onPhoto(link.agentId, photo)`; `null` → return `null` (the update
    handler answers `OK`, as today);
  - when `turn.acknowledgement == null`: return `TelegramOnboardingMapping.toReply(turn.reply)` (the refusal, prompt,
    expired/unverified reply, or empty reply for an extra photo at the cap);
  - when `turn.acknowledgement != null`: map the single message of `turn.reply` with `TelegramOnboardingMapping`.
    `toReply` (its text and buttons), then deliver the acknowledgement and return `TelegramReply(emptyList())` so
    `TelegramUpdateHandler` sends nothing more:
    - `previousMessageId != null` → try `client.editMessageText(chatId, previousMessageId, outgoing.text,
      outgoing.buttons)`; on failure fall through to the send path;
    - send path → `val sentId = client.sendMessage(chatId, outgoing.text, outgoing.buttons)`; when `sentId != null`,
      `conversation.recordPhotoAcknowledgement(link.agentId, sentId)` inside the same `inTenant` block;
    - any failure of the update/send/record is contained: `logOutcome(ACTION_MEDIA, "ACK_FAILED")`, the method still
      returns `TelegramReply(emptyList())` (never `unavailable`), and logs no chat id, message id, text, file
      id/path/name, bytes or URL.
  - The outer catch keeps `logOutcome(ACTION_MEDIA, "UNAVAILABLE")` + `conversation.unavailable()` for
    download/`onPhoto` failures only.
  - Update the class KDoc accordingly (acknowledgement updated in place or sent and recorded; fallback on update
    failure; `ACK_FAILED`; never logs message ids).

- [ ] **Step 1: Write the failing tests.**
  - `TelegramClientTest`: `AC1 - sendMessage returns the sent message id` — stub `http.post` returning
    `TelegramMessageResponse(ok = true, result = TelegramMessage(messageId = 77L))`, assert
    `client.sendMessage(123L, "OK") == 77L`; and `AC1 - sendMessage returns null when the response carries no message`
    with `TelegramMessageResponse(ok = true)` asserting null; keep the existing payload/button assertions passing.
  - `OnboardingTelegramCommandTest`: update every media test stub to `PhotoReply` and add:
    - `AC1 - the first accepted photo sends one acknowledgement and records its message id` (stub `onPhoto` →
      `PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null))`, `sendMessage` returns 77L; assert
      one `client.sendMessage(CHAT_ID, photoCount(1), [Continuer])`, `conversation.recordPhotoAcknowledgement(AGENT_ID,
      77L)`, reply `TelegramReply(emptyList())`, tenant cleared);
    - `AC1 - a following photo updates the recorded acknowledgement instead of sending` (`PhotoAcknowledgement(501L)`;
      verify `client.editMessageText(CHAT_ID, 501L, photoCount(2), [Continuer])`, never `sendMessage`, never
      `recordPhotoAcknowledgement`);
    - `AC2 - a refusal is sent as its own message and leaves the acknowledgement alone`
      (`PhotoReply(OnboardingCopy.photosInvalidPrompt())`; mapped reply returned, no update, no record);
    - `AC3 - the cap notice is updated as the acknowledgement and an extra photo at the cap sends nothing`
      (`PhotoAcknowledgement(501L)` with `photosLimitPrompt()` → one update, no send;
      `PhotoReply(ChatReply(emptyList()))` → `TelegramReply(emptyList())`, no client call);
    - `AC4 - a later batch without a recorded reference sends a new acknowledgement` (`PhotoAcknowledgement(null)`
      after a batch was recorded → `sendMessage` then `recordPhotoAcknowledgement` with the new id, not an update);
    - `AC6 - a deleted acknowledgement falls back to a new message and records the new id` (`editMessageText` throws
      `TelegramException("Bad Request: message to edit not found")`, `sendMessage` returns 88L; one send of
      `photoCount(2)`, `recordPhotoAcknowledgement(AGENT_ID, 88L)`, reply `TelegramReply(emptyList())`, no
      `unavailable`);
    - `AC6 - a failed acknowledgement send is contained and never replies unavailable` (`sendMessage` throws; reply
      `TelegramReply(emptyList())`, no `conversation.unavailable()`, no `recordPhotoAcknowledgement`, one warn log
      without chat id, message id, text or file data);
    - `AC5 - media logs carry no chat id, message id, file id, path, name, bytes or owner data` (extend the existing
      captured-log test over the acknowledgement send/update/fallback paths; the log events contain only the action
      and outcome);
    - keep the existing group/unlinked/no-draft/oversize/getFile-failure tests (updated to `PhotoReply`).
- [ ] **Step 2: Run the focused tests and see them fail**
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramClientTest,OnboardingTelegramCommandTest' -Dsurefire.failIfNoSpecifiedTests=false`.
- [ ] **Step 3: Implement the `sendMessage` return value and the acknowledgement delivery in
  `OnboardingTelegramCommand`.**
- [ ] **Step 4: Run the tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the client, the command and tests; commit
  `feat(server): update the photo acknowledgement in place on Telegram`.

---

### Task 4: Webhook tests end to end, regression update and final verification

**Files:**
- Modify:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingPhotosEndpointTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt`

**Interfaces:**
- `AbstractTelegramOnboardingEndpointTest`:
  - stub `client.sendMessage(any(), any(), any())` to return increasing message ids from a per-test counter (e.g.
    starting at 9000L), reset per test, so the adapter records an id on the first acknowledgement of every test;
    `sentMessages()` stays as today;
  - add `data class EditedMessage(val chatId: Long, val messageId: Long, val text: String, val buttons:
    List<TelegramButton>)` and `editedMessages()` capturing `client.editMessageText(chatId, messageId, text, buttons)`
    in call order (reset by `clearInvocations(client)` in the send helpers; note `tap` also triggers the callback
    handler's keyboard-removal `editMessageText`, so assert on the captured entry matching the acknowledgement text
    and message id).
- `TelegramOnboardingPhotosEndpointTest` (updated existing tests + new):
  - AC2 existing test: `first = upload("file-1", …)` asserts one `SentMessage` `photoCount(1)` + *Continuer* and that
    the draft's `photoAckMessageId` equals that message's id; `second = upload("file-2", …)` asserts **no** new
    `SentMessage` and one `EditedMessage` on the recorded message id with `photoCount(2)` + *Continuer*; the stored
    photos, paths, bytes and recap assertions stay as today.
  - AC3 existing test: after the first valid photo the recorded acknowledgement exists; the PDF/oversize/pixel-bomb
    refusals return the refusal as `SentMessage` with *Passer* and leave the acknowledgement message id and stored
    files unchanged; the 19 bulk uploads update the same acknowledgement message to `photoCount(2)` …
    `photoCount(19)` then `PHOTOS_LIMIT` + *Continuer* on the 20th; the extra photo at the cap returns no sent and no
    edited message; the stored photo count stays 20 and the recap shows `Photos : 20 photos`.
  - AC4 existing test: `Modifier` → `Photos` then `upload("p3", …)` sends a **new** acknowledgement (`SentMessage`
    `photoCount(3)` + *Continuer*, `photoAckMessageId` replaced by its id) while the earlier acknowledgement message
    id is untouched; closing and transaction change keep photos and recap counts as today.
  - New: `AC1 - consecutive photos of one batch update one acknowledgement message to the final count` — two uploads
    after `walkToPhotos`: one `SentMessage` (`photoCount(1)`) then one `EditedMessage` on its id (`photoCount(2)`),
    tap *Continuer* → recap `Photos : 2 photos`, nothing created.
  - New: `AC4 - a new batch after leaving the photo step gets its own acknowledgement` — two uploads (one send + one
    update), tap `onb:continue` (recap), tap `onb:modify`, tap `onb:edit:photos` (the prompt shows the kept count),
    upload a third photo → a new `SentMessage` `photoCount(3)` + *Continuer*, the draft's `photoAckMessageId` is the
    new message's id, the first acknowledgement message was not updated again, `Photos\nPhotos : 3 photos` on the next
    recap, nothing created.
  - New: `AC5 - another tenant's chat neither updates nor inherits the acknowledgement reference` — tenant 1's draft
    at the photo step acknowledges a photo (reference recorded); a photo sent from `OTHER_TENANT_CHAT_ID` (tenant 2)
    stores nothing for tenant 1, leaves tenant 1's draft and its `photoAckMessageId` unchanged, and no
    `editMessageText` targets tenant 1's message from that update.
  - New: `AC6 - a deleted acknowledgement message is replaced by a new one and later photos keep updating the new
    message` — stub `editMessageText` to throw `TelegramException("Bad Request: message to edit not found")` for the
    first acknowledgement message id; upload a second photo → no `unavailable` reply, a new `SentMessage`
    `photoCount(2)` + *Continuer* with the draft's `photoAckMessageId` now the new id; upload a third photo → one
    `EditedMessage` on the new id (`photoCount(3)`), no further `SentMessage`; the stored photos are all kept and the
    recap shows `Photos : 3 photos`.
- `TelegramOnboardingDraftLifecycleEndpointTest`: update the consecutive-photo assertions to the send-then-update
  shape; assert `photoAckMessageId` is null after `onb:restart`, after `/annuler`, after the draft expires, and that
  the confirmation deletes the draft holding it.
- `TelegramOnboardingPhotoConfirmEndpointTest`: verify it still passes unchanged (the confirmation deletes the draft
  holding the reference; acknowledgement updates do not alter the confirmation assertions).

- [ ] **Step 1: Update the abstract helper and the existing endpoint tests; add the new webhook tests; run the
  focused endpoint tests and see the expected failures.**
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingPhotosEndpointTest,TelegramOnboardingDraftLifecycleEndpointTest,TelegramOnboardingPhotoConfirmEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (local MySQL root/no password and GreenMail on 3025).
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion to pass); run the
  focused endpoint tests and expect PASS.
- [ ] **Step 3: Run the full server verification:**
  `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server` (the entity, `ChatModels`, the conversation service, `TelegramClient`,
  `OnboardingTelegramCommand`, the new migration and the tests listed above); no `ndopify-dto`, REST endpoint, web
  app, `OnboardingCopy`, `docs/prototype`, `docs/prd`, `AGENTS.md`, `GLOSSARY.md`, `pom.xml` or CLI change; grep that
  `onboarding/server/{domain,dao,conversation,service}` imports no `platform.telegram` class; grep that no log or
  exception carries chat id, message id, `fileId`, `filePath`, `fileName`, `bytes`, storage `url` or owner data;
  confirm the new migration is a single `ALTER TABLE T_ONBOARDING_DRAFT ADD COLUMN photo_ack_message_id BIGINT DEFAULT
  NULL;` and that `common/` had no migration above the chosen version; confirm `OnboardingCopy` and
  `docs/prototype/server/telegram-onboarding/` are unchanged.
- [ ] **Step 5: Commit.** `git add` the tests (and any production fix from Step 2); commit
  `test(server): cover the single photo batch acknowledgement end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "A batch of photos shows one acknowledgement message with the final count and Continuer"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap the proposed city (for example \"Yaoundé\")."
    - "Tap a neighbourhood (for example \"Bastos\")."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit."
    - "Send \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.819-ac1@exemple.test\"."
    - "Send \"+237 6 90 00 00 42\" for the owner's WhatsApp number; the bot sends the photo question."
    - "Send three images together as one Telegram album (or three photos one after another)."
    - "Read the bot's acknowledgement, then tap \"Continuer\"."
  expect:
    - "After the three photos, the thread shows a single bot acknowledgement bubble reading \"3 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with a \"Continuer\" button (Telegram may mark the bubble as edited)."
    - "No separate \"1 photo sur 20 enregistrée…\" or \"2 photos sur 20 enregistrées…\" acknowledgement bubble is left in the thread."
    - "Tapping \"Continuer\" shows the recap with \"Photos : 3 photos\" and the attestation; no \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with photos-attached (two photos in one bubble, then one count bubble with Continuer). Sending the photos as separate messages instead of an album leaves the same single acknowledgement bubble with the final count (covered by tests)."
- ac: AC2
  type: manual
  title: "Invalid files keep the refusal and leave the batch acknowledgement and kept photos unchanged"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter, then walk to the photo question as in AC1 (Location, Résidentiel, Appartement, the proposed city and a neighbourhood, skip the three key facts, \"150K FCFA\", \"2\", \"1\", \"12 mois\", \"Maintenant\", owner \"Test\" \"QA\" \"qa.819-ac2@exemple.test\", WhatsApp \"+237 6 90 00 00 42\")."
    - "Send two images as one album; wait for the acknowledgement bubble."
    - "Send a PDF file (or any non-image file) as a document."
    - "Read the bot's reply, then send one more image."
  expect:
    - "After the album, the thread has one acknowledgement bubble reading \"2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with \"Continuer\"."
    - "After the PDF, the bot replies \"Photo refusée : envoyez une image de 5 Mo au plus, ou passez.\" with a \"Passer\" button; the acknowledgement bubble still reads \"2 photos…\" and no other count bubble appears."
    - "After the extra image, the acknowledgement bubble reads \"3 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with \"Continuer\", and no additional count bubble appears."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with photos-invalid (refusal with Passer). Sending a file over 5 Mo or an invalid image behaves the same (covered by tests)."
- ac: AC3
  type: covered
  title: "Reaching 20 photos shows the cap notice in the acknowledgement and adds nothing more"
  note: "The 20-photo cap, the cap notice replacing the count in the acknowledgement message and the no-extra-message rule for an extra photo are decided by the conversation core and adapter and pinned by the AC3 service, command and webhook tests against MySQL and the mocked Telegram client; the in-place message update on TEST is exercised by AC1's manual script, so a 20-photo walk adds nothing."
- ac: AC4
  type: manual
  title: "A later batch gets its own acknowledgement and the step, recap and Modifier behave as today"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter, then walk to the photo question as in AC1 (Location, Résidentiel, Appartement, the proposed city and a neighbourhood, skip the three key facts, \"150K FCFA\", \"2\", \"1\", \"12 mois\", \"Maintenant\", owner \"Test\" \"QA\" \"qa.819-ac4@exemple.test\", WhatsApp \"+237 6 90 00 00 42\")."
    - "Send two images as one album; wait for the acknowledgement bubble."
    - "Tap \"Continuer\" and read the recap."
    - "Tap \"Modifier\", then tap \"Photos\"."
    - "Send one image."
    - "Read the bot's messages, then tap \"Continuer\" and read the recap."
  expect:
    - "The recap after the first batch shows \"Photos : 2 photos\" and the attestation; no \"Mandat créé.\" message appears."
    - "After tapping \"Photos\", the bot asks the photo question showing the kept count with a \"Continuer\" button (\"2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\")."
    - "After the new image, a new acknowledgement bubble reads \"3 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with \"Continuer\"; the earlier acknowledgement bubble still reads \"2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\"."
    - "The final recap shows \"Photos : 3 photos\" and the attestation; nothing is created before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with recap-modify (the Photos entry) and recap-edited (updated recap). The sale conversation behaves the same; Passer with no photo and Continuer without a photo are covered by tests."
- ac: AC5
  type: covered
  title: "The acknowledgement stays in the agent's draft, is private in logs and disappears with the draft"
  note: "Draft ownership, tenant isolation, the reference clearing on leaving the step and on confirmation/restart/cancel/expiry, and log hygiene are proved by the AC5 repository, conversation, command and webhook tests (another tenant's chat and logs captured); TEST configuration adds nothing."
- ac: AC6
  type: manual
  title: "A deleted acknowledgement message is replaced by a new one without losing the photo"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter, then walk to the photo question as in AC1 (Location, Résidentiel, Appartement, the proposed city and a neighbourhood, skip the three key facts, \"150K FCFA\", \"2\", \"1\", \"12 mois\", \"Maintenant\", owner \"Test\" \"QA\" \"qa.819-ac6@exemple.test\", WhatsApp \"+237 6 90 00 00 42\")."
    - "Send one image; the bot replies with the count bubble."
    - "In Telegram, delete that bot acknowledgement message."
    - "Send another image; read the bot's reply."
    - "Send a third image; read the bot's messages."
    - "Tap \"Continuer\" and read the recap."
  expect:
    - "After the first image the bot posts \"1 photo sur 20 enregistrée. Envoyez d'autres photos ou continuez.\" with \"Continuer\"."
    - "After deleting that message and sending the second image, the bot posts a new count bubble reading \"2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with \"Continuer\"; no \"Le service est indisponible pour le moment…\" message appears."
    - "After the third image, that new bubble reads \"3 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.\" with \"Continuer\" and no additional count bubble appears."
    - "The recap shows \"Photos : 3 photos\" and the attestation; nothing is created before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with photos-attached (the single count bubble with Continuer). A Telegram error while updating the message follows the same replacement path (covered by tests)."
```
