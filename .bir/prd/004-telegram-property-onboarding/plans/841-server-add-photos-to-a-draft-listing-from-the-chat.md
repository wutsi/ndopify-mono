# Server add photos to a draft listing from the chat (#841) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #841 · **Epic:** #748 (PRD-004)

**Base:** c8a20ca8f7e07d58317d27b2a80254619d6cc8fc

**Builds on:** none

**Goal:** Add the separate, later Telegram `/photos` (*Ajouter des photos*) flow: a linked, KYC-verified agent picks
one of **all** their DRAFT listings — told apart by type, neighbourhood, mandate number, owner, compact price and
photo count — and sends images that attach to that listing under the existing listing photo rules (JPEG/PNG/WEBP,
5 MB each, 20 per listing counting existing photos), are counted and acknowledged (one message per batch, updated in
place), invalid files are refused in French and retryable, the 20-photo cap is explained and points to Partner
Central, a photo without a chosen listing attaches to nothing and explains how to add, and `/annuler` or the 48 h
expiry window clears the pending selection. Only adding is offered from the chat; the onboarding photo step is
unchanged.

**Architecture:** `modules/ndopify-server` only. The channel-neutral `onboarding` domain gains a photo-upload flow
(`PhotoUploadService`), its pending-selection row (`T_PHOTO_SELECTION`, one per agent), the approved copy/actions and
a shared draft-listing identity resolver extracted from position capture. The `listing` domain gains a
system-facing draft-photo write (`ListingImageService.addDraftPhotoForAgent`) that validates bytes, stores the file
outside any lock and records a `PENDING_VERIFICATION` image under a locked transaction, reusing the listing photo
rules. The Telegram adapter gains `/photos`, the `/photos` bot-menu entry, callback and media routing (the
onboarding photo step keeps precedence), the in-place batch acknowledgement (`PhotoAcknowledgement`, as #819), and
`/annuler` coordination. No REST endpoint, DTO, HTML page, Partner Central change or new external call is added.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, Maven with ktlint and JaCoCo. Telegram adapter over the existing `TelegramClient`.

**Spec:** [story #841](https://github.com/wutsi/ndopify-mono/issues/841). Its enriched body is the design artifact:
context, acceptance criteria AC1–AC10, prototype mapping/approval, risks, assumptions and out of scope. `UI: yes`
comes from [PRD-004](../README.md) (status `ready`). The approved delta is
[`prototype/photos.html`](../prototype/photos.html), with its design note [`prototype/README.md`](../prototype/README.md)
(assumption 14, approved 2026-12-21) and the PRD §9 row `Prototype delta, #841`. Copy the approved French strings
verbatim. The sibling plans are the baseline:
[#753 (position capture)](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md),
[#819 (single photo-batch acknowledgement)](819-server-show-a-single-acknowledgement-per-photo-batch-in-chat.md)
and the merged [#834 (furnishing and amenities)](834-server-ask-furnishing-water-electricity-and-access-in-chat-o.md),
whose code and prototype are already on the base.

## Global Constraints

- **Scope (BIND-1, SOC-1, SOC-4, KISS-1, YAGNI-1, YAGNI-2):** `modules/ndopify-server` (the `onboarding` and `listing`
  domains, the Telegram adapter, one Flyway script) and this story's delta in the standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, PRD or `pom.xml` change. No removal, reordering or cover
  choice from the chat; no photos on listings that have left DRAFT; no change to the onboarding photo step, the
  listing photo rules, verification, publication, public wizards or dispatch.
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package; every KDoc says what the class/method is for and the non-obvious rules (DOC-2, DOC-3).
- **The approved prototype is the baseline (DRY-1, KISS-5):** every French string lives once in `OnboardingCopy`,
  copied verbatim from the approved states and assumption 14 of the prototype design note:
  - Menu: *Ajouter un bien* (`/ajouter`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien*
    (`/position`, pin-capable channel only) in that order.
  - Chooser: meta `Ajouter des photos`, bold *Choisissez le bien parmi tous vos biens en brouillon :*; sole chooser
    meta `Ajouter des photos`, bold *Choisissez le bien :*, then
    `Un seul bien en brouillon — {identity} ({N photos / 20}).` *Annuler* (`PHOTO_UPLOAD_CANCEL` action).
  - Listing label `{type}, {neighbourhood} · mandat n° N · {owner} · {compact price}[/ mois] — {N photo(s) / 20}`
    with `0 photo / 20` and `1 photo / 20` singular, `2 photos / 20` and more plural; chooser in ascending listing
    id order (197, 203, 208 in the sample); `({N photos / 20}).` in parentheses right after the identity in the
    request and cap notice.
  - Request: meta `Ajouter des photos`, `{identity} ({N photos / 20}).`, bold *Envoyez les photos du bien. Images
    uniquement, 5 Mo au plus chacune, 20 photos au plus.* (reuse `PHOTOS_PROMPT`), *Annuler*.
  - Acknowledgement: *Photo ajoutée à {identity}.* (one added in the batch) / *N photos ajoutées à {identity}.*
    (an album), then *N photos sur 20 enregistrées. Envoyez d'autres photos, ou /annuler pour terminer.*
    (*1 photo sur 20 enregistrée. …* for one; N is the listing's updated total, existing photos included), *Annuler*;
    one acknowledgement message per batch, updated in place (`PhotoAcknowledgement`, #819).
  - Refusal: *Photo refusée : envoyez une image de 5 Mo au plus.* with *Annuler*.
  - Cap (choosing a listing at 20 photos, or a further photo at 20): meta `Ajouter des photos`,
    `{identity} ({N photos / 20}).`, *Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez
    dans Partner Central.* with *Ouvrir Partner Central* and *Annuler*; after an accepted 20th photo the count line
    becomes *20 photos sur 20 enregistrées.* followed by that cap sentence, with *Ouvrir Partner Central* and
    *Annuler*.
  - No draft listing: meta `Ajouter des photos`, *Vous n'avez aucune annonce en brouillon pour le moment. Complétez
    vos annonces dans Partner Central.* with *Ouvrir Partner Central* (tenant `partnerCentralUrl` itself).
  - Unsolicited photo: *Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos.*
    with *Ajouter des photos* (starts the chooser).
  - Listing left draft: *L'annonce {identity} n'est plus en brouillon. Aucune photo n'a été enregistrée. Envoyez
    /photos pour choisir un autre bien.* with *Ajouter des photos*.
  - Save failure: *La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer.* with *Annuler*.
  - Cancelled: *Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.* with
    *Ajouter des photos*.
  - Expired: *La sélection du bien a expiré. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.* with
    *Ajouter des photos*.
  - `Ouvrir Partner Central` links to `{partnerCentralUrl}/listings/{id}/photos` for a chosen listing and to
    `{partnerCentralUrl}` for the no-draft fallback; the button is omitted when the tenant has no `partnerCentralUrl`
    (the existing rule). The ask lines are bold (`ChatMessage.emphasis`), as #817; the acknowledgement, refusals,
    cap, cancelled, expired, unsaved, sole listing body and chooser labels carry no bold.
- **Partner Central's photo rules, kept in sync (DRY-1):** the authoritative cap is
  `ListingImageService.MAX_PHOTOS = 20` (same as Partner Central's `ListingRules.MAX_PHOTOS`); `OnboardingRules.MAX_PHOTOS`
  delegates to it (as it already delegates the deposit/advance bound to `RentalTerms.MAX_MONTHS`). A listing's photo
  count is **all** its existing `T_LISTING_IMAGE` rows whatever their status (pending, verified or rejected), the
  same count Partner Central's photos page uses (`ListingPhotoController`: `room = MAX_PHOTOS - images.size`). A
  photo is validated from its bytes by `DirectUploadService.check` (JPEG/PNG/WEBP, 5 MB, `ndopify.image.max-pixels`),
  stored under the existing public listing folder `listings/<id>/images/<uuid>.<ext>` and recorded as a
  `PENDING_VERIFICATION` `PHOTO` row with the storage public URL — exactly like `ListingImageService.upload`, with no
  access service call (the caller is the agent's own chat) and no event, notification, verification or publication.
  Check order in the write: ownership + `DRAFT`, cap, then bytes (as `OnboardingPhotoService.accept` checks the cap
  before the bytes).
- **Channel-neutral core (SOC-1, SOC-2):** nothing under `onboarding.server` except `onboarding.server.telegram`
  imports `platform.telegram.*`; the core knows no Telegram type. New action tokens are plain strings in
  `OnboardingActions` (`photo-upload`, `photo-upload-cancel`, `photo-upload-listing:<id>`); each stays within
  Telegram's 64-byte callback limit once prefixed with `onb:` (`TelegramOnboardingMappingTest` pins it).
- **Persistence and change safety (DATA-1, DATA-2, DATA-3, TEN-1, TEN-2, TEN-8, API-3):** one new forward migration in
  `db/migration/common/`, versioned **the next free `V<n>_0__` when implemented** (the base's head is
  `V55_0__mandate-visit-fee-backfill`, after #834's `V53_0__property-onboarding-amenities` and the visit-fee `V54_0`
  and `V55_0`; confirm `common/`'s head then, never a lower or reused version), named
  `photo-upload-selection`. It creates `T_PHOTO_SELECTION` with `tenant_id`, the `UNIQUE (tenant_id, agent_id)` and
  the `(tenant_id, modified_at)` index; expand-only, no existing migration edited. No enum is persisted. The entity
  carries `@TenantId` and `@Version`, and every read/write runs in the caller's `TenantContext` (TEN-6 tests run as
  a second tenant).
- **Security and privacy (AUTH-1, AUTH-2, AUTH-3, AUTH-4, SEC-1, SEC-3, SEC-4, SEC-5, PRIV-2, PRIV-13, PRIV-19):**
  only the linked, KYC-verified agent's own DRAFT listings in its linked tenant are offered or written; a forged,
  foreign or non-draft listing changes nothing. Photo bytes, storage paths, public URLs, owner names, e-mails,
  WhatsApp numbers, message text and chat ids never appear in logs or error messages — logs carry ids and outcome
  only. Fixtures are synthetic (`.test` e-mails) and never a credential.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has at least one test named
  `AC<n> - …`, at its level: unit tests for copy, actions, menu, the service with mocked collaborators, the listing
  photo write; integration through `POST /telegram/webhook` against MySQL (mocked `TelegramClient`, local storage)
  for the observable conversation, selections, rows, files and logs. Write the failing test first and report
  red → green in the PR. No new external call (the existing bounded `TelegramClient.downloadFile`/`sendMessage` stay
  as they are, OPS-1/OPS-2).

## Review Focus

1. **The 20-photo cap and the count basis.** The count is every image row of the listing whatever its status; two
   concurrent uploads on a listing at 19 photos must leave exactly 20 rows (the locked `findByIdForUpdate` re-check
   inside one transaction, Task 3; the webhook tests Task 6). A photo at the cap stores nothing and returns the cap
   notice; the stored object is deleted best-effort whenever the locked re-check rejects it or the row insert fails.
2. **Onboarding photo-step precedence and the stray-photo rule.** A photo sent at the onboarding photo step belongs
   to the onboarding draft even when a pending photo selection exists (`OnboardingConversationService.onPhoto` is
   consulted first and unchanged there). Any other photo with no pending selection — including with an onboarding
   draft sitting at another step — attaches to nothing and gets the `unsolicited-photo` reply, replacing #751's
   current-prompt re-send; the conversation service returns null outside the photo step (Task 4), and the adapter
   turns that into the unsolicited reply (Task 5, tests Task 6).
3. **The in-place acknowledgement.** The first accepted photo of a batch sends a new acknowledgement and records its
   message id on the selection; following photos edit that message through `editMessageText` with the updated batch
   and total counts; a deleted message or a Telegram refusal falls back to a new message and records the new id; an
   acknowledgement delivery failure is logged `ACK_FAILED` and never becomes `unavailable` (the photo is already
   stored). Re-choosing a listing starts a new batch. The cap acknowledgement carries *Ouvrir Partner Central* and
   *Annuler*; further photos at the cap store nothing.
4. **Selection lifecycle and `/annuler` order.** Expiry (the shared system-wide `ndopify.onboarding.draft.ttl-hours`
   window, 48 h default, strict cutoff) wins over every interaction — start, action, photo, cancel — and discards the
   row first. The *Annuler* button clears only the photo selection; `/annuler` clears the position selection, then
   the photo selection, then the onboarding draft, sending each applicable message in that order and no message when
   nothing is pending. A listing that left `DRAFT` (or vanished / is foreign) stores nothing, clears the selection
   and gets the left-draft or expired reply.
5. **Copy, emphasis, counts and fallback links drift.** Watch for `0 photo / 20` or `1 photo / 20` written plural;
   the acknowledgement's first line using the listing total instead of the batch count (or vice versa); `\n\n`
   paragraph breaks in the photo-upload copy (as position capture); a bold line on the acknowledgement, refusal or
   cap notice; a non-bold asking line on the chooser, sole chooser or photo request; a plain space instead of the
   tenant-formatted compact price; a hard-coded `FCFA`; or a Partner Central button rendered when
   `partnerCentralUrl` is absent or pointing anywhere other than `{partnerCentralUrl}` (no-draft) or
   `{partnerCentralUrl}/listings/{id}/photos` (chosen listing).

## Design of the new interfaces (DEEP-5, DEEP-7)

- **Why a `PhotoUploadService` beside `PositionCaptureService` (DEEP-1, DEEP-7).** The two later flows share their
  listing-chooser shape but not their effects (position writes coordinates; photo upload accepts files and keeps a
  batch acknowledgement). Inlining the photo flow into `PositionCaptureService` would give one class two concerns
  (SOC-1); a shared generic "later action" abstraction would need a type parameter over effects and a second
  implementation only for tests (KISS-1, DEEP-1). The shared *knowledge* is the draft-listing identity format,
  extracted to `DraftListingIdentity` (used by both) over the pure `PositionListingLabel.identity`, and the chooser
  prompt constants renamed to neutral names in `OnboardingCopy` (DRY-1). Rejected alternatives: one
  `T_POSITION_SELECTION` row with a `kind` column and widened unique key (rewrites a shipped migration path and
  forces the two flows to share a selection lifecycle); a generic `ListingSelectionService` (over-abstraction for two
  flows with different payloads).
- **Reusing `PhotoReply` / `PhotoAcknowledgement` for the upload acknowledgement (DEEP-2, KISS-1).** The onboarding
  photo step already carries "reply + acknowledgement (previous message id)" across the channel seam; the photo
  upload returns the same `PhotoReply` and the adapter shares one delivery helper (`editMessageText` fallback
  `sendMessage`, record the sent id). Rejected alternative: a new `UploadAcknowledgement` type and a second delivery
  path (duplicate Telegram mechanics for the same behaviour).
- **Two-phase listing write with `TransactionTemplate` (DEEP-4, DEEP-5, AGENTS.md *Locking*).**
  `ListingImageService.addDraftPhotoForAgent(listingId, agentId, bytes, declaredSize): DraftPhotoUpload` validates
  and stores the object outside any lock, then calls `tx.execute { … }` to lock the listing row
  (`ListingRepository.findByIdForUpdate`), re-check ownership/`DRAFT`/cap and save the `ListingImageEntity`. The
  dependency behind the seam is in-process (repositories + storage provider); unit tests mock them, the webhook
  tests cross the seam against MySQL and the local storage. Rejected alternative: one `@Transactional` method
  calling `storage.store` while holding the lock (breaks the no-lock-during-I/O rule); a separate recorder bean (an
  extra seam for a pattern `TransactionTemplate` already provides elsewhere: `OfferAnswerService`, `ContractService`,
  `KycService`, `MatchVisitReminderService`).
- **`OnboardingConversationService.onPhoto` returns null outside the photo step (DEEP-2).** Returning `null` for a
  draft that is not at `PHOTOS` (and for no draft) lets the adapter route the photo to the photo upload or the
  unsolicited reply with one branch; the existing photo step, its expiry and its acknowledgement stay untouched.
  Rejected alternative: a boolean `isAtPhotoStep(agentId)` queried first (reads the draft twice and leaves the old
  prompt re-send in place, contradicting the approved stray-photo rule).

## File Structure

**Production (under `modules/ndopify-server/src/main/`):**

- `resources/db/migration/common/V<next>_0__photo-upload-selection.sql` — the `T_PHOTO_SELECTION` table.
- `kotlin/com/wutsi/ndopify/onboarding/server/domain/PhotoSelectionEntity.kt` — new entity.
- `kotlin/com/wutsi/ndopify/onboarding/server/dao/PhotoSelectionRepository.kt` — `findByAgentId`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/DraftListingIdentity.kt` — new shared identity resolver.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt` — the channel-neutral photo-upload flow.
- `kotlin/.../onboarding/server/conversation/OnboardingCopy.kt` — photo-upload copy builders/constants; rename
  `POSITION_LIST_PROMPT` / `POSITION_SOLE_TITLE` to `LISTING_CHOOSER_PROMPT` / `LISTING_CHOOSER_SOLE_TITLE`; KDoc.
- `kotlin/.../onboarding/server/conversation/OnboardingActions.kt` — `PHOTO_UPLOAD`, `PHOTO_UPLOAD_CANCEL`,
  `photoUploadListing(id)`, `parsePhotoUploadListing`, `isPhotoUpload` (on top of #834's additions).
- `kotlin/.../onboarding/server/conversation/OnboardingMenu.kt` — `/photos` between `/ajouter` and `/position`.
- `kotlin/.../onboarding/server/conversation/OnboardingRules.kt` — `MAX_PHOTOS = ListingImageService.MAX_PHOTOS`.
- `kotlin/.../onboarding/server/service/PositionCaptureService.kt` — use `DraftListingIdentity`; constructor drops
  `locationService`/`customerService`; KDoc.
- `kotlin/.../onboarding/server/service/OnboardingConversationService.kt` — `onPhoto` returns null outside the photo
  step (on top of #834's version); KDoc.
- `kotlin/.../onboarding/server/telegram/OnboardingTelegramCommand.kt` — `/photos` command, `/annuler` order, media
  routing and shared acknowledgement delivery; KDoc.
- `kotlin/.../onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` — route photo-upload actions beside
  position actions, keeping #834's in-place branch; KDoc.
- `kotlin/.../config/platform/TelegramConfiguration.kt` — KDoc comment only (menu now includes `/photos`).
- `kotlin/.../listing/server/service/DraftPhotoUpload.kt` — new sealed outcome type.
- `kotlin/.../listing/server/service/ListingImageService.kt` — `MAX_PHOTOS`, `count(listingId)`,
  `addDraftPhotoForAgent`; constructor adds `ListingRepository` and `TransactionTemplate`; KDoc.
- `kotlin/.../listing/server/dao/ListingRepository.kt` — `findByIdForUpdate`.
- `kotlin/.../listing/server/dao/ListingImageRepository.kt` — `countByListingId`.
- `docs/prototype/server/telegram-onboarding/` (repo root) — this story's delta only: new `photos.html`; the
  photo-upload blocks in `index.html`, `README.md`; the *Ajouter des photos* menu entry and *Photos* header link in
  `onboarding.html` and `position.html`. Never copy the PRD prototype's files that carry sibling unmerged designs.

**Tests (under `modules/ndopify-server/src/test/`):**

- `resources/db/test/clean.sql` — `DELETE FROM T_PHOTO_SELECTION;`.
- `resources/db/test/onboarding/OnboardingPhotoUploadEndpoint.sql` — new fixture.
- `kotlin/.../onboarding/server/dao/PhotoSelectionRepositoryTest.kt` (new, reuses
  `resources/db/test/onboarding/PositionSelectionRepository.sql`).
- `kotlin/.../onboarding/server/service/PhotoUploadServiceTest.kt` (new), `DraftListingIdentityTest.kt` (new).
- `kotlin/.../onboarding/server/conversation/OnboardingCopyTest.kt`, `OnboardingActionsTest.kt`,
  `OnboardingMenuTest.kt`.
- `kotlin/.../onboarding/server/service/OnboardingPhotoConversationTest.kt`, `PositionCaptureServiceTest.kt`.
- `kotlin/.../onboarding/server/telegram/OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`.
- `kotlin/.../listing/server/service/ListingImageServiceTest.kt`.
- `kotlin/.../onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`,
  `TelegramPhotoUploadEndpointTest.kt` (new), `TelegramPhotoUploadErrorEndpointTest.kt` (new),
  `TelegramPhotoUploadIsolationEndpointTest.kt` (new), `TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramPositionCaptureIsolationEndpointTest.kt`, `TelegramOnboardingPhotosEndpointTest.kt`.

---

### Task 1: Mirror the approved photo-upload prototype delta, and add the approved copy, actions and menu entry

**Files:**
- Modify (prototype): `docs/prototype/server/telegram-onboarding/` — `photos.html` (new), `index.html`,
  `onboarding.html`, `position.html`, `README.md`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`,
  `OnboardingActionsTest.kt`, `OnboardingMenuTest.kt`

**Interfaces:**
- Consumes: the approved PRD-004 prototype on `bir` at `.bir/prd/004-telegram-property-onboarding/prototype/`
  (approved for story #841: `photos.html` 16 states + the hub/menu/README delta), the existing `OnboardingCopy`
  constants (`PHOTOS_PROMPT`, `ANNULER`, `OUVRIR_PARTNER_CENTRAL`, `AJOUTER_UN_BIEN`, `CAPTURER_POSITION`), the
  existing `OnboardingActions` tokens and the merged #834 `OnboardingCopy`/`OnboardingActions` additions (already on
  the base; extend them without changing their tokens).
- Produces (in `OnboardingCopy`):
  - `AJOUTER_DES_PHOTOS = "Ajouter des photos"`, `LISTING_CHOOSER_PROMPT = "Choisissez le bien parmi tous vos biens
    en brouillon :"`, `LISTING_CHOOSER_SOLE_TITLE = "Choisissez le bien :"` (renamed from `POSITION_LIST_PROMPT` /
    `POSITION_SOLE_TITLE`, same values), `PHOTO_UPLOAD_CAP`, `PHOTO_UPLOAD_MORE`, `PHOTO_UPLOAD_INVALID`,
    `PHOTO_UPLOAD_SAVE_FAILED`, `PHOTO_UPLOAD_CANCELLED`, `PHOTO_UPLOAD_EXPIRED`, `PHOTO_UPLOAD_EMPTY`,
    `PHOTO_UPLOAD_UNSOLICITED`.
  - `fun photoRatio(count: Int): String`, `fun photoUploadChoiceLabel(identity: String, count: Int): String`,
    `fun photoUploadChooser(choices: List<ChatButton>): ChatReply`,
    `fun photoUploadSole(identity: String, count: Int, choice: ChatButton): ChatReply`,
    `fun photoUploadEmpty(partnerCentralUrl: String?): ChatReply`,
    `fun photoUploadPrompt(identity: String, count: Int): ChatReply`,
    `fun photoUploadCapNotice(identity: String, count: Int, listingId: Long, partnerCentralUrl: String?): ChatReply`,
    `fun photoUploadAcknowledgement(identity: String, added: Int, total: Int, listingId: Long, partnerCentralUrl: String?): ChatReply`,
    `fun photoUploadInvalid(): ChatReply`, `fun photoUploadSaveFailed(): ChatReply`,
    `fun photoUploadCancelled(): ChatReply`, `fun photoUploadExpired(): ChatReply`,
    `fun photoUploadLeftDraft(identity: String): ChatReply`, `fun photoUploadUnsolicited(): ChatReply`.
  - In `OnboardingActions`: `const val PHOTO_UPLOAD = "photo-upload"`,
    `const val PHOTO_UPLOAD_CANCEL = "photo-upload-cancel"`,
    `fun photoUploadListing(listingId: Long): String = "photo-upload-listing:$listingId"`,
    `fun parsePhotoUploadListing(action: String?): Long?`,
    `fun isPhotoUpload(action: String?): Boolean`.
  - In `OnboardingMenu`: `commands(capabilities)` returns `/ajouter` *Ajouter un bien*, `/photos` *Ajouter des
    photos*, and (pin-capable only) `/position` *Capturer la position d'un bien*.

- [ ] **Step 1: Bring this story's prototype delta into the standing mirror.** From the `bir` branch's
  `.bir/prd/004-telegram-property-onboarding/prototype/` (`git fetch origin bir` and `git show origin/bir:<path>`
  per file, or `record.py fetch`), apply only the story #841 delta onto `docs/prototype/server/telegram-onboarding/`:
  - add `photos.html` verbatim (its 16 states and `assets/` references);
  - add the three *Ajouter des photos* hub cards, the intro sentence and the header *Photos* flow link to
    `index.html`;
  - add the *Ajouter des photos* menu entry and the *Photos* header link to `onboarding.html` (the `menu` state and
    header only — keep every other state) and to `position.html` (the `menu` and `unsupported-menu` states and
    header only);
  - add the story #841 blocks to `README.md`: the `photos.html` screen paragraph, the *State switch* note, Flow 3
    and its risk rows in *UX-1*, the two *Photo upload* rows in *UX-2*, the *Photo upload (story #841)* copy block,
    the *Photo upload delta (story #841)* design-system block, the story #841 *UX-4* critique record and *UX-5*
    paragraph, and assumption 14 (approved).
  Verify: `diff -ru .bir/prd/004-telegram-property-onboarding/prototype docs/prototype/server/telegram-onboarding`
  shows no difference for this delta's blocks, and `onboarding.html` keeps 113 states and `position.html` 17.
- [ ] **Step 2: Write the failing copy, actions and menu tests** (in `OnboardingCopyTest`, `OnboardingActionsTest`,
  `OnboardingMenuTest`), each named after its criterion:
  - `AC1 - photo upload menu label and chooser prompt match the approved prototype`: `AJOUTER_DES_PHOTOS`,
    `LISTING_CHOOSER_PROMPT`, the chooser message `"Ajouter des photos\n\nChoisissez le bien parmi tous vos biens en
    brouillon :"` with the asking line emphasized and *Annuler* (`PHOTO_UPLOAD_CANCEL`).
  - `AC2 - photo upload chooser labels and count format match the approved prototype`: `photoRatio(0) == "0 photo /
    20"`, `1 → "1 photo / 20"`, `2 → "2 photos / 20"`, `20 → "20 photos / 20"`; `photoUploadChoiceLabel` gives
    *Maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA — 20 photos / 20*,
    *Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois — 2 photos / 20*,
    *Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois — 0 photo / 20*.
  - `AC3 - photo upload sole and no-draft chooser copy match the prototype`: the sole message
    `"Ajouter des photos\n\nChoisissez le bien :\n\nUn seul bien en brouillon — {identity} (2 photos / 20)."` with
    the emphasized `Choisissez le bien :`, the choice button and *Annuler*; `photoUploadEmpty("https://npc.example")`
    has the meta, the no-draft sentence and *Ouvrir Partner Central* `url = "https://npc.example"`, and
    `photoUploadEmpty(null)` has no button.
  - `AC4 - photo upload request and cap notice copy match the prototype`: the request
    `"Ajouter des photos\n\n{identity} (2 photos / 20).\n\nEnvoyez les photos du bien. Images uniquement, 5 Mo au plus
    chacune, 20 photos au plus."` with only the last line emphasized and *Annuler*; `photoUploadCapNotice` gives the
    meta, `{identity} (20 photos / 20).` and the cap sentence with *Ouvrir Partner Central*
    `url = "https://npc.example/listings/197/photos"` then *Annuler*, and no URL button without a base URL.
  - `AC5 - photo upload acknowledgements name the listing and the updated total`: `photoUploadAcknowledgement(id,
    added = 1, total = 3, …)` = *Photo ajoutée à {identity}.* + `3 photos sur 20 enregistrées. Envoyez d'autres
    photos, ou /annuler pour terminer.`; `added = 2, total = 4` = *2 photos ajoutées à {identity}.* + the same count
    line with 4; `total = 1` singular *1 photo sur 20 enregistrée. …*; `total = 20` gives *20 photos sur 20
    enregistrées. Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner
    Central.* with *Ouvrir Partner Central* `url = "https://npc.example/listings/203/photos"` and *Annuler*; all
    carry no emphasis.
  - `AC6 - photo upload refusal and cap messages match the prototype`: `photoUploadInvalid()` text *Photo refusée :
    envoyez une image de 5 Mo au plus.* + *Annuler*; `PHOTO_UPLOAD_CAP` exact.
  - `AC7 - photo upload unsolicited and save-failed copy match the prototype`: `photoUploadUnsolicited()` text
    *Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos.* + *Ajouter des photos*
    (`PHOTO_UPLOAD`); `photoUploadSaveFailed()` text + *Annuler*.
  - `AC8 - photo upload cancelled expired and left-draft copy match the prototype`: the three texts + *Ajouter des
    photos* (`PHOTO_UPLOAD`); the left-draft sentence carries the identity.
  - Rename the existing reference `OnboardingCopy.POSITION_LIST_PROMPT` → `OnboardingCopy.LISTING_CHOOSER_PROMPT`
    in `OnboardingCopyTest` (value unchanged).
  - `OnboardingActionsTest`: `AC4 - photo upload actions are recognised from their tokens including malformed listing
    choices` (`photoUploadListing(123) == "photo-upload-listing:123"`, parse round trip, `parsePhotoUploadListing`
    null for other tokens, `isPhotoUpload` true for the three and for a malformed prefix, false for position and
    onboarding actions).
  - `OnboardingMenuTest` (rewrite the existing test): `AC1 and AC9 - the menu lists ajouter, photos and position in
    order, while a pin-less channel omits only position`.
- [ ] **Step 3: Run them to see them fail**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingActionsTest,OnboardingMenuTest' -Dsurefire.failIfNoSpecifiedTests=false`
  — expect FAIL (new constants/functions absent).
- [ ] **Step 4: Implement the copy, actions and menu** in `OnboardingCopy`, `OnboardingActions` and `OnboardingMenu`
  (add the photo-upload block in `OnboardingCopy`; rename the two chooser constants and update
  `positionChooserMessage()` / `positionSoleMessage()`; update the class KDoc). The builders:

  ```kotlin
  fun photoRatio(count: Int): String =
      if (count <= 1) "$count photo / ${OnboardingRules.MAX_PHOTOS}" else "$count photos / ${OnboardingRules.MAX_PHOTOS}"

  fun photoUploadChoiceLabel(identity: String, count: Int): String = "$identity — ${photoRatio(count)}"

  fun photoUploadChooser(choices: List<ChatButton>): ChatReply = ChatReply.one(
      question("$AJOUTER_DES_PHOTOS\n\n$LISTING_CHOOSER_PROMPT", choices + photoUploadCancelButton()),
  )

  fun photoUploadSole(identity: String, count: Int, choice: ChatButton): ChatReply {
      val text = "$AJOUTER_DES_PHOTOS\n\n$LISTING_CHOOSER_SOLE_TITLE\n\n" +
          "Un seul bien en brouillon — $identity (${photoRatio(count)})."
      val start = text.indexOf(LISTING_CHOOSER_SOLE_TITLE)
      return ChatReply.one(
          ChatMessage(text, listOf(choice, photoUploadCancelButton()),
              listOf(ChatSpan(start, start + LISTING_CHOOSER_SOLE_TITLE.length))),
      )
  }

  fun photoUploadPrompt(identity: String, count: Int): ChatReply = ChatReply.one(
      question("$AJOUTER_DES_PHOTOS\n\n$identity (${photoRatio(count)}).\n\n$PHOTOS_PROMPT", listOf(photoUploadCancelButton())),
  )

  fun photoUploadAcknowledgement(identity: String, added: Int, total: Int, listingId: Long, partnerCentralUrl: String?): ChatReply {
      val batch = if (added == 1) "Photo ajoutée à $identity." else "$added photos ajoutées à $identity."
      val buttons = if (total >= OnboardingRules.MAX_PHOTOS) {
          partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos") + photoUploadCancelButton()
      } else {
          listOf(photoUploadCancelButton())
      }
      return ChatReply.one(ChatMessage("$batch\n\n${photoUploadTotalLine(total)}", buttons))
  }

  private fun photoUploadTotalLine(total: Int): String = when {
      total >= OnboardingRules.MAX_PHOTOS ->
          "${OnboardingRules.MAX_PHOTOS} photos sur ${OnboardingRules.MAX_PHOTOS} enregistrées. $PHOTO_UPLOAD_CAP"
      total == 1 -> "1 photo sur ${OnboardingRules.MAX_PHOTOS} enregistrée. $PHOTO_UPLOAD_MORE"
      else -> "$total photos sur ${OnboardingRules.MAX_PHOTOS} enregistrées. $PHOTO_UPLOAD_MORE"
  }
  ```
  Add the small private helpers `photoUploadCancelButton()` (`ChatButton(ANNULER, action =
  OnboardingActions.PHOTO_UPLOAD_CANCEL)`), `photoUploadRestartButton()` (`ChatButton(AJOUTER_DES_PHOTOS, action =
  OnboardingActions.PHOTO_UPLOAD)`) and `partnerCentralButton(partnerCentralUrl, path = "")` (empty list when the
  trimmed base is blank, else one `ChatButton(OUVRIR_PARTNER_CENTRAL, url = "$base$path")`; reuse it from
  `photoUploadEmpty`, `photoUploadCapNotice` and `photoUploadAcknowledgement`). The remaining builders
  (`photoUploadEmpty`, `photoUploadCapNotice`, `photoUploadInvalid`, `photoUploadSaveFailed`,
  `photoUploadCancelled`, `photoUploadExpired`, `photoUploadLeftDraft`, `photoUploadUnsolicited`) return the exact
  approved text/buttons of Global Constraints. In `OnboardingMenu.commands`, add
  `add(ChatMenuCommand("photos", OnboardingCopy.AJOUTER_DES_PHOTOS))` between `/ajouter` and the pin-capable
  `/position`; update its KDoc.
- [ ] **Step 5: Run the tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 6: Commit.** `git add` the prototype mirror files, the three conversation files and their tests; commit
  `docs(server): port the approved photo-upload prototype and copy`.

---

### Task 2: Pending photo-upload selection storage and the shared draft-listing identity

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V<next>_0__photo-upload-selection.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/PhotoSelectionEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/dao/PhotoSelectionRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/DraftListingIdentity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureService.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/PhotoSelectionRepositoryTest.kt`
  (new, `@Sql(scripts = ["/db/test/clean.sql", "/db/test/onboarding/PositionSelectionRepository.sql"])`),
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/DraftListingIdentityTest.kt`
  (new), `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt`

**Interfaces:**
- Consumes: `OnboardingDraftPolicy.isExpired(modifiedAt, now)`, `@TenantId` and Hibernate multi-tenancy, existing
  `T_TENANT`/`T_AGENT`/`T_LISTING` fixtures, `LocationService.findByIdOrNull`,
  `CustomerService.findByIdOrNull`/`party.fullName()`, `TenantFormatter.compactMoney`, `PeriodicityType.MONTHLY`,
  `OnboardingRules.typeLabel`, `PositionListingLabel.identity`.
- Produces:
  - Migration `V<next>_0__photo-upload-selection.sql` (the next free version when implemented):

    ```sql
    CREATE TABLE T_PHOTO_SELECTION (
        id BIGINT NOT NULL AUTO_INCREMENT,
        tenant_id BIGINT NOT NULL,
        agent_id BIGINT NOT NULL,
        listing_id BIGINT NOT NULL,
        photo_ack_message_id BIGINT DEFAULT NULL,
        photo_ack_count INT NOT NULL DEFAULT 0,
        version BIGINT NOT NULL DEFAULT 0,
        created_at DATETIME NOT NULL DEFAULT NOW(),
        modified_at DATETIME NOT NULL DEFAULT NOW(),
        UNIQUE (tenant_id, agent_id),
        CONSTRAINT FK_PHOTO_SELECTION_tenant FOREIGN KEY (tenant_id) REFERENCES T_TENANT(id),
        CONSTRAINT FK_PHOTO_SELECTION_agent FOREIGN KEY (agent_id) REFERENCES T_AGENT(id),
        CONSTRAINT FK_PHOTO_SELECTION_listing FOREIGN KEY (listing_id) REFERENCES T_LISTING(id),
        PRIMARY KEY (id)
    ) ENGINE = InnoDB;
    CREATE INDEX I_PHOTO_SELECTION_tenant_modified ON T_PHOTO_SELECTION(tenant_id, modified_at);
    ```
  - `PhotoSelectionEntity` (`@Entity @Table(name = "T_PHOTO_SELECTION")`): `id: Long? = null`,
    `@TenantId tenantId: Long? = null`, `agentId: Long = -1`, `listingId: Long = -1`,
    `photoAckMessageId: Long? = null`, `photoAckCount: Int = 0`, `@Version version: Long? = null`,
    `createdAt: Date = Date()`, `modifiedAt: Date = Date()`. KDoc: one pending photo-upload selection per tenant and
    agent, the draft listing the agent chose, the opaque channel id of the current batch acknowledgement and how
    many photos that batch has added; temporary, deleted on cancel/expiry/left-draft (and replaced when another
    listing is chosen).
  - `PhotoSelectionRepository : CrudRepository<PhotoSelectionEntity, Long>`:
    `fun findByAgentId(agentId: Long): PhotoSelectionEntity?` (tenant-filtered by `@TenantId`; no manual predicate).
  - `DraftListingIdentity` (`@Service class DraftListingIdentity(private val locationService: LocationService,
    private val customerService: CustomerService)`):
    `fun of(listing: ListingEntity, tenant: TenantEntity): String` builds
    `PositionListingLabel.identity(typeLabel, neighbourhood, listing.mandate.id!!, ownerName, price)` with
    `typeLabel = listing.propertyType?.let { OnboardingRules.typeLabel(it) }`, the neighbourhood name from
    `LocationService`, the owner full name from `CustomerService`, and
    `TenantFormatter(tenant).compactMoney(listing.price, listing.currencyCode)` plus `" / mois"` only when
    `listing.pricePeriodicityType == PeriodicityType.MONTHLY`. KDoc: the shared chat identity of a draft listing for
    both later actions (position capture and photo upload).
  - `PositionCaptureService` injects `DraftListingIdentity` (constructor:
    `selectionDao, listingDao, listingService, agentService, tenantService, identity, geoLocalization, policy, clock`)
    and replaces its private `identity(listing, tenant)` with `identity.of(listing, tenant)`; its KDoc names the
    shared resolver.
  - `clean.sql` adds `DELETE FROM T_PHOTO_SELECTION;` immediately after `DELETE FROM T_POSITION_SELECTION;`
    (children before `T_LISTING`/`T_AGENT`/`T_TENANT`).

- [ ] **Step 1: Write the failing tests.** `PhotoSelectionRepositoryTest`:
  - `AC5 - a pending photo selection round-trips its listing, acknowledgement id and batch count for its tenant and
    agent, and only one row is allowed per agent` (saves a row with `photoAckMessageId = 9000L, photoAckCount = 2`;
    reads it back; `DataIntegrityViolationException` on a second row for the same agent in the same transaction).
  - `AC10 - another tenant's photo selection is never visible under tenant 1` (saves agent 90/listing 900 under
    tenant 2; under tenant 1 both `findByAgentId(90)` and `findByAgentId(20)` are null).
  `DraftListingIdentityTest`: `@DisplayName("AC2 - the identity renders type, neighbourhood, mandate number, owner
  and compact price with / mois only for a monthly rent")` on method `AC2 - the identity renders type, neighbourhood,
  mandate number, owner and compact price with mois only for a monthly rent` (a Kotlin backtick name takes no `/`;
  rental 150 000 XAF monthly →
  `Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois`; sale 45 000 000 XAF `NONE` →
  `Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA`; missing type/neighbourhood/owner
  fragments omitted without `null` or ids).
- [ ] **Step 2: Run them to see them fail**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoSelectionRepositoryTest,DraftListingIdentityTest,PositionCaptureServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  — expect FAIL (table/entity/repository/class absent).
- [ ] **Step 3: Add the migration, entity, repository, `clean.sql` entry and `DraftListingIdentity`, and switch
  `PositionCaptureService` to it.** Update `PositionCaptureServiceTest`'s two constructor calls (lines ~96 and ~670)
  to pass `DraftListingIdentity(locationService, customerService)` in place of the two mocks (the existing mocks stay
  for that instance). Keep the `PositionCaptureService` behaviour identical (its tests must pass unchanged).
- [ ] **Step 4: Run the focused tests and expect PASS**, then `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the migration, entity, repository, identity resolver, `PositionCaptureService`,
  `clean.sql` and tests; commit `feat(server): store pending photo selections and share the draft listing identity`.

---

### Task 3: System-facing draft-listing photo write in the listing domain

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/DraftPhotoUpload.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingImageService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/dao/ListingRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/dao/ListingImageRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingImageServiceTest.kt`

**Interfaces:**
- Consumes: `DirectUploadService.check(bytes, declaredSize)`, `DirectUploadService.MAX_BYTES`, `MimeUtils`,
  `StorageServiceProvider.get()`/`store`/`publicUrl`, `ImageStatus.PENDING_VERIFICATION`, `ImageKind.PHOTO`,
  `ListingStatus.DRAFT`, `ListingRepository.findByIdForUpdate` (new), `ListingImageRepository.countByListingId`
  (new), `TransactionTemplate` (already a bean; used by `OfferAnswerService`, `ContractService`, `KycService`,
  `MatchVisitReminderService`).
- Produces:
  - `sealed interface DraftPhotoUpload { data class Added(val count: Int) : DraftPhotoUpload; data object Limit :
    DraftPhotoUpload; data object Invalid : DraftPhotoUpload; data object NotEligible : DraftPhotoUpload }` (KDoc on
    each: `count` is the listing's photo count after the insert; `Limit` nothing stored; `Invalid` bytes absent,
    over 5 MB, not JPEG/PNG/WEBP or over the pixel limit; `NotEligible` missing, another agent's, or not `DRAFT`).
  - `ListingImageService.MAX_PHOTOS = 20` (companion constant, KDoc: matches Partner Central's
    `ListingRules.MAX_PHOTOS`), `fun count(listingId: Long): Int = dao.countByListingId(listingId).toInt()`.
  - `ListingImageService` constructor adds `private val listingDao: ListingRepository` and
    `private val tx: TransactionTemplate` (keep the existing parameter order and append these two after `dao`? no:
    pin the exact constructor as `(dao, listingDao, listingService, accessService, storageProvider, directUpload,
    tx, clock)`; update the single manual construction in `ListingImageServiceTest`).
  - `ListingImageService.addDraftPhotoForAgent(listingId: Long, agentId: Long, bytes: ByteArray?, declaredSize:
    Long): DraftPhotoUpload` (not `@Transactional`): pre-checks on the unlocked read (ownership/`DRAFT` → cap →
    bytes), validates with `directUpload.check(bytes, bytes.size.toLong())` (catching `BadRequestException` →
    `Invalid`), stores under `"${prefix(listingId)}/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(mimeType)}"`,
    then in `tx.execute { … }` locks via `listingDao.findByIdForUpdate(listingId)`, re-checks ownership/`DRAFT` and
    `dao.countByListingId(listingId) >= MAX_PHOTOS`, saves the `ListingImageEntity(listingId, path, url,
    mimeType, status = PENDING_VERIFICATION, createdAt = now, modifiedAt = now)` and returns `Added(current + 1)`.
    Any outcome other than `Added`, and any exception, deletes the stored object best-effort; the exception is
    rethrown for the caller's save-failed path. No event, notification, verification, publication, access service
    call or listing field change.
  - `ListingRepository.findByIdForUpdate(id: Long): ListingEntity?` with
    `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("SELECT l FROM ListingEntity l WHERE l.id = :id")` (same pattern
    and comment style as `OfferRepository.findByIdForUpdate`).
  - `ListingImageRepository.countByListingId(listingId: Long): Long`.
  - `OnboardingRules.MAX_PHOTOS = ListingImageService.MAX_PHOTOS` (same value 20; KDoc points to the listing
    constant as the single authoritative cap).

- [ ] **Step 1: Write the failing tests in `ListingImageServiceTest`** — update the constructor to pass
  `mock<ListingRepository>()` and a real `TransactionTemplate(mock<PlatformTransactionManager> { on {
  getTransaction(any()) } doReturn mock<TransactionStatus>() })` (as `MatchVisitReminderServiceTest` does), and
  stub the new collaborators. Cases:
  - `AC5 - addDraftPhotoForAgent stores a pending-verification photo under the listing folder for the agent's DRAFT listing`:
    DRAFT listing 101 owned by agent 20, count 2, `directUpload.check(bytes, bytes.size.toLong())` returns
    `"image/png"`; expect `DraftPhotoUpload.Added(3)`, `storage.store` path matching
    `listings/101/images/<uuid>.png` with the bytes' stream and `"image/png"`, `dao.save` with
    `listingId = 101`, `url` from `storage.publicUrl(path)`, `mimeType = "image/png"`, `status =
    PENDING_VERIFICATION`, `kind = PHOTO`; `listingDao.findByIdForUpdate(101)` called; no other service touched.
  - `AC5 - addDraftPhotoForAgent counts existing photos whatever their status and returns Limit at 20 without storing`:
    `dao.countByListingId(101)` returns 20 → `Limit`; `storage.store` and `dao.save` never called.
  - `AC6 - addDraftPhotoForAgent refuses a non-image an oversize or an unreadable file as Invalid without storing`:
    `directUpload.check` throws `BadRequestException`, `bytes = null`, `declaredSize = MAX_BYTES + 1`, and
    `bytes.size > MAX_BYTES` → `Invalid`, no store/save.
  - `AC8 - addDraftPhotoForAgent refuses a missing another agent's or non-draft listing as NotEligible without storing`:
    `listingDao.findById` empty; agent 30; status `PUBLISHED` → `NotEligible`, no store/save.
  - `AC5 - addDraftPhotoForAgent deletes the stored file when the locked re-check finds the cap or a non-draft listing`:
    pre-check passes, `dao.countByListingId` returns 19 then 20 inside the locked lambda (or `findByIdForUpdate`
    returns a PUBLISHED listing) → `Limit`/`NotEligible`, `storage.delete(path)` called, no save.
  - `AC7 - addDraftPhotoForAgent deletes the stored file and propagates when saving the row fails`: `dao.save`
    throws → `storage.delete(path)` called and the exception propagates.
- [ ] **Step 2: Run them to see them fail**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingImageServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  — expect FAIL (type/methods/constructor absent).
- [ ] **Step 3: Implement the write, the lock query, the count query and the shared cap constant.** Keep the new
  method's KDoc explicit on the order of checks, the no-lock-during-storage split and the best-effort cleanup.
- [ ] **Step 4: Run the tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the listing service, DAOs, constant, `OnboardingRules` and test; commit
  `feat(server): add the draft listing photo write`.

---

### Task 4: Channel-neutral photo-upload service and the stray-photo rule

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadServiceTest.kt`
  (new), `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt`

**Interfaces:**
- Consumes: Task 1 `OnboardingCopy` photo builders and `OnboardingActions` tokens; Task 2 `PhotoSelectionEntity`,
  `PhotoSelectionRepository`, `DraftListingIdentity`, `OnboardingDraftPolicy`; Task 3
  `ListingImageService.count(listingId)` and `ListingImageService.addDraftPhotoForAgent(listingId, agentId, bytes,
  declaredSize): DraftPhotoUpload`; existing `ListingRepository.findByAgentIdAndStatus`, `AgentService`,
  `TenantService`, `KycStatus.VERIFIED`, `ListingStatus.DRAFT`, `IncomingPhoto`, `PhotoReply`,
  `PhotoAcknowledgement`, `TenantContext`, `Clock`.
- Produces `PhotoUploadService`:

  ```kotlin
  @Service
  class PhotoUploadService(
      private val selectionDao: PhotoSelectionRepository,
      private val listingDao: ListingRepository,
      private val listingImageService: ListingImageService,
      private val agentService: AgentService,
      private val tenantService: TenantService,
      private val identity: DraftListingIdentity,
      private val policy: OnboardingDraftPolicy,
      private val clock: Clock,
  ) {
      fun start(agentId: Long): ChatReply
      fun onAction(agentId: Long, action: String): ChatReply?
      fun onPhoto(agentId: Long, photo: IncomingPhoto): PhotoReply
      fun recordPhotoAcknowledgement(agentId: Long, messageId: Long)
      fun cancelCommand(agentId: Long): ChatReply?
  }
  ```
  Behaviour (all in the caller's `TenantContext`; KDoc states it, plus: no Telegram type, logs carry ids and
  outcome only, never photo bytes/path/URL/identity/owner data/chat id):
  - `start`: load agent+tenant; unverified → `OnboardingCopy.unverified(tenant.partnerCentralUrl)`; an existing
    selection expired by `OnboardingDraftPolicy.isExpired(modifiedAt, now)` is deleted and answered
    `OnboardingCopy.photoUploadExpired()`, an active one is touched (`modifiedAt = now`); load
    `listingDao.findByAgentIdAndStatus(agentId, DRAFT)` sorted by ascending id; each count via
    `listingImageService.count(listing.id!!)` and identity via `identity.of(listing, tenant)`. Empty →
    `photoUploadEmpty(tenant.partnerCentralUrl)`. One → `photoUploadSole(identity, count,
    ChatButton(photoUploadChoiceLabel(identity, count), action = OnboardingActions.photoUploadListing(id)))`. Many
    → `photoUploadChooser(choices)`. No selection is created and no listing changes.
  - `onAction`: null for any action where `!OnboardingActions.isPhotoUpload(action)`; unverified → null; load the
    selection first, and when it is expired delete it and return `photoUploadExpired()` (expiry wins for every
    photo action); `PHOTO_UPLOAD` → `start(agentId)`; `PHOTO_UPLOAD_CANCEL` → delete the selection if any and return
    `photoUploadCancelled()`; a listing choice (`parsePhotoUploadListing`) → load the listing under the tenant
    filter, only the agent's own `DRAFT` listing else return null (forged/foreign/non-draft changes nothing), save
    a fresh selection for it (new row when none; on an existing row replace `listingId`, reset `photoAckMessageId =
    null` and `photoAckCount = 0`, keep `createdAt`, set `modifiedAt = now`) and return
    `photoUploadCapNotice(identity, count, listingId, tenant.partnerCentralUrl)` when `count >= MAX_PHOTOS` else
    `photoUploadPrompt(identity, count)`.
  - `onPhoto`: load agent+tenant; unverified → `PhotoReply(OnboardingCopy.unverified(...))`; no selection →
    `PhotoReply(OnboardingCopy.photoUploadUnsolicited())`; expired selection → delete and
    `PhotoReply(photoUploadExpired())`; load the listing: missing or another agent's → delete and
    `PhotoReply(photoUploadExpired())`; status not `DRAFT` → delete and
    `PhotoReply(photoUploadLeftDraft(identity))`. Call `listingImageService.addDraftPhotoForAgent(listing.id!!,
    agentId, photo.bytes, photo.declaredSize)`: an exception → log `>>> Photo upload SAVE_FAILED tenant_id={}
    agent_id={} listing_id={} outcome=FAILED` (no identity/path/bytes), touch the selection and return
    `PhotoReply(photoUploadSaveFailed())`; `Invalid` → touch and `PhotoReply(photoUploadInvalid())`; `Limit` → touch
    and `PhotoReply(photoUploadCapNotice(identity, MAX_PHOTOS, listing.id!!, tenant.partnerCentralUrl))`;
    `NotEligible` → delete and `PhotoReply(photoUploadLeftDraft(identity))`; `Added(count)` →
    `val added = selection.photoAckCount + 1`, save `selection.copy(photoAckCount = added, modifiedAt = now)` and
    return `PhotoReply(photoUploadAcknowledgement(identity, added, count, listing.id!!, tenant.partnerCentralUrl),
    PhotoAcknowledgement(previousMessageId = selection.photoAckMessageId))`.
  - `recordPhotoAcknowledgement`: no-op without a selection; else save `selection.copy(photoAckMessageId =
    messageId, modifiedAt = now)`.
  - `cancelCommand`: null without a selection; expired → delete and `photoUploadExpired()`; active → delete and
    `photoUploadCancelled()`. Never touches a listing.
  - In `OnboardingConversationService.onPhoto` (the base already carries #834's version): before the expiry check, when
    `draft.step != OnboardingStep.PHOTOS` return `null` without touching or saving the draft (the adapter then
    routes the photo to `PhotoUploadService` or the unsolicited reply); everything at `PHOTOS` (including an expired
    draft's expired reply, the unverified gate, the accept/limit/invalid outcomes and the acknowledgement) is
    unchanged. Update the KDoc.

- [ ] **Step 1: Write the failing tests in `PhotoUploadServiceTest`** (mocked `selectionDao`, `listingDao`,
  `listingImageService`, `agentService`, `tenantService`, real `DraftListingIdentity` over mocked
  `LocationService`/`CustomerService`, `OnboardingDraftPolicy(48)`, fixed clock; `TenantContext.set(1L)` in
  `@BeforeTest`, removed in `@AfterTest`; sample tenant `XAF`/`FCFA`, Bastos; listings 1003 (197 sale 45M, 20
  photos), 1001 (203 rental 150K, 2 photos), 1002 (208 rental 175K, 0 photos)):
  - `AC2 - the chooser lists all the agent's draft listings in ascending id order with their identity and photo count`;
  - `AC3 - a sole draft is offered directly with its photo count and Annuler`;
  - `AC3 - no draft returns the no-draft reply with the Partner Central button only when the tenant has a URL`;
  - `AC4 - choosing a listing below the cap saves the selection and returns the photo request`;
  - `AC4 - choosing a listing at the 20-photo cap saves the selection and returns the cap notice with the Partner
    Central link`;
  - `AC4 - a forged foreign or non-draft listing choice selects nothing`;
  - `AC5 - an accepted photo increments the batch count and returns the acknowledgement with the stored reference`
    (first: `Added(3)` → saved `photoAckCount = 1`, reply *Photo ajoutée à …* / *3 photos sur 20 enregistrées…*,
    `PhotoAcknowledgement(previousMessageId = null)`; second with stored id 9000 and `photoAckCount = 1`,
    `Added(4)` → *2 photos ajoutées à …* / *4 photos…*, `PhotoAcknowledgement(previousMessageId = 9000)`);
  - `AC5 - the 20th accepted photo acknowledges the cap with the Partner Central link and Annuler` (`Added(20)`);
  - `AC5 - recording the acknowledgement message id saves it on the active selection and is a no-op without one`;
  - `AC6 - an invalid photo keeps the selection and returns the refusal`;
  - `AC6 - a photo sent at the cap stores nothing and returns the cap notice`;
  - `AC7 - a photo without a pending selection returns the unsolicited guidance and creates nothing`;
  - `AC7 - a failed save keeps the selection retryable and returns the save-failed reply`;
  - `AC7 - an unverified agent gets the KYC reply for a photo`;
  - `AC8 - cancel discards an active selection without touching any listing and returns the cancelled copy`;
    `AC8 - cancel with no selection returns null`;
  - `AC8 - an expired selection is discarded with the expired copy on start, action, photo and cancel` and
    `AC8 - a selection inside the 48 h window stays active`;
  - `AC8 - a selected listing that left draft is refused with the left-draft copy and clears the selection`;
    `AC8 - a missing or foreign selected listing is refused with the expired copy and clears the selection`;
  - `AC10 - only the calling agent's draft listings are offered and written, and no other service is touched`.
  In `OnboardingPhotoConversationTest`, replace the existing
  `AC6 - a photo sent outside the photo step or with no draft stores nothing and re-sends the current prompt` with
  `AC7 - a photo sent outside the photo step or with no draft returns null and stores nothing` (no draft: null;
  draft at `RENT` and at `RECAP`: null with no save, no photoService call, no creation).
- [ ] **Step 2: Run them to see them fail**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoUploadServiceTest,OnboardingPhotoConversationTest' -Dsurefire.failIfNoSpecifiedTests=false`
  — expect FAIL (service absent; old test expectation).
- [ ] **Step 3: Implement `PhotoUploadService` and the `onPhoto` change**, with private helpers for `expire`,
  `touch`, `load`, `now()` and the choice buttons; keep the package free of Telegram imports.
- [ ] **Step 4: Run the focused tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the service, the conversation change and the tests; commit
  `feat(server): add the channel-neutral photo upload flow`.

---

### Task 5: Telegram adapter — `/photos`, menu, callbacks, media routing, acknowledgement and `/annuler`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt` (KDoc
  comment only)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`

**Interfaces:**
- Consumes: Task 4 `PhotoUploadService` (`start`, `onAction`, `onPhoto`, `recordPhotoAcknowledgement`,
  `cancelCommand`), existing `OnboardingConversationService` (`onPhoto`, `recordPhotoAcknowledgement`, `cancel`,
  `unavailable`), `PositionCaptureService`, `TelegramOnboardingMapping`, `TelegramClient`, the existing
  `PhotoReply`/`PhotoAcknowledgement` types, #834's `reply.inPlace` branch in `OnboardingTelegramCallbackHandler`
  (keep it unchanged).
- Produces:
  - `OnboardingTelegramCommand` constructor:
    `(conversation, positionService, photoUploadService: PhotoUploadService, telegramService, tenantSession, client,
    botUsername)`; constants `PHOTOS_COMMAND = "/photos"`, `ACTION_PHOTOS = "PHOTOS"`.
  - `replyTo`: dispatch `/photos` (also `/photos@<bot>`, case-insensitive) to a `photos(message)` branch shaped like
    `position(message)`: group → `OnboardingCopy.group(botUsername)`; unlinked → `OnboardingCopy.unlinked()`; linked
    → `inTenant(link) { photoUploadService.start(link.agentId) }`; failure → `logOutcome(ACTION_PHOTOS,
    "UNAVAILABLE")` + `conversation.unavailable()`.
  - `cancel(message)` in `inTenant`: `ChatReply(positionReply?.messages.orEmpty() + photoReply?.messages.orEmpty() +
    draftReply.messages)` with `photoReply = photoUploadService.cancelCommand(link.agentId)` between the position and
    draft replies.
  - `media(message)` in `inTenant`: download once, then `val onboarding = conversation.onPhoto(link.agentId, photo)`;
    when non-null deliver it with `conversation.recordPhotoAcknowledgement`, else deliver
    `photoUploadService.onPhoto(link.agentId, photo)` with `photoUploadService.recordPhotoAcknowledgement`. A shared
    private `deliver(chatId, turn: PhotoReply, record: (Long) -> Unit): TelegramReply` returns the mapped reply when
    `turn.acknowledgement == null`, else maps the single message to `TelegramOutgoing` and calls the shared
    `deliverAcknowledgement(chatId, acknowledgement, outgoing, record)` (`editMessageText` on `previousMessageId`,
    fallback `sendMessage`, `record(sentId)`; failures logged `ACK_FAILED`, never `unavailable`). Group/unlinked
    media still return null.
  - `OnboardingTelegramCallbackHandler` constructor adds `photoUploadService: PhotoUploadService` after
    `positionService`. In `handle`: `val photoAction = OnboardingActions.isPhotoUpload(action)`; route
    `positionAction` → `positionService.onAction(link.agentId, action, TELEGRAM_CAPABILITIES)`, `photoAction` →
    `photoUploadService.onAction(link.agentId, action)`, else `conversation.onAction(link.agentId, action)`; a null
    reply for a position or photo action logs `IGNORED:NO_ACTION`; keep #834's `reply.inPlace` branch and the rest
    of the answer/edit/send flow unchanged (photo-upload replies never set `inPlace`, carry no `answerLine`, so the
    tapped message only loses its keyboard).

- [ ] **Step 1: Write the failing adapter tests.** Update the test constructors for the new parameter (one in
  `OnboardingTelegramCommandTest`, the three in `OnboardingTelegramCallbackHandlerTest`), then:
  - `OnboardingTelegramCommandTest`: `AC1 - photos in a linked private chat runs in its tenant context and clears
    it`; `AC1 - photos in a group or unlinked chat changes nothing`; `AC1 - photos is matched case-insensitively
    with an optional bot suffix`; `AC1 - a photos failure replies unavailable and logs no personal data`;
    `AC8 - annuler clears the position selection, then the photo selection, then the onboarding draft, and sends no
    message when all are empty` (rewrite the existing AC8 test with a stubbed `photoUploadService.cancelCommand`
    returning null in the old case and a reply in the new one; assert the combined order);
    `AC5 - a photo without an onboarding photo-step reply is handled by the photo upload flow and its
    acknowledgement is recorded on the photo selection` (conversation.onPhoto returns null; photoUploadService.onPhoto
    returns `PhotoReply(ack, PhotoAcknowledgement(null))`; `sendMessage` sent and
    `photoUploadService.recordPhotoAcknowledgement(AGENT_ID, sentId)` called); `AC5 - a following upload photo edits
    the recorded acknowledgement instead of sending`; `AC6 - a deleted upload acknowledgement falls back to a new
    message and records the new id`;
    `AC7 - a photo at the onboarding photo step stays with the onboarding conversation even with a selection` (write
    the existing first-photo test's sibling: conversation.onPhoto non-null → photoUploadService never called);
    rewrite `AC6 - a media message with no draft returns null and stores nothing` as
    `AC7 - media when neither an onboarding photo step nor an upload selection consumes it returns the unsolicited
    photo reply` (conversation.onPhoto returns null, photoUploadService.onPhoto returns
    `PhotoReply(OnboardingCopy.photoUploadUnsolicited())`; assert the mapped reply);
    `AC10 - upload media logs carry no chat id, message id, file id, path, name, bytes or owner data` (capture the
    logger with a `ListAppender` over the same flow as the existing AC5 log test).
  - `OnboardingTelegramCallbackHandlerTest`: `AC4 - onb photo-upload-listing selects the listing, answers the
    callback and sends the photo request`; `AC8 - onb photo-upload-cancel cancels the selection and sends the
    cancelled copy`; `AC1 - onb photo-upload starts the chooser`; `AC4 - a forged or foreign photo listing action
    changes nothing and sends nothing`; `AC10 - an exception in a photo action answers once, logs no path or chat id
    and clears TenantContext`.
  - `TelegramOnboardingMappingTest`: `AC9 - photo upload actions encode with the onb prefix within 64 bytes and
    round trip` (`onb:photo-upload`, `onb:photo-upload-cancel`, `onb:photo-upload-listing:12345678901` ≤ 64 bytes;
    `TelegramOnboardingMapping.toReply(OnboardingCopy.photoUploadPrompt(...))` carries the bold entity and no answer
    line).
- [ ] **Step 2: Run them to see them fail**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest,TelegramOnboardingMappingTest' -Dsurefire.failIfNoSpecifiedTests=false`
  — expect FAIL (constructor/`/photos`/routing absent).
- [ ] **Step 3: Implement the command and callback changes** as in Interfaces; update both KDocs and
  `TelegramConfiguration`'s menu comment (`/ajouter`, `/photos`, `/position`).
- [ ] **Step 4: Run the focused tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 5: Commit.** `git add` the adapter files, configuration comment and tests; commit
  `feat(server): handle /photos, callbacks and upload acknowledgement in Telegram`.

---

### Task 6: End-to-end webhook tests, regression updates and full verification

**Files:**
- Create: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingPhotoUploadEndpoint.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadEndpointTest.kt`,
  `TelegramPhotoUploadErrorEndpointTest.kt`, `TelegramPhotoUploadIsolationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`,
  `TelegramOnboardingEntryEndpointTest.kt`, `TelegramPositionCaptureIsolationEndpointTest.kt`,
  `TelegramOnboardingPhotosEndpointTest.kt`

**Interfaces:**
- Consumes: `AbstractTelegramOnboardingEndpointTest`'s `sendText`, `tap`, `sendPhotoMessage`, `sendDocumentMessage`,
  `stubTelegramDownload`, `sentMessages`, `editedMessages`, `countTable`, `storedFiles`, `listing`, `inTenant` and
  #834's updated `walkToPhotos`/`walkToRecap` (which now pass the four new questions — *Passer* by default);
  `Images.png`/`Images.jpeg` (1×1 valid images); `@MockitoSpyBean ListingImageService` for the save-failure case
  (as `TelegramPositionCaptureErrorEndpointTest` spies `ListingService`); `Logback ListAppender` for log privacy.
- Produces:
  - `AbstractTelegramOnboardingEndpointTest`: `@Autowired lateinit var photoSelectionDao: PhotoSelectionRepository`,
    `protected fun photoSelection(agentId: Long = 20L, tenantId: Long = TENANT_ID): PhotoSelectionEntity?`, and
    `protected fun agePhotoSelection(agentId: Long = 20L, tenantId: Long = TENANT_ID, modifiedAt: Date = FIXED_DATE)`.
  - Fixture `OnboardingPhotoUploadEndpoint.sql`: tenant 1 with `partner_central_url = 'https://npc.example'`, tenant 2
    without; Yaoundé/Bastos/Biyem-Assi/Nlongkak and Douala/Bonapriso locations; verified agents 20 (drafts),
    21 (unverified), 22 (sole draft), 23 (no drafts), 30 (another agent), tenant 2 agents 90/91/92 and their chats
    2000/2001/2002; the same mandates/listings as `OnboardingPositionEndpoint.sql` (1001 mandate 203 Étienne
    Nkoulou rental 150K / mois, 1002 mandate 208 Chantal Mbarga rental 175K / mois, 1003 mandate 197 Mireille
    Ebongue sale 45M, 1004 PUBLISHED mandate 204, 1005 another agent's draft, 1006 agent 22's sole draft, 900 tenant
    2 draft), plus `T_LISTING_IMAGE` rows: 2 for 1001 (one `VERIFIED` and one `PENDING_VERIFICATION` — proving every
    status counts), 0 for 1002, 20 for 1003 (mixed statuses, `kind = 'PHOTO'`), 1 for 1004, 1005, 1006 and 900, all
    with synthetic paths/URLs (`listings/<id>/images/<uuid>.png`, `https://cdn.example.test/...`).
  - `TelegramPhotoUploadEndpointTest` (through `POST /telegram/webhook`, mocked `TelegramClient`, local storage):
    - `AC1 - photos lists the agent's drafts and unlinked unverified and group chats get their guidance and change nothing`;
    - `AC2 - all the agent's draft listings are listed in ascending id order with identity and photo count, including similar and at-limit ones, excluding non-draft and foreign listings`;
    - `AC3 - a sole draft is offered directly and no draft gives the Partner Central fallback with the button only with a tenant URL`;
    - `@DisplayName("AC4 - tapping a listing binds the selection and sends the photo request naming it; an at-cap listing gets the cap notice with the Partner Central link; forged or foreign choices select nothing")` on method `AC4 - tapping a listing binds the selection and sends the photo request naming it, an at-cap listing gets the cap notice with the Partner Central link, and forged or foreign choices select nothing` (a Kotlin backtick name takes no `;`);
    - `AC5 - sending photos attaches pending-verification rows to the chosen listing and updates one acknowledgement in place with the batch and total counts` (assert the new ack message text/buttons and the selection's `photoAckMessageId`/`photoAckCount`; the second photo edits the same message id; `T_LISTING_IMAGE` rows for 1001: two new `PENDING_VERIFICATION` `PHOTO` rows in order with paths matching `listings/1001/images/<uuid>.(png|jpg)`, URLs from the public URL, files under `storageDir`; listing 1001 still `DRAFT` with unchanged fields; counts of other tables unchanged);
    - `AC5 - re-choosing the listing starts a new acknowledgement message`;
    - `AC6 - an invalid file keeps the selection and retries, and a listing at 20 photos acknowledges the cap with no 21st row` (send a PDF, an oversize-declared photo, then a valid image; then choose 1003 → cap notice; send a photo → cap notice, still 20 rows);
    - `AC7 - a photo with no selection and not at the onboarding photo step returns the unsolicited guidance and stores nothing, while an onboarding photo step keeps its photos` (send a photo with no draft/selection → unsolicited copy + *Ajouter des photos*; walk the onboarding to the photo step, tap `onb:photo-upload-listing:1001` first to create a pending selection, send a photo → it lands in `T_ONBOARDING_DRAFT_PHOTO` and not on listing 1001);
    - `@DisplayName("AC8 - annuler, Annuler and the expiry window clear the selection without touching the listing; a listing that left draft is refused with the left-draft copy")` on method `AC8 - annuler, Annuler and the expiry window clear the selection without touching the listing, and a listing that left draft is refused with the left-draft copy` (a Kotlin backtick name takes no `;`; `/annuler` and callback `onb:photo-upload-cancel`; aged selection 48 h + 1 ms → expired copy, inside the window → saved; after selecting 1001 publish it through `jdbc` and send a photo → left-draft copy, no row added, selection cleared; `/annuler` in group/unlinked follows onboarding guidance).
  - `TelegramPhotoUploadErrorEndpointTest` (`@MockitoSpyBean ListingImageService`): `AC7 - a save failure keeps the selection and returns save-failed with Annuler, and a retry saves once` (spy `addDraftPhotoForAgent` throwing once, then `callRealMethod()`; assert the failed reply, the selection still on the same listing, no row added, and the retry's acknowledgement and single new row);
    `@DisplayName("AC8 - /annuler in a group or unlinked chat follows the onboarding guidance with no selection or draft changes")` on method `AC8 - annuler in a group or unlinked chat follows the onboarding guidance with no selection or draft changes` (a Kotlin backtick name takes no `/`);
    `AC8 - a selected listing that left draft is not written and the selection clears`.
  - `TelegramPhotoUploadIsolationEndpointTest`: `AC10 - tenant 2's chat never lists, selects, cancels or writes tenant 1's listings or selection, and forged callbacks change nothing`; `AC10 - captured upload logs over list, add, refusal, save-failure, expiry and left-draft contain no bytes, paths, URLs, owner names, e-mails, WhatsApp, message text or chat id` (capture `OnboardingTelegramCommand`, `OnboardingTelegramCallbackHandler`, `PhotoUploadService` and `ListingImageService` loggers with `ListAppender`);
    `AC1 and AC9 - the Telegram menu carries ajouter, photos and position in order`.
  - Regression updates:
    - `TelegramOnboardingEntryEndpointTest`: the menu test expects `TelegramBotCommand("ajouter", "Ajouter un
      bien")`, `TelegramBotCommand("photos", "Ajouter des photos")`, `TelegramBotCommand("position", "Capturer la
      position d'un bien")` and `assertEquals(3, TelegramConfiguration.MENU_COMMANDS.size)`.
    - `TelegramPositionCaptureIsolationEndpointTest`: both `MENU_COMMANDS` and `OnboardingMenu.commands(...)`
      expectations include `photos` between `ajouter` and `position` (pin-less: `ajouter`, `photos`).
    - `TelegramOnboardingPhotosEndpointTest` (`AC6 - photos from another tenant chat group unlinked or outside the
      photo step ...`): the no-draft, other-tenant (draft at TRANSACTION step) and outside-step (draft at RECAP)
      photos now answer with `OnboardingCopy.photoUploadUnsolicited()` (text + *Ajouter des photos* button) instead
      of `"OK"` or the current prompt, and still store nothing; group and unlinked stay `"OK"`.
- [ ] **Step 1: Add the fixture, the base-class helpers and the three endpoint test classes; update the three
  regression test files.** Run the focused upload endpoint tests against the local MySQL/GreenMail and see them
  fail where production wiring is still missing.
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion to make it pass);
  run the focused upload tests plus the existing onboarding and position endpoint tests and expect PASS.
- [ ] **Step 3: Run the full server verification** `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server` and the standing prototype delta `docs/prototype/server/telegram-onboarding/`; no
  `ndopify-dto`, web app, `pom.xml`, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md` or PRD-index change; grep that
  `onboarding/server/{domain,dao,conversation,service,job}` imports no `platform.telegram` class; grep the copy for
  the exact approved strings and no hard-coded `FCFA`/date pattern; grep the logs and errors for no bytes, path, URL,
  identity, owner data, message text or chat id; confirm no new job, configuration key or REST route.
- [ ] **Step 5: Commit.** `git add` the fixture, tests and any production fix from Step 2; commit
  `test(server): cover photo upload from the chat end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "The bot menu lists Ajouter des photos and /photos opens the draft-listing chooser"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Open the bot menu (the button beside the message composer) and read the commands."
    - "Send /photos."
    - "Add the bot to a group chat and send /photos there."
  expect:
    - "The bot menu lists \"Ajouter un bien\", \"Ajouter des photos\" and \"Capturer la position d'un bien\", in that order."
    - "In the private chat the bot answers with \"Ajouter des photos\" and \"Choisissez le bien parmi tous vos biens en brouillon :\" listing your DRAFT listings with their photo counts (or the no-draft sentence when you have none)."
    - "In the group the bot refuses and offers \"Ouvrir la discussion privée\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with the `menu` and `entry` states. Unlinked and unverified gating is proved by the AC1 command and webhook tests; this script checks the menu Telegram renders and the real bot reply."
- ac: AC2
  type: manual
  title: "All of the agent's draft listings are listed with identity and N photos / 20 to tell similar ones apart"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing: send /ajouter and complete the onboarding (Location, Résidentiel, Appartement, the proposed city, a neighbourhood, Passer on rooms, bathrooms and area, Non meublé, Passer on Eau, Électricité and Accès, \"150K FCFA\", \"2\", \"1\", \"12 mois\", Maintenant, \"Test\", \"QA\", \"qa.841-ac2-<date and time>@exemple.test\", \"6 90 00 00 42\", Passer on photos, Confirmer)."
    - "Send /photos and read the chooser buttons."
  expect:
    - "The chooser shows one button per DRAFT listing of your account, including the one just created, each labelled with the property type, neighbourhood, mandat n°, owner name, compact price (/ mois for a rent) and photo count as \"N photos / 20\" (\"0 photo / 20\" or \"1 photo / 20\" in the singular)."
    - "Two similar apartments in the same neighbourhood are told apart by their mandat n°, owner and price."
    - "Listings that are not draft are absent."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `entry`. The ascending mandate order (197, 203, 208) and a listing at the 20-photo limit are pinned by the AC2 webhook test."
- ac: AC3
  type: covered
  title: "A sole draft is offered directly and an empty list points to Partner Central"
  note: "The sole-listing and no-draft copy, the single choice button and the Partner Central fallback button (shown only when the tenant has a partnerCentralUrl) are decided by the server and pinned by the AC3 copy and webhook tests against the tenant's configured URL; a TEST script would repeat the same states."
- ac: AC4
  type: manual
  title: "Choosing a listing names it with its photo count and asks for the photos with Annuler"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing: send /ajouter and complete the onboarding as in AC2 with a unique e-mail \"qa.841-ac4-<date and time>@exemple.test\"; note the mandate number shown by Voir le mandat."
    - "Send /photos, then tap the choice of the listing you just created."
    - "Read the bot's answer, then send /annuler to clear the selection."
  expect:
    - "The bot sends \"Ajouter des photos\", then the listing's full identity followed by \"(0 photo / 20).\", then the bold request \"Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.\" with an \"Annuler\" button."
    - "Tapping the choice removes the chooser's keyboard and adds no photo to the listing."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `prompt`. Choosing a listing already at 20 photos gets the cap notice with Ouvrir Partner Central, pinned by the AC4 webhook test."
- ac: AC5
  type: manual
  title: "A photo attaches to the chosen listing, is acknowledged in place and appears in Partner Central"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot, signed in to Partner Central on TEST as the same agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing with 0 photos: send /ajouter and complete the onboarding as in AC2 with a unique e-mail \"qa.841-ac5-<date and time>@exemple.test\"; note the mandate number shown by Voir le mandat."
    - "Send /photos, tap the choice of the listing you just created."
    - "Send two images one after the other (or together as one Telegram album) and read the bot's acknowledgement."
    - "Open Partner Central's photos page of that listing."
    - "Send /annuler to clear the selection."
  expect:
    - "The thread holds a single bot acknowledgement bubble (Telegram may mark it as edited) reading \"2 photos ajoutées à [full listing identity].\" then \"2 photos sur 20 enregistrées. Envoyez d'autres photos, ou /annuler pour terminer.\" with an \"Annuler\" button."
    - "No separate \"1 photo sur 20 enregistrée…\" acknowledgement bubble is left in the thread."
    - "Partner Central's photos page lists the two new images as pending verification; the listing stays draft and its other fields are unchanged."
    - "After /annuler the bot replies \"Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.\" with \"Ajouter des photos\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `added` and `count` (samples start from 2 existing photos; a new listing starts from 0). The same acknowledgement message is updated in place and Partner Central's gallery is the proof the photo followed the listing photo path."
- ac: AC6
  type: manual
  title: "An invalid file is explained in French and retried; the 20-photo limit points to Partner Central"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing with 0 photos: send /ajouter and complete the onboarding as in AC2 with a unique e-mail \"qa.841-ac6-<date and time>@exemple.test\"; note the mandate number shown by Voir le mandat."
    - "Send /photos, then tap that listing's choice."
    - "Send a PDF file (document) or an image heavier than 5 Mo as a document."
    - "Read the bot's reply, then send a valid image."
    - "Send /annuler to clear the selection."
  expect:
    - "After the invalid file the bot replies \"Photo refusée : envoyez une image de 5 Mo au plus.\" with \"Annuler\"; no acknowledgement appears and the listing gets no photo."
    - "After the valid image the bot acknowledges \"Photo ajoutée à [full listing identity].\" then \"1 photo sur 20 enregistrée. Envoyez d'autres photos, ou /annuler pour terminer.\" with \"Annuler\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `invalid`. The cap notice with Ouvrir Partner Central and no 21st photo is pinned by the AC6 webhook test."
- ac: AC7
  type: manual
  title: "A photo sent with no chosen listing attaches to nothing and points to Ajouter des photos"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send an image"
  steps:
    - "Send /annuler to clear any pending selection or onboarding draft (ignore the reply if there is none)."
    - "Send an image in the private chat without opening /photos or choosing a listing."
    - "Tap the \"Ajouter des photos\" button of the bot's reply."
  expect:
    - "The bot replies \"Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos.\" with an \"Ajouter des photos\" button; no photo is added to any listing."
    - "The button opens the draft-listing chooser of /photos."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `unsolicited-photo`. The save-failed reply and retry, and the onboarding photo step keeping its photos, are pinned by the AC7 service, command and webhook tests."
- ac: AC8
  type: manual
  title: "Annuler or /annuler clears an unfinished selection without touching any listing"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing: send /ajouter and complete the onboarding as in AC2 with a unique e-mail \"qa.841-ac8-<date and time>@exemple.test\"; note the mandate number shown by Voir le mandat."
    - "Send /photos, choose that listing, then tap \"Annuler\" on the bot's photo request."
    - "Read the bot's reply, then send /photos, choose the same listing and send /annuler."
    - "Send /annuler once more with nothing pending."
  expect:
    - "After the Annuler tap the bot replies \"Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.\" with an \"Ajouter des photos\" button; the listing's photo count is unchanged."
    - "After /annuler on the pending selection the bot replies \"Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.\" with \"Ajouter des photos\"."
    - "The last /annuler with nothing pending adds no message to the chat."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `cancelled`. The 48 h expiry (expired copy), a listing that left draft (left-draft copy) and /annuler clearing position, photo and draft together are pinned by the AC8 service, command and webhook tests."
- ac: AC9
  type: covered
  title: "The photo-upload core is channel-neutral and the Telegram adapter only translates"
  note: "The core service, copy and menu tests import no Telegram type; the command, callback and mapping tests prove /photos, photo routing, the acknowledgement edit/fallback and the 64-byte callback bound; TEST adds no observable check beyond the menu script in AC1."
- ac: AC10
  type: covered
  title: "Selections and photo writes stay tenant and agent isolated, draft-only and log-free"
  note: "Two-tenant isolation, forged/foreign selections, the draft-only re-check under the write lock, pending-verification status, the 20-photo count and log-capture privacy are proved by the AC10 service and isolation webhook tests against MySQL; no deployed runner changes them."
```
