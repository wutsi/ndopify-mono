# Server attach optional photos during the chat onboarding (#751) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #751 · **Epic:** #748 (PRD-004) · **Blocked by:** #749, #750

**Goal:** A linked, KYC-verified agent who has answered the owner's contact details in the Telegram onboarding
conversation — for a Location or a Vente mandate — gets the optional photo step: accepted images (JPEG, PNG or WEBP,
5 Mo at most, over the existing pixel limit, 20 per listing) are stored with the onboarding draft as they arrive,
counted and acknowledged; invalid files get the French refusal and the agent can retry or skip; the 20-photo cap is
explained; the recap and its *Modifier* picker reflect the photos; and confirmation atomically creates the draft
listing with those photos attached as `PENDING_VERIFICATION` images, removing the temporary draft files.

**Architecture:** `modules/ndopify-server` only. The channel-neutral `onboarding` domain delivered by `#749`/`#750`
gains the `PHOTOS` step, a tenant-scoped draft-photo table (`T_ONBOARDING_DRAFT_PHOTO`), an
`OnboardingPhotoService` that validates through the existing `DirectUploadService` rules and stores temporary files
under a non-public draft prefix, and a photo-aware conversation/recap/picker. `platform/telegram` gains inbound
photo/document models and bounded `getFile`/binary download calls; the thin onboarding Telegram command translates
them into neutral `IncomingPhoto` values. `ListingImageService` gains system-facing prepare/record/discard helpers so
confirmation copies draft files to public listing image paths **outside** the locked creation transaction, then
records `T_LISTING_IMAGE` rows and deletes the draft atomically; failures discard the copied files and keep the draft.
No DTO, REST endpoint, web app, Partner Central page or contract change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #751](https://github.com/wutsi/ndopify-mono/issues/751) — its enriched body (acceptance criteria
AC1–AC8, assumptions and scope) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). The approved prototype is
[`docs/prd/004-telegram-property-onboarding/prototype/onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`docs/prd/004-telegram-property-onboarding/prototype/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/README.md);
its photos states (`photos`, `photos-skipped`, `photos-attached`, `photos-invalid`, `photos-limit`), recap Photos rows
and picker entries, eight-step progress labels and unchanged handoff are already approved: **prototype delta: none**,
no designer dispatch. Every criterion maps to the prototype as recorded in the story (AC1 `photos`, `photos-skipped`;
AC2 `photos`, `photos-attached`; AC3 `photos-invalid`, `photos-limit`; AC4 `recap*`, `recap-modify*`, `recap-edited*`;
AC5/AC6/AC7 no screen; AC8 existing states). Follow the prototype's French strings verbatim. The previous slices' plans
are the baseline for all existing interfaces:
[749 plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md) and
[750 plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only (the `onboarding` domain, the `listing` image-service addition, `platform/telegram`
  and `platform/util/http`/`platform/storage/upload` extensions, one migration, `clean.sql`, tests, and verifying the
  standing prototype mirror `docs/prototype/server/telegram-onboarding/`); no `ndopify-dto`, REST endpoint, web app,
  e-mail template, PRD `README.md`/index, `AGENTS.md`, `pom.xml` or CLI change; never narrate the feature in
  `AGENTS.md`. Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md): UI
  copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests
  mirror the main package. The Telegram flow crosses no REST contract boundary, so no new `ErrorCode` or
  `WutsiException` is invented.
- **Approved prototype is the baseline (DS-4, DS-5, WEB-5, DRY-1, KISS-5):** the first task verifies the standing
  server prototype mirror `docs/prototype/server/telegram-onboarding/` created by `#750` still matches the approved
  PRD-004 prototype (photos states included) and ports the photo strings, eight-step progress labels and recap/picker
  entries into the existing central `OnboardingCopy`; no screen is designed again. Never edit
  `docs/prd/004-telegram-property-onboarding/prototype/` and never touch `docs/prototype/server/mail/`. All amounts
  and dates still go through `TenantFormatter`; the 5 Mo/20-photo limits are built once in `OnboardingRules` (sourced
  from `DirectUploadService.MAX_BYTES` and matching Partner Central's `ListingRules.MAX_PHOTOS`) and used by the copy
  and validation, never duplicated as magic numbers.
- **Channel-neutral core and thin adapter (SOC-1, SOC-3, KISS-1, DRY-1):** package
  `com.wutsi.ndopify.onboarding.server` (domain, dao, conversation, service, job) must not import
  `com.wutsi.ndopify.platform.telegram.*`; only `onboarding.server.telegram` does. Incoming photos reach the core as
  neutral `IncomingPhoto(bytes, declaredSize, fileName)` values; validation/storage live in the core; the adapter owns
  Telegram photo/document parsing, largest-size selection, `getFile` and bounded download, and maps replies/buttons
  through the existing `onb:` prefix and `TelegramOnboardingMapping`.
- **Slice scope and copy truth (YAGNI-1, YAGNI-2, DS-4, PRIV-22):** this slice adds the photo step between owner and
  recap only. Progress labels are restored to the approved eight steps (*Étape 1 sur 8 · Transaction* … *Étape 6 sur
  8 · Propriétaire*, *Étape 7 sur 8 · Photos (optionnel)*, recap meta *Récapitulatif*). Copy must not promise deferred
  elements: no *Annuler* button, no 48 h/`/annuler` line, no resume/discard/expired states (`#752`), no `/position`
  reminder (`#753`). The handoff copy is unchanged (no photo line); `Le mandat est actif…` and *Voir le mandat* /
  *Ajouter un autre bien* stay as `#749`/`#750`.
- **Photo rules and temporary storage (DRY-1, KISS-1, DATA-1, DATA-3, PRIV-1, PRIV-2, PRIV-3, PRIV-4, PRIV-17,
  PRIV-19):** photos follow the existing listing photo rules — JPEG, PNG or WEBP detected from bytes by Tika
  (`DirectUploadService.IMAGE_MIME_TYPES`), at most 5 MiB (`DirectUploadService.MAX_BYTES`) and the existing pixel
  limit (`ImagePixelLimit`), at most 20 (`OnboardingRules.MAX_PHOTOS = 20`), in the order sent. Reuse
  `DirectUploadService` by adding a byte-based `check(bytes, declaredSize)` overload and keep `check(file)` delegating
  so existing upload behavior/messages are unchanged. Nothing is public before confirmation: accepted photos are
  temporary draft data in `T_ONBOARDING_DRAFT_PHOTO` (tenant-scoped, `@TenantId` from the first migration) and stored
  files under the non-public prefix `onboarding/drafts/<draftId>/<uuid>.<ext>` (no `publicUrl` called); they are
  deleted on confirmation, on a `/ajouter` restart and by the retention purge. Created listing images are existing
  `T_LISTING_IMAGE` rows, `PENDING_VERIFICATION`, ordered, with `url = storage.publicUrl(path)`.
- **Atomic confirmation without storage I/O under a lock (DATA-1, DATA-2, DATA-3, DATA-5, TDD-1, TDD-2, TDD-8,
  SOC-4):** one new forward migration `V48_0__property-onboarding-photos.sql`, above `main`'s current head
  `V47_0__property-onboarding-sale.sql` (Flyway out-of-order off), adds only the new table/index/FK (no existing
  migration edited). Confirmation keeps `#749`'s all-or-nothing transaction and pessimistic draft lock, but
  copies accepted photos from the draft prefix to their public listing image paths **before** the transaction
  (`ListingImageService.prepareForOnboarded`), then inside the locked `@Transactional` creation re-checks the draft and
  its ordered photo set, creates/reuses customer + mandate + listing, records the prepared `T_LISTING_IMAGE` rows
  (`recordForOnboarded`), deletes draft photo rows and the draft. Any failure rolls the database back, discards the
  copied files (`discardPrepared`) and leaves the draft answers and photos intact; the draft's temporary files are
  deleted only after commit. No event/notification is added. Every acceptance criterion has a test named
  `AC<n> - …` at its level (unit for rules/services/flow; webhook + MySQL integration for the observable conversation,
  creation and rollback).
- **Tenant context, isolation, privacy and secret hygiene (TEN-1, TEN-2, TEN-3, TEN-4, TEN-5, TEN-6, TEN-8, AUTH-1,
  AUTH-2, TRUST-4, SEC-1, SEC-4, PRIV-11, PRIV-13, PRIV-17, PRIV-19):** every inbound photo/document update resolves
  the linked chat to tenant/agent, sets `TenantContext`, calls `TenantSessionScope.reopen()` before touching tenant
  data, and clears the context in `finally`; a non-private, unlinked or no-draft chat changes nothing. File names,
  file paths, storage URLs, Telegram file ids, the bot-token download URL, bytes, chat ids and owner data never enter
  logs or error messages (logs carry ids, counts and outcomes only). The Telegram file download is bounded (`getFile`
  size check, at most 5 MiB + 1 byte read) with the existing configured HTTP timeouts (`OPS-1`, `OPS-4`, `OPS-14`).
  A Telegram/download/storage failure never crashes the webhook: it replies with the existing `unavailable` copy and
  cleans up any stored object. Fixtures use synthetic `.test` people and placeholder images.
- **Formatting and verification (DOC-2, SOC-1, DRY-1, TDD-2, TDD-8):** one `OnboardingCopy`, one set of rules;
  focused `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no-password and GreenMail, lock `db`). Format with `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **A photo is public, attached to a listing, or lost before/around confirmation.** Accepted photos must live only
   in the temporary draft row/prefix and never get a public URL; confirmation must copy to the listing's public path
   outside the locked transaction, re-check the ordered photo set under the lock, record `PENDING_VERIFICATION`
   `T_LISTING_IMAGE` rows in order, delete draft photo rows and draft, delete temp files only after commit, and
   discard copied files on any failure; a forced failure (mocked `recordForOnboarded`) leaves no listing/image and
   keeps the draft + photos for a single clean retry. Tests must pin both the success and failure paths.
2. **Storage or network I/O happens while the draft row is locked, or a large file exhausts memory.** The draft lock
   must cover only the DB step; photo copies happen before it, and Telegram download rejects a declared >5 Mo file
   before `getFile`/download, reads at most `MAX_BYTES + 1`, and uses the configured timeouts. A pixel bomb must be
   refused from its header through `ImagePixelLimit` without decoding.
3. **The bot-token URL or property photo data leaks into logs/errors.** `TelegramClient.getFile`/`downloadFile` must
   never put the token URL in an exception or log; the adapter/core logs must exclude file id, file path, file name,
   storage path/URL, bytes, chat id and owner data; a captured-log test over a photo flow pins it. Temporary draft
   files are not exposed via `publicUrl`.
4. **A file sent at the wrong step, by another chat/tenant, or a stale callback stores or attaches a photo.** Photo
   messages must resolve the linked chat/tenant, run in `TenantContext`+`reopen()`, store only on the draft's
   `PHOTOS` step (otherwise re-prompt/reply nothing without storage), and keep drafts/photos scoped to their tenant and
   agent; forged/stale actions and another chat's updates change nothing. `/ajouter` restart clears old draft photos;
   transaction changes preserve photos; expired drafts purge their stored files.
5. **Copy/step drift from the approved prototype and `#749`/`#750` regression.** Exact French strings for the photo
   prompt, skip, count (singular/plural), refusal, cap, recap (`Photos : N photos` / `Aucune`), picker *Photos* entry,
   and eight-step meta labels must match the prototype; the deferred *Annuler*/48 h/`/annuler`/`/position` copy must
   be absent. Every existing Location/Vente unit and webhook test helper is updated for the photo step and `sur 8`, not
   weakened; no DTO/REST/web/PRD/AGENTS change.
6. **The photo rules drift from the listing rules.** Reuse `DirectUploadService`'s byte sniffing, 5 MiB cap and pixel
   limit; detect MIME from bytes, never the declared content type; enforce 20 in one constant shared by validation and
   copy; test 5 MiB exact/over, non-image (PDF), invalid pixels, PNG/JPEG/WEBP acceptance and the 20th/21st photo.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingDraftPhotoEntity.kt` — tenant-scoped child row of a draft photo (path, mime,
  size, order by id, createdAt).
- `onboarding/server/dao/OnboardingDraftPhotoRepository.kt` — `findByDraftIdOrderById`, `countByDraftId` (plus
  `deleteByDraftId` if not deleting through the draft cascade).
- `onboarding/server/domain/OnboardingStep.kt` — adds `PHOTOS`.
- `onboarding/server/conversation/ChatModels.kt` — adds channel-neutral `IncomingPhoto`.
- `onboarding/server/conversation/OnboardingActions.kt` — adds `CONTINUE = "continue"` and
  `OnboardingEdit.PHOTOS("photos")`.
- `onboarding/server/conversation/OnboardingCopy.kt` — photo copy, eight-step progress labels, photo recap section
  and picker entry for both transactions.
- `onboarding/server/conversation/OnboardingRules.kt` — `MAX_PHOTOS = 20`, `MAX_PHOTO_MB` derived from
  `DirectUploadService.MAX_BYTES`.
- `onboarding/server/service/OnboardingPhotoService.kt` — validates/stores/clears/reads draft photos, maps outcomes.
- `onboarding/server/service/OnboardingConversationService.kt` — `onPhoto`, photo-step transitions/actions, photo
  edits, recap/picker/transaction-change integration, draft restart clears photos.
- `onboarding/server/service/OnboardingCreationService.kt` — nontransactional confirmation orchestrator (prepare
  copies, call transaction, discard on failure, delete temp files after commit).
- `onboarding/server/service/OnboardingCreationTransaction.kt` — `@Transactional` locked draft re-check + record
  creation + `T_LISTING_IMAGE` rows + draft photo/draft deletion.
- `onboarding/server/service/OnboardingDraftCleanupService.kt` — deletes stored files of expired drafts' photos.
- `onboarding/server/telegram/OnboardingTelegramCommand.kt` — maps inbound photo/document messages into neutral
  `IncomingPhoto` and calls `conversation.onPhoto`.
- `listing/server/service/ListingImageService.kt` — `StoredImage`, `PreparedImage`, `prepareForOnboarded`,
  `recordForOnboarded`, `discardPrepared`.
- `platform/storage/upload/DirectUploadService.kt` — byte-based `check(bytes, declaredSize)` overload; `check(file)`
  delegates.
- `platform/telegram/model/TelegramModels.kt` — `TelegramPhotoSize`, `TelegramDocument`, `TelegramFile`,
  `TelegramFileResponse`; `TelegramMessage.photo/document/caption`.
- `platform/telegram/TelegramClient.kt` — `getFile`, bounded `downloadFile`.
- `platform/util/http/Http.kt` — bounded `getBytes` binary GET.
- `src/main/resources/db/migration/common/V48_0__property-onboarding-photos.sql` — new draft photo table/index/FKs.
- `src/test/resources/db/test/clean.sql` — adds `DELETE FROM T_ONBOARDING_DRAFT_PHOTO;` before
  `T_ONBOARDING_DRAFT`.
- `docs/prototype/server/telegram-onboarding/` — standing mirror verified/updated from the approved PRD prototype (no
  screen change).

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/...` unit tests for `OnboardingPhotoService`, the photo conversation
  step/edit/restart/transaction-change paths, copy, rules, storage/repository, creation orchestrator/transaction,
  cleanup, Telegram command/mapping and Telegram client.
- `kotlin/com/wutsi/ndopify/listing/server/service/ListingImageServiceTest.kt` — prepare/record/discard tests.
- `kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt` — `getFile`/bounded download/token-free errors.
- `kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadServiceTest.kt` — byte overload acceptance/refusals.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/` — updated `#749`/`#750` webhook tests plus new
  `TelegramOnboardingPhotosEndpointTest` and `TelegramOnboardingPhotoConfirmEndpointTest`.
- `resources/db/test/onboarding/OnboardingDraftPhotoRepository.sql` (or extend the existing draft fixture) and
  `OnboardingFlowEndpoint.sql` if a media fixture is needed.

---

### Task 1: Port the approved photo copy, restore eight-step labels and verify the standing prototype mirror

**Files:**
- Verify/update (copy only if out of sync): `docs/prototype/server/telegram-onboarding/` from
  `docs/prd/004-telegram-property-onboarding/prototype/` (never edit the PRD prototype; never touch
  `docs/prototype/server/mail/`).
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
  (add `MAX_PHOTOS = 20`, `MAX_PHOTO_MB`, KDoc naming Partner Central's `ListingRules.MAX_PHOTOS` and
  `DirectUploadService.MAX_BYTES`)
- Modify test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`
  (and `OnboardingRulesTest.kt` for the constants)

**Interfaces:**
- Consumes: the `OnboardingCopy` style and helpers from `#749`/`#750`, `TenantFormatter`, `DirectUploadService`.
- Produces (exact French strings; constants interpolated where they are numeric limits):
  - Eight-step progress metas replace every `sur 7` label: `TRANSACTION_META = "Étape 1 sur 8 · Transaction"`,
    `Étape 2 sur 8 · Type de bien`, `Étape 3 sur 8 · Ville`, `Étape 3 sur 8 · Quartier`,
    `Étape 4 sur 8 · Informations clés (optionnel)`, `Étape 5 sur 8 · Loyer`, `Étape 5 sur 8 · Dépôt de garantie`,
    `Étape 5 sur 8 · Avance`, `Étape 5 sur 8 · Durée du bail`, `Étape 5 sur 8 · Disponible à partir du`,
    `Étape 5 sur 8 · Prix de vente`, `Étape 6 sur 8 · Propriétaire`; recap meta stays `Récapitulatif`. Prompt
    wording and validation messages from `#749`/`#750` are unchanged.
  - Photo copy: `PHOTOS_META = "Étape 7 sur 8 · Photos (optionnel)"`;
    `PHOTOS_PROMPT = "Envoyez les photos du bien. Images uniquement, ${MAX_PHOTO_MB} Mo au plus chacune, ${MAX_PHOTOS} photos au plus."`;
    reuse the existing *Passer* label constant (or `PHOTOS_SKIP = "Passer"`), `CONTINUE_LABEL = "Continuer"`;
    `PHOTOS_NONE = "Aucune photo ajoutée. Vous pourrez en ajouter dans Partner Central."`;
    `PHOTOS_INVALID = "Photo refusée : envoyez une image de ${MAX_PHOTO_MB} Mo au plus, ou passez."`;
    `PHOTOS_LIMIT = "Vous avez atteint la limite de ${MAX_PHOTOS} photos. Continuez ; vous pourrez compléter dans Partner Central."`;
    `fun photoCount(count: Int): String` returns `"1 photo sur ${MAX_PHOTOS} enregistrée. Envoyez d'autres photos ou continuez."`
    for 1 and `"$count photos sur ${MAX_PHOTOS} enregistrées. Envoyez d'autres photos ou continuez."` otherwise (2 gives
    the prototype's exact `2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.`);
    `fun photoRecap(count: Int): String` returns `"Aucune"` for 0, `"1 photo"` for 1, `"$count photos"` otherwise.
  - Recap photo block for both Location and Vente recaps, after the Propriétaire block and before the attestation:
    `Photos` heading then `Photos : {photoRecap(count)}` (e.g. `Photos : 2 photos`, `Photos : Aucune`).
  - Picker: add a `Photos` button (after `Propriétaire`, before `Retour au récapitulatif`) to both the Location and
    sale edit pickers; its action token comes from `OnboardingEdit.PHOTOS` in Task 3.
  - Handoff copy stays byte-for-byte `#749`/`#750` (no photo line); deferred strings (`Annuler`, `48 h`, `/annuler`,
    `/position`) stay absent.

- [ ] **Step 1: Verify/sync the standing prototype mirror.** Run
  `diff -rq docs/prd/004-telegram-property-onboarding/prototype docs/prototype/server/telegram-onboarding` (or
  compare against what `#750` copied). If anything differs, copy the missing or changed approved PRD-004 prototype
  files (`rsync -a` without `--delete`) into `docs/prototype/server/telegram-onboarding/` so the mirror includes
  `photos`, `photos-skipped`, `photos-attached`, `photos-invalid`, `photos-limit`, the recap/picker states and
  `onboarding.html`/`index.html`/`README.md`; never delete anything in the standing prototype, never change
  `docs/prd/` or `docs/prototype/server/mail/`. If it already matches, record that no prototype file changed (and
  make no commit for it).
- [ ] **Step 2: Write the failing copy/rules tests.** Extend `OnboardingCopyTest` with:
  `AC1 - all progress labels use the approved eight steps` (assert every `Étape X sur 8` label and that no `sur 7`
  label remains), `AC1 - photo prompts and skip copy match the prototype` (`PHOTOS_META`, `PHOTOS_PROMPT`,
  `PHOTOS_NONE`, `Passer`), `AC2 - the photo count line agrees singular and plural` (`1 photo sur 20 enregistrée…`,
  `2 photos sur 20 enregistrées…`, 20), `AC3 - the photo refusal and cap copy match the prototype` (`PHOTOS_INVALID`,
  `PHOTOS_LIMIT`), `AC4 - both recaps show the Photos section for 0, 1, 2 and 20 photos` (`Photos : Aucune`,
  `Photos : 1 photo`, `Photos : 2 photos`, `Photos : 20 photos`, Location and sale), `AC4 - both pickers offer Photos
  before Retour au récapitulatif`, `AC8 - deferred copy stays absent` (`Annuler`, `48 h`, `/annuler`, `/position`),
  and in `OnboardingRulesTest`: `AC2 - the photo cap is 20 and the size copy follows the upload limit`.
- [ ] **Step 3: Run the tests and see them fail**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 4: Implement the copy/rules strings and constants** (use `OnboardingRules.MAX_PHOTOS` / `MAX_PHOTO_MB`
  in the copy; no duplicated literal limits).
- [ ] **Step 5: Run the tests and expect PASS.** Then `git add` the copy/rules/tests (and mirror files only if
  changed); commit `feat(server): port the approved photo onboarding copy and eight-step labels`.

---

### Task 2: Draft photo storage, photo validation overload and migration

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V48_0__property-onboarding-photos.sql`
  (the next version after `main`'s current head `V47_0__property-onboarding-sale.sql` — confirm `common/` still ends
  at `V47_0` before creating it, never a lower version with Flyway out-of-order off)
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftPhotoEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftPhotoRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt` (add
  `PHOTOS` after `OWNER_WHATSAPP`; stored by name, no converter change beyond the existing enum converter)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadService.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql` (add
  `DELETE FROM T_ONBOARDING_DRAFT_PHOTO;` immediately before `DELETE FROM T_ONBOARDING_DRAFT;`)
- Create/Modify tests:
  `onboarding/server/dao/OnboardingDraftPhotoRepositoryTest.kt`,
  `resources/db/test/onboarding/OnboardingDraftPhotoRepository.sql`,
  `util/jpa/EnumConverterTest.kt`,
  `platform/storage/upload/DirectUploadServiceTest.kt`

**Interfaces:**
- Produces migration `V48_0__property-onboarding-photos.sql`:
  ```sql
  CREATE TABLE T_ONBOARDING_DRAFT_PHOTO (
      id BIGINT NOT NULL AUTO_INCREMENT,
      tenant_id BIGINT NOT NULL,
      draft_id BIGINT NOT NULL,
      path VARCHAR(500) NOT NULL,
      mime_type VARCHAR(100) NOT NULL,
      size_bytes BIGINT NOT NULL,
      created_at DATETIME NOT NULL DEFAULT NOW(),
      UNIQUE (path),
      CONSTRAINT FK_ONBOARDING_DRAFT_PHOTO_tenant FOREIGN KEY (tenant_id) REFERENCES T_TENANT(id),
      CONSTRAINT FK_ONBOARDING_DRAFT_PHOTO_draft FOREIGN KEY (draft_id) REFERENCES T_ONBOARDING_DRAFT(id) ON DELETE CASCADE,
      PRIMARY KEY (id)
  ) ENGINE = InnoDB;
  CREATE INDEX I_ONBOARDING_DRAFT_PHOTO_draft ON T_ONBOARDING_DRAFT_PHOTO(tenant_id, draft_id);
  ```
  (expand-only; no existing migration edited).
- Produces `OnboardingDraftPhotoEntity`: `id: Long? = null`, `@TenantId tenantId: Long? = null`, `draftId: Long`,
  `path: String`, `mimeType: String`, `sizeBytes: Long`, `createdAt: Date = Date()`; KDoc: temporary property
  photos of an onboarding draft, deleted on confirmation/restart and purged by the draft TTL job.
- Produces `OnboardingDraftPhotoRepository : CrudRepository<OnboardingDraftPhotoEntity, Long>`:
  `fun findByDraftIdOrderById(draftId: Long): List<OnboardingDraftPhotoEntity>`,
  `fun countByDraftId(draftId: Long): Long`, `fun deleteByDraftId(draftId: Long)` (or delete the list in the
  services; choose one and use it consistently).
- Produces `OnboardingStep.PHOTOS`.
- Produces `DirectUploadService.check(bytes: ByteArray, declaredSize: Long = bytes.size.toLong()): String`: the same
  checks in the same order as file `check` — `declaredSize > MAX_BYTES` (message `The file is larger than 5 MB.`),
  Tika `mimeType = TIKA.detect(bytes)` must be in `IMAGE_MIME_TYPES` (`The file is not a JPEG, PNG or WEBP image.`),
  `pixelLimit.isWithinLimit(bytes)` (`The image is larger than ${pixelLimit.maxPixels} pixels.`) — throwing the same
  `BadRequestException` (on parameter `file`) for the byte path; `check(file: MultipartFile)` delegates to it (after
  reading `file.bytes` and using `file.size`), keeping its parameter (`originalFilename`) and existing messages
  byte-for-byte. `presign`/`verify` unchanged.
- [ ] **Step 1: Write the failing persistence/validation tests.** Fixture: tenants 1 and 2, verified agents, a draft
  in tenant 1 and a draft in tenant 2; `OnboardingDraftPhotoRepositoryTest`:
  `AC2 - draft photos are stored and read back in order for their draft`,
  `AC6 - another tenant's draft photos are never visible and another draft's rows never leak`. Add `OnboardingStep.PHOTOS`
  round-trip to `EnumConverterTest`. In `DirectUploadServiceTest` add:
  `AC2 - check accepts valid JPEG, PNG and WEBP bytes within the size and pixel limits`,
  `AC3 - check refuses bytes over 5 MB, non-images and over-limit pixels without trusting a declared type`.
  Run them and see them fail (table/overload missing).
- [ ] **Step 2: Add the migration, entity, repository, enum value, `clean.sql` entry and `DirectUploadService`
  overload/refactor.** Keep the migration expand-only and the existing `check(file)` behavior identical.
- [ ] **Step 3: Run focused tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftPhotoRepositoryTest,EnumConverterTest,DirectUploadServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`),
  then `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 4: Commit.** `git add` the migration, entity, repository, enum, `DirectUploadService`, `clean.sql`,
  fixture and tests; commit `feat(server): add onboarding draft photo storage and validation`.

---

### Task 3: Channel-neutral photo service and conversation flow

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Create tests:
  `onboarding/server/service/OnboardingPhotoServiceTest.kt`,
  `onboarding/server/service/OnboardingPhotoConversationTest.kt`;
  update existing `OnboardingConversationServiceTest.kt`, `OnboardingSaleConversationServiceTest.kt`,
  `OnboardingConversationEditConfirmTest.kt`, `OnboardingSaleEditTransactionTest.kt` for the photo step, `sur 8`
  labels, recap Photos section and picker *Photos* entry.

**Interfaces:**
- Consumes: `OnboardingDraftPhotoEntity`/`OnboardingDraftPhotoRepository` (Task 2), `OnboardingStep.PHOTOS`,
  `DirectUploadService.check(bytes, declaredSize)`, `StorageServiceProvider`, `MimeUtils`, `OnboardingCopy` (Task 1),
  `OnboardingRules.MAX_PHOTOS`, the existing `OnboardingConversationService` collaborators and draft store.
- Produces:
  - `ChatModels.kt`: `data class IncomingPhoto(val bytes: ByteArray? = null, val declaredSize: Long = 0, val fileName: String? = null)`
    (channel-neutral; `bytes == null` means a declared-oversize/undownloaded file that the core must refuse as invalid;
    never logged).
  - `OnboardingActions`: `CONTINUE = "continue"`; `OnboardingEdit.PHOTOS("photos")`.
  - `OnboardingPhotoService(draftPhotoDao, directUpload, storageProvider, clock)` with:
    ```kotlin
    sealed interface PhotoOutcome {
        data class Accepted(val count: Int) : PhotoOutcome
        data object Limit : PhotoOutcome
        data object Invalid : PhotoOutcome
    }
    fun count(draftId: Long): Int
    fun list(draftId: Long): List<OnboardingDraftPhotoEntity>
    fun accept(draft: OnboardingDraftEntity, photo: IncomingPhoto): PhotoOutcome
    fun clear(draftId: Long)           // deletes rows and their stored files (best-effort file delete)
    fun deleteStored(paths: List<String>) // best-effort storage.delete, logs counts only
    ```
    `accept`: if `count(draft.id!!) >= MAX_PHOTOS` return `Limit` without storing; if `photo.bytes == null ||
    photo.declaredSize > DirectUploadService.MAX_BYTES || photo.bytes.size > DirectUploadService.MAX_BYTES` return
    `Invalid`; call `directUpload.check(photo.bytes, photo.bytes.size.toLong())` catching `BadRequestException` →
    `Invalid`; store at `onboarding/drafts/${draft.id}/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(mimeType)}`
    via `storageProvider.get().store(path, photo.bytes.inputStream(), mimeType)` (never `publicUrl`); save
    `OnboardingDraftPhotoEntity(draftId = draft.id!!, path = path, mimeType = mimeType, sizeBytes = photo.bytes.size.toLong())`;
    if the save fails, best-effort `storage.delete(path)` and rethrow; return `Accepted(count + 1)`. Never log path,
    name, bytes or chat id.
  - `OnboardingConversationService` consumes `OnboardingPhotoService` (replace/add dependency) and:
    - after a valid owner WhatsApp answer (both transactions), sets `draft.step = PHOTOS` (saving draft) and replies
      the photo prompt with `PHOTOS_META`, `PHOTOS_PROMPT` and a `Passer` button (action `SKIP`);
    - `fun onPhoto(agentId: Long, photo: IncomingPhoto): ChatReply?`: returns null when no draft exists; when the
      draft's step is not `PHOTOS`, stores nothing and returns the current prompt (same reply the current step would
      send without changing state); at `PHOTOS`, calls `photoService.accept(draft, photo)` and replies: `Accepted(n)`
      → update draft `modifiedAt` and save, then reply `PHOTOS_LIMIT` + `Continuer` when `n >= MAX_PHOTOS`, else
      `photoCount(n)` + `Continuer`; `Limit` → `PHOTOS_LIMIT` + `Continuer`; `Invalid` → `PHOTOS_INVALID` + `Passer`;
      a storage/other failure propagates to the adapter's `unavailable` path.
    - `onText` at `PHOTOS` stores nothing and re-sends the photo prompt (or the current count message + *Continuer*
      when photos are kept); a photo/document message is handled by the adapter through `onPhoto`, not `onText`.
    - `onAction` at `PHOTOS`: `SKIP` → if count is 0 send `PHOTOS_NONE`, then set `step = RECAP`,
      `editing = false`, save and reply with the recap + attestation; if count > 0 skip the `PHOTOS_NONE` line and
      send the recap + attestation; `CONTINUE` → only when count >= 1: set `step = RECAP`, `editing = false`, save and
      reply with the recap + attestation; otherwise re-send the current photo prompt; any other/stale action re-sends
      the current photo prompt without changing the draft.
    - `edit:photos` at `EDIT_PICKER`: set `editing = true`, `step = PHOTOS`, save; reply `PHOTOS_PROMPT` + `Passer`
      when count is 0, else `photoCount(count)` + `Continuer` (or `PHOTOS_LIMIT` + `Continuer` at 20); finishing
      (`SKIP`/`CONTINUE`) sets `editing = false`, `step = RECAP` and sends the updated recap + attestation (no extra
      `Réponse mise à jour.` line for photos), creating nothing. Other edits keep photos untouched.
    - recap for Location and Vente includes the Photos block from Task 1 (`photoService.count(draft.id!!)`); edit
      pickers include the `Photos` button (`edit:photos`); transaction change (`Location` ↔ `Vente`) keeps the photo
      rows and the updated recap still shows the count; `start(agentId)` clearing/restarting an existing draft also
      clears that draft's photos and stored files (`photoService.clear(draft.id!!)`) before resetting answers.
    - `onPhoto`/`onText`/`onAction` return `ChatReply` values only; this package imports no Telegram type.
- [ ] **Step 1: Write the failing unit tests.**
  - `OnboardingPhotoServiceTest` (mock `DirectUploadService`, `StorageServiceProvider`/`StorageService`,
    `OnboardingDraftPhotoRepository`, fixed clock): `AC2 - accept stores a valid image under the draft prefix and
    saves its ordered row` (assert path starts `onboarding/drafts/<draftId>/`, no `publicUrl` call, mime/extension
    from the sniffed type, saved entity fields); `AC2 - accept handles JPEG, PNG and WEBP and reports the new count`;
    `AC3 - accept refuses an unreadable, oversize or declared-oversize file without storing` (PDF bytes, declared
    5 MiB + 1, bytes null, pixel-limit exception → `Invalid`, no storage/repo interaction); `AC3 - accept refuses a
    21st photo as Limit` (count 20 → `Limit`, no validation/storage); `AC2 - a storage failure or save failure cleans
    up the stored object and propagates`; `AC6 - clear deletes stored files and rows and logs no path/name`.
  - `OnboardingPhotoConversationTest` (same in-memory draft mock + photo service mock or real with mocked storage as
    the existing conversation tests): `AC1 - owner whatsapp leads to the photo step with Passer and eight-step
    labels`; `AC1 - Passer with no photo sends the none copy then the recap with Photos : Aucune`;
    `AC2 - accepted photos reply with the count and Continuer and then the recap with Photos : 2 photos`;
    `AC2 - a single photo uses singular copy`; `AC3 - invalid and over-limit replies keep earlier photos and the
    draft at PHOTOS`; `AC4 - Modifier offers Photos, reopens the step with existing photos and returns the updated
    recap without creating`; `AC4 - transaction change and other edits keep the photos and show them on the updated
    recap`; `AC6 - a photo sent outside the photo step or with no draft stores nothing and re-sends the current
    prompt`; `AC1 - restarting /ajouter clears old draft photos`; `AC8 - no deferred copy appears in the photo
    replies`.
  - Update the existing `#749`/`#750` conversation/edit tests: every path now walks the `PHOTOS` step after owner
    WhatsApp (tap `skip` or `continue`), all `sur 7` assertions become `sur 8`, recaps assert the Photos section, and
    pickers include `Photos`; keep all existing assertions and add no weakened expectations.
- [ ] **Step 2: Run the focused conversation tests and see them fail**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingPhotoServiceTest,OnboardingPhotoConversationTest,OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingConversationEditConfirmTest,OnboardingSaleEditTransactionTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 3: Implement `IncomingPhoto`, actions, `OnboardingPhotoService` and the photo-step branches of
  `OnboardingConversationService`.** Keep all state in the draft/photo rows; save after each accepted photo; never
  import Telegram; never create records before `Confirmer`.
- [ ] **Step 4: Run the tests and expect PASS** (same command).
- [ ] **Step 5: Commit.** `git add` the service, conversation changes and tests; commit
  `feat(server): add the optional photo step to the onboarding conversation`.

---

### Task 4: Telegram inbound photos/documents and bounded file download

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/model/TelegramModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/util/http/Http.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt`
- Modify tests:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/util/http/HttpTest.kt` (if present; otherwise
  cover through `TelegramClientTest`),
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingCommandTest.kt`
  (or the existing onboarding command test name from `#749`).

**Interfaces:**
- Consumes: `TelegramCommand`/`TelegramReply`/`TelegramMessage`/`TelegramClient`/`Http` and the `#749`
  `OnboardingTelegramCommand` tenant-context pattern, `OnboardingConversationService.onPhoto`, `IncomingPhoto`,
  `DirectUploadService.MAX_BYTES`, `OnboardingTelegramMapping`.
- Produces:
  - `TelegramModels.kt`:
    ```kotlin
    data class TelegramPhotoSize(
        @get:JsonProperty("file_id") val fileId: String? = null,
        @get:JsonProperty("file_size") val fileSize: Long? = null,
        @get:JsonProperty("width") val width: Int = 0,
        @get:JsonProperty("height") val height: Int = 0,
    )
    data class TelegramDocument(
        @get:JsonProperty("file_id") val fileId: String? = null,
        @get:JsonProperty("file_size") val fileSize: Long? = null,
        @get:JsonProperty("file_name") val fileName: String? = null,
        @get:JsonProperty("mime_type") val mimeType: String? = null,
    )
    data class TelegramFile(
        @get:JsonProperty("file_id") val fileId: String? = null,
        @get:JsonProperty("file_size") val fileSize: Long? = null,
        @get:JsonProperty("file_path") val filePath: String? = null,
    )
    data class TelegramFileResponse(
        override val ok: Boolean = false,
        @get:JsonProperty("result") val result: TelegramFile? = null,
        override val description: String? = null,
    ) : TelegramResponse
    ```
    Add to `TelegramMessage`: `@get:JsonProperty("photo") val photo: List<TelegramPhotoSize> = emptyList()`,
    `@get:JsonProperty("document") val document: TelegramDocument? = null`,
    `@get:JsonProperty("caption") val caption: String? = null` (defaults keep existing JSON/tests unchanged).
  - `Http.getBytes(uri: String, headers: Map<String, String?>, maxBytes: Int): ByteArray`: GET reading at most
    `maxBytes + 1` bytes from the response body (streaming, not trusting only `Content-Length`), throwing a generic
    `HttpException`/runtime failure when the status is non-2xx or the cap is exceeded; the URI (which carries the bot
    token) never appears in an exception message or log. Existing methods unchanged.
  - `TelegramClient.getFile(fileId: String): TelegramFile`: POST `getFile` with `{"file_id": fileId}` through the
    existing `http.post`/`TelegramFileResponse`, `.check()`, returns `result` or throws `TelegramException` (no URL).
  - `TelegramClient.downloadFile(filePath: String, maxBytes: Int = DirectUploadService.MAX_BYTES.toInt()): ByteArray`:
    GET `$BASE_URL/file/bot$token/${filePath.removePrefix("/")}` through `http.getBytes` with the configured read
    timeout; a failure/oversize throws `TelegramException` without the URL or token; never logged.
  - `OnboardingTelegramCommand` (the `#749` command): when `message.photo` is non-empty or `message.document != null`
    (a media message with no/blank text is not consumed by the text branch), for a private chat:
    - resolve the chat link; if unlinked return null (default `OK`, nothing stored); if non-private return null;
    - set `TenantContext` + `TenantSessionScope.reopen()` in try/finally as the text branch; call
      `conversation.onPhoto(agentId, incoming)`:
      - for a `photo` list pick the largest `TelegramPhotoSize` (max `width * height`, tie-break by `fileSize`,
        then last), read its `fileId`/`fileSize`; for a `document` use its `fileId`/`fileSize`/`fileName`;
      - if no file id → return null (default `OK`, nothing stored); if the declared
        `fileSize > DirectUploadService.MAX_BYTES` build `IncomingPhoto(bytes = null, declaredSize = fileSize,
        fileName = ...)` **without** calling `getFile`/download; otherwise call `client.getFile(fileId)`; if the
        returned `file.fileSize != null && file.fileSize > DirectUploadService.MAX_BYTES` build
        `IncomingPhoto(bytes = null, declaredSize = file.fileSize, fileName = ...)` without downloading; otherwise
        take `file.filePath ?: throw TelegramException("Missing file path")` (caught by the unavailable path) and
        `client.downloadFile(file.filePath, DirectUploadService.MAX_BYTES.toInt())`, then build
        `IncomingPhoto(bytes = bytes, declaredSize = file.fileSize ?: bytes.size.toLong(), fileName = ...)`;
      - map the returned `ChatReply` through `TelegramOnboardingMapping.toReply` and return it (a null reply stays
        null/default `OK`);
      - on any `TelegramException`/storage/runtime exception: log ids/outcome only (no URL, file id/path/name,
        bytes, chat id) and return `conversation.unavailable()`; always remove `TenantContext` in `finally`;
    - do not log the message text/caption, file name, file id/path, bytes or chat id; `message.caption` is ignored;
    - a media message in a group/unlinked chat returns null and stores nothing.
- [ ] **Step 1: Write the failing tests.**
  - `TelegramClientTest`: `AC7 - getFile returns the file path and downloadFile reads bounded bytes without leaking
    the token` (mock `Http.getFile`/`getBytes`; assert URL composition, cap passed, a thrown `TelegramException`
    message contains no `bot`/token/file path); validate `Http.getBytes` cap with a streaming/oversize mock if
    available.
  - `TelegramOnboardingCommandTest`: `AC7 - a photo message maps the largest PhotoSize to a neutral IncomingPhoto
    and maps the reply`, `AC7 - a document message maps its file id/size/name and downloads within the cap`,
    `AC7 - a declared oversize photo or document is refused without getFile or download`, `AC7 - a getFile/file_path
    failure or download failure replies unavailable and clears TenantContext`, `AC6 - a media message in a group,
    unlinked chat or with no draft is ignored and stores nothing`, `AC6 - logs contain no file id, path, name,
    storage path/URL, bytes or chat id`, `AC7 - the mapping still uses the onb callback prefix and URL buttons`.
    Also add a Telegram update JSON parsing test for `photo` and `document` fields if models have a test class.
- [ ] **Step 2: Run the Telegram tests and see them fail**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramClientTest,TelegramOnboardingCommandTest,TelegramOnboardingMappingTest,TelegramUpdateHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 3: Implement the models, `Http.getBytes`, `TelegramClient.getFile`/bounded `downloadFile` and the
  media branch of `OnboardingTelegramCommand`.** Do not change the existing text/callback behavior or the bot menu.
- [ ] **Step 4: Run the tests and expect PASS.**
- [ ] **Step 5: Commit.** `git add` the platform/telegram/http, onboarding command and tests; commit
  `feat(server): ingest Telegram photos into the onboarding conversation`.

---

### Task 5: Confirmation attaches photos atomically and cleans temporary files

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingImageService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationTransaction.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftCleanupService.kt`
- Modify tests:
  `listing/server/service/ListingImageServiceTest.kt`,
  `onboarding/server/service/OnboardingCreationServiceTest.kt`,
  `onboarding/server/service/OnboardingDraftCleanupServiceTest.kt`; create if useful
  `onboarding/server/service/OnboardingCreationTransactionTest.kt`.

**Interfaces:**
- Consumes: `ListingImageService`'s `storageProvider`, `dao`, `clock`, `ListingImageEntity`, `ImageStatus`,
  `MimeUtils`, `StorageService`; `OnboardingCreationService` from `#749`/`#750` (`CustomerService.findOrCreate`,
  `MandateService.createOnboarded`, `ListingService.createForOnboarded`, `OnboardingDraftRepository.findByIdForUpdate/
  delete`, `OnboardingPhotoService.list/deleteStored`, `OnboardingDraftPhotoRepository`).
- Produces in `ListingImageService`:
  ```kotlin
  data class StoredImage(val path: String, val mimeType: String)
  data class PreparedImage(val sourcePath: String, val path: String, val url: String, val mimeType: String)
  fun prepareForOnboarded(images: List<StoredImage>): List<PreparedImage>
  @Transactional
  fun recordForOnboarded(listingId: Long, images: List<PreparedImage>): List<ListingImageEntity>
  fun discardPrepared(images: List<PreparedImage>)
  ```
  - `prepareForOnboarded`: for each `StoredImage` (in order) read the temporary object's bytes (bounded read via
    `storage.readPrefix(sourcePath, DirectUploadService.MAX_BYTES.toInt())` or `get` to a bounded stream), store
    under `listings/onboarded/<UUID>.<ext>` (extension from `MimeUtils.getExtensionFromMimeType(mimeType)`) with
    `storage.store`, build `url = storage.publicUrl(path).toString()`; on any failure delete every already-copied
    path (best-effort) and rethrow. It performs **no DB write** and does not touch the draft lock.
  - `recordForOnboarded`: no access check; save one `ListingImageEntity(listingId = listingId, path = image.path,
    url = image.url, mimeType = image.mimeType, status = ImageStatus.PENDING_VERIFICATION, createdAt = now,
    modifiedAt = now)` per prepared image in order; returns the saved rows.
  - `discardPrepared`: best-effort `storage.delete(image.path)` for each copied path; never throws (logs count only).
  - Existing `upload`/`presign`/`attach`/`delete`/`search` behavior and messages stay unchanged.
- Produces `OnboardingCreationTransaction(draftDao, draftPhotoDao, customerService, mandateService, listingService,
  listingImageService, clock)` with
  `@Transactional(rollbackOn = [Exception::class]) fun create(agent: AgentEntity, tenant: TenantEntity, draftId: Long, channel: String, prepared: List<PreparedImage>): OnboardingCreationService.Created`:
  - `draft = draftDao.findByIdForUpdate(draftId) ?: throw IllegalStateException("draft already confirmed")`;
  - require `draft.step == OnboardingStep.RECAP && !draft.editing`, else throw `IllegalStateException("draft not ready")`;
  - load `draftPhotoDao.findByDraftIdOrderById(draftId)` and require its paths in order equal
    `prepared.map { it.sourcePath }` (same size and order), else throw `IllegalStateException("draft photos changed")`;
  - reuse the `#749`/`#750` creation logic: `customerService.findOrCreate(owner...)`, `mandateService.createOnboarded`
    with the draft's transaction (rental/sale fields as delivered), `listingService.createForOnboarded(mandate,
    draft.bathrooms)`; then `listingImageService.recordForOnboarded(listing.id!!, prepared)`; delete the draft's
    photo rows (or rely on cascade — delete explicitly before draft deletion) and `draftDao.deleteById(draft.id!!)`;
    return `Created`; no events/notifications.
- Produces `OnboardingCreationService` (orchestrator, no `@Transactional` on `create`):
  ```kotlin
  fun create(agent, tenant, draftId, channel): Created {
      val draft = draftDao.findById(draftId).orElseThrow { IllegalStateException("draft already confirmed") }
      val photos = photoService.list(draftId)
      val prepared = listingImageService.prepareForOnboarded(photos.map { StoredImage(it.path, it.mimeType) })
      try {
          val created = creationTransaction.create(agent, tenant, draftId, channel, prepared)
          photoService.deleteStored(photos.map { it.path }) // after commit, best-effort
          return created
      } catch (ex: Exception) {
          listingImageService.discardPrepared(prepared)
          throw ex
      }
  }
  ```
  (Use the actual `#749` `Created` type/signature; KDoc states photos are copied outside the transaction and the
  draft lock covers only DB work, rollback discards copies and keeps draft answers/photos, success deletes temp
  files after commit.)
- `OnboardingDraftCleanupService` (from `#749`): when expiring drafts, load each expired draft's photo paths before
  deletion, delete the draft (and its photo rows), and delete the stored draft files best-effort only after that
  draft's delete has committed (for example a per-draft transaction or an `afterCommit` callback; never delete files
  before commit); a storage delete failure is logged with counts/ids only and never stops the purge; fresh drafts
  and their files stay untouched.
- [ ] **Step 1: Write the failing unit tests.**
  - `ListingImageServiceTest`: `AC5 - prepareForOnboarded copies each temporary photo to the listing image public
    path in order` (assert source read, target path `listings/onboarded/<uuid>.<ext>`, `storage.store` with sniffed
    mime, `publicUrl`, no DB save); `AC5 - prepareForOnboarded deletes already-copied objects when a later copy
    fails`; `AC5 - recordForOnboarded saves ordered PENDING_VERIFICATION rows without access checks`; `AC5 -
    discardPrepared deletes copied files best-effort and never throws`; keep existing upload/presign/attach/delete
    tests passing.
  - `OnboardingCreationServiceTest`: `AC5 - create prepares copies before the transaction, deletes temporary draft
    files after commit and returns the created set` (verify order: list → prepare → transaction.create → deleteStored;
    `transaction.create` receives the prepared images); `AC5 - a transaction failure discards prepared copies and
    keeps the draft photos` (transaction throws; verify no deleteStored; exception propagates); `AC5 - no photos still
    creates the listing with an empty prepared list`; `AC5 - a draft missing before prepare throws and touches no
    storage`.
  - `OnboardingCreationTransactionTest` (mocks or focused unit): `AC5 - confirmation locks the draft, re-checks the
    ordered photo set, creates customer/mandate/listing, records the images and deletes the draft photos and draft`;
    `AC5 - a changed photo set or a non-recap/editing draft is refused before any create or image save`;
    `AC5 - a listing image recording failure propagates and leaves deletion to rollback` (transactional rollback
    pinned end-to-end in Task 6). Keep the `#749`/`#750` rental/sale creation field assertions (move them to the
    transaction test / update the orchestrator test collaborators).
  - `OnboardingDraftCleanupServiceTest`: `AC6 - purge deletes the stored files of expired draft photos and keeps
    fresh drafts and files`; `AC6 - a storage delete failure does not fail the purge and logs no path`; `AC6 - tenant
    scoping and `modifiedAt` cutoff still hold`.
- [ ] **Step 2: Run the focused tests and see them fail**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingImageServiceTest,OnboardingCreationServiceTest,OnboardingCreationTransactionTest,OnboardingDraftCleanupServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 3: Implement the `ListingImageService` prepare/record/discard helpers, the creation orchestrator +
  transaction split, and the cleanup change.** Do not hold the draft lock during storage I/O; do not delete temporary
  draft files before commit; keep all existing `#749`/`#750` creation behavior (mandate status/fields, customer
  reuse, sale/rental mapping, no events) intact.
- [ ] **Step 4: Run the tests and expect PASS** (same command).
- [ ] **Step 5: Commit.** `git add` the listing/onboarding production files and tests; commit
  `feat(server): attach onboarding photos to the draft listing atomically`.

---

### Task 6: End-to-end webhook tests, regression update and final verification

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql` (only if a
  photo/media fixture is needed; reuse tenants 1/2, agents, locations from `#749`/`#750`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`
  `AbstractTelegramOnboardingEndpointTest.kt`, `TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramOnboardingConversationEndpointTest.kt`, `TelegramOnboardingConfirmEndpointTest.kt`,
  `TelegramOnboardingConfirmFailureEndpointTest.kt`, `TelegramOnboardingIsolationEndpointTest.kt`,
  `TelegramOnboardingSaleEndpointTest.kt`, `TelegramOnboardingSaleConfirmEndpointTest.kt`
- Create:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingPhotosEndpointTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingPhotoConfirmEndpointTest.kt`

**Interfaces:**
- Consumes: `#749`/`#750` webhook test base/helpers (`sendText`, `tap`, `TelegramClient` captor, fixed `Clock`,
  MySQL assertions, GreenMail `smtp`), the production code from Tasks 1–5, and the test `StorageServiceProvider`/
  storage configured by the test profile (mock or use a scratch directory so tests don't depend on `~/.ndopify`).
- Produces:
  - Updated existing helpers/tests: after the owner WhatsApp answer, walk the new `PHOTOS` step (`tap skip` for
    no-photo flows or send/tap `continue` for photo flows) before the recap; update all expected progress labels to
    `sur 8`, recap expectations to include the Photos section (`Photos : Aucune` by default), and picker
    expectations to include `Photos`; keep every Location and Vente creation/handoff assertion. Add
    `sendPhotoMessage(chatId, fileId, fileSize)` and `sendDocumentMessage(chatId, fileId, fileName, fileSize)`
    helpers that post Telegram update JSON with a recorded mocked `TelegramClient.getFile`/`downloadFile`.
  - `TelegramOnboardingPhotosEndpointTest`: `AC1 - owner answer leads to the photo step and Passer sends none copy
    then recap with Aucune`; `AC2 - valid photos are accepted in order, acknowledged with count and Continuer, and
    the recap shows the count` (assert draft photo rows, stored temp files, no listing/customer/mandate before
    confirm); `AC3 - a PDF/oversize/invalid-pixel file is refused without storing and the 20-photo cap replies the
    limit copy without a 21st row`; `AC4 - Modifier reopens Photos and returns the updated recap; transaction
    changes and other edits keep photos; Location and sale recaps both show the Photos row`; `AC6 - photos sent
    from another tenant/chat, in a group/unlinked chat, or outside the photo step store nothing and leave other
    drafts untouched`; `AC6 - captured onboarding logs contain no file id/path/name, storage URL, bytes, chat id or
    owner data during a photo flow`.
  - `TelegramOnboardingPhotoConfirmEndpointTest`: drive a Location with 2 photos and a sale with photos to
    confirmation; assert `AC5` the created mandate/customer/listing as in `#749`/`#750`, listing `DRAFT`,
    `T_LISTING_IMAGE` rows ordered with `PENDING_VERIFICATION`, the stored public listing image files exist and use
    the listing `url`, accepted photos are deleted from draft rows and temporary files, draft deleted, handoff copy
    unchanged (`Mandat créé.`, `… · Location` / `… · Vente`, *Voir le mandat*, *Ajouter un autre bien*, no photo
    line, no position reminder); confirm with no photos creates no listing images; `AC5` failure injection
    (`@MockitoSpyBean ListingImageService`/creation transaction throwing on `recordForOnboarded`) leaves no
    party/customer/mandate/listing/image, keeps the draft + photo rows + temp files, deletes any prepared listing
    image copies, and tapping `Réessayer` creates exactly one set with all photos.
  - `AC8 - Location and Vente regression`: updated existing conversation/confirm/entry/isolation tests pass with the
    photo step and `sur 8` labels; no deferred copy appears in any reply.
- [ ] **Step 1: Update the `#749`/`#750` endpoint tests/helpers and add the two photo endpoint test classes**; run
  the focused endpoint tests and see the expected failures/missing wiring.
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion to pass); run the
  focused endpoint tests against local MySQL and GreenMail and expect PASS.
- [ ] **Step 3: Run the full server verification:**
  `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server` and the verified standing prototype mirror (if changed), the new migration and tests; no
  `ndopify-dto`, web app, `docs/prd`, `AGENTS.md`, `pom.xml` or CLI change; `docs/prototype/server/mail/` and the
  PRD prototype untouched; grep that `onboarding/server/{domain,dao,conversation,service,job}` imports no
  `platform.telegram` class; grep that copy/validation share `MAX_PHOTOS`/`MAX_PHOTO_MB`/`DirectUploadService`
  constants; grep the slice's copy for `48 h`, `/annuler`, `/position`, `Annuler` and confirm none appear; grep for
  `FCFA`/hardcoded date patterns in copy code; check no log statement includes file path/id/name/bytes/URL/chat id.
- [ ] **Step 5: Commit.** `git add` fixtures/tests (and any production fix from Step 2); commit
  `test(server): cover the photo onboarding flow end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: Owner's WhatsApp answer leads to the optional photo step and Passer shows Aucune in the recap
  note: Telegram chat prompts, buttons and the real photo step cannot be driven by the ui/api runners (both off in the profile); verify in TEST Telegram.
- ac: AC2
  type: manual
  title: Valid images are accepted, counted and acknowledged, and Continuer shows them in the recap
  note: Telegram photo uploads/downloads and the bot's image bubbles/count replies need a real Telegram chat; no runner is active in the profile.
- ac: AC3
  type: manual
  title: Invalid files get the French refusal and the 20-photo cap explains the limit without storing more
  note: Sending a PDF/oversize photo and hitting the 20-photo cap are Telegram media flows the ui/api runners cannot drive (both off).
- ac: AC4
  type: manual
  title: Recap and Modifier reflect photos, preserving them across transaction changes and edits
  note: Telegram message rendering, the Photos recap section and the Modifier picker flow cannot be exercised by the ui/api runners (both off).
- ac: AC5
  type: covered
  title: Confirmation attaches the accepted photos to the created DRAFT listing atomically and rolls back on failure
  note: Image row ordering, PENDING_VERIFICATION, temporary file cleanup and rollback are proved by AC5 unit and webhook integration tests against MySQL and storage; TEST configuration adds nothing.
- ac: AC6
  type: covered
  title: Draft photos stay tenant/agent isolated, private in storage, free of logs and purged on expiry
  note: Tenant isolation, log capture, non-public draft storage and the retention purge are proved by AC6 repository, conversation, endpoint and job tests; no deployed runner changes them.
- ac: AC7
  type: covered
  title: The photo core stays channel-neutral and the Telegram adapter downloads bounded files safely
  note: Neutral photo-service tests and adapter/client tests with mocked HTTP prove translation, the size cap, timeouts and token-free errors; TEST adds no observable check.
- ac: AC8
  type: covered
  title: The existing Location and Vente onboarding flows still work with the photo step restored to eight steps
  note: Updated #749/#750 unit and webhook integration tests prove the regression on the new photo step and eight-step labels; no deployed dependency changes it.
```
