# Server tell Listing and Search mandates apart by emoji (#871) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #871 · **Epic:** #748 (PRD-004)

**Base:** b2d5324dafeed65a477b06567e9f550ed336f3b6

**Builds on:** none

**Goal:** The bot's mandate list, its `/photos` and `/position` choices and its *Nouveau mandat* notification start with
`🔑` for a Listing mandate and `🔍` for a Search mandate.

**Architecture:** `modules/ndopify-server`, plus this story's delta in the standing prototype. One pure object maps a
`MandateType` to its emoji. The shared short label, `DraftListingChoiceLabel.of`, takes the mandate's type and starts
with that emoji, so the list and both choosers get it from one place; the notification reads the same object.

**Tech Stack:** Kotlin, Spring Boot 4, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven.

**Spec:** [story #871](https://github.com/wutsi/ndopify-mono/issues/871), AC1 to AC5. Approved prototype:
[`mandates.html`](../prototype/mandates.html), [`photos.html`](../prototype/photos.html),
[`position.html`](../prototype/position.html), and assumption 20 of the [design note](../prototype/README.md).

## Global Constraints

- **Scope (BIND-1, YAGNI-1, SOC-1):** no DTO, endpoint, Flyway script, web app, demo mock, e-mail, `AGENTS.md`,
  `GLOSSARY.md` or PRD change. `PhotoUploadService`, `PositionCaptureService` and `OnboardingCopy` do not change.
- **Emoji (DRY-1), followed by one space:** LISTING `🔑`, SEARCH `🔍`, UNKNOWN `📋`. Defined only in `MandateTypeEmoji`.
- **The rest of every message is unchanged:** label fragments, order, paging, URLs, callbacks, the other notification
  lines and buttons, and every sentence naming a property in full (`DraftListingLabels.identity`).
- **A choice follows its listing's mandate**, never a fixed `🔑`: the API accepts a listing on a Search mandate.
- **Docs (DOC-2, DOC-3):** each KDoc that describes a prefixed label says which emoji, by type.
- **Tests (TDD-2, TDD-8):** each `AC<n>` test is named `AC<n> - …`, with this story's numbers.
- **#854 and #869 (merged):** their Kotlin and prototype ports are on the base — 115 onboarding, 31 photo, 20 position
  and 10 mandate states, assumptions 19 (#854) and 20 (#869) in the standing design note. Keep #854's English command
  names in the test files it touched; #869's mandate-ended tests and copy keep their names and behaviour.

## Review Focus

1. **A fixture without a type.** `MandateEntity()` defaults to `UNKNOWN`, so a test that omits the type now expects `📋`.
   Fixtures standing for a real mandate get an explicit type; the expected label is never loosened instead (Task 1).
2. **The kind is not the transaction.** A Search mandate for rent and a Listing mandate for rent read the same but for
   the emoji. `MandateListLabelsTest` and `MandateOfferBotletTest` hold everything else equal (Tasks 1 and 2).
3. **An emoji leaking into the full identity.** `DraftListingIdentityTest` pins an identity without one (Task 1).
4. **A second copy of an emoji.** Outside `MandateTypeEmoji`, main code names them only in KDoc (Task 2's check).

## Design of the interface change (DEEP-5, DEEP-7)

- **`MandateTypeEmoji.of(type: MandateType): String`**, a pure object in `mandate/server/service`, next to the other
  mandate labels: `onboarding` already imports that package, and `mandate/server/bot` can too. In-process, tested
  directly.
- **`DraftListingChoiceLabel.of(mandateType: MandateType, mandateId: Long, price: String?, ownerFirstName: String?,
  neighbourhood: String?): String`**: the type is a required first parameter, so no caller can forget the emoji.
- Rejected: each caller prefixing its own label. That is what `MandateListLabels` does today, and it would be repeated in
  `DraftListingIdentity`.
- Rejected: the emoji on `MandateType` itself. It is a `ndopify-dto` contract and holds no presentation.

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify`, `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

| Path | Change |
| --- | --- |
| `<main>/mandate/server/service/MandateTypeEmoji.kt` | new (Task 1) |
| `<main>/onboarding/server/conversation/DraftListingChoiceLabel.kt` | `mandateType` parameter, emoji first (Task 1) |
| `<main>/onboarding/server/service/DraftListingIdentity.kt`, `MandateListLabels.kt` | pass the type (Task 1) |
| `<main>/mandate/server/bot/MandateOfferBotlet.kt` | event line (Task 2) |
| `<test>/mandate/server/service/MandateTypeEmojiTest.kt` | new (Task 1) |
| `<test>/onboarding/server/conversation/DraftListingChoiceLabelTest.kt`, `OnboardingCopyTest.kt` | labels (Task 1) |
| `<test>/onboarding/server/service/DraftListingIdentityTest.kt`, `MandateListLabelsTest.kt`, `MandateListServiceTest.kt`, `PhotoUploadServiceTest.kt`, `PositionCaptureServiceTest.kt` | labels, typed fixtures, AC1, AC2, AC5 (Task 1) |
| `<test>/onboarding/server/telegram/OnboardingTelegramCommandTest.kt`, `OnboardingTelegramCallbackHandlerTest.kt` | sample labels (Task 1) |
| `<test>/onboarding/server/endpoint/TelegramMandatesEndpointTest.kt`, `TelegramPhotoUploadEndpointTest.kt`, `TelegramPhotoUploadIsolationEndpointTest.kt`, `TelegramPositionCaptureEndpointTest.kt`, `TelegramPositionCaptureIsolationEndpointTest.kt` | labels (Task 1) |
| `<test>/mandate/server/bot/MandateOfferBotletTest.kt` | AC3, AC4, typed fixtures (Task 2) |
| `docs/prototype/server/telegram-onboarding/mandates.html`, `photos.html`, `position.html`, `index.html`, `README.md` | this story's delta (Task 3) |

## Tasks

### Task 1: One emoji per mandate type, on the shared short label

**Module:** `ndopify-server`. **Produces:** `MandateTypeEmoji.of`, `DraftListingChoiceLabel.of(mandateType, …)`.

- [ ] **Failing tests:**
  - `MandateTypeEmojiTest`: the map of every `MandateType` to its emoji equals
    `mapOf(UNKNOWN to "📋", SEARCH to "🔍", LISTING to "🔑")`.
  - `MandateListLabelsTest`: give its `mandate(…)` helper `mandateType = MandateType.LISTING`, turn its `📋` into `🔑`, and
    add, with location 100 *Bastos* and customer 503 *Étienne* stubbed:

    ```kotlin
    @Test
    fun `AC1 and AC2 - the label starts with the emoji of the mandate's type, for rent and for sale`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            val listing = mandate(203L).copy(listingType = listingType)
            assertEquals("🔑 n° 203 · 150K · Étienne · Bastos", labels.of(listing, tenant))
            assertEquals(
                "🔍 n° 203 · 150K · Étienne · Bastos",
                labels.of(listing.copy(mandateType = MandateType.SEARCH), tenant),
            )
        }
    }
    ```

  - `DraftListingIdentityTest`: a test `AC5 - the choice label starts with the emoji of the listing's mandate and the
    identity has none`. For a listing at 150 000 XAF on mandate 203 of customer 503 (*Étienne Nkoulou*), with no property
    type nor neighbourhood: on a LISTING mandate, the labels are
    `DraftListingLabels("mandat n° 203 · Étienne Nkoulou · 150K FCFA", "🔑 n° 203 · 150K · Étienne")`; on a SEARCH one,
    the choice label is `🔍 n° 203 · 150K · Étienne`.
  - `DraftListingChoiceLabelTest`: pass `MandateType.LISTING` first and expect `🔑 ` in front of each label.
- [ ] **Update the existing expectations:**
  - `DraftListingIdentityTest`, `PhotoUploadServiceTest`, `PositionCaptureServiceTest`: every
    `MandateEntity(id = …, customerId = …)` gets `mandateType = MandateType.LISTING`, including the `CANCELLED` fixture
    of #869's mandate-ended test in `PositionCaptureServiceTest`, and every short label `🔑 `.
  - The four photo and position endpoint tests of *File Structure*: `🔑 ` in front of the `…_CHOICE` constants. Their SQL
    mandates are already LISTING.
  - #854's and #869's tests added alongside these keep their names and expectations: #869's mandate-ended tests in
    `PhotoUploadServiceTest`, `PositionCaptureServiceTest` and `OnboardingCopyTest` assert the full identity or the
    mandate-ended copy, never a short chooser label; only the fixture above takes a type. Their endpoint tests read the
    same `…_CHOICE` constants.
  - `TelegramMandatesEndpointTest`: `🔍` for mandates 216, 214 and 193, `🔑` for the others, as in its SQL. Its two
    `startsWith("📋 ")` checks become `contains(" n° ")`: they only tell a mandate button from a page button.
  - `MandateListServiceTest`, `OnboardingCopyTest`, `OnboardingTelegramCommandTest`,
    `OnboardingTelegramCallbackHandlerTest`: `📋` becomes `🔑` in the sample labels, which these tests only pass through.
- [ ] Run the command below and see it fail: `MandateTypeEmoji` does not exist and the new parameter is unknown.
- [ ] Add `MandateTypeEmoji` with an exhaustive `when` (no `else`). Its KDoc says that UNKNOWN keeps the neutral `📋` so
  that a mandate is never shown as the wrong kind.
- [ ] Add the parameter to `DraftListingChoiceLabel.of`; its first fragment becomes the emoji, a space and `n° …`.
  `DraftListingIdentity` passes `listing.mandate.mandateType`. `MandateListLabels` passes `mandate.mandateType` and drops
  its own `📋 `. Update the three class KDocs.
- [ ] Run, expect green:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateTypeEmojiTest,DraftListing*Test,MandateList*Test,PhotoUploadServiceTest,PositionCaptureServiceTest,OnboardingCopyTest,OnboardingTelegram*Test,TelegramMandatesEndpointTest,TelegramPhotoUpload*Test,TelegramPositionCapture*Test' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] Commit: `feat(server): tell Listing and Search mandates apart by emoji in the bot's lists`.

### Task 2: The same emojis on the *Nouveau mandat* notification

**Module:** `ndopify-server`. **Consumes:** `MandateTypeEmoji.of`.

- [ ] **Failing test**, `MandateOfferBotletTest`, on its existing fixtures:

  ```kotlin
  @Test
  fun `AC3 and AC4 - only the first line's emoji tells a Listing mandate from a Search mandate`() {
      val mandate = MandateEntity(
          id = 1L, tenantId = 1L, cityId = 2370201L, neighborhoodIds = listOf(111L),
          listingType = ListingType.RENTAL, propertyType = PropertyType.APARTMENT,
          price = 150000, currencyCode = "XAF", pricePeriodicityType = PeriodicityType.MONTHLY,
      )

      botlet.send(assignment(99L, mandate.copy(mandateType = MandateType.LISTING)), agent, 1000L)
      botlet.send(assignment(99L, mandate.copy(mandateType = MandateType.SEARCH)), agent, 1000L)

      val texts = argumentCaptor<String>()
      verify(client, times(2)).sendMessageRows(eq(1000L), texts.capture(), any())
      val rest = "Nouveau mandat\nLocation - Appartement (Bastos) - 150K/mois\nExpire le 15/01/2027 à 09:00."
      assertEquals(listOf("🔑 $rest", "🔍 $rest"), texts.allValues)
  }
  ```

- [ ] In the existing tests of that class, expect the emoji of the fixture's type. The two fixtures that assert `📋` with
  no type get one: LISTING for the rental, SEARCH for the land purchase (*Achat*).
- [ ] Run `-Dtest=MandateOfferBotletTest` and see it fail on the emojis.
- [ ] In `MandateOfferBotlet.send`, build the event line from `MandateTypeEmoji.of(mandate.mandateType)`; update the class
  KDoc's first sentence only, because `AssignmentWordingTest` pins other phrases of it.
- [ ] Run, expect green: Task 1's command with `MandateOfferBotletTest,AssignmentOfferNotifierTest,AssignmentWordingTest`
  added. Then `grep -rn '"[^"]*\(📋\|🔑\|🔍\)' modules/ndopify-server/src/main` prints only the three lines of
  `MandateTypeEmoji.kt`, and `mvn -pl modules/ndopify-server -am verify` passes.
- [ ] Commit: `feat(server): show the mandate's kind by emoji in the new-mandate notification`.

### Task 3: Port the approved delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] From the PRD prototype, copy only this story's delta (PRD §9 row *Prototype delta, #871*), never a whole file:
  - `mandates.html`: the emoji of the 25 mandate labels, by mandate number as in the PRD's file;
  - `photos.html` and `position.html`: `🔑 ` in front of the 13 and 15 short labels (choice buttons and tapped echoes);
  - `index.html`: the three hub notes naming `story #871`;
  - `README.md`: apply this story's emoji delta wherever the PRD note now carries `🔑` / `🔍` — the passages marked
    `story #871`, the flows, screen-state table, Copy and Sample data samples, and the accessibility notes — keeping
    every other sentence of the standing note as it is (including #848's refused-at-the-cap detail and #869's
    `mandate-ended` passages). The standing note already carries #854 and #869 as assumptions 19 and 20 (the PRD note
    numbers them 18 and 19) and its #869 assumption 20 omits the PRD note's false "standing prototype untouched"
    clause; keep that. The design note's assumption 20 (#871) becomes **21** here, with its references in assumptions 16
    (#851) and 18 (#853), because #854 takes 19 and #869 takes 20.
- [ ] Check, in that folder: `grep -c '🔑\|🔍' mandates.html photos.html position.html` prints 25, 13 and 15;
  `grep -c '📋' mandates.html photos.html position.html index.html` prints 0 four times;
  `grep -c 'data-screen-state=' mandates.html photos.html position.html` prints 10, 31 and 20; the diff touches only those
  five files.
- [ ] Commit: `docs(prototype): port the mandate-kind emojis`.

## QA

```yaml
- ac: AC1
  type: manual
  title: "In the mandate list, each Listing mandate starts with 🔑"
  as: a verified agent linked to the TEST bot, with at least one open Listing mandate and one open Search mandate
  start: "server: the private Telegram chat with the TEST bot"
  steps:
    - Open Partner Central and note the number of one of your open Listing mandates.
    - Send /mandates to the bot.
    - Find that mandate in the list, tapping "Suivant" if needed.
  expect:
    - Its button starts with 🔑, followed by its number, price, owner's first name and neighbourhood.
  prototype: .bir/prd/004-telegram-property-onboarding/prototype/mandates.html
  note: An open mandate is one you accepted that is neither closed nor cancelled. Checks real mandates in a real Telegram client.
- ac: AC2
  type: manual
  title: "In the mandate list, each Search mandate starts with 🔍"
  as: a verified agent linked to the TEST bot, with at least one open Listing mandate and one open Search mandate
  start: "server: the private Telegram chat with the TEST bot"
  steps:
    - Open Partner Central and note the number of one of your open Search mandates.
    - Send /mandates to the bot.
    - Find that mandate in the list, tapping "Suivant" if needed.
  expect:
    - Its button starts with 🔍, followed by its number, price, customer's first name and neighbourhood.
  prototype: .bir/prd/004-telegram-property-onboarding/prototype/mandates.html
- ac: AC3
  type: covered
  title: "The notification of a new Listing mandate starts with 🔑 Nouveau mandat"
  note: One line built from the mandate's type, pinned with the whole message; TEST changes nothing about it.
- ac: AC4
  type: covered
  title: "The notification of a new Search mandate starts with 🔍 Nouveau mandat"
  note: Same line and same test as AC3, with the other type.
- ac: AC5
  type: covered
  title: "The /photos and /position choices start with the emoji of the listing's mandate"
  note: Same label code as the list checked in AC1, pinned for both commands through the webhook endpoint.
```
