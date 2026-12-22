# Server report photos past the limit in the /photos acknowledgement (#848) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #848 · **Epic:** #748 (PRD-004)

**Base:** a51e557bc02fa095f2418e9f744b3ea8a6fa719a

**Builds on:** none

**Goal:** In the Telegram *Photo upload* flow (`/photos`), a photo refused because the draft Listing already has 20
photos no longer posts its own cap notice. The batch acknowledgement is updated in place and gains one paragraph
counting the photos refused in the batch (`1 photo non enregistrée : limite de 20 photos atteinte.` /
`N photos non enregistrées : limite de 20 photos atteinte.`). When no acknowledgement exists yet (the listing was
already at 20 when chosen), the first refused photo sends the cap notice with that paragraph and it becomes the batch
acknowledgement.

**Architecture:** `modules/ndopify-server` only. The pending selection (`T_PHOTO_SELECTION` /
`PhotoSelectionEntity`) gains `photoRefusedCount`, through a new expand-only migration. `OnboardingCopy`'s
acknowledgement and cap notice take an optional refused count. `PhotoUploadService.onPhoto`'s `Limit` branch counts
the refusal and returns a `PhotoReply` carrying a `PhotoAcknowledgement`, so the Telegram adapter's existing
edit-in-place / send-and-record delivery (`OnboardingTelegramCommand.deliverAcknowledgement`) handles it unchanged.
No DTO, REST endpoint, web page or Telegram adapter change.

**Tech Stack:** Kotlin, Spring Boot, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, Maven with ktlint and JaCoCo.

**Spec:** [story #848](https://github.com/wutsi/ndopify-mono/issues/848). Its enriched body is the design artifact:
context, copy, AC1–AC5, assumptions and out of scope. `UI: yes` comes from [PRD-004](../README.md). The approved
delta is [`prototype/photos.html`](../prototype/photos.html), states `limit-refused`, `limit-refused-album` and
`limit-selected-refused`, linked from the hub [`prototype/index.html`](../prototype/index.html), and the PRD §9 row
`Prototype delta, #848`. Copy the approved French strings verbatim. The sibling plan
[#841 (photos from the chat)](841-server-add-photos-to-a-draft-listing-from-the-chat.md) built the flow this plan
changes; its AC6 behaviour (a photo at the cap gets the cap notice as a new message) is replaced here.

## Global Constraints

- **DATA-1, DATA-2, DATA-3:** the column arrives in a new Flyway script under
  `modules/ndopify-server/src/main/resources/db/migration/common/`, the next free version when implemented (today
  `V58_0`; `V57_0__contract-drop-visit-fee.sql` shipped with #836), named
  `V<n>_0__photo-selection-refused-count.sql`. `V56_0__photo-upload-selection.sql` is applied on TEST and is never
  edited. The change is expand-only: `NOT NULL DEFAULT 0`, so the running code (which does not map the
  column) and the new code both work during the deployment.
- **TEN-2:** no new query. The column lives on the tenant-scoped selection row, read and written only through
  `PhotoSelectionRepository.findByAgentId` and `save` in the caller's `TenantContext`.
- **DRY-1:** one private `photoUploadRefusedLine(refused)` builds the paragraph for both the acknowledgement and the
  cap notice. The total line and the cap sentence keep their existing builders.
- **KISS-1, YAGNI-1:** no change to the onboarding photo step (`/ajouter`, `OnboardingConversationService`), to
  invalid-file refusals, to the Telegram adapter or to the 20-photo rule.
- **DEEP-1, DEEP-5:** the Telegram adapter stays unaware of the cap. Choosing the message to show stays in
  `PhotoUploadService`, and the copy in `OnboardingCopy` (see *Design of the interface change*).
- **TDD-2, TDD-8:** every criterion has a test named `AC<n> - …`. Copy and branch logic get unit tests. The Telegram
  round trip gets webhook tests in `TelegramPhotoUploadEndpointTest` against the migrated MySQL.
- **DOC-3:** update the KDoc of `PhotoSelectionEntity`, `PhotoUploadService` (class and `onPhoto`),
  `OnboardingCopy.photoUploadAcknowledgement` and `photoUploadCapNotice`. No `AGENTS.md` change.
- **OPS-1, PRIV-2:** no new log line. The existing ones log ids and outcome only, never message text, identity or
  chat ids.

## Review Focus

- **The edit must change the text every time.** Telegram refuses an edit whose text and buttons are unchanged, and
  the adapter then posts a new message. So every refused photo must increment `photoRefusedCount` before the reply is
  built. A refused photo that re-renders the same count brings the flood back.
- **Which message body.** The `Limit` branch picks the acknowledgement when `selection.photoAckCount > 0` and the cap
  notice otherwise. It must not pick by `photoAckMessageId`: after AC3's first refusal the id is set but the message
  on screen is the cap notice, so later edits must keep the cap notice's text.
- **The batch reset.** `onAction` resets `photoRefusedCount` with `photoAckMessageId` and `photoAckCount` when a
  listing is chosen again. Cancel and expiry delete the row, which resets everything.
- **The accepted-photo path** passes the batch's refused count, so a re-rendered acknowledgement keeps the paragraph
  (assumption in the story).
- **Concurrency.** A Telegram album arrives as close updates; the selection's `@Version` lock rejects a stale save.
  The `Limit` branch now saves the selection's count the way the `Added` branch already does. A lost race surfaces
  through the adapter's existing unavailable path, as for accepted photos. No retry is added.
- **The #841 test that pinned the old behaviour** (`TelegramPhotoUploadEndpointTest`
  `AC6 - an invalid file keeps the selection … acknowledges the cap with no 21st row`, its `overCap` part, and
  `PhotoUploadServiceTest` `AC6 - a photo sent at the cap stores nothing and returns the cap notice`) is updated to
  the new behaviour, not deleted silently: what it proves (nothing stored, the selection kept) stays asserted.
- **Prototype port:** only this story's three states and their hub links go into the standing prototype, never a
  whole-file copy of the PRD's `photos.html` or `index.html`.

## Design of the interface change (DEEP-5, DEEP-7)

`OnboardingCopy.photoUploadAcknowledgement(identity, added, total, listingId, partnerCentralUrl, refused = 0)` and
`OnboardingCopy.photoUploadCapNotice(identity, count, listingId, partnerCentralUrl, refused = 0)`: callers pass the
batch's refused count. At `0` the text is today's, byte for byte, so `onAction`'s cap notice and every existing
caller and test stay as they are. At `1` or more the message gains a final `\n\n`-separated paragraph. Both are pure
functions with no dependency. Their tests call them directly.

Weighed against:
- **A decorator** `photoUploadWithRefused(reply: ChatReply, refused: Int)` appending a paragraph to any reply.
  Rejected: it reaches into a built `ChatMessage`, would accept replies the line makes no sense on, and spreads the
  message's composition over two places.
- **A dedicated `photoUploadRefusedAcknowledgement(...)`.** Rejected: it duplicates the batch and total lines and
  their buttons (DRY-1).

`PhotoSelectionEntity.photoRefusedCount: Int = 0`: the photos refused at the cap in the current batch. Only
`PhotoUploadService` writes it.

## File Structure

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/photos.html` | add the three approved states (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | add their three hub links (Task 1) |
| `modules/ndopify-server/src/main/resources/db/migration/common/V<n>_0__photo-selection-refused-count.sql` | new: the column (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/PhotoSelectionEntity.kt` | `photoRefusedCount` (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/PhotoSelectionRepositoryTest.kt` | round-trip the column (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt` | `refused` parameter and paragraph (Task 3) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt` | copy tests (Task 3) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt` | `Limit` branch, accepted path, reset (Task 4) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadServiceTest.kt` | branch tests (Task 4) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadEndpointTest.kt` | webhook tests (Task 5) |

## Tasks

### Task 1: Port the approved prototype delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] Read the delta from the `bir` branch (`git fetch origin bir`, then
  `git show origin/bir:.bir/prd/004-telegram-property-onboarding/prototype/photos.html` and `…/index.html`).
- [ ] Copy the three `<section class="state" …>` blocks `limit-refused`, `limit-refused-album` and
  `limit-selected-refused` into the standing
  [`photos.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/photos.html)
  after its `limit-reached` section, with their links in the page's state list after the `limit-reached` link.
- [ ] Copy the three matching links into the standing
  [`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/index.html)
  after its `limit-reached` link.
- [ ] Bring nothing else from the PRD's files: a state or link another story added there stays out of this PR.
- [ ] Check: `grep -c 'data-screen-state="limit-refused' docs/prototype/server/telegram-onboarding/photos.html`
  prints `2` (the `limit-refused` and `limit-refused-album` sections), and
  `grep -c 'state=limit-selected-refused' docs/prototype/server/telegram-onboarding/index.html` prints `1`.

### Task 2: Store the batch's refused count on the selection

**Component:** `server`.

- [ ] Add the migration (next free version, DATA-3):

```sql
ALTER TABLE T_PHOTO_SELECTION ADD COLUMN photo_refused_count INT NOT NULL DEFAULT 0;
```

- [ ] Add the field after `photoAckCount` in `PhotoSelectionEntity`, and extend its KDoc ("… how many photos that
  batch has added and how many it refused at the 20-photo cap"):

```kotlin
    val photoAckCount: Int = 0,
    val photoRefusedCount: Int = 0,
```

- [ ] Test, in `PhotoSelectionRepositoryTest`: extend the existing round-trip test, or add
  `AC2 - a pending photo selection round-trips its refused count, 0 by default`. It saves a selection without the
  field, reads `0`, saves `photoRefusedCount = 5` and reads `5`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoSelectionRepositoryTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (needs the local MySQL).

### Task 3: The refused paragraph in the acknowledgement and the cap notice

**Component:** `server`.

- [ ] In `OnboardingCopy`, add the optional `refused` parameter to both functions and the private builder, next to
  `photoUploadTotalLine`. Keep lines within ktlint's 120 columns:

```kotlin
    fun photoUploadCapNotice(
        identity: String,
        count: Int,
        listingId: Long,
        partnerCentralUrl: String?,
        refused: Int = 0,
    ): ChatReply =
        ChatReply.one(
            ChatMessage(
                "$AJOUTER_DES_PHOTOS\n\n$identity (${photoRatio(count)}).\n\n$PHOTO_UPLOAD_CAP" +
                    photoUploadRefusedLine(refused),
                partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos") + photoUploadCancelButton(),
            ),
        )
```

```kotlin
    fun photoUploadAcknowledgement(
        identity: String,
        added: Int,
        total: Int,
        listingId: Long,
        partnerCentralUrl: String?,
        refused: Int = 0,
    ): ChatReply {
        // batch and buttons unchanged
        val text = "$batch\n\n${photoUploadTotalLine(total)}" + photoUploadRefusedLine(refused)
        return ChatReply.one(ChatMessage(text, buttons))
    }

    /** The refused-at-the-cap paragraph for [refused] photos of the batch, empty when none was refused. */
    private fun photoUploadRefusedLine(refused: Int): String = when {
        refused <= 0 -> ""
        refused == 1 -> "\n\n1 photo non enregistrée : limite de ${OnboardingRules.MAX_PHOTOS} photos atteinte."
        else -> "\n\n$refused photos non enregistrées : limite de ${OnboardingRules.MAX_PHOTOS} photos atteinte."
    }
```

- [ ] Update both KDocs: "[refused] photos refused at the cap in the batch add the paragraph *N photo(s) non
  enregistrée(s) : limite de 20 photos atteinte.*; 0 leaves the message unchanged."
- [ ] Tests, in `OnboardingCopyTest`, with the exact approved strings:
  - `AC1 - the acknowledgement at the cap gains the singular refused line and keeps its buttons`:
    `photoUploadAcknowledgement(identity, 1, 20, 203L, "https://npc.example", 1)` ends with
    `"\n\n1 photo non enregistrée : limite de 20 photos atteinte."`, buttons *Ouvrir Partner Central* and *Annuler*.
  - `AC2 - the refused line counts the batch's refused photos in the plural`: `added = 20, total = 20, refused = 5`
    gives the full three-paragraph text of the story's AC2 example.
  - `AC3 - the cap notice gains the refused line`: `photoUploadCapNotice(identity, 20, 197L, url, 2)` is today's cap
    notice text plus `"\n\n2 photos non enregistrées : limite de 20 photos atteinte."`.
  - `AC1 - no refused photo leaves the acknowledgement and the cap notice unchanged`: `refused = 0` equals the
    default call.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 4: Count the refusal and return it as the batch acknowledgement

**Component:** `server`.

- [ ] In `PhotoUploadService.onPhoto`, replace the `DraftPhotoUpload.Limit` branch:

```kotlin
            DraftPhotoUpload.Limit -> {
                val refused = selection.photoRefusedCount + 1
                selectionDao.save(selection.copy(photoRefusedCount = refused, modifiedAt = now()))
                val reply = if (selection.photoAckCount > 0) {
                    OnboardingCopy.photoUploadAcknowledgement(
                        label,
                        selection.photoAckCount,
                        OnboardingRules.MAX_PHOTOS,
                        listing.id!!,
                        tenant.partnerCentralUrl,
                        refused,
                    )
                } else {
                    OnboardingCopy.photoUploadCapNotice(
                        label,
                        OnboardingRules.MAX_PHOTOS,
                        listing.id!!,
                        tenant.partnerCentralUrl,
                        refused,
                    )
                }
                PhotoReply(reply, PhotoAcknowledgement(previousMessageId = selection.photoAckMessageId))
            }
```

- [ ] In the `DraftPhotoUpload.Added` branch, pass `selection.photoRefusedCount` as the acknowledgement's last
  argument.
- [ ] In `onAction`'s re-selection `selection.copy(...)`, add `photoRefusedCount = 0` next to `photoAckCount = 0`.
- [ ] Update the KDoc of the class ("… acknowledged as one batch message updated in place, which also counts the
  photos refused at the cap") and of `onPhoto` ("a photo at the cap keeps the selection, counts the refusal and
  returns the batch acknowledgement, or the cap notice when the batch accepted none, with the refused count").
- [ ] Tests, in `PhotoUploadServiceTest`. Replace #841's
  `AC6 - a photo sent at the cap stores nothing and returns the cap notice` with the first one below, keeping its
  "nothing stored, selection kept" assertions:
  - `AC1 - a photo refused at the cap updates the held acknowledgement with one refused photo`: a selection with
    `photoAckCount = 3, photoAckMessageId = 501L, photoRefusedCount = 0`, `Limit` → `PhotoReply(acknowledgement(…, 3,
    20, …, 1), PhotoAcknowledgement(501L))`, the saved selection has `photoRefusedCount = 1`, no delete.
  - `AC2 - each further refused photo increments the count on the same acknowledgement`: `photoRefusedCount = 4` →
    refused `5`, same `previousMessageId`.
  - `AC3 - a refusal with no accepted photo in the batch returns the cap notice as the first acknowledgement`:
    `photoAckCount = 0, photoAckMessageId = null` → `PhotoReply(capNotice(…, 1), PhotoAcknowledgement(null))`.
  - `AC3 - a later refusal keeps the cap notice and targets its recorded message`: `photoAckCount = 0,
    photoAckMessageId = 77L, photoRefusedCount = 1` → cap notice with `2`, `PhotoAcknowledgement(77L)`.
  - `AC5 - choosing a listing again resets the refused count with the batch`: `onAction` with a selection holding
    `photoRefusedCount = 3` saves `0`.
  - `AC2 - an accepted photo keeps the batch's refused line on the acknowledgement`: `Added(20)` with
    `photoRefusedCount = 2` → the acknowledgement with `refused = 2`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoUploadServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 5: Webhook tests through the Telegram endpoint

**Component:** `server` (MySQL needed).

- [ ] In `TelegramPhotoUploadEndpointTest`, add a helper next to `ackText` / `capText` building the refused paragraph
  from the approved copy, written as literals in the test (not by calling `OnboardingCopy`).
- [ ] Update #841's `AC6 - an invalid file keeps the selection and retries, and a listing at 20 photos acknowledges
  the cap with no 21st row`. Its `overCap` photo on listing 1003 (chosen at 20) now sends one message, the cap notice
  plus `1 photo non enregistrée : limite de 20 photos atteinte.`, records it as the selection's `photoAckMessageId`,
  and leaves `photoRefusedCount = 1`. Its "no 21st row, nothing stored" assertions stay.
- [ ] Add:
  - `AC1 - a photo past the cap edits the batch acknowledgement in place with one refused line and posts nothing`:
    fill a listing to 20 through the flow (or start from a seeded listing at 19 and send one), then send one more.
    `editedMessages()` holds the updated text with both buttons, no new message is sent, `listingImages` stays at 20.
  - `AC2 - further photos past the cap update the same message with the running count and never a second line`:
    send three refused photos. Each edit targets the same message id. The last text ends with
    `3 photos non enregistrées : limite de 20 photos atteinte.` and holds the paragraph once.
  - `AC3 - a listing chosen at the cap gets one message for its refused photos, then edits it`: choose listing 1003,
    send two photos. The first is sent and its id recorded; the second edits it to `2 photos non enregistrées …`.
  - `AC4 - a refused photo whose acknowledgement cannot be edited posts it anew and the next one edits the new
    message`: make the stubbed `editMessageText` throw for the held id. The refusal is sent as a new message, its id
    is recorded, and the next refusal edits that id.
  - `AC5 - re-choosing the listing restarts the refused count on a new acknowledgement`: after two refusals, tap the
    same listing again and send one photo. A new message is sent with `1 photo non enregistrée …`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramPhotoUploadEndpointTest,OnboardingTelegramCommandTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 6: Full verification

- [ ] `mvn -pl modules/ndopify-server antrun:run@ktlint-format`, then `mvn -pl modules/ndopify-server -am verify`
  (ktlint, the whole suite, the JaCoCo gate).

## QA

```yaml
- ac: AC1
  type: manual
  title: "One more photo at 20 updates the acknowledgement with 1 photo non enregistrée, no new message"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Create a fresh DRAFT listing: complete the onboarding (Location, Résidentiel, Appartement, the proposed city, a neighbourhood, Passer on rooms, bathrooms and area, Non meublé, Passer on Eau, Électricité and Accès, \"150K FCFA\", \"2\", \"1\", \"12 mois\", Maintenant, \"Test\", \"QA\", \"qa.848-ac1-<date and time>@exemple.test\", \"6 90 00 00 42\", Passer on photos, Confirmer)."
    - "Send /photos and choose the listing just created (0 photo / 20)."
    - "Send 20 photos as two albums of 10, and wait for the bot's acknowledgement to read 20 photos sur 20."
    - "Send one more photo."
  expect:
    - "No new bot message appears after the last photo."
    - "The bot's acknowledgement above now reads \"20 photos ajoutées à [bien].\", then \"20 photos sur 20 enregistrées. Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.\", then \"1 photo non enregistrée : limite de 20 photos atteinte.\""
    - "It still shows the buttons \"Ouvrir Partner Central\" and \"Annuler\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with the `limit-refused` state. Telegram's real edit-in-place is what TEST adds; the copy and the count are pinned by the AC1 tests."
- ac: AC2
  type: manual
  title: "An album crossing the limit ends as one message counting the refused photos"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Create a fresh DRAFT listing as in AC1, with the e-mail \"qa.848-ac2-<date and time>@exemple.test\"."
    - "Send /photos and choose the listing just created (0 photo / 20)."
    - "Send 25 photos at once (Telegram sends them as albums of 10, 10 and 5)."
    - "Wait until the bot stops updating its message."
  expect:
    - "The bot posted exactly one message for the 25 photos."
    - "It reads \"20 photos ajoutées à [bien].\", then \"20 photos sur 20 enregistrées. Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.\", then \"5 photos non enregistrées : limite de 20 photos atteinte.\""
    - "The \"non enregistrée(s)\" line appears once, with the buttons \"Ouvrir Partner Central\" and \"Annuler\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `limit-refused-album`. TEST adds Telegram's real album delivery: the photos arrive as separate updates close together. If the bot instead answers that the service is unavailable, report it with the time."
- ac: AC3
  type: manual
  title: "Photos sent to a listing already at 20 get one message, then update it"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Create a fresh DRAFT listing as in AC1, with the e-mail \"qa.848-ac3-<date and time>@exemple.test\"."
    - "Send /photos, choose it and send 20 photos as two albums of 10; then send /annuler."
    - "Send /photos and choose the same listing (20 photos / 20)."
    - "Send one photo, wait for the bot's answer, then send one more photo."
  expect:
    - "After choosing the listing, the bot shows the cap notice \"Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.\""
    - "After the first photo, the bot posts one new message: \"Ajouter des photos\", \"[bien] (20 photos / 20).\", the cap sentence, then \"1 photo non enregistrée : limite de 20 photos atteinte.\", with \"Ouvrir Partner Central\" and \"Annuler\"."
    - "After the second photo, no new message appears; that message now ends with \"2 photos non enregistrées : limite de 20 photos atteinte.\""
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `limit-selected-refused`."
- ac: AC4
  type: covered
  title: "A refused photo whose acknowledgement cannot be edited posts it anew"
  note: "The fallback is the adapter's existing edit-then-send delivery, pinned by the AC4 webhook test with a failing edit; on TEST a person cannot reliably delete the bot's message for the bot, so a script would not reach it."
- ac: AC5
  type: covered
  title: "Choosing a listing again, cancelling or expiry restarts the refused count"
  note: "The reset is the selection's own logic (re-selection resets the count, cancel and expiry delete the row), pinned by the AC5 service and webhook tests; nothing on TEST changes it."
```
