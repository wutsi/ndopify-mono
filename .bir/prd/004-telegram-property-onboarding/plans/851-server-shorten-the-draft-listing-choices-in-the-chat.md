# Server shorten the draft listing choices in the chat (#851) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #851 · **Epic:** #748 (PRD-004)

**Base:** 08c1dd5d11fd7f59e806cf4f68d30b0f9641b388

**Builds on:** none

**Goal:** Shorten the listing-choice buttons of every Telegram mandate selector. In `/photos` (*Ajouter des photos*)
and `/position` (*Capturer la position d'un bien*), each draft listing's choice button shows only the four details
`n° <mandate number> · <compact price> · <owner first name> · <neighbourhood>` — no property type, no *mandat*, no
owner last name, no photo count, no currency, no `/ mois` and no position status. Missing optional details are
omitted with their separator; the mandate number is always shown. The sole-listing bodies and every message after a
tap keep the full identity and their photo count or position status. The server sends the label as plain text; the
Telegram client controls the button font weight (no Bot API option).

**Architecture:** `modules/ndopify-server` only. A new pure `DraftListingChoiceLabel` formats the short label from
already-resolved fragments. `DraftListingIdentity` gains `labels(listing, tenant)` returning both the unchanged full
`identity` and the short `choiceLabel`, resolving the tenant formatter, location and customer once; `of` delegates to
it. `PhotoUploadService` and `PositionCaptureService` use `labels.choiceLabel` for chooser buttons and keep `of` /
`labels.identity` for every other message. `PositionListingLabel.choiceLabel` and
`OnboardingCopy.photoUploadChoiceLabel` are removed; position status stays in the sole body, pin request and
confirmations. The story #851 prototype delta is ported into the standing prototype mirror. No DTO, REST endpoint,
web app, Flyway migration or Telegram adapter change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
Maven with ktlint and JaCoCo.

**Spec:** [story #851](https://github.com/wutsi/ndopify-mono/issues/851). Its enriched body is the design artifact:
context, proposed display, acceptance criteria AC1–AC8, risks, assumptions and out of scope. `UI: yes` comes from
[PRD-004](../README.md) (status `ready`). The approved prototype delta is
[`prototype/photos.html`](../prototype/photos.html), [`prototype/position.html`](../prototype/position.html),
[`prototype/index.html`](../prototype/index.html), [`prototype/assets/css/chat.css`](../prototype/assets/css/chat.css)
and the design note [`prototype/README.md`](../prototype/README.md) (assumption 15; user approved 2026-12-22 with
the non-bold preview and the same format for `/position`), plus the PRD §9 row `Prototype delta, #851`. Copy the
approved French strings verbatim. The sibling plans are the baseline:
[#841 (photos from the chat)](841-server-add-photos-to-a-draft-listing-from-the-chat.md),
[#848 (report photos past the limit)](848-server-report-photos-past-the-limit-in-the-photos-acknowledg.md) and
[#753 (position capture)](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md), whose code is
already on the base.

## Global Constraints

- **Scope (BIND-1, SOC-1, KISS-1, YAGNI-1):** `modules/ndopify-server` (the `onboarding` conversation and service
  packages and their tests) and this story's delta in the standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, Flyway script, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, PRD or `pom.xml` change. No change to
  `/position` pin capture, selections, expiry, cancellation, ordering, callback actions or error paths; no change to
  the onboarding conversation or any message other than the two choosers' choice buttons.
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package; every KDoc says what the class/method is for and the non-obvious rules (DOC-2, DOC-3).
- **One short label, one resolver (DRY-1, DEEP-5, KISS-5):** the short format lives once in the pure
  `DraftListingChoiceLabel.of(mandateId, price, ownerFirstName, neighbourhood)`. `DraftListingIdentity.labels`
  resolves a listing's full identity and short choice label together from one customer/location lookup; both
  services call it. Never re-parse the full identity string, and never duplicate the format in a service or in
  `OnboardingCopy`.
- **Full identity stays where it is (AC5, AC6):** the sole-listing bodies, photo request, acknowledgements, cap
  notice, left-draft refusal, pin request, replacement notice and confirmations keep the unchanged full identity —
  type, neighbourhood, `mandat n° N`, owner full name, compact price with currency and `/ mois` for a monthly rent —
  with their photo count or position status. Position status leaves the chooser button only.
- **Formatting and missing details:** the compact price is `TenantFormatter.compactNumber(price)` — the tenant's
  decimal separator and K/M/G, no currency and no `/ mois`; never a hard-coded pattern or currency. The price is
  omitted when unset (`listing.price < 0`) or its `currencyCode` is blank, matching `ListingTelegramLabels.price`.
  The owner's first name is the party's `firstName`; a blank first name or unresolvable customer omits the owner.
  A missing neighbourhood omits the detail. The mandate number (`n° N`) is always kept. Missing details take their
  separator with them (` · `), never leaving an empty or doubled separator.
- **Telegram label weight (AC8, PRD/PRIV-2):** the server already sends `ChatButton.label` straight to
  `InlineKeyboardButton.text` as plain text; the Bot API has no font-weight field. Do not add markup, padding or a
  new adapter field for weight; the prototype's regular-weight `.btn--choice` is a prototype-only preview.
- **Persistence and tenancy (TEN-2):** no new table, query or tenant predicate. `DraftListingIdentity.labels` reads
  `LocationService` and `CustomerService` in the caller's `TenantContext`, as `of` already does.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has at least one test named
  `AC<n> - …`. Pure label and resolver logic is unit-tested; the observable Telegram messages are pinned by the
  existing webhook tests updated to the new labels and by the mapping test for AC8. Update every existing test that
  asserted the old chooser labels; keep its full-identity assertions for later messages.
- **Prototype port (DS-1, DS-2, UX-4):** only the story #851 delta goes into the standing mirror. Never copy a whole
  PRD prototype file over the standing one: the standing README already carries story #848 content absent from the
  PRD prototype note (keep it, and number the #851 assumption 16 there; the PRD prototype note on `bir` numbers it
  15). Do not touch `onboarding.html`, `position.html` pin states' bot text, `partner-central.css` or `prototype.js`.

## Review Focus

1. **Both choosers use the short label, only their buttons.** `PhotoUploadService.start` (multi and sole) and
   `PositionCaptureService.start` (multi and sole) use `identity.labels(...).choiceLabel`; every other call keeps
   `identity.of(...)` / `labels.identity`. Check the sole-listing body, photo request, acknowledgement, cap notice,
   left-draft, pin request, replacement notice and confirmation are byte-for-byte unchanged apart from the two
   removed helpers. `/position`'s status must not disappear from the messages after a tap.
2. **Missing fragments and the price rule.** `DraftListingChoiceLabel.of` keeps the mandate first and filters blank
   optional fragments; `DraftListingIdentity.labels` omits a price below 0 or with a blank currency. Check the three
   missing-detail samples and that `null` or a dangling separator is never rendered. Compact price must use
   `compactNumber`, not `compactMoney` (no currency, no `/ mois`).
3. **The `/photos` multi-chooser no longer needs a count.** With the photo count gone from the button, count only a
   sole listing for its body (`N photos / 20`); do not leave a pointless `listingImageService.count` query per draft
   in the list path. The sole body still shows its count, and `/photos` request/cap/acknowledgement counts are
   unchanged.
4. **Dead helpers.** `PositionListingLabel.choiceLabel` and `OnboardingCopy.photoUploadChoiceLabel` have no callers
   after the change; remove them and their old tests rather than leaving them. `OnboardingCopy.positionStatus` stays
   (sole body, pin request, confirmations, tests).
5. **Every old-label expectation migrated.** Unit, service, webhook and isolation tests that pinned
   `{full identity} — N photos / 20` or `{full identity} — position …` change to the short buttons; do not delete
   the assertions about full identity in later messages or the tenant-isolation checks. The isolation test's
   forbidden tenant-1 first names remain forbidden; tenant 2's own first name (`Client`) now appears in its label.
6. **Prototype mirror drift.** The standing README has #848 sections; merge only #851 changes and keep them. The
   regular-weight rule touches only `.keys .btn--choice`, never other pills or `partner-central.css`; the new
   `entry-partial` states and hub links match the PRD note.
7. **AC8 is a payload/design check, not a CSS promise.** The mapping test asserts plain button labels with entities
   only on message text; the design note records that Telegram's client chooses button weight.

## Design of the interface change (DEEP-5, DEEP-7)

- **`DraftListingChoiceLabel.of(mandateId: Long, price: String?, ownerFirstName: String?, neighbourhood: String?)`**
  (new pure object in `onboarding/server/conversation`): returns `n° $mandateId` plus the non-blank fragments
  trimmed, joined with ` · `. No dependency; unit tests call it directly. Rejected alternative: a `short` flag on
  `PositionListingLabel.choiceLabel` appending the status to a full identity — the label no longer starts from the
  full identity and now serves two flows, not only position.
- **`DraftListingIdentity.labels(listing, tenant): DraftListingLabels`** (new data class `DraftListingLabels(identity,
  choiceLabel)` in the same file): resolves formatter, type label, neighbourhood, customer, full price and compact
  price once, then builds both labels. `of(listing, tenant)` returns `labels(...).identity` unchanged for callers
  that only need the full identity. Rejected alternative: two public methods `of` and `choiceOf` each resolving the
  same customer/location — either duplicate queries or a hidden cache; one call returning both is the smaller
  interface (DEEP-2).
- **Removed helpers:** `PositionListingLabel.choiceLabel(identity, hasPosition)` and
  `OnboardingCopy.photoUploadChoiceLabel(identity, count)`. Their old tests migrate to the new pure label tests and
  the service/webhook label assertions.

## File Structure

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/assets/css/chat.css` | `.keys .btn--choice` regular-weight rule (Task 1) |
| `docs/prototype/server/telegram-onboarding/photos.html` | short chooser labels, tap echoes, `entry-partial`, 20 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/position.html` | short chooser labels, tap echoes, `entry-partial`, 18 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | photo/position hub notes and `entry-partial` links (Task 1) |
| `docs/prototype/server/telegram-onboarding/README.md` | story #851 delta, assumption 16, keeping #848 sections (Task 1) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/DraftListingChoiceLabel.kt` | new pure short-label formatter (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/DraftListingIdentity.kt` | `DraftListingLabels` and `labels(...)` (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/PositionListingLabel.kt` | remove `choiceLabel`, update KDoc (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/DraftListingChoiceLabelTest.kt` | new pure-label tests (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../service/DraftListingIdentityTest.kt` | full + short labels and missing details (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/PositionListingLabelTest.kt` | remove old `choiceLabel` test (Task 2) |
| `modules/ndopify-server/src/main/kotlin/.../service/PhotoUploadService.kt` | short chooser labels; count only for sole (Task 3) |
| `modules/ndopify-server/src/main/kotlin/.../conversation/OnboardingCopy.kt` | remove `photoUploadChoiceLabel`; KDoc (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../service/PhotoUploadServiceTest.kt` | short labels, sole body, count path (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/OnboardingCopyTest.kt` | copy tests updated (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../telegram/TelegramOnboardingMappingTest.kt` | AC8 plain-label mapping test (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPhotoUploadEndpointTest.kt` | short-label webhook expectations (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPhotoUploadIsolationEndpointTest.kt` | tenant-2 short label (Task 3) |
| `modules/ndopify-server/src/main/kotlin/.../service/PositionCaptureService.kt` | short chooser labels; full messages kept (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../service/PositionCaptureServiceTest.kt` | short labels, sole body kept (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/OnboardingCopyTest.kt` | remove old position choiceLabel asserts (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPositionCaptureEndpointTest.kt` | short-label webhook expectations (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPositionCaptureIsolationEndpointTest.kt` | tenant-2 short label (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPositionCaptureErrorEndpointTest.kt` | verify no old-label assertion remains (Task 4) |

## Tasks

### Task 1: Port story #851's prototype delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] Bring the approved delta for this story from `.bir/prd/004-telegram-property-onboarding/prototype/` (on `bir`
  after publication; present in the grooming worktree). Apply only story #851 changes:
  - `assets/css/chat.css`: add the single prototype-only modifier `.keys .btn--choice { font-weight: 400; }` after
    `.keys .btn:last-child`; no other stylesheet change.
  - `photos.html`: change the `entry` buttons to `n° 197 · 45M · Mireille · Bonapriso`,
    `n° 203 · 150K · Étienne · Bastos`, `n° 208 · 175K · Chantal · Bastos` with `btn--choice`; change the
    `one-listing` button likewise; add the `entry-partial` section with static `btn--choice` pills
    `n° 203 · 150K · Bastos`, `n° 204 · Étienne · Bastos`, `n° 205 · 150K · Étienne` and its state-index link;
    update the agent tap-echo bubbles to the short label tapped. Keep every bot message body unchanged.
  - `position.html`: change the `entry` buttons to `n° 203 · 150K · Étienne · Bastos`,
    `n° 208 · 175K · Chantal · Bastos`, `n° 197 · 45M · Mireille · Bonapriso` with `btn--choice`; change the
    `one-listing` button likewise; add the `entry-partial` section (same three partial pills) and its state-index
    link; update the agent tap-echo bubbles to the short label tapped. Keep every bot message (sole body, pin
    request, replacement notice, confirmations, refusals) unchanged with full identity and position status.
  - `index.html`: update the position and photo-upload hub notes to the short label and add both `entry-partial`
    links; keep the existing #848 links and notes.
  - `README.md`: merge the story #851 sections (position/photo screen paragraphs, state-switch note, Flow 2/3,
    UX-1/UX-2/UX-3/UX-4/UX-5, Copy, sample data, DS-2 block, assumptions) **on top of** the existing story #848
    sections. Keep the standing #848 assumption 15 and add the story #851 assumption as **16**; do not overwrite
    the #848 text. The PRD prototype README on `bir` numbers #851 as 15 (it lacks #848's note) — that file stays as
    approved.
- [ ] Do not copy `partner-central.css`, `prototype.js`, `onboarding.html`, any pin-state bot text, or any other
  state.
- [ ] Check: `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/photos.html` prints `20` and
  for `position.html` prints `18`; `grep -c 'btn--choice' docs/prototype/server/telegram-onboarding/photos.html`
  prints `7` and for `position.html` prints `7`;
  `grep -c 'entry-partial' docs/prototype/server/telegram-onboarding/index.html` prints `4`;
  `grep -n -E 'class="btn[^"]*"[^>]*>[^<]*position (non )?enregistrée' docs/prototype/server/telegram-onboarding/position.html`
  prints nothing (no chooser button carries the status) while the sole body, pin requests and confirmations remain.

### Task 2: Add the shared short choice label and the dual-label resolver

**Component:** `server`.

- [ ] Add `DraftListingChoiceLabel.kt` under
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/`:

```kotlin
package com.wutsi.ndopify.onboarding.server.conversation

/**
 * Pure formatting of a draft listing's short choice label in the Telegram mandate selectors (`/photos` and
 * `/position`): `n° {mandateId} · {compact price} · {owner first name} · {neighbourhood}`. Missing or blank optional
 * fragments are omitted with their separator; the mandate number is always kept.
 */
object DraftListingChoiceLabel {
    fun of(
        mandateId: Long,
        price: String?,
        ownerFirstName: String?,
        neighbourhood: String?,
    ): String = listOfNotNull(
        "n° $mandateId",
        price?.trim()?.takeIf { it.isNotEmpty() },
        ownerFirstName?.trim()?.takeIf { it.isNotEmpty() },
        neighbourhood?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")
}
```

- [ ] In `DraftListingIdentity.kt`, add the top-level result type and replace `of` with `of` delegating to a new
  `labels` resolving once; import `DraftListingChoiceLabel`. Keep the existing full identity bytes unchanged:

```kotlin
/** The two chat labels of one draft listing: its full [identity] and its short [choiceLabel]. */
data class DraftListingLabels(val identity: String, val choiceLabel: String)
```

```kotlin
@Service
class DraftListingIdentity(
    private val locationService: LocationService,
    private val customerService: CustomerService,
) {
    fun of(listing: ListingEntity, tenant: TenantEntity): String = labels(listing, tenant).identity

    fun labels(listing: ListingEntity, tenant: TenantEntity): DraftListingLabels {
        val formatter = TenantFormatter(tenant)
        val typeLabel = listing.propertyType?.let { OnboardingRules.typeLabel(it) }
        val neighbourhood = listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name }
        val customer = customerService.findByIdOrNull(listing.mandate.customerId)
        val ownerName = customer?.party?.fullName()
        val price = formatter.compactMoney(listing.price, listing.currencyCode) +
            if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
        val mandateId = listing.mandate.id!!
        val identity = PositionListingLabel.identity(typeLabel, neighbourhood, mandateId, ownerName, price)
        val compactPrice = if (listing.price < 0 || listing.currencyCode.isBlank()) {
            null
        } else {
            formatter.compactNumber(listing.price)
        }
        val choiceLabel = DraftListingChoiceLabel.of(
            mandateId,
            compactPrice,
            customer?.party?.firstName,
            neighbourhood,
        )
        return DraftListingLabels(identity, choiceLabel)
    }
}
```

- [ ] Update the class KDoc: the shared full identity and short chooser label of a draft listing for position
  capture and photo upload; missing optional fragments are omitted; reads tenant location/customer in the caller's
  tenant context.
- [ ] In `PositionListingLabel.kt`, remove `choiceLabel(identity, hasPosition)` and update the object KDoc to the
  full identity only (`{type}, {neighbourhood} · mandat n° {mandateId} · {ownerName} · {price}`). Keep `identity`.
- [ ] Tests, first failing then passing:
  - New `DraftListingChoiceLabelTest`:
    - `AC1 and AC2 - the short choice label lists mandate number, compact price, owner first name and neighbourhood in order`:
      `of(203L, "150K", "Étienne", "Bastos") == "n° 203 · 150K · Étienne · Bastos"`,
      `of(197L, "45M", "Mireille", "Bonapriso") == "n° 197 · 45M · Mireille · Bonapriso"`.
    - `AC4 - a missing owner first name price or neighbourhood is omitted with its separator and the mandate number stays`:
      `of(203L, "150K", null, "Bastos") == "n° 203 · 150K · Bastos"`,
      `of(204L, null, "Étienne", "Bastos") == "n° 204 · Étienne · Bastos"`,
      `of(205L, "150K", "Étienne", null) == "n° 205 · 150K · Étienne"`,
      `of(206L, " ", "", "  ") == "n° 206"`.
  - Extend `DraftListingIdentityTest`:
    - Keep the existing full-identity AC2 test green unchanged.
    - `AC1 and AC2 - labels return the full identity and the short choice label from one listing` (rental 150K
      monthly → full unchanged and choice `n° 203 · 150K · Étienne · Bastos`; sale 45M → choice
      `n° 197 · 45M · Mireille · Bonapriso`; also assert a tenant-decimal compact price such as 152 500 → `152,5K`).
    - `AC4 - labels omit a missing owner first name price or neighbourhood from the short choice label` (each case
      asserts the short label and that the full identity still shows missing fragments as before).
  - Remove the old `AC5 - choice labels carry the written position status` test from `PositionListingLabelTest`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='DraftListingChoiceLabelTest,DraftListingIdentityTest,PositionListingLabelTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 3: Use the short label in the `/photos` chooser

**Component:** `server`.

- [ ] In `PhotoUploadService.start`, build the chooser without counts in the multi path and with the short label:

```kotlin
        if (listings.size == 1) {
            val listing = listings.single()
            val count = listingImageService.count(listing.id!!)
            val labels = identity.labels(listing, tenant)
            val choice = ChatButton(
                labels.choiceLabel,
                action = OnboardingActions.photoUploadListing(listing.id!!),
            )
            return OnboardingCopy.photoUploadSole(labels.identity, count, choice)
        }
        val choices = listings.map { listing ->
            val labels = identity.labels(listing, tenant)
            ChatButton(labels.choiceLabel, action = OnboardingActions.photoUploadListing(listing.id!!))
        }
        return OnboardingCopy.photoUploadChooser(choices)
```

- [ ] Update the class KDoc (`labelled with the short choice label`, count only for the sole body) and keep
  `identity.of` in `onAction` and `onPhoto` for the full identity in prompt/cap/ack/left-draft messages.
- [ ] In `OnboardingCopy.kt`, remove `photoUploadChoiceLabel(identity, count)`; update its `positionStatus` KDoc
  ("shown in the sole-listing body, pin request and confirmation lines") and class KDoc to mention the short
  chooser labels. Do not change any other builder or string.
- [ ] Tests: update `PhotoUploadServiceTest`:
  - The chooser test becomes `AC1 - the chooser lists all the agent's draft listings in ascending id order with the short choice label`: expected buttons `n° 203 · 150K · Étienne · Bastos` (1001), `n° 208 · 175K · Chantal · Bastos` (1002), `n° 197 · 45M · Mireille · Bonapriso` (1003), then *Annuler*; assert the multi chooser does not call `listingImageService.count`.
  - `AC3 - a sole draft is offered directly with its full identity body, photo count and short choice label`: body unchanged `Un seul bien en brouillon — Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois (2 photos / 20).`, button `n° 203 · 150K · Étienne · Bastos`; `count(1001L)` called.
  - Migrate every other expected chooser button in `PhotoUploadServiceTest` (the restart, active-selection, and
    other tests using old `$IDENTITY — N photos / 20` labels) to the short labels.
  - Add `AC8 - the chooser reply has no button formatting or emphasis on the short choice label`: the
    `ChatMessage.buttons` labels are exactly the short strings and the only emphasis span is the chooser prompt,
    not a button.
  - Add `AC4 - the chooser omits a missing owner first name price or neighbourhood from the button`: stub three
    sparse listings (one with blank first name, one with `price = -1`, one with null neighbourhood) and assert each
    short button label; keep the assertions on the four-detail order.
- [ ] Update `OnboardingCopyTest`:
  - `AC1 - photo upload menu label and chooser prompt match the approved prototype`: use the short choice
    `ChatButton("n° 203 · 150K · Étienne · Bastos", action = OnboardingActions.photoUploadListing(203L))`.
  - `AC2 - photo upload chooser labels and count format match the approved prototype`: remove the
    `photoUploadChoiceLabel` assertions; keep `photoRatio` 0/1/2/20.
  - `AC3 - photo upload sole and no-draft chooser copy match the prototype`: expect the short button
    `n° 203 · 150K · Étienne · Bastos` while the body keeps the full identity and `(2 photos / 20)`.
  - Keep every request, acknowledgement, cap, refusal, cancel and expiry test unchanged.
- [ ] Update `TelegramOnboardingMappingTest`: add
  `AC8 - chooser button labels map as plain Telegram text with no bold entity` mapping
  `OnboardingCopy.photoUploadChooser(listOf(ChatButton("n° 203 · 150K · Étienne · Bastos", action =
  OnboardingActions.photoUploadListing(203L))))`; assert the outgoing button text is the exact label (no markup) and
  the only bold entity covers the asking line in `text`, never a button.
- [ ] Update `TelegramPhotoUploadEndpointTest`: change the expected chooser and sole buttons of AC1/AC2/AC3/AC7
  and the `listingButtons` helper to the short labels (ETIENNE `n° 203 · 150K · Étienne · Bastos`, CHANTAL
  `n° 208 · 175K · Chantal · Bastos`, MIREILLE `n° 197 · 45M · Mireille · Bonapriso`, SOLE
  `n° 210 · 90K · Propriétaire · Bastos`); keep every prompt, acknowledgement, cap, refusal and sole-body assertion
  full-identity. Update `TelegramPhotoUploadIsolationEndpointTest`: tenant 2's chooser button becomes
  `n° 900 · 200K · Client · Bastos`; keep the tenant-1 leak assertions (the forbidden names still do not appear).
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoUploadServiceTest,OnboardingCopyTest,TelegramOnboardingMappingTest' -Dsurefire.failIfNoSpecifiedTests=false`
  then (with local MySQL) `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramPhotoUploadEndpointTest,TelegramPhotoUploadIsolationEndpointTest,TelegramPhotoUploadErrorEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 4: Use the short label in the `/position` chooser

**Component:** `server`.

- [ ] In `PositionCaptureService.start`, use `identity.labels` for the short button and `labels.identity` for the
  sole body; keep `identity.of` in `onAction` and `onPin`:

```kotlin
        if (listings.size == 1) {
            val listing = listings.single()
            val labels = identity.labels(listing, tenant)
            val hasPosition = hasPosition(listing)
            return ChatReply.one(
                ChatMessage(
                    OnboardingCopy.positionSoleMessage(labels.identity, hasPosition),
                    listOf(
                        ChatButton(
                            labels.choiceLabel,
                            action = OnboardingActions.positionListing(listing.id!!),
                        ),
                        ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            )
        }
        val choices = listings.map { listing ->
            val labels = identity.labels(listing, tenant)
            ChatButton(labels.choiceLabel, action = OnboardingActions.positionListing(listing.id!!))
        }
```

- [ ] Remove the `PositionListingLabel` import from `PositionCaptureService`; update its class KDoc: the chooser
  uses the short choice label, while the sole-listing body, pin request, replacement notice and confirmations use
  the full identity and written position status.
- [ ] Tests:
  - `PositionCaptureServiceTest`: update the AC2 multi-chooser buttons to `n° 203 · 150K · Étienne · Bastos`,
    `n° 208 · 175K · Chantal · Bastos`, `n° 197 · 45M · Mireille · Bonapriso`, then *Annuler*; keep the full body
    in AC3 sole (`Un seul bien en brouillon — Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA /
    mois (position non enregistrée).`) with short button; update the AC8 active-selection chooser expectation;
    keep all pin request, replacement, confirmation and error assertions with full identity and status. Rename the
    AC2 test to `AC2 - lists all the agent's draft listings with the short choice label` (or keep name plus update;
    a Kotlin backtick name takes no `:`).
  - Add `AC4` coverage in `PositionCaptureServiceTest` (or rely on the shared `DraftListingIdentityTest`): a sparse
    listing's chooser button has the missing detail omitted; if a sparse fixture is awkward, the shared resolver
    test plus this service's label usage is the accepted unit coverage.
  - `OnboardingCopyTest`: update `AC2 - position chooser labels and menu strings match the approved prototype` to
    remove the `PositionListingLabel.choiceLabel` assertions; keep the `positionStatus`, chooser prompt and sole
    message assertions. (`OnboardingCopy.photoUploadChoiceLabel` is already gone.)
  - `TelegramPositionCaptureEndpointTest`: AC2 expected buttons become the three short labels; AC3 sole button
    becomes `n° 210 · 90K · Propriétaire · Bastos` while its body stays full with `(position non enregistrée)`; update
    any other old chooser-button expectation; keep AC4/AC5/AC6/AC7 full pin requests and confirmations.
  - `TelegramPositionCaptureIsolationEndpointTest`: tenant 2's chooser button becomes
    `n° 900 · 200K · Client · Bastos`; keep the full sole body, pin requests and confirmations and the forbidden
    tenant-1 label assertions.
  - `TelegramPositionCaptureErrorEndpointTest`: confirm no old chooser-button expectation remains; keep full
    confirmation and error assertions.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PositionCaptureServiceTest,OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
  then (with local MySQL) `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramPositionCaptureEndpointTest,TelegramPositionCaptureIsolationEndpointTest,TelegramPositionCaptureErrorEndpointTest,OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 5: Full verification

- [ ] `mvn -pl modules/ndopify-server antrun:run@ktlint-format`, then
  `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite, the JaCoCo gate; needs local MySQL and
  GreenMail as noted in the profile).
- [ ] Re-check the prototype mirror counts and that no old chooser helper or label remains:
  `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/photos.html` = `20`, position = `18`;
  `grep -R 'photoUploadChoiceLabel\\|PositionListingLabel.choiceLabel' modules/ndopify-server/src` prints nothing;
  `grep -R 'IDENTITY — ' modules/ndopify-server/src` prints nothing (full-identity messages use `— $identity`, not
  `$identity —`).

## QA

```yaml
- ac: AC1
  type: manual
  title: "The /photos chooser shows the four short details on each choice button"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Send /photos in a private chat with the Ndopify bot."
    - "Read every listing button in the chooser."
  expect:
    - "Each choice button reads only `n° <mandate number> · <compact price> · <owner first name> · <neighbourhood>`, in that order, for example `n° 203 · 150K · Étienne · Bastos` and `n° 197 · 45M · Mireille · Bonapriso`."
    - "No button shows the property type, the word mandat, the owner's last name, the photo count, the currency or `/ mois`."
    - "The Annuler button is still present."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with the `entry` and `entry-partial` states. Telegram renders the button weight itself; the label content is checked here."
- ac: AC2
  type: manual
  title: "The /position chooser shows the same short details on each choice button"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /position"
  steps:
    - "Send /position in the same private chat on a channel with pins (Telegram)."
    - "Read every listing button in the chooser."
  expect:
    - "Each choice button reads only `n° <mandate number> · <compact price> · <owner first name> · <neighbourhood>`, for example `n° 203 · 150K · Étienne · Bastos`, `n° 208 · 175K · Chantal · Bastos` and `n° 197 · 45M · Mireille · Bonapriso`."
    - "No button shows the property type, the word mandat, the owner's last name, the currency, `/ mois` or the position status."
    - "The Annuler button is still present."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/position.html"
  note: "Compare with the `entry` and `entry-partial` states. Tapping a choice still names the listing in full with its position status in the pin request."
- ac: AC3
  type: manual
  title: "Typical listings show all four details without being cut off on a phone"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "On a common phone width, send /photos and find the draft listings for mandate n° 203 (Appartement, Bastos, Étienne Nkoulou, 150K FCFA / mois) and mandate n° 197 (Maison, Bonapriso, Mireille Ebongue, 45M FCFA)."
    - "Read the two choice buttons and check their full text is visible."
    - "Send /position and repeat the check for the same two listings."
  expect:
    - "The buttons read `n° 203 · 150K · Étienne · Bastos` and `n° 197 · 45M · Mireille · Bonapriso`."
    - "All four details are readable without being cut off, truncated or hidden on the phone."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  viewports: [mobile]
  note: "Compare `photos.html` and `position.html` `entry`; if a label is still cut off, report it so the fallback (details in the message body) can be a follow-up story."
- ac: AC4
  type: covered
  title: "Missing owner first name, price or neighbourhood is omitted with its separator"
  note: "The shared resolver and pure label omit a missing detail and its separator while keeping the mandate number; pinned by DraftListingChoiceLabelTest and DraftListingIdentityTest (the service/webhook tests consume the same resolver). TEST data does not add a different formatting path."
- ac: AC5
  type: covered
  title: "A sole draft keeps its full body and uses the short choice button"
  note: "PhotoUploadServiceTest and PositionCaptureServiceTest pin the sole body's full identity and count/status with the short button; the webhook tests pin the same Telegram messages."
- ac: AC6
  type: covered
  title: "Messages after a tap keep the full identity, photo count and position status"
  note: "The request, acknowledgement, cap, left-draft, pin request, replacement notice and confirmations are pinned unchanged by the service and webhook tests; only the chooser buttons changed."
- ac: AC7
  type: covered
  title: "Listings, order, Annuler, callbacks, selections and cancel/expiry paths are unchanged"
  note: "Existing listing-order, cancellation, expiry, forged-callback and isolation tests stay green with only their choice-button labels updated."
- ac: AC8
  type: covered
  title: "Choice labels are sent as plain text; Telegram controls the button weight"
  note: "The mapping test pins the plain Telegram button text with entities only on message text; the Bot API has no font-weight field, so Telegram's client rendering cannot be changed from the server and the prototype's regular-weight pills are a preview only."
```
