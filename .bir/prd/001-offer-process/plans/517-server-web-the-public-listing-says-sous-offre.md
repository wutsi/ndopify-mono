# The Public Listing Says Sous Offre — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A public visitor opening the published listing of an accepted offer sees *Sous offre* beside the price with a short note, keeps the visit action, and is told no new offer is taken; the state is read from the listing's mandate and never stored.

**Architecture:**
- `ndopify-dto` adds the additive `Listing.underOffer` boolean and is released first.
- `ndopify-server` derives it in `ListingMapper` from the listing's mandate status (`MandateStatus.UNDER_OFFER`, shipped by #516); no migration, no new endpoint.
- `ndopify-web` renders the approved under-offer state on the public listing page (`ListingPage` / `ListingPages` / `templates/listing.html`) with the existing alert, badge and price-card components; the standing prototype `modules/ndopify-web/src/main/html/v2/annonce.html` gets the same variant.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/517 — the enriched story is the design artifact (AC-1 to AC-7, *Assumptions*). Product input: `docs/prd/001-offer-process/README.md` (§5.6, §6 *Accept*, *Public listing*, §9 decisions 3 and 9). Approved prototype (2026-12-05, on the default branch with this plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/listing-public.html` (`under-offer`, `under-offer-sale`), `index.html`, `README.md`. The standing prototype is `modules/ndopify-web/src/main/html/v2/annonce.html`.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/Listing.kt` — the additive flag.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt` — the derivation.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapperTest.kt`, `endpoint/GetListingEndpointTest.kt` — the read's tests.
- `modules/ndopify-server/src/test/resources/db/test/listing/GetListingEndpoint.sql` — the under-offer fixture.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPage.kt`, `ListingPages.kt` — the view fields and their copy.
- `modules/ndopify-web/src/main/resources/templates/listing.html` — the public page.
- `modules/ndopify-web/src/main/assets/css/listing.css` — the alert and price-card state rules.
- `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPagesTest.kt`, `ListingTemplateTest.kt` — the page's tests.
- `modules/ndopify-web/src/main/html/v2/annonce.html`, `v2/assets/css/annonce.css`, `v2/assets/js/annonce.js`, `v2/README.md` — the standing prototype.
- `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-web/CLAUDE.md` — the read and the page documented in the same PR.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1 | Task 4 `ListingPagesTest` (*Sous offre* label, note, alert, title); Task 5 `ListingTemplateTest` (alert, price card, bar) |
| AC-2 | Task 5 `ListingTemplateTest` (the `#visit` popup and its form are present under offer; the CTA is *Contacter l'agent*) |
| AC-3 | Task 4 `ListingPagesTest` (`documentTitle`); Task 5 `ListingTemplateTest` (`<title>`, `og:title`) |
| AC-4 | Task 4 `ListingPagesTest` (not under offer, closed); Task 5 `ListingTemplateTest` (`published`, `closed` unchanged) |
| AC-5 | Task 5 `ListingTemplateTest` (the word, document order, the formatter's price); Task 6 manual 390 px / no-JS walk |
| AC-6 | Task 3 `GetListingEndpointTest` (`public - under offer`, `public - not under offer`, `public - sold/rented`); `ListingMapperTest` |
| AC-7 | Task 3 `GetListingEndpointTest` (`public - not under offer` after the mandate leaves the state); `ListingMapperTest` |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-web`. No `ndopify-web-core`, `ndopify-partner-central` or `ndopify-esignature` change; `DESIGN.md` untouched.
- **API-1, API-2, API-3, API-5:** one additive DTO field with a default; existing fields, enum values, endpoints and error codes untouched. The DTO is merged, released and `<ndopify-dto.version>` bumped before the server and the web app build against it (Task 2 is the gate). No entity, column, storage path or offer field reaches a DTO.
- **TEN-1, TEN-2, TEN-6:** the read stays tenant-filtered; the flag is read from the same tenant-scoped listing and mandate. `GetListingEndpointTest` keeps its second-tenant fixture.
- **AUTH-1, AUTH-2, TRUST-1:** the public listing read stays the same public surface; no new route and no token reliance. The flag is not authorization: the offer refusal remains #516's server rule.
- **PRIV-2, PRIV-6, PRIV-13, PRIV-19:** the public read carries one boolean and the listing's existing public fields; never a mandate id/status, an offer, the buyer, the owner, a document or a contact. No personal data in a log or title. Fixtures are synthetic.
- **SEC-1, SEC-4, SEC-5:** no new input; the existing error responses unchanged. The notice names no party and leaks no existence.
- **SOC-1, SOC-2; DRY-1, DRY-4:** the derivation lives in `ListingMapper`, the page rules in `ui/listing/`; the label and the two sentences exist once in `ListingPages`, the formatter stays the only amount formatter. The shared DTO is released, never copied.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one boolean, one derivation, the approved prototype's components; no stored flag, no new endpoint, no search-page flag, no notification, no new component or token.
- **TDD-1, TDD-2, TDD-3:** write the failing test first, through the endpoint, the mapper and the rendered template, with `kotlin.test` and mockito-kotlin; never assert private internals.
- **DOC-2, DOC-3:** KDoc on the DTO field and the page fields; `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-web/CLAUDE.md` change in the same PR.
- **WEB-1, WEB-2, WEB-3, WEB-4, WEB-5; A11Y-1, A11Y-2, A11Y-4, A11Y-5; DS-1, DS-2, DS-3, DS-5:** the page works without JavaScript, one column at 390 px; the badge carries the word; the alert precedes the content in document order; every amount/date goes through `TenantFormatter`; reuse the approved prototype's `alert`, `badge--info`, `price-card__status` and `price-card__note`, no new variant, hex, size or token.
- **OPS-1:** the web app makes no new call; the existing `NdListingClient` timeouts apply. No new job or configuration key.
- **No migration:** the flag is derived on each read (DATA-3 does not apply); HTML responses stay `no-cache`, so a mandate change is visible on the next request.

## Review Focus

1. **A closed listing must never read *Sous offre*.** A SOLD/RENTED listing whose mandate is left over as `UNDER_OFFER` still shows *Vendu*/*Loué* with no notice and no call to action; the page's closed state wins over the flag. Pinned by Task 4 `ListingPagesTest` (`a closed listing is never under offer`) and Task 5 `ListingTemplateTest` (`closed listing`).
2. **The public read must not leak the deal.** The response adds one boolean; it must never carry the mandate id/status, an offer, the buyer, the owner, a document, a contact or a figure beyond the listing's existing public price. Pinned by Task 3 `GetListingEndpointTest` (`public - under offer` asserts the JSON has `underOffer` and no `mandateStatus`/`offers`).
3. **The notice must not outlive the state.** The flag is read from the mandate on each request and never stored; a mandate that left `UNDER_OFFER` (refused, fallen through, closed) loses the notice. Pinned by Task 3 `public - not under offer` and `ListingMapperTest`.
4. **The visit action must survive the notice.** The under-offer page keeps the published price, conditions, photos, *Contacter l'agent* and the `#visit` form; a visitor can still ask for a visit. Pinned by Task 5 `ListingTemplateTest` (the CTA and the form are present under offer, and the published page is byte-for-byte unchanged otherwise).
5. **The copy must not promise what the code does not do.** The note says an offer was accepted, the listing stays visible and visitable, and no new offer is taken; it never says the deal is closed, the property is sold, or promises a PDF (#519/#520/#521). Pinned by Task 4 `ListingPagesTest` (the exact label and sentences) and Task 5 `ListingTemplateTest`.

---

### Task 1: Port the approved #517 delta into the standing prototype

**Files:**
- Modify: `modules/ndopify-web/src/main/html/v2/annonce.html`, `v2/assets/css/annonce.css`, `v2/assets/js/annonce.js`, `v2/README.md`

**Interfaces:**
- Consumes: the approved prototype `docs/prd/001-offer-process/prototype/listing-public.html` (states `under-offer` and `under-offer-sale`), and the standing prototype's `?sale=1`, `?building=1` and `?state=sold` switches.
- Produces: the standing markup the production template ports in Task 5; the prototype record of the #517 states.

- [ ] **Step 1:** In `v2/annonce.html`, add the under-offer variant from `listing-public.html`: the rental `?state=under-offer` and the sale `?sale=1&state=under-offer` (a building sale reuses the sale variant). Keep the page's published price, conditions, photos, *Contacter l'agent* and `#visit` form; add the info alert above the content, the `price-card__status` badge above the price and the `price-card__note` below the hint; add the badge under the price in the fixed bar. Use the approved copy: *Sous offre*; *Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; aucune nouvelle offre n'est acceptée.*; *Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.* The published and SOLD variants stay unchanged.
- [ ] **Step 2:** In `v2/assets/css/annonce.css`, add the alert (`alert`, `alert__title`, `alert--info`), `price-card__status` and `price-card__note` rules from `listing-public.html`'s `app.css`, with the standing prototype's tokens. No new colour, size or variant.
- [ ] **Step 3:** In `v2/assets/js/annonce.js`, add the `?state=under-offer` switch next to `?state=sold`: it reveals the under-offer blocks, sets the document title (`… — Sous offre — Douala | Ndopify`), and leaves every word in the server-rendered markup (no JavaScript-only content). The published page stays the no-script default.
- [ ] **Step 4:** In `v2/README.md`, record the #517 variant and its relation to `?sale=1`, `?building=1` and `?state=sold`; keep the existing sections.
- [ ] **Step 5:** Open `v2/annonce.html?state=under-offer` and `v2/annonce.html?sale=1&state=under-offer` at 390 px with JavaScript off: the price, the badge, the note and the visit action are present; the SOLD variant is unchanged.
- [ ] **Step 6:** Commit.

```bash
git add modules/ndopify-web/src/main/html/v2
git commit -m "docs(web): port the under-offer listing prototype"
```

### Task 2: DTO — the additive under-offer flag (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/Listing.kt`

**Interfaces:**
- Consumes: #516's `MandateStatus.UNDER_OFFER` (the server derives the flag; the DTO does not carry the enum).
- Produces: `Listing.underOffer: Boolean = false` — true while the listing's mandate is under offer; the public page's only input.

- [ ] **Step 1:** Add the field after `status`, with its KDoc:

```kotlin
/**
 * True while the listing's mandate is under offer — an accepted offer, not yet settled: the public page says
 * « Sous offre » and takes no new offer (#517). Derived on each read, never stored.
 */
val underOffer: Boolean = false,
```

- [ ] **Step 2:** Build the module alone: `cd modules/ndopify-dto && mvn install` → BUILD SUCCESS. The DTO has no tests.
- [ ] **Step 3:** Commit; the shared-module release moves this commit on its own, `ndopify-dto-main.yml` releases it, and `<ndopify-dto.version>` in the root `pom.xml` is bumped before Task 3 builds. If #516's DTO release has not shipped, this additive field may ride in it; otherwise it is a second, small release. Either way the released version is the gate.

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/Listing.kt
git commit -m "feat(dto): expose a listing's under-offer state"
```

### Task 3: Server — derive the flag in the public listing read

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapperTest.kt`, `endpoint/GetListingEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/listing/GetListingEndpoint.sql`
- Modify: `modules/ndopify-server/CLAUDE.md`

**Interfaces:**
- Consumes: `ListingEntity.mandate.status` (`MandateEntity`), `MandateStatus.UNDER_OFFER` (#516), `Listing.underOffer` (Task 2).
- Produces: `ListingMapper.toListing` sets `underOffer = entity.mandate.status == MandateStatus.UNDER_OFFER`; `GetListingResponse.listing.underOffer` on the public read.

- [ ] **Step 1: Write the failing mapper test.**

```kotlin
@Test
fun `toListing maps the mandate's under-offer state`() {
    val mapper = ListingMapper(ImageServiceLocal())

    assertTrue(
        mapper.toListing(
            ListingEntity(mandate = MandateEntity(status = MandateStatus.UNDER_OFFER)),
            emptyList(),
            includeExactLocation = true,
        ).underOffer,
    )
    assertFalse(mapper.toListing(ListingEntity(), emptyList(), includeExactLocation = true).underOffer)
}
```

- [ ] **Step 2: Write the failing endpoint tests and fixture.** In `GetListingEndpoint.sql`, add mandate `8` (`UNDER_OFFER`, tenant 1, the existing customer/agent/city) and a PUBLISHED rental listing `107` on it, in the same shape as listing `106`. In `GetListingEndpointTest`, add:

```kotlin
@Test
fun `public - under offer`() {
    anonymousUser = true
    val body = rest.getForEntity("/v1/listings/107", String::class.java).body!!

    assertTrue(body.contains("\"underOffer\":true"), body)
    assertFalse(body.contains("\"mandateStatus\""), body)
    assertFalse(body.contains("\"offers\""), body)
}

@Test
fun `public - not under offer`() {
    anonymousUser = true
    val response = rest.getForEntity("/v1/listings/100", GetListingResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    assertFalse(response.body!!.listing.underOffer)
}

@Test
fun `public - sold and rented are not under offer`() {
    anonymousUser = true

    assertFalse(rest.getForEntity("/v1/listings/103", GetListingResponse::class.java).body!!.listing.underOffer)
    assertFalse(rest.getForEntity("/v1/listings/104", GetListingResponse::class.java).body!!.listing.underOffer)
}
```

- [ ] **Step 3: Run the tests to verify they fail.** `cd modules/ndopify-server && mvn test -Dtest=ListingMapperTest,GetListingEndpointTest` → FAIL (`underOffer` unknown / not set). The test database needs local MySQL, as the module's instructions say.
- [ ] **Step 4: Implement.** In `ListingMapper.toListing`, add `underOffer = entity.mandate.status == MandateStatus.UNDER_OFFER` and the import. Do not touch `toListingSummary`, the endpoint, the entity or the schema.
- [ ] **Step 5: Run the tests to verify they pass.** `mvn test -Dtest=ListingMapperTest,GetListingEndpointTest` → PASS.
- [ ] **Step 6:** Add the line to `modules/ndopify-server/CLAUDE.md`: the public listing read carries `underOffer`, derived from the listing's mandate (`UNDER_OFFER`; a SOLD/RENTED listing is never under offer).
- [ ] **Step 7:** Commit.

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapperTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/GetListingEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/listing/GetListingEndpoint.sql \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): expose a listing's under-offer state"
```

### Task 4: Web view — `ListingPage` and `ListingPages`

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPage.kt`, `ListingPages.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPagesTest.kt`

**Interfaces:**
- Consumes: `Listing.underOffer` (Task 2), the existing `closedBadge` / `title` / `formatter`.
- Produces: `ListingPage.underOffer: Boolean`, `underOfferLabel: String?`, `underOfferNote: String?`, `underOfferNotice: String?`, `documentTitle: String`; `ListingPages.of` fills them. The exact copy:
  - label `Sous offre`
  - notice `Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; aucune nouvelle offre n'est acceptée.`
  - note `Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.`
  - document title `"$title — Sous offre"`

- [ ] **Step 1: Write the failing tests** in `ListingPagesTest`:

```kotlin
@Test
fun `under offer sets the label, the notice, the note and the document title`() {
    val page = page(listing.copy(underOffer = true))

    assertTrue(page.underOffer)
    assertEquals("Sous offre", page.underOfferLabel)
    assertEquals(
        "Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; " +
            "aucune nouvelle offre n'est acceptée.",
        page.underOfferNotice,
    )
    assertEquals(
        "Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.",
        page.underOfferNote,
    )
    assertEquals("Appartement meublé 2 chambres à Bonapriso — Sous offre", page.documentTitle)
}

@Test
fun `not under offer has no under-offer copy`() {
    val page = page(listing)

    assertFalse(page.underOffer)
    assertNull(page.underOfferLabel)
    assertNull(page.underOfferNotice)
    assertNull(page.underOfferNote)
    assertEquals("Appartement meublé 2 chambres à Bonapriso", page.documentTitle)
}

@Test
fun `a closed listing is never under offer`() {
    val page = page(
        listing.copy(
            underOffer = true,
            status = ListingStatus.RENTED,
            closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
        ),
    )

    assertFalse(page.underOffer)
    assertNull(page.underOfferLabel)
    assertEquals("Loué le 12 oct. 2026", page.typeBadge)
    assertEquals("Appartement meublé 2 chambres à Bonapriso", page.documentTitle)
}
```

- [ ] **Step 2: Run to verify they fail.** `cd modules/ndopify-web && mvn test -Dtest=ListingPagesTest` → FAIL (`underOffer` unknown / not set).
- [ ] **Step 3: Implement the fields and the derivation.** Add the five fields to `ListingPage` with defaults (`underOffer = false`, `underOfferLabel/Note/Notice = null`, `documentTitle = title`). In `ListingPages.of`, compute `val underOffer = listing.underOffer && !closed`, the label/note/notice when true, and `documentTitle = if (underOffer) "$title — Sous offre" else title`; pass them to the `ListingPage`. KDoc each field with the public-page rule (closed wins, no stored flag).
- [ ] **Step 4: Run to verify they pass.** `mvn test -Dtest=ListingPagesTest` → PASS.
- [ ] **Step 5:** Commit.

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPage.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPages.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPagesTest.kt
git commit -m "feat(web): build the listing's under-offer view"
```

### Task 5: Web template and CSS — the public listing page

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/listing.html`, `modules/ndopify-web/src/main/assets/css/listing.css`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt`
- Modify: `modules/ndopify-web/CLAUDE.md`

**Interfaces:**
- Consumes: `ListingPage.underOffer`, `underOfferLabel`, `underOfferNote`, `underOfferNotice`, `documentTitle` (Task 4); the icon sprite's `#i-info`; `TenantFormatter`'s price already in `page.price`.
- Produces: the public listing page's under-offer render; the published and closed pages unchanged.

- [ ] **Step 1: Write the failing template tests** in `ListingTemplateTest`:

```kotlin
@Test
fun `under offer listing shows the state and keeps the visit action`() {
    val doc = render(page(listing = listing.copy(underOffer = true)))

    assertEquals("Sous offre", doc.selectFirst(".alert .alert__title")?.text())
    assertEquals(
        "Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; " +
            "aucune nouvelle offre n'est acceptée.",
        doc.selectFirst(".alert p:not(.alert__title)")?.text(),
    )
    assertEquals("Sous offre", doc.selectFirst(".price-card__status .badge")?.text())
    assertEquals(
        "Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.",
        doc.selectFirst(".price-card__note")?.text(),
    )
    assertEquals("Sous offre", doc.selectFirst(".cta-bar .badge")?.text())
    assertEquals("Appartement meublé 2 chambres à Bonapriso — Sous offre | Ndopify Cameroun", doc.title())
    assertEquals(
        "Appartement meublé 2 chambres à Bonapriso — Sous offre",
        doc.selectFirst("meta[property=og:title]")?.attr("content"),
    )
    assertEquals("175K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
    assertEquals("Contacter l'agent", doc.selectFirst(".price-card__cta")?.text())
    assertNotNull(doc.selectFirst("#visit form[action='/listings/123/interest']"))
    // The alert is read before the listing's sections (document order, A11Y-1)
    assertTrue(
        doc.selectFirst(".alert")!!.elementSiblingIndex() <
            doc.selectFirst(".key-facts")!!.elementSiblingIndex(),
    )
}

@Test
fun `listing not under offer has no state and no notice`() {
    val doc = render()

    assertNull(doc.selectFirst(".alert"))
    assertNull(doc.selectFirst(".price-card__status"))
    assertNull(doc.selectFirst(".price-card__note"))
    assertNull(doc.selectFirst(".cta-bar .badge"))
    assertEquals("Appartement meublé 2 chambres à Bonapriso | Ndopify Cameroun", doc.title())
}

@Test
fun `closed listing keeps its closed state and no under-offer notice`() {
    val doc = render(
        page(
            listing = listing.copy(
                underOffer = true,
                status = ListingStatus.RENTED,
                closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
            ),
        ),
    )

    assertEquals("Loué le 12 oct. 2026", doc.selectFirst(".listing__badges .badge")?.text())
    assertNull(doc.selectFirst(".alert"))
    assertNull(doc.selectFirst(".price-card__status"))
    assertNull(doc.selectFirst(".price-card__note"))
    assertNull(doc.selectFirst(".price-card__cta"))
}
```

- [ ] **Step 2: Run to verify they fail.** `mvn test -Dtest=ListingTemplateTest` → FAIL.
- [ ] **Step 3: Implement the template.** In `listing.html`:
  - The `head` fragment call uses `page.documentTitle` for both the `<title>`/social title argument and the `ogTitle` argument (instead of `page.title`).
  - Inside `.listing__content`, before the `content` fragment: the info alert `th:if="${page.underOffer}"` with `#i-info`, `alert__title` = `page.underOfferLabel`, and `page.underOfferNotice` as its sentence.
  - In the price card, before `.price-card__price`: `price-card__status` with the `badge--info` and `page.underOfferLabel`, `th:if="${page.underOffer}"`. After `.price-card__hint`: `price-card__note` with `page.underOfferNote`, `th:if="${page.underOffer}"`.
  - In `.cta-bar__price`, after the period block: `<th:block th:if="${page.underOffer}"><br><span class="badge badge--info" th:text="${page.underOfferLabel}">Sous offre</span></th:block>`.
  - Keep the *Contacter l'agent* link, the `#visit` popup and its form exactly as they are.
- [ ] **Step 4: Implement the CSS** in `listing.css`: port the approved prototype's `.alert`, `.alert > div > * + *`, `.alert__title`, `.alert--info`, `.price-card__status` and `.price-card__note` with the web app's tokens (`--space-*`, `--color-bg-info`, `--color-text-info`, `--color-border-info`); no new token, hex or arbitrary value.
- [ ] **Step 5: Run to verify they pass.** `mvn test -Dtest=ListingTemplateTest` → PASS.
- [ ] **Step 6:** Add the line to `modules/ndopify-web/CLAUDE.md`: the listing page says *Sous offre* beside the price with the short note and the info alert while `page.underOffer`, keeps the visit action, and never shows it for a SOLD/RENTED listing.
- [ ] **Step 7:** Commit.

```bash
git add modules/ndopify-web/src/main/resources/templates/listing.html \
  modules/ndopify-web/src/main/assets/css/listing.css \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt \
  modules/ndopify-web/CLAUDE.md
git commit -m "feat(web): show Sous offre on the public listing"
```

### Task 6: Verify, walk the page and open the PR

**Files:**
- No code; the verification and the PR body.

**Interfaces:**
- Consumes: Tasks 2–5; the released `ndopify-dto` version in the root `pom.xml`.
- Produces: a green build and a PR ready for review.

- [ ] **Step 1:** `cd modules/ndopify-server && mvn verify` (local MySQL) → BUILD SUCCESS, coverage gate green.
- [ ] **Step 2:** `cd modules/ndopify-web && mvn verify` (ktlint, tests, coverage gate; a clean build needs network for `npm ci`) → BUILD SUCCESS.
- [ ] **Step 3: Walk the page.** With a local server and a PUBLISHED listing whose mandate is `UNDER_OFFER`: open its public page with JavaScript off at 390 px and 1440 px — the *Sous offre* badge sits by the price, the note and the alert read in order, the price/conditions/photos are the published ones, *Contacter l'agent* opens the form and the confirmation, and no offer action appears. Open a SOLD and a RENTED listing: no notice, no call to action.
- [ ] **Step 4:** Fill the PR description: the deploy order (DTO release, server, web), the approved prototype's paths and any deviation, the fact that no migration and no configuration key are added, and the definition-of-done checklists for the coding, API/data and web rule sets, with a `Deviation:` line for any MUST not followed.
- [ ] **Step 5:** Commit any remaining test/docs change and open the PR for review.

---

## Self-Review

- **Spec coverage:** AC-1 → Task 4/5; AC-2 → Task 5; AC-3 → Task 4/5; AC-4 → Task 4/5; AC-5 → Task 5/6; AC-6 → Task 3; AC-7 → Task 3. Every task names its module, its tests and its commit.
- **Step scan:** each step is one action with a checkable result; no "TBD", no invented type, no unrequested refactor.
- **Type consistency:** `underOffer` is the same name in the DTO, the mapper, `ListingPage` and the templates; `documentTitle` is used by the `head` call only; the label/note/notice names match across Task 4 and Task 5.
- **Review Focus:** each of the five lines has a test in the task that owns the code (closed precedence, no leak, derived state, visit action, copy truth).
- **Proportion:** three small production tasks and one prototype port for one additive field and one page state; no migration, no new endpoint, no new component.
