# Server end a /photos upload with Terminer instead of Annuler in the chat (#852) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #852 · **Epic:** #748 (PRD-004)

**Base:** fc24d3cd814408b60c85999d4019017d4271a3a4

**Builds on:** none

**Goal:** In the Telegram `/photos` (*Ajouter des photos*) flow, once at least one photo has been saved since the
listing was chosen, the cancel-slot button reads *Terminer* and the acknowledgement line says *Envoyez d'autres
photos, ou touchez Terminer.*; tapping *Terminer*, sending `/annuler` or tapping an earlier *Annuler* ends the
selection and replies *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir Partner Central*. With
no saved photo, the button stays *Annuler* and today's reply is kept.

**Architecture:** `modules/ndopify-server` only. `OnboardingCopy` gains the *Terminer* label, the new line, a shared
batch-line builder and the finish reply, and takes a `finishing` flag on the invalid/save-failed refusals.
`PhotoUploadService` keeps the single `PHOTO_UPLOAD_CANCEL` action token and decides finish vs cancel from the
selection's `photoAckCount`, through one private `finishOrCancel` used by both the button action and `/annuler`'s
`cancelCommand`. The story #852 prototype delta is ported into the standing prototype mirror. No `OnboardingActions`,
DTO, REST endpoint, web app, Flyway migration or Telegram adapter change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
Maven with ktlint and JaCoCo.

**Spec:** [story #852](https://github.com/wutsi/ndopify-mono/issues/852). Its enriched body is the design artifact:
context, proposed copy, acceptance criteria AC1–AC6, risks, assumptions and out of scope. `UI: yes` comes from
[PRD-004](../README.md) (status `ready`). The approved prototype delta is
[`prototype/photos.html`](../prototype/photos.html), [`prototype/index.html`](../prototype/index.html) and the design
note [`prototype/README.md`](../prototype/README.md) (assumption 16; approved 2026-12-22), plus the PRD §9 row
`Prototype delta, #852`. Copy the approved French strings verbatim. The sibling plans are the baseline:
[#841 (photos from the chat)](841-server-add-photos-to-a-draft-listing-from-the-chat.md),
[#848 (photos past the limit)](848-server-report-photos-past-the-limit-in-the-photos-acknowledg.md), and
[#851 (short chooser labels)](851-server-shorten-the-draft-listing-choices-in-the-chat.md), whose code is on the
base (merged in #859).

## Global Constraints

- **Scope (BIND-1, SOC-1, KISS-1, YAGNI-1):** `modules/ndopify-server` (the `onboarding` conversation and service
  packages and their tests) and this story's delta in the standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, Flyway script, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, PRD or `pom.xml` change. No change to the
  onboarding photo step (`/ajouter`), `/position`, `/photos` listing selection, order, binding, expiry, unsolicited
  guidance or any other message.
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package; every KDoc says what the class/method is for and the non-obvious rules (DOC-2, DOC-3).
- **One action token, one decision (KISS-1, DEEP-1, KISS-5):** the *Terminer* button and every earlier *Annuler*
  button keep `OnboardingActions.PHOTO_UPLOAD_CANCEL`; no new action token or adapter mapping. `PhotoUploadService`
  decides finish vs cancel from `selection.photoAckCount > 0` in one place, shared by `onAction` and `cancelCommand`.
- **One batch line, one cancel-slot button (DRY-1):** `OnboardingCopy.photoUploadBatchLine(identity, added)` builds
  *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* for both the acknowledgement and the finish reply.
  `OnboardingCopy.photoUploadCancelButton(label)` builds the cancel-slot button in both labels. `PHOTO_UPLOAD_MORE`
  is the single new line *Envoyez d'autres photos, ou touchez Terminer.*
- **The button rule (AC1, AC4, AC5):** after at least one photo has been saved in the current selection
  (`photoAckCount > 0`), the acknowledgement, the cap acknowledgement and the invalid/save-failed refusals show
  *Terminer*; before any saved photo, the chooser, the photo request, the 20-photo cap notice, the invalid/save-failed
  refusals and the cancelled reply keep *Annuler* and today's copy. The cap notice is only ever built with no accepted
  photo in the batch; it keeps *Annuler*.
- **The finish reply (AC2, AC3):** after at least one saved photo, tapping the button or sending `/annuler` deletes
  the selection without touching the listing or its images, and replies
  `OnboardingCopy.photoUploadFinished(identity, photoAckCount, listingId, partnerCentralUrl)`: the batch line with the
  listing's full chat identity and *Ouvrir Partner Central* to `{partnerCentralUrl}/listings/{id}/photos` only
  (omitted when the tenant has no URL). No total line, refused-at-cap paragraph or *Annuler* button.
- **Missing or foreign listing (assumption):** a selection whose listing is gone or another agent's is still
  discarded when finishing; the reply is the existing expired copy, never a summary or a leaked identity. Zero-photo
  cancel and the unsolicited-photo guidance are unchanged (AC4, AC6).
- **Tenancy and privacy (TEN-2, PRIV-2, PRIV-13, OPS-14):** reads stay in the caller's `TenantContext` and the
  agent's own listings; no new table, query or tenant predicate; no new log line, and the identity, message text,
  chat id, paths and bytes are never logged. The finish reply logs nothing.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has a unit or webhook test named
  `AC<n> - …` in this story's numbering; copy and branch logic get unit tests; the Telegram round trip gets webhook
  tests against the migrated MySQL. Update every existing assertion the new copy or button changes; keep its other
  assertions.
- **Prototype port (DS-1, DS-2, UX-4):** only the story #852 delta goes into the standing mirror. Never copy a whole
  PRD prototype file over the standing one: keep the standing #848 and #851 content (the three-command menu,
  `/ajouter` and `/annuler` copy), and number this story's assumption 17 there (the PRD note lacks #848's note and
  numbers it 16). The shared PRD prototype also carries stories #853/#854 deltas (the *Mes mandats* menu entry,
  `/add`/`/cancel`/`/done` commands, `finished-done`/`done-nothing` states): leave them out and add only the eight
  #852 states, with `finished-annuler` and `cancelled` on `/annuler`. Do not touch CSS, JS, `onboarding.html` or
  `position.html`.

## Review Focus

1. **Which messages carry *Terminer*.** Only the acknowledgement, the cap acknowledgement and the invalid/save-failed
   refusals after at least one saved photo. The chooser, sole chooser, photo request, 20-photo cap notice (no accepted
   photo yet), zero-photo invalid/save-failed, cancelled and expired replies keep *Annuler* or their own buttons.
2. **Both cancel paths finish.** `PhotoUploadService.onAction(PHOTO_UPLOAD_CANCEL)` and `cancelCommand` must both
   delete the selection and return the same finish reply after a saved photo; with no selection they keep today's
   outcomes (`onAction` returns the cancelled copy, `cancelCommand` returns null).
3. **The finish reply's shape.** Full listing identity, the photos accepted since the choice (`photoAckCount`, not the
   listing total), only *Ouvrir Partner Central* with the listing's photos path, omitted when the URL is blank; no
   total line, refused paragraph or *Annuler*. It never modifies the listing or its images.
4. **Refusals after a saved photo.** `photoUploadInvalid` and `photoUploadSaveFailed` default to *Annuler* so the
   zero-photo callers stay unchanged; `PhotoUploadService.onPhoto` passes `selection.photoAckCount > 0` on both the
   invalid and save-failure branches. The `Limit` branch's acknowledgement already carries *Terminer*; its cap notice
   (no accepted photo) carries *Annuler*.
5. **Missing or foreign listing at finish.** Selection deleted, expired copy returned, no null dereference and no
   identity looked up for another agent's or deleted listing.
6. **Refused photos at finish are not repeated.** Finishing after photos refused at the cap returns the batch line
   for the accepted photos only; the in-place acknowledgement already showed the refused paragraph.
7. **Prototype mirror drift.** The standing README carries #848 and #851 sections absent from the PRD note; merge
   only #852 changes and keep them. The shared PRD prototype also carries #853/#854's *Mes mandats* menu entry,
   `/add`/`/cancel`/`/done` commands and `finished-done`/`done-nothing` states: keep the standing `/annuler` copy and
   three-command menu, and add only #852's eight states. The standing `photos.html` ends at 28 states, with
   `index.html` links for the eight new states and the updated notes; no CSS/JS or other screen changes.

## Design of the interface change (DEEP-5, DEEP-7)

- **`OnboardingCopy.photoUploadFinished(identity: String, added: Int, listingId: Long, partnerCentralUrl: String?): ChatReply`**
  (new pure builder): returns one `ChatMessage` whose text is the batch line and whose buttons are
  `partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos")` (empty when the URL is blank). Unit tests
  call it directly.
- **`OnboardingCopy.photoUploadInvalid(finishing: Boolean = false)`** and
  **`OnboardingCopy.photoUploadSaveFailed(finishing: Boolean = false)`**: the existing refusals with the cancel-slot
  button labelled *Terminer* when `finishing` is true, *Annuler* otherwise. Default `false` keeps every existing
  caller and test byte for byte.
- **`OnboardingCopy.photoUploadAcknowledgement`**: keeps its signature; its cancel-slot button becomes *Terminer*
  (always after at least one saved photo). `OnboardingCopy.photoUploadCapNotice` keeps *Annuler*.
- **`OnboardingCopy.TERMINER = "Terminer"`** and the changed `PHOTO_UPLOAD_MORE`; private
  `photoUploadBatchLine(identity, added)`, `photoUploadCancelButton(label: String = ANNULER)` and
  `cancelSlotLabel(finishing)`.
- **`PhotoUploadService.finishOrCancel(agentId: Long, selection: PhotoSelectionEntity, tenant: TenantEntity): ChatReply`**
  (new private method): deletes the selection, returns the cancelled copy when `photoAckCount <= 0`, resolves the
  agent's listing or the expired copy, then builds `photoUploadFinished` from `identity.of(listing, tenant)` and
  `tenant.partnerCentralUrl`. `onAction`'s `PHOTO_UPLOAD_CANCEL` and `cancelCommand` both call it.

Weighed against:
- **A new `PHOTO_UPLOAD_FINISH` action token.** Rejected: it would touch `OnboardingActions` and the Telegram mapping
  for no gain, and would leave old *Annuler* buttons on earlier messages still needing the finish branch (AC3).
- **Deciding finish vs cancel in `OnboardingTelegramCommand` / callback handler.** Rejected: the adapter does not
  see the selection; the rule belongs to the service that owns it (DEEP-1, DRY-1).

## File Structure

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/photos.html` | story #852 delta, 28 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | new links and photo note (Task 1) |
| `docs/prototype/server/telegram-onboarding/README.md` | story #852 delta, assumption 17, keeping #848/#851 sections (Task 1) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt` | *Terminer*, new line, batch-line and finish builders (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt` | copy tests (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt` | `finishOrCancel`, cancel paths, refusal flag (Task 3) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadServiceTest.kt` | service branch tests (Task 3) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadEndpointTest.kt` | acknowledgement/button updates and new AC1–AC6 webhook tests (Task 4) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadErrorEndpointTest.kt` | save-failure-after-saved test and button updates (Task 4) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadIsolationEndpointTest.kt` | finish reply for tenant 2 (no URL) and button/copy updates (Task 4) |

## Tasks

### Task 1: Port story #852's prototype delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] Read the approved delta in the PRD prototype (`../prototype/photos.html`, `../prototype/index.html`,
  `../prototype/README.md`, on `bir` after publication or in the grooming worktree). The shared PRD prototype now
  also carries stories #853/#854 deltas (`mandates.html`, the *Mes mandats* menu entry, `/add`/`/cancel`/`/done`
  copy, `finished-done`/`done-nothing` states): bring only this story's #852 delta, keeping `/annuler` and the
  standing three-command menu.
- [ ] Apply only the story #852 changes to the standing
  [`photos.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/photos.html):
  - change `added`, `count`, `limit-reached`, `limit-refused` and `limit-refused-album` to the approved *Terminer*
    button, the line *Envoyez d'autres photos, ou touchez Terminer.* below 20 photos, and the approved state text;
  - add the eight new states `finished`, `finished-many`, `finished-annuler`, `finished-earlier-annuler`,
    `finished-cap`, `finished-cap-similar`, `invalid-after-saved`, `save-failed-after-saved` with their captions,
    hrefs and state-index links (`finished-annuler` and its caption/index label say `/annuler`; the shared PRD
    prototype's `/cancel` is story #854's delta); keep `invalid`, `save-failed`, `cancelled`, `expired`,
    `unsolicited-photo`, `limit-selected` and `limit-selected-refused` as approved (no saved photo: *Annuler*, the
    standing `cancelled` state keeping `/annuler`); add neither #854's `finished-done`/`done-nothing` states nor
    #853/#854's *Mes mandats* menu entry;
  - keep the standing `entry-partial` state and the #851 short chooser labels that #851 ported.
- [ ] Apply the #852 hub changes to the standing
  [`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/index.html):
  add the eight new state links and update the photo-upload note; keep the #848 and #851 hub links and notes.
- [ ] Merge the #852 sections into the standing
  [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/README.md)
  on top of the existing #848 and #851 sections: `photos.html` description and 28 states, state-switch flow, Flow 3,
  risk rows, screen table, copy, sample data, handoff links, UX-4 critique record and UX-5 note. Add the story #852
  assumption as **17** (the PRD note numbers it 16; keep the standing #848 assumption 15 and #851 assumption 16).
  Keep the #852 copy on `/annuler` and exclude the #853/#854 sections the shared PRD note now carries.
- [ ] Do not copy a whole PRD file over a standing file; do not bring in #853/#854's English `/add`/`/cancel`/`/done`
  commands, *Mes mandats* menu entry or `mandates.html`; do not touch `onboarding.html`, `position.html`, CSS, JS or
  any asset.
- [ ] Check:
  `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/photos.html` prints `28`;
  `grep -cE 'data-screen-state="(finished|invalid-after-saved|save-failed-after-saved)' docs/prototype/server/telegram-onboarding/photos.html`
  prints `8`; `grep -c 'Terminer' docs/prototype/server/telegram-onboarding/photos.html` prints at least `14`;
  `grep -c 'limit-refused' docs/prototype/server/telegram-onboarding/index.html` is still `>= 2`;
  `git diff --name-only` for this task names only the three prototype files.

### Task 2: Add the *Terminer* copy, batch-line builder and finish reply to `OnboardingCopy`

**Component:** `server`.

- [ ] In
  [`OnboardingCopy.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt):
  - add `const val TERMINER = "Terminer"` beside `ANNULER`;
  - change `const val PHOTO_UPLOAD_MORE = "Envoyez d'autres photos, ou touchez Terminer."`;
  - add the finish builder and the shared private helpers:

```kotlin
    /** The reply when the agent finishes a photo upload after at least one saved photo, with *Ouvrir Partner Central*. */
    fun photoUploadFinished(
        identity: String,
        added: Int,
        listingId: Long,
        partnerCentralUrl: String?,
    ): ChatReply = ChatReply.one(
        ChatMessage(
            photoUploadBatchLine(identity, added),
            partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos"),
        ),
    )

    private fun photoUploadBatchLine(identity: String, added: Int): String =
        if (added == 1) "Photo ajoutée à $identity." else "$added photos ajoutées à $identity."

    private fun cancelSlotLabel(finishing: Boolean): String = if (finishing) TERMINER else ANNULER
```

  - in `photoUploadAcknowledgement`, replace the inline batch line with `photoUploadBatchLine(identity, added)` and
    every `photoUploadCancelButton()` with `photoUploadCancelButton(TERMINER)`;
  - change the cancel-slot helper to `private fun photoUploadCancelButton(label: String = ANNULER): ChatButton` and
    return `ChatButton(label, action = OnboardingActions.PHOTO_UPLOAD_CANCEL)`;
  - give `photoUploadInvalid` and `photoUploadSaveFailed` the optional `finishing: Boolean = false` parameter and use
    `photoUploadCancelButton(cancelSlotLabel(finishing))`;
  - keep `photoUploadCapNotice`, `photoUploadPrompt`, `photoUploadChooser`, `photoUploadSole` and `photoUploadCancelled`
    on the default *Annuler* / unchanged copy;
  - update the affected KDocs (`photoUploadAcknowledgement`, `photoUploadInvalid`, `photoUploadSaveFailed`, class KDoc).
- [ ] In
  [`OnboardingCopyTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt):
  - migrate the acknowledgement expectations to *Envoyez d'autres photos, ou touchez Terminer.* and the *Terminer*
    button: `AC5 - photo upload acknowledgements name the listing and the updated total`,
    `AC1 - the acknowledgement at the cap gains the singular refused line and keeps its buttons` and
    `AC2 - the refused line counts the batch's refused photos in the plural`;
  - keep `AC4 - photo upload request and cap notice copy match the prototype`,
    `AC6 - photo upload refusal and cap messages match the prototype`, `AC7 - photo upload unsolicited and save-failed
    copy match the prototype` and `AC8 - photo upload cancelled expired and left-draft copy match the prototype`
    asserting *Annuler* / unchanged copy;
  - add the story #852 tests:

```kotlin
    @Test
    fun `AC1 - the acknowledgement after a saved photo shows Terminer and the new line`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val one = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 3, 203L, "https://npc.example").messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "3 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.",
            one.text,
        )
        assertEquals(
            listOf(ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            one.buttons,
        )
        assertEquals("Envoyez d'autres photos, ou touchez Terminer.", OnboardingCopy.PHOTO_UPLOAD_MORE)
    }

    @Test
    fun `AC2 - the finish reply names the listing with the batch count and only Ouvrir Partner Central`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val one = OnboardingCopy.photoUploadFinished(identity, 1, 203L, "https://npc.example").messages.single()
        assertEquals("Photo ajoutée à $identity.", one.text)
        assertEquals(
            listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/203/photos")),
            one.buttons,
        )
        assertTrue(one.emphasis.isEmpty())
        val many = OnboardingCopy.photoUploadFinished(identity, 5, 203L, "https://npc.example").messages.single()
        assertEquals("5 photos ajoutées à $identity.", many.text)
        val withoutUrl = OnboardingCopy.photoUploadFinished(identity, 2, 203L, null).messages.single()
        assertEquals("2 photos ajoutées à $identity.", withoutUrl.text)
        assertTrue(withoutUrl.buttons.isEmpty())
    }

    @Test
    fun `AC4 - the chooser request and cap notice keep Annuler without a saved photo`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val annuler = ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)
        val choice = ChatButton("n° 203 · 150K · Étienne · Bastos", action = OnboardingActions.photoUploadListing(203L))
        assertEquals(listOf(choice, annuler), OnboardingCopy.photoUploadChooser(listOf(choice)).messages.single().buttons)
        assertEquals(listOf(annuler), OnboardingCopy.photoUploadPrompt(identity, 2).messages.single().buttons)
        assertEquals(listOf(annuler), OnboardingCopy.photoUploadCapNotice(identity, 20, 203L, null).messages.single().buttons)
    }

    @Test
    fun `AC5 - refusals after a saved photo show Terminer`() {
        val terminer = ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)
        val invalid = OnboardingCopy.photoUploadInvalid(finishing = true).messages.single()
        assertEquals("Photo refusée : envoyez une image de 5 Mo au plus.", invalid.text)
        assertEquals(listOf(terminer), invalid.buttons)
        val failed = OnboardingCopy.photoUploadSaveFailed(finishing = true).messages.single()
        assertEquals("La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer.", failed.text)
        assertEquals(listOf(terminer), failed.buttons)
    }
```

  - add the new builders to `allCopy()` (`photoUploadFinished("Bien", 1, 1L, "https://npc.example")`,
    `photoUploadInvalid(finishing = true)`, `photoUploadSaveFailed(finishing = true)`) and `TERMINER` beside `ANNULER`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 3: Finish vs cancel in `PhotoUploadService`

**Component:** `server`.

- [ ] In
  [`PhotoUploadService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt):
  - in `onAction`, replace the `PHOTO_UPLOAD_CANCEL` branch with:

```kotlin
            OnboardingActions.PHOTO_UPLOAD_CANCEL -> selection?.let {
                finishOrCancel(agentId, it, tenant)
            } ?: OnboardingCopy.photoUploadCancelled()
```

  - replace `cancelCommand` with:

```kotlin
    fun cancelCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (expire(selection)) {
            return OnboardingCopy.photoUploadExpired()
        }
        val (_, tenant) = load(agentId)
        return finishOrCancel(agentId, selection, tenant)
    }

    /**
     * Ends [selection]: deletes it, then returns the finish summary when at least one photo was saved in the
     * selection (or the expired copy if its listing is missing or another agent's), and the cancelled copy otherwise.
     */
    private fun finishOrCancel(agentId: Long, selection: PhotoSelectionEntity, tenant: TenantEntity): ChatReply {
        selectionDao.delete(selection)
        if (selection.photoAckCount <= 0) return OnboardingCopy.photoUploadCancelled()
        val listing = listingDao.findById(selection.listingId).orElse(null)
            ?.takeIf { it.agent.id == agentId }
            ?: return OnboardingCopy.photoUploadExpired()
        return OnboardingCopy.photoUploadFinished(
            identity.of(listing, tenant),
            selection.photoAckCount,
            listing.id!!,
            tenant.partnerCentralUrl,
        )
    }
```

  - in `onPhoto`, pass `selection.photoAckCount > 0` to `OnboardingCopy.photoUploadSaveFailed(...)` in the catch and to
    `OnboardingCopy.photoUploadInvalid(...)` in the `DraftPhotoUpload.Invalid` branch;
  - update the class KDoc, `onAction` KDoc, `onPhoto` KDoc and `cancelCommand` KDoc to say the cancel action and
    `/annuler` finish a selection with a saved photo and show *Terminer* on refusals after one.
- [ ] In
  [`PhotoUploadServiceTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadServiceTest.kt):
  - update the existing expectations: the 20th-photo acknowledgement test's buttons become *Ouvrir Partner Central* +
    *Terminer* (rename its title to `…and Terminer`); `AC6 - an invalid photo keeps the selection and returns the
    refusal` expects `photoUploadInvalid(finishing = true)` (its selection has `photoAckCount = 1`); `AC7 - a failed
    save keeps the selection retryable and returns the save-failed reply` expects `photoUploadSaveFailed(finishing = true)`;
  - keep the zero-photo cancel tests (`AC8 - cancel discards an active selection without touching any listing and
    returns the cancelled copy`, `AC8 - the cancel button with no pending selection returns the cancelled copy and
    changes nothing`) green with `verifyNoInteractions(listingDao, listingImageService)`;
  - add the story #852 tests:

```kotlin
    @Test
    fun `AC2 - finishing after a saved photo ends the selection and replies with the batch count and Partner Central link`() {
        val held = selection(photoAckCount = 2, photoAckMessageId = 501L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.cancelCommand(AGENT_ID)

        assertEquals(
            OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 2, 1001L, "https://npc.example"),
            reply,
        )
        assertEquals("2 photos ajoutées à $RENTER_IDENTITY.", reply!!.messages.single().text)
        verify(selectionDao).delete(held)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC3 - the cancel action and cancelCommand after a saved photo finish the same way`() {
        val held = selection(photoAckCount = 1, photoAckMessageId = 501L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val expected = OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 1, 1001L, "https://npc.example")

        assertEquals(expected, service.onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL))
        assertEquals(expected, service.cancelCommand(AGENT_ID))
        verify(selectionDao, times(2)).delete(held)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC2 - finishing without a Partner Central URL omits the link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.cancelCommand(AGENT_ID)

        assertEquals(OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 1, 1001L, null), reply)
        assertTrue(reply!!.messages.single().buttons.isEmpty())
    }

    @Test
    fun `AC2 - finishing with a missing or foreign listing discards the selection with the expired copy`() {
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(1001L)
        assertEquals(OnboardingCopy.photoUploadExpired(), service.cancelCommand(AGENT_ID))

        doReturn(Optional.of(listing1001.copy(agent = otherAgent))).whenever(listingDao).findById(1001L)
        assertEquals(OnboardingCopy.photoUploadExpired(), service.cancelCommand(AGENT_ID))
        verify(selectionDao, times(2)).delete(held)
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC5 - an invalid photo before any saved photo keeps the Annuler refusal`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        stubSelection(selection(photoAckCount = 0))
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doReturn(DraftPhotoUpload.Invalid)
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadInvalid(finishing = false)), reply)
        assertEquals(
            listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            reply.reply.messages.single().buttons,
        )
    }

    @Test
    fun `AC5 - a save failure after a saved photo shows Terminer and keeps the selection`() {
        val photo = IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3)
        val held = selection(photoAckCount = 1, photoAckMessageId = 9000L)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        doThrow(RuntimeException("storage down"))
            .whenever(listingImageService).addDraftPhotoForAgent(1001L, AGENT_ID, photo.bytes, 3L)

        val reply = service.onPhoto(AGENT_ID, photo)

        assertEquals(PhotoReply(OnboardingCopy.photoUploadSaveFailed(finishing = true)), reply)
        assertEquals(
            listOf(ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            reply.reply.messages.single().buttons,
        )
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC6 - after finishing a photo without a chosen listing gets the unsolicited guidance`() {
        val held = selection(photoAckCount = 1)
        stubSelection(held)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)
        service.cancelCommand(AGENT_ID)
        stubSelection(null)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = byteArrayOf(1, 2, 3), declaredSize = 3))

        assertEquals(PhotoReply(OnboardingCopy.photoUploadUnsolicited()), reply)
        verifyNoInteractions(listingImageService)
    }
```

- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoUploadServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 4: Update and extend the Telegram webhook tests

**Component:** `server` (MySQL needed).

- [ ] In
  [`TelegramPhotoUploadEndpointTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadEndpointTest.kt):
  - change `MORE_TEXT` to `"Envoyez d'autres photos, ou touchez Terminer."`;
  - add `private fun finishButton() = TelegramButton("Terminer", callbackData = "onb:photo-upload-cancel")` beside
    `cancelButton()`;
  - switch the expected button on every acknowledgement after an accepted photo from `cancelButton()` to
    `finishButton()` — `AC5 - sending photos attaches…`, `AC5 - re-choosing…`, the `AC1`/`AC2` refused-at-cap edits and
    the acceptance of the 20th photo; keep `cancelButton()` on every cap notice with no accepted photo (the at-cap
    choice, refused-at-cap notice after a listing at 20, etc.) and on the chooser/request/invalid-before-photo tests;
  - add the story #852 webhook tests:

```kotlin
    @Test
    fun `AC1 - the acknowledgement after a saved photo shows Terminer and the new line`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)

        val added = upload(CHAT_ID, "term-1", "photos/term-1.png", png)

        assertEquals(1, added.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), added.single().text)
        assertTrue(added.single().text.endsWith("Envoyez d'autres photos, ou touchez Terminer."))
        assertEquals(listOf(finishButton()), added.single().buttons)
    }

    @Test
    fun `AC2 - tapping Terminer after a saved photo ends the selection and replies with the photo count and Partner Central link`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "term-photo", "photos/term-photo.png", png)

        val finished = tap(CHAT_ID, "onb:photo-upload-cancel")

        assertEquals(1, finished.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", finished.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            finished.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
        assertNoEmailSent()
    }

    @Test
    fun `AC3 - annuler and an earlier annuler action after a saved photo finish the same way`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "command-photo", "photos/command-photo.png", png)

        val fromCommand = sendText(CHAT_ID, "/annuler")

        assertEquals(1, fromCommand.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", fromCommand.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            fromCommand.single().buttons,
        )
        assertNull(photoSelection())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        upload(CHAT_ID, "button-photo", "photos/button-photo.png", png)
        val fromButton = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", fromButton.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            fromButton.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(4, listingImages(1001L).size)
    }

    @Test
    fun `AC4 - without a saved photo the chooser prompt and limit notice keep Annuler and cancel with today's reply`() {
        val chooser = sendText(CHAT_ID, "/photos")
        assertEquals(cancelButton(), chooser.single().buttons.last())
        val chooserCancelled = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals(CANCELLED_TEXT, chooserCancelled.single().text)
        assertEquals(listOf(addPhotosButton()), chooserCancelled.single().buttons)
        assertNull(photoSelection())

        val prompt = tap(CHAT_ID, "onb:photo-upload-listing:1001")
        assertEquals(listOf(cancelButton()), prompt.single().buttons)
        val promptCancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(CANCELLED_TEXT, promptCancelled.single().text)
        assertNull(photoSelection())

        val atCap = tap(CHAT_ID, "onb:photo-upload-listing:1003")
        assertEquals(cancelButton(), atCap.single().buttons.last())
        val capCancelled = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals(CANCELLED_TEXT, capCancelled.single().text)
        assertNull(photoSelection())
    }

    @Test
    fun `AC5 - an invalid file after a saved photo shows Terminer and keeps the selection`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "saved-before-pdf", "photos/saved-before-pdf.png", png)
        val pdf = "%PDF-1.7 not an image".toByteArray()
        stubTelegramDownload("pdf-after", "files/dossier-after.pdf", pdf.size.toLong(), pdf)

        val refused = sendDocumentMessage(CHAT_ID, "pdf-after", "dossier-after.pdf", pdf.size.toLong())

        assertEquals(1, refused.size)
        assertEquals(INVALID_TEXT, refused.single().text)
        assertEquals(listOf(finishButton()), refused.single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(1, selection.photoAckCount)
        assertEquals(3, listingImages(1001L).size)
    }

    @Test
    fun `AC6 - a photo sent after finishing is not saved and gets the unsolicited guidance`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "finish-photo", "photos/finish-photo.png", png)
        tap(CHAT_ID, "onb:photo-upload-cancel")
        assertNull(photoSelection())

        val stray = upload(CHAT_ID, "after-finish", "photos/after-finish.png", png)

        assertEquals(1, stray.size)
        assertEquals(UNSOLICITED_TEXT, stray.single().text)
        assertEquals(listOf(addPhotosButton()), stray.single().buttons)
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
    }
```

- [ ] In
  [`TelegramPhotoUploadErrorEndpointTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadErrorEndpointTest.kt):
  update `MORE_TEXT` to the new line, add `finishButton()`, switch the retried acknowledgement's button to
  `finishButton()`, keep the first (zero-photo) save-failure assertion on `cancelButton()`, and add:

```kotlin
    @Test
    fun `AC5 - a save failure after a saved photo shows Terminer and keeps the selection`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        stubTelegramDownload("before-fail", "photos/before-fail.png", png.size.toLong(), png)
        val seed = sendPhotoMessage(CHAT_ID, "before-fail", png.size.toLong())
        assertEquals(1, seed.size)
        doThrow(IllegalStateException("storage down"))
            .whenever(listingImageService).addDraftPhotoForAgent(eq(1001L), eq(20L), anyOrNull(), any())
        stubTelegramDownload("after-fail", "photos/after-fail.png", png.size.toLong(), png)

        val failed = sendPhotoMessage(CHAT_ID, "after-fail", png.size.toLong())

        assertEquals(1, failed.size)
        assertEquals(SAVE_FAILED_TEXT, failed.single().text)
        assertEquals(listOf(finishButton()), failed.single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(1, selection.photoAckCount)
        assertEquals(3, listingImages(1001L).size)
    }
```

  (add the `doThrow` import). The error test's first test name keeps `with Annuler` because its failure happens before
  any saved photo.
- [ ] In
  [`TelegramPhotoUploadIsolationEndpointTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadIsolationEndpointTest.kt):
  update `MORE_TEXT`, add `finishButton()`, expect `finishButton()` on tenant 2's acknowledgement, and change its
  `/annuler` after that saved photo to expect `Photo ajoutée à $TENANT2_IDENTITY.` with no buttons (tenant 2 has no
  Partner Central URL) and the selection deleted; keep tenant 1's selection unchanged and the second `/annuler`
  (no selection) empty.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramPhotoUploadEndpointTest,TelegramPhotoUploadErrorEndpointTest,TelegramPhotoUploadIsolationEndpointTest,OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 5: Full verification

- [ ] `mvn -pl modules/ndopify-server antrun:run@ktlint-format`, then
  `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite, the JaCoCo gate; needs local MySQL and
  GreenMail as noted in the profile).
- [ ] Re-check the copy and prototype counts:
  `grep -R "ou /annuler pour terminer" modules/ndopify-server/src docs/prototype/server/telegram-onboarding/photos.html docs/prototype/server/telegram-onboarding/index.html`
  prints nothing (the design note may quote the replaced #841 line); `grep -R "Terminer" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
  finds the label, the new line and the finish builder;
  `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/photos.html` prints `28`;
  `git status --porcelain` names only the files in the File Structure table (and no `.bir/` record).

## QA

```yaml
- ac: AC1
  type: manual
  title: "The acknowledgement after a saved photo shows Terminer and the new line"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing: send /ajouter and complete the onboarding (Location, Résidentiel, Appartement, the proposed city, a neighbourhood, Passer on rooms, bathrooms and area, Non meublé, Passer on Eau, Électricité and Accès, \"150K FCFA\", \"2\", \"1\", \"12 mois\", Maintenant, \"Test\", \"QA\", \"qa.852-ac1-<date and time>@exemple.test\", \"6 90 00 00 42\", Passer on photos, Confirmer)."
    - "Send /photos, choose the listing just created, and send one image."
    - "Read the bot's acknowledgement message and its button."
  expect:
    - "The acknowledgement reads \"Photo ajoutée à [bien].\" then \"N photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.\" (one photo total: \"1 photo sur 20 enregistrée. Envoyez d'autres photos, ou touchez Terminer.\")."
    - "Its button reads \"Terminer\" instead of \"Annuler\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with the `added` state (or `count` after an album); TEST adds Telegram's real in-place edit of the acknowledgement."
- ac: AC2
  type: manual
  title: "Tapping Terminer replies with the photos added and the listing, opening Partner Central"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing as in AC1 with the e-mail \"qa.852-ac2-<date and time>@exemple.test\"."
    - "Send /photos, choose the listing just created, send two images, and tap \"Terminer\" on the acknowledgement."
    - "Read the bot's reply and tap \"Ouvrir Partner Central\"."
  expect:
    - "The bot replies \"2 photos ajoutées à [bien].\"."
    - "The reply has an \"Ouvrir Partner Central\" button and no \"Annuler\" button."
    - "Tapping it opens the listing's photos page and the two photos added are shown there."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with the `finished-many` state; the reply names the photos accepted since the choice."
- ac: AC3
  type: manual
  title: "/annuler or an earlier Annuler button after a saved photo finishes the same way"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Create a fresh DRAFT listing as in AC1 with the e-mail \"qa.852-ac3-<date and time>@exemple.test\"."
    - "Send /photos, choose the listing just created, send one image, and send /annuler."
    - "Repeat: send /photos, choose the same listing, send one image, and tap the \"Annuler\" button on the photo request message above."
  expect:
    - "Both replies read \"Photo ajoutée à [bien].\" with \"Ouvrir Partner Central\" and no \"Annuler\" button."
    - "The tapped earlier message no longer shows its keyboard, and the listing still has the added photos."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `finished-annuler` and `finished-earlier-annuler`."
- ac: AC4
  type: covered
  title: "Without a saved photo the chooser, request and limit notice keep Annuler and today's reply"
  note: "The zero-photo labels and the cancelled reply are pinned by OnboardingCopyTest, PhotoUploadServiceTest and the Telegram webhook tests; TEST adds no different path for a selection with no saved photo."
- ac: AC5
  type: covered
  title: "A refusal after a saved photo shows Terminer"
  note: "The invalid, save-failure and limit-reached branches after a saved photo are pinned by OnboardingCopyTest, PhotoUploadServiceTest and the Telegram webhook tests, including the acknowledgement updated at the 20-photo cap."
- ac: AC6
  type: covered
  title: "A photo sent after finishing is not saved and gets today's guidance"
  note: "The unsolicited-photo guidance after a finished selection is pinned by PhotoUploadServiceTest and the Telegram webhook test, with the listing's photo rows and stored files unchanged."
```
