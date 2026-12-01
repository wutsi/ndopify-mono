# Contract page: what the customer signs — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central's contract send page (`/mandates/{id}/contract`) gets a read-only section, *Ce que le client signera*. It shows the mandate's terms the way the contract prints them, and a *Modifier le mandat* link. Sending from the page now comes back to the page with its outcome flash.

**Architecture:** Full amounts need a new `TenantFormatter.money` in `ndopify-web-core` (released, then bumped). Everything else is in `ndopify-partner-central`:
- **The section:** a pure builder `MandateContractPreviews.of` turns the mandate, the customer's name and the location names into a `ContractPreviewView`. The template renders it as the approved prototype does.
- **The outcomes:** the mandate page's outcome wording moves to one shared `MandateOutcomes`, so the contract page shows the same sentences.
- **The redirect:** `MandateContractController` redirects to itself after a send, except for `changed`.

No DTO, server or edit-page change.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, JUnit 5 + `kotlin.test` + mockito-kotlin, MockMvc standalone, real-Thymeleaf template tests, `node:test` page-script test.

**Spec:** story #447 (https://github.com/wutsi/ndopify-mono/issues/447): the acceptance criteria, the decisions and the template table. The approved prototype is `modules/ndopify-partner-central/src/main/html/v2/mandate/contract.html`, with its section in `v2/assets/css/home.css` and the "To review #447" table in `v2/README.md`.

## Global Constraints

- Rule IDs this change commits to: SOC-1, SOC-2, SOC-4, DRY-1, DRY-4, KISS-1, KISS-5, TDD-1, TDD-2, TDD-3, YAGNI-1, YAGNI-2, DOC-2, DOC-3, WEB-1, WEB-3, A11Y-1, A11Y-2, SEC-2, OPS-4, API-5.
- **Port the approved prototype; don't redesign it.** Same structure, classes (`contract-preview*`, `review*`), copy and placement: below the intro and the flash, above the `<form>`.
- **French copy, verbatim:**
  - title *Ce que le client signera* on every mandate, whatever the party;
  - *Modifier le mandat*;
  - the PENDING_APPROVAL warning *Modifier le mandat annule le contrat envoyé : vous devrez le renvoyer.*;
  - for a rental with no lease term, the value *non précisée* and the hint *Sans durée du bail, la commission ne peut pas être estimée : modifiez le mandat pour l'indiquer.*
- **Labels per contract template**, never Partner Central's own:

  | Mandate | Price label | Then, each only when set |
  |---|---|---|
  | SEARCH · rental | *Loyer maximum* | *Caution*, *Avance sur loyer*, *Durée du bail*, *Préavis*, *Emménagement souhaité* |
  | LISTING · rental | *Loyer demandé* | *Caution*, *Avance sur loyer*, *Durée du bail*, *Préavis*, *Disponible à partir du* |
  | SEARCH · SALE | *Budget maximum* | nothing else |
  | LISTING · SALE | *Prix de vente demandé* | nothing else |

  "Rental" is any `listingType` other than `SALE`, as in `MandateContractGenerator.generate`.
- **Values as `MandateContractGenerator` prints them:**
  - price: `formatter.money(price.amount, price.currency)`, plus ` / jour|semaine|mois|trimestre|an` from `price.periodicity` when it is DAILY, WEEKLY, MONTHLY, QUARTERLY or YEARLY;
  - deposit, advance, lease term and notice: `N mois` when > 0, else no row;
  - moving period: `MandateLabels.MOVE_IN_LABELS`;
  - availability: `formatter.date(LocalDate)`, the tenant's format with the year.
- **Amounts in full** (DESIGN.md: an amount in a contract is never short), through web-core's `TenantFormatter`, never a hard-coded pattern or "FCFA".
- **Outcome wording comes only from `MandateOutcomes`** (DRY-1): no sentence copied into a second controller.
- **The edit page is untouched**: `MandateController.edit` / `save`, `templates/mandate/edit.html`. It keeps returning to the mandate page.
- **Every page works without JavaScript** (WEB-1). No new script behaviour: `mandate.js`'s estimate keeps working as it does.
- **Release order (API-5, DRY-4):** the web-core release, then the `ndopify-web-core.version` bump in the root `pom.xml`, then the Partner Central tasks build on the released version, never a `-SNAPSHOT`.

## Review Focus

- **A rental listing with both a moving period and an availability date** shows only *Disponible à partir du*. A rental search with an availability date shows only *Emménagement souhaité*. Each template prints one of the two, never both (test in Task 2).
- **A legacy mandate with `listingType` UNKNOWN** is previewed as a rental, as the generator's template choice does, not as a sale (test in Task 2).
- **A tenant without `monetaryFormat`, or a price in a currency other than the tenant's**, prints `<number> <currencyCode>`, exactly as ndopify-server's `money` (test in Task 1).
- **An outcome flash on a mandate that left ASSIGNED/PENDING_APPROVAL in between** (signed, cancelled) is passed on to the mandate page, not dropped: Spring consumes a flash on the GET it targets (test in Task 4).
- **The customer or the location lookup failing** leaves only that part out of the identity line. The page still renders, and the send still works (OPS-4) (test in Task 3).

---

### Task 1: Full amounts in web-core's `TenantFormatter`, released

**Files:**
- Modify: `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/TenantFormatter.kt`
- Test: `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/TenantFormatterTest.kt` (fixtures: `TenantFixtures`)
- Modify after the release: root `pom.xml` (`ndopify-web-core.version`)

**Interfaces:**
- Produces: `fun money(amount: Long, currencyCode: String = tenant.currencyCode): String`. The amount in full, as ndopify-server's `TenantFormatter.money`: `tenant.monetaryFormat` when `currencyCode` is the tenant's and the format isn't blank, else `numberFormat` (default `#,##0`) followed by `" $currencyCode"`. Grouping spaces are non-breaking (U+00A0), as `count` does, so an amount never wraps on a page.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `money - prints the amount in full with the tenant's monetary format`() =
    assertEquals("150 000 FCFA", TenantFormatter(tenant(monetaryFormat = "#,##0 FCFA")).money(150_000))
@Test fun `money - without a monetary format, the number format and the currency code`() =
    assertEquals("150 000 XAF", TenantFormatter(tenant(monetaryFormat = "")).money(150_000, "XAF"))
@Test fun `money - another currency than the tenant's prints its code`() =
    assertEquals("2 500 EUR", TenantFormatter(tenant(monetaryFormat = "#,##0 FCFA")).money(2_500, "EUR"))
@Test fun `money - never the short form`() =
    assertEquals("45 000 000 FCFA", TenantFormatter(tenant(monetaryFormat = "#,##0 FCFA")).money(45_000_000))
```

Build the tenant with the existing `TenantFixtures` (French locale, currency `XAF`, symbol `FCFA`), adding a `monetaryFormat` parameter if it has none. Where the space between the number and `FCFA` comes from the pattern itself, assert what the formatter outputs after the non-breaking replacement.

- [ ] **Step 2: Run them and confirm they fail.** `cd modules/ndopify-web-core && mvn test -Dtest=TenantFormatterTest`. Expected: compilation failure, `money` unresolved.
- [ ] **Step 3: Implement `money`**, with a KDoc saying it mirrors ndopify-server's `money` (for contract-like text) and that `compactMoney` stays the default for display. Update the class KDoc's "An amount is shown short" sentence to name both.
- [ ] **Step 4: Run them and confirm they pass**, then `mvn verify` in the module (ktlint, coverage).
- [ ] **Step 5: Commit** `feat(web-core): format an amount in full, as the contract does`, then release web-core by its flow (*Versioning and Release* in `modules/ndopify-web-core/CLAUDE.md`). Bump `ndopify-web-core.version` in the root `pom.xml` to the released version in a `fix dependencies: ndopify-web-core <version>` commit.

### Task 2: The preview's rows, `MandateContractPreviews`

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractPreviews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractPreviewsTest.kt`

**Interfaces:**
- Consumes: `TenantFormatter.money` (Task 1), `MandateLabels.propertyType`, `MandateLabels.MOVE_IN_LABELS`.
- Produces:
  - `data class ContractTermView(val term: String, val value: String, val hint: String? = null)`
  - `data class ContractPreviewView(val identity: String, val terms: List<ContractTermView>, val warning: Boolean)`. `warning` is true for a PENDING_APPROVAL mandate.
  - `object MandateContractPreviews { fun of(mandate: Mandate, customerName: String?, locations: Map<Long, Location>, formatter: TenantFormatter): ContractPreviewView }`

The builder follows the Global Constraints' table and values:
- **Identity:** `propertyType · "<city> — <neighbourhoods, comma-separated>" · customerName`. The sector is left out when the city isn't in `locations`, and the name when null or blank. The neighbourhoods part is left out when none resolve.
- **Lease term:** a rental without one (null or ≤ 0) gives `ContractTermView("Durée du bail", "non précisée", <the hint>)`.
- **Months:** joined with a non-breaking space (`"12 mois"`).
- **KDoc:** names the four `ndopify-server/src/main/resources/mandate/contract/*.mjml` templates and `MandateContractGenerator` as the source the rows must keep matching.

- [ ] **Step 1: Write the failing tests**, one per row of the table plus the edge cases, asserting `terms.map { it.term to it.value }`:
  - `a rental search previews its rent and its terms in the template's order`. Price 180 000 MONTHLY, deposit 2, advance 3, lease 12, notice null, moving WITHIN_1_MONTH → `[Loyer maximum to "180 000 FCFA / mois", Caution to "2 mois", Avance sur loyer to "3 mois", Durée du bail to "12 mois", Emménagement souhaité to "Dans moins d'1 mois"]`. Use the formatter's own output for spaces.
  - `a rental listing shows its availability date, never its moving period`: notice 1 and availableFrom 2027-01-15 give `Préavis to "1 mois"` and `Disponible à partir du to formatter.date(LocalDate.of(2027, 1, 15))`, and no *Emménagement souhaité* row even with a moving period set.
  - `a rental search never shows an availability date`.
  - `a sale search shows only its budget` (*Budget maximum*, no periodicity for `PeriodicityType.NONE`, and no row for a lease term or deposit set on it).
  - `a building sale listing shows only its asking price` (*Prix de vente demandé*).
  - `a rental without a lease term says non précisée with the hint`, with `hint` equal to the exact sentence.
  - `a zero deposit, advance or notice has no row`.
  - `an UNKNOWN listing type is previewed as a rental` (*Loyer maximum*).
  - `the identity reads type, sector and customer`: `"Appartement · Douala — Bonapriso, Akwa · Jeanne Ngo"`.
  - `the identity without a property type says Tout type de bien`.
  - `the identity leaves out the sector without locations and the name without a customer` → `"Appartement"`.
  - `only a PENDING_APPROVAL mandate has the warning`.
- [ ] **Step 2: Run them and confirm they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=MandateContractPreviewsTest`. Expected: compilation failure.
- [ ] **Step 3: Implement `MandateContractPreviews.of`** and the two views. They are pure, with no client and no `Model`.
- [ ] **Step 4: Run them and confirm they pass.**
- [ ] **Step 5: Commit** `feat(npc): build the contract preview of a mandate's terms`.

### Task 3: The section on the contract page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (port the prototype's `.contract-preview*` rules and their 640 px media query from `v2/assets/css/home.css`)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the contract page paragraph under *Pages*)
- Test: `.../ui/mandate/MandateContractControllerTest.kt`, `.../ui/mandate/MandateContractTemplateTest.kt`

**Interfaces:**
- Consumes: `MandateContractPreviews.of` (Task 2); `NdLocationClient`, through `SectorValidator(locationClient, tenantContext).locations(listOf(mandate.cityId) + mandate.neighborhoodIds)`, as `MandateController` does.
- Produces: model attribute `preview: ContractPreviewView`, which Task 4 doesn't touch.

Controller:
- Inject `NdLocationClient`.
- In `render`, read the customer once through the existing `lookup` (the e-mail hint keeps using it as its fallback). Its name is `listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")`, null when blank, as `MandateViews` does.
- Read the locations through `lookup`, with `emptyMap()` on failure.
- Add `preview` to the model.

Template:
- Port the prototype's `<section class="contract-preview" aria-labelledby="contract-preview-title">`: the `h2`, the identity `<p>`, and a `<dl class="review">` with one `review__item` per `preview.terms`. A term with a `hint` renders `<p class="contract-preview__hint">` inside its `dd`.
- Below it, `<a class="review__edit" th:href="@{/mandates/{id}/edit(id=${mandate.id})}">Modifier le mandat</a>`.
- When `preview.warning`, the `contract-preview__warning` line with the warning icon fragment and `id="contract-preview-warning"`, and the link gets `aria-describedby="contract-preview-warning"`.
- Update the template's header comment and the `<head>` description, as the prototype did.

- [ ] **Step 1: Write the failing tests.**
  - Controller:
    - `show - previews the mandate's terms`: the model's `preview.terms` starts with `Loyer maximum`.
    - `show - a customer that can't be read leaves the name out of the preview`.
    - `show - locations that can't be read leave the sector out`: the location client throws `RestClientException`, and the view is still `mandate/contract`.
  - Template, asserting on the rendered HTML:
    - `the preview sits above the form` (index of `Ce que le client signera` < index of `<form`);
    - `the preview links to the edit page` (`href="/mandates/<id>/edit"`);
    - `a PENDING_APPROVAL mandate warns that editing cancels the sent contract` (the exact sentence and the `aria-describedby`);
    - `an ASSIGNED mandate has no warning`;
    - `a rental without a lease term shows non précisée and its hint, and no commission estimate`;
    - `a field error still renders below the preview`.

  Save each rendered state with `ScriptFixtures.write`, so the page-script test runs `app.min.js` on it.
- [ ] **Step 2: Run them and confirm they fail.** `mvn test -Dtest='MandateContract*Test'`.
- [ ] **Step 3: Implement** the controller, template and CSS, then update the controller's KDoc and the module's `CLAUDE.md` contract paragraph (DOC-3): the section, its sources (the four templates), and that it must change with them.
- [ ] **Step 4: Run** `mvn verify` in the module (it includes the page-script test) and confirm everything passes.
- [ ] **Step 5: Commit** `feat(npc): show what the customer signs on the contract page`.

### Task 4: Sending lands back on the contract page, with its outcome

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomes.kt`
- Modify: `.../ui/mandate/MandateController.kt` (its private `outcome(...)` delegates to `MandateOutcomes`, with unchanged behaviour)
- Modify: `.../ui/mandate/MandateContractController.kt`, `templates/mandate/contract.html`, `modules/ndopify-partner-central/CLAUDE.md`
- Test: `.../ui/mandate/MandateOutcomesTest.kt`, `MandateContractControllerTest.kt`, `MandateContractTemplateTest.kt`. `MandateControllerTest` / `MandateTemplateTest` must stay green with no change.

**Interfaces:**
- Produces:
  - `object MandateOutcomes { fun text(outcome: String, words: MandateRules.PartyWords, to: String, sale: Boolean): String?; fun style(outcome: String): String }`
  - `text` holds every sentence `MandateController.outcome` has today, moved verbatim (`to` is `"à <e-mail>"` or `words.to`), and returns null for an unknown outcome.
  - `style` returns `warning` for CHANGED, `error` for FAILED and EMAIL_CONFLICT, else `success`.
  - The outcome constants stay on `MandateController`.

`MandateContractController`:
- **After a POST** (`act`): `SENT`, `RESENT`, `EMAIL_CONFLICT` and `FAILED` redirect to `/mandates/{id}/contract`. `CHANGED` still redirects to `/mandates/{id}`. The POST's error path for a missing or no-longer-sendable mandate also stays on `/mandates/{id}` with `CHANGED`.
- **`show`:** reads `model.getAttribute(MandateController.OUTCOME)`. When the mandate isn't SENDABLE, it re-adds that outcome as a flash before `redirect:/mandates/{id}`, so the mandate page shows it. Otherwise `render` adds `outcomeText` (`MandateOutcomes.text(outcome, words, email?.let { "à $it" } ?: words.to, sale)`) and `outcomeStyle`.
- **The unreadable-contract redirect** (`FAILED` to the mandate page) is unchanged.

Template: port the mandate page's flash block (`templates/mandate.html`, `data-mandate-flash`) as `data-contract-flash`, under the `page-intro`, at the prototype's position.

- [ ] **Step 1: Write the failing tests.**
  - `MandateOutcomesTest`:
    - `sent names the address`: `"Mandat envoyé à a@b.cm pour signature."`;
    - `email-conflict is worded for the landlord`: contains `"du bailleur"`;
    - `an unknown outcome has no text`;
    - `changed is a warning, email-conflict and error are errors, sent is a success`.
  - Controller, changing today's `send - posts the terms and redirects to the mandate`:
    - `send - posts the terms and comes back to the contract page` (`redirect:/mandates/1/contract`, flash `sent`);
    - `send - sending again says resent on the contract page`;
    - `send - an e-mail conflict comes back to the contract page`;
    - `send - a server error comes back to the contract page`;
    - `send - a mandate that moved on goes to the mandate page` (409 → `redirect:/mandates/1`, `changed`);
    - `show - renders the outcome flash` (`flashAttr(OUTCOME, SENT)`, the model's `outcomeText` and `outcomeStyle == "success"`);
    - `show - passes the outcome on to the mandate page when the mandate can't be sent any more` (an APPROVED mandate with `flashAttr(OUTCOME, SENT)` → `redirect:/mandates/1`, the output flash map carrying `sent`);
    - `show - without an outcome there is no flash`.
  - Template: `the sent flash is a status at the top of the page` (`role="status"`, the sentence, before `Ce que le client signera`) and `an error flash is an alert`.
- [ ] **Step 2: Run them and confirm they fail.** `mvn test -Dtest='MandateOutcomesTest,MandateContract*Test'`.
- [ ] **Step 3: Implement it.** First move the wording into `MandateOutcomes` and run `MandateControllerTest` and `MandateTemplateTest` green: that is a refactor step of its own (TDD-6). Then change the contract controller and template. Update the controller's KDoc (outcome → target page) and the module `CLAUDE.md` sentence "its outcomes are `sent` / `resent` …" to say where each lands (DOC-3).
- [ ] **Step 4: Run** `mvn verify` in `modules/ndopify-partner-central` and confirm everything passes.
- [ ] **Step 5: Commit** `feat(npc): come back to the contract page after sending it`.
