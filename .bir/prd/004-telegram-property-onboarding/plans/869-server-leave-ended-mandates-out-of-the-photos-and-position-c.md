# Server leave ended mandates out of the /photos and /position choices (#869) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #869 (bug) · **Epic:** #748 (PRD-004)

**Base:** ec89e93a27bbe7edff3e8b01c2e874a07aabbe3b

**Builds on:** #854 ([use English names for the bot's mandate commands](854-server-use-english-names-for-the-bot-s-mandate-commands.md))

**Goal:** The bot's `/photos` and `/position` offer and write only draft listings whose mandate has not ended, and tell
the agent when the mandate of the property they chose has ended.

**Architecture:** `modules/ndopify-server` only, plus this story's delta in the standing prototype. "Ended" is defined
once, on `MandateEntity`. `ListingEntity.isOpenDraftOf(agentId)` is the one question both choosers, both taps and the
position write ask. The photo write answers with a new outcome, `DraftPhotoUpload.MandateEnded`, checked before the
file is stored and again under the listing lock.

**Tech Stack:** Kotlin, Spring Boot 4, JPA/Hibernate, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven.

**Spec:** [story #869](https://github.com/wutsi/ndopify-mono/issues/869), AC1 to AC5. Approved prototype: state
`mandate-ended` of [`photos.html`](../prototype/photos.html) and [`position.html`](../prototype/position.html).

## Global Constraints

- **Scope (BIND-1, YAGNI-1, SOC-1):** no DTO, endpoint, Flyway script, web app, demo mock, `AGENTS.md`, `GLOSSARY.md` or
  PRD change. A DRAFT listing keeps its status when its mandate ends.
- **Ended (DRY-1):** a mandate is ended when CLOSED or CANCELLED; any other status is not, `UNKNOWN` included.
- **Copy (DOC-4), verbatim, `[bien]` being the listing's full identity (`DraftListingIdentity.of`):**
  - *Le mandat du bien [bien] est terminé. Cette photo n'a pas été enregistrée. Envoyez /photos pour choisir un autre
    bien.* with the button *Ajouter des photos*;
  - *Le mandat du bien [bien] est terminé. La position n'a pas été enregistrée. Envoyez /position pour choisir un autre
    bien.* with the button *Capturer la position d'un bien*.
- **Unchanged replies:** the no-draft reply; the left-draft and expired replies for a listing that left DRAFT, whether
  or not its mandate has ended; the finish reply of *Terminer*, `/cancel` and `/done` for photos already saved.
- **Tenancy and privacy (TEN-2, PRIV-2):** no tenant predicate and no new log line.
- **Tests (TDD-2, TDD-8):** each `AC<n>` test is named `AC<n> - …`.
- **#854:** it adds `doneCommand` to both services and moves command names in the copy; nothing here depends on their
  bodies. This story needs only its prototype port (30 and 19 states, assumption 19).

## Review Focus

1. **The mandate ends while the photo is being stored.** The check under the lock must see it, delete the stored file
   and insert no row (Task 3, `ListingImageServiceTest`).
2. **Both ends count.** CANCELLED and CLOSED are each refused (Tasks 2 and 3).
3. **An album sent after the mandate ended.** Telegram delivers one update per photo: the first gets the new reply and
   clears the selection, and each later one gets today's *Sélectionnez d'abord un bien* reply. This is accepted, and is
   what already happens for a listing that left draft.
4. **A mandate that ends between the pin's check and its write.** `updatePositionForAgent` returns null and the reply is
   today's expired copy. Nothing is saved; the window is milliseconds, so no extra outcome is added (KISS-1).
5. **Remaining inline `CLOSED`/`CANCELLED` pairs** in `MandateService`, `MandateDocumentService` and `ListingService`
   are existing code and stay.

## Design of the interface change (DEEP-5, DEEP-7)

- **`MandateEntity.ENDED: Set<MandateStatus>`** (companion) and **`MandateEntity.hasEnded(): Boolean`**. The `visit`
  domain already has the same set, which `listing` may not import; it now reads this one.
- **`ListingEntity.isOpenDraftOf(agentId: Long): Boolean`**: own, DRAFT and mandate not ended. Pure, tested directly.
- **`DraftPhotoUpload.MandateEnded`**: the caller learns the reason without a second read. `onPhoto` therefore needs no
  check of its own.
- Rejected: a `…MandateStatusNotIn` repository query. It would filter only the choosers and leave the taps and writes
  with their own rule; an agent has few drafts, and each one's mandate is already loaded for its label.
- Rejected: changing the listing's status when its mandate ends (out of scope).

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify`, `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/photos.html`, `position.html`, `index.html`, `README.md` | the `mandate-ended` delta (Task 1) |
| `<main>/mandate/server/domain/MandateEntity.kt` | `ENDED`, `hasEnded()` (Task 2) |
| `<main>/visit/server/domain/VisitStatuses.kt` | `ENDED_MANDATE_STATUSES = MandateEntity.ENDED` (Task 2) |
| `<main>/listing/server/domain/ListingEntity.kt` | `isOpenDraftOf` (Task 2) |
| `<main>/onboarding/server/service/PhotoUploadService.kt`, `PositionCaptureService.kt` | choosers and taps (Task 2), replies (Task 3) |
| `<main>/listing/server/service/DraftPhotoUpload.kt`, `ListingImageService.kt`, `ListingService.kt` | write guards (Task 3) |
| `<main>/onboarding/server/conversation/OnboardingCopy.kt` | two replies (Task 3) |
| `<test>/listing/server/domain/ListingEntityTest.kt` | new (Task 2) |
| `<test>/listing/server/service/ListingImageServiceTest.kt`, `ListingServiceTest.kt` | write guards (Task 3) |
| `<test>/onboarding/server/endpoint/TelegramPhotoUploadEndpointTest.kt`, `TelegramPositionCaptureEndpointTest.kt` | AC1 to AC4 (Tasks 2 and 3) |

## Tasks

### Task 1: Port the approved delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] From the PRD prototype, copy only this story's delta (PRD §9 row *Prototype delta, #869*): in `photos.html` the
  `<section>` `mandate-ended`, right after `left-draft`, and its state-index link; in `position.html` the same, right
  before `expired`; in `index.html` the two *Mandat terminé* links and the two notes naming the ended mandate; in
  `README.md` the passages marked `story #869`, with the counts 31 and 20. The design note's assumption 19 becomes
  **20** here, because #854 takes 19. Never copy a whole file over the standing one.
- [ ] Check: `grep -c 'data-screen-state=' photos.html position.html` (in that folder) prints 31 and 20, and
  `git diff --name-only` lists only those four files.
- [ ] Commit: `docs(prototype): port the ended-mandate chat states`.

### Task 2: Offer only drafts whose mandate has not ended

**Module:** `ndopify-server`. **Produces:** `MandateEntity.hasEnded()`, `ListingEntity.isOpenDraftOf(agentId)`.

- [ ] **Failing unit test**, `ListingEntityTest`:

  ```kotlin
  private val draft = ListingEntity(id = 1L, agent = AgentEntity(id = 20L), status = ListingStatus.DRAFT)

  @Test
  fun `AC5 - a draft stays open to its agent on every mandate status but closed and cancelled`() {
      val open = MandateStatus.entries.filter {
          draft.copy(mandate = MandateEntity(status = it)).isOpenDraftOf(20L)
      }
      assertEquals(MandateStatus.entries - setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED), open)
  }
  ```

  and one test that another agent's draft and a PUBLISHED listing are not open.
- [ ] **Failing endpoint tests** in both Telegram endpoint test classes, on the existing fixtures (agent 20's drafts
  1001, 1002 and 1003 are on mandates 203, 208 and 197). End a mandate with
  `jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", status, id)`. For `/photos` and `/position` alike:
  - `AC1`: 208 CANCELLED and 197 CLOSED, then the command: the buttons' callback data are exactly listing 1001 and the
    cancel button (`onb:photo-upload-listing:1001`, `onb:photo-upload-cancel`; `onb:position-listing:1001`,
    `onb:position-cancel`);
  - `AC2`: all three ended: the text is `NO_DRAFT_TEXT` for photos, `OnboardingCopy.POSITION_EMPTY` for position;
  - `AC3`: 203 CANCELLED, then a tap on listing 1001: no message is sent and there is no selection row.
- [ ] Run them and see AC1, AC2 and AC3 fail (the unit test does not compile yet).
- [ ] Add to `MandateEntity` a companion `val ENDED = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)` and
  `fun hasEnded(): Boolean`; point `VisitStatuses.ENDED_MANDATE_STATUSES` at it.
- [ ] Add `fun isOpenDraftOf(agentId: Long): Boolean` to `ListingEntity`; its KDoc says a DRAFT listing stays DRAFT when
  its mandate ends, so the status alone doesn't tell.
- [ ] In both services, `start` keeps only `isOpenDraftOf(agentId)` listings before sorting, and the listing tap in
  `onAction` uses it in place of its agent and DRAFT check. Update both class KDocs and the `start`/`onAction` KDocs:
  "DRAFT listings" becomes DRAFT listings whose mandate has not ended.
- [ ] Run, expect green:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingEntityTest,TelegramPhotoUpload*Test,TelegramPositionCapture*Test,PhotoUploadServiceTest,PositionCaptureServiceTest,Visit*Test' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] Commit: `fix(server): leave ended mandates out of the chat's draft choices`.

### Task 3: Refuse a photo or a position once the mandate has ended

**Module:** `ndopify-server`. **Consumes:** Task 2. **Produces:** `DraftPhotoUpload.MandateEnded`,
`OnboardingCopy.photoUploadMandateEnded(identity: String): ChatReply`,
`OnboardingCopy.positionMandateEnded(identity: String): ChatReply`.

- [ ] **Failing tests:**
  - `ListingImageServiceTest`, `AC4`: a draft on a CLOSED, then a CANCELLED mandate returns `MandateEnded`, with no
    `storage.store` and no `dao.save`;
  - `ListingImageServiceTest`, `AC4`: `findById` returns an open draft and `findByIdForUpdate` one whose mandate is
    CANCELLED: returns `MandateEnded`, the stored path is deleted, no `dao.save`;
  - `ListingServiceTest`, `AC4`: `updatePositionForAgent` on a draft whose mandate is CANCELLED returns null, no save;
  - `TelegramPhotoUploadEndpointTest`, `AC4`: tap 1001, end mandate 203, send a photo: one message with the exact copy
    for `ETIENNE_IDENTITY` and the *Ajouter des photos* button, no selection row, still 26 rows in `T_LISTING_IMAGE`,
    nothing stored under `listings/1001/images`;
  - `TelegramPositionCaptureEndpointTest`, `AC4`: the same with a location: exact copy, *Capturer la position d'un
    bien* button, no selection row, `assertNoListingPositionChanged()`.
- [ ] Run them and see them fail.
- [ ] Add `data object MandateEnded : DraftPhotoUpload`. In `ListingImageService`, replace both eligibility checks of
  `addDraftPhotoForAgent` with one private helper, called on the unlocked read and on the locked one:

  ```kotlin
  // Null when the agent may add a photo to the listing
  private fun refusal(listing: ListingEntity?, agentId: Long): DraftPhotoUpload? = when {
      listing == null || listing.agent.id != agentId || listing.status != ListingStatus.DRAFT ->
          DraftPhotoUpload.NotEligible
      listing.mandate.hasEnded() -> DraftPhotoUpload.MandateEnded
      else -> null
  }
  ```

  The existing deletion of the stored file for any outcome but `Added` covers the new one. Update the KDoc's check order.
- [ ] `ListingService.updatePositionForAgent`: use `isOpenDraftOf(agentId)` for its refusal; update its KDoc.
- [ ] Add the two `OnboardingCopy` builders with the copy of *Global Constraints*, each with its flow's restart button.
- [ ] `PhotoUploadService.onPhoto`: on `MandateEnded`, delete the selection and return the photo reply.
  `PositionCaptureService.onPin`: after the left-draft check, when `listing.mandate.hasEnded()`, delete the selection
  and return the position reply. Update both KDocs.
- [ ] Run, expect green: Task 2's command with `ListingImageServiceTest,ListingServiceTest,OnboardingCopyTest` added,
  then `mvn -pl modules/ndopify-server -am verify`.
- [ ] Commit: `fix(server): refuse a chat photo or position once the mandate has ended`.

## QA

```yaml
- ac: AC1
  type: manual
  title: A listing whose mandate was cancelled is offered by neither /photos nor /position
  as: a verified agent linked to the TEST bot
  start: "server: the private Telegram chat with the TEST bot, with a draft listing on a mandate in progress"
  steps:
    - In Partner Central, cancel that listing's mandate.
    - Send /photos to the bot.
    - Send /position to the bot.
  expect:
    - The listing is offered in neither reply.
  note: The bug's own failing check, derived from the code. Use a throwaway mandate added from the chat; cancelling it is final.
- ac: AC2
  type: covered
  title: With every draft on an ended mandate, the bot says there is no draft listing
  note: The reply is existing copy chosen by one filter; TEST changes nothing about it.
- ac: AC3
  type: covered
  title: Tapping an earlier choice after the mandate ended selects nothing
  note: One check in the server decides it, tested through the webhook endpoint.
- ac: AC4
  type: manual
  title: A photo or a location sent after the mandate ended is refused with the reason
  as: a verified agent linked to the TEST bot
  start: "server: the private Telegram chat with the TEST bot, with two draft listings A and B on mandates in progress"
  steps:
    - Send /photos to the bot and tap listing A.
    - In Partner Central, cancel listing A's mandate.
    - Send one photo to the bot.
    - Send /position to the bot and tap listing B.
    - In Partner Central, cancel listing B's mandate.
    - Send a location to the bot.
  expect:
    - After the photo, the bot replies "Le mandat du bien … est terminé. Cette photo n'a pas été enregistrée. Envoyez /photos pour choisir un autre bien.", naming listing A, with the button "Ajouter des photos".
    - After the location, the bot replies "Le mandat du bien … est terminé. La position n'a pas été enregistrée. Envoyez /position pour choisir un autre bien.", naming listing B, with the button "Capturer la position d'un bien".
  prototype: .bir/prd/004-telegram-property-onboarding/prototype/photos.html
  note: The location reply is on prototype/position.html, same state (mandate-ended). Use throwaway mandates; cancelling is final.
- ac: AC5
  type: covered
  title: A draft whose mandate has not ended works as before
  note: The existing photo and position tests cover it, plus a unit test over every mandate status.
```
