# Mandate: Capture the Customer's Nationality — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Both public wizards ask for the customer's nationality, which is stored on the mandate. The mandate page shows it in the contact card, with an *Expat* badge when the country is not the tenant's. The offer card shows only that badge before acceptance. The agent corrects the nationality for that mandate only on the edit page.

**Architecture:**
- `ndopify-dto` gains an optional `nationality` (an ISO 3166-1 alpha-2 code) on `CreateMandateRequest`, `UpdateMandateRequest` and `Mandate`, and a derived `expat: Boolean` on `Mandate` and `MandateSummary`. It is released first.
- `ndopify-server` stores the code in a new nullable `T_MANDATE.nationality` column and validates it against `Locale.getISOCountries()`. An update without the field keeps the stored value.
- The server owns the expat rule (`nationality != tenant.countryCode`, never stored) and sends `expat` with every mandate. It hides the raw `nationality` from an agent who is only offered the mandate.
- `ndopify-partner-central` builds the country list (the tenant's country first, then French names in French collation) in one `Nationalities` object. It requires the field in both wizards, shows it on the mandate page and edits it on the edit page. It shows the badge on the offer card from `MandateSummary.expat`.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `java.util.Locale` and `java.text.Collator`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/448 — the enriched story (the design artifact), ACs AC-1 to AC-16 (with AC-11b).

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1, AC-2, AC-4 | Task 4: `PendingMandateTest`, `FindPropertyControllerTest`, `FindPropertyTemplateTest` |
| AC-3 | Task 4: `PendingListingTest`, `OfferPropertyControllerTest`, `OfferPropertyTemplateTest` |
| AC-5 | Task 4: `review submits the nationality`; Task 2: `GetMandateEndpointTest` `returns the nationality and expat` |
| AC-6, AC-7 | Task 2: `CreateMandateEndpointTest`, `UpdateMandateEndpointTest` `rejects an unknown nationality`, `MandateNationalityTest` |
| AC-8, AC-9 | Task 2: `UpdateMandateEndpointTest` `keeps the nationality when the update omits it`, `changes only this mandate's nationality` |
| AC-10, AC-11, AC-11b, AC-12 | Task 5: `MandateViewsTest`, `MandateTemplateTest` |
| AC-13, AC-14 | Task 5: `MandateEditRulesTest`, `MandateEditTemplateTest`, `MandateControllerTest` |
| AC-15 | Task 5: `MandateSummariesTest` `keeps expat`, `AssignmentViewsTest`, `HomeTemplateTest` `offer card shows only the Expat badge`, `Expat badge sits in the CTA row`, `Expat badge stays while confirming a decline` |
| AC-16 | Task 2: `GetMandateEndpointTest` `hides the nationality from the offered agent`, `SearchMandateEndpointTest` `offered-to returns expat without the nationality`, `MandateAccessServiceTest` `canSeeNationality` |

**Approved prototype (on the default branch with this plan; the baseline to port, not to design again):**

- `modules/ndopify-partner-central/src/main/html/v2/find-property.html` — step *Vos coordonnées*, made of the *Nationalité* select, its hint and the error summary (`?sample=contact`, `?sample=nationality-missing`), and the review line (`?sample=nationality-expat`).
- `modules/ndopify-partner-central/src/main/html/v2/offer-property.html` — the same, for *Proposer un bien*.
- `modules/ndopify-partner-central/src/main/html/v2/mandate.html` — the contact card's *Nationalité* line, the *Expat* badge and the *Modifier* link (`?id=203` Cameroun, `?id=202` France + *Expat*, `?id=201` *Non renseignée*).
- `modules/ndopify-partner-central/src/main/html/v2/mandate/edit.html` — the *Nationalité* group (`?id=202` pre-selected, `?id=208` *Non renseignée*).
- `modules/ndopify-partner-central/src/main/html/v2/index.html` — the *Mandats proposés* offer card with the *Expat* badge in its CTA row (`.assignment__cta`: the badge on the left, *Accepter* / *Refuser* on the right, wrapping above the full-width buttons below 640 px; revision approved by the user 2026-12-01), an expat sample (103) and ones without.
- `modules/ndopify-partner-central/src/main/html/v2/assets/css/{find-property,home}.css` — the error summary, the nationality line and `status-tag--profile`.
- `modules/ndopify-partner-central/src/main/html/v2/README.md` — the #448 record: states, journey note, critique.

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`, plus `DESIGN.md` (root). `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched: the web interest form keeps sending no nationality.
- **API-3 / API-1:** additive only. `nationality: String? = null` on the three DTOs. `expat: Boolean = false` on `Mandate` and `MandateSummary`, which is output only and never read from a request. `MandateSummary` carries no `nationality`. On create, a missing value stores none. On update, a missing value (null) keeps the stored one. A blank value is treated as null.
- **API-4 / SEC-1:** an unknown code is 400 `HTTP_INVALID_PARAMETER` on the parameter `nationality` (the existing `invalid(name)` of `MandateService`), and nothing is written. Create checks it right after the e-mail check (`EMAIL_ADDRESS_INVALID` stays first), before `LISTING_NOT_FOUND` and `MANDATE_RATE_LIMITED`. Update checks it with the rental terms, before any lock or 409. The value is trimmed and upper-cased, then must be in `Locale.getISOCountries()`.
- **API-5 / DRY-4:** the DTO change is merged and released, and `<ndopify-dto.version>` is bumped, before the server and Partner Central build against it (Task 1 is the gate). Deploy order: DTO release, then the server, then Partner Central.
- **DATA-1 / DATA-2 / DATA-3:** a **new** script, the next free version after the highest in `db/migration/common/` at implementation time. #446's plan claims `V31_0`, so this is `V32_0__mandate-nationality.sql` if #446 lands first. Its content is `ALTER TABLE T_MANDATE ADD COLUMN nationality VARCHAR(2) NULL;`. It is nullable with no backfill, and existing rows read as none. Never edit an applied script.
- **TEN-1:** `MandateEntity` is already `@TenantId`, so the new column adds no predicate.
- **AUTH-2 / AUTH-3 / PRIV-6:** access to the endpoints is unchanged. The raw `nationality` is returned only to the mandate's agent, an admin or the customer (`MandateAccessService.canSeeNationality`). An agent who is only offered the mandate (PENDING assignment) gets `expat` with `nationality = null`, on `GET /v1/mandates/{id}` and on the `offered-to` search alike. A search never carries the code. The value is changed through `POST /v1/mandates/{id}` (the mandate's agent, an admin).
- **PRIV-1 / PRIV-2 / PRIV-13:**
  - The purpose is to help the mandate's agent adapt how they work with the customer.
  - The value is stored once, on the mandate (never on `T_CUSTOMER` / `T_PARTY`), and its retention is the mandate row's.
  - The code is never in `MandateSummary`, the offer card, *Mes mandats*, e-mails, Telegram messages, the contract, a log line or an error message. Before acceptance, only the derived `expat` flag reaches the offered agent: the product owner accepted that risk (the story's *Discrimination* risk).
  - **BIND-1:** the repository has no data classification or provider register; this is reported in the PR, not invented.
- **PRIV-22 / DS-4:** the hint under the field is true only while that access holds — « Votre nationalité aide votre agent à adapter son accompagnement. Seul l'agent chargé de votre demande la voit. » Neither a co-broking agent nor an offered (not yet accepted) agent sees it.
- **DRY-1 / SOC-1:** the expat rule and the code check live once, on the server, in `mandate/server/service/MandateNationality`. Partner Central never recomputes expat: it reads `Mandate.expat` / `MandateSummary.expat`. The country list, the French names and the « Indiquez votre nationalité. » error live once, in Partner Central's `ui/mandate/Nationalities`.
- **KISS-1 / YAGNI-1:**
  - Use a native `<select>`, with no slim-select, no new script and no countries table or endpoint.
  - The error summary is a one-off of the contact step (user, 2026-12-01). It is not a DESIGN.md component.
- **WEB-1 / WEB-2 / A11Y-2 / A11Y-5:**
  - The steps post without JavaScript, and the server refuses a missing or unknown code with the error in text.
  - The field has a visible `<label for>`, `autocomplete="country"` and the hint through `aria-describedby`.
  - The error sits next to the field and in the summary at the top of the step, and every other answer is kept.
- **A11Y-4 / DS-1 / DS-2:**
  - *Expat* is the new kind badge `status-tag--profile`: a filled ink pill (`text-default` background, white text), the same shape and size as `status-tag--type`.
  - It always carries its word, never colour alone. On the mandate page it appears beside the *Nationalité* line in the contact card, never in the mandate header. On the offer card it sits in the CTA row (`.assignment__cta`), left of the actions, and wraps above them below 640 px; it is never in the card's title row.
  - It is added to `DESIGN.md` under *Status badges* → *Kind badges*: a filled ink variant for a customer attribute, never a status colour, always with its text.
- **DS-5:** port the approved prototype's markup, copy and CSS. Do not design them again.
- **WEB-5:** French UI. Country names come from `Locale.of("", code).getDisplayCountry(Locale.FRENCH)`, sorted with `Collator.getInstance(Locale.FRENCH)`.
- **TDD-2 / TDD-3:** tests go through the endpoints, the rules, the controllers (MockMvc) and the rendered templates (real Thymeleaf), with `kotlin.test` and mockito-kotlin.
- **DOC-2 / DOC-3:** KDoc on the new DTO fields and on `Nationalities`. `modules/ndopify-server/CLAUDE.md` (mandate bullet) and `modules/ndopify-partner-central/CLAUDE.md` (the two wizards, the mandate page's contact card with its now-present *Modifier* link, the edit page) change in the same PR.

## Review Focus

1. **The update must not wipe the value.** `POST /v1/mandates/{id}` without `nationality` keeps the stored code. An older Partner Central, or any client that does not send it, must not erase it. Pinned by Task 2's `keeps the nationality when the update omits it`.
2. **A code that is valid but in lower case or padded.** ` fr` is stored as `FR`, and a blank value is stored as null (create) or kept (update). A three-letter code (`FRA`) or `XX` is a 400 with nothing written. Pinned by Task 2's endpoint tests.
3. **A hand-edited select value in the wizards and on the edit page.** A code outside the list re-renders the step or the form with the French error and every other answer kept, never a 400 page from the server. Pinned by Task 4's and Task 5's rules tests (`Nationalities.error("XX")`).
4. **The origin-listing path.** A request seeded from a listing (`originListingId`) takes its criteria from the listing, but the nationality from the request. Pinned by Task 2's origin test.
5. **The expat rule with an odd tenant code.** The comparison ignores case (`cm` vs `CM`). A tenant with a blank `countryCode` gives `expat = false` and puts no country first, rather than calling every customer an expat. Pinned by Task 2's `MandateNationalityTest` and Task 3's `NationalitiesTest`.
6. **The offered agent sees the badge, never the country (AC-15, AC-16).** `GET /v1/mandates/{id}` and `GET /v1/mandates?offered-to=` as the offered agent return `expat = true` and `nationality = null`. The assigned agent, an admin and the customer get both. Pinned by Task 2's `GetMandateEndpointTest`, `SearchMandateEndpointTest` and `MandateAccessServiceTest`, and by Task 5's `HomeTemplateTest` (no country, name or contact on the offer card).

---

### Task 1: DTO — `nationality` on the mandate contracts (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/CreateMandateRequest.kt`, `UpdateMandateRequest.kt`, `Mandate.kt`

**Interfaces:**
- Produces:
  - `nationality: String? = null` on `CreateMandateRequest` (after `preferredContactPeriod`), `UpdateMandateRequest` (before `comments`) and `Mandate` (after `preferredContactPeriod`).
  - `expat: Boolean = false` on `Mandate` (after `nationality`) and `MandateSummary`.
- Modify also: `MandateSummary.kt`.

- [ ] **Step 1:** Add the field with KDoc. On `CreateMandateRequest` and `Mandate`: `/** The customer's nationality, an ISO 3166-1 alpha-2 code ("CM"); null when not given. */`. On `UpdateMandateRequest`: `/** The corrected nationality, an ISO 3166-1 alpha-2 code; null keeps the mandate's. */`. On `expat`: `/** True when the customer's nationality is known and isn't the tenant's country; derived by the server, never stored. */`. Add to `Mandate.nationality`'s KDoc: `null for an agent only offered the mandate`.
- [ ] **Step 2:** `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS.
- [ ] **Step 3:** Commit (`feat(dto): add the mandate's nationality`), merge, and let `ndopify-dto-main.yml` release it. Then bump `<ndopify-dto.version>` in the root `pom.xml` to the released version (`fix dependencies: ndopify-dto <version>`). Tasks 2–5 build against that version.

### Task 2: Server — store and validate the nationality

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V32_0__mandate-nationality.sql` (renumber to the next free version, see Global Constraints)
- Create: `mandate/server/service/MandateNationality.kt`; test `src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateNationalityTest.kt`
- Modify: `mandate/server/domain/MandateEntity.kt` (`@Column(name = "nationality") val nationality: String? = null`), `mandate/server/service/MandateService.kt` (`create`, `update`, KDoc error order), `mandate/server/service/MandateAccessService.kt` (`canSeeNationality`), `mandate/server/mapper/MandateMapper.kt`, `mandate/server/endpoint/MandateEndpoints.kt` (`get`, `search`: the tenant's `countryCode` read once per request through `TenantService.findById(TenantContext)`)
- Test also: `SearchMandateEndpointTest.kt`, `src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt` (create it if absent)
- Modify: `modules/ndopify-server/CLAUDE.md` (mandate bullet: `T_MANDATE.nationality`, `V32_0`, the validation, update-keeps-on-null, stored on the mandate only and never on the customer, the derived `expat`, and the offered agent reading `expat` without the code)
- Test: `src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt`, `UpdateMandateEndpointTest.kt`, `GetMandateEndpointTest.kt` and their fixtures under `src/test/resources/db/test/mandate/`

**Interfaces:**
- Consumes: Task 1's DTO fields.
- Produces:
  - `object MandateNationality { fun normalize(value: String?): String?` (null for null or blank, otherwise trimmed and upper-cased; it throws `IllegalArgumentException` for an unknown code, which `MandateService` turns into `invalid("nationality")`) `; fun isExpat(nationality: String?, tenantCountry: String?): Boolean }` (true only when both are known codes and they differ, ignoring case).
  - `MandateAccessService.canSeeNationality(mandate: MandateEntity): Boolean`: an admin, the mandate's agent or its customer.
  - `MandateMapper.toMandate(entity, visitFee, tenantCountry: String?, withNationality: Boolean)` and `toMandateSummary(entity, tenantCountry: String?)`, which fill `expat` and blank `nationality` unless `withNationality`.
  - `GET /v1/mandates/{id}` returns `nationality` as stored (upper case, or null) to those who may see it, and `expat` to every reader.

- [ ] **Step 1: Write the failing endpoint tests**
  - `CreateMandateEndpointTest`:
    - `stores the nationality` sends `"FR"`, and the saved entity has `FR`.
    - `normalizes the nationality` sends `" fr"` and gets `FR`.
    - `stores no nationality when blank or missing` sends `""` and null, and both store null.
    - `rejects an unknown nationality` sends `"XX"` and `"FRA"`: 400, `HTTP_INVALID_PARAMETER`, `error.parameter.value == "nationality"`, no new `T_MANDATE` row.
    - `takes the nationality from the request on an origin listing` sends `originListingId` with `"NG"` and gets `NG`.
  - `UpdateMandateEndpointTest`:
    - `changes the nationality` takes a fixture row with `CM`, sends `"FR"` and gets `FR`.
    - `keeps the nationality when the update omits it` sends null, and `CM` stays.
    - `changes only this mandate's nationality` uses a second mandate of the same customer, `CM`, which stays `CM` (AC-9).
    - `rejects an unknown nationality` gets a 400 on `nationality`, and the row and its `version` are unchanged.
  - `GetMandateEndpointTest`:
    - `returns the nationality and expat`: with fixture `FR` (tenant `CM`), the assigned agent gets `FR` / `expat = true`.
    - `CM` gets `expat = false`, and a legacy row (NULL) gets null / false.
    - `hides the nationality from the offered agent` (AC-16): called as the agent of a PENDING assignment of a fixture mandate with `FR` (tenant `CM`), it gets 200 with `nationality == null` and `expat == true`.
    - `returns the nationality to the customer and to an admin` (AC-16): both get `FR`.
  - `SearchMandateEndpointTest`:
    - `offered-to returns expat without the nationality` (AC-15, AC-16): as the offered agent, `GET /v1/mandates?offered-to=<agent>` returns the `FR` mandate's summary with `expat == true`, and the raw JSON body has no `nationality` key.
    - `offered-to returns no expat for a tenant-country or unknown nationality` (AC-15): the `CM` and NULL fixtures have `expat == false`.
  - `MandateAccessServiceTest` (AC-16): `canSeeNationality` is true for an admin, the mandate's assigned agent and its customer; false for an agent with only a PENDING assignment and for any other agent.
  - `MandateNationalityTest`:
    - `normalize`: `" fr"` → `FR`, `""` → null, `"XX"` / `"FRA"` throw.
    - `isExpat`: `("FR","CM")` is true. `("CM","cm")`, `(null,"CM")` and `("FR","")` are false.

- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest='CreateMandateEndpointTest,UpdateMandateEndpointTest,GetMandateEndpointTest,SearchMandateEndpointTest,MandateNationalityTest,MandateAccessServiceTest'` → the new tests FAIL (unknown column, unresolved reference, or null returned).

- [ ] **Step 3: Implement.**
  - Write the migration (`ALTER TABLE T_MANDATE ADD COLUMN nationality VARCHAR(2) NULL;`), the entity field and the mapper line.
  - Write `MandateNationality`. In `MandateService`, add a private `nationality(value: String?): String?` that calls `MandateNationality.normalize` and turns its exception into `invalid("nationality")`.
  - In `MandateEndpoints`, `get` passes `access.canSeeNationality(mandate)` and the tenant's `countryCode` to the mapper. `search` passes the country to `toMandateSummary`.
  - `create` calls it right after `emailVerification.ensureDeliverable` and stores the result from the **request**, never `criteria`.
  - `update` calls it next to `validateRentalTerms` and stores `nationality(request.nationality) ?: mandate.nationality`.
  - Update both KDocs: add the 400 on `nationality` to the error order, and state that an omitted value keeps the stored one.
  - Update the fixture SQL with the `nationality` values the tests read.

- [ ] **Step 4:** Re-run the six test classes → PASS. Then `mvn verify` in `modules/ndopify-server` → BUILD SUCCESS (ktlint, coverage gate).

- [ ] **Step 5:** Commit `feat(server): store and validate the mandate's nationality` (`Refs #448`).

### Task 3: Partner Central — `Nationalities`, the one country list

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/Nationalities.kt`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/NationalitiesTest.kt`

**Interfaces:**
- Produces, on `object Nationalities`:
  - `data class Option(val code: String, val name: String)`
  - `fun options(tenantCountry: String?): List<Option>` — the tenant's country first, when it is a known code, then every other ISO code by French name in French collation.
  - `fun name(code: String?): String?` — the French name, or null for null, blank or unknown.
  - `fun normalize(value: String?): String?` — trimmed, upper case, or null when blank.
  - `fun error(value: String?): String?` — « Indiquez votre nationalité. » for null, blank or unknown, otherwise null.

- [ ] **Step 1: Write the failing tests**
  - `options lists the tenant country first`: `options("CM").first() == Option("CM", "Cameroun")`.
  - `options sorts the others in French order`: `options("CM").drop(1).map { it.name }` equals itself sorted with `Collator.getInstance(Locale.FRENCH)`. *Afrique du Sud* comes before *Algérie*, and *Égypte* sorts with the *E*s, not after *Z*.
  - `options lists every ISO country once`: `options("CM").map { it.code }.toSet() == Locale.getISOCountries().toSet()` and the size matches.
  - `options without a tenant country`: `options("")` is the full French-sorted list.
  - `name`: `name("FR") == "France"`, `name("fr") == "France"`, `name("XX") == null`, `name(null) == null`.
  - `error`: null for `"CM"`. « Indiquez votre nationalité. » for `null`, `""`, `"XX"` and `"FRA"`.

- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest=NationalitiesTest` → FAIL (unresolved reference).
- [ ] **Step 3:** Implement `Nationalities`. Build the sorted list once (a `val`), and look names up with `Locale.of("", code).getDisplayCountry(Locale.FRENCH)`. Its KDoc says expat is the server's rule (`Mandate.expat`), never recomputed here.
- [ ] **Step 4:** Re-run → PASS.
- [ ] **Step 5:** Commit `feat(npc): add the nationality list` (`Refs #448`).

### Task 4: Partner Central — the wizards ask for the nationality (port the prototype)

**Files:**
- Modify: `ui/findproperty/ContactForm.kt`, `ui/findproperty/PendingMandate.kt`, `ui/findproperty/FindPropertyController.kt`, `ui/offerproperty/OfferPropertyForms.kt` (`ContactForm`), `ui/offerproperty/PendingListing.kt`, `ui/offerproperty/OfferPropertyController.kt` (incl. `contactLines`)
- Modify: `src/main/resources/templates/find-property.html`, `offer-property.html` (contact step: select, hint, the one-off error summary; review contact block)
- Modify: `src/main/assets/css/find-property.css` (the summary and field rules ported from the prototype's `find-property.css`; `offer-property` already shares it, else port there too)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (both wizard bullets: the required *Nationalité*, the hint, the summary)
- Test: `FindPropertyControllerTest`, `FindPropertyTemplateTest`, `PendingMandateTest`, `OfferPropertyControllerTest`, `OfferPropertyTemplateTest`, `PendingListingTest`

**Interfaces:**
- Consumes: `Nationalities.options/name/normalize/error` (Task 3), `CreateMandateRequest.nationality` (Task 1).
- Produces: `nationality: String = ""` on both `ContactForm`s; `nationality: String? = null` on `PendingMandate` / `PendingListing`. The model attribute `nationalities: List<Nationalities.Option>` on the contact step, from `Nationalities.options(tenantContext.getTenant().countryCode)`.

- [ ] **Step 1: Write the failing tests** (the same set for each wizard)
  - `Pending*Test`: `contact step is incomplete without a nationality`; `contact step is incomplete with an unknown nationality` (`"XX"`); `toRequest sends the nationality` (`"FR"` ends up in `CreateMandateRequest.nationality`).
  - `*ControllerTest`:
    - `contact without a nationality comes back with its error` (view = the wizard, `errors["nationality"] == "Indiquez votre nationalité."`, first name and e-mail kept).
    - `contact stores the normalized nationality` (`" fr"` → session `FR`).
    - `review submits the nationality` (`argumentCaptor<CreateMandateRequest>`, `nationality == "FR"`).
  - `*TemplateTest`:
    - The contact step renders `select#nationality[name=nationality][required][autocomplete=country]` with a visible `label[for=nationality]` reading *Nationalité*.
    - Its first country option is `CM` / *Cameroun*, and no option is `selected` on a fresh step.
    - The hint text is exact, and the field's `aria-describedby` names the hint.
    - With `errors["nationality"]`, the error sits next to the field, and the step's summary lists « Indiquez votre nationalité. » as a link to `#nationality`.
    - The review shows *Nationalité : France* for `FR`. *Modifier* goes to the contact step with `FR` `selected`.

- [ ] **Step 2:** `mvn test -Dtest='FindProperty*Test,PendingMandateTest,OfferProperty*Test,PendingListingTest'` → the new tests FAIL.

- [ ] **Step 3: Implement.**
  - The contact step's `isComplete` adds `Nationalities.error(nationality) == null`.
  - Both controllers store `Nationalities.normalize(form.nationality)` and add `Nationalities.error` to the step's error map.
  - `toRequest` sets `nationality`.
  - The templates port the prototype's markup and copy verbatim. The review line uses `Nationalities.name`.
  - The error summary renders only when the step has errors. It gets `tabindex="-1"`, and the wizard's page script, which already moves focus to the step, focuses the summary instead when one is present. That is an enhancement: without JS the summary is the first thing in the step.

- [ ] **Step 4:** Re-run → PASS. Then `mvn verify` in `modules/ndopify-partner-central`. The page-script suite (`page-scripts.test.mjs`) runs on the rebuilt fixtures and must stay green.

- [ ] **Step 5:** Commit `feat(npc): ask the customer's nationality in both wizards` (`Refs #448`).

### Task 5: Partner Central — the mandate page, the edit page and the offer card (port the prototype)

**Files:**
- Modify: `ui/mandate/MandateView.kt` (`data class NationalityView(val name: String?, val expat: Boolean)`; `MandateView.nationality: NationalityView`; `MandateView.editable: Boolean` if not already exposed), `ui/mandate/MandateViews.kt` (`NationalityView(Nationalities.name(mandate.nationality), mandate.expat)`), `ui/mandate/MandateController.kt` (the edit page's `nationalities` model attribute, from `Nationalities.options(tenantContext.getTenant().countryCode)`)
- Modify: `ui/mandate/MandateEditForm.kt` (`nationality: String = ""`), `ui/mandate/MandateEditRules.kt` (`errors`: `Nationalities.error` only when the form's value is non-blank; `request`: `nationality = Nationalities.normalize(form.nationality)`, so a kept *Non renseignée* sends null = keep)
- Modify: `src/main/resources/templates/mandate.html` (contact card: the *Nationalité* line, the `status-tag--profile` *Expat* badge, the *Modifier* link to `/mandates/{id}/edit` while `MandateRules.EDITABLE`), `templates/mandate/edit.html` (the *Nationalité* group: the options, the pre-selection, *Non renseignée* only when the mandate has none, the hint « La correction ne vaut que pour ce mandat. »)
- Modify: `src/main/assets/css/home.css` (`.status-tag--profile` and the nationality line, ported from the prototype's `home.css`, tokens only)
- Modify: `DESIGN.md` (*Status badges* → *Kind badges*: `--profile`, a filled ink kind badge for a customer attribute, e.g. *Expat*; never a status colour; always its text; at most one, beside the attribute it qualifies — or, on a card that shows no such attribute (the offer card), on the left of its CTA row, wrapping above the buttons below 640 px — never in an item's header)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the contact card now has a *Modifier* link to the edit page while editable, for this mandate's own fields such as the nationality; the customer's names, e-mail and number still change only through the customer, `POST /v1/mandates/{id}/customer`)
- Modify also: `ui/mandate/MandateSummaries.kt` (copy `expat` into the `Mandate` it builds), `ui/home/AssignmentView` / `AssignmentViews` (`expat: Boolean` from the offer's mandate), `templates/index.html` (the offer card's CTA row, ported from `v2/index.html`: a new `div.assignment__cta` wraps `p.assignment__profile` — rendered only when `expat`, a visually hidden *Profil du client :* then `span.status-tag.status-tag--profile` *Expat* — and the existing `div.assignment__actions[data-actions]`, which keeps its `hidden` while `confirming`; the badge sits outside `[data-actions]`, so neither the server's `hidden` nor `home.js` hides it, and `home.js` needs no change), `src/main/assets/css/home.css` (the `.assignment__cta` rules ported from the prototype's `home.css`, scoped under `.assignment__cta` so the `.assignment__actions` of `mandate.html` and `mandate/document.html` are untouched)
- Test: `MandateViewsTest`, `MandateTemplateTest`, `MandateEditRulesTest`, `MandateEditTemplateTest`, `MandateControllerTest`, `MandateSummariesTest`, `ui/home/AssignmentViewsTest`, `ui/home/HomeTemplateTest`

**Interfaces:**
- Consumes: `Nationalities` (Task 3); `Mandate.nationality`, `Mandate.expat`, `MandateSummary.expat` and `UpdateMandateRequest.nationality` (Task 1).

- [ ] **Step 1: Write the failing tests**
  - `MandateViewsTest`: `nationality of the tenant country` (`CM`, `expat=false` → `NationalityView("Cameroun", false)`); `nationality of an expat` (`FR`, `expat=true` → `("France", true)`); `nationality not given` (null → `(null, false)`).
  - `MandateSummariesTest`: `keeps expat`.
  - `AssignmentViewsTest` (AC-15): `an expat customer's offer` → `expat == true`; `a non-expat or unknown` → false. The view still carries no customer name, id, contact, nationality code or comments.
  - `HomeTemplateTest` (AC-15):
    - `offer card shows only the Expat badge`: an offer with `expat` renders one `.status-tag--profile` reading *Expat* inside the *Mandats proposés* card, and the card's text contains no country name (neither *France* nor *Cameroun*), no customer name and no e-mail or phone.
    - `Expat badge sits in the CTA row`: the card has one `.assignment__cta` whose children are, in order, `p.assignment__profile` (holding the badge) and `div.assignment__actions[data-actions]` (holding *Accepter* and *Refuser*); the badge is not inside `[data-actions]` and not in the card's title row.
    - `Expat badge stays while confirming a decline`: with `confirming` true, `[data-actions]` carries `hidden` and `.assignment__cta .status-tag--profile` is still rendered, with no `hidden` on it or on `.assignment__profile`.
    - `offer card has no badge for a non-expat`: an offer without `expat` renders no `.status-tag--profile` and no `.assignment__profile`; `.assignment__cta` still wraps `[data-actions]`.
  - `MandateTemplateTest`:
    - The contact card reads *Nationalité : Cameroun* with no `.status-tag--profile`.
    - It reads *Nationalité : France* and `.status-tag--profile` with the text *Expat*, inside `.contact-card`, and no `.status-tag--profile` in the mandate header.
    - It reads *Nationalité : Non renseignée* with no badge.
    - The card's *Modifier* `href` is `/mandates/{id}/edit` on ASSIGNED and PENDING_APPROVAL, and it is absent on APPROVED.
  - `MandateEditRulesTest`:
    - `request sends the chosen nationality` (`"fr"` → `FR`).
    - `request keeps the nationality on Non renseignée` (`""` → null).
    - `errors flags an unknown nationality` (`"XX"` → `errors["nationality"]`).
    - `errors accepts no nationality` (`""` → no key).
  - `MandateEditTemplateTest`:
    - The select is pre-selected with `FR` for a mandate with `FR`, and has no *Non renseignée* option.
    - For a mandate with none, *Non renseignée* is selected (value `""`).
    - The first country option is the tenant's.
    - The hint text is exact.
  - `MandateControllerTest`: `edit posts the nationality` (`argumentCaptor<UpdateMandateRequest>`, `nationality == "FR"`); a 409 `MANDATE_VERSION_CONFLICT` re-renders with the posted nationality kept.

- [ ] **Step 2:** `mvn test -Dtest='Mandate*Test,AssignmentViewsTest,HomeTemplateTest'` → the new tests FAIL.

- [ ] **Step 3: Implement.** Port the prototype's markup, copy and CSS. `MandateViews` builds `NationalityView` from `Nationalities.name` and the server's `expat`. The *Nationalité* line belongs to the card: the card hides when the customer read fails, and the line hides with it.

- [ ] **Step 4:** Re-run → PASS. Then `mvn verify` in `modules/ndopify-partner-central` → BUILD SUCCESS.

- [ ] **Step 5:** Commit `feat(npc): show and correct the mandate's nationality` (`Refs #448`).

### Task 6: Verify the whole change

- [ ] **Step 1:** From the repository root, `mvn install -Dheadless=true` → BUILD SUCCESS (local MySQL running).
- [ ] **Step 2: Walk the flows with JavaScript disabled at 390 px.**
  - Submit *Trouver un bien*'s contact step empty: the summary and the field error show, and the other answers are kept.
  - Finish with *France* and the review shows it.
  - As another agent offered the mandate, see only *Expat* on the offer card, left of *Accepter* / *Refuser* at 1024 px and on its own line above the full-width buttons at 390 px; it stays after *Refuser* opens the confirmation.
  - Accept it, open the mandate page and see *Nationalité : France* with *Expat*.
  - Change the nationality to *Cameroun* on the edit page; the badge leaves.
  - Do the same with *Proposer un bien*.
- [ ] **Step 3: The PR description:**
  - The deploy order (DTO → server → Partner Central).
  - The migration's version, renumbered if needed.
  - The BIND-1 note (no data classification or provider register).
  - The coding, API and data, web and privacy definition-of-done checklists, with a `Deviation:` line for any MUST not followed.
